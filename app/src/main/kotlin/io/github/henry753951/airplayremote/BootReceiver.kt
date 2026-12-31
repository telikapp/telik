package io.github.henry753951.airplayremote

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.henry753951.airplayremote.platform.ForegroundStart
import io.github.henry753951.airplayremote.runtime.AirPlayService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            intent.action != "android.intent.action.QUICKBOOT_POWERON") return

        val prefs = context.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)
        if (!prefs[Prefs.BOOT_AUTO_START]) return

        val serviceIntent = Intent(context, AirPlayService::class.java)
            .setAction(AirPlayService.ACTION_START_SERVER)
        ForegroundStart.request(context, serviceIntent)
    }
}
