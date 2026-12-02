package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Earbuds
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.sp
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.battery.BatteryRules

private val Low = Color(0xFFFF453A)

/**
 * Spec 020 plan D4, spec 023 US2: one compact entry per device, an icon and the numbers. The entries take no focus. A
 * low level is red. The entries that are too wide for the place drop whole from the end (FR-003).
 */
@Composable
internal fun BatteryPills(pills: List<BatteryRules.Pill>, fancy: Boolean) {
    FitRow(gap = 18.dp) { pills.forEach { BatteryPill(it) } }
}

@Composable
private fun BatteryPill(pill: BatteryRules.Pill) {
    val icon = when (pill.device) {
        BatteryRules.Device.IPHONE -> Icons.Default.PhoneIphone
        BatteryRules.Device.BUDS -> Icons.Default.Earbuds
        BatteryRules.Device.HEADPHONES -> Icons.Default.Headphones
    }
    Row(
        Modifier.height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, pill.name, Modifier.size(20.dp), tint = Color.White.copy(alpha = 0.8f))
        BatteryRules.compact(pill).forEach { level ->
            val text = when (level.part) {
                BatteryRules.Part.LEFT -> stringResource(R.string.battery_left, level.percent)
                BatteryRules.Part.RIGHT -> stringResource(R.string.battery_right, level.percent)
                BatteryRules.Part.CASE -> stringResource(R.string.battery_case, level.percent)
                BatteryRules.Part.LEVEL -> stringResource(R.string.battery_percent, level.percent)
            }
            PillText(text, if (level.low) Low else Color.White)
            if (level.charging) Icon(Icons.Default.Bolt, stringResource(R.string.battery_charging), Modifier.size(14.dp), tint = Color.White)
        }
    }
}

@Composable
private fun PillText(text: String, color: Color) =
    Text(text, color = color, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)

/** Places the children from the start with [gap] and leaves out each child that would end past the width. */
@Composable
private fun FitRow(gap: Dp, content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0)
        val gapPx = gap.roundToPx()
        val placeables = measurables.map { it.measure(loose) }
        var x = 0
        val kept = ArrayList<Pair<Int, androidx.compose.ui.layout.Placeable>>()
        for (p in placeables) {
            val start = if (kept.isEmpty()) 0 else x + gapPx
            if (start + p.width > constraints.maxWidth) break
            kept.add(start to p)
            x = start + p.width
        }
        val height = kept.maxOfOrNull { it.second.height } ?: 0
        layout(x, height) { kept.forEach { (px, p) -> p.placeRelative(px, (height - p.height) / 2) } }
    }
}
