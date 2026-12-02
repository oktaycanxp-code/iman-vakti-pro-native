package com.imanvakti.pro.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.imanvakti.pro.MainActivity
import com.imanvakti.pro.data.EzanVoice
import com.imanvakti.pro.data.PrayerPreferences
import java.io.File

class AdhanForegroundService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_EZAN) {
            stopEzanPlayback()
            broadcastStatus(playing = false, error = null)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val prayerLabel = intent?.getStringExtra(EXTRA_PRAYER_LABEL) ?: "Namaz"
        val prefs = PrayerPreferences(this)
        val ezanVoice = prefs.selectedEzan
        val volume = prefs.volume

        ensureChannel()
        val notification = buildOngoingNotification(prayerLabel)
        startForeground(NOTIFICATION_ID, notification)

        acquireWakeLock()
        startEzanPlayback(prefs, ezanVoice, volume, prayerLabel)

        return START_NOT_STICKY
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ImanVaktiPro:EzanWakeLock").apply {
            acquire(10 * 60 * 1000L)
        }
    }

    private fun startEzanPlayback(
        prefs: PrayerPreferences,
        voice: EzanVoice,
        volume: Float,
        prayerLabel: String
    ) {
        stopEzanPlayback()

        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )

                if (voice == EzanVoice.CUSTOM) {
                    val customPath = prefs.customAudioPath
                    val customFile = customPath?.let { File(it) }
                    if (customFile == null || !customFile.exists() || customFile.length() == 0L) {
                        val msg =
                            "Seçilen özel ezan dosyası bulunamadı. Lütfen Ayarlar bölümünden MP3 veya WAV dosyası seçin."
                        notifyError(msg)
                        broadcastStatus(playing = false, error = msg)
                        release()
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        return
                    }
                    setDataSource(customFile.absolutePath)
                } else {
                    val resId = resources.getIdentifier(voice.rawName, "raw", packageName)
                    if (resId == 0) {
                        val msg = "Ezan ses dosyası bulunamadı (${voice.rawName})."
                        notifyError(msg)
                        broadcastStatus(playing = false, error = msg)
                        release()
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        return
                    }
                    val afd = resources.openRawResourceFd(resId)
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                }

                setVolume(volume, volume)
                setOnCompletionListener {
                    broadcastStatus(playing = false, error = null)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                setOnErrorListener { _, _, _ ->
                    val msg = "$prayerLabel ezanı çalınırken ses dosyası hatası oluştu."
                    notifyError(msg)
                    broadcastStatus(playing = false, error = msg)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
            broadcastStatus(playing = true, error = null)
        } catch (e: Exception) {
            val msg = "Ezan başlatılamadı: ${e.message ?: "Ses dosyası okunamadı"}"
            notifyError(msg)
            broadcastStatus(playing = false, error = msg)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun stopEzanPlayback() {
        mediaPlayer?.let {
            if (it.isPlaying) it.stop()
            it.release()
        }
        mediaPlayer = null
        wakeLock?.let {
            if (it.isHeld) it.release()
        }
        wakeLock = null
    }

    private fun broadcastStatus(playing: Boolean, error: String?) {
        val b = Intent(ACTION_EZAN_STATUS).apply {
            setPackage(packageName)
            putExtra(EXTRA_IS_PLAYING, playing)
            putExtra(EXTRA_ERROR_MSG, error)
        }
        sendBroadcast(b)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Ezan Okunuşu (Arka Plan)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Vakit girdiğinde tam ezan okunurken gösterilen kontrol bildirimi"
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildOngoingNotification(prayerLabel: String) = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
        .setContentTitle("$prayerLabel Ezanı Okunuyor")
        .setContentText("$prayerLabel ezanı vakti girdi.")
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setOngoing(true)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .addAction(
            android.R.drawable.ic_media_pause,
            "Ezanı Durdur",
            PendingIntent.getService(
                this,
                1,
                Intent(this, AdhanForegroundService::class.java).apply { action = ACTION_STOP_EZAN },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    private fun notifyError(msg: String) {
        val manager = getSystemService(NotificationManager::class.java)
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("Ezan Ses Hatası")
            .setContentText(msg)
            .setStyle(NotificationCompat.BigTextStyle().bigText(msg))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(NOTIFICATION_ID + 1, n)
    }

    override fun onDestroy() {
        stopEzanPlayback()
        broadcastStatus(playing = false, error = null)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "iman_vakti_ezan_fg"
        const val NOTIFICATION_ID = 4001
        const val ACTION_STOP_EZAN = "com.imanvakti.pro.ACTION_STOP_EZAN"
        const val ACTION_EZAN_STATUS = "com.imanvakti.pro.ACTION_EZAN_STATUS"
        const val EXTRA_PRAYER_LABEL = "extra_prayer_label"
        const val EXTRA_IS_PLAYING = "extra_is_playing"
        const val EXTRA_ERROR_MSG = "extra_error_msg"
    }
}
