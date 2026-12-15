package io.github.henry753951.airplayremote.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/**
 * FR-017: if Home fails to start three times in a row, Telik drops the Home role
 * by disabling its Home alias, so the system falls back to the maker's Home screen.
 * A start counts as failed until the first frame is drawn or the activity ends normally.
 * Spec 032: Telik keeps the role when no other Home screen exists, because then the
 * system shows only its black FallbackHome.
 */
class CrashGuard(private val context: Context) {
    private val prefs = context.getSharedPreferences("launcher_guard", Context.MODE_PRIVATE)
    private val alias = ComponentName(context.packageName, ALIAS)

    /** Call first in onCreate. Returns true when Home must not start. */
    fun onStart(): Boolean {
        val failures = prefs.getInt(KEY, 0)
        if (shouldDrop(failures, otherHomes(context))) {
            prefs.edit().putInt(KEY, 0).commit()
            setHomeEnabled(false)
            return true
        }
        prefs.edit().putInt(KEY, if (failures >= MAX_FAILURES) 0 else failures + 1).commit()
        return false
    }

    /** Call after the first frame. Repairs an alias that the guard switched off on a TV with no other Home. */
    fun onFirstFrame() {
        prefs.edit().putInt(KEY, 0).apply()
        if (shouldRepair(homeEnabled(), otherHomes(context))) setHomeEnabled(true)
    }

    /** Call in onDestroy: an activity that ends normally did not fail. */
    fun onEnd() { prefs.edit().putInt(KEY, 0).apply() }

    private fun homeEnabled(): Boolean =
        context.packageManager.getComponentEnabledSetting(alias) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED

    fun setHomeEnabled(enabled: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            alias,
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }

    companion object {
        private const val KEY = "failed_starts"
        private const val ALIAS = "io.github.henry753951.airplayremote.launcher.HomeAlias"
        const val MAX_FAILURES = 3

        fun shouldDrop(failures: Int, otherHomes: Int) = failures >= MAX_FAILURES && otherHomes > 0

        fun shouldRepair(aliasEnabled: Boolean, otherHomes: Int) = !aliasEnabled && otherHomes == 0

        /** Home screens of other packages. The system FallbackHome has a negative priority and does not count. */
        fun countHomes(homes: List<Pair<String, Int>>, own: String) =
            homes.count { (pkg, priority) -> pkg != own && priority >= 0 }

        fun otherHomes(context: Context): Int {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val found = context.packageManager.queryIntentActivities(home, 0)
                .map { it.activityInfo.packageName to it.priority }
            return countHomes(found, context.packageName)
        }
    }
}
