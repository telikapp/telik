package io.github.henry753951.airplayremote.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.henry753951.airplayremote.R
import kotlinx.coroutines.delay

@Composable
internal fun TvPinOverlays(
    remotePin: String?,
    remoteSucceeded: () -> Boolean,
    onDismissRemote: () -> Unit
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(remotePin) { if (remotePin != null) shown = true }
    if (shown) TvPinOverlay(remotePin, remoteSucceeded, onDismissRemote) { shown = false }
}

// keeps the last code up through a short "done" beat, only when that service reports success
@Composable
private fun TvPinOverlay(
    pin: String?,
    succeeded: () -> Boolean,
    onDismiss: () -> Unit,
    onFinished: () -> Unit
) {
    var shownPin by remember { mutableStateOf<String?>(null) }
    var paired by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }
    val success by rememberUpdatedState(succeeded)
    val fade = remember { Animatable(1f) }
    LaunchedEffect(pin) {
        if (pin != null) {
            dismissed = false
            paired = false
            fade.snapTo(1f)
            shownPin = pin
        } else if (shownPin != null) {
            if (!dismissed && success()) {
                paired = true
                delay(650)
            }
            fade.animateTo(0f, tween(180))
            shownPin = null
            paired = false
            onFinished()
        } else {
            // the request ended before this screen ever showed it
            onFinished()
        }
    }
    val code = shownPin ?: return
    Dialog(
        onDismissRequest = {
            dismissed = true
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false, dismissOnClickOutside = false, decorFitsSystemWindows = false
        )
    ) {
        Box(
            Modifier.fillMaxSize().background(TvBackdrop).graphicsLayer { alpha = fade.value },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SettingsRemote, null, Modifier.size(26.dp), tint = TvMuted)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(R.string.tv_remote_enable),
                        color = TvMuted, fontSize = 18.sp
                    )
                }
                Spacer(Modifier.height(24.dp))
                Crossfade(targetState = paired, animationSpec = tween(160), label = "pairTitle") { done ->
                    Text(
                        stringResource(
                            when {
                                !done -> R.string.tv_pair_title
                                else -> R.string.tv_remote_paired
                            }
                        ),
                        color = TvText, fontSize = 28.sp, fontWeight = FontWeight.Light
                    )
                }
                Spacer(Modifier.height(40.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.semantics { contentDescription = code.toList().joinToString(" ") }
                ) {
                    code.forEachIndexed { i, c -> PinDigit(c, i, paired) }
                }
                Spacer(Modifier.height(36.dp))
                val hintAlpha by animateFloatAsState(if (paired) 0f else 1f, tween(160), label = "hint")
                Text(
                    stringResource(R.string.tv_remote_pair_hint),
                    color = TvMuted, fontSize = 18.sp,
                    modifier = Modifier.graphicsLayer { alpha = hintAlpha }
                )
            }
        }
    }
}

@Composable
private fun PinDigit(digit: Char, index: Int, paired: Boolean) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(70L * index)
        appear.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
    }
    // completion runs left to right as a quick wave of white tiles
    val fill by animateFloatAsState(
        if (paired) 1f else 0f, tween(200, delayMillis = if (paired) 55 * index else 0), label = "fill"
    )
    Box(
        Modifier
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 16.dp.toPx()
            }
            .size(88.dp, 112.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(lerp(TvTile, TvText, fill))
            .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            digit.toString(), color = lerp(TvText, TvInk, fill),
            fontSize = 60.sp, fontWeight = FontWeight.Light
        )
    }
}

// ---- cast stage ----
