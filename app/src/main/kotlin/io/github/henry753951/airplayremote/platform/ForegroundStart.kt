package io.github.henry753951.airplayremote.platform

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat

object ForegroundStart {
    /** Android 12 and later can refuse a start from the background. A refusal must not stop the app. */
    fun request(context: Context, intent: Intent): Boolean = try {
        ContextCompat.startForegroundService(context, intent)
        true
    } catch (e: IllegalStateException) {
        Log.w("ForegroundStart", "refused: ${e.javaClass.simpleName}")
        false
    }
}
