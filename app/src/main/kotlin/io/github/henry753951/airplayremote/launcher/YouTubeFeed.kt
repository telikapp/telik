package io.github.henry753951.airplayremote.launcher

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** One video of a channel feed (spec 031). [published] is ISO 8601, so it sorts as text. */
data class YtVideo(
    val id: String,
    val channelId: String,
    val title: String,
    val published: String,
    val short: Boolean = false,
)

/** The pure logic of spec 031: input lines, feeds, channel pages and the YouTube shelf. Unit tests in `YouTubeSubsTest`. */
object YouTubeSubs {
    /** The YouTube apps for TVs. Their preview channels are regional picks, not picks of the account (spec 031). */
    val PACKAGES = setOf("com.google.android.youtube.tv", "com.google.android.youtube.googletv")
    const val MAX_CHANNELS = 200
    const val PER_CHANNEL = 2

    private val CHANNEL_ID = Regex("UC[A-Za-z0-9_-]{22}")
    private val HANDLE = Regex("""(?:^|[\s,;/])@([A-Za-z0-9][A-Za-z0-9._-]{2,29})""")
    private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
    private val ENTRY = Regex("<entry>(.*?)</entry>", RegexOption.DOT_MATCHES_ALL)

    fun isChannelId(s: String) = CHANNEL_ID.matches(s)

    /**
     * Channel ids and `@handles` from free text (FR-003): ids, channel links, handles, rows of `subscriptions.csv` of
     * Google Takeout. A line with an id gives its ids only, so a handle in a channel title does not count.
     */
    fun parseInput(text: String): List<String> {
        val out = LinkedHashMap<String, String>()
        for (line in text.lineSequence()) {
            val ids = CHANNEL_ID.findAll(line).map { it.value }.toList()
            val found = ids.ifEmpty { HANDLE.findAll(line).map { "@" + it.groupValues[1] }.toList() }
            // Ids are case-sensitive; handles are not.
            for (e in found) e.trimEnd('.').let { v -> out.putIfAbsent(if (ids.isEmpty()) v.lowercase() else v, v) }
        }
        return out.values.take(MAX_CHANNELS)
    }

    /** The videos of one channel feed `feeds/videos.xml?channel_id=` (FR-004). Bad entries are skipped. */
    fun parseFeed(xml: String): List<YtVideo> = ENTRY.findAll(xml).mapNotNull { m ->
        val e = m.groupValues[1]
        val id = tag(e, "yt:videoId")?.takeIf { VIDEO_ID.matches(it) } ?: return@mapNotNull null
        val channel = tag(e, "yt:channelId")?.takeIf { CHANNEL_ID.matches(it) } ?: return@mapNotNull null
        val title = tag(e, "title")?.let(::unescape)?.trim().orEmpty()
        val published = tag(e, "published").orEmpty()
        val link = Regex("""<link rel="alternate" href="([^"]+)"""").find(e)?.groupValues?.get(1).orEmpty()
        YtVideo(id, channel, title, published, short = link.contains("/shorts/"))
    }.toList()

    /** The channel id on the page of a handle (FR-004). */
    fun channelIdFromPage(html: String): String? =
        sequenceOf(
            Regex("""<link rel="canonical" href="https://www\.youtube\.com/channel/(UC[A-Za-z0-9_-]{22})""""),
            Regex("""<meta property="og:url" content="https://www\.youtube\.com/channel/(UC[A-Za-z0-9_-]{22})""""),
            Regex(""""externalId":"(UC[A-Za-z0-9_-]{22})""""),
        ).firstNotNullOfOrNull { it.find(html)?.groupValues?.get(1) }

    /** Newest first, no Shorts, at most [PER_CHANNEL] of one channel, at most [max] (FR-002, FR-005). */
    fun pick(videos: List<YtVideo>, max: Int = AppPreviews.PER_APP): List<YtVideo> {
        val perChannel = HashMap<String, Int>()
        return videos.asSequence()
            .filter { !it.short && it.title.isNotBlank() }
            .sortedByDescending { it.published }
            .distinctBy { it.id }
            .filter { v -> (perChannel[v.channelId] ?: 0).let { n -> perChannel[v.channelId] = n + 1; n < PER_CHANNEL } }
            .take(max)
            .toList()
    }

    /**
     * The shelf map without the preview programs of YouTube (FR-001) and with the subscription videos for each installed
     * YouTube app. A YouTube app with no videos is left out, so `AppPreviews.withWatchNext` gives it Watch Next (FR-002).
     */
    fun shelf(previews: Map<String, List<PreviewItem>>, videos: List<YtVideo>, installed: Set<String>): Map<String, List<PreviewItem>> {
        val picked = pick(videos)
        val subs = if (picked.isEmpty()) emptyMap() else
            PACKAGES.filter { it in installed }.associateWith { pkg -> picked.map { toPreview(pkg, it) } }
        return previews.filterKeys { it !in PACKAGES } + subs
    }

    fun toPreview(pkg: String, v: YtVideo) = PreviewItem(
        packageName = pkg,
        title = v.title,
        // PosterCache.maxRes gives the 1280x720 sibling of this link for the large backdrop.
        artUri = "https://i.ytimg.com/vi/${v.id}/hqdefault.jpg",
        intentUri = "intent://www.youtube.com/watch?v=${v.id}#Intent;scheme=https;package=$pkg;end",
        weight = 0,
    )

    private fun tag(s: String, name: String): String? =
        Regex("<$name>([^<]*)</$name>").find(s)?.groupValues?.get(1)

    fun unescape(s: String): String = Regex("&(#x[0-9A-Fa-f]+|#[0-9]+|amp|lt|gt|quot|apos);").replace(s) { m ->
        when (val g = m.groupValues[1]) {
            "amp" -> "&"; "lt" -> "<"; "gt" -> ">"; "quot" -> "\""; "apos" -> "'"
            else -> runCatching {
                val cp = if (g.startsWith("#x")) g.drop(2).toInt(16) else g.drop(1).toInt()
                String(Character.toChars(cp))
            }.getOrDefault(m.value)
        }
    }

    /**
     * True when the feeds must be read again: the last good read is older than [staleMs], and the last try is older
     * than [retryMs]. A TV that starts before its network gets the videos on the next visit of Home.
     */
    fun isDue(now: Long, fetched: Long, tried: Long, staleMs: Long, retryMs: Long): Boolean =
        now - fetched !in 0 until staleMs && now - tried !in 0 until retryMs

    fun videosToJson(videos: List<YtVideo>): JSONArray = JSONArray().apply {
        videos.forEach { v ->
            put(JSONObject().put("id", v.id).put("c", v.channelId).put("t", v.title).put("p", v.published).put("s", v.short))
        }
    }

    fun videosFromJson(a: JSONArray?): List<YtVideo> = (0 until (a?.length() ?: 0)).mapNotNull { i ->
        val o = a!!.optJSONObject(i) ?: return@mapNotNull null
        val id = o.optString("id").takeIf { VIDEO_ID.matches(it) } ?: return@mapNotNull null
        YtVideo(id, o.optString("c"), o.optString("t"), o.optString("p"), o.optBoolean("s"))
    }
}

/**
 * The subscription list of spec 031 and the cache of the last videos. The list and the resolved handles live in
 * private preferences; the videos in a private file. The feeds are public: no account and no key (FR-004).
 */
object YouTubeFeed {
    private const val TAG = "YouTubeFeed"
    private const val PREFS = "youtube"
    private const val KEY_CHANNELS = "channels"
    private const val CACHE = "youtube_feed.json"
    const val STALE_MS = 3 * 60 * 60_000L
    private const val RETRY_MS = 5 * 60_000L
    private const val KEEP_PER_CHANNEL = 4
    private const val PAGE_LIMIT = 4 shl 20

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    /** The last try, also a failed one. Guarded by [lock]. */
    private var tried = 0L
    private val _updates = MutableStateFlow(0L)
    /** Changes after each refresh or list change: Home reads the videos again. */
    val updates: StateFlow<Long> = _updates

    data class Status(val channels: List<String>, val resolved: Int, val videos: Int, val fetchedMillis: Long)

    fun channels(context: Context): List<String> =
        prefs(context).getString(KEY_CHANNELS, null).orEmpty().lines().filter { it.isNotBlank() }

    /** Saves the list and refreshes the feeds at once (FR-005). Gives the saved list. */
    fun setChannels(context: Context, list: List<String>): List<String> {
        val app = context.applicationContext
        val clean = YouTubeSubs.parseInput(list.joinToString("\n"))
        prefs(app).edit { putString(KEY_CHANNELS, clean.joinToString("\n")) }
        Log.i(TAG, "list saved: ${clean.size} channels")
        _updates.update { it + 1 }
        scope.launch { refresh(app) }
        return clean
    }

    /** The cached videos of the channels in the list. */
    fun videos(context: Context): List<YtVideo> {
        val ids = ids(context).toSet()
        if (ids.isEmpty()) return emptyList()
        return YouTubeSubs.videosFromJson(readCache(context)?.optJSONArray("videos")).filter { it.channelId in ids }
    }

    fun status(context: Context): Status {
        val list = channels(context)
        val cache = readCache(context)
        return Status(list, ids(context).size, videos(context).size, cache?.optLong("fetched") ?: 0L)
    }

    /** Refreshes in the background when the cache is older than [STALE_MS] (FR-005). */
    fun refreshIfStale(context: Context, now: Long = System.currentTimeMillis()) {
        val app = context.applicationContext
        scope.launch {
            if (channels(app).isEmpty()) return@launch
            // The check is in the lock: two visits of Home in a row read the feeds once.
            lock.withLock {
                val fetched = readCache(app)?.optLong("fetched") ?: 0L
                if (YouTubeSubs.isDue(now, fetched, tried, STALE_MS, RETRY_MS)) load(app)
            }
        }
    }

    suspend fun refresh(context: Context) = lock.withLock { load(context.applicationContext) }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun load(app: Context) {
        tried = System.currentTimeMillis()
        val entries = channels(app)
        val cache = readCache(app)
        val old = YouTubeSubs.videosFromJson(cache?.optJSONArray("videos")).groupBy { it.channelId }
        val ids = entries.mapNotNull { e -> if (YouTubeSubs.isChannelId(e)) e else resolve(app, e) }.distinct()
        val io = Dispatchers.IO.limitedParallelism(4)
        val failed = java.util.concurrent.atomic.AtomicInteger()
        val videos = coroutineScope {
            ids.map { id ->
                async(io) {
                    val fresh = runCatching { feed(id) }.getOrNull()
                    if (fresh == null) { failed.incrementAndGet(); old[id].orEmpty() }
                    else fresh.filter { !it.short }.sortedByDescending { it.published }.take(KEEP_PER_CHANNEL)
                }
            }.awaitAll().flatten()
        }
        // Without one good answer the read failed: the cache keeps its age.
        val good = ids.size > failed.get()
        val fetched = if (good) System.currentTimeMillis() else cache?.optLong("fetched") ?: 0L
        writeCache(app, JSONObject().put("fetched", fetched).put("videos", YouTubeSubs.videosToJson(videos)))
        // Counts only: no channel names or titles in the log (FR-008).
        Log.i(TAG, "refreshed: ${ids.size}/${entries.size} channels, ${videos.size} videos, $failed failed")
        _updates.update { it + 1 }
    }

    /** The id of a handle: once from the channel page, then from the preferences (FR-004). */
    private fun resolve(context: Context, handle: String): String? {
        val key = "id_" + handle.lowercase()
        prefs(context).getString(key, null)?.let { return it }
        val name = handle.removePrefix("@")
        val id = runCatching {
            get("https://www.youtube.com/@" + java.net.URLEncoder.encode(name, "UTF-8"))?.use { s ->
                YouTubeSubs.channelIdFromPage(readText(s, PAGE_LIMIT))
            }
        }.getOrNull() ?: return null
        prefs(context).edit { putString(key, id) }
        return id
    }

    private fun ids(context: Context): List<String> {
        val p = prefs(context)
        return channels(context).mapNotNull { e -> if (YouTubeSubs.isChannelId(e)) e else p.getString("id_" + e.lowercase(), null) }.distinct()
    }

    private fun feed(id: String): List<YtVideo>? =
        get("https://www.youtube.com/feeds/videos.xml?channel_id=$id")?.use { YouTubeSubs.parseFeed(readText(it, 1 shl 20)) }

    private fun get(url: String): InputStream? = (URL(url).openConnection() as HttpURLConnection).run {
        connectTimeout = 5_000
        readTimeout = 8_000
        instanceFollowRedirects = true
        // Skips the consent page of the channel pages.
        setRequestProperty("Cookie", "SOCS=CAI")
        setRequestProperty("Accept-Language", "en")
        if (responseCode !in 200..299) {
            Log.w(TAG, "http $responseCode")
            disconnect(); null
        } else inputStream
    }

    private fun readText(s: InputStream, limit: Int): String {
        val buf = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(16 * 1024)
        while (buf.size() < limit) {
            val n = s.read(chunk)
            if (n < 0) break
            buf.write(chunk, 0, n)
        }
        return buf.toString("UTF-8")
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun readCache(context: Context): JSONObject? =
        runCatching { JSONObject(File(context.filesDir, CACHE).readText()) }.getOrNull()

    private fun writeCache(context: Context, json: JSONObject) {
        val f = File(context.filesDir, CACHE)
        val tmp = File(context.filesDir, "$CACHE.tmp")
        runCatching { tmp.writeText(json.toString()); tmp.renameTo(f) }
            .onFailure { Log.w(TAG, "cache write failed: ${it.javaClass.simpleName}") }
    }
}
