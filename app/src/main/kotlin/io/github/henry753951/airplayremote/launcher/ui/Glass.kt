package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/**
 * Glass panel: a translucent white fill, a little brighter at the top.
 * When [enabled] is false (the glass switch, or slow frames on the Home screen) it is a plain dark panel.
 */
fun Modifier.glassPanel(shape: Shape, enabled: Boolean): Modifier =
    if (enabled) {
        this.background(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.10f))),
            shape,
        )
    } else {
        this.background(Color(0xE61C1C1F), shape)
    }
