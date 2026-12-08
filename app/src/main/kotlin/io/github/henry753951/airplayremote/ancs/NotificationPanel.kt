package io.github.henry753951.airplayremote.ancs

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.window.OnBackInvokedDispatcher
import io.github.henry753951.airplayremote.R

/**
 * The panel of one iPhone notification at the top right (spec 017 plan D6). A window of the accessibility service, so
 * it needs no permission. A panel without actions takes no keys. A panel with actions takes OK and Back.
 * Main thread only.
 */
internal class NotificationPanel(private val onAction: (uid: Long, positive: Boolean) -> Unit) {
    private class Shown(val service: AccessibilityService, val root: View)
    private var shown: Shown? = null

    fun show(service: AccessibilityService, p: Panel, icon: Bitmap?) {
        hide()
        shown = add(service, p, icon)
    }

    fun hide() {
        val s = shown ?: return
        shown = null
        runCatching { s.service.getSystemService(WindowManager::class.java).removeViewImmediate(s.root) }
    }

    private fun add(service: AccessibilityService, p: Panel, icon: Bitmap?): Shown? {
        val px = { dp: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, service.resources.displayMetrics).toInt() }
        fun text(sp: Float, color: Long, lines: Int, bold: Boolean = false) = TextView(service).apply {
            setTextColor(color.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            maxLines = lines
            ellipsize = TextUtils.TruncateAt.END
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }
        val body = LinearLayout(service).apply { orientation = LinearLayout.VERTICAL }
        if (p.more > 0) {
            body.addView(text(14f, 0xFFFFFFFF, 1, bold = true).apply {
                text = service.resources.getQuantityString(R.plurals.iphone_more, p.more, p.more)
            })
        } else {
            // Spec 021: the tvOS banner. The app name is small gray capitals.
            body.addView(text(11f, 0x99FFFFFF, 1, bold = true).apply { text = p.app.uppercase(); letterSpacing = 0.04f })
            if (p.title.isNotEmpty()) body.addView(text(14f, 0xFFFFFFFF, 1, bold = true).apply { text = p.title })
            if (p.subtitle.isNotEmpty()) body.addView(text(13f, 0xFFFFFFFF, 1).apply { text = p.subtitle })
            if (p.message.isNotEmpty()) body.addView(text(13f, 0xD9FFFFFF, 3).apply { text = p.message; setLineSpacing(0f, 1.1f) })
            if (p.hasActions) {
                val hint = listOfNotNull(
                    p.positive.takeIf { it.isNotEmpty() }?.let { service.getString(R.string.iphone_key_ok, it) },
                    p.negative.takeIf { it.isNotEmpty() }?.let { service.getString(R.string.iphone_key_back, it) },
                ).joinToString("  ·  ")
                body.addView(text(12f, 0x99FFFFFF, 1).apply { text = hint; setPadding(0, px(6f), 0, 0) })
            }
        }
        val badge = if (p.more > 0) null else iconView(service, p, icon, px(36f))
        val root = Root(service, p).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(px(14f), px(12f), px(18f), px(12f))
            background = GradientDrawable().apply { cornerRadius = px(20f).toFloat(); setColor(0xF21C1C1E.toInt()) }
            if (badge != null) addView(badge, LinearLayout.LayoutParams(px(36f), px(36f)).apply { marginEnd = px(12f) })
            addView(body, LinearLayout.LayoutParams(px(300f), LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        var flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
        // Plan D6: a panel without actions leaves the remote to the video app.
        if (!p.hasActions) flags = flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = px(28f)
            y = px(24f)
        }
        return runCatching { service.getSystemService(WindowManager::class.java).addView(root, params) }.fold(
            onSuccess = { Shown(service, root) },
            onFailure = { Log.w("IphoneLink", "panel failed: ${it.javaClass.simpleName}"); null },
        )
    }

    /** The app icon, or the first letter of the app name on a colored circle. */
    private fun iconView(context: Context, p: Panel, icon: Bitmap?, size: Int): View {
        if (icon != null) {
            return ImageView(context).apply {
                setImageBitmap(icon)
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                background = GradientDrawable().apply { cornerRadius = size * 0.22f; setColor(0xFF2A2D35.toInt()) }
            }
        }
        val hue = (p.bundle.hashCode() and 0x7FFFFFFF) % 360
        val color = android.graphics.Color.HSVToColor(floatArrayOf(hue.toFloat(), 0.45f, 0.7f))
        return FrameLayout(context).apply {
            background = GradientDrawable().apply { cornerRadius = size * 0.22f; setColor(color) }
            addView(TextView(context).apply {
                text = p.app.take(1).uppercase()
                setTextColor(0xFFFFFFFF.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_PX, size * 0.5f)
                gravity = Gravity.CENTER
            }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
    }

    private inner class Root(context: Context, private val p: Panel) : LinearLayout(context) {
        private var down = 0

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (p.hasActions) {
                findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) {
                    onAction(p.uid, false)
                }
            }
        }

        /** Acts on the key up, as the sleep timer warning does. */
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            val positive = when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> true
                KeyEvent.KEYCODE_BACK -> false
                else -> return super.dispatchKeyEvent(event)
            }
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (event.repeatCount == 0) down = event.keyCode
            } else if (event.action == KeyEvent.ACTION_UP) {
                val full = down == event.keyCode && !event.isCanceled
                down = 0
                if (full) onAction(p.uid, positive)
            }
            return true
        }

        /** Telik reads this event as "the Telik app is in front", as in the sleep timer warning. */
        override fun sendAccessibilityEvent(eventType: Int) {
            if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) super.sendAccessibilityEvent(eventType)
        }
    }
}
