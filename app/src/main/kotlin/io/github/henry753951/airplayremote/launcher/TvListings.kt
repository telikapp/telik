package io.github.henry753951.airplayremote.launcher

import android.content.Context
import android.content.pm.PackageManager

/**
 * READ_TV_LISTINGS (005 T001): with it, TvProvider gives the searchable rows of all packages, as Watch Next and the
 * preview programs.
 */
object TvListings {
    /** Hidden in the SDK (SystemApi), but a plain runtime permission on the TV. */
    const val PERMISSION = "android.permission.READ_TV_LISTINGS"

    fun granted(context: Context): Boolean =
        context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED
}
