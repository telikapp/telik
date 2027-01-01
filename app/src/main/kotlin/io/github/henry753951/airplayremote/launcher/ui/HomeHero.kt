package io.github.henry753951.airplayremote.launcher.ui

import android.content.Context
import androidx.compose.runtime.MutableState
import io.github.henry753951.airplayremote.launcher.PreviewItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Spec 034 FR-019: moves the title ([hero]) and the program ([shelf]) to the item in [focus] in one step, when its
 * picture is ready to draw. Then the programs of the app follow, one every 6 seconds. The caller cancels it on a new focus.
 */
internal suspend fun showHero(
    context: Context,
    focus: FocusInfo?,
    list: List<PreviewItem>,
    hero: MutableState<FocusInfo?>,
    shelf: MutableState<PreviewItem?>,
) {
    val art = focus?.artUri?.takeIf { focus.art != null }
    if (focus?.pkg == null || art != null) {
        // A widget or the top bar has no art of its own (US7): the art of the last app stays, and the title changes now.
        if (art != null) withTimeoutOrNull(HERO_WAIT_MS) { settleArt(context, art, focus.art) }
        hero.value = focus
        if (art != null) return
    }
    val pkg = focus?.pkg ?: return
    val start = list.indexOfFirst { it == shelf.value }
    var next = start + 1
    if (start >= 0) {
        hero.value = focus
        delay(PROGRAM_MS)
    } else {
        // A fast move over the tiles loads nothing, and the tile grows before the large fade starts.
        delay(FOCUS_PAUSE_MS)
        val first = list.firstOrNull()
        val ready = first?.artUri?.let { uri -> withTimeoutOrNull(HERO_WAIT_MS) { settleArt(context, uri, null) } } != null
        hero.value = focus
        if (ready) {
            shelf.value = first
            next = 1
            delay(PROGRAM_MS)
        } else if (shelf.value?.packageName != pkg) {
            shelf.value = null
        }
    }
    while (list.isNotEmpty()) {
        val item = list[next++ % list.size]
        item.artUri?.let { settleArt(context, it, null) }
        shelf.value = item
        delay(PROGRAM_MS)
    }
}

private const val FOCUS_PAUSE_MS = 220L
private const val HERO_WAIT_MS = 700L
private const val PROGRAM_MS = 6_000L
