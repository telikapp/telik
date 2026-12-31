package io.github.henry753951.airplayremote.ui

import androidx.compose.ui.geometry.Offset
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.henry753951.airplayremote.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas

// Sits between "a device connected" and its first picture, so casting feels like the TV changing
// input rather than an app opening. Covers the receiver UI, then opens onto the stream.
internal class TvCastStage {
    // the service state isn't known until the activity binds; hold plain black until it is,
    // so neither the receiver UI nor the stage flashes up the wrong way
    var settling by mutableStateOf(true)
    var visible by mutableStateOf(true)
    var revealing by mutableStateOf(false)
    // one stage per connection: a timeout or Back must not bring it back until the sender reconnects
    var spent = false
    val veil = Animatable(1f)
    val mark = Animatable(0f)
    val ring = Animatable(0f)
}

private const val STAGE_SETTLE_MS = 350L
private const val STAGE_TIMEOUT_MS = 8_000L

@Composable
internal fun rememberTvCastStage(connected: Boolean, streaming: Boolean, pinShowing: Boolean): TvCastStage {
    val stage = remember { TvCastStage() }
    LaunchedEffect(connected, streaming) {
        if (stage.settling && !connected && !streaming) {
            // nothing is connecting (yet); a late bind that says otherwise restarts this effect
            delay(STAGE_SETTLE_MS)
            stage.settling = false
            stage.veil.animateTo(0f, tween(200))
            stage.visible = false
            return@LaunchedEffect
        }
        stage.settling = false
        when {
            !connected -> {
                stage.spent = false
                if (stage.visible) {
                    stage.veil.animateTo(0f, tween(220))
                    stage.visible = false
                    stage.revealing = false
                }
            }
            streaming -> {
                stage.spent = true
                if (stage.visible && !stage.revealing) {
                    stage.revealing = true
                    try {
                        // give the decoder a beat to put its first frame up behind the veil
                        delay(200)
                        coroutineScope {
                            launch { stage.mark.animateTo(0f, tween(340, easing = FastOutSlowInEasing)) }
                            stage.veil.animateTo(0f, tween(420, delayMillis = 80, easing = FastOutSlowInEasing))
                        }
                    } finally {
                        // an interrupted reveal must never leave the picture covered
                        stage.visible = false
                        stage.revealing = false
                    }
                }
            }
            !stage.spent -> {
                stage.spent = true
                stage.revealing = false
                stage.visible = true
                coroutineScope {
                    launch { stage.mark.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
                    stage.veil.animateTo(1f, tween(240))
                }
            }
        }
    }
    LaunchedEffect(stage.visible, stage.revealing, stage.settling) {
        if (stage.visible && !stage.revealing && !stage.settling) {
            stage.ring.snapTo(0f)
            stage.ring.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }
    }
    // a sender that connects but never streams (or a bare probe) must not leave the TV covered;
    // the clock waits while a code is on screen
    LaunchedEffect(stage.visible, stage.revealing, stage.settling, pinShowing) {
        if (stage.visible && !stage.revealing && !stage.settling && !pinShowing) {
            delay(STAGE_TIMEOUT_MS)
            stage.veil.animateTo(0f, tween(300))
            stage.visible = false
        }
    }
    return stage
}

@Composable
internal fun TvCastStageLayer(stage: TvCastStage, onDisconnect: () -> Unit) {
    if (!stage.visible) return
    BackHandler(enabled = !stage.settling) {
        onDisconnect()
        stage.visible = false
        stage.revealing = false
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = stage.veil.value }.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                val m = stage.mark.value
                alpha = m
                // in: settle from slightly small; out: open up towards the viewer
                val s = if (stage.revealing) 1f + (1f - m) * 0.14f else 0.92f + 0.08f * m
                scaleX = s
                scaleY = s
            }
        ) {
            Box(Modifier.size(136.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 1.5.dp.toPx()
                    drawArc(
                        // the ring draws itself once and then holds still: no looping work while waiting
                        color = TvText.copy(alpha = 0.32f),
                        startAngle = -90f, sweepAngle = 360f * stage.ring.value, useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
                        size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
                        style = Stroke(width = w)
                    )
                }
                AirPlayMark(48.dp, TvText)
            }
            Spacer(Modifier.height(30.dp))
            Text(
                stringResource(R.string.tv_stage_connecting),
                color = TvMuted, fontSize = 20.sp, fontWeight = FontWeight.Light
            )
        }
    }
}
