package io.github.henry753951.airplayremote.launcher.ui

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.launcher.NowPlaying
import io.github.henry753951.airplayremote.sleep.SleepTimer
import kotlinx.coroutines.delay

/** Between two tracks a player can have no title for a moment. The tile stays for this time, so it keeps the focus. */
private const val LINGER_MS = 1_500L
private const val PROGRESS_MS = 5_000L

@Composable
internal fun rememberLingering(np: NowPlaying?): State<NowPlaying?> = produceState(np, np) {
    if (np == null) delay(LINGER_MS)
    value = np
}

/** Spec 034 US4: the artwork, the title and the progress of the media that plays. OK is play or pause. */
@Composable
internal fun PlayingTile(np: NowPlaying, fancy: Boolean, onFocused: (FocusInfo) -> Unit, onPlayPause: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val info = FocusInfo(np.title, np.subtitle, widget = Widget.PLAYING)
    ReportChange(info, { focused }, onFocused)
    val progress by produceState(WidgetRules.progress(np, 0), np) {
        val start = SystemClock.elapsedRealtime()
        while (true) {
            value = WidgetRules.progress(np, SystemClock.elapsedRealtime() - start)
            if (!np.playing || value == null) break
            delay(PROGRESS_MS)
        }
    }
    FocusTile(
        fancy, Modifier.onFocusChanged { focused = it.hasFocus }.size(TileW, TileH), false, { onFocused(info) }, onPlayPause, null, grow = FocusGrow,
    ) {
        Box(Modifier.fillMaxSize().background(MusicFace)) {
            val art = np.art
            if (art != null) {
                val image = remember(art) { art.asImageBitmap() }
                Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Default.MusicNote, null, Modifier.align(Alignment.Center).size(36.dp), tint = Color.White.copy(alpha = 0.7f))
            }
            Box(Modifier.fillMaxSize().background(TitleScrim))
            Icon(
                if (np.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                stringResource(if (np.playing) R.string.home_np_pause else R.string.home_np_play),
                Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape).padding(4.dp),
                tint = Color.White,
            )
            Text(
                np.title, Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 9.dp), color = Color.White,
                fontSize = TvType.Caption, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            progress?.let {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.25f)))
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(it).height(4.dp).background(Color.White))
            }
        }
    }
}

/** Spec 034 US5: the minutes to standby. OK is the next choice, as on the control of the top bar. */
@Composable
internal fun SleepTile(end: Long, fancy: Boolean, onFocused: (FocusInfo) -> Unit, onSleep: () -> Unit) {
    val left = rememberSleepMinutes(end) ?: return
    val title = stringResource(R.string.sleep_title)
    val (a, b, c) = SleepTimer.CHOICES
    val info = FocusInfo(title, stringResource(R.string.sleep_hint, a, b, c), widget = Widget.SLEEP)
    FocusTile(fancy, Modifier.size(TileW, TileH), false, { onFocused(info) }, onSleep, null, grow = FocusGrow) {
        Row(
            Modifier.fillMaxSize().background(WidgetFace).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        ) {
            WidgetRing(WidgetRules.sleepDial(left), TimerOrange, Icons.Default.Bedtime, title, 56.dp)
            Column {
                Text("$left", color = Color.White, fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Text(stringResource(R.string.sleep_unit), color = Color.White.copy(alpha = 0.7f), fontSize = TvType.Caption, maxLines = 1)
            }
        }
    }
}

/** The minutes until [end], new at each minute. Null without a timer. */
@Composable
internal fun rememberSleepMinutes(end: Long?): Int? {
    val left by produceState(end?.let { SleepTimer.minutesLeft(it, SystemClock.elapsedRealtime()) }, end) {
        while (true) {
            val now = SystemClock.elapsedRealtime()
            value = end?.let { SleepTimer.minutesLeft(it, now) }
            delay(SleepTimer.nextMinuteIn(end ?: break, now))
        }
    }
    return left
}

private val MusicFace = Brush.linearGradient(listOf(Color(0xFF7A3B69), Color(0xFF2B1B3D)))
private val TitleScrim = Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))
private val TimerOrange = Color(0xFFFF9F0A)
