package io.github.henry753951.airplayremote.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@Composable
internal fun TvPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (focused) TvText else Color(0x1FFFFFFF), tween(FOCUS_MS), label = "pillBg")
    val fg by animateColorAsState(if (focused) TvInk else TvText, tween(FOCUS_MS), label = "pillFg")
    Box(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .background(bg)
            .clickable(
                remember { MutableInteractionSource() }, indication = null, enabled = enabled,
                role = Role.Button, onClick = onClick
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 30.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, color = fg.copy(alpha = if (enabled) 1f else 0.4f),
            fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1
        )
    }
}

// ---- service status ----

// Crossfade keeps the index of the old target during the fade. A toggle that hides rows (iPhone off) can make
// that index point past the end of the new list.
internal fun tvDescription(items: List<TvItem>, i: Int): String = items.getOrNull(i)?.description.orEmpty()

internal class TvItem(
    val title: String,
    val description: String,
    val checked: Boolean? = null,
    val value: String? = null,
    val link: Boolean = false,
    // a list of (key, label); selecting the row opens a chooser
    val choices: List<Pair<String, String>>? = null,
    val selected: String? = null,
    val onPick: ((String) -> Unit)? = null,
    val onClick: (() -> Unit)? = null,
    // longer explanation shown one level down (in the chooser, or on OK for an info row)
    val detail: String? = null
)

@Composable
internal fun TvSettingsList(
    title: String,
    crumb: String?,
    items: List<TvItem>,
    focusIndex: Int,
    onFocusIndex: (Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var choosing by remember { mutableStateOf<TvItem?>(null) }
    var reading by remember { mutableStateOf<TvItem?>(null) }
    val requesters = remember(items.size) { List(items.size) { FocusRequester() } }
    val current = focusIndex.coerceIn(0, items.lastIndex)
    LaunchedEffect(Unit) { requesters[current].requestFocusUntilLanded() }

    Row(Modifier.fillMaxSize().background(TvBackdrop).padding(start = TV_EDGE_START, end = TV_EDGE_END)) {
        Column(Modifier.weight(0.4f).fillMaxHeight().padding(top = 64.dp, bottom = 56.dp, end = 48.dp)) {
            AirPlayMark(28.dp, TvMuted)
            Spacer(Modifier.height(18.dp))
            if (crumb != null) {
                Text(crumb, color = TvMuted, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
            }
            Text(
                title, color = TvText, fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Light,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(24.dp))
            // the focused row explains itself here, so rows never change height; the area is bounded,
            // and anything longer belongs in the row's detail one level down
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
                Crossfade(targetState = current, animationSpec = tween(140), label = "desc") { i ->
                    Text(
                        tvDescription(items, i), color = TvMuted, fontSize = 17.sp, lineHeight = 26.sp,
                        maxLines = 8, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Column(
            Modifier
                .weight(0.6f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 48.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEachIndexed { i, item ->
                val click = when {
                    item.choices != null -> ({ choosing = item })
                    item.onClick == null && item.detail != null -> ({ reading = item })
                    else -> item.onClick
                }
                TvSettingRow(item, click, Modifier.focusRequester(requesters[i])) { onFocusIndex(i) }
            }
        }
    }

    reading?.let { item -> TvInfoDialog(item.title, item.detail.orEmpty()) { reading = null } }
    choosing?.let { item ->
        TvChoiceDialog(
            title = item.title,
            detail = item.detail,
            options = item.choices.orEmpty(),
            selected = item.selected,
            onPick = { key ->
                item.onPick?.invoke(key)
                choosing = null
            },
            onDismiss = { choosing = null }
        )
    }
}

@Composable
private fun TvSettingRow(item: TvItem, onClick: (() -> Unit)?, modifier: Modifier, onFocused: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (focused) TvText else Color.Transparent, tween(FOCUS_MS), label = "rowBg")
    val fg by animateColorAsState(if (focused) TvInk else TvText, tween(FOCUS_MS), label = "rowFg")
    val sub by animateColorAsState(if (focused) TvInk.copy(alpha = 0.6f) else TvMuted, tween(FOCUS_MS), label = "rowSub")
    val base = modifier
        .fillMaxWidth()
        .onFocusChanged {
            focused = it.isFocused
            if (it.isFocused) onFocused()
        }
        .clip(RoundedCornerShape(14.dp))
        .background(bg)
    val interactive = when {
        onClick == null -> base.focusable()
        item.checked != null -> base.clickable(
            remember { MutableInteractionSource() }, indication = null, role = Role.Switch, onClick = onClick
        )
        else -> base.clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)
    }
    Row(
        interactive.semantics { contentDescription = item.title }.heightIn(min = 58.dp).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            item.title, color = fg, fontSize = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        val value = item.value ?: item.choices?.firstOrNull { it.first == item.selected }?.second ?: item.selected
        if (value != null) {
            Spacer(Modifier.width(20.dp))
            Text(
                value, color = sub, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 280.dp)
            )
        }
        when {
            item.checked != null -> {
                Spacer(Modifier.width(20.dp))
                TvSwitch(item.checked, focused)
            }
            item.link || item.choices != null || (item.detail != null && onClick != null) -> {
                Spacer(Modifier.width(14.dp))
                Text("›", color = sub, fontSize = 22.sp)
            }
        }
    }
}

@Composable
private fun TvSwitch(checked: Boolean, onLightRow: Boolean) {
    val knobX by animateDpAsState(if (checked) 20.dp else 2.dp, tween(150), label = "knob")
    val onTrack = if (onLightRow) TvInk else TvText
    val offTrack = if (onLightRow) Color(0x33000000) else Color(0x33FFFFFF)
    val track by animateColorAsState(if (checked) onTrack else offTrack, tween(FOCUS_MS), label = "track")
    val knob by animateColorAsState(
        when {
            checked && onLightRow -> TvText
            checked -> TvInk
            onLightRow -> Color(0xFF8A8A90)
            else -> Color(0xFFB4B4BA)
        }, tween(FOCUS_MS), label = "knobColor"
    )
    Box(Modifier.size(42.dp, 24.dp).clip(CircleShape).background(track)) {
        Box(Modifier.offset(x = knobX, y = 2.dp).size(20.dp).clip(CircleShape).background(knob))
    }
}

@Composable
internal fun TvInfoDialog(title: String, text: String, onDismiss: () -> Unit) {
    val ok = remember { FocusRequester() }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { ok.requestFocusUntilLanded() }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(min = 460.dp, max = 620.dp)
                .heightIn(max = 460.dp)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                        Key.DirectionUp, Key.DirectionDown -> {
                            val direction = if (event.key == Key.DirectionDown) 1 else -1
                            scope.launch { scroll.animateScrollBy(direction * scroll.viewportSize * 0.6f) }
                            true
                        }
                        else -> false
                    }
                }
                .clip(RoundedCornerShape(24.dp))
                .background(TvTile)
                .padding(32.dp)
        ) {
            Text(title, color = TvText, fontSize = 24.sp, fontWeight = FontWeight.Light, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(16.dp))
            Text(
                text, color = TvMuted, fontSize = 17.sp, lineHeight = 26.sp,
                modifier = Modifier.weight(1f, fill = false).verticalScroll(scroll)
            )
            if (scroll.maxValue > 0) {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.tv_scroll_hint), color = TvMuted, fontSize = 14.sp)
            }
            Spacer(Modifier.height(24.dp))
            TvPill(stringResource(R.string.tv_got_it), onDismiss, Modifier.align(Alignment.End).focusRequester(ok))
        }
    }
}

@Composable
private fun TvChoiceDialog(
    title: String,
    detail: String? = null,
    options: List<Pair<String, String>>,
    selected: String?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reading by remember { mutableStateOf(false) }
    val more = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val requesters = remember(options.size) { List(options.size) { FocusRequester() } }
    val start = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    LaunchedEffect(Unit) { if (requesters.isNotEmpty()) requesters[start].requestFocusUntilLanded() }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(min = 420.dp, max = 560.dp)
                .heightIn(max = 460.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(TvTile)
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Text(
                title, color = TvText, fontSize = 22.sp, fontWeight = FontWeight.Light,
                modifier = Modifier.padding(start = 24.dp, bottom = 12.dp),
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            if (detail != null) {
                TvPill(stringResource(R.string.tv_more_info), { reading = true }, Modifier.focusRequester(more))
                Spacer(Modifier.height(12.dp))
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                options.forEachIndexed { i, option ->
                    TvSettingRow(
                        TvItem(option.second, "", value = if (option.first == selected) "✓" else null),
                        onClick = { onPick(option.first) },
                        modifier = Modifier.focusRequester(requesters[i]),
                        onFocused = {}
                    )
                }
            }
        }
    }
    if (reading && detail != null) TvInfoDialog(title, detail) {
        reading = false
        scope.launch { more.requestFocusUntilLanded() }
    }
}

// ---- pages ----

@Composable
internal fun toggle(viewModel: MainViewModel, pref: io.github.henry753951.airplayremote.BoolPref, title: Int, desc: Int): TvItem {
    val on by viewModel.pref(pref).collectAsState()
    return TvItem(stringResource(title), stringResource(desc), checked = on, onClick = { viewModel.set(pref, !on) })
}

@Composable
internal fun TvTextDialog(
    title: String,
    placeholder: String,
    hint: String,
    error: String,
    valid: (String) -> Boolean,
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val fieldFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { fieldFocus.requestFocusUntilLanded() }
    val ok = valid(text)
    val save = { if (ok) onSave(text.trim()) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(min = 460.dp, max = 680.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(TvTile)
                .padding(32.dp)
        ) {
            Text(title, color = TvText, fontSize = 24.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(300) },
                singleLine = true,
                isError = !ok,
                placeholder = { Text(placeholder, color = TvMuted) },
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 18.sp, color = TvText),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TvText, unfocusedBorderColor = Color(0x55FFFFFF), cursorColor = TvText,
                    errorBorderColor = TvError
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                if (ok) hint else error,
                color = if (ok) TvMuted else TvError, fontSize = 15.sp,
            )
            Spacer(Modifier.height(24.dp))
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvPill(stringResource(R.string.tv_cancel), onDismiss)
                TvPill(stringResource(R.string.tv_save), { save() }, enabled = ok)
            }
        }
    }
}
