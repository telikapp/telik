package io.github.henry753951.airplayremote.ui

import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas

internal enum class TvHomeEntry { CAST, REMOTE, HEADPHONES, HOMEKIT, SPEAKERS }

internal fun Modifier.telikBackdrop(): Modifier = drawWithCache {
    val glows = listOf(
        Brush.radialGradient(
            listOf(Color(0x664A3AFF), Color.Transparent),
            center = Offset(size.width * 0.12f, size.height * 0.05f),
            radius = size.width * 0.55f,
        ),
        Brush.radialGradient(
            listOf(Color(0x55FF5E8A), Color.Transparent),
            center = Offset(size.width * 0.95f, size.height * 0.2f),
            radius = size.width * 0.5f,
        ),
        Brush.radialGradient(
            listOf(Color(0x44FFAA4D), Color.Transparent),
            center = Offset(size.width * 0.7f, size.height * 1.05f),
            radius = size.width * 0.55f,
        ),
    )
    onDrawBehind {
        drawRect(Color(0xFF07070C))
        glows.forEach { drawRect(it) }
    }
}

internal fun TvHomeEntry.accent(): List<Color> = when (this) {
    TvHomeEntry.CAST -> listOf(Color(0xFF4FC3FF), Color(0xFF3A6BFF))
    TvHomeEntry.REMOTE -> listOf(Color(0xFFB98CFF), Color(0xFF6A4DFF))
    TvHomeEntry.HEADPHONES -> listOf(Color(0xFFFF8FD0), Color(0xFFB04DFF))
    TvHomeEntry.HOMEKIT -> listOf(Color(0xFFFFB35C), Color(0xFFFF5E8A))
    TvHomeEntry.SPEAKERS -> listOf(Color(0xFF5CE6B8), Color(0xFF12A58F))
}

/** The white mark of a Telik entry, without its tile. */
@Composable
internal fun TelikGlyph(entry: TvHomeEntry) {
        when (entry) {
            TvHomeEntry.CAST -> AirPlayMark(28.dp, Color.White)
            TvHomeEntry.REMOTE -> Canvas(Modifier.size(width = 16.dp, height = 30.dp)) {
                drawRoundRect(Color.White, cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()))
                drawCircle(entry.accent().last(), radius = 4.5.dp.toPx(), center = Offset(size.width / 2, 8.dp.toPx()))
            }
            TvHomeEntry.HEADPHONES -> Icon(Icons.Default.Headphones, null, Modifier.size(30.dp), tint = Color.White)
            TvHomeEntry.HOMEKIT -> Icon(Icons.Default.Home, null, Modifier.size(30.dp), tint = Color.White)
            TvHomeEntry.SPEAKERS -> Icon(Icons.Default.Speaker, null, Modifier.size(30.dp), tint = Color.White)
        }
}

// ---- home artwork: drawn, static, no animation of its own ----
