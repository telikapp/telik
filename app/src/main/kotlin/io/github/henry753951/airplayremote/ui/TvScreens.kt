package io.github.henry753951.airplayremote.ui

import androidx.compose.material.icons.filled.Home
import androidx.activity.compose.BackHandler
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.ui.viewmodel.MainViewModel

// every page knows where Back goes; parents are declared before children
internal enum class TvPage(val parent: TvPage?) {
    HOME(null),
    CAST_GUIDE(HOME), REMOTE_GUIDE(HOME), SPEAKERS(HOME),
    SETTINGS(HOME),
    GENERAL(SETTINGS), VIDEO(SETTINGS), AUDIO(SETTINGS), REMOTE(SETTINGS), POWER(SETTINGS), LAUNCHER(SETTINGS), DIAGNOSTICS(SETTINGS),
    GRAYSCALE(VIDEO),
    LOGS(DIAGNOSTICS), ADVANCED(DIAGNOSTICS)
}

@Composable
internal fun TvRouter(
    viewModel: MainViewModel,
    page: TvPage,
    onPage: (TvPage) -> Unit,
    idle: Boolean,
    covered: Boolean,
    onLocalNetwork: () -> Unit,
    overview: @Composable (onSettings: () -> Unit, focusSettings: Boolean) -> Unit
) {
    // focused row per page, so Back lands where the viewer left
    val focusMemory = remember { mutableStateMapOf<TvPage, Int>() }
    // pages reached from elsewhere (remote settings from the remote guide) go back the way they came
    val trail = remember { mutableStateListOf<TvPage>() }
    var cameFrom by remember { mutableStateOf<TvPage?>(null) }
    // deeper pages arrive from the right, Back returns from the left
    var forward by remember { mutableStateOf(true) }
    val go: (TvPage) -> Unit = {
        trail.add(page)
        cameFrom = page
        forward = true
        onPage(it)
    }
    val back: () -> Unit = {
        val to = trail.removeLastOrNull() ?: page.parent
        if (to != null) {
            cameFrom = page
            forward = false
            onPage(to)
        }
    }
    val memo = { p: TvPage -> focusMemory[p] ?: 0 }
    val saveFocus = { p: TvPage -> { i: Int -> focusMemory[p] = i } }

    // a short slide and fade between levels: enough to show where the viewer went, never long
    // enough to hold up the next key press
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val dir = if (forward) 1 else -1
            (fadeIn(tween(220, delayMillis = 70)) +
                slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { w -> dir * w / 14 })
                .togetherWith(
                    fadeOut(tween(150)) +
                        slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { w -> -dir * w / 24 }
                )
        },
        label = "page"
    ) { target ->
        // Exiting pages remain composed for the animation but must not accept focus or keys.
        Box(Modifier.fillMaxSize().focusProperties {
            onEnter = { if (target != page) cancelFocusChange() }
        }.focusGroup().onPreviewKeyEvent { target != page }) {
            when (target) {
                TvPage.HOME -> if (idle) {
                    // FR-019: the Home screen is the start page; MainScreen closes this screen soon
                    LaunchedEffect(Unit) { trail.clear() }
                    Box(Modifier.fillMaxSize().telikBackdrop())
                } else {
                    BackHandler { viewModel.disconnectSession() }
                    overview({ go(TvPage.SETTINGS) }, cameFrom == TvPage.SETTINGS)
                }
                TvPage.CAST_GUIDE -> TvCastGuide(viewModel, back, go)
                TvPage.REMOTE_GUIDE -> TvRemoteGuide(viewModel, back, go)
                TvPage.SPEAKERS -> TvSubPage(stringResource(R.string.speaker_title), back) { HomePodScreen(onLocalNetwork) }
                TvPage.SETTINGS -> TvRootSettings(viewModel, memo(target), saveFocus(target), back, go)
                TvPage.GENERAL, TvPage.VIDEO, TvPage.AUDIO, TvPage.REMOTE, TvPage.POWER, TvPage.LAUNCHER, TvPage.DIAGNOSTICS ->
                    TvCategory(viewModel, target, memo(target), saveFocus(target), back, go)
                TvPage.GRAYSCALE -> TvGrayscaleScreen(back)
                TvPage.ADVANCED -> TvSubPage(stringResource(R.string.tv_advanced), back) { SettingsScreen(viewModel) }
                TvPage.LOGS -> TvSubPage(stringResource(R.string.tab_logs), back) { LogsScreen(viewModel) }
            }
        }
    }
}

@Composable
internal fun AirPlayMark(height: Dp, tint: Color) {
    // drawable is 96x80
    Icon(painterResource(R.drawable.airplay_mark), null, Modifier.size(height * 1.2f, height), tint = tint)
}

@Composable
internal fun TvSubPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(TvBg).padding(horizontal = 48.dp, vertical = 32.dp)) {
        Text(title, color = TvText, fontSize = 28.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(12.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}
