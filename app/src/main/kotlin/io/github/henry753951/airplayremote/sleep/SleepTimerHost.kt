package io.github.henry753951.airplayremote.sleep

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import io.github.henry753951.airplayremote.remote.input.RemoteAccessibilityService

/** The one sleep timer of the process (spec 015 D1). The accessibility service keeps the process alive. */
object SleepTimerHost {
    private const val TAG = "SleepTimer"
    private const val KEY_END = "end"
    private const val KEY_BOOT = "boot"
    private var timer: SleepTimer? = null

    @Synchronized
    fun get(context: Context): SleepTimer = timer ?: run {
        val app = context.applicationContext
        val main = Handler(Looper.getMainLooper())
        lateinit var created: SleepTimer
        val tick = Runnable { created.tick() }
        val warning = SleepWarning(onExtend = { created.extend() }, onClose = { created.closeWarning() })
        created = SleepTimer(AndroidEnv(app, main, tick, warning))
        ContextCompat.registerReceiver(app, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = created.onStandby()
        }, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
        created.also { timer = it }
    }

    private class AndroidEnv(
        private val context: Context,
        private val main: Handler,
        private val tick: Runnable,
        private val warning: SleepWarning,
    ) : SleepTimer.Env {
        private val power = context.getSystemService(PowerManager::class.java)
        private val prefs = context.getSharedPreferences("sleep_timer", Context.MODE_PRIVATE)

        override fun now() = SystemClock.elapsedRealtime()

        override fun boot(): Int? =
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1).takeIf { it >= 0 }

        override fun interactive() = power.isInteractive

        override fun canStandby() = RemoteAccessibilityService.isServiceRunning

        /** As the TV tile of Apple Home and the `power` tool. */
        override fun standby(): Boolean {
            val ok = RemoteAccessibilityService.instance
                ?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) == true
            Log.i(TAG, "standby: $ok")
            return ok
        }

        override fun schedule(delayMs: Long?) {
            main.removeCallbacks(tick)
            if (delayMs != null) main.postDelayed(tick, delayMs)
        }

        override fun showWarning(seconds: Int) {
            RemoteAccessibilityService.instance?.let { warning.show(it, seconds) }
        }

        override fun hideWarning() {
            if (Looper.myLooper() == main.looper) warning.hide() else main.post { warning.hide() }
        }

        override fun load(): SleepTimer.Saved? =
            if (!prefs.contains(KEY_END)) null else SleepTimer.Saved(prefs.getLong(KEY_END, 0), prefs.getInt(KEY_BOOT, -1))

        override fun save(saved: SleepTimer.Saved?) {
            val edit = prefs.edit().clear()
            if (saved != null) edit.putLong(KEY_END, saved.end).putInt(KEY_BOOT, saved.boot)
            edit.apply()
        }
    }
}
