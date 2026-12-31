package io.github.henry753951.airplayremote.ui

import androidx.compose.ui.geometry.Offset
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.henry753951.airplayremote.remote.RemoteState
import io.github.henry753951.airplayremote.Prefs
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.ui.viewmodel.MainViewModel
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas

@Composable
@StringRes
internal fun remoteStatus(viewModel: MainViewModel): Int {
    val enabled by viewModel.pref(Prefs.REMOTE_ENABLED).collectAsState()
    val status by RemoteState.status.collectAsState()
    val connected by RemoteState.connected.collectAsState()
    return when {
        !enabled -> R.string.tv_state_off
        // connected tracks a live remote; paired is only the one-off pairing signal
        status == "running" && connected -> R.string.tv_state_connected
        status == "running" -> R.string.tv_state_ready
        status == "starting" -> R.string.tv_state_starting
        status == "waiting" -> R.string.tv_state_waiting_network
        status == "error" -> R.string.tv_state_error
        else -> R.string.tv_state_stopped
    }
}

// ---- home ----

@Composable
private fun TvCastArt() {
    Box(Modifier.size(TV_ART_SIZE), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val w = 1.5.dp.toPx()
            listOf(78.dp to 0.16f, 122.dp to 0.09f, 166.dp to 0.05f).forEach { ring ->
                drawCircle(TvText.copy(alpha = ring.second), radius = ring.first.toPx(), center = c, style = Stroke(width = w))
            }
        }
        AirPlayMark(72.dp, TvText)
    }
}

@Composable
private fun TvRemoteArt(enabled: Boolean) {
    val tint = TvText.copy(alpha = if (enabled) 0.85f else 0.35f)
    Canvas(Modifier.size(width = 134.dp, height = 320.dp)) {
        val w = 2.dp.toPx()
        val body = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
        drawRoundRect(
            tint, topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2), size = body,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width / 2.6f), style = Stroke(width = w)
        )
        val cx = size.width / 2
        // touch surface, then two rows of buttons, like the remote on the viewer's phone
        drawCircle(tint, radius = size.width * 0.32f, center = androidx.compose.ui.geometry.Offset(cx, size.height * 0.24f), style = Stroke(width = w))
        drawCircle(tint.copy(alpha = tint.alpha * 0.6f), radius = size.width * 0.07f, center = androidx.compose.ui.geometry.Offset(cx, size.height * 0.24f))
        val r = size.width * 0.11f
        listOf(0.52f, 0.66f).forEach { y ->
            listOf(0.32f, 0.68f).forEach { x ->
                drawCircle(tint, radius = r, center = androidx.compose.ui.geometry.Offset(size.width * x, size.height * y), style = Stroke(width = w))
            }
        }
    }
}

// ---- guides: how to start from the phone, since casting always begins there ----

@Composable
private fun TvGuidePage(
    title: String,
    lead: String,
    steps: List<String>,
    note: String?,
    actions: List<Pair<String, () -> Unit>>,
    onBack: () -> Unit,
    art: @Composable () -> Unit
) {
    BackHandler(onBack = onBack)
    val first = remember { FocusRequester() }
    var reading by remember { mutableStateOf(false) }
    // the fine print lives one level down, so the page itself always fits the screen
    val allActions = if (note != null) actions + (stringResource(R.string.tv_more_info) to { reading = true }) else actions
    // keyed on the count: turning the remote on removes the focused button, so land on the new first one
    LaunchedEffect(allActions.size) { if (allActions.isNotEmpty()) first.requestFocusUntilLanded() }
    Row(Modifier.fillMaxSize().background(TvBackdrop).padding(start = TV_EDGE_START, end = TV_EDGE_END)) {
        Column(
            Modifier
                .weight(1f - TV_ART_WEIGHT)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(top = 48.dp, bottom = 32.dp, end = 40.dp)
        ) {
            Text(title, color = TvText, fontSize = 36.sp, lineHeight = 44.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(12.dp))
            Text(lead, color = TvMuted, fontSize = 18.sp, lineHeight = 27.sp)
            Spacer(Modifier.height(20.dp))
            steps.forEachIndexed { i, step ->
                Row(Modifier.padding(bottom = 12.dp)) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).border(1.5.dp, TvText.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${i + 1}", color = TvText, fontSize = 15.sp)
                    }
                    Spacer(Modifier.width(18.dp))
                    Text(step, color = TvText, fontSize = 18.sp, lineHeight = 26.sp, modifier = Modifier.padding(top = 1.dp))
                }
            }
            if (allActions.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    allActions.forEachIndexed { i, action ->
                        TvPill(action.first, action.second, if (i == 0) Modifier.focusRequester(first) else Modifier)
                    }
                }
            }
        }
        Box(Modifier.weight(TV_ART_WEIGHT).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(TV_ART_SIZE), contentAlignment = Alignment.Center) { art() }
        }
    }
    if (reading && note != null) TvInfoDialog(title, note) { reading = false }
}

@Composable
internal fun TvCastGuide(viewModel: MainViewModel, onBack: () -> Unit, go: (TvPage) -> Unit) {
    val serverName by viewModel.pref(Prefs.SERVER_NAME).collectAsState()
    TvGuidePage(
        title = stringResource(R.string.tv_cast_guide_title),
        lead = stringResource(R.string.tv_cast_guide_lead),
        steps = listOf(
            stringResource(R.string.tv_cast_step_open),
            stringResource(R.string.tv_cast_step_mirror),
            stringResource(R.string.tv_cast_step_pick, serverName),
        ),
        note = stringResource(R.string.tv_cast_note_mac),
        actions = listOf(stringResource(R.string.tv_cast_guide_rename) to { go(TvPage.GENERAL) }),
        onBack = onBack,
        art = { TvCastArt() }
    )
}

@Composable
internal fun TvRemoteGuide(viewModel: MainViewModel, onBack: () -> Unit, go: (TvPage) -> Unit) {
    val serverName by viewModel.pref(Prefs.SERVER_NAME).collectAsState()
    val enabled by viewModel.pref(Prefs.REMOTE_ENABLED).collectAsState()
    val turnOn = stringResource(R.string.tv_remote_turn_on)
    val settings = stringResource(R.string.tv_remote_guide_settings)
    TvGuidePage(
        title = stringResource(R.string.tv_remote_guide_title),
        lead = stringResource(if (enabled) R.string.tv_remote_guide_lead else R.string.tv_remote_guide_off),
        steps = listOf(
            stringResource(R.string.tv_remote_step_open),
            stringResource(R.string.tv_remote_step_pick, serverName),
            stringResource(R.string.tv_remote_step_code),
        ),
        note = stringResource(R.string.tv_remote_guide_note),
        actions = if (enabled) {
            listOf(settings to { go(TvPage.REMOTE) })
        } else {
            listOf(turnOn to { viewModel.set(Prefs.REMOTE_ENABLED, true) }, settings to { go(TvPage.REMOTE) })
        },
        onBack = onBack,
        art = { TvRemoteArt(enabled) }
    )
}

// ---- settings building blocks ----
