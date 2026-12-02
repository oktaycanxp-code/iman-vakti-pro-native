package com.imanvakti.pro.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.imanvakti.pro.MainActivity
import com.imanvakti.pro.service.AdhanForegroundService

class PrayerAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prayerLabel = intent.getStringExtra(EXTRA_PRAYER_LABEL) ?: "Namaz"
        val isPreAlert = intent.getBooleanExtra(EXTRA_IS_PRE_ALERT, false)
        val preMinutes = intent.getIntExtra(EXTRA_PRE_MINUTES, 45)
        val playAdhan = intent.getBooleanExtra(EXTRA_PLAY_ADHAN, false)
        val dedupId = intent.getStringExtra(EXTRA_DEDUP_ID) ?: ""

        // Strict deduplication so the same notification is never shown twice
        val dedupPrefs = context.getSharedPreferences("iman_vakti_dedup", Context.MODE_PRIVATE)
        if (dedupId.isNotEmpty() && dedupPrefs.getBoolean(dedupId, false)) {
            return
        }
        if (dedupId.isNotEmpty()) {
            dedupPrefs.edit().putBoolean(dedupId, true).apply()
        }

        val title = if (isPreAlert) "$prayerLabel Vakti Yaklaşıyor" else "$prayerLabel Vakti"
        val body = if (isPreAlert) {
            "$prayerLabel namazına $preMinutes dakika kaldı."
        } else {
            if (prayerLabel == "Güneş") {
                "Güneş doğdu. İmsak vakti sona erdi."
            } else {
                "$prayerLabel ezanı vakti girdi."
            }
        }

        showNotification(context, title, body, dedupId.hashCode())

        if (!isPreAlert && playAdhan) {
            val serviceIntent = Intent(context, AdhanForegroundService::class.java).apply {
                putExtra(AdhanForegroundService.EXTRA_PRAYER_LABEL, prayerLabel)
            }
            ContextCompat.startForegroundService(context, serviceIntent)
        }
    }

    private fun showNotification(context: Context, title: String, body: String, notifId: Int) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Namaz Vakti Bildirimleri",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "45 dakika öncesi ve ezan vakti bildirimleri"
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }

        val openApp = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()

        manager.notify(notifId, notification)
    }

    companion object {
        const val CHANNEL_ID = "iman_vakti_alerts"
        const val EXTRA_PRAYER_KEY = "extra_prayer_key"
        const val EXTRA_PRAYER_LABEL = "extra_prayer_label"
        const val EXTRA_IS_PRE_ALERT = "extra_is_pre_alert"
        const val EXTRA_PRE_MINUTES = "extra_pre_minutes"
        const val EXTRA_PLAY_ADHAN = "extra_play_adhan"
        const val EXTRA_DEDUP_ID = "extra_dedup_id"
    }
}
