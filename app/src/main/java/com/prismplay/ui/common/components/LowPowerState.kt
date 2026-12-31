package com.prismplay.ui.common.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Battery level at or below which PrismPlay saves power. */
const val LOW_BATTERY_PERCENT = 20

/**
 * True while the phone should save power: battery at or below [LOW_BATTERY_PERCENT]% and not
 * charging, or the system Battery Saver is on. Updates live as the battery changes.
 */
@Composable
fun rememberLowPowerActive(): Boolean {
    val context = LocalContext.current.applicationContext
    val powerManager = remember(context) { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
    var lowBattery by remember { mutableStateOf(false) }
    var powerSave by remember { mutableStateOf(powerManager.isPowerSaveMode) }

    DisposableEffect(context) {
        fun readBattery(intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            if (level >= 0 && scale > 0) {
                lowBattery = !charging && level * 100 / scale <= LOW_BATTERY_PERCENT
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_BATTERY_CHANGED -> readBattery(intent)
                    PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> powerSave = powerManager.isPowerSaveMode
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        // ACTION_BATTERY_CHANGED is sticky, so registering also returns the current state.
        readBattery(context.registerReceiver(receiver, filter))
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return lowBattery || powerSave
}
