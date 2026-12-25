package com.prismplay.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One launcher icon colour: same emblem, different background and ring. */
data class AppIconChoice(
    val id: String,
    val label: String,
    val backgroundStart: Color,
    val backgroundEnd: Color,
    val accent: Color
) {
    /** Matches the activity-alias names in AndroidManifest.xml. */
    val aliasClass: String get() = "com.prismplay.icon.Icon" + id.replaceFirstChar { it.uppercase() }
}

/**
 * Switches the launcher icon by enabling one activity-alias and disabling the rest.
 * Launchers may take a few seconds to redraw the new icon.
 */
object AppIconManager {
    val choices = listOf(
        AppIconChoice("default", "Blue", Color(0xFF0B1E3F), Color(0xFF123A70), Color(0xFF5AA9FF)),
        AppIconChoice("purple", "Purple", Color(0xFF231B40), Color(0xFF3B2E66), Color(0xFF9D8FE8)),
        AppIconChoice("teal", "Teal", Color(0xFF06292B), Color(0xFF0D4A4C), Color(0xFF4FD8C9)),
        AppIconChoice("green", "Green", Color(0xFF0D2A16), Color(0xFF1A4A28), Color(0xFF6EDC8C)),
        AppIconChoice("orange", "Orange", Color(0xFF3D200A), Color(0xFF6A3A12), Color(0xFFFFB054)),
        AppIconChoice("red", "Red", Color(0xFF3A0F17), Color(0xFF64202D), Color(0xFFFF6B81)),
        AppIconChoice("pink", "Pink", Color(0xFF3A0F2E), Color(0xFF652050), Color(0xFFFF7AC8)),
        AppIconChoice("graphite", "Graphite", Color(0xFF1C1C1E), Color(0xFF3A3A3C), Color(0xFFC7C7CC))
    )

    suspend fun current(context: Context): String = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        choices.firstOrNull { choice ->
            val state = pm.getComponentEnabledSetting(ComponentName(context.packageName, choice.aliasClass))
            if (choice.id == "default") {
                state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT || state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            }
        }?.id ?: "default"
    }

    suspend fun apply(context: Context, id: String) = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val target = choices.firstOrNull { it.id == id } ?: return@withContext
        // Enable the new icon before hiding the old one, so the app never vanishes from the launcher.
        pm.setComponentEnabledSetting(
            ComponentName(context.packageName, target.aliasClass),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        choices.filter { it.id != id }.forEach { other ->
            pm.setComponentEnabledSetting(
                ComponentName(context.packageName, other.aliasClass),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }

    /**
     * After an update an alias the user picked may no longer exist, which would leave the app
     * with no launcher icon. If no current choice is enabled, the default comes back.
     */
    fun ensureLauncherIcon(context: Context) {
        val pm = context.packageManager
        val anyEnabled = choices.any { choice ->
            val state = pm.getComponentEnabledSetting(ComponentName(context.packageName, choice.aliasClass))
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (choice.id == "default" && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        }
        if (!anyEnabled) {
            pm.setComponentEnabledSetting(
                ComponentName(context.packageName, choices.first().aliasClass),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}

/** Runs once after every app update, before the user needs the launcher icon. */
class IconRepairReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: android.content.Intent) {
        if (intent.action != android.content.Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        Thread {
            try {
                AppIconManager.ensureLauncherIcon(context)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
