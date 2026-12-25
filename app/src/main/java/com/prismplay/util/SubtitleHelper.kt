package com.prismplay.util

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.prismplay.data.mediainfo.MediaInfoOps
import java.io.File

object SubtitleHelper {
    // Ordered by preference when several sidecar files exist
    private val SUBTITLE_EXTENSIONS = listOf("srt", "ass", "ssa", "vtt", "sub", "idx", "ttml", "smi", "lrc")
    private val SUBTITLE_EXTENSION_SET = SUBTITLE_EXTENSIONS.toSet()

    /** Sidecar lookup for a single video. Cheap: file checks plus one MediaStore query at most. */
    fun findExternalSubtitle(context: Context, videoPath: String): String? {
        val file = File(videoPath)
        val parent = file.parentFile ?: return null
        val index = buildExternalSubtitleIndex(context, parent.absolutePath)
        return matchExternalSubtitle(index, file.name)
    }

    /**
     * Lists subtitle file names (lowercase) inside [folderPath] once, so a whole folder
     * can be matched without per-video disk hits.
     */
    fun buildExternalSubtitleIndex(context: Context, folderPath: String): Set<String> {
        val names = HashSet<String>()
        try {
            File(folderPath).listFiles()?.forEach { f ->
                val name = f.name.lowercase()
                if (name.substringAfterLast('.', "") in SUBTITLE_EXTENSION_SET) names.add(name)
            }
        } catch (_: SecurityException) {
        }

        // Scoped storage can hide non-media files from File APIs, so also ask MediaStore
        try {
            val projection = arrayOf(MediaStore.Files.FileColumns.DATA)
            val selection = "${MediaStore.Files.FileColumns.DATA} LIKE ? ESCAPE '\\'"
            val escaped = folderPath.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
            context.contentResolver.query(
                MediaStore.Files.getContentUri("external"),
                projection,
                selection,
                arrayOf("$escaped/%"),
                null
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                if (dataCol >= 0) {
                    while (cursor.moveToNext()) {
                        val path = cursor.getString(dataCol) ?: continue
                        if (path.substringBeforeLast('/') != folderPath) continue
                        val name = path.substringAfterLast('/').lowercase()
                        if (name.substringAfterLast('.', "") in SUBTITLE_EXTENSION_SET) names.add(name)
                    }
                }
            }
        } catch (_: SecurityException) {
        } catch (_: IllegalArgumentException) {
        } catch (_: UnsupportedOperationException) {
        }
        return names
    }

    /**
     * Matches "Movie.srt" and language-tagged names like "Movie.en.srt" for video "Movie.mkv".
     */
    fun matchExternalSubtitle(index: Set<String>, videoFileName: String): String? {
        if (index.isEmpty()) return null
        val base = videoFileName.substringBeforeLast('.').lowercase()
        for (ext in SUBTITLE_EXTENSIONS) {
            if ("$base.$ext" in index) return ext.uppercase()
        }
        val prefix = "$base."
        for (name in index) {
            if (name.startsWith(prefix)) {
                val ext = name.substringAfterLast('.')
                // Only accept one extra tag segment, e.g. ".en" or ".forced"
                val middle = name.removePrefix(prefix).removeSuffix(".$ext")
                if (!middle.contains('.') && middle.length <= 12) return ext.uppercase()
            }
        }
        return null
    }

    /**
     * Embedded subtitle format via MediaInfo (handles MKV/MP4 SRT, ASS, PGS, VobSub, etc.).
     * Returns null when the container has no text tracks.
     */
    suspend fun findEmbeddedSubtitleFormat(context: Context, videoPath: String, videoUri: String? = null): String? {
        val uri = when {
            !videoUri.isNullOrEmpty() -> Uri.parse(videoUri)
            videoPath.isNotEmpty() -> Uri.fromFile(File(videoPath))
            else -> return null
        }
        val fileName = videoPath.substringAfterLast('/').ifEmpty { "video" }
        val metadata = MediaInfoOps.extractBasicMetadata(context, uri, fileName).getOrNull() ?: return null
        if (!metadata.hasEmbeddedSubtitles) return null
        return metadata.subtitleCodec.split(' ').firstOrNull { it.isNotBlank() } ?: "SUB"
    }
}
