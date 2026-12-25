package com.prismplay.ui.screens.videolist.state

import com.prismplay.domain.model.Video
import com.prismplay.domain.model.VideoFolder

sealed interface ExplorerItem {
    data class FolderItem(val folder: VideoFolder) : ExplorerItem
    data class VideoItem(val video: Video) : ExplorerItem
}

data class PathSegment(val name: String, val absolutePath: String)
