package com.prismplay.ui.screen.settings

import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prismplay.ui.common.components.LiquidGlassSurface
import com.prismplay.ui.theme.IosBlue
import com.prismplay.ui.theme.IosGreen
import com.prismplay.ui.theme.IosIndigo
import com.prismplay.ui.theme.IosOrange
import com.prismplay.ui.theme.IosPink
import com.prismplay.ui.theme.IosPurple
import com.prismplay.ui.theme.IosRed
import com.prismplay.ui.theme.IosTeal
import com.prismplay.util.AppIconManager
import kotlinx.coroutines.launch

private val AccentPresets = listOf(IosRed, IosOrange, IosGreen, IosTeal, IosIndigo, IosPurple, IosPink)

/**
 * Accent colour row: iOS blue (the default), a few iOS presets and a custom swatch that opens
 * a full colour picker. [current] is ARGB, or 0 for the default.
 */
@Composable
internal fun AccentColorCard(current: Int, onPick: (Int) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    val isPreset = current == 0 || AccentPresets.any { it.toArgb() == current }

    LiquidGlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Accent colour", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Swatch(IosBlue, selected = current == 0) { onPick(0) }
                AccentPresets.forEach { color ->
                    Swatch(color, selected = current == color.toArgb()) { onPick(color.toArgb()) }
                }
                // Custom: shows the picked colour, or a rainbow ring with a plus.
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (!isPreset) {
                                Brush.linearGradient(listOf(Color(current), Color(current)))
                            } else {
                                Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red))
                            }
                        )
                        .clickable { showPicker = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (!isPreset) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = "Custom colour",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    if (showPicker) {
        ColorPickerDialog(
            initial = if (current != 0) Color(current) else IosBlue,
            onDismiss = { showPicker = false },
            onConfirm = {
                onPick(it.toArgb())
                showPicker = false
            }
        )
    }
}

@Composable
private fun Swatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(color)
            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f), CircleShape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

/** HSV picker: saturation/brightness square, hue bar, hex field and a live preview. */
@Composable
private fun ColorPickerDialog(initial: Color, onDismiss: () -> Unit, onConfirm: (Color) -> Unit) {
    val start = remember {
        FloatArray(3).also { AndroidColor.colorToHSV(initial.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    val color = Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat, value)))
    var hex by remember { mutableStateOf("") }
    LaunchedEffect(hue, sat, value) { hex = "%06X".format(color.toArgb() and 0xFFFFFF) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(26.dp),
        title = { Text("Custom accent") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Saturation left to right, brightness top to bottom.
                val pickSv: (Offset, Float, Float) -> Unit = { p, w, h ->
                    sat = (p.x / w).coerceIn(0f, 1f)
                    value = 1f - (p.y / h).coerceIn(0f, 1f)
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { pickSv(it, size.width.toFloat(), size.height.toFloat()) }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                pickSv(change.position, size.width.toFloat(), size.height.toFloat())
                            }
                        }
                ) {
                    val pure = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                    drawRect(Brush.horizontalGradient(listOf(Color.White, pure)))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val c = Offset(sat * size.width, (1f - value) * size.height)
                    drawCircle(Color.White, radius = 11.dp.toPx(), center = c, style = Stroke(3.dp.toPx()))
                    drawCircle(Color.Black.copy(alpha = 0.3f), radius = 13.dp.toPx(), center = c, style = Stroke(1.dp.toPx()))
                }
                val pickHue: (Float, Float) -> Unit = { x, w -> hue = (x / w).coerceIn(0f, 1f) * 360f }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .pointerInput(Unit) { detectTapGestures { pickHue(it.x, size.width.toFloat()) } }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ -> pickHue(change.position.x, size.width.toFloat()) }
                        }
                ) {
                    val hues = (0..6).map { Color(AndroidColor.HSVToColor(floatArrayOf(it * 60f, 1f, 1f))) }
                    drawRoundRect(Brush.horizontalGradient(hues), cornerRadius = CornerRadius(size.height / 2f))
                    val x = hue / 360f * size.width
                    drawCircle(Color.White, radius = size.height / 2f, center = Offset(x.coerceIn(size.height / 2f, size.width - size.height / 2f), size.height / 2f), style = Stroke(3.dp.toPx()))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(color))
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { text ->
                            val clean = text.removePrefix("#").filter { it.isLetterOrDigit() }.take(6).uppercase()
                            hex = clean
                            if (clean.length == 6) {
                                clean.toIntOrNull(16)?.let { rgb ->
                                    val hsv = FloatArray(3)
                                    AndroidColor.colorToHSV(rgb or 0xFF000000.toInt(), hsv)
                                    hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                                }
                            }
                        },
                        prefix = { Text("#") },
                        singleLine = true,
                        label = { Text("Hex") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(color) }) { Text("Use colour") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Launcher icon colours: the same emblem drawn small, tap one to switch the home screen icon. */
@Composable
internal fun AppIconCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { current = AppIconManager.current(context) }

    LiquidGlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("App icon", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconManager.choices.forEach { choice ->
                    val selected = choice.id == current
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Canvas(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .then(
                                    if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(15.dp)) else Modifier
                                )
                                .clickable {
                                    if (!selected) {
                                        current = choice.id
                                        scope.launch {
                                            AppIconManager.apply(context, choice.id)
                                            Toast.makeText(context, "Icon changed. Your launcher may take a moment to update.", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                        ) {
                            drawRect(Brush.linearGradient(listOf(choice.backgroundStart, choice.backgroundEnd)))
                            drawCircle(Brush.radialGradient(listOf(choice.accent.copy(alpha = 0.2f), Color.Transparent)), radius = size.minDimension * 0.42f)
                            val r = size.minDimension * 0.2f
                            val stroke = size.minDimension * 0.035f
                            drawCircle(Color.White.copy(alpha = 0.1f), radius = r, style = Stroke(stroke))
                            drawArc(
                                color = choice.accent,
                                startAngle = -90f,
                                sweepAngle = 270f,
                                useCenter = false,
                                topLeft = Offset(center.x - r, center.y - r),
                                size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                                style = Stroke(stroke, cap = StrokeCap.Round)
                            )
                            val t = r * 0.5f
                            val play = Path().apply {
                                moveTo(center.x - t * 0.7f, center.y - t)
                                lineTo(center.x - t * 0.7f, center.y + t)
                                lineTo(center.x + t, center.y)
                                close()
                            }
                            drawPath(play, Color(0xFFF2F4F8))
                        }
                        Text(
                            choice.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
