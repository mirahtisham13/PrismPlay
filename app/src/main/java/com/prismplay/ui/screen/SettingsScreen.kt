package com.prismplay.ui.screen

import com.prismplay.ui.common.components.FloatingControlsHeight
import com.prismplay.ui.common.components.FloatingPageControls
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import com.prismplay.ui.common.components.ProgressiveTopBlur
import com.prismplay.ui.common.components.IosPageHeader
import androidx.compose.foundation.layout.Box
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.prismplay.ui.theme.IosBlue
import com.prismplay.ui.theme.IosGray
import com.prismplay.ui.theme.IosGreen
import com.prismplay.ui.theme.IosIndigo
import com.prismplay.ui.theme.IosOrange
import com.prismplay.ui.theme.IosPink
import com.prismplay.ui.theme.IosPurple
import com.prismplay.ui.theme.IosRed
import com.prismplay.ui.theme.IosTeal
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.prismplay.R
import com.prismplay.viewmodel.SettingsViewModel
import com.prismplay.data.repository.LocalBackupRepository
import kotlinx.coroutines.launch
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.compose.foundation.selection.selectableGroup
import com.prismplay.ui.screen.settings.ThemeOption
import com.prismplay.ui.common.components.LibraryNavigationBar
import com.prismplay.ui.common.components.LibraryDestination


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onNavigateToLogs: () -> Unit = {},
    onNavigateToAppearance: () -> Unit = {},
    onNavigateToLiquidGlass: () -> Unit = {},
    onNavigateToThumbnails: () -> Unit = {},
    onNavigateToPlayerInterface: () -> Unit = {},
    onNavigateToGestures: () -> Unit = {},
    onNavigateToAbout: () -> Unit = {},
    onNavigateToUpdates: () -> Unit = {},
    onNavigateToLibrary: (LibraryDestination) -> Unit = {},
    settingsViewModel: SettingsViewModel = viewModel()
) {
    val isDeveloperMode  by settingsViewModel.isDeveloperMode.collectAsState()


    val settingsAppearance = stringResource(R.string.settings_appearance)
    val settingsPlayer = stringResource(R.string.settings_player)
    val settingsDeveloper = stringResource(R.string.settings_developer)
    


    // Version tap easter-egg for developer mode
    var tapCount      by remember { mutableIntStateOf(0) }
    var lastTapTime   by remember { mutableLongStateOf(0L) }

    // Read real version from PackageManager
    val context = LocalContext.current
    val backupRepository = remember(context) { LocalBackupRepository(context) }
    val coroutineScope = rememberCoroutineScope()
    val snackbarState = remember { SnackbarHostState() }
    var pendingBackupImport by remember { mutableStateOf<android.net.Uri?>(null) }
    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) coroutineScope.launch {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.let { backupRepository.export(it) }
                    ?: error("Could not open the selected file")
            }.onSuccess { snackbarState.showSnackbar("Backup exported") }
                .onFailure { snackbarState.showSnackbar("Export failed: ${it.message ?: "unknown error"}") }
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingBackupImport = uri
    }
    if (pendingBackupImport != null) {
        AlertDialog(
            onDismissRequest = { pendingBackupImport = null },
            title = { Text("Replace local data?") },
            text = { Text("Importing replaces your saved app settings with the backup contents.") },
            confirmButton = {
                TextButton(onClick = {
                    val uri = pendingBackupImport
                    pendingBackupImport = null
                    if (uri != null) coroutineScope.launch {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.let { backupRepository.import(it) }
                                ?: error("Could not open the selected file")
                        }.onSuccess { snackbarState.showSnackbar("Backup imported") }
                            .onFailure { snackbarState.showSnackbar("Import failed: ${it.message ?: "invalid backup"}") }
                    }
                }) { Text("Replace") }
            },
            dismissButton = { TextButton(onClick = { pendingBackupImport = null }) { Text("Cancel") } }
        )
    }
    val unknownText = stringResource(R.string.unknown)
    val versionName = remember(context, unknownText) {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: unknownText
        }.getOrDefault(unknownText)
    }

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showCreditsDialog by remember { mutableStateOf(false) }
    var settingsSearchQuery by remember { mutableStateOf("") }

    // Language picker dialog
    if (showLanguageDialog) {
        val currentLocales = AppCompatDelegate.getApplicationLocales()
        val isMarathi = currentLocales.toLanguageTags().contains("mr")
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(stringResource(R.string.appearance_language), style = MaterialTheme.typography.titleMedium)
                }
            },
            text = {
                Column(modifier = Modifier.selectableGroup()) {
                    ThemeOption(
                        text        = stringResource(R.string.appearance_english),
                        selected    = !isMarathi,
                        icon        = Icons.Default.Check,
                        onClick     = {
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
                            showLanguageDialog = false
                        }
                    )
                    ThemeOption(
                        text        = stringResource(R.string.appearance_marathi_full),
                        selected    = isMarathi,
                        icon        = Icons.Default.Check,
                        onClick     = {
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("mr"))
                            showLanguageDialog = false
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text(stringResource(R.string.appearance_close)) }
            }
        )
    }

    // Credits Dialog
    if (showCreditsDialog) {
        AlertDialog(
            onDismissRequest = { showCreditsDialog = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text("Developer Credits", style = MaterialTheme.typography.titleMedium)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Developed by Ahtisham Mir",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedButton(
                        onClick = {
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/mirahtisham13"))
                            context.startActivity(intent)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ahtisham on GitHub")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCreditsDialog = false }) { Text(stringResource(R.string.appearance_close)) }
            }
        )
    }

    val settingsBackdrop = rememberLayerBackdrop()
    Scaffold(
        bottomBar = {
            LibraryNavigationBar(
                selected = LibraryDestination.SETTINGS,
                onSelect = onNavigateToLibrary,
                backdrop = settingsBackdrop
            )
        },
        snackbarHost = { SnackbarHost(snackbarState) },
        containerColor = Color.Transparent
    ) { paddingValues ->
        val query = settingsSearchQuery.trim()
        val showDisplay = settingMatches(query, settingsAppearance, stringResource(R.string.settings_display), stringResource(R.string.settings_display_desc))
        val showThumbnails = settingMatches(query, settingsAppearance, "Thumbnails", "Show video thumbnails, configure thumbnail strategy, clear cache")
        val showGestures = settingMatches(query, settingsPlayer, "Gestures & Taps", "Customize swipe and tap behaviors")
        val showPlayerInterface = settingMatches(query, settingsPlayer, "Player Interface", "Manage player layout and visibility")
        val showAbout = settingMatches(query, "General", "About", "Version, developer information, legal docs")
        val showUpdates = settingMatches(query, "General", "Updates", "Check for new versions automatically or now")
        val showBackup = settingMatches(query, "Privacy & data", "Backup", "Export or import settings")
        val showErrorLogs = isDeveloperMode && settingMatches(query, settingsDeveloper, stringResource(R.string.settings_error_logs), stringResource(R.string.settings_error_logs_desc))
        val hasMatches = showDisplay || showThumbnails || showGestures || showPlayerInterface || showAbout || showUpdates || showBackup || showErrorLogs

        Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(settingsBackdrop),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + FloatingControlsHeight - 16.dp,
                end = 16.dp,
                bottom = paddingValues.calculateBottomPadding() + 16.dp
            )
        ) {
            // The title scrolls away with the list, like an iOS large title.
            item(key = "settings_header") {
                IosPageHeader(
                    title = stringResource(R.string.settings_title),
                    onBack = null,
                    titleSize = 32,
                    titleModifier = Modifier.clickable {
                            if (!isDeveloperMode) {
                                val now = System.currentTimeMillis()
                                if (now - lastTapTime > 600) tapCount = 1 else tapCount++
                                lastTapTime = now
                                if (tapCount >= 8) {
                                    settingsViewModel.enableDeveloperMode()
                                    tapCount = 0
                                }
                            }
                        }
                )
            }
            item(key = "settings_search") {
                SettingsSearchBar(
                    query = settingsSearchQuery,
                    onQueryChange = { settingsSearchQuery = it },
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            if (showDisplay || showThumbnails) {
                settingsSection(settingsAppearance) {
                    item(key = "settings_appearance_group") {
                        SettingsGroupCard {
                            if (showDisplay) {
                                SettingsItemRow(
                                    icon = Icons.Default.Palette,
                                    iconColor = IosBlue,
                                    title = stringResource(R.string.settings_display),
                                    subtitle = stringResource(R.string.settings_display_desc),
                                    onClick = onNavigateToAppearance
                                )
                                SettingsDivider()
                                SettingsItemRow(
                                    icon = Icons.Default.BlurOn,
                                    iconColor = IosTeal,
                                    title = "Liquid Glass",
                                    subtitle = "Glass style, refraction, blur and tab bar animation",
                                    onClick = onNavigateToLiquidGlass
                                )
                            }
                            if (showDisplay && showThumbnails) {
                                SettingsDivider()
                            }
                            if (showThumbnails) {
                                SettingsItemRow(
                                    icon = Icons.Default.Photo,
                                    iconColor = IosPink,
                                    title = "Thumbnails",
                                    subtitle = "Show video thumbnails, configure thumbnail strategy, clear cache",
                                    onClick = onNavigateToThumbnails
                                )
                            }
                        }
                    }
                }
            }

            if (showGestures || showPlayerInterface) {
                settingsSection(settingsPlayer) {
                    item(key = "settings_player_group") {
                        SettingsGroupCard {
                            if (showGestures) {
                                SettingsItemRow(
                                    icon = Icons.Default.Swipe,
                                    iconColor = IosOrange,
                                    title = "Gestures & Taps",
                                    subtitle = "Customize swipe and tap behaviors",
                                    onClick = onNavigateToGestures
                                )
                            }
                            if (showGestures && showPlayerInterface) {
                                SettingsDivider()
                            }
                            if (showPlayerInterface) {
                                SettingsItemRow(
                                    icon = Icons.Default.Tune,
                                    iconColor = IosIndigo,
                                    title = "Player Interface",
                                    subtitle = "Manage player layout and visibility",
                                    onClick = onNavigateToPlayerInterface
                                )
                            }
                        }
                    }
                }
            }

            if (showBackup) {
                settingsSection("Privacy & data") {
                    item(key = "settings_backup_group") {
                        SettingsGroupCard {
                            SettingsItemRow(
                                icon = Icons.Default.FileUpload,
                                iconColor = IosGreen,
                                title = "Export settings",
                                subtitle = "Save a local JSON backup",
                                onClick = { exportBackupLauncher.launch("prismplay-backup.json") }
                            )
                            SettingsDivider()
                            SettingsItemRow(
                                icon = Icons.Default.FileDownload,
                                iconColor = IosPurple,
                                title = "Import settings",
                                subtitle = "Restore from a local backup",
                                onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }
                            )
                        }
                    }
                }
            }

            if (showAbout || showUpdates) {
                settingsSection("General") {
                    item(key = "settings_about_group") {
                        SettingsGroupCard {
                            if (showUpdates) {
                                SettingsItemRow(
                                    icon = Icons.Default.SystemUpdate,
                                    iconColor = IosGreen,
                                    title = "Updates",
                                    subtitle = "Check for new versions automatically or now",
                                    onClick = onNavigateToUpdates
                                )
                            }
                            if (showUpdates && showAbout) SettingsDivider()
                            if (showAbout) {
                                SettingsItemRow(
                                    icon = Icons.Default.Info,
                                    iconColor = IosGray,
                                    title = "About",
                                    subtitle = "Version, developer information, legal docs",
                                    onClick = onNavigateToAbout
                                )
                            }
                        }
                    }
                }
            }

            if (showErrorLogs) {
                settingsSection(settingsDeveloper) {
                    item(key = "settings_developer_group") {
                        SettingsGroupCard {
                            SettingsItemRow(
                                icon = Icons.Default.Code,
                                iconColor = IosRed,
                                title = stringResource(R.string.settings_error_logs),
                                subtitle = stringResource(R.string.settings_error_logs_desc),
                                onClick = onNavigateToLogs
                            )
                        }
                    }
                }
            }

            if (query.isNotEmpty() && !hasMatches) {
                item(key = "settings_no_results") {
                    Text(
                        text = "No settings found for \"$query\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp)
                    )
                }
            }
        }
        ProgressiveTopBlur(settingsBackdrop, extra = FloatingControlsHeight + 8.dp)
        FloatingPageControls(settingsBackdrop, onBack)
        }
    }
}

@Composable
private fun SettingsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val searchFill = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF1C1C1E) else Color(0xFFE3E3E8)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(searchFill, shape)
            .padding(start = 16.dp, end = 8.dp, top = 0.dp, bottom = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).padding(vertical = 10.dp),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search settings",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    innerTextField()
                }
            }
        )
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Clear search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun settingMatches(query: String, vararg fields: String): Boolean =
    query.isEmpty() || fields.any { it.contains(query, ignoreCase = true) }

@Composable
private fun SettingsDivider() {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    HorizontalDivider(
        modifier = Modifier.padding(start = 58.dp),
        thickness = 0.5.dp,
        color = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    )
}

/** Small grey capitals above an inset group, as in iOS settings. */
fun LazyListScope.settingsSection(
    title: String,
    content: LazyListScope.() -> Unit
) {
    item {
        Text(
            text = title.uppercase(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 7.dp)
        )
    }
    content()
    item {
        Spacer(modifier = Modifier.height(6.dp))
    }
}

/** iOS inset-grouped card: flat #1C1C1E / white with a hairline edge. */
@Composable
fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (dark) Color(0xFF1C1C1E) else Color.White)
            .border(0.5.dp, if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f), shape),
        content = content
    )
}

/** iOS settings row: coloured rounded-square icon, title, grey subtitle and chevron. */
@Composable
fun SettingsItemRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconColor: Color = MaterialTheme.colorScheme.primary
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(iconColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = Color.White
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
            modifier = Modifier.size(20.dp)
        )
    }
}
