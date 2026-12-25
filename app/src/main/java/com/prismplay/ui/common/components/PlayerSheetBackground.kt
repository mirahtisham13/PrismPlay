package com.prismplay.ui.common.components

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import com.prismplay.data.repository.GlassStyle

/**
 * Background for the player's menus (subtitles, audio, settings, chapters, decoder...).
 * It uses the same card colour as the app's settings pages, laid over a heavy frosted blur
 * of the video when the phone supports it, so the menus look like part of the app instead
 * of a separate Material surface.
 */
@Composable
fun Modifier.playerSheetBackground(shape: Shape): Modifier {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val card = if (dark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
    val backdrop = LocalLiquidBackdrop.current
    val style = LocalLiquidGlassConfig.current.controlsStyle
    if (backdrop == null || !isFrostedGlassSupported || style == GlassStyle.SOLID) {
        return this.background(card, shape)
    }
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(32.dp.toPx())
        },
        onDrawSurface = { drawRect(card.copy(alpha = 0.70f)) }
    )
}

/**
 * Fill for option cards and tab rows inside the player's menus. It sits one step above
 * [playerSheetBackground] (like grouped rows in iOS), so options stand out clearly.
 */
@Composable
fun playerOptionColor(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color(0xFF2C2C2E).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.95f)
}

/**
 * Dark liquid glass for small labels over the video (time/battery overlay, subtitles).
 * The video bends through the glass, and a dark layer on top keeps white text readable.
 * Falls back to a plain dark fill when glass is off or not supported.
 */
@Composable
fun Modifier.playerDarkGlass(shape: Shape, darkness: Float = 0.40f): Modifier =
    this
        .liquidGlass(
            shape = shape,
            fallback = Color.Black.copy(alpha = 0.50f),
            tint = Color.Black,
            style = LocalLiquidGlassConfig.current.controlsStyle,
            castShadow = false
        )
        .background(Color.Black.copy(alpha = darkness), shape)
        .clip(shape)
