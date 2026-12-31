package io.github.henry753951.airplayremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp

// TV receiver look: near-black greys, white type, one white highlight for focus
internal val TvBg = Color(0xFF0E0E10)

internal val TvText = Color(0xFFF5F5F7)
internal val TvMuted = Color(0xFF9C9CA3)
internal val TvTile = Color(0xFF1D1D20)
internal val TvInk = Color(0xFF111113)
internal val TvError = Color(0xFFFF7A6E)
internal val TvBackdrop = Brush.verticalGradient(listOf(Color(0xFF1B1B1E), TvBg))

// short and quick: motion confirms a key press, it never stands in for one
internal const val FOCUS_MS = 110

// one page frame for home, guides and settings, so nothing jumps sideways between levels
internal val TV_EDGE_START = 80.dp

internal val TV_EDGE_END = 64.dp
internal const val TV_ART_WEIGHT = 0.44f
internal val TV_ART_SIZE = 340.dp
