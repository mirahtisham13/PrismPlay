package com.prismplay.ui.screen.settings

import com.prismplay.ui.common.components.IosSettingsPage
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import kotlin.math.roundToInt
import androidx.compose.foundation.horizontalScroll
import androidx.compose.animation.animateColorAsState
import com.prismplay.ui.common.components.IosSection
import com.prismplay.ui.common.components.IosSectionTitle
import com.prismplay.ui.common.components.LiquidGlassSwitch

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.MotionPhotosOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.WebAsset
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.luminance
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.prismplay.R
import com.prismplay.viewmodel.SettingsViewModel
import com.prismplay.ui.common.components.LiquidGlassSurface
import com.prismplay.ui.common.components.LocalInIosGroup
import androidx.compose.runtime.CompositionLocalProvider
import com.prismplay.data.repository.UiCustomization

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettingsScreen(
    onNavigateBack: () -> Unit,
    settingsViewModel: SettingsViewModel = viewModel()
) {
    val isDark by settingsViewModel.isDarkTheme.collectAsState()
    val navBarTransparent by settingsViewModel.isNavBarTransparent.collectAsState()
    val customization by settingsViewModel.uiCustomization.collectAsState()

    IosSettingsPage(
        title = stringResource(R.string.settings_display),
        onBack = onNavigateBack,
        spacing = 16.dp
    ) {
        Spacer(Modifier.height(4.dp))

        // Theme selector: Light / Dark / System Default
        IosSection {
            AppearanceSectionLabel(stringResource(R.string.appearance_theme))

            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.appearance_dark_theme),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemeModeCard(
                            label = stringResource(R.string.appearance_dark),
                            icon = Icons.Default.DarkMode,
                            previewBg = Color(0xFF000000),
                            previewFg = Color(0xFFFFFFFF),
                            selected = isDark == true,
                            modifier = Modifier.weight(1f),
                            onClick = { settingsViewModel.setDarkTheme(true) }
                        )
                        ThemeModeCard(
                            label = stringResource(R.string.appearance_light),
                            icon = Icons.Default.LightMode,
                            previewBg = Color(0xFFFFFFFF),
                            previewFg = Color(0xFF000000),
                            selected = isDark == false,
                            modifier = Modifier.weight(1f),
                            onClick = { settingsViewModel.setDarkTheme(false) }
                        )
                        ThemeModeCard(
                            label = stringResource(R.string.appearance_system_default),
                            icon = Icons.Default.BrightnessAuto,
                            previewBg = MaterialTheme.colorScheme.surfaceVariant,
                            previewFg = MaterialTheme.colorScheme.onSurface,
                            selected = isDark == null,
                            modifier = Modifier.weight(1f),
                            onClick = { settingsViewModel.resetDarkTheme() }
                        )
                    }
                }
            }

            SettingToggleCard(
                icon = Icons.Default.WebAsset,
                title = "Transparent Navigation Buttons",
                subtitle = "Content scrolls behind the system navigation buttons",
                checked = navBarTransparent,
                onCheckedChange = { settingsViewModel.setNavBarTransparent(it) }
            )
        }

        UiCustomizationPanel(
                settings = customization,
                onFontScale = settingsViewModel::setAppFontScale,
                onFontFamily = settingsViewModel::setAppFontFamily,
                onHighContrast = settingsViewModel::setHighContrast,
                onStartupScreen = settingsViewModel::setStartupScreen,
                onReduceMotion = settingsViewModel::setReduceMotion
            )

        IosSection {
            AppearanceSectionLabel("Colour & icon")
            AccentColorCard(current = customization.accentColor, onPick = settingsViewModel::setAccentColor)
            AppIconCard()
        }
    }


}

@Composable
private fun UiCustomizationPanel(
    settings: UiCustomization,
    onFontScale: (Float) -> Unit,
    onFontFamily: (String) -> Unit,
    onHighContrast: (Boolean) -> Unit,
    onStartupScreen: (String) -> Unit,
    onReduceMotion: (Boolean) -> Unit
) {
    IosSection {
        AppearanceSectionLabel("Personalization")
        LiquidGlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Typography", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                // The slider keeps its own value while dragging and saves on release. Saving on every
                // tick rescaled the whole app under the finger, so the thumb jumped around.
                var dragScale by remember { mutableStateOf<Float?>(null) }
                val shownScale = dragScale ?: settings.fontScale
                Text("App text size · ${(shownScale * 100).roundToInt()}%", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = shownScale,
                    onValueChange = { dragScale = (it * 20f).roundToInt() / 20f },
                    onValueChangeFinished = {
                        dragScale?.let(onFontScale)
                        dragScale = null
                    },
                    valueRange = 0.8f..1.4f,
                    steps = 11
                )
                Text("Font", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IosPillGroup(
                    options = listOf("ios" to "iOS", "default" to "System", "sans" to "Sans", "serif" to "Serif", "mono" to "Mono"),
                    selected = settings.fontFamily,
                    onSelect = onFontFamily
                )
                Text("Text scaling respects Android’s accessibility font setting and adds this app-specific multiplier.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LiquidGlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Startup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Open the app on", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IosPillGroup(
                    options = listOf("folders" to "Folders", "videos" to "Videos", "settings" to "Settings"),
                    selected = settings.startupScreen,
                    onSelect = onStartupScreen
                )
            }
        }
        SettingToggleCard(
            title = "High contrast",
            subtitle = "Increase text and divider contrast throughout the app",
            checked = settings.highContrast,
            onCheckedChange = onHighContrast,
            icon = Icons.Default.BrightnessAuto
        )
        SettingToggleCard(
            title = "Reduce motion",
            subtitle = "Stop ambient background animation to reduce motion and battery use",
            checked = settings.reduceMotion,
            onCheckedChange = onReduceMotion,
            icon = Icons.Default.MotionPhotosOff
        )
    }
}

@Composable
private fun ThemeModeCard(
    label: String,
    icon: ImageVector,
    previewBg: Color,
    previewFg: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = previewBg
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = previewFg,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = previewFg,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AppearanceSectionLabel(label: String) {
    IosSectionTitle(label)
}

@Composable
internal fun ThemeOption(
    text: String,
    selected: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (selected) MaterialTheme.colorScheme.primary
                   else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        RadioButton(selected = selected, onClick = null)
    }
}

/** iOS inset card used by every settings sub-screen: flat, hairline edge, 22dp corners. */
@Composable
internal fun IosSettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (LocalInIosGroup.current) {
        // Inside an IosSection the section draws the shared card.
        Box(modifier = modifier.fillMaxWidth()) {
            CompositionLocalProvider(LocalInIosGroup provides false) { content() }
        }
        return
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (dark) Color(0xFF1C1C1E) else Color.White)
            .border(0.5.dp, if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f), shape)
    ) {
        content()
    }
}

/** Coloured rounded-square icon badge, like the icons in iOS settings. */
@Composable
internal fun IosIconBadge(icon: ImageVector, color: Color = MaterialTheme.colorScheme.primary) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
    }
}

@Composable
private fun IosRowText(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(text = title, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun SettingToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    IosSettingsCard(modifier.alpha(if (enabled) 1f else 0.38f)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (enabled) Modifier.clickable { onCheckedChange(!checked) } else Modifier)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (icon != null) IosIconBadge(icon)
            IosRowText(title, subtitle, Modifier.weight(1f))
            LiquidGlassSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled
            )
        }
    }
}

@Composable
internal fun SettingClickableCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    IosSettingsCard(modifier.alpha(if (enabled) 1f else 0.38f)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (enabled) Modifier.clickable { onClick() } else Modifier)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (icon != null) IosIconBadge(icon)
            IosRowText(title, subtitle, Modifier.weight(1f))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** iOS style capsule choices: the picked one fills with the accent, the rest stay soft grey. */
@Composable
internal fun IosPillGroup(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val idle = if (dark) Color(0xFF2C2C2E) else Color(0xFFE9E9EE)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (key, label) ->
            val active = key == selected
            val fill by animateColorAsState(if (active) MaterialTheme.colorScheme.primary else idle, label = "pillFill")
            val text by animateColorAsState(if (active) Color.White else MaterialTheme.colorScheme.onSurface, label = "pillText")
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(fill)
                    .clickable { onSelect(key) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = text, style = MaterialTheme.typography.labelLarge, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
            }
        }
    }
}
