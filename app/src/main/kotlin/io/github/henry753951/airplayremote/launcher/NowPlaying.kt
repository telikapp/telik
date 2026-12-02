package io.github.henry753951.airplayremote.launcher

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.app.NotificationManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.app.Notification
import io.github.henry753951.airplayremote.ancs.NotificationStore
import io.github.henry753951.airplayremote.ancs.StoredNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * A key for MediaSessionManager.getActiveSessions: the system gives the sessions of all apps to an enabled
 * notification listener. 017 US5: it also gives the notifications of the TV to the list on the Home screen. Their text
 * stays in memory: no file and no log.
 */
class NowPlayingListener : NotificationListenerService() {
    override fun onListenerConnected() {
        instance = this
        publish()
    }

    override fun onListenerDisconnected() {
        instance = null
        NotificationStore.setTv(emptyList())
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = publish()

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = publish()

    private fun publish() {
        val pm = packageManager
        val list = runCatching { activeNotifications }.getOrNull().orEmpty().filter {
            // The iPhone cards come from the store. Ongoing and summary notifications are not messages.
            it.packageName != packageName && it.isClearable && !it.isOngoing &&
                it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0
        }.mapNotNull { sbn ->
            val e = sbn.notification.extras
            val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = e.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            if (title.isBlank() && text.isBlank()) return@mapNotNull null
            val app = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString() }
                .getOrDefault(sbn.packageName)
            StoredNotification(sbn.key, null, sbn.packageName, app, title, text, sbn.postTime)
        }
        NotificationStore.setTv(list)
    }

    companion object {
        @Volatile private var instance: NowPlayingListener? = null

        /** US5: OK on a card of the TV removes the notification. */
        fun dismiss(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }
    }
}

/** What the now playing card shows. The title never goes to the log (005 FR-012). */
data class NowPlaying(
    val packageName: String,
    val title: String,
    val subtitle: String,
    val art: Bitmap?,
    val playing: Boolean,
    val canNext: Boolean,
    /** `PlaybackState` actions, for the media buttons of the iPhone remote (006 US2). */
    val actions: Long = 0L,
    /** 008: the length and the position at the time of the update, in ms. */
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    /** 019: the player app of the iPhone when the media plays on the iPhone, else null. */
    val iphoneApp: String? = null,
) {
    companion object {
        /** 019 plan D4: the media of the TV wins. With no TV media, the card shows the iPhone media. */
        fun pick(tv: NowPlaying?, iphone: io.github.henry753951.airplayremote.ancs.Ams.Media?): NowPlaying? =
            tv ?: iphone?.takeIf { it.showsOnHome }?.let {
                NowPlaying(
                    packageName = "",
                    title = it.title,
                    subtitle = it.artist.ifBlank { it.album },
                    art = null,
                    playing = it.playing,
                    canNext = it.can(io.github.henry753951.airplayremote.ancs.Ams.CMD_NEXT),
                    durationMs = (it.durationS * 1000).toLong(),
                    positionMs = (it.elapsed * 1000).toLong(),
                    iphoneApp = it.player,
                )
            }
    }
}

class NowPlayingWatcher(private val context: Context) {
    private val listener = ComponentName(context, NowPlayingListener::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private var controllers: List<MediaController> = emptyList()
    private val _current = MutableStateFlow<NowPlaying?>(null)
    val current: StateFlow<NowPlaying?> = _current
    /** The system gives the sessions only to a listener that the user allowed. */
    private val _granted = MutableStateFlow(true)
    val granted: StateFlow<Boolean> = _granted

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
        override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
        override fun onSessionDestroyed() = refresh()
    }
    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { list -> watch(list.orEmpty()) }

    fun start() {
        _granted.value = context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(listener)
        if (!_granted.value) return
        try {
            manager.addOnActiveSessionsChangedListener(sessionsChanged, listener, main)
            watch(manager.getActiveSessions(listener))
        } catch (e: SecurityException) {
            _granted.value = false
        }
    }

    fun stop() {
        runCatching { manager.removeOnActiveSessionsChangedListener(sessionsChanged) }
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = emptyList()
        _current.value = null
    }

    fun playPause() {
        val c = active() ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() { active()?.transportControls?.skipToNext() }

    /** 008: skip by [seconds] from the current position, by a seek of the active session. */
    fun skipBy(seconds: Double) {
        val c = active() ?: return
        val s = c.playbackState ?: return
        val since = android.os.SystemClock.elapsedRealtime() - s.lastPositionUpdateTime
        val now = s.position + if (s.state == PlaybackState.STATE_PLAYING) (since * s.playbackSpeed).toLong() else 0L
        val max = c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0 } ?: Long.MAX_VALUE
        c.transportControls.seekTo((now + (seconds * 1000).toLong()).coerceIn(0L, max))
    }

    private fun watch(list: List<MediaController>) {
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = list
        list.forEach { it.registerCallback(callback, main) }
        refresh()
    }

    /** The system lists the sessions with the last active first. */
    private fun active(): MediaController? = controllers.firstOrNull {
        val s = it.playbackState?.state
        (s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_PAUSED || s == PlaybackState.STATE_BUFFERING) &&
            !it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank()
    }

    private fun refresh() {
        val c = active()
        val m = c?.metadata
        _current.value = if (c == null || m == null) null else NowPlaying(
            packageName = c.packageName,
            title = m.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
            subtitle = m.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: m.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE).orEmpty(),
            art = m.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON),
            playing = c.playbackState?.state == PlaybackState.STATE_PLAYING,
            canNext = (c.playbackState?.actions ?: 0L) and PlaybackState.ACTION_SKIP_TO_NEXT != 0L,
            actions = c.playbackState?.actions ?: 0L,
            durationMs = m.getLong(MediaMetadata.METADATA_KEY_DURATION),
            positionMs = c.playbackState?.let { s ->
                // The position of the last update, moved on by the time since, at the playback speed.
                val since = android.os.SystemClock.elapsedRealtime() - s.lastPositionUpdateTime
                (s.position + if (s.state == PlaybackState.STATE_PLAYING) (since * s.playbackSpeed).toLong() else 0L).coerceAtLeast(0L)
            } ?: 0L,
        )
    }

}
