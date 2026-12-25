package com.prismplay.ui.screen.settings

import com.prismplay.ui.common.components.IosSettingsPage
import com.prismplay.ui.common.components.IosSectionTitle

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import com.prismplay.ui.common.components.IosSection
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.prismplay.data.repository.DoubleTapAction
import com.prismplay.data.repository.MultiFingerAction
import com.prismplay.viewmodel.SettingsViewModel
import androidx.compose.material3.MaterialTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GestureSettingsScreen(
    onNavigateBack: () -> Unit,
    settingsViewModel: SettingsViewModel = viewModel()
) {
    val playbackSettings by settingsViewModel.playbackSettings.collectAsState()
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    val dirLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (e: Exception) {
                // Ignore
            }
            settingsViewModel.updateScreenshotLocation(it.toString())
        }
    }

    var showDoubleTapDialog by remember { mutableStateOf(false) }
    var showSeekDurationDialog by remember { mutableStateOf(false) }
    var showTwoFingerActionDialog by remember { mutableStateOf(false) }
    var showThreeFingerActionDialog by remember { mutableStateOf(false) }

    IosSettingsPage(
        title = "Gestures & Taps",
        onBack = onNavigateBack,
        spacing = 16.dp
    ) {
        Spacer(Modifier.height(4.dp))

        // Swipe Gestures Section
        IosSection {
            GestureSectionHeader("Swipe Gestures")

            SettingToggleCard(
                icon = Icons.Default.SwipeLeft,
                title = "Horizontal Swipe seeking",
                subtitle = "Swipe left/right to seek through video",
                checked = playbackSettings.seekGestureEnabled,
                onCheckedChange = { settingsViewModel.updateSeekGesture(it) }
            )

            SettingToggleCard(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                title = "Vertical Swipe Volume",
                subtitle = "Swipe up/down on right side to adjust volume",
                checked = playbackSettings.volumeGestureEnabled,
                onCheckedChange = { settingsViewModel.updateVolumeGesture(it) }
            )

            SettingToggleCard(
                icon = Icons.Default.LightMode,
                title = "Vertical Swipe Brightness",
                subtitle = "Swipe up/down on left side to adjust brightness",
                checked = playbackSettings.brightnessGestureEnabled,
                onCheckedChange = { settingsViewModel.updateBrightnessGesture(it) }
            )
        }

        // Press & Tap Section
        IosSection {
            GestureSectionHeader("Press & Tap Controls")

            SettingClickableCard(
                icon = Icons.Default.TouchApp,
                title = "Double Tap Action",
                subtitle = when (playbackSettings.doubleTapAction) {
                    DoubleTapAction.BOTH -> "Seek on double-tap"
                    DoubleTapAction.PLAY_PAUSE -> "Play / Pause"
                    DoubleTapAction.FAST_FORWARD -> "Fast Forward Only"
                    DoubleTapAction.REWIND -> "Rewind Only"
                    DoubleTapAction.NONE -> "No Action"
                },
                onClick = { showDoubleTapDialog = true }
            )

            SettingClickableCard(
                icon = Icons.Default.Timer,
                title = "Double Tap Seek Duration",
                subtitle = "${playbackSettings.doubleTapSeekDuration / 1000} seconds",
                onClick = { showSeekDurationDialog = true }
            )

            // Press and hold for 2x speed
            SettingToggleCard(
                icon = Icons.Default.Speed,
                title = "2x Speed Gesture",
                subtitle = "Press and hold the screen to play at 2x until you let go",
                checked = playbackSettings.longPressEnabled,
                onCheckedChange = { settingsViewModel.updateLongPressEnabled(it) }
            )
        }

        // Multi-finger Actions
        IosSection {
            GestureSectionHeader("Multi-finger Gestures")

            SettingClickableCard(
                icon = Icons.Default.Gesture,
                title = "Two-Finger Action",
                subtitle = when (playbackSettings.twoFingerAction) {
                    MultiFingerAction.PLAY_PAUSE -> "Play / Pause"
                    MultiFingerAction.FAST_PLAY -> "Fast Play (2x)"
                    MultiFingerAction.MUTE -> "Mute"
                    MultiFingerAction.NONE -> "No Action"
                    MultiFingerAction.SCREENSHOT -> "Take Screenshot"
                    MultiFingerAction.PINCH_ZOOM -> "Pinch to Zoom"
                },
                onClick = { showTwoFingerActionDialog = true }
            )

            SettingClickableCard(
                icon = Icons.Default.SettingsAccessibility,
                title = "Three-Finger Action",
                subtitle = when (playbackSettings.threeFingerAction) {
                    MultiFingerAction.PLAY_PAUSE -> "Play / Pause"
                    MultiFingerAction.FAST_PLAY -> "Fast Play (2x)"
                    MultiFingerAction.MUTE -> "Mute"
                    MultiFingerAction.NONE -> "No Action"
                    MultiFingerAction.SCREENSHOT -> "Take Screenshot"
                    MultiFingerAction.PINCH_ZOOM -> "Pinch to Zoom"
                },
                onClick = { showThreeFingerActionDialog = true }
            )

            if (playbackSettings.twoFingerAction == MultiFingerAction.SCREENSHOT ||
                playbackSettings.threeFingerAction == MultiFingerAction.SCREENSHOT) {
                SettingClickableCard(
                    icon = Icons.Default.Folder,
                    title = "Screenshot Save Location",
                    subtitle = getDisplayPath(playbackSettings.screenshotLocation),
                    onClick = { dirLauncher.launch(null) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }



    // Dialogs
    if (showDoubleTapDialog) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(26.dp),
            onDismissRequest = { showDoubleTapDialog = false },
            title = { Text("Double Tap Action") },
            text = {
                Column(Modifier.selectableGroup()) {
                    listOf(
                        DoubleTapAction.BOTH to "Seek left/right",
                        DoubleTapAction.PLAY_PAUSE to "Play / Pause",
                        DoubleTapAction.FAST_FORWARD to "Fast Forward Only",
                        DoubleTapAction.REWIND to "Rewind Only",
                        DoubleTapAction.NONE to "Disable double-tap"
                    ).forEach { pair ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = (playbackSettings.doubleTapAction == pair.first),
                                    onClick = {
                                        settingsViewModel.updateDoubleTapAction(pair.first)
                                        showDoubleTapDialog = false
                                    },
                                    role = Role.RadioButton
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = (playbackSettings.doubleTapAction == pair.first),
                                onClick = null
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = pair.second,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDoubleTapDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSeekDurationDialog) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(26.dp),
            onDismissRequest = { showSeekDurationDialog = false },
            title = { Text("Double Tap Seek Duration") },
            text = {
                Column(Modifier.selectableGroup()) {
                    listOf(5000L, 10000L, 15000L, 20000L, 30000L).forEach { durationMs ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = (playbackSettings.doubleTapSeekDuration == durationMs),
                                    onClick = {
                                        settingsViewModel.updateDoubleTapSeekDuration(durationMs)
                                        showSeekDurationDialog = false
                                    },
                                    role = Role.RadioButton
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = (playbackSettings.doubleTapSeekDuration == durationMs),
                                onClick = null
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = "${durationMs / 1000} seconds",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSeekDurationDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showTwoFingerActionDialog) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(26.dp),
            onDismissRequest = { showTwoFingerActionDialog = false },
            title = { Text("Two-Finger Tap Action") },
            text = {
                Column(Modifier.selectableGroup()) {
                    listOf(
                        MultiFingerAction.PLAY_PAUSE to "Play / Pause",
                        MultiFingerAction.FAST_PLAY to "Fast Play (2x)",
                        MultiFingerAction.MUTE to "Mute / Unmute",
                        MultiFingerAction.SCREENSHOT to "Take Screenshot",
                        MultiFingerAction.PINCH_ZOOM to "Pinch to Zoom",
                        MultiFingerAction.NONE to "Disable gesture"
                    ).forEach { pair ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = (playbackSettings.twoFingerAction == pair.first),
                                    onClick = {
                                        settingsViewModel.updateTwoFingerAction(pair.first)
                                        showTwoFingerActionDialog = false
                                    },
                                    role = Role.RadioButton
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = (playbackSettings.twoFingerAction == pair.first),
                                onClick = null
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = pair.second,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTwoFingerActionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showThreeFingerActionDialog) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(26.dp),
            onDismissRequest = { showThreeFingerActionDialog = false },
            title = { Text("Three-Finger Tap Action") },
            text = {
                Column(Modifier.selectableGroup()) {
                    listOf(
                        MultiFingerAction.PLAY_PAUSE to "Play / Pause",
                        MultiFingerAction.FAST_PLAY to "Fast Play (2x)",
                        MultiFingerAction.MUTE to "Mute / Unmute",
                        MultiFingerAction.SCREENSHOT to "Take Screenshot",
                        MultiFingerAction.PINCH_ZOOM to "Pinch to Zoom",
                        MultiFingerAction.NONE to "Disable gesture"
                    ).forEach { pair ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = (playbackSettings.threeFingerAction == pair.first),
                                    onClick = {
                                        settingsViewModel.updateThreeFingerAction(pair.first)
                                        showThreeFingerActionDialog = false
                                    },
                                    role = Role.RadioButton
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = (playbackSettings.threeFingerAction == pair.first),
                                onClick = null
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = pair.second,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThreeFingerActionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun GestureSectionHeader(label: String) {
    IosSectionTitle(label)
}





private fun getDisplayPath(location: String): String {
    if (location.startsWith("content://")) {
        return try {
            val decoded = Uri.decode(location)
            val lastColon = decoded.lastIndexOf(':')
            if (lastColon != -1 && lastColon < decoded.length - 1) {
                decoded.substring(lastColon + 1)
            } else {
                Uri.parse(location).lastPathSegment ?: location
            }
        } catch (e: Exception) {
            location
        }
    }
    return location
}
