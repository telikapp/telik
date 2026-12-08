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
    private class Shown(val service: AccessibilityService, val root: Root, val focusable: Boolean, val compact: Boolean)
    private var shown: Shown? = null

    /**
     * Shows [p]. [compact]: one line over a video (spec 031 FR-013). [pending]: the panels that wait, shown as "+N".
     * A panel of the same kind changes in its window, with no new window (no flicker).
     */
    fun show(service: AccessibilityService, p: Panel, icon: Bitmap?, compact: Boolean, pending: Int) {
        val s = shown
        if (s != null && s.service === service && s.focusable == p.hasActions && s.compact == compact) {
            s.root.bind(p, icon, pending)
            return
        }
        hide()
        val root = Root(service, compact).apply { bind(p, icon, pending) }
        shown = add(service, root, p.hasActions, compact)
    }

    /** Spec 031 FR-014: the icon that came after the panel, in place of the letter. */
    fun setIcon(icon: Bitmap) {
        shown?.root?.setIcon(icon)
    }

    fun hide() {
        val s = shown ?: return
        shown = null
        runCatching { s.service.getSystemService(WindowManager::class.java).removeViewImmediate(s.root) }
    }

    private fun add(service: AccessibilityService, root: Root, focusable: Boolean, compact: Boolean): Shown? {
        val px = { dp: Float -> px(service, dp) }
        var flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
        // Plan D6: a panel without actions leaves the remote to the video app.
        if (!focusable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = px(if (compact) 20f else 28f)
            y = px(if (compact) 16f else 24f)
        }
        return runCatching { service.getSystemService(WindowManager::class.java).addView(root, params) }.fold(
            onSuccess = { Shown(service, root, focusable, compact) },
            onFailure = { Log.w("IphoneLink", "panel failed: ${it.javaClass.simpleName}"); null },
        )
    }

    private fun px(context: Context, dp: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, context.resources.displayMetrics).toInt()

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

    /** The content of the panel. [bind] fills it again for a new or an updated panel. */
    private inner class Root(context: Context, private val compact: Boolean) : LinearLayout(context) {
        private var p: Panel? = null
        private var down = 0
        private var backRegistered = false
        private val iconBox = FrameLayout(context)
        private val body = LinearLayout(context).apply { orientation = VERTICAL }
        private val size = px(context, if (compact) 24f else 36f)

        init {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = px(context, if (compact) 14f else 20f).toFloat()
                setColor(0xF21C1C1E.toInt())
            }
            if (compact) setPadding(px(context, 10f), px(context, 6f), px(context, 14f), px(context, 6f))
            else setPadding(px(context, 14f), px(context, 12f), px(context, 18f), px(context, 12f))
            addView(iconBox, LayoutParams(size, size).apply { marginEnd = px(context, if (compact) 10f else 12f) })
            addView(body, LayoutParams(px(context, if (compact) 420f else 300f), LayoutParams.WRAP_CONTENT))
        }

        fun setIcon(icon: Bitmap) {
            val p = p ?: return
            iconBox.removeAllViews()
            iconBox.addView(iconView(context, p, icon, size), FrameLayout.LayoutParams(size, size))
        }

        fun bind(p: Panel, icon: Bitmap?, pending: Int) {
            this.p = p
            iconBox.removeAllViews()
            iconBox.addView(iconView(context, p, icon, size), FrameLayout.LayoutParams(size, size))
            body.removeAllViews()
            val res = context.resources
            fun text(sp: Float, color: Long, lines: Int, bold: Boolean = false) = TextView(context).apply {
                setTextColor(color.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
                maxLines = lines
                ellipsize = TextUtils.TruncateAt.END
                if (bold) typeface = Typeface.DEFAULT_BOLD
            }
            val more = if (pending > 0) "  +$pending" else ""
            val count = if (p.count > 1) res.getQuantityString(R.plurals.iphone_new, p.count, p.count) else null
            if (compact) {
                // Spec 031 FR-013: one line over a video. The app and the count in gray, then the title and the text.
                val head = listOfNotNull(p.app, count).joinToString(" · ")
                val main = listOf(p.title, p.message).filter { it.isNotEmpty() }.joinToString(": ")
                body.addView(text(13f, 0xFFFFFFFF, 1).apply {
                    text = android.text.SpannableStringBuilder().apply {
                        append(head, android.text.style.ForegroundColorSpan(0x99FFFFFF.toInt()), 0)
                        if (main.isNotEmpty()) append("  ").append(main)
                        if (more.isNotEmpty()) append(more, android.text.style.ForegroundColorSpan(0x99FFFFFF.toInt()), 0)
                    }
                })
                return
            }
            // Spec 021: the tvOS banner. The app name is small gray capitals. Spec 031: the count and "+N" next to it.
            val head = (listOfNotNull(p.app.uppercase(), count?.uppercase()).joinToString(" · ")) + more
            body.addView(text(11f, 0x99FFFFFF, 1, bold = true).apply { text = head; letterSpacing = 0.04f })
            if (p.title.isNotEmpty()) body.addView(text(14f, 0xFFFFFFFF, 1, bold = true).apply { text = p.title })
            if (p.subtitle.isNotEmpty()) body.addView(text(13f, 0xFFFFFFFF, 1).apply { text = p.subtitle })
            if (p.message.isNotEmpty()) body.addView(text(13f, 0xD9FFFFFF, 3).apply { text = p.message; setLineSpacing(0f, 1.1f) })
            if (p.hasActions) {
                val hint = listOfNotNull(
                    p.positive.takeIf { it.isNotEmpty() }?.let { context.getString(R.string.iphone_key_ok, it) },
                    p.negative.takeIf { it.isNotEmpty() }?.let { context.getString(R.string.iphone_key_back, it) },
                ).joinToString("  ·  ")
                body.addView(text(12f, 0x99FFFFFF, 1).apply { text = hint; setPadding(0, px(context, 6f), 0, 0) })
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (p?.hasActions == true && !backRegistered) {
                backRegistered = true
                findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) {
                    p?.let { onAction(it.uid, false) }
                }
            }
        }

        /** Acts on the key up, as the sleep timer warning does. */
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            val p = p ?: return super.dispatchKeyEvent(event)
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
