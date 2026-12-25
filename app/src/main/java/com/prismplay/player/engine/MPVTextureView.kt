package com.prismplay.player.engine

import android.content.Context
import android.graphics.SurfaceTexture
import android.util.Log
import android.view.Surface
import android.view.TextureView
import `is`.xyz.mpv.MPVLib

/**
 * TextureView twin of [MPVSurfaceView]. Video drawn here is part of the normal view tree,
 * so Compose can record it and liquid glass controls can refract the real picture.
 * It shares the active surface and lock with [MPVSurfaceView], so only one is attached at a time.
 */
class MPVTextureView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {

    var onSurfaceCreatedListener: (() -> Unit)? = null
    var onSurfaceDestroyedListener: (() -> Unit)? = null

    private var surface: Surface? = null

    init {
        surfaceTextureListener = this
        isOpaque = true
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        Log.d(TAG, "Texture available ${width}x$height - attaching native surface to MPVLib")
        val newSurface = Surface(texture)
        surface = newSurface
        synchronized(MPVSurfaceView) {
            try {
                MPVSurfaceView.setActiveSurface(newSurface)
                MPVLib.attachSurface(newSurface)
                MPVLib.setOptionString("force-window", "yes")
                MPVLib.setPropertyString("vo", "gpu")
                MPVLib.setPropertyString("android-surface-size", "${width}x$height")
                onSurfaceCreatedListener?.invoke()
            } catch (e: Exception) {
                Log.e(TAG, "Error attaching surface to MPVLib", e)
            }
        }
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {
        synchronized(MPVSurfaceView) {
            try {
                MPVLib.setPropertyString("android-surface-size", "${width}x$height")
            } catch (e: Exception) {
                Log.e(TAG, "Error setting surface size", e)
            }
        }
    }

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        Log.d(TAG, "Texture destroyed - detaching native surface from MPVLib")
        val oldSurface = surface
        surface = null
        synchronized(MPVSurfaceView) {
            try {
                if (oldSurface != null && MPVSurfaceView.getActiveSurface() === oldSurface) {
                    MPVSurfaceView.setActiveSurface(null)
                    // Must stay synchronous: the texture is released as soon as this returns.
                    MPVLib.setPropertyString("vo", "null")
                    MPVLib.setOptionString("force-window", "no")
                    MPVLib.detachSurface()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error in onSurfaceTextureDestroyed", e)
            }
        }
        oldSurface?.release()
        onSurfaceDestroyedListener?.invoke()
        return true
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    private companion object {
        const val TAG = "MPVTextureView"
    }
}
