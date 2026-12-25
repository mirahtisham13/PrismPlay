package com.prismplay.ui.common

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Routes the phone's volume buttons to the player while a video is on screen, so the player's
 * own volume bar is shown instead of the system volume panel.
 */
object PlayerVolumeKeys {
    /** True while the player's gesture layer is on screen and ready to handle the keys. */
    @Volatile
    var active: Boolean = false

    private val _presses = MutableSharedFlow<Int>(extraBufferCapacity = 16)

    /** +1 for volume up, -1 for volume down. */
    val presses: SharedFlow<Int> = _presses.asSharedFlow()

    fun press(direction: Int): Boolean = _presses.tryEmit(direction)
}
