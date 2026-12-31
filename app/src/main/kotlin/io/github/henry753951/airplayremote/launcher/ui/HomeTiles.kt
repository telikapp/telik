package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.width
import io.github.henry753951.airplayremote.launcher.WatchNextItem
import io.github.henry753951.airplayremote.launcher.Ambient
import io.github.henry753951.airplayremote.launcher.Recent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import io.github.henry753951.airplayremote.ui.accent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Input
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.key
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.launcher.AppTile
import io.github.henry753951.airplayremote.launcher.Favorites
import androidx.compose.ui.graphics.asImageBitmap
import io.github.henry753951.airplayremote.launcher.TelikStatus
import io.github.henry753951.airplayremote.audiooutput.SpeakerOutputState
import io.github.henry753951.airplayremote.headphones.HeadphonesStatus
import io.github.henry753951.airplayremote.runtime.AirPlayService.ServerState
import io.github.henry753951.airplayremote.ui.TelikGlyph
import io.github.henry753951.airplayremote.ui.TvHomeEntry

@Composable
internal fun RowTitle(text: String?) {
    if (text == null) return
    Text(
        text, Modifier.padding(start = SafeH, top = 6.dp, bottom = 2.dp),
        color = Color.White.copy(alpha = 0.75f), fontSize = TvType.Headline, fontWeight = FontWeight.Medium,
    )
}

/** One row of tiles. Space above and below fits the focus growth and the label (HIG: 100 pt rows). */
@Composable
internal fun TileRow(
    index: Int,
    tops: MutableMap<Int, Int>,
    onFocus: (Int) -> Unit,
    scrollable: Boolean = true,
    /** Runs on Up. False: the normal focus search goes on. */
    onUp: () -> Boolean = { false },
    content: @Composable () -> Unit,
) {
    val mod = Modifier.fillMaxWidth()
        .onPlaced { tops[index] = it.positionInParent().y.toInt() }
        .onFocusChanged { if (it.hasFocus) onFocus(index) }
        .onPreviewKeyEvent { it.type == KeyEventType.KeyDown && it.key == Key.DirectionUp && onUp() }
        .then(if (scrollable) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
    Row(mod.padding(horizontal = SafeH).padding(top = 12.dp, bottom = 26.dp), horizontalArrangement = Arrangement.spacedBy(Gap)) {
        content()
    }
}

/** The name of a favorite for the title of its menu. */
@Composable
internal fun favoriteTitle(key: String, state: HomeState): String = when {
    key.startsWith(Favorites.APP) -> state.editTiles.firstOrNull { it.packageName == key.removePrefix(Favorites.APP) }?.label
    key.startsWith(Favorites.INPUT) -> state.inputs.firstOrNull { it.id == key.removePrefix(Favorites.INPUT) }?.label
    key.startsWith(Favorites.TELIK) ->
        TvHomeEntry.entries.firstOrNull { it.name == key.removePrefix(Favorites.TELIK) }?.let { telikCardText(it, state.telik).first }
    else -> null
} ?: key

/** A Watch Next card (US5): the art, the progress, and the title in the title area on focus. */
@Composable
internal fun WatchNextCard(item: WatchNextItem, fancy: Boolean, modifier: Modifier, onFocused: (FocusInfo) -> Unit, onClick: () -> Unit) {
    val poster by rememberPoster(item.artUri)
    val appLabel = rememberAppLabel(item.packageName)
    val episode = when {
        item.season != null && item.episode != null -> stringResource(R.string.home_cw_episode, item.season, item.episode)
        item.episode != null -> stringResource(R.string.home_cw_episode_only, item.episode)
        else -> null
    }
    val subtitle = listOfNotNull(episode, item.episodeTitle, appLabel).joinToString(" · ")
    val p = poster
    var focused by remember { mutableStateOf(false) }
    val info = FocusInfo(item.title, subtitle, art = p?.bitmap, artColor = p?.color, artUri = item.artUri)
    ReportChange(info, { focused }, onFocused)
    FocusTile(
        fancy, modifier.onFocusChanged { focused = it.hasFocus }.size(TileW, TileH), false,
        { onFocused(info) },
        onClick, null, grow = FocusGrow,
        glow = p?.color?.let { Color(it) } ?: Color.Black,
    ) {
        Box(Modifier.fillMaxSize().background(Color(0xFF1C1F26))) {
            if (p != null) {
                val image = remember(p) { p.bitmap.asImageBitmap() }
                Image(image, item.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Text(
                    item.title, Modifier.align(Alignment.Center).padding(12.dp), color = Color.White, fontSize = TvType.Body,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            item.progress?.let { f ->
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.25f)))
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(f).height(4.dp).background(Color.White))
            }
        }
    }
}

/** A tile of an app install (T032): the icon of the installer session and the progress. */
@Composable
internal fun InstallTile(install: io.github.henry753951.airplayremote.launcher.Install, fancy: Boolean, onFocused: (FocusInfo) -> Unit) {
    val label = install.label ?: rememberAppLabel(install.packageName) ?: install.packageName
    val subtitle = stringResource(R.string.home_installing_progress, (install.progress * 100).toInt())
    var focused by remember { mutableStateOf(false) }
    val info = FocusInfo(label, subtitle)
    ReportChange(info, { focused }, onFocused)
    FocusTile(
        fancy, Modifier.onFocusChanged { focused = it.hasFocus }.size(TileW, TileH), false,
        { onFocused(info) },
        {}, null, grow = FocusGrow,
    ) {
        Box(Modifier.fillMaxSize().background(Color(0xFF1C1F26)), contentAlignment = Alignment.Center) {
            val icon = install.icon
            if (icon != null) {
                val image = remember(icon) { icon.asImageBitmap() }
                Image(image, label, Modifier.size(48.dp))
            } else {
                Text(label, color = Color.White, fontSize = TvType.Body, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(12.dp))
            }
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.25f)))
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(install.progress).height(4.dp).background(Color(0xFF0A84FF)))
        }
    }
}

@Composable
private fun rememberAppLabel(pkg: String): String? {
    val ctx = LocalContext.current
    return remember(pkg) {
        runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
    }
}

/** Label under a tile: only the tile in focus shows it (Apple TV Home screen). */
@Composable
private fun FocusLabel(text: String, visible: Boolean) {
    // With the large title on screen, the name shows once: there, not under the tile.
    val shown = visible && !LocalTitleShown.current.value
    val a by animateFloatAsState(if (shown) 1f else 0f, tween(160), label = "label")
    Text(
        text, Modifier.padding(top = 12.dp).width(TileW).graphicsLayer { alpha = a },
        color = Color.White, fontSize = TvType.Caption, fontWeight = FontWeight.Medium,
        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

@Composable
internal fun AppTileView(
    app: AppTile,
    dim: Boolean,
    selected: Boolean,
    fancy: Boolean,
    badge: Recent.Badge?,
    modifier: Modifier,
    onFocused: (FocusInfo) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val art by rememberArt(app.artKey)
    var focused by remember { mutableStateOf(false) }
    val info = FocusInfo(app.label, "", app.packageName, app.artKey)
    ReportChange(info, { focused }, onFocused)
    Column(Modifier.onFocusChanged { focused = it.hasFocus }, horizontalAlignment = Alignment.CenterHorizontally) {
        FocusTile(
            fancy = fancy,
            modifier = modifier.size(TileW, TileH),
            selected = selected,
            onFocused = { onFocused(info) },
            onClick = onClick,
            onLongClick = onLongClick,
            grow = FocusGrow,
            glow = art?.color?.let { Color(it) } ?: Color.Black,
        ) {
            val a = art
            val face = when {
                a?.isBanner == true -> Brush.linearGradient(listOf(Color.Black, Color.Black))
                a?.color != null -> Brush.linearGradient(listOf(Color(Ambient.shade(a.color, 0.42f)), Color(Ambient.shade(a.color, 0.22f))))
                else -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.08f)))
            }
            Box(
                Modifier.fillMaxSize().background(face)
                    .graphicsLayer { alpha = if (dim) 0.35f else 1f },
                contentAlignment = Alignment.Center,
            ) {
                if (a != null) {
                    Image(
                        a.image, app.label,
                        Modifier.fillMaxSize().let { if (a.isBanner) it else it.padding(18.dp) },
                        contentScale = if (a.isBanner) ContentScale.Crop else ContentScale.Fit,
                    )
                } else {
                    Text(app.label, color = Color.White, fontSize = TvType.Body, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                if (badge != null) TileBadge(badge, Modifier.align(Alignment.TopEnd))
            }
        }
        FocusLabel(app.label, focused)
    }
}

@Composable
private fun TileBadge(badge: Recent.Badge, modifier: Modifier) {
    Text(
        stringResource(if (badge == Recent.Badge.NEW) R.string.home_badge_new else R.string.home_badge_updated),
        modifier.padding(6.dp).background(BadgeBlue, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp),
        color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
    )
}

@Composable
internal fun InputTile(
    input: InputEntry, fancy: Boolean, modifier: Modifier,
    onFocused: (FocusInfo) -> Unit, onLongClick: () -> Unit, onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.onFocusChanged { focused = it.hasFocus }, horizontalAlignment = Alignment.CenterHorizontally) {
        FocusTile(fancy, modifier.size(TileW, TileH), false, { onFocused(FocusInfo(input.label, "")) }, onClick, onLongClick, grow = FocusGrow) {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF4B5563), Color(0xFF1F2937)))), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.Input, null, Modifier.size(36.dp), tint = Color.White)
            }
        }
        FocusLabel(input.label, focused)
    }
}

@Composable
internal fun TelikTile(
    entry: TvHomeEntry,
    title: String,
    subtitle: String,
    active: Boolean,
    fancy: Boolean,
    modifier: Modifier,
    onFocused: (FocusInfo) -> Unit,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.onFocusChanged { focused = it.hasFocus }, horizontalAlignment = Alignment.CenterHorizontally) {
        FocusTile(
            fancy, modifier.size(TileW, TileH), false, { onFocused(FocusInfo(title, subtitle, entry = entry)) }, onClick, onLongClick,
            grow = FocusGrow, glow = entry.accent().last(),
        ) {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(entry.accent())), contentAlignment = Alignment.Center) {
                Box(Modifier.graphicsLayer { scaleX = 1.2f; scaleY = 1.2f }) { TelikGlyph(entry) }
                if (active) {
                    Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(10.dp).clip(CircleShape).background(ActiveDot))
                }
            }
        }
        FocusLabel(title, focused)
    }
}

/** Title, state line and whether the entry is in use right now (a green dot). */
@Composable
internal fun telikCardText(entry: TvHomeEntry, t: TelikStatus): Triple<String, String, Boolean> = when (entry) {
    TvHomeEntry.CAST -> Triple(
        stringResource(R.string.tv_home_cast),
        when {
            t.server == ServerState.ERROR -> stringResource(R.string.tv_state_error)
            t.server != ServerState.RUNNING -> stringResource(R.string.tv_state_stopped)
            t.mirroring -> stringResource(R.string.home_cast_mirroring)
            t.audioOnly && t.connections > 0 && t.track.isNotBlank() -> stringResource(R.string.home_cast_playing, t.track)
            t.connections > 0 -> stringResource(R.string.waiting_for_playback)
            else -> stringResource(R.string.home_cast_visible, t.serverName)
        },
        t.server == ServerState.RUNNING && t.connections > 0,
    )
    TvHomeEntry.REMOTE -> Triple(
        stringResource(R.string.tv_home_remote),
        stringResource(
            when {
                !t.remoteEnabled -> R.string.tv_state_off
                t.remote == "running" && t.remoteConnected -> R.string.tv_state_connected
                t.remote == "running" -> R.string.tv_state_ready
                t.remote == "starting" -> R.string.tv_state_starting
                t.remote == "waiting" -> R.string.tv_state_waiting_network
                t.remote == "error" -> R.string.tv_state_error
                else -> R.string.tv_state_stopped
            },
        ),
        t.remoteEnabled && t.remote == "running" && t.remoteConnected,
    )
    TvHomeEntry.HEADPHONES -> Triple(
        stringResource(R.string.tv_headphones_title),
        stringResource(
            when (t.headphones) {
                HeadphonesStatus.IDLE -> R.string.tv_headphones_idle
                HeadphonesStatus.NEEDS_APPROVAL -> R.string.tv_headphones_needs_approval
                HeadphonesStatus.NO_DEBUGGING -> R.string.tv_headphones_no_debugging
                HeadphonesStatus.NOT_PAIRED -> R.string.tv_headphones_not_paired
                HeadphonesStatus.CONNECTING -> R.string.tv_headphones_connecting
                HeadphonesStatus.CONNECTED -> R.string.tv_headphones_connected
                HeadphonesStatus.NOT_REACHED -> R.string.tv_headphones_not_reached
            },
        ),
        t.headphones == HeadphonesStatus.CONNECTED,
    )
    TvHomeEntry.HOMEKIT -> Triple(
        stringResource(R.string.tv_home_homekit), stringResource(R.string.tv_home_homekit_sub), false,
    )
    TvHomeEntry.SPEAKERS -> Triple(
        stringResource(R.string.speaker_title),
        speakerLine(t.speaker),
        t.speaker.active && !t.speaker.error,
    )
}

@Composable
private fun speakerLine(s: SpeakerOutputState): String = when {
    s.error -> stringResource(R.string.tv_state_error)
    s.active && s.target.isNotBlank() -> stringResource(R.string.home_speaker_on, s.target)
    else -> stringResource(R.string.speaker_home_sub)
}
