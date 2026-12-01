package io.github.henry753951.airplayremote.launcher

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import io.github.henry753951.airplayremote.launcher.ui.ReportChange
import io.github.henry753951.airplayremote.launcher.ui.rememberLoaded
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 014: the real composable functions on the Compose runtime, with no UI nodes and no TV. */
class TileStateTest {
    private object NoNodes : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun onClear() = Unit
    }

    /** Composes [content] and gives [block] a function that applies all state changes. */
    private fun compose(content: @Composable () -> Unit, block: suspend (settle: suspend () -> Unit) -> Unit) = runBlocking {
        val clock = BroadcastFrameClock()
        withContext(clock) {
            val recomposer = Recomposer(coroutineContext)
            val runner = launch(start = CoroutineStart.UNDISPATCHED) { recomposer.runRecomposeAndApplyChanges() }
            val composition = Composition(NoNodes, recomposer)
            try {
                composition.setContent(content)
                block {
                    repeat(5) {
                        Snapshot.sendApplyNotifications()
                        repeat(5) { yield() }
                        clock.sendFrame(System.nanoTime())
                        repeat(5) { yield() }
                    }
                }
            } finally {
                composition.dispose()
                recomposer.cancel()
                runner.join()
            }
        }
    }

    @Test
    fun `a new order of the row gives each tile its own art`() {
        var row by mutableStateOf(listOf("a", "b", "c"))
        val shown = HashMap<Int, Pair<String, String?>>()
        compose({
            row.forEachIndexed { i, app ->
                val art = rememberLoaded(app, peek = { null }, load = { "art of $it" })
                shown[i] = app to art.value
            }
        }) { settle ->
            settle()
            assertEquals(listOf("a", "b", "c").map { it to "art of $it" }, (0..2).map { shown[it] })
            row = Recent.pick(listOf(Launch("c", 9, 1), Launch("a", 2, 1), Launch("b", 1, 1)), setOf("a", "b", "c"), emptySet())
            settle()
            assertEquals(listOf("c", "a", "b").map { it to "art of $it" }, (0..2).map { shown[it] })
        }
    }

    @Test
    fun `a tile never shows the art of the earlier app, also from the cache`() {
        var app by mutableStateOf("a")
        val frames = ArrayList<Pair<String, String?>>()
        compose({ frames += app to rememberLoaded(app, peek = { "art of $it" }, load = { null }).value }) { settle ->
            settle()
            app = "b"
            settle()
            assertEquals(setOf("a" to "art of a", "b" to "art of b"), frames.toSet())
        }
    }

    @Test
    fun `a late load and a failed load leave no earlier art`() {
        val slow = CompletableDeferred<String>()
        var app by mutableStateOf("a")
        var shown: String? = "start"
        compose({
            shown = rememberLoaded(app, peek = { null }, load = { k ->
                // A decode does not stop when its coroutine is cancelled.
                if (k == "a") withContext(NonCancellable) { slow.await() } else null
            }).value
        }) { settle ->
            settle()
            app = "b"
            settle()
            slow.complete("art of a")
            settle()
            assertNull(shown)
        }
    }

    @Test
    fun `an update of the app loads its art again`() {
        var tile by mutableStateOf(AppTile("pkg", "App", "Main", updatedMillis = 1))
        var shown: String? = null
        compose({ shown = rememberLoaded(tile.artKey, peek = { null }, load = { "art ${it.updatedMillis}" }).value }) { settle ->
            settle()
            tile = tile.copy(updatedMillis = 2)
            settle()
            assertEquals("art 2", shown)
        }
    }

    @Test
    fun `the art key changes with the activity and the update, not with the label`() {
        val tile = AppTile("pkg", "App", "Main", updatedMillis = 1)
        assertEquals(tile.artKey, tile.copy(label = "Other").artKey)
        assertEquals(3, setOf(tile.artKey, tile.copy(activity = "Alias").artKey, tile.copy(updatedMillis = 2).artKey).size)
    }

    @Test
    fun `a tile in focus reports its new content, a tile without focus does not`() {
        var content by mutableStateOf("a")
        var focused = false
        val reports = ArrayList<String>()
        compose({ ReportChange(content, { focused }) { reports += it } }) { settle ->
            settle()
            content = "b"
            settle()
            assertEquals(emptyList<String>(), reports)
            focused = true
            content = "c"
            settle()
            settle()
            assertEquals(listOf("c"), reports)
        }
    }
}
