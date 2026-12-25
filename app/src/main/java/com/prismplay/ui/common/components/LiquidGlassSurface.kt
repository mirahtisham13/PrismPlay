package com.prismplay.ui.common.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.prismplay.data.repository.GlassStyle

/**
 * The shared liquid-glass language used across PrismPlay.
 *
 * The surface is a layered translucent fill with a bright specular sweep, a
 * hairline rim and a soft drop shadow. It intentionally avoids a full-screen
 * blur pass so it stays cheap enough for lists, sheets and player chrome; the
 * app-wide [LiquidGlassBackground] supplies the colour that shines through.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    tint: Color? = null,
    strong: Boolean = false,
    flat: Boolean = false,
    liquid: Boolean = false,
    liquidTint: Color? = null,
    liquidStyle: GlassStyle? = null,
    content: @Composable BoxScope.() -> Unit
) {
    if (LocalInIosGroup.current && !liquid) {
        // A row inside an IosSection: the section draws one shared card around all rows.
        Box(modifier = modifier.fillMaxWidth().padding(contentPadding)) {
            CompositionLocalProvider(LocalInIosGroup provides false) { content() }
        }
        return
    }
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glassStyle = (liquidStyle ?: LocalLiquidGlassConfig.current.navBarStyle).supported()
    if (liquid && LocalLiquidBackdrop.current != null && glassStyle != GlassStyle.SOLID) {
        // Real glass: the live content behind bends through the rim and shows through the body.
        val glassTint = liquidTint ?: MaterialTheme.colorScheme.surfaceContainerHigh
        Box(
            modifier = modifier
                .liquidGlass(
                    shape = shape,
                    fallback = glassTint.copy(alpha = 0.9f),
                    tint = glassTint,
                    style = glassStyle,
                    darkTheme = darkTheme
                )
                .clip(shape)
                .padding(contentPadding),
            content = content
        )
        return
    }
    // Graphite/pearl card: a near-opaque fill with only a
    // whisper of a rim, so content stays crisp like the reference screens.
    val base = tint ?: MaterialTheme.colorScheme.surfaceContainerHigh
    val fillAlpha = when {
        tint != null && tint.alpha < 1f -> tint.alpha
        strong -> if (darkTheme) 0.98f else 0.99f
        else -> if (darkTheme) 0.94f else 0.96f
    }
    val glassFill = Brush.verticalGradient(
        0f to base.copy(alpha = fillAlpha),
        0.55f to base.copy(alpha = (fillAlpha - 0.02f).coerceAtLeast(0f)),
        1f to base.copy(alpha = fillAlpha)
    )
    val rim = if (darkTheme) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.025f),
                Color.White.copy(alpha = 0.02f),
                Color.White.copy(alpha = 0.05f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.Black.copy(alpha = 0.06f),
                Color.Black.copy(alpha = 0.03f),
                Color.Black.copy(alpha = 0.02f),
                Color.Black.copy(alpha = 0.05f)
            )
        )
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (flat) 0.dp else if (strong) 8.dp else 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.30f),
                spotColor = Color.Black.copy(alpha = 0.36f)
            )
            .clip(shape)
            .background(if (flat) Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)) else glassFill, shape)
            .border(
                width = if (flat) 0.dp else 0.75.dp,
                brush = if (flat) Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)) else rim,
                shape = shape
            )
            .padding(contentPadding),
        content = content
    )
}

/**
 * A slowly drifting ambient backdrop for the whole app. Every translucent glass
 * surface picks up a little of this colour, so the chrome feels connected to
 * the page instead of floating on flat black.
 */
@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    backgroundColor: Color? = null,
    accentColor: Color? = null,
    gradientEnabled: Boolean = false,
    reduceMotion: Boolean = false
) {
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val transition = rememberInfiniteTransition(label = "liquid-glass-background")
    val drift = if (reduceMotion) 0f else transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(26_000, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
        label = "liquid-glass-drift"
    ).value
    val counterDrift = if (reduceMotion) 0f else transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(34_000, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
        label = "liquid-glass-counter-drift"
    ).value

    val base = backgroundColor ?: if (darkTheme) Color(0xFF000000) else Color(0xFFFFFFFF)
    // Strictly monochrome ambience: a barely-there white glow on black and a
    // barely-there black glow on white, so the page still reads pure black/white.
    val glowA = accentColor ?: if (darkTheme) Color.White else Color.Black
    val glowB = accentColor ?: if (darkTheme) Color.White else Color.Black
    val glowC = accentColor ?: if (darkTheme) Color.White else Color.Black
    val glowAlpha = if (gradientEnabled) 0.12f else if (darkTheme) 0f else 0.015f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (gradientEnabled) Brush.verticalGradient(
                    listOf(base, (accentColor ?: glowA).copy(alpha = if (darkTheme) 0.12f else 0.07f), base)
                ) else Brush.linearGradient(listOf(base, base))
            )
            .drawBehind {
                val width = size.width
                val height = size.height
                val radius = width.coerceAtLeast(height)

                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glowA.copy(alpha = glowAlpha), Color.Transparent),
                        center = Offset(
                            x = width * (0.10f + 0.16f * drift),
                            y = height * (0.06f + 0.04f * counterDrift)
                        ),
                        radius = radius * 0.86f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glowB.copy(alpha = glowAlpha * 0.82f), Color.Transparent),
                        center = Offset(
                            x = width * (0.94f - 0.14f * counterDrift),
                            y = height * (0.30f + 0.08f * drift)
                        ),
                        radius = radius * 0.74f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glowC.copy(alpha = glowAlpha * 0.70f), Color.Transparent),
                        center = Offset(
                            x = width * (0.44f + 0.18f * drift),
                            y = height * (0.96f - 0.06f * counterDrift)
                        ),
                        radius = radius * 0.82f
                    )
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            if (darkTheme) Color.Black.copy(alpha = 0.30f)
                            else Color.White.copy(alpha = 0.22f)
                        )
                    )
                )
            }
    )
}

/**
 * Shared transparent top bar used by screens across the app.
 * Callers keep their existing [TopAppBar] content without a grey container.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    windowInsets: WindowInsets = TopAppBarDefaults.windowInsets
) {
    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(24.dp),
        flat = true
    ) {
        TopAppBar(
            title = title,
            navigationIcon = navigationIcon,
            actions = actions,
            colors = colors.copy(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent
            ),
            windowInsets = windowInsets
        )
    }
}

