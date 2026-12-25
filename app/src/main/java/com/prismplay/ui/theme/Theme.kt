package com.prismplay.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.prismplay.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.prismplay.data.repository.UiCustomization

private val DarkColorScheme = darkColorScheme(
    primary                = DarkPrimary,
    onPrimary              = DarkOnPrimary,
    primaryContainer       = DarkPrimaryContainer,
    onPrimaryContainer     = DarkOnPrimaryContainer,
    secondary              = DarkSecondary,
    onSecondary            = DarkOnSecondary,
    secondaryContainer     = DarkSecondaryContainer,
    onSecondaryContainer   = DarkOnSecondaryContainer,
    tertiary               = DarkSecondary,
    onTertiary             = DarkOnSecondary,
    tertiaryContainer      = DarkSurfaceContainer,
    onTertiaryContainer    = DarkOnSurface,
    error                  = DarkError,
    onError                = DarkOnError,
    errorContainer         = Color(0xFF93000A),
    onErrorContainer       = Color(0xFFFFDAD6),
    background             = DarkBackground,
    onBackground           = DarkOnSurface,
    surface                = DarkSurface,
    onSurface              = DarkOnSurface,
    surfaceVariant         = DarkSurfaceVariant,
    onSurfaceVariant       = DarkOnSurfaceVariant,
    outline                = DarkOutline,
    outlineVariant         = DarkSurfaceVariant,
    inverseSurface         = LightSurface,
    inverseOnSurface       = LightOnSurface,
    inversePrimary         = LightPrimary,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow    = DarkSurface,
    surfaceContainer       = DarkSurfaceVariant,
    surfaceContainerHigh   = DarkSurfaceContainer,
    surfaceContainerHighest= DarkSurfaceHigh,
    scrim                  = Color(0xFF000000)
)

private val LightColorScheme = lightColorScheme(
    primary                = LightPrimary,
    onPrimary              = LightOnPrimary,
    primaryContainer       = LightPrimaryContainer,
    onPrimaryContainer     = LightOnPrimaryContainer,
    secondary              = LightSecondary,
    onSecondary            = LightOnSecondary,
    secondaryContainer     = LightSecondaryContainer,
    onSecondaryContainer   = LightOnSecondaryContainer,
    tertiary               = LightSecondary,
    onTertiary             = LightOnSecondary,
    tertiaryContainer      = LightSurfaceContainer,
    onTertiaryContainer    = LightOnSurface,
    error                  = LightError,
    onError                = LightOnError,
    errorContainer         = Color(0xFFFFDAD6),
    onErrorContainer       = Color(0xFF410002),
    background             = LightBackground,
    onBackground           = LightOnSurface,
    surface                = LightSurface,
    onSurface              = LightOnSurface,
    surfaceVariant         = LightSurfaceVariant,
    onSurfaceVariant       = LightOnSurfaceVariant,
    outline                = LightOutline,
    outlineVariant         = LightSurfaceContainer,
    inverseSurface         = DarkSurface,
    inverseOnSurface       = DarkOnSurface,
    inversePrimary         = DarkPrimary,
    surfaceContainerLowest = LightBackground,
    surfaceContainerLow    = LightSurfaceVariant,
    surfaceContainer       = LightSurfaceContainer,
    surfaceContainerHigh   = LightSurfaceHigh,
    surfaceContainerHighest= LightSurfaceHigh,
    scrim                  = Color(0xFF000000)
)

val PrismPlayShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small      = RoundedCornerShape(8.dp),
    medium     = RoundedCornerShape(12.dp),
    large      = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

/** iOS typeface: SF Pro Display. */
val IosFontFamily = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.Normal),
    Font(R.font.sf_pro_display_medium, FontWeight.Medium),
    Font(R.font.sf_pro_display_semibold, FontWeight.SemiBold),
    Font(R.font.sf_pro_display_bold, FontWeight.Bold),
    Font(R.font.sf_pro_display_bold, FontWeight.ExtraBold)
)

@Composable
fun PrismPlayTheme(
    forceDark: Boolean? = null,
    isNavBarTransparent: Boolean = true,
    customization: UiCustomization = UiCustomization(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme  = forceDark ?: systemDark
    val baseScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    // Fixed iOS palette: only contrast is adjustable now, colours are no longer user picked.
    val foreground = baseScheme.onSurface
    // A custom accent replaces the iOS blue; containers are tinted from it so chips match.
    val accented = if (customization.accentColor != 0) {
        val accent = Color(customization.accentColor)
        baseScheme.copy(
            primary = accent,
            onPrimary = if (accent.luminance() > 0.6f) Color.Black else Color.White,
            primaryContainer = lerp(baseScheme.background, accent, if (darkTheme) 0.28f else 0.16f),
            onPrimaryContainer = lerp(accent, foreground, if (darkTheme) 0.25f else 0.45f),
            inversePrimary = accent
        )
    } else {
        baseScheme
    }
    val colorScheme = if (customization.highContrast) {
        accented.copy(
            onSurfaceVariant = foreground.copy(alpha = 0.92f),
            outline = foreground.copy(alpha = 0.72f),
            outlineVariant = foreground.copy(alpha = 0.42f)
        )
    } else {
        accented
    }

    val typeface = when (customization.fontFamily) {
        "ios" -> IosFontFamily
        "sans" -> FontFamily.SansSerif
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        else -> FontFamily.Default
    }
    val baseTypography = Typography
    val iosFace = customization.fontFamily == "ios"
    // iOS text uses tight tracking: Material's wide letter spacing looks off with SF Pro.
    fun androidx.compose.ui.text.TextStyle.face() =
        if (iosFace) copy(fontFamily = typeface, letterSpacing = (-0.1).sp) else copy(fontFamily = typeface)
    val typography = androidx.compose.material3.Typography(
        displayLarge = baseTypography.displayLarge.face(),
        displayMedium = baseTypography.displayMedium.face(),
        displaySmall = baseTypography.displaySmall.face(),
        headlineLarge = baseTypography.headlineLarge.face(),
        headlineMedium = baseTypography.headlineMedium.face(),
        headlineSmall = baseTypography.headlineSmall.face(),
        titleLarge = baseTypography.titleLarge.face(),
        titleMedium = baseTypography.titleMedium.face(),
        titleSmall = baseTypography.titleSmall.face(),
        bodyLarge = baseTypography.bodyLarge.face(),
        bodyMedium = baseTypography.bodyMedium.face(),
        bodySmall = baseTypography.bodySmall.face(),
        labelLarge = baseTypography.labelLarge.face(),
        labelMedium = baseTypography.labelMedium.face(),
        labelSmall = baseTypography.labelSmall.face()
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as android.app.Activity).window
            val insetsController = WindowCompat.getInsetsController(window, view)
            WindowCompat.setDecorFitsSystemWindows(window, false)
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = if (isNavBarTransparent)
                Color.Transparent.toArgb()
            else
                colorScheme.background.toArgb()
            val lightSystemIcons = colorScheme.background.luminance() > 0.5f
            insetsController.isAppearanceLightStatusBars = lightSystemIcons
            insetsController.isAppearanceLightNavigationBars = lightSystemIcons
        }
    }

    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * customization.fontScale.coerceIn(0.8f, 1.4f))) {
        MaterialTheme(colorScheme = colorScheme, typography = typography, shapes = PrismPlayShapes, content = content)
    }
}

@Composable
fun DialogNavigationBarThemeFix() {
    val view      = LocalView.current
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.Transparent.toArgb()
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
}
