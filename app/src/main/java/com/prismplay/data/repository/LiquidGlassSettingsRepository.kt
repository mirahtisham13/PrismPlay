package com.prismplay.data.repository

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** How a glass surface is drawn. */
enum class GlassStyle(val label: String, val description: String) {
    LIQUID("Liquid", "Live refraction, blur and rainbow edges"),
    CLEAR("Clear", "Refraction with almost no blur or tint"),
    FROSTED("Frosted", "Strong blur, no edge refraction"),
    SOLID("Solid", "Opaque surface, no live effects")
}

/** Every liquid glass knob the user can turn. Sizes are in dp. */
data class LiquidGlassConfig(
    val navBarStyle: GlassStyle = GlassStyle.LIQUID,
    val controlsStyle: GlassStyle = GlassStyle.CLEAR,
    val blurRadius: Float = 5f,
    val refractionHeight: Float = 14f,
    val refractionAmount: Float = 26f,
    val tintOpacity: Float = 0.24f,
    val glassGlow: Boolean = true,
    val edgeHighlight: Boolean = true,
    val chromaticAberration: Boolean = true,
    val depthEffect: Boolean = true,
    val vibrancy: Boolean = true,
    val shadow: Boolean = true,
    val liquidSelection: Boolean = true,
    val dragToSwitch: Boolean = true,
    val accentIcons: Boolean = true,
    /** Below 20% battery (not charging) or in Battery Saver, use Solid for the tab bar and player. */
    val lowBatterySolid: Boolean = true
) {
    companion object {
        val Default = LiquidGlassConfig()
        const val MAX_BLUR = 32f
        const val MAX_REFRACTION_HEIGHT = 40f
        const val MAX_REFRACTION_AMOUNT = 64f
        const val MAX_TINT = 0.9f
    }
}

class LiquidGlassSettingsRepository private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("liquid_glass_settings", Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(LiquidGlassConfig.Default)

    init {
        // Prefs are read off the main thread; defaults show for the first frame or two.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { _config.value = read() }
    }
    val config: StateFlow<LiquidGlassConfig> = _config.asStateFlow()

    suspend fun update(transform: (LiquidGlassConfig) -> LiquidGlassConfig) {
        val updated = transform(_config.value)
        _config.value = updated
        withContext(Dispatchers.IO) { write(updated) }
    }

    suspend fun reset() = update { LiquidGlassConfig.Default }

    private fun read(): LiquidGlassConfig {
        val d = LiquidGlassConfig.Default
        fun style(key: String, fallback: GlassStyle) =
            prefs.getString(key, null)?.let { name -> GlassStyle.entries.firstOrNull { it.name == name } } ?: fallback
        return LiquidGlassConfig(
            navBarStyle = style("nav_bar_style", d.navBarStyle),
            controlsStyle = style("controls_style_v2", d.controlsStyle),
            blurRadius = prefs.getFloat("blur_radius", d.blurRadius),
            refractionHeight = prefs.getFloat("refraction_height", d.refractionHeight),
            refractionAmount = prefs.getFloat("refraction_amount", d.refractionAmount),
            tintOpacity = prefs.getFloat("tint_opacity", d.tintOpacity),
            glassGlow = prefs.getBoolean("glass_glow", d.glassGlow),
            edgeHighlight = prefs.getBoolean("edge_highlight", d.edgeHighlight),
            chromaticAberration = prefs.getBoolean("chromatic_aberration", d.chromaticAberration),
            depthEffect = prefs.getBoolean("depth_effect", d.depthEffect),
            vibrancy = prefs.getBoolean("vibrancy", d.vibrancy),
            shadow = prefs.getBoolean("shadow", d.shadow),
            liquidSelection = prefs.getBoolean("liquid_selection", d.liquidSelection),
            dragToSwitch = prefs.getBoolean("drag_to_switch", d.dragToSwitch),
            accentIcons = prefs.getBoolean("accent_icons", d.accentIcons),
            lowBatterySolid = prefs.getBoolean("low_battery_solid", d.lowBatterySolid)
        )
    }

    private fun write(c: LiquidGlassConfig) {
        prefs.edit()
            .putString("nav_bar_style", c.navBarStyle.name)
            .putString("controls_style_v2", c.controlsStyle.name)
            .putFloat("blur_radius", c.blurRadius)
            .putFloat("refraction_height", c.refractionHeight)
            .putFloat("refraction_amount", c.refractionAmount)
            .putFloat("tint_opacity", c.tintOpacity)
            .putBoolean("glass_glow", c.glassGlow)
            .putBoolean("edge_highlight", c.edgeHighlight)
            .putBoolean("chromatic_aberration", c.chromaticAberration)
            .putBoolean("depth_effect", c.depthEffect)
            .putBoolean("vibrancy", c.vibrancy)
            .putBoolean("shadow", c.shadow)
            .putBoolean("liquid_selection", c.liquidSelection)
            .putBoolean("drag_to_switch", c.dragToSwitch)
            .putBoolean("accent_icons", c.accentIcons)
            .putBoolean("low_battery_solid", c.lowBatterySolid)
            .apply()
    }

    companion object {
        @Volatile
        private var instance: LiquidGlassSettingsRepository? = null

        fun getInstance(context: Context): LiquidGlassSettingsRepository =
            instance ?: synchronized(this) {
                instance ?: LiquidGlassSettingsRepository(context).also { instance = it }
            }
    }
}
