package io.github.henry753951.airplayremote.ui

import androidx.compose.material.icons.filled.Home
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import io.github.henry753951.airplayremote.Prefs
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

/** Spec 017: iPhone notifications over Bluetooth LE. The status, the private mode and the apps show while it is on. */
@Composable
internal fun iphoneItems(viewModel: MainViewModel): List<TvItem> {
    val ctx = LocalContext.current
    val on by viewModel.pref(Prefs.IPHONE_NOTIFICATIONS).collectAsState()
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
    ) { result -> if (result.filterKeys { it in io.github.henry753951.airplayremote.ancs.IphoneLink.PERMISSIONS }.values.all { it }) viewModel.set(Prefs.IPHONE_NOTIFICATIONS, true) }
    val toggleItem = TvItem(
        stringResource(R.string.setting_iphone), stringResource(R.string.setting_iphone_desc), checked = on,
        onClick = {
            when {
                on -> viewModel.set(Prefs.IPHONE_NOTIFICATIONS, false)
                io.github.henry753951.airplayremote.ancs.IphoneLink.hasPermissions(ctx) -> viewModel.set(Prefs.IPHONE_NOTIFICATIONS, true)
                else -> ask.launch(io.github.henry753951.airplayremote.ancs.IphoneLink.PERMISSIONS + android.Manifest.permission.POST_NOTIFICATIONS)
            }
        },
    )
    if (!on) return listOf(toggleItem, batteryItem(viewModel))
    val state by io.github.henry753951.airplayremote.ancs.IphoneLink.state.collectAsState()
    val name = state.name ?: "TV"
    val status = stringResource(
        when (state.status) {
            io.github.henry753951.airplayremote.ancs.IphoneLink.Status.OFF -> R.string.tv_state_off
            io.github.henry753951.airplayremote.ancs.IphoneLink.Status.NO_PERMISSION -> R.string.setting_iphone_no_permission
            io.github.henry753951.airplayremote.ancs.IphoneLink.Status.NO_BLUETOOTH -> R.string.setting_iphone_no_bluetooth
            io.github.henry753951.airplayremote.ancs.IphoneLink.Status.WAITING -> R.string.setting_iphone_waiting
            io.github.henry753951.airplayremote.ancs.IphoneLink.Status.PAIRING -> R.string.setting_iphone_pairing
            io.github.henry753951.airplayremote.ancs.IphoneLink.Status.CONNECTED -> R.string.setting_iphone_connected
            io.github.henry753951.airplayremote.ancs.IphoneLink.Status.NO_ANCS -> R.string.setting_iphone_no_ancs
        }
    )
    val apps = remember { ctx.getSharedPreferences(io.github.henry753951.airplayremote.ancs.IphoneNotifications.APPS, android.content.Context.MODE_PRIVATE) }
    val offText by viewModel.pref(Prefs.IPHONE_APPS_OFF).collectAsState()
    val off = io.github.henry753951.airplayremote.ancs.IphoneRules.parseOff(offText)
    val panelMode by viewModel.pref(Prefs.IPHONE_PANEL).collectAsState()
    val appItems = apps.all.filter { (k, v) -> !k.contains('#') && v is String }
        .map { (k, v) -> k to (v as String) }
        .sortedBy { it.second.lowercase() }
        .map { (bundle, appName) ->
            TvItem(
                appName, bundle, checked = bundle !in off,
                onClick = {
                    val next = if (bundle in off) off - bundle else off + bundle
                    viewModel.set(Prefs.IPHONE_APPS_OFF, io.github.henry753951.airplayremote.ancs.IphoneRules.formatOff(next))
                },
            )
        }
    return listOf(
        toggleItem,
        TvItem(
            stringResource(R.string.setting_iphone_status), stringResource(R.string.setting_iphone_status_desc, name),
            value = status,
            detail = stringResource(R.string.setting_iphone_howto, name) +
                if (state.status == io.github.henry753951.airplayremote.ancs.IphoneLink.Status.NO_ANCS) "\n\n" + stringResource(R.string.setting_iphone_no_ancs_desc) else "",
        ),
        toggle(viewModel, Prefs.IPHONE_PRIVATE, R.string.setting_iphone_private, R.string.setting_iphone_private_desc),
        TvItem(
            stringResource(R.string.setting_iphone_panel), stringResource(R.string.setting_iphone_panel_desc),
            choices = listOf(
                io.github.henry753951.airplayremote.ancs.IphoneRules.PANEL_FULL to stringResource(R.string.setting_iphone_panel_full),
                io.github.henry753951.airplayremote.ancs.IphoneRules.PANEL_COMPACT to stringResource(R.string.setting_iphone_panel_compact),
                io.github.henry753951.airplayremote.ancs.IphoneRules.PANEL_LIST to stringResource(R.string.setting_iphone_panel_list),
            ),
            selected = panelMode, onPick = { viewModel.set(Prefs.IPHONE_PANEL, it) },
        ),
        toggle(viewModel, Prefs.IPHONE_CALLS_ONLY_VIDEO, R.string.setting_iphone_calls_only, R.string.setting_iphone_calls_only_desc),
        batteryItem(viewModel),
    ) + appItems
}

/** Spec 020 plan D5: the battery pills on the Home screen. The switch asks for the scan permission. */
@Composable
private fun batteryItem(viewModel: MainViewModel): TvItem {
    val ctx = LocalContext.current
    val on by viewModel.pref(Prefs.BATTERY_NEARBY).collectAsState()
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) viewModel.set(Prefs.BATTERY_NEARBY, true) }
    return TvItem(
        stringResource(R.string.setting_battery), stringResource(R.string.setting_battery_desc), checked = on,
        onClick = {
            when {
                on -> viewModel.set(Prefs.BATTERY_NEARBY, false)
                io.github.henry753951.airplayremote.battery.AirPodsScanner.hasPermission(ctx) -> viewModel.set(Prefs.BATTERY_NEARBY, true)
                else -> ask.launch(android.Manifest.permission.BLUETOOTH_SCAN)
            }
        },
    )
}

/** Spec 011: the MCP server for agents. The token and the command show only while it is on. */
@Composable
internal fun mcpItems(viewModel: MainViewModel): List<TvItem> {
    val ctx = LocalContext.current
    val on by viewModel.pref(Prefs.MCP_ENABLED).collectAsState()
    val toggleItem = toggle(viewModel, Prefs.MCP_ENABLED, R.string.setting_mcp, R.string.setting_mcp_desc)
    if (!on) return listOf(toggleItem)
    var token by remember { mutableStateOf(io.github.henry753951.airplayremote.mcp.McpToken.get(ctx)) }
    val ip = remember { io.github.henry753951.airplayremote.platform.LocalNetworkAddress.get(ctx) ?: "TV" }
    val url = "http://$ip:${io.github.henry753951.airplayremote.mcp.McpHttp.PORT}${io.github.henry753951.airplayremote.mcp.McpHttp.PATH}"
    return listOf(
        toggleItem,
        TvItem(
            stringResource(R.string.setting_mcp_token), token,
            detail = stringResource(R.string.setting_mcp_command, mcpCommand(url, token)),
        ),
        TvItem(
            stringResource(R.string.setting_shortcuts_renew), stringResource(R.string.setting_shortcuts_renew_desc),
            onClick = { token = io.github.henry753951.airplayremote.mcp.McpToken.renew(ctx) },
        ),
        toggle(viewModel, Prefs.WATCH_JOURNAL, R.string.setting_watch_journal, R.string.setting_watch_journal_desc),
    ) + cloudItems(viewModel, ip)
}

/** Spec 012: access from claude.ai through a Cloudflare tunnel. */
@Composable
private fun cloudItems(viewModel: MainViewModel, ip: String): List<TvItem> {
    val ctx = LocalContext.current
    val on by viewModel.pref(Prefs.CLOUD_ENABLED).collectAsState()
    val toggleItem = toggle(viewModel, Prefs.CLOUD_ENABLED, R.string.setting_cloud, R.string.setting_cloud_desc)
    if (!on) return listOf(toggleItem)
    val state by io.github.henry753951.airplayremote.cloud.CloudTunnel.state.collectAsState()
    var setup by remember { mutableStateOf(false) }
    var agents by remember { androidx.compose.runtime.mutableIntStateOf(io.github.henry753951.airplayremote.mcp.McpServer.oauth(ctx).clientCount()) }
    if (setup) {
        val code = remember { io.github.henry753951.airplayremote.mcp.McpServer.setupCode.renew() }
        CloudSetupDialog("http://$ip:${io.github.henry753951.airplayremote.mcp.McpHttp.PORT}/setup?code=$code", code) { setup = false }
    }
    val status = stringResource(
        when (state.status) {
            io.github.henry753951.airplayremote.cloud.CloudState.Status.OFF -> R.string.tv_state_off
            io.github.henry753951.airplayremote.cloud.CloudState.Status.NO_TOKEN -> R.string.setting_cloud_no_token
            io.github.henry753951.airplayremote.cloud.CloudState.Status.STARTING -> R.string.setting_cloud_starting
            io.github.henry753951.airplayremote.cloud.CloudState.Status.CONNECTED -> R.string.setting_cloud_connected
            io.github.henry753951.airplayremote.cloud.CloudState.Status.RETRYING -> R.string.setting_cloud_retrying
        }
    )
    val url = state.hostname?.let { "https://$it${io.github.henry753951.airplayremote.mcp.McpHttp.PATH}" }
    return listOf(
        toggleItem,
        TvItem(
            stringResource(R.string.setting_cloud_status), url ?: stringResource(R.string.setting_cloud_status_desc),
            value = status,
            detail = listOfNotNull(
                url?.let { stringResource(R.string.setting_cloud_connector, it) },
                state.error,
                state.lines.takeLast(6).joinToString("\n").takeIf { it.isNotEmpty() },
            ).joinToString("\n\n").ifEmpty { null },
        ),
        TvItem(
            stringResource(R.string.setting_cloud_token), stringResource(R.string.setting_cloud_token_desc),
            onClick = { setup = true },
        ),
        TvItem(
            stringResource(R.string.setting_cloud_revoke), stringResource(R.string.setting_cloud_revoke_desc, agents),
            onClick = {
                io.github.henry753951.airplayremote.mcp.McpServer.oauth(ctx).revokeAll()
                agents = 0
            },
        ),
    )
}

/** The QR code of the local setup page, where the phone pastes the tunnel token (spec 012 D6). */
@Composable
private fun CloudSetupDialog(url: String, code: String, onDismiss: () -> Unit) {
    val qr = remember(url) {
        val m = com.google.zxing.qrcode.QRCodeWriter().encode(url, com.google.zxing.BarcodeFormat.QR_CODE, 360, 360)
        val b = android.graphics.Bitmap.createBitmap(m.width, m.height, android.graphics.Bitmap.Config.RGB_565)
        for (y in 0 until m.height) for (x in 0 until m.width) b.setPixel(x, y, if (m.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        b.asImageBitmap()
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.widthIn(min = 460.dp, max = 720.dp).clip(RoundedCornerShape(24.dp)).background(TvTile).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.setting_cloud_token), color = TvText, fontSize = 24.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(16.dp))
            androidx.compose.foundation.Image(qr, contentDescription = url, modifier = Modifier.size(260.dp))
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.setting_cloud_setup_hint, url, code), color = TvMuted, fontSize = 16.sp)
        }
    }
}

internal fun mcpCommand(url: String, token: String) =
    "claude mcp add --transport http telik $url --header \"Authorization: Bearer $token\""

/** Spec 006 US7: Siri Shortcuts. The token shows only while the endpoint is on. */
@Composable
internal fun shortcutItems(viewModel: MainViewModel): List<TvItem> {
    val ctx = LocalContext.current
    val on by viewModel.pref(Prefs.SHORTCUTS_ENABLED).collectAsState()
    val toggleItem = toggle(viewModel, Prefs.SHORTCUTS_ENABLED, R.string.setting_shortcuts, R.string.setting_shortcuts_desc)
    if (!on) return listOf(toggleItem)
    var token by remember { mutableStateOf(io.github.henry753951.airplayremote.shortcuts.ShortcutToken.get(ctx)) }
    val ip = remember { io.github.henry753951.airplayremote.platform.LocalNetworkAddress.get(ctx) ?: "TV" }
    val example = "http://$ip:${io.github.henry753951.airplayremote.shortcuts.ShortcutApi.PORT}/v1/open?app=com.google.android.youtube.tv"
    return listOf(
        toggleItem,
        TvItem(
            stringResource(R.string.setting_shortcuts_token), token,
            detail = stringResource(R.string.setting_shortcuts_example, example),
        ),
        TvItem(
            stringResource(R.string.setting_shortcuts_renew), stringResource(R.string.setting_shortcuts_renew_desc),
            onClick = { token = io.github.henry753951.airplayremote.shortcuts.ShortcutToken.renew(ctx) },
        ),
    )
}
