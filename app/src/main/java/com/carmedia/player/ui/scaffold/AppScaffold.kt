package com.carmedia.player.ui.scaffold

import android.app.Activity
import android.os.SystemClock
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.carmedia.player.ui.driving.DrivingScreen
import kotlinx.coroutines.delay
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import com.carmedia.player.ui.keyboard.CarKeyboard
import com.carmedia.player.ui.keyboard.CarKeyboardState
import com.carmedia.player.ui.keyboard.LocalCarKeyboard
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.ui.player.FullscreenPlayer
import com.carmedia.player.ui.player.LocalVideoSurface
import com.carmedia.player.ui.player.VideoScale
import com.carmedia.player.ui.components.LocalAppSettings
import com.carmedia.player.data.settings.StartupScreen
import com.carmedia.player.data.settings.UiMode
import com.carmedia.player.ui.playermode.PlayerModeScreen
import com.carmedia.player.data.settings.VideoScale as SettingsVideoScale
import androidx.compose.runtime.saveable.rememberSaveable
import com.carmedia.player.ui.player.NowPlayingViewModel
import com.carmedia.player.ui.player.VideoSurfaceHost
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.carmedia.player.ui.navigation.AppNavHost
import com.carmedia.player.ui.navigation.RailDestination
import com.carmedia.player.ui.navigation.Routes
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.themeBackground
import com.carmedia.player.ui.theme.Dimens

/** Top bar + rail + content + global mini player, as in every mockup. */
@Composable
fun AppScaffold(viewModel: ScaffoldViewModel = hiltViewModel()) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val scan by viewModel.scan.collectAsStateWithLifecycle()
    val sourceFilter by viewModel.sourceFilter.collectAsStateWithLifecycle()
    val compact = LocalConfiguration.current.screenWidthDp < Dimens.COMPACT_WIDTH_DP
    val context = LocalContext.current
    val activity = context as? Activity
    val nowPlaying: NowPlayingViewModel = hiltViewModel()
    val playing by nowPlaying.ui.collectAsStateWithLifecycle()
    val player by viewModel.player.collectAsStateWithLifecycle()

    // P03-07: one surface per activity, attached once to the controller and moved between slots.
    val surface = remember { VideoSurfaceHost(context) }
    DisposableEffect(player) {
        val p = player
        p?.let(surface::attach)
        onDispose { p?.let(surface::detach) }
    }
    surface.view.keepScreenOn = playing.player.isPlaying && playing.player.isVideo
    val openPlayer = {
        val video = playing.player.isVideo || playing.current?.type == MediaType.VIDEO
        nav.navigateToRail(if (video) RailDestination.VIDEO else RailDestination.AUDIO)
    }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val driving by viewModel.driving.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        viewModel.onForeground()
        viewModel.restTimer.onStart(SystemClock.elapsedRealtime())
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.restTimer.onStop(SystemClock.elapsedRealtime()) }

    // P06-01: Settings › Phát media › Tỷ lệ khung hình is the default; the player's Fit/Zoom
    // button still switches for the session until the setting changes again (PB-20).
    LaunchedEffect(settings.videoScale) {
        surface.scale = if (settings.videoScale == SettingsVideoScale.ZOOM) VideoScale.ZOOM else VideoScale.FIT
    }

    // Startup (P06-01, player mode 2026-12-11). LAST reopens exactly as left: mode, manage screen,
    // and the full-screen player (playback itself is resumed by PlaybackService). Applied once per
    // activity, not on recreation (rotation/locale).
    var mode by rememberSaveable { mutableStateOf(UiMode.PLAYER) }
    var startupDone by rememberSaveable { mutableStateOf(false) }
    // The NavHost exists only in MANAGE mode: a manage screen to restore waits until it is shown.
    var pendingRoute by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        if (startupDone) return@LaunchedEffect
        val s = viewModel.loadSettings()
        when (s.startupScreen) {
            StartupScreen.PLAYER -> mode = UiMode.PLAYER
            StartupScreen.HOME -> mode = UiMode.MANAGE
            StartupScreen.LIBRARY -> { mode = UiMode.MANAGE; pendingRoute = RailDestination.LIBRARY.route }
            StartupScreen.LAST -> {
                mode = s.lastMode
                pendingRoute = RailDestination.fromRoute(s.lastRoute)?.takeIf { it != RailDestination.HOME }?.route
                if (s.lastNowPlayingOpen) surface.fullscreen = true
            }
        }
        startupDone = true
    }
    LaunchedEffect(mode, pendingRoute) {
        val target = pendingRoute?.let(RailDestination::fromRoute)
        if (mode == UiMode.MANAGE && target != null) {
            withFrameNanos { } // NavHost composed and its graph set
            nav.navigateToRail(target)
            pendingRoute = null
        }
    }
    val route = backStack?.destination?.route
    LaunchedEffect(route, startupDone) {
        if (!startupDone) return@LaunchedEffect
        RailDestination.fromRoute(route)?.takeIf { it != RailDestination.SETTINGS }?.let { viewModel.rememberRoute(it.route) }
    }
    LaunchedEffect(mode, surface.fullscreen, startupDone) {
        if (startupDone) viewModel.rememberUi(mode, surface.fullscreen)
    }
    val openNowPlaying = { surface.fullscreen = true }

    // P05-02: no fullscreen video (and no video at all) in Driving Mode.
    LaunchedEffect(driving) { if (driving) surface.fullscreen = false }

    // P05-05: screen saver after N minutes without a touch; never over playing video.
    var lastTouch by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var saver by remember { mutableStateOf(false) }
    val videoOnScreen = (playing.player.isPlaying && playing.player.isVideo) || surface.fullscreen
    LaunchedEffect(settings.screenSaverMinutes, videoOnScreen) {
        val limit = settings.screenSaverMinutes * 60_000L
        if (limit <= 0 || videoOnScreen) { saver = false; return@LaunchedEffect }
        while (true) {
            if (SystemClock.elapsedRealtime() - lastTouch >= limit) saver = true
            delay(2_000)
        }
    }

    // P05-05 (A6): rest reminder.
    var restHours by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(settings.restReminderHours) {
        while (true) {
            if (restHours == null) restHours = viewModel.restTimer.due(SystemClock.elapsedRealtime(), settings.restReminderHours)
            delay(30_000)
        }
    }

    // Back never stops playback: at the root, send the task to the background instead of finishing.
    // In the management UI, Back at the root returns to the player list; there (and in Driving
    // Mode) it sends the task to the background (PlayerModeScreen handles its own Back).
    BackHandler(enabled = driving || (mode == UiMode.MANAGE && backStack != null && nav.previousBackStackEntry == null)) {
        if (driving) activity?.moveTaskToBack(true) else mode = UiMode.PLAYER
    }

    // The app's own keyboard (search fields): never in Driving Mode or under the full-screen player.
    val keyboard = remember { CarKeyboardState() }
    LaunchedEffect(driving, surface.fullscreen) { if (driving || surface.fullscreen) keyboard.close() }
    val keyboardShown = keyboard.visible && !driving && !surface.fullscreen

    CompositionLocalProvider(LocalVideoSurface provides surface, LocalAppSettings provides settings, LocalCarKeyboard provides keyboard) {
    Box(
        Modifier
            .fillMaxSize()
            // Sees every touch first (not consumed) to reset the screen-saver idle time.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        lastTouch = SystemClock.elapsedRealtime()
                    }
                }
            },
    ) {
    // The keyboard sits under the screen (which shrinks, like an IME resize) and takes over the
    // bottom system-bar inset while shown.
    Column(Modifier.fillMaxSize()) {
    Box(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .then(if (keyboardShown) Modifier.consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)) else Modifier),
    ) {
    if (driving) {
        DrivingScreen(nowPlaying)
    } else if (mode == UiMode.PLAYER) {
        PlayerModeScreen(
            nowPlaying = nowPlaying,
            compact = compact,
            onOpenNowPlaying = openNowPlaying,
            onManage = { mode = UiMode.MANAGE },
            onDriving = { viewModel.setDriving(true) },
            onBackAtRoot = { activity?.moveTaskToBack(true) },
        )
    } else {
    Column(
        Modifier
            .fillMaxSize()
            .themeBackground()
            // Not the IME: the keyboard overlays the bottom instead of squeezing rail and content.
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
    ) {
        TopBar(
            sources = sources,
            selectedSource = sourceFilter,
            scanning = scan.running,
            compact = compact,
            onSource = { id ->
                // P02-08: a chip filters the library by that source; tapping it again clears the filter.
                viewModel.toggleSource(id)
                nav.navigateToRail(RailDestination.LIBRARY)
            },
            onSearch = { nav.navigateToRail(RailDestination.LIBRARY) },
            onSettings = { nav.navigateToRail(RailDestination.SETTINGS) },
            onDriving = { viewModel.setDriving(true) },
            onPlayerMode = { mode = UiMode.PLAYER },
        )
        Row(Modifier.weight(1f)) {
            NavRail(
                selected = backStack?.destination?.route.let { route ->
                    when (route) {
                        Routes.DIAGNOSTICS, Routes.STORAGE_SETTINGS -> RailDestination.SETTINGS
                        Routes.HISTORY -> RailDestination.HOME
                        else -> RailDestination.fromRoute(route)
                    }
                },
                compact = compact,
                onSelect = { nav.navigateToRail(it) },
            )
            Box(Modifier.weight(1f).padding(end = Dimens.GutterLarge, bottom = Dimens.Gutter)) {
                AppNavHost(nav)
            }
        }
        // While typing, the results get the mini bar's room (as in the player list).
        if (!keyboardShown) MiniPlayerBar(compact = compact, vm = nowPlaying, onExpand = openPlayer, onQueue = openPlayer)
    }
    }
    }
    if (keyboardShown) {
        CarKeyboard(
            keyboard,
            Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
        )
    }
    }
    // Over the player list and the management UI alike (never in Driving Mode).
    if (surface.fullscreen && !driving) FullscreenPlayer(nowPlaying)
    if (saver) ScreenSaver(playing) { saver = false; lastTouch = SystemClock.elapsedRealtime() }
    restHours?.let { h ->
        RestReminderDialog(h) {
            viewModel.restTimer.acknowledge(SystemClock.elapsedRealtime(), settings.restReminderHours)
            restHours = null
        }
    }
    }
    }
}

fun NavHostController.navigateToRail(dest: RailDestination) {
    navigate(dest.route) {
        popUpTo(graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
