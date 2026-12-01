package io.github.henry753951.airplayremote.sleep

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import android.window.OnBackInvokedDispatcher
import io.github.henry753951.airplayremote.R

/**
 * The warning over the video (spec 015 D4): a window of the accessibility service, so it needs no permission. It has
 * the focus for OK and Back, but it is not an activity, so Android does not pause the app under it. Main thread only.
 */
internal class SleepWarning(private val onExtend: () -> Unit, private val onClose: () -> Unit) {
    private class Shown(val service: AccessibilityService, val root: LinearLayout, val title: TextView)
    private var shown: Shown? = null

    fun show(service: AccessibilityService, seconds: Int) {
        // A window of a service that stopped is gone.
        if (shown?.service !== service || shown?.root?.isAttachedToWindow != true) {
            hide()
            shown = add(service) ?: return
        }
        shown?.title?.text = service.getString(R.string.sleep_warning, seconds)
    }

    fun hide() {
        val s = shown ?: return
        shown = null
        runCatching { s.service.getSystemService(WindowManager::class.java).removeViewImmediate(s.root) }
    }

    private fun add(service: AccessibilityService): Shown? {
        val px = { dp: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, service.resources.displayMetrics).toInt() }
        fun text(sp: Float, color: Long) = TextView(service).apply {
            setTextColor(color.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            gravity = Gravity.CENTER
        }
        val title = text(20f, 0xFFFFFFFF)
        val hint = text(15f, 0xB3FFFFFF).apply { text = service.getString(R.string.sleep_warning_hint, SleepTimer.EXTEND_MINUTES) }
        val root = Root(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(24f), px(14f), px(24f), px(14f))
            background = GradientDrawable().apply { cornerRadius = px(18f).toFloat(); setColor(0xE61C1F26.toInt()) }
            addView(title)
            addView(hint)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            // The window takes keys, but no touch outside of it and no keyboard.
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = px(30f)
        }
        return runCatching { service.getSystemService(WindowManager::class.java).addView(root, params) }.fold(
            onSuccess = { Shown(service, root, title) },
            onFailure = { Log.w("SleepTimer", "warning failed: ${it.javaClass.simpleName}"); null },
        )
    }

    private inner class Root(context: Context) : LinearLayout(context) {
        /** The key whose full press started on this window, or 0. */
        private var down = 0

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            // With predictive back, Android can give Back only to this callback and not as a key.
            findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { onClose() }
        }

        /** Acts on the key up: after a close on the key down, the app under the window would get the key up. */
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            val action = when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> onExtend
                KeyEvent.KEYCODE_BACK -> onClose
                else -> return super.dispatchKeyEvent(event)
            }
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (event.repeatCount == 0) down = event.keyCode
            } else if (event.action == KeyEvent.ACTION_UP) {
                val full = down == event.keyCode && !event.isCanceled
                down = 0
                if (full) action()
            }
            return true
        }

        /**
         * Telik reads this event as "the Telik app is in front". Then Apple Home and the iPhone remote would
         * forget the video app.
         */
        override fun sendAccessibilityEvent(eventType: Int) {
            if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) super.sendAccessibilityEvent(eventType)
        }
    }
}
