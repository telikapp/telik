package io.github.henry753951.airplayremote.ancs

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.edit
import io.github.henry753951.airplayremote.Prefs
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.get
import io.github.henry753951.airplayremote.launcher.NowPlayingListener
import io.github.henry753951.airplayremote.remote.RemoteState
import io.github.henry753951.airplayremote.remote.input.RemoteAccessibilityService
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Spec 017 phase 2: from an ANCS notification to the panel and the notification list of the TV.
 * The text of a notification stays in memory. The log and the files hold no title and no text (FR-006).
 */
object IphoneNotifications : IphoneLink.Listener {
    private const val TAG = "IphoneLink"
    private const val CHANNEL = "iphone_notifications"
    /** The names of the apps that showed a notification, by bundle id. The settings list them (FR-005). */
    const val APPS = "iphone_apps"

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val queue = PanelQueue()
    private val panel = NotificationPanel()
    /** Spec 031 FR-020: the keys of a call panel. Main thread only. */
    private val keys = CallKeys()
    private var app: Context? = null
    private val close = Runnable { showNext() }
    /** The uids that showed a panel. iOS sends some notifications again as new after a reconnect. */
    private val shown = java.util.Collections.synchronizedSet(LinkedHashSet<Long>())

    fun start(context: Context) {
        val ctx = context.applicationContext
        app = ctx
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.iphone_channel), NotificationManager.IMPORTANCE_LOW),
        )
        // Spec 031 FR-004: the posts of an earlier run have no card and no link to the iPhone.
        cancelPosts(ctx, emptySet())
        IphoneLink.start(ctx, this)
    }

    fun stop() {
        IphoneLink.stop()
        NotificationStore.clearIphone()
        app?.let { cancelPosts(it, emptySet()) }
        shown.clear()
        main.post {
            main.removeCallbacks(close)
            queue.clear()
            panel.hide()
            filter(false)
        }
    }

    override fun onNotification(n: Ancs.Notification, actions: Boolean, quiet: Boolean) {
        val ctx = app ?: return
        val prefs = ctx.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)
        val apps = ctx.getSharedPreferences(APPS, Context.MODE_PRIVATE)
        val off = IphoneRules.parseOff(prefs[Prefs.IPHONE_APPS_OFF])
        val p = IphoneRules.panel(n, apps.getString(n.app, null), off, prefs[Prefs.IPHONE_PRIVATE], actions) ?: return
        if (!apps.contains(n.app)) apps.edit { putString(n.app, p.app) }
        if (!shown.add(n.uid)) return
        if (shown.size > 500) shown.remove(shown.first())
        io.execute {
            // The first panel of an app shows before its icon arrives. Draw it again with the icon.
            if (lookup(ctx, apps, n.app)) main.post {
                if (queue.current?.bundle == n.app) icon(ctx, n.app)?.let { panel.setIcon(it) }
            }
        }
        post(ctx, p)
        NotificationStore.addIphone(card(p, System.currentTimeMillis()))
        // Spec 031 FR-009, FR-021: the burst after the subscription and a silent notification go to the list only.
        if (quiet) return
        // Spec 031 FR-013, FR-022: "List only" and "Only calls during video" show no panel, except for a call.
        val callsOnly = prefs[Prefs.IPHONE_CALLS_ONLY_VIDEO]
        val mode = IphoneRules.mode(prefs[Prefs.IPHONE_PANEL], callsOnly && !p.hasActions && video(ctx), p.hasActions, callsOnly)
        if (mode == IphoneRules.Mode.LIST) return
        main.post {
            if (queue.offer(p)) showCurrent() else refresh()
        }
    }

    override fun onRemoved(uid: Long) {
        NotificationStore.removeIphone(uid)
        app?.getSystemService(NotificationManager::class.java)?.cancel(CHANNEL, uid.toInt())
        main.post { if (queue.remove(uid)) showNext() }
    }

    /** Spec 031 FR-007: the iPhone changed a notification. Only a notification that the TV has gets the change. */
    override fun onModified(n: Ancs.Notification) {
        val ctx = app ?: return
        val prefs = ctx.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)
        val apps = ctx.getSharedPreferences(APPS, Context.MODE_PRIVATE)
        val off = IphoneRules.parseOff(prefs[Prefs.IPHONE_APPS_OFF])
        val p = IphoneRules.panel(n, apps.getString(n.app, null), off, prefs[Prefs.IPHONE_PRIVATE], false) ?: return
        if (!NotificationStore.updateIphone(card(p, 0))) return
        post(ctx, p)
        main.post { if (queue.update(p)) refresh() }
    }

    /** Spec 031 FR-003: removes the cards, the posts and the panels of the notifications that the iPhone no longer has. */
    override fun onSync(uids: Set<Long>) {
        val ctx = app ?: return
        val removed = NotificationStore.keepIphone(uids)
        cancelPosts(ctx, uids)
        if (removed.isNotEmpty()) Log.i(TAG, "sync: removed=${removed.size}")
        main.post {
            val onScreen = removed.map { queue.remove(it) }.any { it }
            if (onScreen) showNext()
        }
    }

    private fun card(p: Panel, time: Long) = StoredNotification(
        "iphone:${p.uid}", p.uid, p.bundle, p.app, p.title,
        listOf(p.subtitle, p.message).filter { it.isNotEmpty() }.joinToString("\n"), time,
    )

    /** Cancels the iPhone posts in the TV notification list, except the posts of [keep]. */
    private fun cancelPosts(ctx: Context, keep: Set<Long>) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val ids = keep.mapTo(HashSet()) { it.toInt() }
        runCatching {
            nm.activeNotifications.filter { it.tag == CHANNEL && it.id !in ids }.forEach { nm.cancel(CHANNEL, it.id) }
        }.onFailure { Log.w(TAG, "cancel failed: ${it.javaClass.simpleName}") }
    }

    /** US5: OK on a card of the list. The negative action clears the notification on the iPhone too. */
    fun dismiss(uid: Long) {
        IphoneLink.action(uid, false)
        onRemoved(uid)
    }

    /**
     * Spec 031 FR-020: a key of the remote while a call panel shows, from the key filter of the accessibility service.
     * Gives true when the panel takes the key. Main thread.
     */
    fun onKey(event: KeyEvent): Boolean {
        val p = queue.current?.takeIf { it.hasActions } ?: return false
        val r = keys.on(event.keyCode, event.action == KeyEvent.ACTION_DOWN, event.repeatCount, event.eventTime - event.downTime)
        when (r) {
            CallKeys.Result.PASS -> return false
            CallKeys.Result.TAKE -> Unit
            CallKeys.Result.POSITIVE, CallKeys.Result.NEGATIVE -> {
                Log.i(TAG, "call key: positive=${r == CallKeys.Result.POSITIVE}")
                IphoneLink.action(p.uid, r == CallKeys.Result.POSITIVE)
                showNext()
            }
            CallKeys.Result.CLOSE -> showNext()
        }
        return true
    }

    /** The key filter is on only while a call panel shows: else the system gives no key to Telik first. */
    private fun filter(on: Boolean) {
        if (!on) keys.reset()
        RemoteAccessibilityService.instance?.filterKeys(on)
    }

    private fun showNext() {
        queue.next()
        showCurrent()
    }

    private fun showCurrent() {
        main.removeCallbacks(close)
        val p = queue.current
        val service = RemoteAccessibilityService.instance
        val ctx = app
        // Edge case: the TV in standby shows no panel and does not wake up.
        val awake = ctx?.getSystemService(PowerManager::class.java)?.isInteractive == true
        if (p == null || service == null || !awake) {
            panel.hide()
            filter(false)
            if (p != null) queue.clear()
            return
        }
        if (!p.hasActions) filter(false)
        show(service, ctx, p)
        if (p.hasActions) filter(true)
        main.postDelayed(close, IphoneRules.showMs(p))
    }

    /** Draws the current panel again and keeps its time on the screen. */
    private fun refresh() {
        val p = queue.current ?: return
        val service = RemoteAccessibilityService.instance ?: return
        val ctx = app ?: return
        show(service, ctx, p)
    }

    private fun show(service: RemoteAccessibilityService, ctx: Context, p: Panel) {
        val setting = ctx.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)[Prefs.IPHONE_PANEL]
        val mode = IphoneRules.mode(setting, video(ctx), p.hasActions)
        panel.show(service, p, icon(ctx, p.bundle), compact = mode == IphoneRules.Mode.COMPACT, pending = queue.pending)
    }

    /**
     * Spec 031 FR-013: a video plays. Another app is in front, and a media session plays. Without the access to the
     * sessions, another app in front is enough.
     */
    private fun video(ctx: Context): Boolean {
        val front = RemoteState.front.value ?: return false
        if (front == ctx.packageName) return false
        val sessions = runCatching {
            ctx.getSystemService(MediaSessionManager::class.java)
                .getActiveSessions(ComponentName(ctx, NowPlayingListener::class.java))
        }.getOrNull() ?: return true
        return sessions.any { it.playbackState?.state == PlaybackState.STATE_PLAYING }
    }

    /** Plan D6: the notification also goes to the notification list of the TV. */
    private fun post(ctx: Context, p: Panel) {
        val title = listOf(p.app, p.title).filter { it.isNotEmpty() }.joinToString(" · ")
        val text = listOf(p.subtitle, p.message).filter { it.isNotEmpty() }.joinToString("\n")
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_iphone_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .build()
        runCatching { ctx.getSystemService(NotificationManager::class.java).notify(CHANNEL, p.uid.toInt(), n) }
            .onFailure { Log.w(TAG, "post failed: ${it.javaClass.simpleName}") }
    }

    private fun iconFile(ctx: Context, bundle: String) =
        File(File(ctx.filesDir, "iphone-apps"), bundle.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".png")

    fun icon(ctx: Context, bundle: String): Bitmap? =
        iconFile(ctx, bundle).takeIf { it.isFile }?.let { runCatching { BitmapFactory.decodeFile(it.path) }.getOrNull() }

    /**
     * One App Store lookup per app: the name and the icon. The request sends only the bundle id. Gives true when a new
     * icon is on the TV.
     */
    private fun lookup(ctx: Context, apps: SharedPreferences, bundle: String): Boolean {
        val file = iconFile(ctx, bundle)
        if (file.isFile || apps.getBoolean("$bundle#looked", false)) return false
        apps.edit { putBoolean("$bundle#looked", true) }
        val country = Locale.getDefault().country.ifEmpty { "US" }.lowercase()
        val url = "https://itunes.apple.com/lookup?bundleId=${URLEncoder.encode(bundle, "UTF-8")}&country=$country"
        val (name, iconUrl) = runCatching { IphoneRules.parseLookup(fetch(url).decodeToString()) }.getOrNull() ?: run {
            Log.i(TAG, "lookup: no answer for $bundle")
            apps.edit { putBoolean("$bundle#looked", false) }
            return false
        }
        apps.edit { putString(bundle, name) }
        if (iconUrl == null) return false
        return runCatching {
            val bytes = fetch(iconUrl)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return false
            file.parentFile?.mkdirs()
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Log.i(TAG, "icon: $bundle")
            true
        }.onFailure { Log.w(TAG, "icon failed: ${it.javaClass.simpleName}") }.getOrDefault(false)
    }

    private fun fetch(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 5_000
        c.readTimeout = 5_000
        return try {
            c.inputStream.use { it.readBytes() }
        } finally {
            c.disconnect()
        }
    }
}
