package io.github.henry753951.airplayremote.library

import android.content.Context
import io.github.henry753951.airplayremote.launcher.NowPlayingWatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Feeds [WatchJournal] from the media sessions while the setting is on (spec 035 US3). */
class JournalWatcher(private val context: Context) {
    /** Runs until the caller cancels it. */
    suspend fun run(): Unit = withContext(Dispatchers.Main) {
        val watcher = NowPlayingWatcher(context)
        val writes = Channel<WatchEntry>(Channel.UNLIMITED)
        val journal = WatchJournal { writes.trySend(it) }
        try {
            watcher.start()
            coroutineScope {
                launch(Dispatchers.IO) { for (e in writes) LibraryStore.get(context).journal(e) }
                launch { watcher.current.collect { journal.sample(System.currentTimeMillis(), it) } }
                while (isActive) {
                    delay(TICK_MS)
                    journal.tick(System.currentTimeMillis())
                }
            }
        } finally {
            watcher.stop()
        }
    }

    companion object {
        private const val TICK_MS = 60_000L

        suspend fun clear(context: Context) = withContext(Dispatchers.IO) {
            val store = LibraryStore.get(context)
            if (store.get().journal.isNotEmpty()) store.update { it.copy(journal = emptyList()) }
        }
    }
}
