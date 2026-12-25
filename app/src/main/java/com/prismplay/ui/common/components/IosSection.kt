package com.prismplay.ui.common.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding

/**
 * True for rows placed directly inside an [IosSection]. Cards read it and draw flat,
 * so the section can wrap all of them in one shared card. Cards reset it for their own
 * content, so nested decorations keep their look.
 */
val LocalInIosGroup = staticCompositionLocalOf { false }

/** Where the shared card and its dividers sit, written during layout, read when drawing. */
private class SectionGeometry {
    // State backed, so a row appearing or hiding redraws the card even if the size stays.
    var cardTop by androidx.compose.runtime.mutableFloatStateOf(0f)
    var cardBottom by androidx.compose.runtime.mutableFloatStateOf(0f)
    var dividers by androidx.compose.runtime.mutableStateOf(emptyList<Float>())
}

/**
 * iOS inset-grouped section: the first child is the section title, every following
 * child becomes a row inside one rounded card, split by hairline dividers.
 * Rows that are hidden (zero height) get no divider.
 */
@Composable
fun IosSection(
    modifier: Modifier = Modifier,
    hasHeader: Boolean = true,
    dividerInset: androidx.compose.ui.unit.Dp = 58.dp,
    content: @Composable () -> Unit
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardColor = if (dark) Color(0xFF1C1C1E) else Color.White
    val edgeColor = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
    val dividerColor = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    val geometry = remember { SectionGeometry() }

    Layout(
        content = { CompositionLocalProvider(LocalInIosGroup provides true, content = content) },
        modifier = modifier.drawBehind {
            if (geometry.cardBottom <= geometry.cardTop) return@drawBehind
            val radius = CornerRadius(22.dp.toPx())
            val top = Offset(0f, geometry.cardTop)
            val cardSize = Size(size.width, geometry.cardBottom - geometry.cardTop)
            drawRoundRect(cardColor, top, cardSize, radius)
            drawRoundRect(edgeColor, top, cardSize, radius, style = Stroke(0.5.dp.toPx()))
            val inset = dividerInset.toPx()
            val thickness = 0.5.dp.toPx()
            geometry.dividers.forEach { y ->
                drawLine(dividerColor, Offset(inset, y), Offset(size.width, y), thickness)
            }
        }
    ) { measurables, constraints ->
        val childConstraints = constraints.copy(minHeight = 0)
        val placeables = measurables.map { it.measure(childConstraints) }
        val headerGap = 2.dp.roundToPx()
        val width = constraints.maxWidth
        var y = 0
        val positions = IntArray(placeables.size)
        val dividers = mutableListOf<Float>()
        var cardTop = -1
        var lastRowBottom = -1
        placeables.forEachIndexed { index, placeable ->
            val isHeader = hasHeader && index == 0
            if (isHeader) {
                positions[index] = y
                y += placeable.height
                if (placeable.height > 0) y += headerGap
            } else {
                if (placeable.height > 0) {
                    if (cardTop < 0) cardTop = y else dividers.add(y.toFloat())
                    lastRowBottom = y + placeable.height
                }
                positions[index] = y
                y += placeable.height
            }
        }
        if (geometry.dividers != dividers) geometry.dividers = dividers
        geometry.cardTop = if (cardTop < 0) 0f else cardTop.toFloat()
        geometry.cardBottom = if (lastRowBottom < 0) 0f else lastRowBottom.toFloat()
        layout(width, y) {
            placeables.forEachIndexed { index, placeable -> placeable.place(0, positions[index]) }
        }
    }
}

/** iOS section title: small grey capitals sitting just above its card. */
@Composable
fun IosSectionTitle(text: String, modifier: Modifier = Modifier) {
    androidx.compose.material3.Text(
        text = text.uppercase(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = androidx.compose.ui.unit.TextUnit(12.5f, androidx.compose.ui.unit.TextUnitType.Sp),
        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        letterSpacing = androidx.compose.ui.unit.TextUnit(0.4f, androidx.compose.ui.unit.TextUnitType.Sp),
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 7.dp)
    )
}
