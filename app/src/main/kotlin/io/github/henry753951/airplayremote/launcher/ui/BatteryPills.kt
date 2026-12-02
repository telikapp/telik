package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.battery.BatteryRules

private val Low = Color(0xFFFF453A)

/** Spec 020 plan D4: one pill per device. The pills take no focus. A low level is red. */
@Composable
internal fun BatteryPills(pills: List<BatteryRules.Pill>, fancy: Boolean) {
    pills.forEach { BatteryPill(it, fancy) }
}

@Composable
private fun BatteryPill(pill: BatteryRules.Pill, fancy: Boolean) {
    val icon = when (pill.device) {
        BatteryRules.Device.IPHONE -> Icons.Default.PhoneIphone
        BatteryRules.Device.BUDS -> Icons.Default.Earbuds
        BatteryRules.Device.HEADPHONES -> Icons.Default.Headphones
    }
    Row(
        // Spec 021: a battery value is a status, not a control, so it has no platter, as the clock.
        Modifier.padding(horizontal = 6.dp).height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = Color.White)
        PillText(pill.name, Color.White.copy(alpha = 0.75f))
        pill.levels.forEach { level ->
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
    Text(text, color = color, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
