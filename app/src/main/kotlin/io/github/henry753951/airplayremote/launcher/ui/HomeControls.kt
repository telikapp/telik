package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.foundation.focusable
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.width
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

/** Spec 021 D3: a round button with one icon, as the transport controls of the tvOS player. */
@Composable
internal fun IconControl(icon: ImageVector, label: String, fancy: Boolean, onClick: () -> Unit) {
    Control(fancy, Modifier.size(56.dp), CircleShape, {}, onClick) { color ->
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) { Icon(icon, label, Modifier.size(28.dp), tint = color) }
    }
}

/**
 * Spec 023 FR-001: a round top bar control of 48 dp. The [badge] sits outside the control at the top end (plan D1), so
 * a count keeps the size and the place of the control.
 */
@Composable
internal fun RoundControl(
    icon: ImageVector, label: String, fancy: Boolean, onFocused: () -> Unit,
    badge: String? = null, badgeColor: Color = Color(0xFFFF453A), onClick: () -> Unit,
) {
    Box(Modifier.size(48.dp)) {
        Control(fancy, Modifier.size(48.dp), CircleShape, onFocused, onClick) { color ->
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(icon, label, Modifier.size(22.dp), tint = color) }
        }
        if (badge != null) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp).zIndex(2f)
                    .heightIn(min = 20.dp).widthIn(min = 20.dp).background(badgeColor, CircleShape).padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) { Text(badge, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
        }
    }
}

/**
 * Spec 021 FR-002: the tvOS control. Without focus it is a translucent platter. In focus it is white with dark content
 * and grows. The content gets the color to use (plan D1: a control recomposes on focus).
 */
@Composable
internal fun Control(
    fancy: Boolean,
    modifier: Modifier,
    shape: Shape,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    platter: Color = Color.White.copy(alpha = 0.14f),
    content: @Composable (Color) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val time = if (fancy) 160 else 0
    val bg by androidx.compose.animation.animateColorAsState(if (focused) Color.White else platter, tween(time), label = "platter")
    val fg by androidx.compose.animation.animateColorAsState(if (focused) ControlInk else Color.White, tween(time), label = "ink")
    FocusTile(
        fancy, modifier.onFocusChanged { focused = it.isFocused }, false, onFocused, onClick, null,
        grow = 1.1f, shadow = false, plain = true, clipShape = shape,
    ) {
        Box(Modifier.background(bg, shape)) { content(fg) }
    }
}

/** The dark content of a control in focus. */
private val ControlInk = Color(0xFF1C1C1E)

/**
 * Focus effect: scale, a small tilt and a light sweep. All of it runs in graphicsLayer and
 * drawWithContent, so a focus change recomposes nothing (FR-018). Plain frame when not [fancy].
 */
@Composable
internal fun FocusTile(
    fancy: Boolean,
    modifier: Modifier,
    selected: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    grow: Float = 1.14f,
    // A shadow shows through translucent glass as a dark band, so glass tiles go without it.
    shadow: Boolean = true,
    glow: Color = Color.Black,
    // Spec 021: a control draws its own focus (the white platter), so the tile draws no highlight and no frame.
    plain: Boolean = false,
    clipShape: Shape = TileShape,
    content: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    // The light sweep passes once on each focus. It is read only in the draw phase (FR-018).
    val sweep = remember { Animatable(1f) }
    LaunchedEffect(focused, fancy) {
        if (focused && fancy) { sweep.snapTo(0f); sweep.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    }
    val press = remember { OkPress() }
    val t by animateFloatAsState(if (focused) 1f else 0f, tween(if (fancy) 160 else 60), label = "focus")
    Box(
        modifier
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer {
                if (fancy) {
                    val s = 1f + (grow - 1f) * t
                    scaleX = s; scaleY = s
                    rotationX = -3f * t
                    cameraDistance = 16f * density
                    shadowElevation = if (shadow) 24f * t else 0f
                    ambientShadowColor = glow
                    spotShadowColor = glow
                    shape = TileShape
                    clip = false
                }
            }
            .onFocusChanged { if (it.isFocused && !focused) onFocused(); focused = it.isFocused }
            .onKeyEvent { e ->
                val ok = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
                if (!ok) return@onKeyEvent false
                when (e.type) {
                    KeyEventType.KeyDown -> {
                        val key = e.nativeKeyEvent
                        if (press.down(key.repeatCount, key.isLongPress, onLongClick != null)) onLongClick?.invoke()
                        true
                    }
                    KeyEventType.KeyUp -> {
                        if (press.up()) onClick()
                        true
                    }
                    else -> false
                }
            }
            .focusable()
            // touch and mouse: tap and long press
            .pointerInput(onClick, onLongClick) {
                detectTapGestures(onTap = { onClick() }, onLongPress = { onLongClick?.invoke() })
            }
            .clip(clipShape)
            .drawWithContent {
                drawContent()
                if (plain) {
                    // The control shows its focus with its own colors.
                } else if (t > 0f && fancy) {
                    // Depth without a frame (US8): a soft top highlight and one sweep of light.
                    drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.16f * t), 0.45f to Color.Transparent))
                    val p = sweep.value
                    if (p < 1f) {
                        val x = -size.width + p * size.width * 3f
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.28f * t), Color.Transparent),
                                start = Offset(x, 0f), end = Offset(x + size.width * 0.6f, size.height),
                            ),
                        )
                    }
                    if (selected) focusFrame(SelectedFrame)
                } else if (t > 0f) {
                    // Plain look (effects off or slow frames): the white frame.
                    focusFrame(Color.White.copy(alpha = t))
                } else if (selected) {
                    focusFrame(SelectedFrame)
                }
            },
    ) { content() }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.focusFrame(color: Color) = drawRoundRect(
    color,
    cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4.dp.toPx()),
)
