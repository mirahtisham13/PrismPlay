package com.prismplay.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.prismplay.data.repository.DoubleTapAction
import com.prismplay.data.repository.FullScreenMode
import com.prismplay.data.repository.MultiFingerAction
import com.prismplay.data.repository.OrientationMode
import com.prismplay.data.repository.PlaybackSettings
import com.prismplay.data.repository.SoftButtonMode
import com.prismplay.data.repository.SubtitleFont
import com.prismplay.data.repository.PlaybackSettingsRepository
import com.prismplay.data.repository.UiCustomizationRepository
import com.prismplay.data.repository.UiCustomization
import com.prismplay.data.repository.ViewSettingsRepository
import com.prismplay.domain.model.PlayerButton
import com.prismplay.domain.model.ControlRegion

import com.prismplay.domain.model.ViewSettings
import com.prismplay.domain.model.LayoutMode
import com.prismplay.domain.model.ThumbnailMode
import com.prismplay.domain.thumbnail.ThumbnailRepository
import com.prismplay.player.model.DecoderMode
import com.prismplay.player.model.AspectMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = PlaybackSettingsRepository.getInstance(application.applicationContext)
    private val uiCustomizationRepo = UiCustomizationRepository(application.applicationContext)
    val uiCustomization: StateFlow<UiCustomization> = uiCustomizationRepo.settings

    fun setAppFontScale(scale: Float) = uiCustomizationRepo.setFontScale(scale)
    fun setAppFontFamily(family: String) = uiCustomizationRepo.setFontFamily(family)
    fun setHighContrast(enabled: Boolean) = uiCustomizationRepo.setHighContrast(enabled)
    fun setStartupScreen(screen: String) = uiCustomizationRepo.setStartupScreen(screen)
    fun setReduceMotion(enabled: Boolean) = uiCustomizationRepo.setReduceMotion(enabled)
    fun setAccentColor(argb: Int) = uiCustomizationRepo.setAccentColor(argb)
    private val viewSettingsRepo = ViewSettingsRepository.getInstance(application.applicationContext)

    val viewSettings = viewSettingsRepo.viewSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ViewSettings())

    /**
     * Emits null = follow system, true = force dark, false = force light.
     */
    val isDarkTheme: StateFlow<Boolean?> = settingsRepo.isDarkThemeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val isDeveloperMode: StateFlow<Boolean> = settingsRepo.isDeveloperModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setDarkTheme(isDark: Boolean) {
        viewModelScope.launch { settingsRepo.setDarkTheme(isDark) }
    }

    /** Clears any explicit dark/light override - theme follows the device system setting. */
    fun resetDarkTheme() {
        viewModelScope.launch { settingsRepo.resetDarkTheme() }
    }

    fun enableDeveloperMode() {
        viewModelScope.launch { settingsRepo.setDeveloperMode(true) }
    }

    fun updateShowQuickFab(show: Boolean) {
        viewModelScope.launch { viewSettingsRepo.updateShowQuickFab(show) }
    }

    fun updateSelectByThumbnail(select: Boolean) {
        viewModelScope.launch { viewSettingsRepo.updateSelectByThumbnail(select) }
    }

    fun updateShowThumbnail(show: Boolean) {
        viewModelScope.launch { viewSettingsRepo.updateShowThumbnail(show) }
    }

    fun updateThumbnailMode(mode: ThumbnailMode) {
        viewModelScope.launch { viewSettingsRepo.updateThumbnailMode(mode) }
    }

    fun updateThumbnailFramePosition(pos: Float) {
        viewModelScope.launch { viewSettingsRepo.updateThumbnailFramePosition(pos) }
    }

    fun clearThumbnailCache() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            ThumbnailRepository.getInstance(getApplication()).clearThumbnailCache()
        }
    }

    fun updateEnableFabPreview(enable: Boolean) {
        viewModelScope.launch { viewSettingsRepo.updateEnableFabPreview(enable) }
    }

    fun updateScanFoldersList(folders: Set<String>) {
        viewModelScope.launch { viewSettingsRepo.updateScanFoldersList(folders) }
    }

    fun updateShowHistoryCard(show: Boolean) {
        viewModelScope.launch { viewSettingsRepo.updateShowHistoryCard(show) }
    }

    fun updateShowStorageTracker(show: Boolean) {
        viewModelScope.launch { viewSettingsRepo.updateShowStorageTracker(show) }
    }

    fun updateShowLatestVideos(show: Boolean) {
        viewModelScope.launch { viewSettingsRepo.updateShowLatestVideos(show) }
    }

    val playbackSettings = settingsRepo.playbackSettingsFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            PlaybackSettings(
                seekDurationSeconds = 10,
                seekBarStyle = "standard",
                controlIconSize = "medium",
                autoPlayEnabled = false,
                showSeekButtons = true,
                fastplaySpeed = 2.0f,
                orientationMode = OrientationMode.SYSTEM_DEFAULT,
                fullScreenMode = FullScreenMode.AUTO_SWITCH,
                softButtonMode = SoftButtonMode.HIDE,
                showBatteryClockOverlay = false,
                pauseWhenObstructed = true,
                showRemainingTime = false,
                useSystemCaptionStyle = false,
                subtitleFont = SubtitleFont.DEFAULT,
                isSubtitleBold = false,
                forceAssSubtitleOverride = false,
                // New Gesture Defaults
                seekGestureEnabled = true,
                seekSpeedSecPerCm = 10,
                brightnessGestureEnabled = true,
                brightnessSensitivity = 0.5f,
                volumeGestureEnabled = true,
                volumeSensitivity = 0.5f,
                twoFingerAction = MultiFingerAction.PLAY_PAUSE,
                threeFingerAction = MultiFingerAction.FAST_PLAY,
                longPressEnabled = true,
                longPressSpeed = 2.0f,
                doubleTapAction = DoubleTapAction.BOTH,
                customPlaybackSpeed = 1.0f,
                tapAndHoldSpeed = 2.0f,
                doubleTapSeekDuration = 10000L,
                screenshotLocation = "Pictures/PrismPlay/Screenshot",
                keepAwakeAlways = false,
                showControlGradients = true,
                showUpNextQueue = true,
                queueLayoutMode = LayoutMode.LIST,
                isAmbientModeEnabled = false
            )
        )

    fun updateSeekBarStyle(style: String) {
        viewModelScope.launch { settingsRepo.updateSeekBarStyle(style) }
    }

    fun updateOrientationMode(mode: OrientationMode) {
        viewModelScope.launch { settingsRepo.updateOrientationMode(mode) }
    }

    fun updateFullScreenMode(mode: FullScreenMode) {
        viewModelScope.launch { settingsRepo.updateFullScreenMode(mode) }
    }

    fun updateAspectMode(mode: AspectMode) {
        viewModelScope.launch { settingsRepo.updateAspectMode(mode) }
    }

    fun updateSoftButtonMode(mode: SoftButtonMode) {
        viewModelScope.launch { settingsRepo.updateSoftButtonMode(mode) }
    }

    fun updateOverlayCornerOffset(offset: Int) {
        viewModelScope.launch { settingsRepo.updateOverlayCornerOffset(offset) }
    }

    fun updateShowBatteryClockOverlay(show: Boolean) {
        viewModelScope.launch { settingsRepo.updateShowBatteryClockOverlay(show) }
    }

    fun updatePauseWhenObstructed(pause: Boolean) {
        viewModelScope.launch { settingsRepo.updatePauseWhenObstructed(pause) }
    }

    fun updateShowRemainingTime(show: Boolean) {
        viewModelScope.launch { settingsRepo.updateShowRemainingTime(show) }
    }

    val isNavBarTransparent: StateFlow<Boolean> = settingsRepo.isNavBarTransparentFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun setNavBarTransparent(transparent: Boolean) {
        viewModelScope.launch { settingsRepo.setNavBarTransparent(transparent) }
    }

    fun updateUseSystemCaptionStyle(useSystem: Boolean) {
        viewModelScope.launch { settingsRepo.updateUseSystemCaptionStyle(useSystem) }
    }

    fun updateSubtitleFont(font: SubtitleFont) {
        viewModelScope.launch { settingsRepo.updateSubtitleFont(font) }
    }

    fun updateIsSubtitleBold(isBold: Boolean) {
        viewModelScope.launch { settingsRepo.updateIsSubtitleBold(isBold) }
    }

    fun updateForceAssSubtitleOverride(force: Boolean) {
        viewModelScope.launch { settingsRepo.updateForceAssSubtitleOverride(force) }
    }

    // New Gesture Dispatchers

    fun updateSeekGesture(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSeekGestureEnabled(enabled) }
    }

    fun updateSeekSpeedSecPerCm(speed: Int) {
        viewModelScope.launch { settingsRepo.updateSeekSpeedSecPerCm(speed) }
    }

    fun updateBrightnessGesture(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateBrightnessGestureEnabled(enabled) }
    }

    fun updateBrightnessSensitivity(sensitivity: Float) {
        viewModelScope.launch { settingsRepo.updateBrightnessSensitivity(sensitivity) }
    }

    fun updateVolumeGesture(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateVolumeGestureEnabled(enabled) }
    }

    fun updateVolumeSensitivity(sensitivity: Float) {
        viewModelScope.launch { settingsRepo.updateVolumeSensitivity(sensitivity) }
    }

    fun updateTwoFingerAction(action: MultiFingerAction) {
        viewModelScope.launch { settingsRepo.updateTwoFingerAction(action) }
    }

    fun updateThreeFingerAction(action: MultiFingerAction) {
        viewModelScope.launch { settingsRepo.updateThreeFingerAction(action) }
    }

    fun updateLongPressEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateLongPressEnabled(enabled) }
    }

    fun updateLongPressSpeed(speed: Float) {
        viewModelScope.launch { settingsRepo.updateLongPressSpeed(speed) }
    }

    fun updateDoubleTapAction(action: DoubleTapAction) {
        viewModelScope.launch { settingsRepo.updateDoubleTapAction(action) }
    }

    fun updateSubtitleTextSizeScale(scale: Float) {
        viewModelScope.launch { settingsRepo.updateSubtitleTextSizeScale(scale) }
    }

    fun updateSubtitleBgStyle(style: Int) {
        viewModelScope.launch { settingsRepo.updateSubtitleBgStyle(style) }
    }

    fun updateSubtitleDelay(delayMs: Long) {
        viewModelScope.launch { settingsRepo.updateSubtitleDelay(delayMs) }
    }

    fun updateSubtitleVerticalOffset(offset: Float) {
        viewModelScope.launch { settingsRepo.updateSubtitleVerticalOffset(offset) }
    }

    fun updateSubtitleGesturesEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSubtitleGesturesEnabled(enabled) }
    }

    fun updateCustomPlaybackSpeed(speed: Float) {
        viewModelScope.launch { settingsRepo.updateCustomPlaybackSpeed(speed) }
    }

    fun updateTapAndHoldSpeed(speed: Float) {
        viewModelScope.launch { settingsRepo.updateTapAndHoldSpeed(speed) }
    }

    fun updateDoubleTapSeekDuration(durationMs: Long) {
        viewModelScope.launch { settingsRepo.updateDoubleTapSeekDuration(durationMs) }
    }

    fun updateShowSeekButtons(show: Boolean) {
        viewModelScope.launch { settingsRepo.updateShowSeekButtons(show) }
    }

    fun updateControlIconSize(size: String) {
        viewModelScope.launch { settingsRepo.updateControlIconSize(size) }
    }

    fun updateAutoPlayEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateAutoPlayEnabled(enabled) }
    }

    fun updateShowNextPrevButtons(show: Boolean) {
        viewModelScope.launch { settingsRepo.updateShowNextPrevButtons(show) }
    }

    fun updateFastplaySpeed(speed: Float) {
        viewModelScope.launch { settingsRepo.updateFastplaySpeed(speed) }
    }

    fun updateSeekDurationSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepo.updateSeekDurationSeconds(seconds) }
    }

    fun updateScreenshotLocation(location: String) {
        viewModelScope.launch { settingsRepo.updateScreenshotLocation(location) }
    }

    fun updateKeepAwakeAlways(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateKeepAwakeAlways(enabled) }
    }

    fun updateBackgroundPlayEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateBackgroundPlayEnabled(enabled) }
    }

    fun updateDecoderMode(mode: DecoderMode) {
        viewModelScope.launch { settingsRepo.updateDecoderMode(mode) }
    }

    val topLeftControls: StateFlow<List<PlayerButton>> = settingsRepo.playbackSettingsFlow
        .map { parseControls(it.topLeftControls) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), parseControls("BACK_ARROW,VIDEO_TITLE"))

    val topRightControls: StateFlow<List<PlayerButton>> = settingsRepo.playbackSettingsFlow
        .map { parseControls(it.topRightControls) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), parseControls("DECODER,SUBTITLES,AUDIO_TRACK,MORE_OPTIONS"))

    val bottomLeftControls: StateFlow<List<PlayerButton>> = settingsRepo.playbackSettingsFlow
        .map { parseControls(it.bottomLeftControls) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), parseControls("LOCK_CONTROLS,PICTURE_IN_PICTURE"))

    val bottomRightControls: StateFlow<List<PlayerButton>> = settingsRepo.playbackSettingsFlow
        .map { parseControls(it.bottomRightControls) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), parseControls("ASPECT_RATIO,SCREEN_ROTATION"))

    val portraitTopLeftControls: StateFlow<List<PlayerButton>> = settingsRepo.playbackSettingsFlow
        .map { parseControls(it.portraitTopLeftControls) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), parseControls("BACK_ARROW,VIDEO_TITLE"))

    val portraitTopRightControls: StateFlow<List<PlayerButton>> = settingsRepo.playbackSettingsFlow
        .map { parseControls(it.portraitTopRightControls) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), parseControls("SUBTITLES,AUDIO_TRACK,MORE_OPTIONS"))

    val portraitBottomLeftControls: StateFlow<List<PlayerButton>> = settingsRepo.playbackSettingsFlow
        .map { parseControls(it.portraitBottomLeftControls) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val portraitBottomRightControls: StateFlow<List<PlayerButton>> = settingsRepo.playbackSettingsFlow
        .map { parseControls(it.portraitBottomRightControls) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), parseControls("DECODER,CHAPTERS,ASPECT_RATIO,SCREEN_ROTATION"))

    private fun parseControls(value: String): List<PlayerButton> {
        if (value.isBlank()) return emptyList()
        return value.split(',').mapNotNull { runCatching { PlayerButton.valueOf(it) }.getOrNull() }
    }

    fun updateControls(region: ControlRegion, controls: List<PlayerButton>) {
        val controlsStr = controls.joinToString(",")
        viewModelScope.launch {
            when (region) {
                ControlRegion.TOP_LEFT -> settingsRepo.updateTopLeftControls(controlsStr)
                ControlRegion.TOP_RIGHT -> settingsRepo.updateTopRightControls(controlsStr)
                ControlRegion.BOTTOM_LEFT -> settingsRepo.updateBottomLeftControls(controlsStr)
                ControlRegion.BOTTOM_RIGHT -> settingsRepo.updateBottomRightControls(controlsStr)
                ControlRegion.PORTRAIT_TOP_LEFT -> settingsRepo.updatePortraitTopLeftControls(controlsStr)
                ControlRegion.PORTRAIT_TOP_RIGHT -> settingsRepo.updatePortraitTopRightControls(controlsStr)
                ControlRegion.PORTRAIT_BOTTOM_LEFT -> settingsRepo.updatePortraitBottomLeftControls(controlsStr)
                ControlRegion.PORTRAIT_BOTTOM_RIGHT -> settingsRepo.updatePortraitBottomRightControls(controlsStr)
            }
        }
    }

    fun updateShowControlGradients(show: Boolean) {
        viewModelScope.launch { settingsRepo.updateShowControlGradients(show) }
    }

    fun updateShowUpNextQueue(show: Boolean) {
        viewModelScope.launch { settingsRepo.updateShowUpNextQueue(show) }
    }

    fun updateQueueLayoutMode(mode: LayoutMode) {
        viewModelScope.launch { settingsRepo.updateQueueLayoutMode(mode) }
    }

    fun updateIsAmbientModeEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateIsAmbientModeEnabled(enabled) }
    }

    fun updateAmbientBlurStyle(style: com.prismplay.data.repository.AmbientBlurStyle) {
        viewModelScope.launch { settingsRepo.updateAmbientBlurStyle(style) }
    }

    fun updateIsShortcutsVisible(visible: Boolean) {
        viewModelScope.launch { viewSettingsRepo.updateIsShortcutsVisible(visible) }
    }

    fun updateIsDetailsVisible(visible: Boolean) {
        viewModelScope.launch { viewSettingsRepo.updateIsDetailsVisible(visible) }
    }
}
