package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.draw.clip
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import io.github.henry753951.airplayremote.R
import androidx.compose.ui.graphics.asImageBitmap
import io.github.henry753951.airplayremote.ui.requestFocusUntilLanded

/**
 * 017 US5: the list of notifications at the right side. OK removes a card. Back closes the list (LauncherActivity).
 * The text shows only here, in memory.
 */
@Composable
internal fun NotificationList(
    items: List<io.github.henry753951.airplayremote.ancs.StoredNotification>,
    fancy: Boolean,
    onDismiss: (io.github.henry753951.airplayremote.ancs.StoredNotification) -> Unit,
) {
    val ctx = LocalContext.current
    val timeFormat = remember { android.text.format.DateFormat.getTimeFormat(ctx) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.CenterEnd) {
        val first = remember { FocusRequester() }
        LaunchedEffect(Unit) { first.requestFocusUntilLanded() }
        // After a card goes away, the focus goes to the card that takes its place.
        LaunchedEffect(items.size) { if (items.isNotEmpty()) runCatching { first.requestFocus() } }
        // Spec 021 D4: a floating rounded panel with a dark material, as the side panels of tvOS.
        Column(
            Modifier.fillMaxHeight().padding(top = 24.dp, bottom = 24.dp, end = 24.dp).width(440.dp)
                .background(Color(0xFF1C1C1E), RoundedCornerShape(28.dp))
                .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.home_notifications), color = Color.White, fontSize = TvType.Title1, fontWeight = FontWeight.Bold)
            if (items.isEmpty()) {
                Text(stringResource(R.string.home_notifications_empty), Modifier.focusRequester(first).focusable(), color = Color.White.copy(alpha = 0.6f), fontSize = TvType.Headline)
            }
            androidx.compose.foundation.lazy.LazyColumn(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp, horizontal = 4.dp),
            ) {
                itemsIndexed(items, key = { _, n -> n.key }) { i, n ->
                    val icon = remember(n.pkg) {
                        if (n.iphoneUid != null) io.github.henry753951.airplayremote.ancs.IphoneNotifications.icon(ctx, n.pkg)?.asImageBitmap()
                        else runCatching { ctx.packageManager.getApplicationIcon(n.pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
                    }
                    Control(
                        fancy, if (i == 0) Modifier.fillMaxWidth().focusRequester(first) else Modifier.fillMaxWidth(),
                        RoundedCornerShape(18.dp), {}, { onDismiss(n) }, platter = Color.White.copy(alpha = 0.08f),
                    ) { color ->
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (icon != null) {
                                Image(icon, null, Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
                            } else {
                                Box(Modifier.size(40.dp).background(Color(0xFF3A3A3C), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                    Text(n.app.take(1).uppercase(), color = Color.White, fontSize = TvType.Body, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        n.app.uppercase(), Modifier.weight(1f), color = color.copy(alpha = 0.6f), fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(timeFormat.format(java.util.Date(n.time)), color = color.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1)
                                }
                                if (n.title.isNotBlank()) Text(n.title, color = color, fontSize = TvType.Body, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (n.text.isNotBlank()) Text(n.text, color = color.copy(alpha = 0.85f), fontSize = TvType.Body, lineHeight = 20.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            Text(stringResource(R.string.home_notifications_hint), color = Color.White.copy(alpha = 0.4f), fontSize = TvType.Caption)
        }
    }
}

/** A menu row: all rows of a menu have one width. */
@Composable
internal fun MenuButton(label: String, fancy: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) =
    ActionButton(label, fancy, modifier.fillMaxWidth(), wide = true, onClick = onClick)

/** Centered glass menu over a dim screen, with the title of the app. Back closes it (in the activity). */
@Composable
internal fun ModalMenu(title: String, content: @Composable (Modifier) -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
        val first = remember { FocusRequester() }
        LaunchedEffect(Unit) { first.requestFocusUntilLanded() }
        Column(
            Modifier.width(320.dp).background(Color(0xF2161A22), RoundedCornerShape(24.dp))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp)).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                title, Modifier.padding(bottom = 6.dp), color = Color.White, fontSize = TvType.Title3,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            content(Modifier.focusRequester(first))
        }
    }
}

@Composable
internal fun PermissionHint(text: String, fancy: Boolean, onAllow: () -> Unit, onDismiss: () -> Unit) {
    // The text part is the Allow button: it spans the row, so Up from any tile below lands on it.
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        FocusTile(fancy, Modifier.weight(1f), false, {}, onAllow, null, grow = 1.02f, shadow = false) {
            Row(
                Modifier.fillMaxWidth().glassPanel(TileShape, fancy).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(text, Modifier.weight(1f), color = Color.White, fontSize = TvType.Body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.btn_allow) + " ›", color = Color.White, fontSize = TvType.Body, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
        ActionButton(stringResource(R.string.home_np_not_now), fancy, onClick = onDismiss)
    }
}
