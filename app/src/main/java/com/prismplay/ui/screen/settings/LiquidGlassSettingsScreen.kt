package com.prismplay.ui.screen.settings

import androidx.compose.foundation.layout.statusBarsPadding
import com.prismplay.ui.common.components.FloatingControlsHeight
import com.prismplay.ui.common.components.IosSettingsPage
import com.prismplay.ui.common.components.IosSectionTitle
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.luminance
import com.prismplay.ui.common.components.IosSection
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SwipeLeft
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.prismplay.data.repository.GlassStyle
import com.prismplay.data.repository.LiquidGlassConfig
import com.prismplay.data.repository.LiquidGlassSettingsRepository
import com.prismplay.ui.common.components.LibraryDestination
import com.prismplay.ui.common.components.LibraryNavigationBar
import com.prismplay.ui.common.components.LiquidGlassSurface
import com.prismplay.ui.common.components.isFrostedGlassSupported
import com.prismplay.ui.common.components.isLiquidGlassSupported
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Every liquid glass knob in one place, with a live tab bar preview card on top to try them on.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiquidGlassSettingsScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { LiquidGlassSettingsRepository.getInstance(context) }
    val config by repository.config.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val update: ((LiquidGlassConfig) -> LiquidGlassConfig) -> Unit = { change ->
        scope.launch { repository.update(change) }
    }

    IosSettingsPage(
        title = "Liquid Glass",
        onBack = onNavigateBack,
        spacing = 16.dp,
        // Pinned at the top under the back button, so changes stay in view while scrolling.
        topInset = PreviewHeight + 8.dp,
        overlay = {
            TabBarPreview(
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = FloatingControlsHeight)
                    .padding(horizontal = 16.dp)
            )
        }
    ) {

            if (!isLiquidGlassSupported) {
                NoteCard(
                    if (isFrostedGlassSupported) {
                        "This phone runs Android ${Build.VERSION.RELEASE}. Refraction needs Android 13, so Liquid and Clear show as Frosted."
                    } else {
                        "This phone runs Android ${Build.VERSION.RELEASE}. Live glass needs Android 12 or newer, so every style shows as Solid."
                    }
                )
            }

            IosSection {
                SectionLabel("Tab bar style")
                StylePicker(config.navBarStyle) { style -> update { it.copy(navBarStyle = style) } }
            }

            IosSection {
                SectionLabel("Player controls style")
                StylePicker(config.controlsStyle) { style -> update { it.copy(controlsStyle = style) } }
                NoteCard("Any style but Solid draws the video in a TextureView so the controls can see it. Pick Solid if playback stutters.")
            }

            IosSection {
                SectionLabel("Battery")
                SettingToggleCard(
                    icon = Icons.Default.BatterySaver,
                    title = "Solid style on low battery",
                    subtitle = "Below ${com.prismplay.ui.common.components.LOW_BATTERY_PERCENT}% battery, or when Battery Saver is on, the tab bar and player switch to Solid to save power",
                    checked = config.lowBatterySolid,
                    onCheckedChange = { on -> update { it.copy(lowBatterySolid = on) } }
                )
                if (config.lowBatterySolid && com.prismplay.ui.common.components.rememberLowPowerActive()) {
                    NoteCard("Battery is low right now, so the tab bar and player are using Solid. Your chosen styles come back when you charge.")
                }
            }

            IosSection {
            SectionLabel("Tab bar animation")
            SettingToggleCard(
                icon = Icons.Default.WaterDrop,
                title = "Liquid selection",
                subtitle = "The selection swells into a glass droplet that magnifies the tabs as it moves",
                checked = config.liquidSelection,
                onCheckedChange = { on -> update { it.copy(liquidSelection = on) } }
            )
            SettingToggleCard(
                icon = Icons.Default.SwipeLeft,
                title = "Drag to switch tabs",
                subtitle = "Slide your finger along the bar and the droplet follows it",
                checked = config.dragToSwitch,
                onCheckedChange = { on -> update { it.copy(dragToSwitch = on) } }
            )
            SettingToggleCard(
                icon = Icons.Default.Palette,
                title = "Accent colour icons",
                subtitle = "Colour the selected tab with the app accent instead of the text colour",
                checked = config.accentIcons,
                onCheckedChange = { on -> update { it.copy(accentIcons = on) } }
            )
            }

            IosSection {
            SectionLabel("Optics")
            SliderCard(
                icon = Icons.Default.BlurOn,
                title = "Blur radius",
                value = config.blurRadius,
                max = LiquidGlassConfig.MAX_BLUR,
                label = "${config.blurRadius.roundToInt()} dp"
            ) { v -> update { it.copy(blurRadius = v) } }
            SliderCard(
                icon = Icons.Default.Layers,
                title = "Refraction height",
                value = config.refractionHeight,
                max = LiquidGlassConfig.MAX_REFRACTION_HEIGHT,
                label = "${config.refractionHeight.roundToInt()} dp"
            ) { v -> update { it.copy(refractionHeight = v) } }
            SliderCard(
                icon = Icons.Default.Contrast,
                title = "Refraction amount",
                value = config.refractionAmount,
                max = LiquidGlassConfig.MAX_REFRACTION_AMOUNT,
                label = "${config.refractionAmount.roundToInt()} dp"
            ) { v -> update { it.copy(refractionAmount = v) } }
            SliderCard(
                icon = Icons.Default.Gradient,
                title = "Tint opacity",
                value = config.tintOpacity,
                max = LiquidGlassConfig.MAX_TINT,
                label = "${(config.tintOpacity * 100).roundToInt()}%"
            ) { v -> update { it.copy(tintOpacity = v) } }
            }

            IosSection {
            SectionLabel("Effects")
            SettingToggleCard(
                icon = Icons.Default.Colorize,
                title = "Chromatic aberration",
                subtitle = "Rainbow split along the bent edges",
                checked = config.chromaticAberration,
                onCheckedChange = { on -> update { it.copy(chromaticAberration = on) } }
            )
            SettingToggleCard(
                icon = Icons.Default.Layers,
                title = "Depth effect",
                subtitle = "Rounder, thicker looking lens",
                checked = config.depthEffect,
                onCheckedChange = { on -> update { it.copy(depthEffect = on) } }
            )
            SettingToggleCard(
                icon = Icons.Default.AutoAwesome,
                title = "Vibrancy",
                subtitle = "Boost the colours seen through the glass",
                checked = config.vibrancy,
                onCheckedChange = { on -> update { it.copy(vibrancy = on) } }
            )
            SettingToggleCard(
                icon = Icons.Default.Brightness7,
                title = "Edge highlight",
                subtitle = "Thin specular rim catching the light",
                checked = config.edgeHighlight,
                onCheckedChange = { on -> update { it.copy(edgeHighlight = on) } }
            )
            SettingToggleCard(
                icon = Icons.Default.WbSunny,
                title = "Glass glow",
                subtitle = "Soft light across the top of the glass",
                checked = config.glassGlow,
                onCheckedChange = { on -> update { it.copy(glassGlow = on) } }
            )
            SettingToggleCard(
                icon = Icons.Default.Layers,
                title = "Shadow",
                subtitle = "Soft shadow under floating glass",
                checked = config.shadow,
                onCheckedChange = { on -> update { it.copy(shadow = on) } }
            )
            }

            OutlinedButton(
                onClick = { scope.launch { repository.reset() } },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Reset to defaults")
            }
    }
}

private val PreviewHeight = 84.dp

/**
 * Live tab bar sitting on a colourful card, like a real screen in miniature.
 * The card is recorded as the bar's backdrop, so every knob below shows here at once.
 */
@Composable
private fun TabBarPreview(modifier: Modifier = Modifier) {
    val previewBackdrop = rememberLayerBackdrop()
    var previewTab by remember { mutableStateOf(LibraryDestination.VIDEOS) }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardShape = RoundedCornerShape(24.dp)
    val rim = if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
    val page = if (dark) Color(0xFF000000) else Color(0xFFF2F2F7)
    val line = if (dark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.14f)
    val thumbs = if (dark) {
        listOf(Color(0xFF2C3E57), Color(0xFF4A2F3F), Color(0xFF2F4A3A))
    } else {
        listOf(Color(0xFFB9D3F0), Color(0xFFF1C6D0), Color(0xFFC4E6CF))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(PreviewHeight)
            .consumeWindowInsets(WindowInsets.navigationBars),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .clip(cardShape)
                .layerBackdrop(previewBackdrop)
        ) {
            // A calm mock of the video list in theme colours: enough detail to see the glass
            // bend it, without fighting the tab icons for contrast.
            drawRect(page)
            val pad = 10.dp.toPx()
            val thumbW = size.width * 0.28f
            val thumbH = 28.dp.toPx()
            val gap = 8.dp.toPx()
            val radius = CornerRadius(10.dp.toPx())
            var top = pad
            var i = 0
            while (top < size.height) {
                drawRoundRect(thumbs[i % thumbs.size], Offset(pad, top), Size(thumbW, thumbH), radius)
                val textX = pad + thumbW + 12.dp.toPx()
                val lineH = 8.dp.toPx()
                drawRoundRect(line, Offset(textX, top + 5.dp.toPx()), Size(size.width * 0.42f, lineH), CornerRadius(lineH / 2f))
                drawRoundRect(line.copy(alpha = line.alpha * 0.6f), Offset(textX, top + 18.dp.toPx()), Size(size.width * 0.26f, lineH), CornerRadius(lineH / 2f))
                top += thumbH + gap
                i++
            }
        }
        Box(
            Modifier
                .matchParentSize()
                .border(0.75.dp, rim, cardShape)
        )
        LibraryNavigationBar(
            selected = previewTab,
            onSelect = { previewTab = it },
            backdrop = previewBackdrop,
            shareMotion = false
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    IosSectionTitle(text)
}

@Composable
private fun NoteCard(text: String) {
    LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun StylePicker(selected: GlassStyle, onSelect: (GlassStyle) -> Unit) {
    LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                GlassStyle.entries.forEach { style ->
                    val active = style == selected
                    val fill by animateColorAsState(
                        if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent,
                        label = "styleFill"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(fill)
                            .clickable { onSelect(style) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            style.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Text(
                selected.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun SliderCard(
    icon: ImageVector,
    title: String,
    value: Float,
    max: Float,
    label: String,
    onChange: (Float) -> Unit
) {
    LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface)
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(start = 16.dp)
                )
                Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Slider(value = value.coerceIn(0f, max), onValueChange = onChange, valueRange = 0f..max)
        }
    }
}
