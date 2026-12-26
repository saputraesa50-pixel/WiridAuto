package com.esa.wiridauto

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class WiridAudioService : Service() {

    private var mediaPlayer: MediaPlayer? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val uriString = intent?.getStringExtra(EXTRA_AUDIO_URI)
        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification(!uriString.isNullOrBlank()))

        if (uriString.isNullOrBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        mediaPlayer?.release()
        mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            try {
                setDataSource(applicationContext, Uri.parse(uriString))
                prepare()
                setOnCompletionListener { stopSelf() }
                start()
            } catch (_: Exception) {
                stopSelf()
            }
        }

        return START_NOT_STICKY
    }

    private fun buildNotification(hasAudio: Boolean): Notification {
        val stopIntent = Intent(this, WiridAudioService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = if (hasAudio) "Sedang memutar audio wirid..." else "Belum ada file audio dipilih"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("WiridAuto")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pemutar Wirid",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "wirid_channel"
        const val NOTIF_ID = 101
        const val EXTRA_AUDIO_URI = "extra_audio_uri"
        const val ACTION_STOP = "com.esa.wiridauto.ACTION_STOP"
    }
}
