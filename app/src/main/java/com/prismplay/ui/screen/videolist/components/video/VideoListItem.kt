package com.prismplay.ui.screen.videolist.components.video

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismplay.domain.model.Video
import com.prismplay.domain.model.ViewSettings
import com.prismplay.ui.screen.videolist.components.common.VideoMetadataChips
import com.prismplay.ui.screen.videolist.components.common.VideoWatchState
import com.prismplay.ui.screen.videolist.components.common.WatchProgressBar
import com.prismplay.ui.screen.videolist.components.common.WatchStateBadge
import com.prismplay.ui.screen.videolist.components.common.getWatchState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoListItem(
    video: Video,
    settings: ViewSettings,
    isSelected: Boolean = false,
    lastPlayedAt: Long = 0L,
    lastPositionMs: Long = 0L,
    isLastPlayed: Boolean = false,
    onClick: (Video) -> Unit,
    onLongClick: (Video) -> Unit,
    onInfoClick: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
 
    val bgColor = if (isSelected)
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    else
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF1C1C1E) else Color(0xFFF4F4F4)
    val borderColor = MaterialTheme.colorScheme.primary
 
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick    = { onClick(video) },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick(video)
                }
            ),
        shape     = RoundedCornerShape(18.dp),
        colors    = CardDefaults.cardColors(containerColor = bgColor),
        elevation = CardDefaults.cardElevation(
            defaultElevation  = 0.dp,
            pressedElevation  = 0.dp
        ),
        border = if (isSelected) BorderStroke(1.5.dp, borderColor) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            //  Thumbnail 
            val watchState = remember(lastPlayedAt, lastPositionMs, video.duration, isLastPlayed) {
                getWatchState(lastPlayedAt, lastPositionMs, video.duration, isLastPlayed)
            }
            Card(
                modifier = Modifier
                    .size(width = 120.dp, height = 72.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .then(if (settings.selectByThumbnail) Modifier.clickable { onLongClick(video) } else Modifier)
                    .then(if (watchState is VideoWatchState.Completed) Modifier.alpha(0.6f) else Modifier),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (watchState is VideoWatchState.InProgress)
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
                    else
                        Color.Transparent
                ),
                elevation = CardDefaults.cardElevation(0.dp)
            ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
            ) {
                if (settings.showThumbnail) {
                    VideoThumbnail(
                        uri = video.uri,
                        modifier = Modifier.fillMaxSize(),
                        showPlayIcon = !isSelected
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Movie,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                        )
                    }
                }

                // Watch state badge (top-left): NEW / Running / Ended
                if (!isSelected && settings.showWatchBadge) {
                    WatchStateBadge(watchState, isLarge = false)
                }

                // Duration badge (shown only when displayLengthOverThumbnail is true)
                if (settings.showLength && settings.displayLengthOverThumbnail && !isSelected) {
                    DurationBadge(video.duration, isGrid = false)
                }
 
                // Watch-progress bar
                if (settings.showPlayedTime) {
                    WatchProgressBar(lastPositionMs, video.duration)
                }
 
                // Selection overlay (animated)
                ThumbnailSelectionOverlay(isSelected, isDense = true)
            }
            }
 
            Spacer(modifier = Modifier.width(14.dp))
 
            //  Text section 
            Column(modifier = Modifier.weight(1f)) {
                val displayTitle = remember(video.title, settings.showFileExtension) {
                    if (settings.showFileExtension) video.title
                    else video.title.substringBeforeLast(".")
                }
                Text(
                    text = displayTitle,
                    style     = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines  = 2,
                    overflow  = TextOverflow.Ellipsis,
                    color     = if (isSelected)
                        MaterialTheme.colorScheme.onPrimaryContainer
                    else if (watchState is VideoWatchState.Completed)
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    else
                        MaterialTheme.colorScheme.onSurface
                )
 
                if (settings.showSubtitle && video.subtitleExt != null) {
                    Spacer(modifier = Modifier.height(3.dp))
                    SubtitleFormatBadge(video.subtitleExt)
                }
 
                if (settings.showPath) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = video.path,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = if (isSelected)
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        else
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
 
                Spacer(modifier = Modifier.height(5.dp))
 
                VideoMetadataChips(video, settings, lastPositionMs)
            }

            // Info icon – only shown when caller provides onInfoClick
            if (onInfoClick != null) {
                IconButton(
                    onClick = onInfoClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = "Video Info",
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}


@Composable
fun SubtitleFormatBadge(extension: String) {
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val badgeBackground = if (darkTheme) Color(0xFF245C38) else Color(0xFFDDF2E2)
    val badgeForeground = if (darkTheme) Color(0xFFFFFFFF) else Color(0xFF185C31)

    Box(
        modifier = Modifier
            .background(badgeBackground, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Text(
            text = extension.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = badgeForeground
        )
    }
}
