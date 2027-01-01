package io.github.henry753951.airplayremote.library

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** What Telik keeps between the calls. [historyAt] and [seriesAt] are the times of the last syncs. */
data class LibraryData(
    val history: List<WatchEntry> = emptyList(),
    val historyAt: Long = 0L,
    val historyGap: Boolean = false,
    val series: List<SeriesEntry> = emptyList(),
    val seriesAt: Long = 0L,
    val journal: List<WatchEntry> = emptyList(),
)

/** The JSON of [LibraryData]. Pure, with unit tests. */
object LibraryFormat {
    fun write(d: LibraryData): String = JSONObject()
        .put("history", JSONArray(d.history.map(::json))).put("historyAt", d.historyAt).put("historyGap", d.historyGap)
        .put("series", JSONArray(d.series.map { JSONObject().put("title", it.title).put("unwatched", it.unwatched) }))
        .put("seriesAt", d.seriesAt)
        .put("journal", JSONArray(d.journal.map(::json)))
        .toString()

    fun read(text: String): LibraryData {
        val o = JSONObject(text)
        return LibraryData(
            entries(o.optJSONArray("history")), o.optLong("historyAt"), o.optBoolean("historyGap"),
            objects(o.optJSONArray("series")).map { SeriesEntry(it.getString("title"), if (it.has("unwatched")) it.getInt("unwatched") else null) },
            o.optLong("seriesAt"),
            entries(o.optJSONArray("journal")),
        )
    }

    private fun json(e: WatchEntry) = JSONObject().put("app", e.app).put("title", e.title).put("part", e.part).put("at", e.at)
        .put("pos", e.positionMs).put("len", e.durationMs).put("link", e.link)

    private fun entries(a: JSONArray?) = objects(a).map {
        fun s(k: String) = if (it.has(k)) it.getString(k) else null
        WatchEntry(it.getString("app"), it.getString("title"), s("part"), it.getLong("at"), it.optLong("pos"), it.optLong("len"), s("link"))
    }

    private fun objects(a: JSONArray?): List<JSONObject> = if (a == null) emptyList() else (0 until a.length()).map(a::getJSONObject)
}

/** The library file on the TV, out of backups (spec 035 FR-007). The log never has a title. */
class LibraryStore private constructor(dir: File) {
    private val file = AtomicFile(File(dir, "library.json"))
    private var cached: LibraryData? = null

    @Synchronized
    fun get(): LibraryData = cached ?: load().also { cached = it }

    @Synchronized
    fun update(change: (LibraryData) -> LibraryData) {
        val next = change(get()).let { it.copy(history = it.history.take(MAX_HISTORY), journal = it.journal.takeLast(MAX_JOURNAL)) }
        cached = next
        runCatching {
            val out = file.startWrite()
            out.write(LibraryFormat.write(next).toByteArray())
            file.finishWrite(out)
        }.onFailure { Log.w(TAG, "write failed: ${it.javaClass.simpleName}") }
    }

    /** One entry for each view: the same start time replaces the old one. */
    fun journal(e: WatchEntry) = update { d -> d.copy(journal = d.journal.filter { it.app != e.app || it.at != e.at } + e) }

    private fun load(): LibraryData {
        if (!file.baseFile.exists()) return LibraryData()
        return runCatching { LibraryFormat.read(String(file.readFully())) }
            .onFailure { Log.w(TAG, "read failed: ${it.javaClass.simpleName}") }.getOrDefault(LibraryData())
    }

    companion object {
        private const val TAG = "LibraryStore"
        private const val MAX_HISTORY = 5_000
        private const val MAX_JOURNAL = 2_000
        @Volatile private var instance: LibraryStore? = null

        fun get(context: Context): LibraryStore = instance ?: synchronized(this) {
            instance ?: LibraryStore(context.applicationContext.noBackupFilesDir).also { instance = it }
        }
    }
}
