package com.prismplay.player.service

import android.R
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.MediaStore
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.util.Log
import android.util.Size
import androidx.core.app.NotificationCompat
import com.prismplay.MainActivity
import com.prismplay.player.engine.MPVPlayerEngine
import `is`.xyz.mpv.MPVLib
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MediaPlaybackService : Service() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)
    private var mediaSession: MediaSessionCompat? = null
    private var currentThumbnail: Bitmap? = null
    private lateinit var audioManager: AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private var resumeAfterFocusGain = false

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (resumeAfterFocusGain) MPVPlayerEngine.activeInstance?.play()
                resumeAfterFocusGain = false
            }
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                val engine = MPVPlayerEngine.activeInstance
                resumeAfterFocusGain = engine?.isPlaying?.value == true && change != AudioManager.AUDIOFOCUS_LOSS
                engine?.pause()
            }
        }
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                MPVPlayerEngine.activeInstance?.pause()
            }
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_TOGGLE_PLAYBACK -> {
                    MPVPlayerEngine.activeInstance?.togglePlayback()
                }
                ACTION_STOP -> {
                    MPVPlayerEngine.activeInstance?.pause()
                    stopSelf()
                }
                ACTION_PREV -> {
                    val broadcastIntent = Intent("com.prismplay.PIP_PREV").apply {
                        setPackage(packageName)
                    }
                    sendBroadcast(broadcastIntent)
                }
                ACTION_NEXT -> {
                    val broadcastIntent = Intent("com.prismplay.PIP_NEXT").apply {
                        setPackage(packageName)
                    }
                    sendBroadcast(broadcastIntent)
                }
                ACTION_REWIND -> {
                    val active = MPVPlayerEngine.activeInstance
                    if (active != null) {
                        val current = active.currentPosition.value
                        active.seekTo((current - 10000L).coerceAtLeast(0L), precise = false)
                    }
                }
                ACTION_FORWARD -> {
                    val active = MPVPlayerEngine.activeInstance
                    if (active != null) {
                        val current = active.currentPosition.value
                        val dur = active.duration.value
                        active.seekTo((current + 10000L).coerceAtMost(dur), precise = false)
                    }
                }
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "media_playback_channel"
        const val NOTIFICATION_ID = 8888

        const val ACTION_TOGGLE_PLAYBACK = "com.prismplay.ACTION_TOGGLE_PLAYBACK"
        const val ACTION_STOP = "com.prismplay.ACTION_STOP"
        const val ACTION_PREV = "com.prismplay.ACTION_PREV"
        const val ACTION_NEXT = "com.prismplay.ACTION_NEXT"
        const val ACTION_REWIND = "com.prismplay.ACTION_REWIND"
        const val ACTION_FORWARD = "com.prismplay.ACTION_FORWARD"

        const val EXTRA_VIDEO_TITLE = "extra_video_title"
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("MediaPlaybackService", "Service created")
        createNotificationChannel()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        mediaSession = MediaSessionCompat(this, "PrismPlayMediaSession").apply {
            isActive = true
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    requestAudioFocus()
                    MPVPlayerEngine.activeInstance?.play()
                }
                override fun onPause() {
                    MPVPlayerEngine.activeInstance?.pause()
                }
                override fun onSkipToNext() {
                    val broadcastIntent = Intent("com.prismplay.PIP_NEXT").apply {
                        setPackage(packageName)
                    }
                    sendBroadcast(broadcastIntent)
                }
                override fun onSkipToPrevious() {
                    val broadcastIntent = Intent("com.prismplay.PIP_PREV").apply {
                        setPackage(packageName)
                    }
                    sendBroadcast(broadcastIntent)
                }
                override fun onSeekTo(pos: Long) {
                    MPVPlayerEngine.activeInstance?.seekTo(pos, precise = false)
                }
            })
        }

        val filter = IntentFilter().apply {
            addAction(ACTION_TOGGLE_PLAYBACK)
            addAction(ACTION_STOP)
            addAction(ACTION_PREV)
            addAction(ACTION_NEXT)
            addAction(ACTION_REWIND)
            addAction(ACTION_FORWARD)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
        val noisyFilter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(noisyReceiver, noisyFilter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(noisyReceiver, noisyFilter)
        }

        // Observe playing and playback state of activeInstance to update notification on title/track change
        serviceScope.launch {
            val engine = MPVPlayerEngine.activeInstance
            if (engine != null) {
                combine(engine.isPlaying, engine.playbackState) { isPlaying, state ->
                    isPlaying to state
                }.collect {
                    updateNotification()
                }
            }
        }
    }

    /**
     * Decodes cover art at most ~[maxSize] px. Full-size covers (e.g. 3000x3000 = 36 MB) exceed the
     * binder limit when passed to MediaSession / the notification and crash with TransactionTooLargeException.
     */
    private fun decodeArtwork(bytes: ByteArray, maxSize: Int = 512): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxSize && bounds.outHeight / (sample * 2) >= maxSize) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.let { scaleToMax(it, maxSize) }
    }

    private fun scaleToMax(bitmap: Bitmap, maxSize: Int = 512): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxSize) return bitmap
        val ratio = maxSize.toFloat() / largest
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private var videoTitle: String = "Video Playback"

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        requestAudioFocus()
        val title = intent?.getStringExtra(EXTRA_VIDEO_TITLE)
        val uri = intent?.data

        currentThumbnail = null

        var resolvedTitle: String? = title
        if (resolvedTitle.isNullOrBlank() || resolvedTitle.all { it.isDigit() } || resolvedTitle.startsWith("content://")) {
            resolvedTitle = uri?.let { getDisplayNameFromUri(this, it) }
        }

        if (resolvedTitle.isNullOrBlank() || resolvedTitle.startsWith("content://")) {
            resolvedTitle = "Video Playback"
        }

        // Strip extension if present
        val dot = resolvedTitle.lastIndexOf('.')
        if (dot > 0 && dot < resolvedTitle.length - 1) {
            resolvedTitle = resolvedTitle.substring(0, dot)
        }

        videoTitle = resolvedTitle

        // Disable video track in MPV to avoid hardware decoder crashes in background
        MPVPlayerEngine.activeInstance?.setVideoTrackEnabled(false)

        updateNotification()

        if (uri != null) {
            serviceScope.launch {
                try {
                    val bitmap = withContext(Dispatchers.IO) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                            uri.scheme == "content"
                        ) {
                            try {
                                this@MediaPlaybackService.contentResolver
                                    .loadThumbnail(uri, Size(512, 512), null)
                            } catch (_: Exception) {
                                null
                            } ?: runCatching {
                                val retriever = MediaMetadataRetriever()
                                try {
                                    retriever.setDataSource(this@MediaPlaybackService, uri)
                                    retriever.embeddedPicture?.let { decodeArtwork(it) }
                                } finally { retriever.release() }
                            }.getOrNull()
                        } else {
                            val retriever = MediaMetadataRetriever()
                            try {
                                retriever.setDataSource(this@MediaPlaybackService, uri)
                                val dur = retriever
                                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                    ?.toLongOrNull() ?: 0L
                                val seekUs = if (dur > 0) dur * 200L else 0L // 20% of duration
                                retriever.getFrameAtTime(
                                    seekUs,
                                    MediaMetadataRetriever.OPTION_PREVIOUS_SYNC
                                )
                            } catch (_: Exception) {
                                null
                            } finally {
                                try {
                                    retriever.release()
                                } catch (_: Exception) {
                                }
                            }
                        }
                    }
                    if (bitmap != null) {
                        // A raw video frame can be 4K; keep it small enough for the binder.
                        currentThumbnail = withContext(Dispatchers.Default) { scaleToMax(bitmap) }
                        updateNotification()
                    }
                } catch (e: Exception) {
                    Log.e("MediaPlaybackService", "Error loading thumbnail for notification", e)
                }
            }
        }

        return START_NOT_STICKY
    }

    /** Background video keeps playing through the service, so it must hold audio focus like any media app. */
    private fun requestAudioFocus() {
        if (!::audioManager.isInitialized) return
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build())
                .setOnAudioFocusChangeListener(audioFocusChangeListener)
                .setWillPauseWhenDucked(true)
                .build()
            audioFocusRequest = request
            audioManager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(audioFocusChangeListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
        if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            MPVPlayerEngine.activeInstance?.pause()
        }
    }

    private fun updateNotification() {
        val activeEngine = MPVPlayerEngine.activeInstance
        val isPlaying = activeEngine?.isPlaying?.value ?: false

        // Dynamically get the currently playing file title from MPVLib
        var dynamicTitle = MPVLib.getPropertyString("media-title")
        if (dynamicTitle.isNullOrEmpty() || dynamicTitle.all { it.isDigit() } || dynamicTitle.startsWith("content://")) {
            dynamicTitle = videoTitle
        } else {
            // Strip extension
            val dot = dynamicTitle.lastIndexOf('.')
            if (dot > 0) {
                dynamicTitle = dynamicTitle.substring(0, dot)
            }
        }

        // Update MediaSessionCompat metadata
        val metadataBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, dynamicTitle)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, "PrismPlay")
        currentThumbnail?.let {
            metadataBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ART, it)
        }
        mediaSession?.setMetadata(metadataBuilder.build())

        // Update PlaybackStateCompat
        val stateBuilder = PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY or
                PlaybackStateCompat.ACTION_PAUSE or
                PlaybackStateCompat.ACTION_PLAY_PAUSE or
                PlaybackStateCompat.ACTION_STOP or
                PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                PlaybackStateCompat.ACTION_SEEK_TO
            )
            .setState(
                if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                activeEngine?.currentPosition?.value ?: 0L,
                // Speed 0 while paused, otherwise the lock-screen seek bar keeps moving.
                if (isPlaying) 1.0f else 0f
            )
        mediaSession?.setPlaybackState(stateBuilder.build())

        val playPauseIcon = if (isPlaying) {
            R.drawable.ic_media_pause
        } else {
            R.drawable.ic_media_play
        }
        val playPauseText = if (isPlaying) "Pause" else "Play"

        val prevIntent = Intent(ACTION_PREV).apply { setPackage(packageName) }
        val rewindIntent = Intent(ACTION_REWIND).apply { setPackage(packageName) }
        val toggleIntent = Intent(ACTION_TOGGLE_PLAYBACK).apply { setPackage(packageName) }
        val forwardIntent = Intent(ACTION_FORWARD).apply { setPackage(packageName) }
        val nextIntent = Intent(ACTION_NEXT).apply { setPackage(packageName) }
        val stopIntent = Intent(ACTION_STOP).apply { setPackage(packageName) }

        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val prevPendingIntent = PendingIntent.getBroadcast(this, 10, prevIntent, pendingFlags)
        val rewindPendingIntent = PendingIntent.getBroadcast(this, 11, rewindIntent, pendingFlags)
        val togglePendingIntent = PendingIntent.getBroadcast(this, 12, toggleIntent, pendingFlags)
        val forwardPendingIntent = PendingIntent.getBroadcast(this, 13, forwardIntent, pendingFlags)
        val nextPendingIntent = PendingIntent.getBroadcast(this, 14, nextIntent, pendingFlags)
        val stopPendingIntent = PendingIntent.getBroadcast(this, 15, stopIntent, pendingFlags)

        val notificationIntent = Intent(this, MainActivity::class.java)
        val contentPendingIntent = PendingIntent.getActivity(this, 0, notificationIntent, pendingFlags)

        val notificationBuilder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(dynamicTitle)
            .setContentText(if (isPlaying) "Playing in background" else "Paused")
            .setSmallIcon(R.drawable.ic_media_play)
            .setLargeIcon(currentThumbnail)
            .setContentIntent(contentPendingIntent)
            .setDeleteIntent(stopPendingIntent) // Stop service when swiped away
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(R.drawable.ic_media_previous, "Previous", prevPendingIntent)
            .addAction(R.drawable.ic_media_rew, "Rewind", rewindPendingIntent)
            .addAction(playPauseIcon, playPauseText, togglePendingIntent)
            .addAction(R.drawable.ic_media_ff, "Fast Forward", forwardPendingIntent)
            .addAction(R.drawable.ic_media_next, "Next", nextPendingIntent)
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(mediaSession?.sessionToken)
                    .setShowActionsInCompactView(0, 2, 4) // Show Prev, Play/Pause, Next
            )
            .setOngoing(isPlaying)

        val notification = notificationBuilder.build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d("MediaPlaybackService", "Service destroyed")

        mediaSession?.apply {
            isActive = false
            release()
        }
        mediaSession = null

        if (::audioManager.isInitialized) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) audioFocusRequest?.let(audioManager::abandonAudioFocusRequest)
            else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(audioFocusChangeListener)
            }
        }

        // Background video playback disables the video track; restore it when the service ends.
        MPVPlayerEngine.activeInstance?.setVideoTrackEnabled(true)
        try {
            unregisterReceiver(receiver)
        } catch (e: Exception) {
            Log.e("MediaPlaybackService", "Error unregistering receiver", e)
        }
        runCatching { unregisterReceiver(noisyReceiver) }
        serviceJob.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Media Playback Channel",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background video playback controls"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(serviceChannel)
        }
    }

    private fun getDisplayNameFromUri(context: Context, uri: Uri): String? {
        if (uri.scheme == "content") {
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                    null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val colIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                        if (colIdx >= 0) {
                            val displayName = cursor.getString(colIdx)
                            if (!displayName.isNullOrBlank()) {
                                return displayName
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("MediaPlaybackService", "Error querying display name from ContentResolver", e)
            }
        }
        val lastSegment = uri.lastPathSegment
        if (lastSegment != null && !lastSegment.all { it.isDigit() }) {
            return lastSegment
        }
        return null
    }
}
