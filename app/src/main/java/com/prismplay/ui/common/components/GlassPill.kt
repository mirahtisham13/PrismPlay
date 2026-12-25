package com.prismplay.ui.common.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * iOS 26 toolbar glass. With a live backdrop it is real liquid glass; over a plain top bar,
 * where there is nothing to bend, it draws the same look statically: a milky body, a bright
 * rim fading down and a soft shadow.
 */
@Composable
fun Modifier.glassPill(shape: Shape = CircleShape): Modifier {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val style = LocalLiquidGlassConfig.current.navBarStyle.supported()
    val body = if (dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.78f)
    val rim = Brush.verticalGradient(
        if (dark) {
            listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.06f))
        } else {
            listOf(Color.White, Color.Black.copy(alpha = 0.06f))
        }
    )
    val glass = if (LocalLiquidBackdrop.current != null && style != com.prismplay.data.repository.GlassStyle.SOLID) {
        Modifier.liquidGlass(
            shape = shape,
            fallback = body,
            tint = if (dark) Color.Black else Color.White,
            style = style,
            strength = 0.5f,
            castShadow = true,
            darkTheme = dark
        )
    } else {
        Modifier
            .shadow(6.dp, shape, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.16f))
            .background(body, shape)
    }
    return this.then(glass).border(0.75.dp, rim, shape)
}

/** A capsule grouping toolbar icons, like the search and sort buttons on iOS 26. */
@Composable
fun GlassActionPill(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier
            .padding(end = 8.dp)
            .glassPill(CircleShape)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/** Round glass button holding one icon. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .padding(horizontal = 8.dp)
            .size(40.dp)
            .glassPill(CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
    }
}

/** The back arrow used on every settings page, sitting in a glass circle. */
@Composable
fun GlassBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick, modifier)
}
