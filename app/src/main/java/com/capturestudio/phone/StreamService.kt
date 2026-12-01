package com.capturestudio.phone

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.pedro.common.ConnectChecker
import com.pedro.encoder.input.sources.audio.InternalAudioSource
import com.pedro.encoder.input.sources.audio.MicrophoneSource
import com.pedro.encoder.input.sources.audio.MixAudioSource
import com.pedro.encoder.input.sources.video.NoVideoSource
import com.pedro.encoder.input.sources.video.ScreenSource
import com.pedro.library.generic.GenericStream

enum class AudioChoice { MIX, INTERNAL, MIC }

/**
 * Runs the screen capture + encoder + sender in the background, so the stream keeps going
 * while the game is in front. Pattern follows the RootEncoder "screen" example.
 */
class StreamService : Service(), ConnectChecker {

    companion object {
        private const val CHANNEL_ID = "CaptureStudioStream"
        var INSTANCE: StreamService? = null
    }

    var onState: ((String) -> Unit)? = null
    private lateinit var stream: GenericStream
    private var projection: MediaProjection? = null
    private val projectionManager by lazy { getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager }
    private var prepared = false

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Streaming", NotificationManager.IMPORTANCE_LOW))
        }
        stream = GenericStream(baseContext, this, NoVideoSource(), MicrophoneSource()).apply {
            // MediaProjection only produces frames when the screen changes; force a steady rate.
            getGlInterface().setForceRender(true, 30)
        }
        val portrait = resources.displayMetrics.heightPixels > resources.displayMetrics.widthPixels
        prepared = try {
            stream.prepareVideo(1280, 720, 4_000_000, rotation = if (portrait) 90 else 0) &&
                stream.prepareAudio(48000, true, 128_000, echoCanceler = true, noiseSuppressor = true)
        } catch (_: IllegalArgumentException) {
            false
        }
        if (prepared) INSTANCE = this
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    fun isPrepared() = prepared
    fun isStreaming() = stream.isStreaming
    fun captureIntent(): Intent = projectionManager.createScreenCaptureIntent()

    /** Called with the result of the system "start recording / casting" dialog. */
    fun begin(resultCode: Int, data: Intent, audio: AudioChoice, url: String) {
        goForeground()
        if (stream.isStreaming) stream.stopStream()
        projection?.stop()
        val mp = projectionManager.getMediaProjection(resultCode, data)
            ?: throw IllegalStateException("Screen sharing was not allowed")
        projection = mp
        // Android requires a callback to be registered before capture starts (API 34+).
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { onState?.invoke("Screen sharing was stopped.") }
        }, null)
        stream.changeVideoSource(ScreenSource(applicationContext, mp))
        when (audio) {
            AudioChoice.MIC -> stream.changeAudioSource(MicrophoneSource())
            AudioChoice.INTERNAL -> stream.changeAudioSource(InternalAudioSource(mp))
            AudioChoice.MIX -> stream.changeAudioSource(MixAudioSource(mp))
        }
        stream.startStream(url)
    }

    fun end() {
        if (stream.isStreaming) stream.stopStream()
        projection?.stop()
        projection = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun goForeground() {
        val n: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("CaptureStudio is sharing your screen")
            .setOngoing(true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 30)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
        ServiceCompat.startForeground(this, 1, n, type)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (stream.isStreaming) stream.stopStream()
        stream.release()
        projection?.stop()
        INSTANCE = null
    }

    // ---- ConnectChecker (connection status)
    override fun onConnectionStarted(url: String) { onState?.invoke("Connecting to $url …") }
    override fun onConnectionSuccess() { onState?.invoke("● LIVE - the PC is receiving it.") }
    override fun onNewBitrate(bitrate: Long) {}
    override fun onConnectionFailed(reason: String) {
        onState?.invoke("Could not connect: $reason\nIs CaptureStudio on the PC set to GO LIVE, on the same Wi-Fi, and is the address right?")
    }
    override fun onDisconnect() { onState?.invoke("Disconnected.") }
    override fun onAuthError() { onState?.invoke("Authentication error.") }
    override fun onAuthSuccess() {}
}
