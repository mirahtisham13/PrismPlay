package com.prismplay.data.media

import android.content.ContentUris
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import com.prismplay.data.database.AppDatabase
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Renaming or moving a file directly gives it a new MediaStore ID, and PrismPlay stores resume
 * position, watch history and the chosen external subtitle by that ID. These helpers rescan the
 * file and move the saved data from the old ID to the new one, so nothing is lost.
 */
object VideoHistoryMigrator {

    /** Video URI in the same form the library uses (content://media/external/video/media/ID). */
    private fun videoUri(id: Long): Uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)

    /** MediaStore URI currently registered for [path], or null if it isn't indexed. */
    fun uriForPath(context: Context, path: String): Uri? = runCatching {
        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Video.Media._ID),
            "${MediaStore.Video.Media.DATA} = ?",
            arrayOf(path),
            null
        )?.use { if (it.moveToFirst()) videoUri(it.getLong(0)) else null }
    }.getOrNull()

    /** Old URIs of every video inside [folderPath] (recursively), keyed by absolute path. */
    fun urisInFolder(context: Context, folderPath: String): Map<String, Uri> {
        val result = mutableMapOf<String, Uri>()
        val prefix = folderPath.trimEnd('/') + "/"
        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DATA),
                "${MediaStore.Video.Media.DATA} LIKE ?",
                arrayOf("$prefix%"),
                null
            )?.use { c ->
                while (c.moveToNext()) {
                    val path = c.getString(1) ?: continue
                    result[path] = videoUri(c.getLong(0))
                }
            }
        }
        return result
    }

    /** Scans [path] and returns its new video URI (waits up to 5 seconds). */
    private suspend fun scan(context: Context, path: String): Uri? = withTimeoutOrNull(5_000) {
        suspendCancellableCoroutine { cont ->
            MediaScannerConnection.scanFile(context, arrayOf(path), null) { _, uri ->
                val id = uri?.let { runCatching { ContentUris.parseId(it) }.getOrNull() }
                if (cont.isActive) cont.resume(id?.let { videoUri(it) })
            }
        }
    }

    /**
     * Call after a file moved from [oldPath] to [newPath]. Removes the stale index entry for the
     * old path, indexes the new one and moves saved data from [oldUri] to the new URI.
     */
    suspend fun onFileMoved(context: Context, oldUri: Uri?, oldPath: String, newPath: String) {
        runCatching { MediaScannerConnection.scanFile(context, arrayOf(oldPath), null, null) }
        val newUri = scan(context, newPath) ?: uriForPath(context, newPath)
        if (oldUri == null || newUri == null || oldUri == newUri) return
        migrate(context, oldUri.toString(), newUri.toString())
    }

    private suspend fun migrate(context: Context, oldUri: String, newUri: String) {
        try {
            val db = AppDatabase.getDatabase(context)
            val history = db.watchHistoryDao()
            history.getHistory(oldUri)?.let { entry ->
                history.insert(entry.copy(uri = newUri))
                history.deleteHistory(oldUri)
            }
            val metadata = db.videoMetadataDao()
            metadata.getMetadataByUri(oldUri)?.let { meta ->
                metadata.insertOrUpdate(meta.copy(uri = newUri))
            }
        } catch (e: Exception) {
            Log.w("VideoHistoryMigrator", "Could not move saved data from $oldUri to $newUri", e)
        }
    }
}
