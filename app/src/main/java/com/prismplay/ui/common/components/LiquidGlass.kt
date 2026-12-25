package com.prismplay.ui.common.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.prismplay.data.repository.GlassStyle
import com.prismplay.data.repository.LiquidGlassConfig

/**
 * Content that real liquid glass samples. A screen records the content behind its glass
 * with `Modifier.layerBackdrop(...)` and provides it here; glass drawn under this local
 * then refracts, blurs and tints that live content.
 */
val LocalLiquidBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** The user's liquid glass settings, provided once at the app root. */
val LocalLiquidGlassConfig = staticCompositionLocalOf { LiquidGlassConfig.Default }

/** Refraction needs AGSL runtime shaders, which arrived in Android 13. */
val isLiquidGlassSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** Live blur alone (Frosted) works from Android 12. */
val isFrostedGlassSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** The style this phone can actually draw, stepping down Liquid/Clear to Frosted to Solid. */
fun GlassStyle.supported(): GlassStyle = when {
    this == GlassStyle.SOLID -> GlassStyle.SOLID
    (this == GlassStyle.LIQUID || this == GlassStyle.CLEAR) && isLiquidGlassSupported -> this
    isFrostedGlassSupported -> GlassStyle.FROSTED
    else -> GlassStyle.SOLID
}

/**
 * Applies the blur and lens for [style] using the user's [config].
 * [strength] scales refraction for small shapes (buttons) or animations (0 = off).
 */
fun BackdropEffectScope.glassEffects(style: GlassStyle, config: LiquidGlassConfig, strength: Float = 1f) {
    if (config.vibrancy) vibrancy()
    val blurDp = when (style) {
        GlassStyle.LIQUID -> config.blurRadius
        GlassStyle.CLEAR -> config.blurRadius.coerceAtMost(1f)
        GlassStyle.FROSTED -> config.blurRadius.coerceAtLeast(16f)
        GlassStyle.SOLID -> 0f
    }.coerceIn(0f, LiquidGlassConfig.MAX_BLUR)
    if (blurDp > 0f) blur(blurDp.dp.toPx())
    if (style == GlassStyle.LIQUID || style == GlassStyle.CLEAR) {
        // A bevel thicker than a third of the shape folds over itself, so it is capped.
        val height = (config.refractionHeight.dp.toPx() * strength).coerceAtMost(size.minDimension * 0.34f)
        val amount = (config.refractionAmount.dp.toPx() * strength).coerceAtMost(size.minDimension * 0.9f)
        if (height >= 0.75f && amount >= 0.75f) {
            lens(
                refractionHeight = height,
                refractionAmount = amount,
                depthEffect = config.depthEffect,
                chromaticAberration = config.chromaticAberration
            )
        }
    }
}

/** Tint and optional top glow painted on the glass body. */
fun DrawScope.glassSurface(style: GlassStyle, config: LiquidGlassConfig, tint: Color, darkTheme: Boolean) {
    val opacity = when (style) {
        GlassStyle.CLEAR -> config.tintOpacity * 0.35f
        else -> config.tintOpacity
    }.coerceIn(0f, 1f)
    if (tint.isSpecified) drawRect(tint.copy(alpha = opacity))
    if (config.glassGlow) {
        drawRect(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = if (darkTheme) 0.09f else 0.22f), Color.Transparent)
            )
        )
    }
}

/**
 * Draws glass of [style] inside [shape] using the user's settings: vibrancy, blur, lens
 * refraction with rainbow edges, tint, glow, rim highlight and shadow. Without a backdrop,
 * for Solid, or on phones that can't draw the style, it paints [fallback] instead.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    fallback: Color,
    tint: Color = Color.Unspecified,
    style: GlassStyle = LocalLiquidGlassConfig.current.navBarStyle,
    strength: Float = 1f,
    castShadow: Boolean = true,
    darkTheme: Boolean = true
): Modifier {
    val backdrop = LocalLiquidBackdrop.current
    val config = LocalLiquidGlassConfig.current
    val drawn = style.supported()
    if (backdrop == null || drawn == GlassStyle.SOLID) return this.background(fallback, shape)
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = { glassEffects(drawn, config, strength) },
        highlight = if (config.edgeHighlight) {
            { Highlight.Default }
        } else {
            null
        },
        shadow = if (castShadow && config.shadow) {
            { Shadow(radius = 12.dp, offset = DpOffset(0.dp, 4.dp), color = Color.Black.copy(alpha = 0.28f)) }
        } else {
            null
        },
        onDrawSurface = { glassSurface(drawn, config, tint, darkTheme) }
    )
}

/**
 * Glass for the small HUDs floating over the video (volume, brightness, speed, seek, toasts).
 * It follows the player controls style and keeps a dark tint so white text stays readable.
 * With no video backdrop, or with Solid, it falls back to the old dark translucent fill.
 */
@Composable
fun Modifier.playerHudGlass(shape: Shape, fallbackAlpha: Float = 0.6f): Modifier =
    this.liquidGlass(
        shape = shape,
        fallback = Color.Black.copy(alpha = fallbackAlpha),
        tint = Color.Black,
        style = LocalLiquidGlassConfig.current.controlsStyle,
        strength = 0.6f,
        castShadow = false
    )
