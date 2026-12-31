package io.github.henry753951.airplayremote.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.material.icons.filled.Home
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.henry753951.airplayremote.remote.input.RemoteAccessibilityService
import io.github.henry753951.airplayremote.remote.input.LocalAdbDriver
import io.github.henry753951.airplayremote.Prefs
import io.github.henry753951.airplayremote.launcher.HomeRole
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun TvRootSettings(
    viewModel: MainViewModel,
    focusIndex: Int,
    onFocusIndex: (Int) -> Unit,
    onBack: () -> Unit,
    go: (TvPage) -> Unit
) {
    val remote = remoteStatus(viewModel)
    val items = listOf(
        TvItem(stringResource(R.string.tv_cat_general), stringResource(R.string.tv_cat_general_desc), link = true,
            onClick = { go(TvPage.GENERAL) }),
        TvItem(stringResource(R.string.tv_cat_video), stringResource(R.string.tv_cat_video_desc), link = true,
            onClick = { go(TvPage.VIDEO) }),
        TvItem(stringResource(R.string.tv_cat_audio), stringResource(R.string.tv_cat_audio_desc), link = true,
            onClick = { go(TvPage.AUDIO) }),
        TvItem(stringResource(R.string.tv_cat_remote), stringResource(R.string.tv_cat_remote_desc), link = true,
            value = stringResource(remote), onClick = { go(TvPage.REMOTE) }),
        TvItem(stringResource(R.string.tv_cat_power), stringResource(R.string.tv_cat_power_desc), link = true,
            onClick = { go(TvPage.POWER) }),
        TvItem(stringResource(R.string.tv_cat_home), stringResource(R.string.tv_cat_home_desc), link = true,
            onClick = { go(TvPage.LAUNCHER) }),
        TvItem(stringResource(R.string.tv_cat_diagnostics), stringResource(R.string.tv_cat_diagnostics_desc), link = true,
            onClick = { go(TvPage.DIAGNOSTICS) }),
    )
    TvSettingsList(stringResource(R.string.tv_settings), null, items, focusIndex, onFocusIndex, onBack)
}

@Composable
internal fun TvCategory(
    viewModel: MainViewModel,
    page: TvPage,
    focusIndex: Int,
    onFocusIndex: (Int) -> Unit,
    onBack: () -> Unit,
    go: (TvPage) -> Unit
) {
    var renaming by remember { mutableStateOf(false) }
    val items = when (page) {
        TvPage.GENERAL -> generalItems(viewModel) { renaming = true }
        TvPage.VIDEO -> videoItems(viewModel, go)
        TvPage.AUDIO -> audioItems(viewModel)
        TvPage.REMOTE -> remoteItems(viewModel)
        TvPage.POWER -> powerItems(viewModel)
        TvPage.LAUNCHER -> launcherItems()
        else -> diagnosticsItems(viewModel, go)
    }
    val title = stringResource(
        when (page) {
            TvPage.GENERAL -> R.string.tv_cat_general
            TvPage.VIDEO -> R.string.tv_cat_video
            TvPage.AUDIO -> R.string.tv_cat_audio
            TvPage.REMOTE -> R.string.tv_cat_remote
            TvPage.POWER -> R.string.tv_cat_power
            TvPage.LAUNCHER -> R.string.tv_cat_home
            else -> R.string.tv_cat_diagnostics
        }
    )
    TvSettingsList(title, stringResource(R.string.tv_settings), items, focusIndex, onFocusIndex, onBack)

    if (renaming) {
        val serverName by viewModel.pref(Prefs.SERVER_NAME).collectAsState()
        TvRenameDialog(
            initial = serverName,
            onSave = { viewModel.set(Prefs.SERVER_NAME, it); renaming = false },
            onDismiss = { renaming = false }
        )
    }
}

/** 018: the actions of the old Home menu of the Home screen. The Home screen reads them when it comes back. */
@Composable
private fun launcherItems(): List<TvItem> {
    val ctx = LocalContext.current
    var isDefault by remember { mutableStateOf(HomeRole.isDefault(ctx)) }
    var glass by remember { mutableStateOf(HomeRole.glass(ctx)) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isDefault = HomeRole.isDefault(ctx)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { isDefault = HomeRole.isDefault(ctx) }
    return HomeRole.rows(isDefault, remember { io.github.henry753951.airplayremote.launcher.CrashGuard.otherHomes(ctx) }).map { row ->
        when (row) {
            HomeRole.Row.MAKE_DEFAULT -> TvItem(
                stringResource(R.string.home_make_default), stringResource(R.string.home_make_default_desc),
                onClick = {
                    try { request.launch(HomeRole.requestIntent(ctx)) } catch (_: Exception) {
                        Toast.makeText(ctx, R.string.home_cannot_open, Toast.LENGTH_SHORT).show()
                    }
                },
            )
            HomeRole.Row.GLASS -> TvItem(
                stringResource(R.string.home_glass), stringResource(R.string.home_glass_desc), checked = glass,
                onClick = { glass = !glass; HomeRole.setGlass(ctx, glass) },
            )
            HomeRole.Row.RESTORE -> TvItem(
                stringResource(R.string.home_restore_old), stringResource(R.string.home_restore_old_desc),
                onClick = {
                    if (HomeRole.restore(ctx)) Toast.makeText(ctx, R.string.home_restored, Toast.LENGTH_LONG).show()
                    isDefault = HomeRole.isDefault(ctx)
                },
            )
        }
    }
}

@Composable
private fun generalItems(viewModel: MainViewModel, onRename: () -> Unit): List<TvItem> {
    val serverName by viewModel.pref(Prefs.SERVER_NAME).collectAsState()
    val launchOnConnect by viewModel.pref(Prefs.LAUNCH_ON_CONNECT).collectAsState()
    val ctx = LocalContext.current
    var hasOverlayPermission by remember { mutableStateOf(canAutoLaunch(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hasOverlayPermission = canAutoLaunch(ctx) }
    val autoLaunch = launchOnConnect && hasOverlayPermission
    return listOf(
        TvItem(stringResource(R.string.tv_name), stringResource(R.string.tv_name_desc), value = serverName, onClick = onRename),
        TvItem(
            stringResource(R.string.setting_launch_on_connect),
            stringResource(
                if (launchOnConnect && !hasOverlayPermission) R.string.setting_launch_on_connect_no_permission
                else R.string.setting_launch_on_connect_desc
            ),
            checked = autoLaunch,
            onClick = {
                viewModel.set(Prefs.LAUNCH_ON_CONNECT, !autoLaunch)
                if (!autoLaunch && !canAutoLaunch(ctx)) openOverlaySettings(ctx)
            }
        ),
        toggle(viewModel, Prefs.ALLOW_NEW_CONN, R.string.setting_allow_new_conn, R.string.setting_allow_new_conn_desc),
    ) + languageItems() + cityItems(viewModel)
}

/** 007 US2: the language of Telik apart from the TV language. The system recreates the screens. */
@Composable
private fun languageItems(): List<TvItem> {
    val ctx = LocalContext.current
    val lm = ctx.getSystemService(android.app.LocaleManager::class.java)
    val current = lm.applicationLocales.takeIf { !it.isEmpty }?.get(0)?.toLanguageTag() ?: ""
    val choices = listOf(
        "" to stringResource(R.string.tv_language_system),
        "en" to "English",
        "ru" to "Русский",
        "zh-TW" to "繁體中文",
    )
    val key = choices.firstOrNull { it.first.isNotEmpty() && current.startsWith(it.first) }?.first ?: ""
    return listOf(
        TvItem(
            stringResource(R.string.tv_language), stringResource(R.string.tv_language_desc),
            choices = choices, selected = key,
            onPick = { tag ->
                lm.applicationLocales = if (tag.isEmpty()) android.os.LocaleList.getEmptyLocaleList() else android.os.LocaleList.forLanguageTags(tag)
            },
        ),
    )
}

/** 006 US9: the city for the weather. Empty: the city of the time zone. */
@Composable
private fun cityItems(viewModel: MainViewModel): List<TvItem> {
    val city by viewModel.pref(Prefs.WEATHER_CITY).collectAsState()
    var editing by remember { mutableStateOf(false) }
    if (editing) {
        TvTextDialog(
            title = stringResource(R.string.tv_weather_city),
            placeholder = io.github.henry753951.airplayremote.weather.Weather.zoneCity(java.util.TimeZone.getDefault().id).orEmpty(),
            hint = stringResource(R.string.tv_weather_city_hint),
            error = "",
            valid = { it.length <= 80 },
            initial = city,
            onSave = {
                viewModel.set(Prefs.WEATHER_CITY, it)
                io.github.henry753951.airplayremote.weather.Weather.forget()
                editing = false
            },
            onDismiss = { editing = false },
        )
    }
    return listOf(
        TvItem(
            stringResource(R.string.tv_weather_city), stringResource(R.string.tv_weather_city_desc),
            value = city.ifBlank { stringResource(R.string.tv_weather_city_auto) },
            onClick = { editing = true },
        ),
    )
}

@Composable
private fun videoItems(viewModel: MainViewModel, go: (TvPage) -> Unit): List<TvItem> {
    val resolution by viewModel.pref(Prefs.RESOLUTION).collectAsState()
    val maxFps by viewModel.pref(Prefs.MAX_FPS).collectAsState()
    val colorRange by viewModel.pref(Prefs.COLOR_RANGE).collectAsState()
    val h265 by viewModel.pref(Prefs.H265).collectAsState()
    val auto = stringResource(R.string.chip_auto)
    // keep a custom value from the advanced page visible and selectable
    fun withCurrent(base: List<Pair<String, String>>, current: String) =
        if (base.any { it.first == current }) base else base + (current to current)
    val resolutions = withCurrent(
        listOf(
            Prefs.AUTO to auto, "1280x720" to "1280×720", "1920x1080" to "1920×1080", "3840x2160" to "3840×2160",
            Prefs.LANDSCAPE to stringResource(R.string.chip_device_landscape),
            Prefs.PORTRAIT to stringResource(R.string.chip_device_portrait),
        ), resolution
    )
    val fpsOptions = withCurrent(listOf("24", "30", "60").map { it to it }, maxFps.toString())
    return listOf(
        toggle(viewModel, Prefs.AUTO_FULLSCREEN, R.string.setting_auto_fullscreen, R.string.setting_auto_fullscreen_desc),
        TvItem(
            stringResource(R.string.setting_resolution), stringResource(R.string.tv_resolution_desc),
            choices = resolutions, selected = resolution, onPick = { viewModel.set(Prefs.RESOLUTION, it) }
        ),
        TvItem(
            stringResource(R.string.tv_fps), stringResource(R.string.tv_fps_desc),
            choices = fpsOptions, selected = maxFps.toString(),
            onPick = { v -> v.toIntOrNull()?.let { viewModel.set(Prefs.MAX_FPS, it) } }
        ),
        TvItem(
            stringResource(R.string.tv_color_range), stringResource(R.string.tv_color_range_desc),
            choices = listOf(
                Prefs.AUTO to auto,
                "full" to stringResource(R.string.tv_color_range_full),
                "limited" to stringResource(R.string.tv_color_range_limited),
            ),
            selected = colorRange, onPick = { viewModel.set(Prefs.COLOR_RANGE, it) }
        ),
        TvItem(
            stringResource(R.string.tv_hevc), stringResource(R.string.tv_hevc_desc),
            choices = listOf(
                Prefs.AUTO to auto,
                Prefs.ON to stringResource(R.string.chip_on),
                Prefs.OFF to stringResource(R.string.chip_off),
            ),
            selected = h265, onPick = { viewModel.set(Prefs.H265, it) }
        ),
        toggle(viewModel, Prefs.OVERSCANNED, R.string.tv_overscan, R.string.tv_overscan_desc),
        TvItem(
            stringResource(R.string.tv_grayscale), stringResource(R.string.tv_grayscale_desc),
            link = true, onClick = { go(TvPage.GRAYSCALE) }
        ),
    )
}

@Composable
private fun audioItems(viewModel: MainViewModel): List<TvItem> {
    val latency by viewModel.pref(Prefs.AUDIO_LATENCY_MS).collectAsState()
    val off = stringResource(R.string.chip_off)
    val steps = listOf(100, 200, 300, 500)
    val latencies = listOf("-1" to off) +
        (steps + latency.takeIf { it >= 0 && it !in steps }).filterNotNull().sorted()
            .map { it.toString() to stringResource(R.string.tv_ms, it) }
    return listOf(
        toggle(viewModel, Prefs.SYNC_CLIENT_VOLUME, R.string.setting_sync_client_volume, R.string.setting_sync_client_volume_desc),
        TvItem(
            stringResource(R.string.tv_audio_delay), stringResource(R.string.tv_audio_delay_desc),
            choices = latencies, selected = latency.toString(),
            onPick = { v -> v.toIntOrNull()?.let { viewModel.set(Prefs.AUDIO_LATENCY_MS, it) } }
        ),
        toggle(viewModel, Prefs.AUDIO_AUTO_BUFFER, R.string.tv_audio_smooth, R.string.tv_audio_auto_buffer_desc),
        toggle(viewModel, Prefs.HEADPHONES_AUTO_CONNECT, R.string.tv_headphones_auto, R.string.tv_headphones_auto_desc),
    )
}

@Composable
private fun remoteItems(viewModel: MainViewModel): List<TvItem> {
    val ctx = LocalContext.current
    val status = remoteStatus(viewModel)
    // neither flag is observable; poll only while this page is on screen
    var adb by remember { mutableStateOf(LocalAdbDriver.isConnected.get()) }
    var access by remember { mutableStateOf(RemoteAccessibilityService.isServiceRunning) }
    LaunchedEffect(Unit) {
        while (true) {
            adb = LocalAdbDriver.isConnected.get()
            access = RemoteAccessibilityService.isServiceRunning
            delay(2000)
        }
    }
    val on = stringResource(R.string.tv_state_on)
    val off = stringResource(R.string.tv_state_off)
    return listOf(
        toggle(viewModel, Prefs.REMOTE_ENABLED, R.string.tv_remote_enable, R.string.tv_remote_enable_desc),
        TvItem(
            stringResource(R.string.tv_remote_status), stringResource(R.string.tv_remote_status_desc),
            value = stringResource(status)
        ),
        TvItem(
            stringResource(R.string.tv_remote_access), stringResource(R.string.tv_remote_access_desc),
            value = if (access) on else off, link = true,
            onClick = {
                try {
                    ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: ActivityNotFoundException) {
                }
            }
        ),
        TvItem(
            stringResource(R.string.tv_remote_adb), stringResource(R.string.tv_remote_adb_desc),
            value = stringResource(if (adb) R.string.tv_state_ready else R.string.tv_state_not_ready)
        ),
        TvItem(
            stringResource(R.string.tv_remote_dpad), stringResource(R.string.tv_remote_dpad_short),
            detail = stringResource(R.string.tv_remote_dpad_desc)
        ),
    ) + shortcutItems(viewModel) + mcpItems(viewModel) + iphoneItems(viewModel)
}

@Composable
private fun powerItems(viewModel: MainViewModel): List<TvItem> {
    val standby by viewModel.pref(Prefs.STANDBY_REACHABLE).collectAsState()
    return listOf(
    toggle(viewModel, Prefs.BOOT_AUTO_START, R.string.setting_boot_auto_start, R.string.setting_boot_auto_start_desc),
    TvItem(
        stringResource(R.string.tv_power_mode), stringResource(R.string.tv_power_mode_short),
        detail = stringResource(R.string.tv_power_mode_desc),
        choices = listOf(
            Prefs.ON to stringResource(R.string.tv_power_standby),
            Prefs.OFF to stringResource(R.string.tv_power_saving),
        ),
        selected = if (standby) Prefs.ON else Prefs.OFF,
        onPick = { viewModel.set(Prefs.STANDBY_REACHABLE, it == Prefs.ON) }
    ),
    toggle(viewModel, Prefs.KEEP_SCREEN_ON, R.string.setting_keep_screen_on, R.string.setting_keep_screen_on_desc),
    toggle(viewModel, Prefs.AUTO_START, R.string.setting_auto_start, R.string.setting_auto_start_desc),
) + albumItems()
}

/** 006 US5: the link of an iCloud shared album for the screensaver. The link stays on the TV. */
@Composable
private fun albumItems(): List<TvItem> {
    val ctx = LocalContext.current
    var link by remember { mutableStateOf(io.github.henry753951.airplayremote.screensaver.ScreensaverStore.albumLink(ctx)) }
    var editing by remember { mutableStateOf(false) }
    if (editing) {
        TvTextDialog(
            title = stringResource(R.string.tv_album),
            placeholder = "https://www.icloud.com/sharedalbum/#…",
            hint = stringResource(R.string.tv_album_hint),
            error = stringResource(R.string.tv_album_error),
            valid = { it.isBlank() || io.github.henry753951.airplayremote.screensaver.SharedAlbum.token(it) != null },
            initial = link.orEmpty(),
            onSave = {
                io.github.henry753951.airplayremote.screensaver.ScreensaverStore.setAlbumLink(ctx, it)
                link = io.github.henry753951.airplayremote.screensaver.ScreensaverStore.albumLink(ctx)
                editing = false
            },
            onDismiss = { editing = false },
        )
    }
    return listOf(
        TvItem(
            stringResource(R.string.tv_album), stringResource(R.string.tv_album_desc),
            value = stringResource(if (link != null) R.string.tv_album_set else R.string.tv_album_none),
            onClick = { editing = true },
        ),
    )
}

@Composable
private fun diagnosticsItems(viewModel: MainViewModel, go: (TvPage) -> Unit): List<TvItem> = listOf(
    TvItem(stringResource(R.string.tab_logs), stringResource(R.string.tv_logs_desc), link = true,
        onClick = { go(TvPage.LOGS) }),
    toggle(viewModel, Prefs.DEBUG_ENABLED, R.string.setting_debug_overlay, R.string.setting_debug_overlay_desc),
    TvItem(stringResource(R.string.tv_advanced), stringResource(R.string.tv_advanced_desc), link = true,
        onClick = { go(TvPage.ADVANCED) }),
)
