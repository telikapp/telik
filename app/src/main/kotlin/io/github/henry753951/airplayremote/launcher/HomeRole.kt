package io.github.henry753951.airplayremote.launcher

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Spec 018: the actions of the old Home menu. The Telik settings call them, and the Home screen reads the glass value.
 */
object HomeRole {
    /** The system screen that makes Telik the Home screen. */
    enum class Route { ROLE, HOME_SETTINGS, CHOOSER }

    /** The rows of the settings page "Home screen", in order. */
    enum class Row { MAKE_DEFAULT, GLASS, RESTORE }

    /** Role dialog if the TV has one, then the system Home settings, then the chooser. */
    fun route(roleAvailable: Boolean, roleHeld: Boolean, homeSettings: Boolean): Route = when {
        roleAvailable && !roleHeld -> Route.ROLE
        homeSettings -> Route.HOME_SETTINGS
        else -> Route.CHOOSER
    }

    /**
     * "Make default" shows only while another app is the Home screen. "Restore" shows only when another
     * Home screen exists: without one, the system shows only a black screen (spec 032).
     */
    fun rows(isDefault: Boolean, otherHomes: Int): List<Row> = buildList {
        if (!isDefault) add(Row.MAKE_DEFAULT)
        add(Row.GLASS)
        if (otherHomes > 0) add(Row.RESTORE)
    }

    fun isDefault(context: Context): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == context.packageName
    }

    /** Turns the Home alias on and gives the intent of the system screen. Start it for a result. */
    fun requestIntent(context: Context): Intent {
        CrashGuard(context).setHomeEnabled(true)
        val rm = context.getSystemService(RoleManager::class.java)
        val homeSettings = context.packageManager.resolveActivity(Intent(Settings.ACTION_HOME_SETTINGS), 0) != null
        return when (route(rm?.isRoleAvailable(RoleManager.ROLE_HOME) == true, rm?.isRoleHeld(RoleManager.ROLE_HOME) == true, homeSettings)) {
            Route.ROLE -> rm!!.createRequestRoleIntent(RoleManager.ROLE_HOME)
            Route.HOME_SETTINGS -> Intent(Settings.ACTION_HOME_SETTINGS)
            Route.CHOOSER -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        }
    }

    /** One path back. Switching the alias off hands Home to the maker screen. */
    fun restore(context: Context): Boolean {
        if (CrashGuard.otherHomes(context) == 0) return false
        CrashGuard(context).setHomeEnabled(false)
        return true
    }

    fun glass(context: Context): Boolean = prefs(context).getBoolean(GLASS, true)

    fun setGlass(context: Context, on: Boolean) = prefs(context).edit().putBoolean(GLASS, on).apply()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The store of the Home screen. The names stay, so the old value of the user stays. */
    const val PREFS = "launcher_ui"
    private const val GLASS = "glass"
}
