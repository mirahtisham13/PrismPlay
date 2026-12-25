package com.prismplay.viewmodel

import android.app.Application
import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.media.MediaScannerConnection
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.prismplay.data.media.FileTransferOps
import com.prismplay.data.model.VideoItem
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FileOperationState(
    val isOperating: Boolean = false,
    val title: String = "",
    val currentFileName: String = "",
    val overallProgress: Float = 0f,
    val fileProgressPercentage: Int = 0,
    val isMove: Boolean = true,
    val isCancelled: Boolean = false
)

/**
 * Tracks which file action is waiting for a system permission grant (IntentSender result).
 */
sealed class PendingFileAction {
    data class Delete(val uris: List<Uri>) : PendingFileAction()
    data class Rename(val uri: Uri, val newName: String) : PendingFileAction()
    data class Move(val videos: List<VideoItem>, val destRelativePath: String) : PendingFileAction()
    data class Copy(val videos: List<VideoItem>, val destRelativePath: String) : PendingFileAction()
}

/**
 * ViewModel that handles all MediaStore / Scoped Storage file operations
 * (delete, rename, copy, move) with correct API-level handling.
 */
class FileOperationsViewModel(application: Application) : AndroidViewModel(application) {

    private val _operationInProgress = MutableStateFlow(false)
    val operationInProgress: StateFlow<Boolean> = _operationInProgress.asStateFlow()

    private val _operationState = MutableStateFlow(FileOperationState())
    val operationState: StateFlow<FileOperationState> = _operationState.asStateFlow()

    @Volatile
    private var cancelRequested = false

    fun cancelCurrentOperation() {
        cancelRequested = true
    }

    /** Non-null = show this message as a Toast then clear. */
    private val _operationResult = MutableStateFlow<String?>(null)
    val operationResult: StateFlow<String?> = _operationResult.asStateFlow()

    /**
     * Non-null = the screen must launch this IntentSender via the ActivityResult launcher.
     * After the sender is consumed/launched, call [clearPendingIntentSender].
     */
    private val _pendingIntentSender = MutableStateFlow<android.content.IntentSender?>(null)
    val pendingIntentSender: StateFlow<android.content.IntentSender?> = _pendingIntentSender.asStateFlow()

    /** Stored so we know what to execute once the user grants permission. */
    private var pendingAction: PendingFileAction? = null

    private val _pendingDeletionsFlow = MutableSharedFlow<List<Uri>>()
    val pendingDeletionsFlow: SharedFlow<List<Uri>> = _pendingDeletionsFlow.asSharedFlow()

    private val _showOverwriteDialog = MutableStateFlow(false)
    val showOverwriteDialog: StateFlow<Boolean> = _showOverwriteDialog.asStateFlow()

    private var pendingVideos: List<VideoItem> = emptyList()
    private var pendingDestRelativePath: String = ""

    // PUBLIC API

    fun moveVideos(context: Context, videos: List<VideoItem>, destRelativePath: String, overwrite: Boolean = false) {
        if (!overwrite) {
            val hasConflict = videos.any { video ->
                val sourceFile = java.io.File(video.path)
                FileTransferOps.isFileConflict(context, destRelativePath, sourceFile.name)
            }
            if (hasConflict) {
                pendingVideos = videos
                pendingDestRelativePath = destRelativePath
                _showOverwriteDialog.value = true
                return
            }
        }

        cancelRequested = false
        viewModelScope.launch {
            _operationInProgress.value = true
            var successCount = 0
            var failCount = 0
            val total = videos.size

            for ((index, video) in videos.withIndex()) {
                if (cancelRequested) break

                _operationState.value = FileOperationState(
                    isOperating = true,
                    title = "Moving ${index + 1} of $total file${if (total != 1) "s" else ""}...",
                    currentFileName = video.title,
                    overallProgress = index.toFloat() / total,
                    fileProgressPercentage = 0,
                    isMove = true
                )

                try {
                    val result = FileTransferOps.moveVideoScoped(
                        context = context,
                        sourceVideo = video,
                        destRelativePath = destRelativePath,
                        overwrite = overwrite,
                        isCancelled = { cancelRequested }
                    ) { progress ->
                        _operationState.value = _operationState.value.copy(
                            fileProgressPercentage = progress
                        )
                    }
                    val error = result.exceptionOrNull()
                    if (result.isSuccess) {
                        successCount++
                    } else if (error is SecurityException && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        // Android wants the user to confirm changing this file: ask once for the rest.
                        val remaining = videos.drop(index)
                        pendingAction = PendingFileAction.Move(remaining, destRelativePath)
                        _pendingIntentSender.value = MediaStore.createWriteRequest(
                            context.contentResolver, remaining.map { it.uri }
                        ).intentSender
                        break
                    } else {
                        Log.w("FileOperationsViewModel", "Move failed for ${video.path}", error)
                        failCount++
                    }
                } catch (e: android.app.RecoverableSecurityException) {
                    pendingAction = PendingFileAction.Move(videos.drop(index), destRelativePath)
                    _pendingIntentSender.value = e.userAction.actionIntent.intentSender
                    break
                } catch (e: Exception) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && e is SecurityException) {
                        val intentSender = MediaStore.createWriteRequest(context.contentResolver, listOf(video.uri)).intentSender
                        pendingAction = PendingFileAction.Move(videos.drop(index), destRelativePath)
                        _pendingIntentSender.value = intentSender
                        break
                    }
                    failCount++
                }
            }

            _operationResult.value = if (cancelRequested) "Move cancelled" else buildOpResult("Moved", successCount, failCount)
            _operationInProgress.value = false
            _operationState.value = FileOperationState(isOperating = false)
            _needsRefresh.value = true
        }
    }

    fun confirmOverwrite(context: Context) {
        _showOverwriteDialog.value = false
        val videos = pendingVideos
        val destPath = pendingDestRelativePath
        pendingVideos = emptyList()
        pendingDestRelativePath = ""
        if (videos.isNotEmpty() && destPath.isNotEmpty()) {
            moveVideos(context, videos, destPath, overwrite = true)
        }
    }

    fun cancelOverwrite() {
        _showOverwriteDialog.value = false
        pendingVideos = emptyList()
        pendingDestRelativePath = ""
    }

    fun copyVideos(context: Context, videos: List<VideoItem>, destRelativePath: String) {
        cancelRequested = false
        viewModelScope.launch {
            _operationInProgress.value = true
            var successCount = 0
            var failCount = 0
            val total = videos.size

            for ((index, video) in videos.withIndex()) {
                if (cancelRequested) break

                _operationState.value = FileOperationState(
                    isOperating = true,
                    title = "Copying ${index + 1} of $total file${if (total != 1) "s" else ""}...",
                    currentFileName = video.title,
                    overallProgress = index.toFloat() / total,
                    fileProgressPercentage = 0,
                    isMove = false
                )

                try {
                    val result = FileTransferOps.copyVideoScoped(
                        context = context,
                        sourceVideo = video,
                        destRelativePath = destRelativePath,
                        overwrite = false,
                        isCancelled = { cancelRequested }
                    ) { progress ->
                        _operationState.value = _operationState.value.copy(
                            fileProgressPercentage = progress
                        )
                    }
                    if (result.isSuccess) {
                        successCount++
                    } else {
                        Log.w("FileOperationsViewModel", "Copy failed for ${video.path}", result.exceptionOrNull())
                        failCount++
                    }
                } catch (e: Exception) {
                    failCount++
                }
            }
            _operationResult.value = if (cancelRequested) "Copy cancelled" else buildOpResult("Copied", successCount, failCount)
            _operationInProgress.value = false
            _operationState.value = FileOperationState(isOperating = false)
            _needsRefresh.value = true
        }
    }

    fun clearResult() { _operationResult.value = null }
    fun clearPendingIntentSender() { _pendingIntentSender.value = null }

    //  DELETE 

    fun deleteVideos(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                if (FileTransferOps.hasAllFilesAccess()) {
                    // "All files access": delete the files directly, no system confirmation.
                    val deleted = withContext(Dispatchers.IO) { deleteWithFileApi(context, uris) }
                    _operationResult.value = if (deleted == uris.size) "Successfully deleted $deleted videos."
                        else "Deleted $deleted of ${uris.size} videos."
                    _needsRefresh.value = true
                    _operationInProgress.value = false
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val pi = MediaStore.createDeleteRequest(context.contentResolver, uris)
                    pendingAction = PendingFileAction.Delete(uris)
                    _pendingIntentSender.value = pi.intentSender
                } else {
                    executeDeleteApi29(context, uris)
                }
            } catch (e: Exception) {
                _operationResult.value = "Delete failed: ${e.localizedMessage}"
            } finally {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R && !FileTransferOps.hasAllFilesAccess()) {
                    _operationInProgress.value = false
                }
                // For API 30+ we leave progress=true until onPermissionGranted is called
            }
        }
    }

    /** Called when the user dismisses or denies the system permission dialog. */
    fun onPermissionDenied() {
        if (pendingAction == null && !_operationInProgress.value) return
        pendingAction = null
        _operationInProgress.value = false
        _operationResult.value = "Operation cancelled."
    }

    /** Single entry point called by the screen on any RESULT_OK from the IntentSender launcher. */
    fun onPermissionGranted(context: Context) {
        when (val action = pendingAction) {
            is PendingFileAction.Delete -> onDeletePermissionGranted(context)
            is PendingFileAction.Rename -> onRenamePermissionGranted(context)
            is PendingFileAction.Move -> {
                pendingAction = null
                moveVideos(context, action.videos, action.destRelativePath, overwrite = true)
            }
            is PendingFileAction.Copy -> {
                pendingAction = null
                copyVideos(context, action.videos, action.destRelativePath)
            }
            null -> {}
        }
    }

    private val _needsRefresh = MutableStateFlow(false)
    val needsRefresh: StateFlow<Boolean> = _needsRefresh.asStateFlow()

    fun onRefreshHandled() { _needsRefresh.value = false }

    /** Called by the screen when the ActivityResult from the delete IntentSender returns RESULT_OK. */
    fun onDeletePermissionGranted(context: Context) {
        val action = pendingAction as? PendingFileAction.Delete ?: return
        pendingAction = null
        viewModelScope.launch {
            try {
                val deletedCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    action.uris.size 
                } else {
                    withContext(Dispatchers.IO) {
                        action.uris.count { uri ->
                            try { context.contentResolver.delete(uri, null, null) > 0 } catch (e: Exception) { false }
                        }
                    }
                }
                _operationResult.value = "Successfully deleted $deletedCount videos."
                _needsRefresh.value = true
            } catch (e: Exception) {
                _operationResult.value = "Delete failed: ${e.localizedMessage}"
            } finally {
                _operationInProgress.value = false
            }
        }
    }

    //  RENAME 
    fun renameVideo(context: Context, uri: Uri, newName: String) {
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                if (FileTransferOps.hasAllFilesAccess()) {
                    // "All files access": rename the file itself, no system confirmation needed.
                    val finalName = withContext(Dispatchers.IO) { renameWithFileApi(context, uri, newName) }
                    _operationResult.value = "Renamed to \"$finalName\" successfully."
                    _needsRefresh.value = true
                    _operationInProgress.value = false
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    // API 30+: request write permission first
                    val pi = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                    pendingAction = PendingFileAction.Rename(uri, newName)
                    _pendingIntentSender.value = pi.intentSender
                } else {
                    // API 29: try direct update
                    executeRenameApi29(context, uri, newName)
                    _operationInProgress.value = false
                }
            } catch (e: Exception) {
                _operationResult.value = "Rename failed: ${e.localizedMessage}"
                _operationInProgress.value = false
            }
        }
    }

    /**
     * Renames a folder using the File API.
     * Needs MANAGE_EXTERNAL_STORAGE on API 30+; the screen asks for it before calling this.
     */
    fun renameFolder(context: Context, folderPath: String, newName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !android.os.Environment.isExternalStorageManager()) {
            _operationResult.value = "Rename failed: All files access is not granted."
            return
        }
        viewModelScope.launch {
            _operationInProgress.value = true
            try {
                withContext(Dispatchers.IO) {
                    val oldFolder = java.io.File(folderPath)
                    if (!oldFolder.exists()) throw IllegalStateException("Folder does not exist.")
                    
                    val newFolder = java.io.File(oldFolder.parentFile, newName)
                    if (newFolder.exists()) throw IllegalStateException("A folder with this name already exists.")

                    // Remember each video's current ID so its saved data can follow it.
                    val oldVideoUris = com.prismplay.data.media.VideoHistoryMigrator.urisInFolder(context, oldFolder.absolutePath)
                    if (oldFolder.renameTo(newFolder)) {
                        val oldPrefix = oldFolder.absolutePath.trimEnd('/')
                        val newPrefix = newFolder.absolutePath.trimEnd('/')
                        oldVideoUris.forEach { (oldPath, oldUri) ->
                            if (oldPath.startsWith("$oldPrefix/")) {
                                com.prismplay.data.media.VideoHistoryMigrator.onFileMoved(
                                    context, oldUri, oldPath, newPrefix + oldPath.removePrefix(oldPrefix)
                                )
                            }
                        }
                        // Scan all files in the new folder to update MediaStore
                        val filesToScan = mutableListOf<String>()
                        fun collectFiles(file: java.io.File) {
                            if (file.isDirectory) {
                                file.listFiles()?.forEach { collectFiles(it) }
                            } else {
                                filesToScan.add(file.absolutePath)
                            }
                        }
                        collectFiles(newFolder)
                        
                        if (filesToScan.isNotEmpty()) {
                            MediaScannerConnection.scanFile(context, filesToScan.toTypedArray(), null, null)
                        }
                        _operationResult.value = "Folder renamed successfully."
                    } else {
                        throw IllegalStateException("Rename failed.")
                    }
                }
            } catch (e: Exception) {
                _operationResult.value = "Rename failed: ${e.localizedMessage}"
            } finally {
                _operationInProgress.value = false
            }
        }
    }

    /** Called by the screen when the ActivityResult from the rename IntentSender returns RESULT_OK. */
    fun onRenamePermissionGranted(context: Context) {
        val action = pendingAction as? PendingFileAction.Rename ?: return
        pendingAction = null
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, action.newName)
                    }
                    context.contentResolver.update(action.uri, values, null, null)
                }
                _operationResult.value = "Renamed to \"${action.newName}\" successfully."
            } catch (e: Exception) {
                _operationResult.value = "Rename failed: ${e.localizedMessage}"
            } finally {
                _operationInProgress.value = false
            }
        }
    }

    // PRIVATE HELPERS

    /** Deletes each video's file and removes it from MediaStore. Returns how many were deleted. */
    private fun deleteWithFileApi(context: Context, uris: List<Uri>): Int {
        var count = 0
        for (uri in uris) {
            val path = runCatching {
                context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null }
            }.getOrNull()
            val file = path?.let { java.io.File(it) }
            if (file != null && file.exists() && !file.delete()) continue
            runCatching { context.contentResolver.delete(uri, null, null) }
            if (path != null) MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
            count++
        }
        return count
    }

    /** Renames the video's file on disk and refreshes MediaStore. Keeps the old extension if none was typed. */
    private suspend fun renameWithFileApi(context: Context, uri: Uri, newName: String): String {
        val path = context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            ?: throw IllegalStateException("Could not find the video file.")
        val source = java.io.File(path)
        val ext = source.extension
        val finalName = if (ext.isNotEmpty() && !newName.endsWith(".$ext", ignoreCase = true)) "$newName.$ext" else newName
        if (finalName.contains('/')) throw IllegalArgumentException("Name can't contain \"/\".")
        val target = java.io.File(source.parentFile, finalName)
        if (target.exists()) throw IllegalStateException("A file with this name already exists.")
        if (!source.renameTo(target)) throw IllegalStateException("Android refused to rename the file.")
        // New MediaStore ID: carry resume position, history and subtitle choice over.
        com.prismplay.data.media.VideoHistoryMigrator.onFileMoved(context, uri, source.absolutePath, target.absolutePath)
        return finalName
    }
    private suspend fun executeDeleteApi29(context: Context, uris: List<Uri>) {
        withContext(Dispatchers.IO) {
            val failedUris = mutableListOf<Uri>()
            for (uri in uris) {
                try {
                    context.contentResolver.delete(uri, null, null)
                } catch (e: RecoverableSecurityException) {
                    // Collect one IntentSender for first failed file only (API 29 limitation)
                    // Store the full list as pending so all can be retried
                    if (pendingAction == null) {
                        pendingAction = PendingFileAction.Delete(uris)
                        _pendingIntentSender.value = e.userAction.actionIntent.intentSender
                    }
                    failedUris.add(uri)
                } catch (e: Exception) {
                    failedUris.add(uri)
                }
            }
            val deletedCount = uris.size - failedUris.size
            if (failedUris.isEmpty()) {
                _operationResult.value = "Successfully deleted ${deletedCount} videos."
                _needsRefresh.value = true
            } else if (deletedCount > 0) {
                _needsRefresh.value = true
            }
            // If there are failed URIs with a RecoverableSecurityException,
            // UI will see pendingIntentSender and launch it.
        }
    }

    private suspend fun executeRenameApi29(context: Context, uri: Uri, newName: String) {
        withContext(Dispatchers.IO) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, newName)
                }
                context.contentResolver.update(uri, values, null, null)
                _operationResult.value = "Renamed to \"$newName\" successfully."
            } catch (e: RecoverableSecurityException) {
                pendingAction = PendingFileAction.Rename(uri, newName)
                _pendingIntentSender.value = e.userAction.actionIntent.intentSender
            }
        }
    }

    private fun resolveUrisToVideoItems(context: Context, uris: List<Uri>): List<VideoItem> {
        val list = mutableListOf<VideoItem>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT
        )
        for (uri in uris) {
            try {
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID))
                        val title = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)) ?: "Unknown"
                        val duration = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION))
                        val data = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)) ?: ""
                        val size = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE))
                        val width = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH))
                        val height = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT))
                        val contentUri = android.content.ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                        val folderName = java.io.File(data).parentFile?.name ?: "Unknown"
                        list.add(
                            VideoItem(
                                uri = contentUri,
                                title = title,
                                duration = duration,
                                folderName = folderName,
                                path = data,
                                thumbnailUri = contentUri,
                                size = size,
                                width = width,
                                height = height
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e("FileOperationsViewModel", "Failed to resolve URI to VideoItem: $uri", e)
            }
        }
        return list
    }

    fun moveVideosByUri(context: Context, uris: List<Uri>, destRelativePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val videos = resolveUrisToVideoItems(context, uris)
            withContext(Dispatchers.Main) {
                moveVideos(context, videos, destRelativePath)
            }
        }
    }

    fun copyVideosByUri(context: Context, uris: List<Uri>, destRelativePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val videos = resolveUrisToVideoItems(context, uris)
            withContext(Dispatchers.Main) {
                copyVideos(context, videos, destRelativePath)
            }
        }
    }

    private fun getDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(
            uri,
            arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    private fun buildOpResult(verb: String, success: Int, fail: Int): String {
        return if (fail == 0) "$verb $success file(s) successfully."
        else "$verb $success file(s). $fail failed."
    }
}
