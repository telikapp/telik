package io.github.henry753951.airplayremote.mcp

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.media.tv.TvContract.WatchNextPrograms
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import io.github.henry753951.airplayremote.Prefs
import io.github.henry753951.airplayremote.launcher.AppPreviews
import io.github.henry753951.airplayremote.launcher.AppRepository
import io.github.henry753951.airplayremote.launcher.ContinueWatching
import io.github.henry753951.airplayremote.launcher.LauncherActivity
import io.github.henry753951.airplayremote.launcher.TvListings
import io.github.henry753951.airplayremote.library.AppScreen
import io.github.henry753951.airplayremote.library.KinoPubReader
import io.github.henry753951.airplayremote.library.LibraryData
import io.github.henry753951.airplayremote.library.LibraryRules
import io.github.henry753951.airplayremote.library.LibraryStore
import io.github.henry753951.airplayremote.library.ReaderError
import io.github.henry753951.airplayremote.library.WatchEntry
import io.github.henry753951.airplayremote.get
import io.github.henry753951.airplayremote.remote.input.RemoteAccessibilityService

/** The Android side of the library tools (spec 035). [lock] is the lock of the other screen actions. */
internal class TvLibrary(
    private val context: Context,
    private val events: TvEvents,
    private val lock: Any,
    private val sessions: () -> List<MediaController>,
) : LibrarySource {
    private val store = LibraryStore.get(context)

    override fun data(): LibraryData = store.get()
    override fun now() = System.currentTimeMillis()
    override fun forget() = store.update { LibraryData() }
    override fun journalOn() = context.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)[Prefs.WATCH_JOURNAL]
    override fun installed(): Set<String> = AppRepository(context).load().mapTo(HashSet()) { it.packageName }

    override fun watchNext(): List<NextRow> {
        needListings()
        return ContinueWatching.read(context).map {
            NextRow(LibraryRules.entry(it), it.type == WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE && it.positionMillis > 0)
        }
    }

    override fun suggested(): List<WatchEntry> {
        needListings()
        return AppPreviews.read(context).sortedWith(compareBy({ it.packageName }, { -it.weight }))
            .map { WatchEntry(it.packageName, it.title, null, 0L, link = it.intentUri?.let(LibraryRules::shortLink)) }
    }

    private fun needListings() {
        if (!TvListings.granted(context)) throw ToolError("Telik has no TV listings permission (READ_TV_LISTINGS)")
    }

    override fun usage(days: Int): Map<String, Long>? {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        if (mode != AppOpsManager.MODE_ALLOWED) return null
        return context.getSystemService(UsageStatsManager::class.java)
            .queryAndAggregateUsageStats(now() - days * DAY_MS, now()).mapValues { it.value.totalTimeInForeground }
    }

    override fun sync(what: String, full: Boolean, seconds: Int): String = synchronized(lock) {
        val service = RemoteAccessibilityService.instance ?: throw ToolError(NO_ACCESSIBILITY)
        checkFree(service)
        setViewIds(service, true)
        val screen = ServiceScreen(context, service, events)
        val reader = KinoPubReader(screen)
        val deadline = screen.now() + seconds * 1_000L
        val parts = ArrayList<String>()
        try {
            if (what != "series") parts += history(reader, full, deadline)
            if (what != "history") parts += series(reader, deadline)
        } catch (e: ReaderError) {
            throw ToolError((parts + e.message).joinToString("; "), e)
        } finally {
            // Another app in front is the choice of the user: Telik leaves it there.
            if (screen.app() == KinoPubReader.APP) service.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
        }
        parts.joinToString("; ")
    }

    private fun history(reader: KinoPubReader, full: Boolean, deadline: Long): String {
        val old = data()
        val known = if (full) emptySet() else old.history.toSet()
        val r = reader.history(known, deadline)
        store.update { d ->
            d.copy(
                history = (r.items + d.history).distinct().sortedByDescending { it.at },
                historyAt = now(), historyGap = if (full) !r.complete else d.historyGap || !r.complete,
            )
        }
        Log.i(TAG, "history: new=${r.items.size} complete=${r.complete}")
        val note = if (r.complete) "" else " (the time was over: older entries can be missing, call again with full=true and more seconds)"
        return "KinoPub history: ${(r.items - old.history.toSet()).size} new, ${data().history.size} in all$note"
    }

    private fun series(reader: KinoPubReader, deadline: Long): String {
        val r = reader.series(deadline)
        // A part of the list does not remove the rest of the old list.
        store.update { d ->
            val rest = if (r.complete) emptyList() else d.series.filter { s -> r.items.none { it.title == s.title } }
            d.copy(series = r.items + rest, seriesAt = now())
        }
        Log.i(TAG, "series: ${r.items.size} complete=${r.complete}")
        return "KinoPub series: ${r.items.size}${if (r.complete) "" else " (a part: the time was over)"}"
    }

    /** FR-003: the sync takes the screen, so nobody must watch something. */
    private fun checkFree(service: RemoteAccessibilityService) {
        if (!context.getSystemService(PowerManager::class.java).isInteractive) throw ToolError("the TV is in standby: turn it on first (power)")
        val front = service.rootInActiveWindow?.packageName?.toString()
        val busy = sessions().any {
            val s = it.playbackState?.state
            s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING || (s == PlaybackState.STATE_PAUSED && it.packageName == front)
        }
        val ownVideo = front == context.packageName && events.activity?.endsWith(LauncherActivity::class.java.simpleName) == false
        if (busy || ownVideo || front in INPUT_APPS) throw ToolError("something plays on the TV: sync later")
    }

    private companion object {
        const val TAG = "TvLibrary"
        const val DAY_MS = 86_400_000L
        /** The apps that show HDMI and the tuner have no media session. */
        val INPUT_APPS = setOf("com.mediatek.wwtv.tvcenter", "com.google.android.tv", "com.cltv.fast")
    }
}

/** The screen through the accessibility service. Its nodes include those that the screen edge hides. */
private class ServiceScreen(
    private val context: Context,
    private val service: RemoteAccessibilityService,
    private val events: TvEvents,
) : AppScreen {
    private var infos: List<AccessibilityNodeInfo> = emptyList()
    private var before = 0L

    override fun app() = service.rootInActiveWindow?.packageName?.toString()
    override fun now() = SystemClock.elapsedRealtime()

    override fun nodes(): List<UiNode> {
        val found = ArrayList<AccessibilityNodeInfo>()
        val stack = ArrayDeque(listOfNotNull(service.rootInActiveWindow))
        while (stack.isNotEmpty() && found.size < MAX_NODES) {
            val n = stack.removeLast()
            found += n
            for (i in n.childCount - 1 downTo 0) n.getChild(i)?.let(stack::addLast)
        }
        infos = found
        return found.map { it.toUi() }
    }

    override fun launch(pkg: String) {
        before = events.version
        val intent = context.packageManager.getLeanbackLaunchIntentForPackage(pkg) ?: throw ReaderError("$pkg is not on this TV")
        // A new task: without it, KinoPub comes back to its player and plays the last video.
        service.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    }

    override fun click(index: Int): Boolean {
        before = events.version
        return generateSequence(infos.getOrNull(index)) { it.parent }.take(MAX_PARENTS).firstOrNull { it.isClickable }
            ?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }

    override fun scroll(index: Int): Boolean {
        before = events.version
        return infos.getOrNull(index)?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) == true
    }

    override fun back() {
        before = events.version
        service.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
    }

    override fun settle(timeoutMs: Long) {
        events.waitQuiet(before, needChange = true, quietMs = QUIET_MS, timeoutMs = timeoutMs)
        before = events.version
    }

    private companion object {
        const val MAX_NODES = 2_000
        const val MAX_PARENTS = 8
        const val QUIET_MS = 150L
    }
}
