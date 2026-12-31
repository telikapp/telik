package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.ui.draw.clip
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.launcher.Attention
import io.github.henry753951.airplayremote.launcher.NowPlaying
import androidx.compose.ui.graphics.asImageBitmap

/** A problem shows in the title area only when it stays this long, so a short state change does not blink. */
internal const val ATTENTION_DELAY_MS = 1_500L

@Composable
internal fun NowPlayingCard(
    np: NowPlaying, fancy: Boolean, onFocused: () -> Unit,
    onOpen: () -> Unit, onPlayPause: () -> Unit, onNext: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FocusTile(fancy, Modifier.weight(1f).height(112.dp), false, onFocused, onOpen, null, grow = 1.03f, shadow = false, clipShape = RoundedCornerShape(20.dp)) {
            Row(
                Modifier.fillMaxSize().glassPanel(RoundedCornerShape(20.dp), fancy).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val art = np.art
                if (art != null) {
                    val image = remember(art) { art.asImageBitmap() }
                    Image(image, null, Modifier.size(80.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                } else {
                    // Spec 021 FR-003: a placeholder in place of the artwork.
                    Box(
                        Modifier.size(80.dp).background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Default.MusicNote, null, Modifier.size(36.dp), tint = Color.White.copy(alpha = 0.6f)) }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.home_np_title),
                        color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, maxLines = 1,
                    )
                    Text(
                        np.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (np.subtitle.isNotBlank()) {
                        Text(
                            np.subtitle, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (np.playing) Box(Modifier.size(8.dp).clip(CircleShape).background(ActiveDot))
            }
        }
        // Spec 021 D3: round transport controls.
        IconControl(
            if (np.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
            stringResource(if (np.playing) R.string.home_np_pause else R.string.home_np_play), fancy, onPlayPause,
        )
        if (np.canNext) IconControl(Icons.Default.SkipNext, stringResource(R.string.home_np_next), fancy, onNext)
    }
}

@Composable
internal fun AttentionRow(attention: Attention, fancy: Boolean, onAction: () -> Unit) {
    val (title, body, action) = when (attention) {
        Attention.LOCAL_NETWORK -> Triple(R.string.tv_attn_permission, R.string.local_network_desc, R.string.btn_allow)
        Attention.AIRPLAY_ERROR -> Triple(R.string.tv_attn_airplay_error, R.string.tv_attn_airplay_error_body, R.string.tv_retry)
        Attention.AIRPLAY_OFF -> Triple(R.string.tv_attn_airplay_off, R.string.tv_attn_airplay_off_body, R.string.btn_start)
        Attention.NETWORK -> Triple(R.string.tv_attn_network, R.string.tv_attn_network_body, R.string.tv_attn_network_action)
        Attention.REMOTE_ERROR ->
            Triple(R.string.tv_attn_remote_error, R.string.tv_attn_remote_error_body, R.string.tv_remote_guide_settings)
    }
    Row(
        Modifier.fillMaxWidth()
            .glassPanel(TileShape, fancy).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                stringResource(body), color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, lineHeight = 18.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        ActionButton(stringResource(action), fancy, onClick = onAction)
    }
}

@Composable
internal fun ActionButton(
    label: String, fancy: Boolean, modifier: Modifier = Modifier, wide: Boolean = false,
    icon: ImageVector? = null, onClick: () -> Unit,
) {
    Control(fancy, modifier, CircleShape, {}, onClick) { color ->
        Row(
            (if (wide) Modifier.fillMaxWidth() else Modifier).padding(horizontal = 22.dp).height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, if (wide) Alignment.CenterHorizontally else Alignment.Start),
        ) {
            if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = color)
            Text(label, color = color, fontSize = TvType.Body, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
