package com.prismplay.data.repository

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UiCustomization(
    val fontScale: Float = 1f,
    val fontFamily: String = "default",
    val highContrast: Boolean = false,
    val startupScreen: String = "folders",
    val reduceMotion: Boolean = false,
    /** ARGB of the user's accent, or 0 for the stock iOS blue. */
    val accentColor: Int = 0
)

class UiCustomizationRepository(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences("ui_customization", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<UiCustomization> = _settings.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _settings.value = readSettings()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun readSettings() = UiCustomization(
        fontScale = prefs.getFloat("font_scale", 1f).coerceIn(0.8f, 1.4f),
        fontFamily = prefs.getString("font_family", "default")
            ?.takeIf { it in setOf("default", "ios", "sans", "serif", "mono") } ?: "default",
        highContrast = prefs.getBoolean("high_contrast", false),
        startupScreen = prefs.getString("startup_screen", "folders")
            ?.takeIf { it in setOf("folders", "videos", "settings") } ?: "folders",
        reduceMotion = prefs.getBoolean("reduce_motion", false),
        accentColor = prefs.getInt("accent_color", 0)
    )

    // Every setter updates the flow right away so the UI changes live, then saves in the background.
    private fun change(transform: (UiCustomization) -> UiCustomization, save: SharedPreferences.Editor.() -> Unit) {
        _settings.value = transform(_settings.value)
        prefs.edit().apply(save).apply()
    }

    fun setFontScale(scale: Float) {
        val value = scale.coerceIn(0.8f, 1.4f)
        change({ it.copy(fontScale = value) }) { putFloat("font_scale", value) }
    }

    fun setFontFamily(family: String) {
        if (family in setOf("default", "ios", "sans", "serif", "mono")) {
            change({ it.copy(fontFamily = family) }) { putString("font_family", family) }
        }
    }

    fun setHighContrast(enabled: Boolean) =
        change({ it.copy(highContrast = enabled) }) { putBoolean("high_contrast", enabled) }

    fun setStartupScreen(screen: String) {
        if (screen in setOf("folders", "videos", "settings")) {
            change({ it.copy(startupScreen = screen) }) { putString("startup_screen", screen) }
        }
    }

    fun setReduceMotion(enabled: Boolean) =
        change({ it.copy(reduceMotion = enabled) }) { putBoolean("reduce_motion", enabled) }

    fun setAccentColor(argb: Int) =
        change({ it.copy(accentColor = argb) }) { putInt("accent_color", argb) }
}
