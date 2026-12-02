package io.github.henry753951.airplayremote.ancs

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.content.edit
import io.github.henry753951.airplayremote.Prefs
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.get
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
    private const val SHOW_MS = 8_000L
    private const val ACTION_MS = 30_000L
    /** The names of the apps that showed a notification, by bundle id. The settings list them (FR-005). */
    const val APPS = "iphone_apps"

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val queue = PanelQueue()
    private val panel = NotificationPanel { uid, positive -> onKey(uid, positive) }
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
        IphoneLink.start(ctx, this)
    }

    fun stop() {
        IphoneLink.stop()
        NotificationStore.clearIphone()
        shown.clear()
        main.post {
            main.removeCallbacks(close)
            queue.clear()
            panel.hide()
        }
    }

    override fun onNotification(n: Ancs.Notification, actions: Boolean) {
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
            if (lookup(ctx, apps, n.app)) main.post { if (queue.current?.bundle == n.app) refresh() }
        }
        post(ctx, p)
        NotificationStore.addIphone(
            StoredNotification("iphone:${p.uid}", p.uid, p.bundle, p.app, p.title, p.message, System.currentTimeMillis()),
        )
        main.post {
            if (queue.offer(p)) showCurrent()
        }
    }

    override fun onRemoved(uid: Long) {
        NotificationStore.removeIphone(uid)
        app?.getSystemService(NotificationManager::class.java)?.cancel(CHANNEL, uid.toInt())
        main.post { if (queue.remove(uid)) showNext() }
    }

    /** US5: OK on a card of the list. The negative action clears the notification on the iPhone too. */
    fun dismiss(uid: Long) {
        IphoneLink.action(uid, false)
        onRemoved(uid)
    }

    private fun onKey(uid: Long, positive: Boolean) {
        IphoneLink.action(uid, positive)
        if (queue.current?.uid == uid) showNext()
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
            if (p != null) queue.clear()
            return
        }
        panel.show(service, p, ctx?.let { icon(it, p.bundle) })
        main.postDelayed(close, if (p.hasActions) ACTION_MS else SHOW_MS)
    }

    /** Draws the current panel again and keeps its time on the screen. */
    private fun refresh() {
        val p = queue.current ?: return
        val service = RemoteAccessibilityService.instance ?: return
        panel.show(service, p, app?.let { icon(it, p.bundle) })
    }

    /** Plan D6: the notification also goes to the notification list of the TV. */
    private fun post(ctx: Context, p: Panel) {
        val title = listOf(p.app, p.title).filter { it.isNotEmpty() }.joinToString(" · ")
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_iphone_notification)
            .setContentTitle(title)
            .setContentText(p.message)
            .setStyle(Notification.BigTextStyle().bigText(p.message))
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
