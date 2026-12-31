package io.github.henry753951.airplayremote.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.henry753951.airplayremote.R

// near-black and near-white steps drawn by this TV, to compare against the same pattern sent over AirPlay
private val GRAY_BLACK = listOf(0, 4, 8, 12, 16, 20, 24, 32)

private val GRAY_WHITE = listOf(223, 231, 235, 239, 243, 247, 251, 255)

@Composable
internal fun TvGrayscaleScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        GrayRow(GRAY_BLACK, Color.Black, Modifier.weight(1f))
        GrayRow(GRAY_WHITE, Color.White, Modifier.weight(1f))
        Text(
            stringResource(R.string.tv_grayscale_note), color = TvMuted, fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().background(TvBg).padding(horizontal = 48.dp, vertical = 14.dp)
        )
    }
}

@Composable
private fun GrayRow(levels: List<Int>, surround: Color, modifier: Modifier) {
    val label = if (surround == Color.Black) Color(0xFF8E8E93) else Color(0xFF3A3A3C)
    Row(
        modifier.fillMaxWidth().background(surround).padding(horizontal = 48.dp, vertical = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        levels.forEach { v ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().weight(1f).background(Color(v, v, v)))
                Spacer(Modifier.height(10.dp))
                Text(v.toString(), color = label, fontSize = 16.sp)
            }
        }
    }
}

// ---- pairing ----
