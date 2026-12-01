package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

/** One state for each key: `produceState` keeps the value of the earlier key. */
@Composable
internal fun <K : Any, V : Any> rememberLoaded(key: K?, peek: (K) -> V?, load: suspend (K) -> V?): State<V?> {
    val state = remember(key) { mutableStateOf(key?.let(peek)) }
    LaunchedEffect(key) {
        if (key != null && state.value == null) state.value = load(key)
    }
    return state
}

/** A row that changes its order sends no focus event to the tile that keeps the focus. */
@Composable
internal fun <T> ReportChange(content: T, focused: () -> Boolean, report: (T) -> Unit) {
    LaunchedEffect(content) { if (focused()) report(content) }
}
