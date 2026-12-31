package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberCoroutineScope
import io.github.henry753951.airplayremote.launcher.WatchNextItem
import androidx.compose.runtime.derivedStateOf
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.snapshotFlow
import io.github.henry753951.airplayremote.launcher.Recent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.togetherWith
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.launcher.AppTile
import io.github.henry753951.airplayremote.launcher.Attention
import io.github.henry753951.airplayremote.launcher.Attentions
import io.github.henry753951.airplayremote.launcher.Favorites
import io.github.henry753951.airplayremote.ui.TvHomeEntry
import io.github.henry753951.airplayremote.ui.requestFocusUntilLanded
import io.github.henry753951.airplayremote.ui.theme.AirPlayTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun HomeScreen(
    state: HomeState,
    onFirstFrame: () -> Unit,
    onLaunch: (AppTile) -> Unit,
    onWatchNext: (WatchNextItem) -> Unit,
    onTelik: () -> Unit,
    onTelikEntry: (TvHomeEntry) -> Unit,
    onAttention: (Attention) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onNowPlaying: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onAllowNowPlaying: () -> Unit,
    onDismissNowPlaying: () -> Unit,
    onAllowListings: () -> Unit,
    onDismissListings: () -> Unit,
    onEditFavorite: (String?) -> Unit,
    onMoveFavorite: (String, Int) -> Unit,
    onInput: (String) -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onSleep: () -> Unit,
    onEdit: (String) -> Unit,
    onCloseEdit: () -> Unit,
    onMove: (String, Int) -> Unit,
    onHide: (String, Boolean) -> Unit,
    onInfo: (String) -> Unit,
    onAppMenu: (String?) -> Unit,
    onStopApp: (String) -> Unit,
    onShortcut: (String, String) -> Unit,
    onUninstall: (String) -> Unit,
    onNotifications: (Boolean) -> Unit = {},
    onDismissNotification: (io.github.henry753951.airplayremote.ancs.StoredNotification) -> Unit = {},
) = AirPlayTheme {
    // Frame watch (FR-012): slow frames while focus moves switch the effects to plain.
    var slow by remember { mutableStateOf(false) }
    // Read only in snapshotFlow and in callbacks: a focus change does not recompose this scope (FR-022).
    val focusStamp = remember { mutableIntStateOf(0) }
    val fancy = state.glass && !slow
    val frames = remember { FrameWatch() }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        frames.resumed(android.os.SystemClock.elapsedRealtime())
        slow = false
        onPauseOrDispose { }
    }

    LaunchedEffect(Unit) { withFrameNanos { }; onFirstFrame() }
    LaunchedEffect(Unit) {
        snapshotFlow { focusStamp.intValue }.collectLatest { stamp ->
            if (stamp == 0 || slow) return@collectLatest
            var last = 0L
            var sum = 0L
            var n = 0
            // The loop asks for each frame, so each gap is one frame, also a long one.
            withTimeoutOrNull(500) {
                while (true) {
                    withFrameNanos { t ->
                        if (last != 0L) { sum += t - last; n++ }
                        last = t
                    }
                }
            }
            if (n >= 3 && frames.isSlow(android.os.SystemClock.elapsedRealtime(), sum / n / 1_000_000)) slow = true
        }
    }

    val editing = state.editing
    val gridTiles = if (editing != null) state.editTiles else state.tiles
    val firstTile = remember { FocusRequester() }
    val moveFocus = remember { FocusRequester() }
    // A menu returns the focus to the tile that opened it, or to the first tile when that tile is gone.
    val originFocus = remember { FocusRequester() }
    var origin by remember { mutableStateOf<String?>(null) }
    val menuOpen = state.appMenu != null || state.editingFavorite != null
    LaunchedEffect(menuOpen) {
        if (menuOpen || origin == null) return@LaunchedEffect
        val back = runCatching { originFocus.requestFocus() }.getOrDefault(false)
        if (!back) firstTile.requestFocusUntilLanded()
        origin = null
    }
    // The moved tile changes its place in the grid; the focus goes with it.
    LaunchedEffect(editing, gridTiles.map { it.packageName }) { if (editing != null) moveFocus.requestFocusUntilLanded() }
    val scroll = rememberScrollState()
    val bellFocus = remember { FocusRequester() }
    var notificationsShown by remember { mutableStateOf(false) }
    val titleShown = remember { derivedStateOf { scroll.value == 0 } }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // The item in focus drives the backdrop and the title area, as on the Apple TV Home screen.
    val info = remember { mutableStateOf<FocusInfo?>(null) }
    val focusOn: (FocusInfo) -> Unit = remember { { i -> info.value = i; focusStamp.intValue++ } }
    // T058, as the tvOS Top Shelf: a focused app with channels shows its programs, one every 6 seconds.
    val shelf = remember { mutableStateOf<io.github.henry753951.airplayremote.launcher.PreviewItem?>(null) }
    val previews = androidx.compose.runtime.rememberUpdatedState(state.previews)
    LaunchedEffect(Unit) {
        // The programs can load after the focus, so a new list counts too.
        snapshotFlow { info.value?.pkg?.let { it to previews.value[it].orEmpty().distinctBy { p -> p.artUri } } }.collectLatest { target ->
            // Spec 034 US7: a widget or the top bar has no art of its own, so the art of the last app stays.
            val (pkg, list) = target ?: return@collectLatest
            if (shelf.value?.packageName != pkg) shelf.value = null
            if (list.isEmpty()) return@collectLatest
            if (shelf.value == null) delay(300)
            var i = 0
            while (true) {
                shelf.value = list[i++ % list.size]
                delay(6_000)
            }
        }
    }
    // 006 US9: the weather of the clock and the forecast. Read only in Clock and FocusTitle.
    val weather = remember { mutableStateOf<io.github.henry753951.airplayremote.weather.WeatherReport?>(null) }
    val weatherCtx = LocalContext.current.applicationContext
    LaunchedEffect(Unit) {
        while (true) {
            weather.value = withContext(Dispatchers.IO) { io.github.henry753951.airplayremote.weather.Weather.report(weatherCtx) }
            delay(10 * 60_000L)
        }
    }
    val playing by rememberLingering(state.nowPlaying)
    // Only the weather and the battery choose the place, so music or a timer never moves the rows below.
    val constant = listOf(weather.value != null, state.batteries.isNotEmpty()).count { it }
    val widgets = if (editing != null) 0 else constant + listOf(playing != null, state.sleepEnd != null).count { it }
    val widgetsBeside = WidgetRules.besideFavorites(state.favorites.size, constant)
    val dockRows = (if (editing == null && state.favorites.isNotEmpty()) 1 else 0) + if (widgets > 0 && !widgetsBeside) 1 else 0
    // Row 0 is the dock. Without it, row 1 has its place.
    val topRows = if (dockRows > 0) 0 else 1
    val screenPx = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height
    val screenHeight = with(density) { screenPx.toDp().value.toInt() }
    val shelfHeight = if (editing != null) ShelfHeight else {
        DockRules.shelfHeight(screenHeight, dockRows.coerceAtLeast(1), titled = dockRows == 0 || state.favoritesSuggested).dp
    }
    val widgetFocused by remember { derivedStateOf { info.value?.widget } }
    val widgetGone = when (widgetFocused) {
        Widget.PLAYING -> playing == null
        Widget.SLEEP -> state.sleepEnd == null
        Widget.WEATHER -> weather.value == null
        Widget.BATTERY -> state.batteries.isEmpty()
        null -> false
    }
    LaunchedEffect(widgetGone) { if (widgetGone) firstTile.requestFocusUntilLanded() }

    // Rows scroll as a whole (HIG: never half a row). The top rows keep the page at the top; a
    // lower row moves up to a fixed place under the safe area.
    val rowTops = remember { mutableStateMapOf<Int, Int>() }
    val onRowFocus = { row: Int ->
        val target = if (row <= topRows) 0 else ((rowTops[row] ?: 0) - with(density) { RowPivot.roundToPx() }).coerceAtLeast(0)
        scope.launch { scroll.animateScrollTo(target, tween(320, easing = FastOutSlowInEasing)) }
        Unit
    }

    LaunchedEffect(state.homeTick) {
        if (state.homeTick > 0) {
            scroll.scrollTo(0)
            firstTile.requestFocusUntilLanded()
        }
    }
    LaunchedEffect(Unit) { firstTile.requestFocusUntilLanded() }
    // Favorites and apps load after the first frame. Until the user presses a key, the start focus
    // follows the first tile, so it never stays on a row that moved or on nothing.
    var userMoved by remember { mutableStateOf(false) }
    LaunchedEffect(state.favorites.firstOrNull(), gridTiles.firstOrNull()?.packageName) {
        if (!userMoved) firstTile.requestFocusUntilLanded()
    }

    val pending = Attentions.pick(state.localNetwork, state.telik.server, state.telik.remoteEnabled, state.telik.remote)
    var attention by remember { mutableStateOf<Attention?>(null) }
    LaunchedEffect(pending) { if (pending == null) attention = null else { delay(ATTENTION_DELAY_MS); attention = pending } }

    Box(Modifier.fillMaxSize().onPreviewKeyEvent { userMoved = true; false }) {
        val now = rememberLocalTime()
        val night = remember { derivedStateOf { ClockRules.isNight(now.value.toLocalTime()) } }
        val shelfFocus = remember { FocusRequester() }
        Backdrop(info, shelf, state.nowPlaying, fancy, night, scroll)
      CompositionLocalProvider(LocalTitleShown provides titleShown) {

        val defaultSpec = LocalBringIntoViewSpec.current
        CompositionLocalProvider(LocalBringIntoViewSpec provides NoVerticalBringIntoView) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(vertical = SafeV)) {
                CompositionLocalProvider(LocalBringIntoViewSpec provides defaultSpec) {
                    // Spec 023: the top bar. Round controls of one size at fixed places. Counts are badges, so no control
                    // changes its width. The status between the groups uses only the width that is left.
                    // Spec 023: while the top bar has the focus, the title area shows the focus title (the name of the
                    // control or the forecast of the weather), also over the Now Playing card.
                    var topFocused by remember { mutableStateOf(false) }
                    val labelFocus = { label: String -> { info.value = FocusInfo(label, ""); focusStamp.intValue++; Unit } }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = SafeH).onFocusChanged { topFocused = it.hasFocus; if (it.hasFocus) onRowFocus(-1) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val telikLabel = stringResource(R.string.home_entry_telik)
                        val searchLabel = stringResource(R.string.home_entry_search)
                        val settingsLabel = stringResource(R.string.home_entry_settings)
                        RoundControl(Icons.Default.Settings, telikLabel, fancy, labelFocus(telikLabel), onClick = onTelik)
                        RoundControl(Icons.Default.Search, searchLabel, fancy, labelFocus(searchLabel), onClick = onSearch)
                        RoundControl(Icons.Default.Tune, settingsLabel, fancy, labelFocus(settingsLabel), onClick = onSettings)
                        Box(Modifier.weight(1f))
                        // 017 US5, spec 023 FR-002: the bell always shows. The unread count is a red badge.
                        val bellLabel = stringResource(R.string.home_notifications)
                        Box(Modifier.focusRequester(bellFocus).focusGroup()) {
                            RoundControl(
                                Icons.Default.Notifications, bellLabel, fancy, labelFocus(bellLabel),
                                badge = state.unread.takeIf { it > 0 }?.let { if (it > 99) "99+" else it.toString() },
                            ) { onNotifications(true) }
                        }
                        SleepPill(state.sleepEnd, fancy, focusOn, onSleep)
                    }

                    // Title area (the Top Shelf place): a problem, the media that plays, or the item in focus.
                    // Spec 023 FR-005: one height, and a cross-fade when the kind of content changes.
                    // Spec 034 US4: the card with the controls shows while the Now Playing tile or the card has the focus.
                    val card = playing.takeIf { widgetFocused == Widget.PLAYING && !topFocused }
                    val shelfContent = ShelfContent(
                        attention.takeIf { card == null }, card, state.nowPlayingHint, state.listingsHint,
                        topBar = topFocused || (widgetFocused != null && card == null),
                    )
                    Row(
                        Modifier.fillMaxWidth().height(shelfHeight).padding(horizontal = SafeH),
                        horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.Bottom,
                    ) {
                    androidx.compose.animation.AnimatedContent(
                        shelfContent,
                        Modifier.weight(1f).fillMaxHeight().focusRequester(shelfFocus).focusGroup(),
                        transitionSpec = {
                            androidx.compose.animation.fadeIn(tween(if (fancy) 220 else 0)) togetherWith
                                androidx.compose.animation.fadeOut(tween(if (fancy) 160 else 0)) using null
                        },
                        contentAlignment = Alignment.BottomStart,
                        label = "shelf",
                        contentKey = { it.kind },
                    ) { c ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
                            val a = c.attention
                            val np = c.nowPlaying
                            when {
                                c.topBar -> FocusTitle(info, shelf, weather, state.isDefault, state.telik)
                                a != null -> AttentionRow(a, fancy) { onAttention(a) }
                                np != null -> NowPlayingCard(np, fancy, { focusStamp.intValue++; onRowFocus(-1) }, onNowPlaying, onPlayPause, onNext)
                                c.nowPlayingHint -> PermissionHint(stringResource(R.string.home_np_hint), fancy, onAllowNowPlaying, onDismissNowPlaying)
                                c.listingsHint -> PermissionHint(stringResource(R.string.home_listings_hint), fancy, onAllowListings, onDismissListings)
                                else -> FocusTitle(info, shelf, weather, state.isDefault, state.telik)
                            }
                        }
                    }
                    HomeClock(now)
                    }

                    // Row 0: favorites, the top row of the grid. It never gets a title, as the Apple TV dock.
                    val byPackage = state.editTiles.associateBy { it.packageName }
                    val inputs = state.inputs.associateBy { it.id }
                    var firstSet = false
                    // Spec 034 D2: the clock narrows the card, so Up from the first row goes to it from each column.
                    var firstRowSet = false
                    fun firstRowUp(): () -> Boolean {
                        if (firstRowSet || editing != null) return { false }
                        firstRowSet = true
                        return { runCatching { shelfFocus.requestFocus() }.getOrDefault(false) }
                    }
                    fun firstMod(): Modifier = if (!firstSet) { firstSet = true; Modifier.focusRequester(firstTile) } else Modifier
                    // Move mode, as on Apple TV: the arrows move the tile, OK ends the mode.
                    fun moveMod(pkg: String): Modifier = Modifier.focusRequester(moveFocus).onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.DirectionLeft -> { onMove(pkg, -1); true }
                            Key.DirectionRight -> { onMove(pkg, 1); true }
                            Key.DirectionUp, Key.DirectionDown -> true
                            else -> false
                        }
                    }
                    if (editing == null && state.favorites.isNotEmpty()) {
                        RowTitle(if (state.favoritesSuggested) stringResource(R.string.home_fav_suggested) else null)
                        TileRow(0, rowTops, onRowFocus, onUp = firstRowUp()) {
                            state.favorites.forEach { key ->
                                val selected = state.editingFavorite == key
                                val tag = "fav:$key"
                                val back = if (origin == tag) Modifier.focusRequester(originFocus) else Modifier
                                val onLong = { origin = tag; onEditFavorite(key) }
                                when {
                                    key.startsWith(Favorites.APP) -> byPackage[key.removePrefix(Favorites.APP)]?.let { app ->
                                        AppTileView(
                                            app, dim = false, selected = selected, fancy = fancy, badge = null, modifier = firstMod().then(back),
                                            onFocused = focusOn,
                                            onClick = { if (state.editingFavorite != null) onEditFavorite(key) else onLaunch(app) },
                                            onLongClick = { origin = tag; onAppMenu(app.packageName) },
                                        )
                                    }
                                    key.startsWith(Favorites.INPUT) -> inputs[key.removePrefix(Favorites.INPUT)]?.let { i ->
                                        InputTile(i, fancy, firstMod().then(back), focusOn, onLong) { onInput(i.id) }
                                    }
                                    key.startsWith(Favorites.TELIK) ->
                                        TvHomeEntry.entries.firstOrNull { it.name == key.removePrefix(Favorites.TELIK) }?.let { entry ->
                                            val (title, subtitle, active) = telikCardText(entry, state.telik)
                                            TelikTile(entry, title, subtitle, active, fancy, firstMod().then(back), focusOn, onLong) { onTelikEntry(entry) }
                                        }
                                }
                            }
                            if (widgetsBeside) WidgetTiles(state, playing, weather.value, fancy, focusOn, onPlayPause, onSleep)
                        }
                    }
                    if (widgets > 0 && !widgetsBeside) {
                        TileRow(0, rowTops, onRowFocus, onUp = firstRowUp()) {
                            WidgetTiles(state, playing, weather.value, fancy, focusOn, onPlayPause, onSleep)
                        }
                    }

                    // Row 1: Continue watching (US5), Watch Next of other apps.
                    val watching = if (editing == null) state.continueWatching else emptyList()
                    val recentIndex = if (watching.isEmpty()) 1 else 2
                    if (watching.isNotEmpty()) {
                        RowTitle(stringResource(R.string.home_cw_title))
                        TileRow(1, rowTops, onRowFocus, onUp = firstRowUp()) {
                            watching.forEach { item ->
                                // One composition for each item, so its state never moves to another card.
                                androidx.compose.runtime.key(item.packageName, item.id) {
                                    WatchNextCard(item, fancy, firstMod(), focusOn) { onWatchNext(item) }
                                }
                            }
                        }
                    }

                    // Installs in progress (T032), after Continue watching.
                    val installs = if (editing == null) state.installs else emptyList()
                    val afterInstalls = if (installs.isEmpty()) recentIndex else recentIndex + 1
                    if (installs.isNotEmpty()) {
                        RowTitle(stringResource(R.string.home_installing_title))
                        TileRow(recentIndex, rowTops, onRowFocus, onUp = firstRowUp()) {
                            installs.forEach { InstallTile(it, fancy, focusOn) }
                        }
                    }

                    // Then Recent (US3), only outside edit mode and only when there is something to show.
                    val recentApps = if (editing == null) state.recent.mapNotNull { byPackage[it] } else emptyList()
                    val gridStart = if (recentApps.isEmpty()) afterInstalls else afterInstalls + 1
                    if (recentApps.isNotEmpty()) {
                        RowTitle(stringResource(R.string.home_recent_title))
                        TileRow(afterInstalls, rowTops, onRowFocus, onUp = firstRowUp()) {
                            recentApps.forEach { app ->
                                val tag = "recent:" + app.packageName
                                AppTileView(
                                    app, dim = false, selected = false, fancy = fancy, badge = null,
                                    modifier = firstMod().then(if (origin == tag) Modifier.focusRequester(originFocus) else Modifier),
                                    onFocused = focusOn,
                                    onClick = { onLaunch(app) },
                                    onLongClick = { origin = tag; onAppMenu(app.packageName) },
                                )
                            }
                        }
                    }

                    // Then all apps in a grid of five columns (HIG: 320 pt tiles, 40 pt gaps).
                    RowTitle(stringResource(R.string.home_apps_title))
                    val gridLines = gridTiles.chunked(Columns)
                    val gridRows = gridLines.size
                    gridLines.forEachIndexed { r, line ->
                        TileRow(gridStart + r, rowTops, onRowFocus, scrollable = false, onUp = firstRowUp()) {
                            line.forEach { app ->
                                val moving = editing == app.packageName
                                AppTileView(
                                    app,
                                    dim = editing != null && app.packageName in state.hidden,
                                    selected = moving,
                                    fancy = fancy,
                                    badge = state.badges[app.packageName],
                                    modifier = firstMod().then(if (moving) moveMod(app.packageName) else Modifier)
                                        .then(if (origin == "app:" + app.packageName) Modifier.focusRequester(originFocus) else Modifier),
                                    onFocused = focusOn,
                                    onClick = { if (moving) onCloseEdit() else if (editing == null) onLaunch(app) },
                                    onLongClick = { if (editing == null) { origin = "app:" + app.packageName; onAppMenu(app.packageName) } },
                                )
                            }
                        }
                    }
                    // Last row: Telik, under the apps, as the user asked. Its state shows in the title area on focus.
                    if (editing == null) {
                        RowTitle(stringResource(R.string.tv_home_title))
                        TileRow(gridStart + gridRows, rowTops, onRowFocus) {
                            TvHomeEntry.entries.forEach { entry ->
                                val (title, subtitle, active) = telikCardText(entry, state.telik)
                                TelikTile(entry, title, subtitle, active, fancy, firstMod(), focusOn, { onToggleFavorite(Favorites.TELIK + entry.name) }) {
                                    onTelikEntry(entry)
                                }
                            }
                        }
                    }

                    Box(Modifier.height(ShelfHeight))
                }
            }
        }

        // Edit panels float over the bottom edge, inside the safe area.
        val panelMod = Modifier.align(Alignment.BottomCenter).padding(horizontal = SafeH, vertical = SafeV)
        if (editing != null) {
            Text(
                stringResource(R.string.home_move_hint),
                panelMod.background(Color(0xF0101318), RoundedCornerShape(20.dp)).padding(horizontal = 24.dp, vertical = 12.dp),
                color = Color.White, fontSize = TvType.Body, fontWeight = FontWeight.Medium,
            )
        }
        state.editingFavorite?.let { key ->
            ModalMenu(favoriteTitle(key, state)) { first ->
                if (!state.favoritesSuggested) {
                    MenuButton(stringResource(R.string.home_edit_left), fancy, first) { onMoveFavorite(key, -1) }
                    MenuButton(stringResource(R.string.home_edit_right), fancy) { onMoveFavorite(key, 1) }
                }
                MenuButton(
                    stringResource(if (key in state.favoriteKeys) R.string.home_fav_remove else R.string.home_fav_add), fancy,
                    if (state.favoritesSuggested) first else Modifier,
                ) { onEditFavorite(null); onToggleFavorite(key) }
                MenuButton(stringResource(R.string.home_edit_done), fancy) { onEditFavorite(null) }
            }
        }

        state.appMenu?.let { pkg ->
            val app = state.editTiles.firstOrNull { it.packageName == pkg }
            val favKey = Favorites.APP + pkg
            val ownApp = pkg == LocalContext.current.packageName
            ModalMenu(app?.label ?: pkg) { first ->
                MenuButton(stringResource(R.string.home_menu_open), fancy, first) { onAppMenu(null); app?.let(onLaunch) }
                state.menuShortcuts.forEach { (id, label) ->
                    MenuButton(label, fancy) { onAppMenu(null); onShortcut(pkg, id) }
                }
                if (!ownApp) MenuButton(stringResource(R.string.home_menu_stop), fancy) { onAppMenu(null); onStopApp(pkg) }
                MenuButton(stringResource(if (favKey in state.favoriteKeys) R.string.home_fav_remove else R.string.home_fav_add), fancy) {
                    onAppMenu(null); onToggleFavorite(favKey)
                }
                MenuButton(stringResource(R.string.home_menu_move), fancy) { onAppMenu(null); onEdit(pkg) }
                MenuButton(stringResource(if (pkg in state.hidden) R.string.home_edit_show else R.string.home_edit_hide), fancy) {
                    onAppMenu(null); onHide(pkg, pkg !in state.hidden)
                }
                MenuButton(stringResource(R.string.home_edit_info), fancy) { onAppMenu(null); onInfo(pkg) }
                if (!ownApp) MenuButton(stringResource(R.string.home_menu_uninstall), fancy) { onAppMenu(null); onUninstall(pkg) }
            }
        }

        if (state.notificationsOpen) {
            NotificationList(state.notifications, fancy, onDismissNotification)
        }
        LaunchedEffect(state.notificationsOpen) {
            if (!state.notificationsOpen && notificationsShown) {
                if (!runCatching { bellFocus.requestFocus() }.getOrDefault(false)) firstTile.requestFocusUntilLanded()
            }
            notificationsShown = state.notificationsOpen
        }
      }
    }
}

// ---- layout from the tvOS Human Interface Guidelines; 1 pt on a 1080p TV is 0.5 dp here ----
