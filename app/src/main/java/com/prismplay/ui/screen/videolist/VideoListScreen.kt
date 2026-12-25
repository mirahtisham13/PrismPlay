package com.prismplay.ui.screen.videolist

import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.ui.graphics.Color
import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.prismplay.domain.model.Video
import com.prismplay.domain.model.VideoFolder
import com.prismplay.domain.model.ViewMode
import com.prismplay.domain.model.applySort
import com.prismplay.ui.components.CustomRenameDialog
import com.prismplay.ui.common.components.PreviewFloatingActionButton
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.prismplay.ui.common.sheets.ViewSettingsBottomSheet
import com.prismplay.ui.screen.videolist.components.folder.FolderListContent
import com.prismplay.ui.common.sheets.InformationBottomSheet
import com.prismplay.ui.screen.StorageExplorerScreen

import com.prismplay.ui.screens.videolist.components.topbar.VideoListTopAppBar
import com.prismplay.ui.screen.videolist.components.video.VideoListContent
import com.prismplay.ui.screens.videolist.components.explorer.ExplorerListContent
import com.prismplay.ui.screens.videolist.components.explorer.ExplorerPathStrip
import com.prismplay.ui.screens.videolist.components.selection.VideoSelectionBottomBar
import com.prismplay.ui.screens.videolist.utils.applyFolderSort
import com.prismplay.ui.screens.videolist.utils.shareVideos
import com.prismplay.ui.common.components.SelectionBottomAppBar
import com.prismplay.ui.common.components.LibraryNavigationBar
import com.prismplay.ui.common.components.LibraryDestination
import com.prismplay.viewmodel.FileOperationsViewModel
import com.prismplay.viewmodel.HomeViewModel
import com.prismplay.viewmodel.VideoListViewModel
import com.prismplay.ui.screens.videolist.state.ExplorerItem
import kotlin.collections.get
import androidx.compose.material3.MaterialTheme

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun VideoListScreen(
    onVideoSelected: (Video, List<Video>, Long) -> Unit,
    onNavigateToSettings: () -> Unit,
    onBack: () -> Unit = {},
    onNavigateToSearch: (String) -> Unit = {},
    onNavigateToFeed: (Int) -> Unit = {},
    onNavigateToLibrary: (LibraryDestination) -> Unit = {},
    viewModel: VideoListViewModel,
    homeViewModel: HomeViewModel,
    libraryTab: LibraryDestination = LibraryDestination.FOLDERS
) {
    val context = LocalContext.current
    var isAnimationFinished by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(350)
        isAnimationFinished = true
    }
    var hasPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
            } else {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermission = isGranted
        if (isGranted) {
            viewModel.loadVideos()
        }
    }

    LaunchedEffect(hasPermission) {
        if (!hasPermission) {
            val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_VIDEO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            permissionLauncher.launch(permission)
        } else {
            viewModel.loadVideos()
        }
    }

    val videosByFolder by viewModel.videosByFolder.collectAsStateWithLifecycle()
    val rawVideosByFolder by viewModel.rawVideosByFolder.collectAsStateWithLifecycle()
    val videosFlat by viewModel.videosFlat.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val selectedFolder by viewModel.selectedFolder.collectAsStateWithLifecycle()
    val viewSettings by viewModel.viewSettings.collectAsStateWithLifecycle()
    // Keep the view mode in step with the bottom tab (Folders vs. all Videos). Both tabs share this
    // ViewModel and are composed together during the switch animation, so only the resumed one applies it.
    val tabLifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    LaunchedEffect(libraryTab, viewSettings.viewMode, tabLifecycleState) {
        if (tabLifecycleState.isAtLeast(Lifecycle.State.RESUMED)) {
            viewModel.applyLibraryTab(libraryTab == LibraryDestination.VIDEOS, viewSettings.viewMode)
        }
    }
    val explorerItems by viewModel.explorerItems.collectAsStateWithLifecycle()
    val currentExplorerPath by viewModel.currentExplorerPath.collectAsStateWithLifecycle()
    val availableStorages by viewModel.availableStorages.collectAsStateWithLifecycle()
    val selectedStorage by viewModel.selectedStorage.collectAsStateWithLifecycle()

    val searchSuggestions by viewModel.searchSuggestions.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    var searchActive by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var showNetworkDialog by remember { mutableStateOf(false) }

    LaunchedEffect(searchActive) {
        if (searchActive) searchFocusRequester.requestFocus()
    }

    var showSettingsSheet by remember { mutableStateOf(false) }

    //  SELECTION STATE 
    var selectedFolders by remember { mutableStateOf(emptySet<VideoFolder>()) }
    var selectedVideos by remember { mutableStateOf(emptySet<Video>()) }
    var showInfoBottomSheet by remember { mutableStateOf(false) }

    val sortedFolderKeys = remember(videosByFolder, viewSettings.sortField, viewSettings.sortDirection) {
        val keys = videosByFolder.keys.toList()
        keys.applyFolderSort(videosByFolder, viewSettings.sortField, viewSettings.sortDirection)
    }
    val isSelectionActive = selectedFolders.isNotEmpty() || selectedVideos.isNotEmpty()

    // Hoisted scroll states - survive recomposition and view-mode toggling
    val folderListState = rememberLazyListState()
    val folderGridState = rememberLazyGridState()
    var currentFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    val videoListState = rememberLazyListState()
    val videoGridState = rememberLazyGridState()

    // Reset video scroll position and dismiss search when entering/leaving a folder
    LaunchedEffect(selectedFolder) {
        if (selectedFolder?.name != currentFolderId) {
            videoListState.scrollToItem(0)
            videoGridState.scrollToItem(0)
            currentFolderId = selectedFolder?.name
            if (searchActive) {
                searchActive = false
                searchText = ""
                viewModel.clearSearch()
            }
        }
    }

    //  Watch History 
    val historyMap by homeViewModel.historyMapFlow.collectAsStateWithLifecycle()
    val lastPlayedVideo by viewModel.quickFabLastPlayedVideo.collectAsStateWithLifecycle()

    LaunchedEffect(historyMap) {
        viewModel.setHistoryMap(historyMap)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                homeViewModel.loadWatchHistory()
                // Re-detect storage volumes on resume for SD card insertion/ejection
                viewModel.refreshStorages(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    //  File Operations 
    val fileOpsViewModel: FileOperationsViewModel = viewModel()

    // Handles MediaStore permission dialogs (delete/rename on API 29-30)
    val intentSenderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            fileOpsViewModel.onPermissionGranted(context)
        } else {
            // Without this the progress indicator stays visible forever after "Deny".
            fileOpsViewModel.onPermissionDenied()
        }
        fileOpsViewModel.clearPendingIntentSender()
    }

    // Moving, copying and renaming on Android 11+ use the File API, which needs "All files access".
    // pendingAllFilesAction runs once access is granted; allFilesFallback runs on "Not now" (if any).
    var pendingAllFilesAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var allFilesFallback by remember { mutableStateOf<(() -> Unit)?>(null) }
    var allFilesReason by remember { mutableStateOf("") }
    var showAllFilesAccessDialog by remember { mutableStateOf(false) }
    // After "Not now" once, later renames go straight to the system confirmation.
    var allFilesDeclined by rememberSaveable { mutableStateOf(false) }
    fun withAllFilesAccess(reason: String, fallback: (() -> Unit)? = null, action: () -> Unit) {
        if (hasAllFilesAccess()) {
            action()
        } else if (fallback != null && allFilesDeclined) {
            fallback()
        } else {
            pendingAllFilesAction = action
            allFilesFallback = fallback
            allFilesReason = reason
            showAllFilesAccessDialog = true
        }
    }
    val allFilesAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val action = pendingAllFilesAction
        val fallback = allFilesFallback
        pendingAllFilesAction = null
        allFilesFallback = null
        when {
            action == null -> Unit
            hasAllFilesAccess() -> action()
            fallback != null -> fallback()
            else -> Toast.makeText(context, "All files access is needed for this.", Toast.LENGTH_SHORT).show()
        }
    }

    if (showAllFilesAccessDialog) {
        val dismiss = {
            showAllFilesAccessDialog = false
            pendingAllFilesAction = null
            allFilesFallback = null
        }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("Allow all files access") },
            text = {
                Text(
                    "$allFilesReason Turn on \"All files access\" for PrismPlay on the next screen, then come back. " +
                        "You only need to do this once."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showAllFilesAccessDialog = false
                    allFilesAccessLauncher.launch(allFilesAccessIntent(context))
                }) { Text("Open settings") }
            },
            dismissButton = {
                TextButton(onClick = {
                    val fallback = allFilesFallback
                    dismiss()
                    if (fallback != null) {
                        allFilesDeclined = true
                        fallback()
                    }
                }) { Text(if (allFilesFallback != null) "Not now" else "Cancel") }
            }
        )
    }

    //  Storage Explorer State 
    var storageExplorerOp by remember { mutableStateOf<String?>(null) }
    var storageExplorerUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val activeExplorerOp = storageExplorerOp
    if (activeExplorerOp != null) {
        BackHandler { storageExplorerOp = null }
        StorageExplorerScreen(
            operationType = activeExplorerOp,
            sourceUris = storageExplorerUris,
            onComplete = {
                storageExplorerOp = null
                selectedFolders = emptySet()
                selectedVideos = emptySet()
            },
            onCancel = {
                storageExplorerOp = null
            }
        )
        return
    }

    //  Dialog state 
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInputText by remember { mutableStateOf("") }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    //  State change callbacks → MainScreen 
    //  Watch pendingIntentSender and launch it automatically 
    val pendingIntentSender by fileOpsViewModel.pendingIntentSender.collectAsStateWithLifecycle()
    LaunchedEffect(pendingIntentSender) {
        pendingIntentSender?.let { sender ->
            intentSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    val showOverwriteDialog by fileOpsViewModel.showOverwriteDialog.collectAsStateWithLifecycle()

    //  File operation result → Toast + list reload 
    val opResult by fileOpsViewModel.operationResult.collectAsStateWithLifecycle()
    LaunchedEffect(opResult) {
        opResult?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.loadVideos()
            fileOpsViewModel.clearResult()
        }
    }

    val loadError by viewModel.loadError.collectAsStateWithLifecycle()
    LaunchedEffect(loadError) {
        loadError?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearLoadError()
        }
    }

    val needsRefresh by fileOpsViewModel.needsRefresh.collectAsStateWithLifecycle()
    LaunchedEffect(needsRefresh) {
        if (needsRefresh) {
            viewModel.loadVideos(forceRefresh = true)
            fileOpsViewModel.onRefreshHandled()
        }
    }

    LaunchedEffect(Unit) {
        fileOpsViewModel.pendingDeletionsFlow.collect { uris ->
            if (uris.isNotEmpty()) {
                fileOpsViewModel.deleteVideos(context, uris)
            }
        }
    }

    // Drives progress bar visibility
    val opInProgress by fileOpsViewModel.operationInProgress.collectAsStateWithLifecycle()

    // Derive the active base root dynamically from the selected storage (fallback to internal)
    val baseRoot = selectedStorage?.rootPath
        ?: android.os.Environment.getExternalStorageDirectory().absolutePath

    // Back handler: clears selection first before navigating out
    BackHandler(enabled = searchActive || selectedFolder != null || isSelectionActive || (viewSettings.viewMode == ViewMode.FOLDERS && currentExplorerPath != baseRoot)) {
        when {
            searchActive -> { searchActive = false; searchText = ""; viewModel.clearSearch() }
            selectedVideos.isNotEmpty() -> selectedVideos = emptySet()
            selectedFolders.isNotEmpty() -> selectedFolders = emptySet()
            selectedFolder != null -> viewModel.selectFolder(null)
            viewSettings.viewMode == ViewMode.FOLDERS && currentExplorerPath != baseRoot -> viewModel.MapsUpInExplorer()
            else -> {}
        }
    }
    // The page content is recorded here so the glass bottom bar can refract it live.
    val listBackdrop = rememberLayerBackdrop()
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            val titleText = when (viewSettings.viewMode) {
                ViewMode.ALL_FOLDERS -> selectedFolder?.name
                ViewMode.FILES -> "All Files"
                ViewMode.FOLDERS -> {
                    if (currentExplorerPath == baseRoot) selectedStorage?.name ?: "Internal Storage"
                    else currentExplorerPath.substringAfterLast('/')
                }
            }
            // The toolbar glass pill refracts the list scrolling under it.
            androidx.compose.runtime.CompositionLocalProvider(com.prismplay.ui.common.components.LocalLiquidBackdrop provides listBackdrop) {
                VideoListTopAppBar(
                    isSelectionActive = isSelectionActive,
                    titleText = titleText,
                    selectedCount = selectedVideos.size + selectedFolders.size,
                    totalCount = when (viewSettings.viewMode) {
                        ViewMode.ALL_FOLDERS -> if (selectedFolder != null) (videosByFolder[selectedFolder] ?: emptyList()).size else sortedFolderKeys.size
                        ViewMode.FILES -> videosFlat.size
                        ViewMode.FOLDERS -> explorerItems.size
                    },
                    showBackButton = selectedFolder != null || (viewSettings.viewMode == ViewMode.FOLDERS && currentExplorerPath != baseRoot),
                    showHomeBackButton = false,
                    onClearSelection = { 
                        selectedFolders = emptySet()
                        selectedVideos = emptySet()
                    },
                    onShowInfo = { showInfoBottomSheet = true },
                    onSelectAll = {
                        when (viewSettings.viewMode) {
                            ViewMode.ALL_FOLDERS -> {
                                if (selectedFolder != null) {
                                    val allVideos = videosByFolder[selectedFolder] ?: emptyList()
                                    selectedVideos = if (selectedVideos.size == allVideos.size) emptySet() else allVideos.toSet()
                                } else {
                                    selectedFolders = if (selectedFolders.size == sortedFolderKeys.size) emptySet() else sortedFolderKeys.toSet()
                                }
                            }
                            ViewMode.FILES -> {
                                val allVideos = videosFlat
                                selectedVideos = if (selectedVideos.size == allVideos.size) emptySet() else allVideos.toSet()
                            }
                            ViewMode.FOLDERS -> {
                                val allExpVideos = explorerItems.filterIsInstance<ExplorerItem.VideoItem>().map { it.video }
                                val allExpFolders = explorerItems.filterIsInstance<ExplorerItem.FolderItem>().map { it.folder }
                                if (selectedVideos.size + selectedFolders.size == allExpVideos.size + allExpFolders.size) {
                                    selectedVideos = emptySet()
                                    selectedFolders = emptySet()
                                } else {
                                    selectedVideos = allExpVideos.toSet()
                                    selectedFolders = allExpFolders.toSet()
                                }
                            }
                        }
                    },
                    onBack = onBack,
                    onShowSettings = { showSettingsSheet = true },
                    onSearch = onNavigateToSearch,
                    searchActive = searchActive,
                    searchText = searchText,
                    searchPlaceholder = if (viewSettings.viewMode == ViewMode.ALL_FOLDERS && selectedFolder == null) "Search folders..." else "Search videos...",
                    onSearchActiveChange = { active ->
                        searchActive = active
                        if (!active) { searchText = ""; viewModel.clearSearch() }
                    },
                    onSearchTextChange = { text ->
                        searchText = text
                        if (viewSettings.viewMode == ViewMode.ALL_FOLDERS && selectedFolder == null) {
                            // Folder-list: search is local (filter by folder name), no video query to ViewModel
                        } else {
                            viewModel.onSearchQueryChanged(text)
                        }
                    },
                    searchSuggestions = searchSuggestions,
                    searchFocusRequester = searchFocusRequester,
                    keyboard = keyboard,
                    onNetworkStreamClick = { showNetworkDialog = true },
                    onBackToFolders = {
                        if (viewSettings.viewMode == ViewMode.FOLDERS && currentExplorerPath != baseRoot) {
                            viewModel.MapsUpInExplorer()
                        } else {
                            viewModel.selectFolder(null)
                        }
                    },
                    onPlayFolder = {
                        val playlist: List<Video> = when {
                            selectedVideos.isNotEmpty() -> {
                                val viewVideos = when (viewSettings.viewMode) {
                                    ViewMode.FILES -> videosFlat
                                    ViewMode.ALL_FOLDERS -> if (selectedFolder != null) (videosByFolder[selectedFolder] ?: emptyList()) else videosFlat
                                    ViewMode.FOLDERS -> explorerItems.filterIsInstance<ExplorerItem.VideoItem>().map { it.video }
                                }
                                viewVideos.applySort(viewSettings.sortField, viewSettings.sortDirection)
                            }
                            selectedFolders.isNotEmpty() -> {
                                val folderIds = selectedFolders.map { it.id }
                                videosFlat.filter { video -> folderIds.any { id -> video.path.startsWith(id) } }
                                    .applySort(viewSettings.sortField, viewSettings.sortDirection)
                            }
                            else -> {
                                val viewVideos = when (viewSettings.viewMode) {
                                    ViewMode.FILES -> videosFlat
                                    ViewMode.ALL_FOLDERS -> if (selectedFolder != null) (videosByFolder[selectedFolder] ?: emptyList()) else videosFlat
                                    ViewMode.FOLDERS -> explorerItems.filterIsInstance<ExplorerItem.VideoItem>().map { it.video }
                                }
                                viewVideos.applySort(viewSettings.sortField, viewSettings.sortDirection)
                            }
                        }
                        val startIdx = if (selectedVideos.isNotEmpty()) {
                            val firstSel = selectedVideos.first()
                            playlist.indexOfFirst { it.uri == firstSel.uri }.coerceAtLeast(0)
                        } else 0

                        if (playlist.isNotEmpty()) {
                            viewModel.setFeedVideos(playlist)
                            onNavigateToFeed(startIdx)
                            selectedVideos = emptySet()
                            selectedFolders = emptySet()
                        }
                    },
                    availableStorages = availableStorages,
                    selectedStorage = selectedStorage,
                    onStorageSelected = { storage -> viewModel.onStorageSelected(storage) }
                )
            }
        },
        bottomBar = {
            if (isSelectionActive) {
                // Unified URI computation across all view modes
                val allVideosFlat = videosFlat
                val selectedUris: List<Uri> = remember(
                    viewSettings.viewMode, selectedVideos, selectedFolders, selectedFolder, videosFlat
                ) {
                    when (viewSettings.viewMode) {
                        ViewMode.FILES -> {
                            selectedVideos.mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
                        }
                        ViewMode.ALL_FOLDERS -> {
                            if (selectedFolder != null) {
                                // Inside a folder: operate on selected individual videos
                                selectedVideos.mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
                            } else {
                                // Folder-list view: map every video inside selected folders
                                selectedFolders
                                    .flatMap { folder -> videosByFolder[folder] ?: emptyList() }
                                    .mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
                            }
                        }
                        ViewMode.FOLDERS -> {
                            // Combine standalone selected videos AND all videos inside selected dirs
                            val folderIds = selectedFolders.map { it.id }
                            val fromFolders = allVideosFlat.filter { video ->
                                folderIds.any { id -> video.path.startsWith(id) }
                            }
                            (selectedVideos.toList() + fromFolders)
                                .distinctBy { it.uri }
                                .mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
                        }
                    }
                }

                // If only folders are selected, show folder selection bar with move, copy, delete, rename, share (with warning)
                val useFolderBar = selectedFolders.isNotEmpty() && selectedVideos.isEmpty()

                if (useFolderBar) {
                    SelectionBottomAppBar(
                        selectedFolders = selectedFolders,
                        videosByFolder = videosByFolder,
                        viewSettings = viewSettings,
                        onClearSelection = { selectedFolders = emptySet() },
                        onMove = {
                            if (selectedUris.isNotEmpty()) {
                                val uris = selectedUris
                                withAllFilesAccess("Android only lets PrismPlay move videos to any folder with \"All files access\".") {
                                    storageExplorerUris = uris
                                    storageExplorerOp = "MOVE"
                                }
                            }
                        },
                        onCopy = {
                            if (selectedUris.isNotEmpty()) {
                                val uris = selectedUris
                                withAllFilesAccess("Android only lets PrismPlay copy videos to any folder with \"All files access\".") {
                                    storageExplorerUris = uris
                                    storageExplorerOp = "COPY"
                                }
                            }
                        },
                        onDelete = {
                            if (selectedUris.isNotEmpty()) {
                                showDeleteConfirmation = true
                            }
                        },
                        onRename = {
                            val folder = selectedFolders.first()
                            renameInputText = folder.name
                            showRenameDialog = true
                        },
                        onShare = {
                            val videos = selectedFolders.flatMap { videosByFolder[it] ?: emptyList() }
                            shareVideos(context, videos)
                            selectedFolders = emptySet()
                            selectedVideos = emptySet()
                        },
                        onSelectAll = {
                            when (viewSettings.viewMode) {
                                ViewMode.ALL_FOLDERS -> {
                                    if (selectedFolder != null) {
                                        val allVideos = videosByFolder[selectedFolder] ?: emptyList()
                                        selectedVideos = if (selectedVideos.size == allVideos.size) emptySet() else allVideos.toSet()
                                    } else {
                                        selectedFolders = if (selectedFolders.size == sortedFolderKeys.size) emptySet() else sortedFolderKeys.toSet()
                                    }
                                }
                                ViewMode.FILES -> {
                                    val allVideos = videosFlat
                                    selectedVideos = if (selectedVideos.size == allVideos.size) emptySet() else allVideos.toSet()
                                }
                                ViewMode.FOLDERS -> {
                                    val allExpVideos = explorerItems.filterIsInstance<ExplorerItem.VideoItem>().map { it.video }
                                    val allExpFolders = explorerItems.filterIsInstance<ExplorerItem.FolderItem>().map { it.folder }
                                    if (selectedVideos.size + selectedFolders.size == allExpVideos.size + allExpFolders.size) {
                                        selectedVideos = emptySet()
                                        selectedFolders = emptySet()
                                    } else {
                                        selectedVideos = allExpVideos.toSet()
                                        selectedFolders = allExpFolders.toSet()
                                    }
                                }
                            }
                        }
                    )
                } else {
                    VideoSelectionBottomBar(
                        selectedVideos = selectedVideos,
                        onMove = {
                            if (selectedUris.isNotEmpty()) {
                                val uris = selectedUris
                                withAllFilesAccess("Android only lets PrismPlay move videos to any folder with \"All files access\".") {
                                    storageExplorerUris = uris
                                    storageExplorerOp = "MOVE"
                                }
                            }
                        },
                        onCopy = {
                            if (selectedUris.isNotEmpty()) {
                                val uris = selectedUris
                                withAllFilesAccess("Android only lets PrismPlay copy videos to any folder with \"All files access\".") {
                                    storageExplorerUris = uris
                                    storageExplorerOp = "COPY"
                                }
                            }
                        },
                        onDelete = {
                            if (selectedUris.isNotEmpty()) {
                                showDeleteConfirmation = true
                            }
                        },
                        onRename = {
                            val video = selectedVideos.firstOrNull()
                            if (video != null) {
                                renameInputText = video.title.substringBeforeLast(".")
                                showRenameDialog = true
                            }
                        },
                        onShare = {
                            shareVideos(context, selectedVideos.toList())
                            selectedVideos = emptySet()
                            selectedFolders = emptySet()
                        },
                        onMarkStatus = { status ->
                            selectedVideos.forEach { video ->
                                val position = when(status) {
                                    "NEW" -> 0L
                                    "RUNNING" -> video.duration / 2
                                    "ENDED" -> video.duration
                                    else -> 0L
                                }
                                homeViewModel.setWatchStatus(video, position)
                            }
                            selectedVideos = emptySet()
                            selectedFolders = emptySet()
                        },
                        showTagAndShare = true,
                        onSelectAll = {
                            when (viewSettings.viewMode) {
                                ViewMode.ALL_FOLDERS -> {
                                    if (selectedFolder != null) {
                                        val allVideos = videosByFolder[selectedFolder] ?: emptyList()
                                        selectedVideos = if (selectedVideos.size == allVideos.size) emptySet() else allVideos.toSet()
                                    } else {
                                        selectedFolders = if (selectedFolders.size == sortedFolderKeys.size) emptySet() else sortedFolderKeys.toSet()
                                    }
                                }
                                ViewMode.FILES -> {
                                    val allVideos = videosFlat
                                    selectedVideos = if (selectedVideos.size == allVideos.size) emptySet() else allVideos.toSet()
                                }
                                ViewMode.FOLDERS -> {
                                    val allExpVideos = explorerItems.filterIsInstance<ExplorerItem.VideoItem>().map { it.video }
                                    val allExpFolders = explorerItems.filterIsInstance<ExplorerItem.FolderItem>().map { it.folder }
                                    if (selectedVideos.size + selectedFolders.size == allExpVideos.size + allExpFolders.size) {
                                        selectedVideos = emptySet()
                                        selectedFolders = emptySet()
                                    } else {
                                        selectedVideos = allExpVideos.toSet()
                                        selectedFolders = allExpFolders.toSet()
                                    }
                                }
                            }
                        },
                        totalCount = when (viewSettings.viewMode) {
                            ViewMode.ALL_FOLDERS -> if (selectedFolder != null) (videosByFolder[selectedFolder] ?: emptyList()).size else sortedFolderKeys.size
                            ViewMode.FILES -> videosFlat.size
                            ViewMode.FOLDERS -> explorerItems.size
                        }
                    )
                }
            } else {
                LibraryNavigationBar(
                    selected = libraryTab,
                    onSelect = onNavigateToLibrary,
                    backdrop = listBackdrop
                )
            }
        },
        floatingActionButton = {
            if (viewSettings.showQuickFab && !isSelectionActive) {
                val video = lastPlayedVideo
                val lastHistoryEntry = remember(video, historyMap) { video?.let { historyMap[it.uri] } }
                val allVideosFlat = videosFlat
                PreviewFloatingActionButton(
                    enablePreview = viewSettings.enableFabPreview && video != null,
                    previewUri = video?.uri,
                    previewTitle = video?.title,
                    previewDurationMs = video?.duration ?: 0L,
                    previewLastPositionMs = lastHistoryEntry?.lastPositionMs ?: 0L,
                    onPlay = {
                        val vid = video ?: allVideosFlat.firstOrNull()
                        if (vid != null) {
                            val playlist = when (viewSettings.viewMode) {
                                ViewMode.FILES -> allVideosFlat.applySort(viewSettings.sortField, viewSettings.sortDirection)
                                ViewMode.ALL_FOLDERS -> if (selectedFolder != null) {
                                    (videosByFolder[selectedFolder] ?: emptyList()).applySort(viewSettings.sortField, viewSettings.sortDirection)
                                } else {
                                    val folderVideos = videosByFolder.values.find { folderList -> folderList.any { it.uri == vid.uri } }
                                    (folderVideos ?: allVideosFlat).applySort(viewSettings.sortField, viewSettings.sortDirection)
                                }
                                ViewMode.FOLDERS -> {
                                    allVideosFlat.filter { it.path.startsWith(currentExplorerPath) }.applySort(viewSettings.sortField, viewSettings.sortDirection)
                                }
                            }
                            onVideoSelected(vid, playlist, lastHistoryEntry?.lastPositionMs ?: 0L)
                        } else {
                            android.widget.Toast.makeText(context, "No videos found", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    onNetworkStreamClick = { showNetworkDialog = true }
                )
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(listBackdrop)
        ) {
            // Progress bar shown at top while a file operation is running
            if (opInProgress) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = padding.calculateTopPadding())
                        .align(Alignment.TopCenter)
                )
            }

            if (!hasPermission) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(padding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Storage permission is required to find videos.")
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = {
                        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Manifest.permission.READ_MEDIA_VIDEO
                        } else {
                            Manifest.permission.READ_EXTERNAL_STORAGE
                        }
                        permissionLauncher.launch(permission)
                    }) {
                        Text("Grant Permission")
                    }
                }
            } else if (isLoading || !isAnimationFinished) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = { viewModel.loadVideos(forceRefresh = true) },
                    modifier = Modifier.fillMaxSize()
                ) {
                    when (viewSettings.viewMode) {
                        ViewMode.ALL_FOLDERS -> {
                            AnimatedContent(
                                targetState = selectedFolder,
                                transitionSpec = {
                                    if (initialState == null && targetState != null) {
                                        slideIntoContainer(
                                            towards = AnimatedContentTransitionScope.SlideDirection.Left,
                                            animationSpec = tween(350, easing = FastOutSlowInEasing)
                                        ) togetherWith slideOutOfContainer(
                                            towards = AnimatedContentTransitionScope.SlideDirection.Left,
                                            animationSpec = tween(350, easing = FastOutSlowInEasing)
                                        )
                                    } else if (initialState != null && targetState == null) {
                                        slideIntoContainer(
                                            towards = AnimatedContentTransitionScope.SlideDirection.Right,
                                            animationSpec = tween(350, easing = FastOutSlowInEasing)
                                        ) togetherWith slideOutOfContainer(
                                            towards = AnimatedContentTransitionScope.SlideDirection.Right,
                                            animationSpec = tween(350, easing = FastOutSlowInEasing)
                                        )
                                    } else {
                                        fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                                    }
                                },
                                label = "FolderTransition",
                                modifier = Modifier.fillMaxSize()
                            ) { folder ->
                                if (folder == null) {
                                    val folderSearchQuery = if (searchActive) searchText else ""
                                    FolderListContent(
                                        folders = videosByFolder,
                                        settings = viewSettings,
                                        selectedFolders = selectedFolders,
                                        historyMap = historyMap,
                                        searchQuery = folderSearchQuery,
                                        onFolderClick = { folderItem ->
                                            if (isSelectionActive) {
                                                selectedFolders =
                                                    if (folderItem in selectedFolders) selectedFolders - folderItem else selectedFolders + folderItem
                                            } else {
                                                // Clear search immediately before opening folder
                                                if (searchActive) {
                                                    searchActive = false
                                                    searchText = ""
                                                    viewModel.clearSearch()
                                                }
                                                viewModel.selectFolder(folderItem)
                                            }
                                        },
                                        onFolderLongClick = { folderItem ->
                                            selectedFolders =
                                                if (folderItem in selectedFolders) selectedFolders - folderItem else selectedFolders + folderItem
                                        },
                                        listState = folderListState,
                                        gridState = folderGridState,
                                        contentPadding = padding
                                    )
                                } else {
                                    // Use raw (unfiltered) folder videos and filter locally by searchText
                                    // so search only applies within this folder, not globally
                                    val rawVideos = rawVideosByFolder[folder] ?: emptyList()
                                    val videos = remember(rawVideos, searchText, viewSettings.sortField, viewSettings.sortDirection) {
                                        rawVideos
                                            .let { list ->
                                                if (searchText.isBlank()) list
                                                else list.filter { it.title.contains(searchText, ignoreCase = true) }
                                            }
                                            .applySort(viewSettings.sortField, viewSettings.sortDirection)
                                    }
                                    VideoListContent(
                                        videos = videos,
                                        settings = viewSettings,
                                        selectedVideos = selectedVideos,
                                        onVideoClick = { video ->
                                            if (isSelectionActive) {
                                                selectedVideos = if (video in selectedVideos) selectedVideos - video else selectedVideos + video
                                            } else {
                                                onVideoSelected(video, videos, historyMap[video.uri]?.lastPositionMs ?: 0L)
                                            }
                                        },
                                        onVideoLongClick = { video ->
                                            selectedVideos = if (video in selectedVideos) selectedVideos - video else selectedVideos + video
                                        },
                                        listState = videoListState,
                                        gridState = videoGridState,
                                        historyMap = historyMap,
                                        contentPadding = padding
                                    )
                                }
                            }
                        }
                        ViewMode.FILES -> {
                            val allVideos = videosFlat
                            val sortedVideos = remember(allVideos, viewSettings.sortField, viewSettings.sortDirection) {
                                allVideos.applySort(viewSettings.sortField, viewSettings.sortDirection)
                            }
                            VideoListContent(
                                videos = sortedVideos,
                                settings = viewSettings,
                                selectedVideos = selectedVideos,
                                onVideoClick = { video ->
                                    if (isSelectionActive) {
                                        selectedVideos = if (video in selectedVideos) selectedVideos - video else selectedVideos + video
                                    } else {
                                        onVideoSelected(video, sortedVideos, historyMap[video.uri]?.lastPositionMs ?: 0L)
                                    }
                                },
                                onVideoLongClick = { video ->
                                    selectedVideos = if (video in selectedVideos) selectedVideos - video else selectedVideos + video
                                },
                                listState = videoListState,
                                gridState = videoGridState,
                                historyMap = historyMap,
                                contentPadding = padding
                            )
                        }
                        ViewMode.FOLDERS -> {
                            val allVideosForSize = videosFlat
                            val sortedItems = remember(explorerItems, viewSettings.sortField, viewSettings.sortDirection, allVideosForSize) {
                                val folders = explorerItems.filterIsInstance<ExplorerItem.FolderItem>().map { it.folder }
                                val videos = explorerItems.filterIsInstance<ExplorerItem.VideoItem>().map { it.video }
                                
                                val folderVideosMap = folders.associateWith { folder ->
                                    allVideosForSize.filter { it.path.startsWith(folder.id) }
                                }
                                
                                val sortedFolders = folders.applyFolderSort(folderVideosMap, viewSettings.sortField, viewSettings.sortDirection)
                                val sortedVideos = videos.applySort(viewSettings.sortField, viewSettings.sortDirection)
                                
                                sortedFolders.map { ExplorerItem.FolderItem(it) } + sortedVideos.map { ExplorerItem.VideoItem(it) }
                            }
                            
                            val sortedExpVideos = remember(sortedItems) {
                                sortedItems.filterIsInstance<ExplorerItem.VideoItem>().map { it.video }
                            }

                            val pathSegments = remember(currentExplorerPath) {
                                viewModel.getPathSegments(currentExplorerPath)
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = padding.calculateTopPadding())
                            ) {
                                ExplorerPathStrip(
                                    segments = pathSegments,
                                    onSegmentClick = { segment ->
                                        viewModel.onPathSegmentClicked(segment.absolutePath)
                                    }
                                )
                                ExplorerListContent(
                                    items = sortedItems,
                                    allVideosForSize = allVideosForSize,
                                    settings = viewSettings,
                                    selectedFolders = selectedFolders,
                                    selectedVideos = selectedVideos,
                                    historyMap = historyMap,
                                    onFolderClick = { folder ->
                                        if (isSelectionActive) {
                                            selectedFolders = if (folder in selectedFolders) selectedFolders - folder else selectedFolders + folder
                                        } else {
                                            viewModel.navigateToExplorerPath(folder.id)
                                        }
                                    },
                                    onFolderLongClick = { folder ->
                                        selectedFolders = if (folder in selectedFolders) selectedFolders - folder else selectedFolders + folder
                                    },
                                    onVideoClick = { video ->
                                        if (isSelectionActive) {
                                            selectedVideos = if (video in selectedVideos) selectedVideos - video else selectedVideos + video
                                        } else {
                                            onVideoSelected(video, sortedExpVideos, historyMap[video.uri]?.lastPositionMs ?: 0L)
                                        }
                                    },
                                    onVideoLongClick = { video ->
                                        selectedVideos = if (video in selectedVideos) selectedVideos - video else selectedVideos + video
                                    },
                                    listState = folderListState,
                                    gridState = folderGridState,
                                    contentPadding = PaddingValues(bottom = padding.calculateBottomPadding())
                                )
                            }
                        }
                    }
                }
            }
        }
        // Rows passing under the title and the glass toolbar are blurred, iOS style.
        com.prismplay.ui.common.components.ProgressiveTopBlur(listBackdrop, extra = 64.dp)
        }
    }

    // INFORMATION BOTTOM SHEET
    if (showInfoBottomSheet && isSelectionActive) {
        if (selectedFolders.isNotEmpty() && selectedVideos.isEmpty()) {
            com.prismplay.ui.screen.videolist.components.folder.FolderInfoDialog(
                selectedFolders = selectedFolders,
                videosByFolder = videosByFolder,
                onDismiss = { showInfoBottomSheet = false }
            )
        } else {
            val videosToShow = when (viewSettings.viewMode) {
                ViewMode.FILES -> selectedVideos
                ViewMode.ALL_FOLDERS -> {
                    if (selectedFolder != null) {
                        selectedVideos
                    } else {
                        selectedFolders.flatMap { videosByFolder[it] ?: emptyList() }.toSet()
                    }
                }
                ViewMode.FOLDERS -> {
                    val allVideosFlat = videosFlat
                    val fromFolders = selectedFolders.flatMap { f -> 
                        allVideosFlat.filter { it.path.startsWith(f.id) } 
                    }
                    (selectedVideos + fromFolders).toSet()
                }
            }
            InformationBottomSheet(
                selectedVideos = videosToShow,
                onDismiss = { showInfoBottomSheet = false }
            )
        }
    }

    //RENAME DIALOG
    if (showRenameDialog && (selectedFolders.size == 1 || selectedVideos.size == 1)) {
        val isFolder = selectedFolders.size == 1 && selectedFolder == null
        val title = if (isFolder) "Rename Folder" else "Rename Video"
        
        CustomRenameDialog(
            initialName = renameInputText,
            title = title,
            onConfirm = { newName ->
                if (isFolder) {
                    val folder = selectedFolders.first()
                    val folderPath = if (folder.id.startsWith("/")) {
                        folder.id
                    } else {
                        (videosByFolder[folder] ?: emptyList()).firstOrNull()?.path?.substringBeforeLast("/")
                    }
                    if (folderPath != null) {
                        withAllFilesAccess("Android only lets apps rename folders with \"All files access\".") {
                            fileOpsViewModel.renameFolder(context, folderPath, newName)
                        }
                    } else {
                        Toast.makeText(context, "Could not determine folder path.", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    val video = if (selectedFolder != null) selectedVideos.firstOrNull() 
                               else (videosByFolder[selectedFolders.first()] ?: emptyList()).firstOrNull()
                    if (video != null) {
                        val rename = { fileOpsViewModel.renameVideo(context, Uri.parse(video.uri), newName) }
                        withAllFilesAccess(
                            reason = "With \"All files access\" PrismPlay can rename videos without asking you to confirm every time.",
                            fallback = rename,
                            action = rename
                        )
                    }
                }
                showRenameDialog = false
                selectedFolders = emptySet()
                selectedVideos = emptySet()
            },
            onDismiss = { showRenameDialog = false }
        )
    }

    if (showSettingsSheet) {
        ViewSettingsBottomSheet(
            settings = viewSettings,
            isFolderView = selectedFolder == null,
            showFolderModes = libraryTab == LibraryDestination.FOLDERS,
            onDismiss = { showSettingsSheet = false },
            viewModel = viewModel
        )
    }

    if (showDeleteConfirmation) {
        val isFolder = viewSettings.viewMode == ViewMode.ALL_FOLDERS && selectedFolder == null && selectedFolders.isNotEmpty()
        val selectedUrisForDelete: List<Uri> = when (viewSettings.viewMode) {
            ViewMode.FILES -> selectedVideos.mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
            ViewMode.ALL_FOLDERS -> {
                if (selectedFolder != null) {
                    selectedVideos.mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
                } else {
                    selectedFolders.flatMap { folder -> videosByFolder[folder] ?: emptyList() }
                        .mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
                }
            }
            ViewMode.FOLDERS -> {
                val allVideosFlat = videosFlat
                val fromFolders = selectedFolders.flatMap { f -> allVideosFlat.filter { it.path.startsWith(f.id) } }
                (selectedVideos.toList() + fromFolders).distinctBy { it.uri }
                    .mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
            }
        }
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(26.dp),
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete Video(s)") },
            text = { Text("Are you sure you want to delete the selected video(s)?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        fileOpsViewModel.deleteVideos(context, selectedUrisForDelete)
                        selectedFolders = emptySet()
                        selectedVideos = emptySet()
                        showDeleteConfirmation = false
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("Cancel") }
            }
        )
    }

    if (showOverwriteDialog) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(26.dp),
            onDismissRequest = { fileOpsViewModel.cancelOverwrite() },
            title = { Text("Replace File") },
            text = { Text("A file with this name already exists in the destination. Do you want to replace it?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        fileOpsViewModel.confirmOverwrite(context)
                        selectedFolders = emptySet()
                        selectedVideos = emptySet()
                    }
                ) { Text("Replace") }
            },
            dismissButton = {
                TextButton(onClick = { fileOpsViewModel.cancelOverwrite() }) { Text("Cancel") }
            }
        )
    }

}

/** Folder rename needs "All files access" on Android 11+; older versions use the legacy storage permission. */
private fun hasAllFilesAccess(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

/** Opens this app's "All files access" page, falling back to the general list on devices without it. */
private fun allFilesAccessIntent(context: Context): Intent {
    val appIntent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
        .setData(Uri.parse("package:${context.packageName}"))
    return if (appIntent.resolveActivity(context.packageManager) != null) {
        appIntent
    } else {
        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
    }
}
