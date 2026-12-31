package com.prismplay.ui.navigation

import kotlinx.coroutines.flow.first

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.prismplay.data.repository.LiquidGlassSettingsRepository
import com.prismplay.ui.common.components.LocalLiquidGlassConfig
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.lifecycle.Lifecycle

import com.prismplay.ui.screen.HistoryScreen
import com.prismplay.ui.screen.PlayerScreen
import com.prismplay.ui.screen.SearchResultsScreen
import com.prismplay.ui.screen.SettingsScreen
import com.prismplay.ui.screen.settings.AppearanceSettingsScreen
import com.prismplay.ui.screen.settings.ThumbnailSettingsScreen
import com.prismplay.ui.screen.settings.GestureSettingsScreen
import com.prismplay.ui.screen.settings.PlayerInterfaceSettingsScreen
import com.prismplay.ui.screen.videolist.VideoListScreen
import com.prismplay.ui.screen.FeedScreen
import com.prismplay.viewmodel.HomeViewModel
import com.prismplay.viewmodel.PlayerViewModel
import com.prismplay.viewmodel.SettingsViewModel
import com.prismplay.viewmodel.VideoListViewModel
import com.prismplay.domain.model.Video
import com.prismplay.player.model.DecoderMode
import com.prismplay.player.engine.MPVPlayerEngine
import com.prismplay.ui.common.components.LibraryDestination

import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import com.prismplay.ui.screen.settings.ControlLayoutEditorScreen

@Composable
fun AppNavigation(
    homeViewModel: HomeViewModel,
    playerViewModel: () -> PlayerViewModel,
    playerEngine: () -> MPVPlayerEngine,
    settingsViewModel: SettingsViewModel,
    videoListViewModel: VideoListViewModel,
    isInPipMode: Boolean = false,
    onEnterPip: () -> Unit = {},
    initialUri: Uri? = null,
    onDeepLinkHandled: () -> Unit = {}
) {
    val navController = rememberNavController()
    val uiCustomization by settingsViewModel.uiCustomization.collectAsStateWithLifecycle()

    // 1. Create a safe back navigation helper to prevent popping the start destination
    val safePopBackStack: () -> Unit = {
        navController.safePopBackStack()
    }

    val startDestination = remember {
        when (uiCustomization.startupScreen) {
            "videos" -> "all_videos"
            "settings" -> "settings"
            else -> "video_list"
        }
    }

    LaunchedEffect(initialUri) {
        if (initialUri != null) {
            val playerVm = playerViewModel()
            val flatVideos = videoListViewModel.videosFlat.value
            val foundVideo = flatVideos.find { it.uri == initialUri.toString() }
            val dummyVideo = foundVideo ?: Video(
                uri = initialUri.toString(),
                title = initialUri.lastPathSegment?.substringBeforeLast('.') ?: "Video",
                duration = 0L,
                folderName = "",
                path = initialUri.path ?: "",
                size = 0L,
                width = 0,
                height = 0
            )
            val queueVideos = if (dummyVideo.folderName.isNotEmpty()) {
                flatVideos.filter { it.folderName == dummyVideo.folderName }
            } else {
                listOf(dummyVideo)
            }
            playerVm.setQueue(queueVideos)
            playerVm.prepareVideo(initialUri, queueVideos.map { Uri.parse(it.uri) })
            navController.navigate("player") {
                launchSingleTop = true
            }
            onDeepLinkHandled()
        }
    }

    // Liquid glass settings reach every screen from here.
    val glassContext = LocalContext.current
    val glassSettings = remember { LiquidGlassSettingsRepository.getInstance(glassContext) }
    val glassConfig by glassSettings.config.collectAsStateWithLifecycle()
    // Reduce motion turns off the droplet animation and swaps slides for quick fades.
    val reduceMotion = uiCustomization.reduceMotion
    // Low battery (or Battery Saver): switch the tab bar and player to Solid to save power.
    val lowPower = com.prismplay.ui.common.components.rememberLowPowerActive()
    val powerGlass = if (glassConfig.lowBatterySolid && lowPower) {
        glassConfig.copy(
            navBarStyle = com.prismplay.data.repository.GlassStyle.SOLID,
            controlsStyle = com.prismplay.data.repository.GlassStyle.SOLID
        )
    } else glassConfig
    val effectiveGlass = if (reduceMotion) powerGlass.copy(liquidSelection = false) else powerGlass
    CompositionLocalProvider(LocalLiquidGlassConfig provides effectiveGlass) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            enterTransition = { if (reduceMotion) quickFadeIn() else navEnter(initialState.destination.route, targetState.destination.route, isPop = false) },
            exitTransition = { if (reduceMotion) quickFadeOut() else navExit(initialState.destination.route, targetState.destination.route, isPop = false) },
            popEnterTransition = { if (reduceMotion) quickFadeIn() else navEnter(initialState.destination.route, targetState.destination.route, isPop = true) },
            popExitTransition = { if (reduceMotion) quickFadeOut() else navExit(initialState.destination.route, targetState.destination.route, isPop = true) }
        ) {



            // Folders and Videos tabs share one screen; the tab decides folder view vs. one list of all videos.
            for ((libraryRoute, libraryTab) in listOf("video_list" to LibraryDestination.FOLDERS, "all_videos" to LibraryDestination.VIDEOS)) {
            composable(libraryRoute) {
                VideoListScreen(
                    onVideoSelected = { video, playlist, lastPositionMs ->
                        val playerVm = playerViewModel()
                        playerVm.setQueue(playlist)
                        playerVm.prepareVideo(Uri.parse(video.uri), playlist.map { Uri.parse(it.uri) })
                        navController.navigate("player") {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSettings = {
                        navController.navigate("settings") {
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onBack = {
                        navController.safePopBackStack()
                    },
                    onNavigateToSearch = { query ->
                        navController.navigate("search_results/${Uri.encode(query)}") {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToFeed = { startIndex ->
                        navController.navigate("feed/$startIndex") {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToLibrary = { destination -> navController.navigateLibrary(destination) },
                    viewModel = videoListViewModel,
                    homeViewModel = homeViewModel,
                    libraryTab = libraryTab
                )
            }
            }

            composable("history") {
                val allVideos by videoListViewModel.videosFlat.collectAsStateWithLifecycle()
                HistoryScreen(
                    allVideos = allVideos,
                    onVideoSelected = { video, playlist, lastPositionMs ->
                        val playerVm = playerViewModel()
                        playerVm.setQueue(playlist)
                        playerVm.prepareVideo(Uri.parse(video.uri), playlist.map { Uri.parse(it.uri) })
                        navController.navigate("player") {
                            launchSingleTop = true
                        }
                    },
                    onBack = safePopBackStack,
                    homeViewModel = homeViewModel
                )
            }

            composable("settings") {
                SettingsScreen(
                    onBack = safePopBackStack, // 2. Use the safe helper
                    onNavigateToAppearance = { navController.navigate("appearance") { launchSingleTop = true } },
                    onNavigateToLiquidGlass = { navController.navigate("liquid_glass") { launchSingleTop = true } },
                    onNavigateToThumbnails = { navController.navigate("thumbnail_settings") { launchSingleTop = true } },
                    onNavigateToGestures = { navController.navigate("gestures") { launchSingleTop = true } },

                    onNavigateToPlayerInterface = { navController.navigate("player_interface") { launchSingleTop = true } },
                    onNavigateToAbout = { navController.navigate("about") { launchSingleTop = true } },
                    onNavigateToUpdates = { navController.navigate("updates") { launchSingleTop = true } },
                    onNavigateToLibrary = { destination -> navController.navigateLibrary(destination) },
                    settingsViewModel = settingsViewModel
                )
            }

            composable("updates") {
                com.prismplay.ui.screen.settings.UpdatesSettingsScreen(onNavigateBack = safePopBackStack)
            }

            composable("about") {
                com.prismplay.ui.screen.settings.AboutScreen(
                    onBack = safePopBackStack
                )
            }

            composable("thumbnail_settings") {
                ThumbnailSettingsScreen(
                    onNavigateBack = safePopBackStack,
                    settingsViewModel = settingsViewModel
                )
            }

            composable("appearance") {
                AppearanceSettingsScreen(
                    onNavigateBack = safePopBackStack, // 2. Use the safe helper
                    settingsViewModel = settingsViewModel
                )
            }

            composable("liquid_glass") {
                com.prismplay.ui.screen.settings.LiquidGlassSettingsScreen(onNavigateBack = safePopBackStack)
            }

            composable("gestures") {
                GestureSettingsScreen(
                    onNavigateBack = safePopBackStack,
                    settingsViewModel = settingsViewModel
                )
            }


            composable("player_interface") {
                PlayerInterfaceSettingsScreen(
                    onNavigateBack = safePopBackStack,
                    onNavigateToControlEditor = {
                        navController.navigate("control_layout_editor") { launchSingleTop = true }
                    },
                    settingsViewModel = settingsViewModel
                )
            }

            composable(
                route = "control_layout_editor"
            ) {
                ControlLayoutEditorScreen(
                    onNavigateBack = safePopBackStack,
                    settingsViewModel = settingsViewModel
                )
            }

            //  Feed (Reels/Shorts style) 
            composable(
                route = "feed/{startIndex}",
                arguments = listOf(
                    navArgument("startIndex") { type = NavType.IntType; defaultValue = 0 }
                )
            ) { backStackEntry ->
                val startIndex = backStackEntry.arguments?.getInt("startIndex") ?: 0
                val feedVideosState by videoListViewModel.feedVideos.collectAsStateWithLifecycle()
                val videos = remember(feedVideosState) {
                    feedVideosState ?: videoListViewModel.videosFlat.value
                }
                FeedScreen(
                    videos     = videos,
                    startIndex = startIndex,
                    engine     = playerEngine(),
                    onBack     = safePopBackStack,
                    onPlayVideoInPlayer = { video, playlist ->
                        val playerVm = playerViewModel()
                        playerVm.setQueue(playlist)
                        playerVm.prepareVideo(Uri.parse(video.uri), playlist.map { Uri.parse(it.uri) })
                        navController.navigate("player") { launchSingleTop = true }
                    }
                )
            }

            composable(
                route = "search_results/{query}",
                arguments = listOf(navArgument("query") { type = NavType.StringType })
            ) { backStackEntry ->
                val query = backStackEntry.arguments?.getString("query") ?: ""
                SearchResultsScreen(
                    query = query,
                    viewModel = videoListViewModel,
                    homeViewModel = homeViewModel,
                    onVideoSelected = { video, playlist, lastPositionMs ->
                        val playerVm = playerViewModel()
                        playerVm.setQueue(playlist)
                        playerVm.prepareVideo(Uri.parse(video.uri), playlist.map { Uri.parse(it.uri) })
                        navController.navigate("player") { launchSingleTop = true }
                    },
                    onBack = safePopBackStack
                )
            }

            composable("player") {
                val playerVm = playerViewModel()
                // Android may close the app while it's in the background; the player screen then comes
                // back without a video. Put the last one back, or leave the player if there is none.
                LaunchedEffect(Unit) {
                    if (playerVm.currentUri.value == null) {
                        val library = kotlinx.coroutines.withTimeoutOrNull(3_000) {
                            videoListViewModel.videosFlat.first { it.isNotEmpty() }
                        } ?: videoListViewModel.videosFlat.value
                        if (!playerVm.restoreLastSession(library)) navController.popBackStack()
                    }
                }
                val playbackState by playerVm.playbackState.collectAsStateWithLifecycle()
                val isPlaying by playerVm.isPlaying.collectAsStateWithLifecycle()
                val currentPosition by playerVm.currentPosition.collectAsStateWithLifecycle()
                val duration by playerVm.duration.collectAsStateWithLifecycle()
                val currentUri by playerVm.currentUri.collectAsStateWithLifecycle()
                val videoWidth by playerVm.videoWidth.collectAsStateWithLifecycle()
                val videoHeight by playerVm.videoHeight.collectAsStateWithLifecycle()
                val videoRotation by playerVm.videoRotation.collectAsStateWithLifecycle()
                val preFetchedMetadata by playerVm.preFetchedMetadata.collectAsStateWithLifecycle()
                val playbackSpeed by playerVm.playbackSpeed.collectAsStateWithLifecycle()
                val savedBrightness by playerVm.savedBrightness.collectAsStateWithLifecycle()
                val savedVolume by playerVm.savedVolume.collectAsStateWithLifecycle()
                val playbackSettings by settingsViewModel.playbackSettings.collectAsStateWithLifecycle()
                val seekBarStyle = playbackSettings.seekBarStyle
                val hasNext by playerVm.hasNext.collectAsStateWithLifecycle()
                val hasPrevious by playerVm.hasPrevious.collectAsStateWithLifecycle()
                val isHwSupported by playerVm.isHwSupported.collectAsStateWithLifecycle()

                val currentSubtitleText by playerVm.currentSubtitleText.collectAsStateWithLifecycle()
                val subtitleTracks by playerVm.subtitleTracks.collectAsStateWithLifecycle()
                val audioTracks by playerVm.audioTracks.collectAsStateWithLifecycle()
                val audioBoosterEnabled by playerVm.audioBoosterEnabled.collectAsStateWithLifecycle()
                val audioBoostVolume by playerVm.audioBoostVolume.collectAsStateWithLifecycle()
                val chapters by playerVm.chapters.collectAsStateWithLifecycle()
                val bufferedPosition by playerVm.bufferedPosition.collectAsStateWithLifecycle()

                val isDynamicSpeedActive by playerVm.isDynamicSpeedActive.collectAsStateWithLifecycle()
                val queueList by playerVm.queueList.collectAsStateWithLifecycle()
                val currentVideoId by playerVm.currentVideoId.collectAsStateWithLifecycle()
                val isQueueVisible by playerVm.isQueueVisible.collectAsStateWithLifecycle()
                val playerScheme = MaterialTheme.colorScheme
                MaterialTheme(colorScheme = playerScheme) {
                PlayerScreen(
                    isDynamicSpeedActive = isDynamicSpeedActive,
                    onSetDynamicSpeedActive = { playerVm.setDynamicSpeedActive(it) },
                    bufferedPosition = bufferedPosition,
                    audioBoostVolume = audioBoostVolume,
                    onSetAudioBoostVolume = { playerVm.setAudioBoostVolume(it) },
                    playbackState = playbackState,
                    isPlaying = isPlaying,
                    currentPosition = currentPosition,
                    duration = duration,
                    currentUri = currentUri,
                    videoWidth = videoWidth,
                    videoHeight = videoHeight,
                    videoRotation = videoRotation,
                    preFetchedMetadata = preFetchedMetadata,
                    playbackSpeed = playbackSpeed,
                    savedBrightness = savedBrightness,
                    savedVolume = savedVolume,
                    onPlayPauseToggle = { playerVm.togglePlayback() },
                    onSeek = { pos, precise -> playerVm.seekTo(pos, precise) },
                    onSetPlaybackSpeed = { playerVm.setPlaybackSpeed(it) },
                    onCycleSubtitle = { playerVm.cycleSubtitle() },
                    onCycleAudio = { playerVm.cycleAudio() },
                    onBackClick = {
                        playerVm.savePlaybackProgress()
                        safePopBackStack()
                    },
                    onSurfaceReady = { playerVm.onSurfaceReady() },
                    onSaveBrightness = { playerVm.saveBrightness(it) },
                    onSaveVolume = { playerVm.saveVolume(it) },
                    seekBarStyle = seekBarStyle,
                    hasNext = hasNext,
                    hasPrevious = hasPrevious,
                    onNextClick = { playerVm.playNext() },
                    onPrevClick = { playerVm.playPrevious() },
                    currentSubtitleText = currentSubtitleText,
                    subtitleTracks = subtitleTracks,
                    audioTracks = audioTracks,
                    audioBoosterEnabled = audioBoosterEnabled,
                    onToggleAudioBooster = { playerVm.toggleAudioBooster(it) },
                    playbackSettings = playbackSettings,
                    onSelectSubtitleTrack = { playerVm.selectSubtitleTrack(it) },
                    onSelectAudioTrack = { playerVm.selectAudioTrack(it) },
                    onSetSubtitleDelay = { playerVm.setSubtitleDelay(it) },
                    onSeekNextSubtitle = { playerVm.seekNextSubtitle() },
                    onSeekPrevSubtitle = { playerVm.seekPrevSubtitle() },
                    onUpdateUseSystemCaptionStyle = { settingsViewModel.updateUseSystemCaptionStyle(it) },
                    onUpdateSubtitleFont = { settingsViewModel.updateSubtitleFont(it) },
                    onUpdateIsSubtitleBold = { settingsViewModel.updateIsSubtitleBold(it) },
                    onUpdateForceAssSubtitleOverride = { settingsViewModel.updateForceAssSubtitleOverride(it) },
                    onUpdateSubtitleTextSizeScale = { settingsViewModel.updateSubtitleTextSizeScale(it) },
                    onUpdateSubtitleBgStyle = { settingsViewModel.updateSubtitleBgStyle(it) },
                    onUpdateSubtitleDelay = { settingsViewModel.updateSubtitleDelay(it) },
                    onUpdateSubtitleVerticalOffset = { settingsViewModel.updateSubtitleVerticalOffset(it) },
                    onUpdateSubtitleGesturesEnabled = { settingsViewModel.updateSubtitleGesturesEnabled(it) },
                    onUpdateCustomPlaybackSpeed = { playerVm.updateCustomPlaybackSpeed(it) },
                    onUpdateTapAndHoldSpeed = { playerVm.updateTapAndHoldSpeed(it) },
                    onUpdateDoubleTapSeekDuration = { playerVm.updateDoubleTapSeekDuration(it) },
                    onUpdateLongPressEnabled = { settingsViewModel.updateLongPressEnabled(it) },
                    onUpdateLongPressSpeed = { settingsViewModel.updateLongPressSpeed(it) },
                    onUpdateDoubleTapAction = { settingsViewModel.updateDoubleTapAction(it) },
                    onUpdateTwoFingerAction = { settingsViewModel.updateTwoFingerAction(it) },
                    onUpdateThreeFingerAction = { settingsViewModel.updateThreeFingerAction(it) },
                    onUpdateOrientationMode = { settingsViewModel.updateOrientationMode(it) },
                    onUpdateFullScreenMode = { settingsViewModel.updateFullScreenMode(it) },
                    onUpdateAspectMode = { settingsViewModel.updateAspectMode(it) },
                    onUpdateSoftButtonMode = { settingsViewModel.updateSoftButtonMode(it) },
                    onUpdateControlIconSize = { settingsViewModel.updateControlIconSize(it) },
                    onUpdateSeekBarStyle = { settingsViewModel.updateSeekBarStyle(it) },
                    onUpdateAutoPlayEnabled = { settingsViewModel.updateAutoPlayEnabled(it) },
                    onUpdateShowSeekButtons = { settingsViewModel.updateShowSeekButtons(it) },
                    onUpdateShowNextPrevButtons = { settingsViewModel.updateShowNextPrevButtons(it) },
                    onUpdateShowRemainingTime = { settingsViewModel.updateShowRemainingTime(it) },
                    onUpdateShowBatteryClockOverlay = { settingsViewModel.updateShowBatteryClockOverlay(it) },
                    onUpdateOverlayCornerOffset = { settingsViewModel.updateOverlayCornerOffset(it) },
                    onUpdatePauseWhenObstructed = { settingsViewModel.updatePauseWhenObstructed(it) },
                    onUpdateKeepAwakeAlways = { settingsViewModel.updateKeepAwakeAlways(it) },
                    onUpdateShowControlGradients = { settingsViewModel.updateShowControlGradients(it) },
                    onUpdateShowUpNextQueue = { settingsViewModel.updateShowUpNextQueue(it) },
                    onUpdateIsAmbientModeEnabled = { settingsViewModel.updateIsAmbientModeEnabled(it) },
                    onUpdateAmbientBlurStyle = { settingsViewModel.updateAmbientBlurStyle(it) },
                    onTakeVideoScreenshot = { playerVm.takeVideoScreenshot() },
                    chapters = chapters,
                    onSelectChapter = { playerVm.selectChapter(it) },
                    currentDecoder = if (!isHwSupported) DecoderMode.SW.displayName else playbackSettings.decoderMode.displayName,
                    isHwSupported = isHwSupported,
                    onUpdateDecoderMode = { playerVm.updateDecoderMode(it) },
                    onCycleAspectMode = { playerVm.cycleAspectMode() },
                    isInPipMode = isInPipMode,
                    onEnterPip = onEnterPip,
                    onUpdateBackgroundPlayEnabled = { settingsViewModel.updateBackgroundPlayEnabled(it) },
                    queueList = queueList,
                    currentVideoId = currentVideoId,
                    isQueueVisible = isQueueVisible,
                    onQueueVisibleChange = { playerVm.setQueueVisible(it) },
                    onQueueVideoClick = { playerVm.selectQueueVideo(it) },
                    onUpdateQueueLayoutMode = { settingsViewModel.updateQueueLayoutMode(it) }
                )
                }
            }
        }
    }
}

private fun NavController.navigateLibrary(destination: LibraryDestination) {
    val route = when (destination) {
        LibraryDestination.FOLDERS -> "video_list"
        LibraryDestination.VIDEOS -> "all_videos"
        LibraryDestination.SETTINGS -> "settings"
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

fun NavController.safePopBackStack(): Boolean {
    val currentEntry = currentBackStackEntry
    return if (previousBackStackEntry != null && 
        currentEntry != null && 
        currentEntry.lifecycle.currentState == Lifecycle.State.RESUMED
    ) {
        popBackStack()
    } else {
        false
    }
}


// Navigation motion. Bottom tabs: instant swap like iOS; the liquid glass bar carries the motion.
// Player: fade and gentle zoom so the video does not fly in sideways.
// Other screens: shared-axis slide (a quarter of the width) with fade.
private val libraryTabRoutes = listOf("video_list", "all_videos", "settings")
private const val NAV_DURATION = 320
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

/** Tab switches are instant: every tab screen draws the same bar, which hands its droplet over. */
private fun isTabSwitch(from: String?, to: String?): Boolean =
    from != to && from in libraryTabRoutes && to in libraryTabRoutes

private fun navEnter(from: String?, to: String?, isPop: Boolean): EnterTransition {
    if (isTabSwitch(from, to)) return EnterTransition.None
    if (to == "player" || from == "player") {
        return fadeIn(tween(NAV_DURATION, easing = LinearOutSlowInEasing)) +
            scaleIn(tween(NAV_DURATION, easing = EmphasizedDecelerate), initialScale = if (to == "player") 0.94f else 1.04f)
    }
    val dir = if (isPop) -1 else 1
    return fadeIn(tween(NAV_DURATION / 2, delayMillis = NAV_DURATION / 4, easing = LinearOutSlowInEasing)) +
        slideInHorizontally(tween(NAV_DURATION, easing = EmphasizedDecelerate)) { width -> dir * width / 4 }
}

private fun navExit(from: String?, to: String?, isPop: Boolean): ExitTransition {
    if (isTabSwitch(from, to)) return ExitTransition.None
    if (to == "player" || from == "player") {
        return fadeOut(tween(NAV_DURATION / 2, easing = FastOutLinearInEasing)) +
            scaleOut(tween(NAV_DURATION, easing = EmphasizedAccelerate), targetScale = if (from == "player") 0.94f else 1.04f)
    }
    val dir = if (isPop) -1 else 1
    return fadeOut(tween(NAV_DURATION / 4, easing = FastOutLinearInEasing)) +
        slideOutHorizontally(tween(NAV_DURATION, easing = EmphasizedAccelerate)) { width -> -dir * width / 4 }
}

private fun quickFadeIn(): EnterTransition = fadeIn(tween(120))
private fun quickFadeOut(): ExitTransition = fadeOut(tween(90))
