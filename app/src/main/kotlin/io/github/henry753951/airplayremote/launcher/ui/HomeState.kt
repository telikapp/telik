package io.github.henry753951.airplayremote.launcher.ui

import io.github.henry753951.airplayremote.launcher.WatchNextItem
import io.github.henry753951.airplayremote.launcher.Recent
import io.github.henry753951.airplayremote.launcher.AppTile
import io.github.henry753951.airplayremote.launcher.Favorites
import io.github.henry753951.airplayremote.launcher.NowPlaying
import io.github.henry753951.airplayremote.launcher.TelikStatus

data class InputEntry(val id: String, val label: String)

data class HomeState(
    val tiles: List<AppTile> = emptyList(),
    val editTiles: List<AppTile> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val inputs: List<InputEntry> = emptyList(),
    val isDefault: Boolean = true,
    val glass: Boolean = true,
    val editing: String? = null,
    /** Changes when Home is pressed while Home is already open. */
    val homeTick: Int = 0,
    val telik: TelikStatus = TelikStatus(),
    /** ACCESS_LOCAL_NETWORK is granted. */
    val localNetwork: Boolean = true,
    /** Keys of the Favorites row, in order: the user's favorites, or suggestions while there are none. */
    val favorites: List<String> = emptyList(),
    val favoritesSuggested: Boolean = false,
    /** The user's own favorites, for the add and remove labels. */
    val favoriteKeys: Set<String> = emptySet(),
    val editingFavorite: String? = null,
    /** 005 US2: the media session of any app that plays now. */
    val nowPlaying: NowPlaying? = null,
    /** Notification access is missing and the user did not say "not now". */
    val nowPlayingHint: Boolean = false,
    /** 005 T057: READ_TV_LISTINGS is missing and the user did not say "not now". */
    val listingsHint: Boolean = false,
    /** Package of the app menu that a long OK opened. */
    val appMenu: String? = null,
    /** 005 T051: the shortcuts of that app, id to label, at most four. */
    val menuShortcuts: List<Pair<String, String>> = emptyList(),
    /** 005 US3: packages of the Recent row, last used first. */
    val recent: List<String> = emptyList(),
    val badges: Map<String, Recent.Badge> = emptyMap(),
    /** 005 US5: Watch Next programs of other apps, last used first. */
    val continueWatching: List<WatchNextItem> = emptyList(),
    val installs: List<io.github.henry753951.airplayremote.launcher.Install> = emptyList(),
    /** 005 T058: preview programs of app channels, for the Top Shelf of a focused app. */
    val previews: Map<String, List<io.github.henry753951.airplayremote.launcher.PreviewItem>> = emptyMap(),
    /** 015: the end of the sleep timer in time since the boot, or null without a timer. */
    val sleepEnd: Long? = null,
    /** 020: the battery pills, the iPhone first. */
    val batteries: List<io.github.henry753951.airplayremote.battery.BatteryRules.Pill> = emptyList(),
    /** 017 US5: the iPhone cards first, then the cards of the TV. */
    val notifications: List<io.github.henry753951.airplayremote.ancs.StoredNotification> = emptyList(),
    val unread: Int = 0,
    val notificationsOpen: Boolean = false,
) {
    fun closeOverlays() = copy(editing = null, editingFavorite = null, appMenu = null, notificationsOpen = false)
}
