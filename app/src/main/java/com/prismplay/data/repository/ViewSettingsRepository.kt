package com.prismplay.data.repository

import android.content.Context
import android.content.SharedPreferences

import com.prismplay.domain.model.LayoutMode
import com.prismplay.domain.model.SortDirection
import com.prismplay.domain.model.SortField
import com.prismplay.domain.model.ViewMode
import com.prismplay.domain.model.ViewSettings
import com.prismplay.domain.model.ThumbnailMode

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ViewSettingsRepository private constructor(context: Context) {
    companion object {
        @Volatile
        private var INSTANCE: ViewSettingsRepository? = null

        const val SCOPE_FOLDERS = "folders"
        const val SCOPE_VIDEOS = "videos"
        const val SCOPE_FOLDER_VIDEOS = "folder_videos"
        const val SCOPE_EXPLORER = "explorer"

        fun getInstance(context: Context): ViewSettingsRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ViewSettingsRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
    private val prefs: SharedPreferences = context.getSharedPreferences("view_settings", Context.MODE_PRIVATE)

    /**
     * Sort, layout and row details are kept apart for each screen: the Folders tab, the Videos
     * tab, the videos inside a folder and the file explorer each remember their own choices.
     * A screen that was never customised starts from the old shared value.
     * Declared before the flow below, which reads it while the repository is built.
     */
    @Volatile
    private var scope: String = SCOPE_FOLDERS

    private fun w(key: String) = "${scope}__$key"
    private fun r(key: String) = if (prefs.contains(w(key))) w(key) else key

    fun setScope(newScope: String) {
        if (newScope == scope) return
        scope = newScope
        _viewSettingsFlow.value = loadSettings()
    }

    private val _viewSettingsFlow = MutableStateFlow(loadSettings())
    val viewSettingsFlow: StateFlow<ViewSettings> = _viewSettingsFlow.asStateFlow()

    private val preferenceChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _viewSettingsFlow.value = loadSettings()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    private fun loadSettings(): ViewSettings {
        return ViewSettings(
            showQuickFab = prefs.getBoolean("show_quick_fab", true),
            selectByThumbnail = prefs.getBoolean("select_by_thumbnail", true),
            enableFabPreview = prefs.getBoolean("enable_fab_preview", true),
            scanFoldersList = prefs.getStringSet("scan_folders_list", emptySet()) ?: emptySet(),
            showHistoryCard = prefs.getBoolean("show_history_card", true),
            isShortcutsVisible = prefs.getBoolean("is_shortcuts_visible", true),
            isDetailsVisible = prefs.getBoolean("is_details_visible", true),

            layoutMode = try {
                LayoutMode.valueOf(
                    prefs.getString(r("layout_mode"), LayoutMode.LIST.name) ?: LayoutMode.LIST.name
                )
            } catch (e: Exception) {
                LayoutMode.LIST
            },
            gridColumns = prefs.getInt(r("grid_columns"), 2),
            showThumbnail = prefs.getBoolean("show_thumbnail", true),
            showLength = prefs.getBoolean(r("show_length"), true),
            displayLengthOverThumbnail = prefs.getBoolean(r("display_length_over_thumbnail"), true),
            showFileExtension = prefs.getBoolean(r("show_file_extension"), false),
            showSize = prefs.getBoolean(r("show_size"), true),
            showDate = prefs.getBoolean(r("show_date"), true),
            showPath = prefs.getBoolean(r("show_path"), false),
            showPlayedTime = prefs.getBoolean(r("show_played_time"), true),
            showResolution = prefs.getBoolean(r("show_resolution"), false),
            showFrameRate = prefs.getBoolean(r("show_frame_rate"), false),
            sortField = try {
                SortField.valueOf(
                    prefs.getString(r("sort_field"), SortField.TITLE.name) ?: SortField.TITLE.name
                )
            } catch (e: Exception) {
                SortField.TITLE
            },
            sortDirection = try {
                SortDirection.valueOf(
                    prefs.getString(
                        r("sort_direction"),
                        SortDirection.ASCENDING.name
                    ) ?: SortDirection.ASCENDING.name
                )
            } catch (e: Exception) {
                SortDirection.ASCENDING
            },
            viewMode = try {
                ViewMode.valueOf(
                    prefs.getString("view_mode", ViewMode.ALL_FOLDERS.name)
                        ?: ViewMode.ALL_FOLDERS.name
                )
            } catch (e: Exception) {
                ViewMode.ALL_FOLDERS
            },
            thumbnailMode = try {
                ThumbnailMode.valueOf(
                    prefs.getString("thumbnail_mode", ThumbnailMode.SMART.name)
                        ?: ThumbnailMode.SMART.name
                )
            } catch (e: Exception) {
                ThumbnailMode.FIRST_FRAME
            },
            thumbnailFramePosition = prefs.getFloat("thumbnail_frame_position", 33f),
            showWatchBadge = prefs.getBoolean(r("show_watch_badge"), true),
            showSubtitle = prefs.getBoolean(r("show_subtitle"), true),
            
            folderShowCount = prefs.getBoolean(r("folder_show_count"), true),
            folderShowSize = prefs.getBoolean(r("folder_show_size"), true),
            folderShowDate = prefs.getBoolean(r("folder_show_date"), true),
            folderShowWatchBadge = prefs.getBoolean(r("folder_show_watch_badge"), true)
        )
    }

    private fun updateSettings(updater: (ViewSettings) -> ViewSettings) {
        val current = _viewSettingsFlow.value
        val updated = updater(current)
        _viewSettingsFlow.value = updated

        prefs.edit().apply {
            putBoolean("show_quick_fab", updated.showQuickFab)
            putBoolean("select_by_thumbnail", updated.selectByThumbnail)
            putBoolean("enable_fab_preview", updated.enableFabPreview)
            putStringSet("scan_folders_list", updated.scanFoldersList)
            putBoolean("show_history_card", updated.showHistoryCard)
            putBoolean("show_storage_tracker", updated.showStorageTracker)
            putBoolean("show_latest_videos", updated.showLatestVideos)


            putString(w("layout_mode"), updated.layoutMode.name)
            putInt(w("grid_columns"), updated.gridColumns)
            putBoolean("show_thumbnail", updated.showThumbnail)
            putBoolean(w("show_length"), updated.showLength)
            putBoolean(w("display_length_over_thumbnail"), updated.displayLengthOverThumbnail)
            putBoolean(w("show_file_extension"), updated.showFileExtension)
            putBoolean(w("show_size"), updated.showSize)
            putBoolean(w("show_date"), updated.showDate)
            putBoolean(w("show_path"), updated.showPath)
            putBoolean(w("show_played_time"), updated.showPlayedTime)
            putBoolean(w("show_resolution"), updated.showResolution)
            putBoolean(w("show_frame_rate"), updated.showFrameRate)
            putString(w("sort_field"), updated.sortField.name)
            putString(w("sort_direction"), updated.sortDirection.name)
            putString("view_mode", updated.viewMode.name)
            putString("thumbnail_mode", updated.thumbnailMode.name)
            putFloat("thumbnail_frame_position", updated.thumbnailFramePosition)
            putBoolean("is_shortcuts_visible", updated.isShortcutsVisible)
            putBoolean("is_details_visible", updated.isDetailsVisible)
            putBoolean(w("show_watch_badge"), updated.showWatchBadge)
            putBoolean(w("show_subtitle"), updated.showSubtitle)
            
            putBoolean(w("folder_show_count"), updated.folderShowCount)
            putBoolean(w("folder_show_size"), updated.folderShowSize)
            putBoolean(w("folder_show_date"), updated.folderShowDate)
            putBoolean(w("folder_show_watch_badge"), updated.folderShowWatchBadge)

            apply()
        }
    }

    suspend fun updateShowQuickFab(show: Boolean) {
        updateSettings { it.copy(showQuickFab = show) }
    }

    suspend fun updateSelectByThumbnail(select: Boolean) {
        updateSettings { it.copy(selectByThumbnail = select) }
    }

    suspend fun updateEnableFabPreview(enable: Boolean) {
        updateSettings { it.copy(enableFabPreview = enable) }
    }

    suspend fun updateScanFoldersList(folders: Set<String>) {
        updateSettings { it.copy(scanFoldersList = folders) }
    }

    suspend fun updateShowHistoryCard(show: Boolean) {
        updateSettings { it.copy(showHistoryCard = show) }
    }

    suspend fun updateShowStorageTracker(show: Boolean) {
        updateSettings { it.copy(showStorageTracker = show) }
    }

    suspend fun updateShowLatestVideos(show: Boolean) {
        updateSettings { it.copy(showLatestVideos = show) }
    }



    suspend fun updateLayoutMode(mode: LayoutMode) {
        updateSettings { it.copy(layoutMode = mode) }
    }

    suspend fun updateGridColumns(cols: Int) {
        updateSettings { it.copy(gridColumns = cols) }
    }

    suspend fun updateSortField(field: SortField) {
        updateSettings { it.copy(sortField = field) }
    }

    suspend fun updateSortDirection(dir: SortDirection) {
        updateSettings { it.copy(sortDirection = dir) }
    }

    suspend fun updateShowThumbnail(show: Boolean) {
        updateSettings { it.copy(showThumbnail = show) }
    }

    suspend fun updateShowLength(show: Boolean) {
        updateSettings { it.copy(showLength = show) }
    }

    suspend fun updateShowFileExtension(show: Boolean) {
        updateSettings { it.copy(showFileExtension = show) }
    }

    suspend fun updateShowPlayedTime(show: Boolean) {
        updateSettings { it.copy(showPlayedTime = show) }
    }

    suspend fun updateShowResolution(show: Boolean) {
        updateSettings { it.copy(showResolution = show) }
    }

    suspend fun updateShowPath(show: Boolean) {
        updateSettings { it.copy(showPath = show) }
    }

    suspend fun updateShowSize(show: Boolean) {
        updateSettings { it.copy(showSize = show) }
    }

    suspend fun updateShowDate(show: Boolean) {
        updateSettings { it.copy(showDate = show) }
    }

    suspend fun updateDisplayLengthOverThumbnail(show: Boolean) {
        updateSettings { it.copy(displayLengthOverThumbnail = show) }
    }

    suspend fun updateShowFrameRate(show: Boolean) {
        updateSettings { it.copy(showFrameRate = show) }
    }

    suspend fun updateViewMode(mode: ViewMode) {
        updateSettings { it.copy(viewMode = mode) }
    }

    suspend fun updateThumbnailMode(mode: ThumbnailMode) {
        updateSettings { it.copy(thumbnailMode = mode) }
    }

    suspend fun updateThumbnailFramePosition(pos: Float) {
        updateSettings { it.copy(thumbnailFramePosition = pos) }
    }

    suspend fun updateIsShortcutsVisible(visible: Boolean) {
        updateSettings { it.copy(isShortcutsVisible = visible) }
    }

    suspend fun updateIsDetailsVisible(visible: Boolean) {
        updateSettings { it.copy(isDetailsVisible = visible) }
    }

    suspend fun updateShowWatchBadge(show: Boolean) {
        updateSettings { it.copy(showWatchBadge = show) }
    }

    suspend fun updateShowSubtitle(show: Boolean) {
        updateSettings { it.copy(showSubtitle = show) }
    }

    suspend fun updateFolderShowCount(show: Boolean) {
        updateSettings { it.copy(folderShowCount = show) }
    }

    suspend fun updateFolderShowSize(show: Boolean) {
        updateSettings { it.copy(folderShowSize = show) }
    }

    suspend fun updateFolderShowDate(show: Boolean) {
        updateSettings { it.copy(folderShowDate = show) }
    }

    suspend fun updateFolderShowWatchBadge(show: Boolean) {
        updateSettings { it.copy(folderShowWatchBadge = show) }
    }
}