package com.imanvakti.pro.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.imanvakti.pro.data.DayPrayerSchedule
import com.imanvakti.pro.data.PrayerKey
import com.imanvakti.pro.data.PrayerPreferences
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

object PrayerAlarmScheduler {

    private val ISTANBUL_ZONE = ZoneId.of("Europe/Istanbul")
    private val DATE_FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    fun scheduleFromDays(context: Context, days: List<DayPrayerSchedule>): Int {
        val prefs = PrayerPreferences(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val todayIstanbul = LocalDate.now(ISTANBUL_ZONE)
        var scheduledCount = 0

        // Schedule today and upcoming days in the Diyanet list (up to 10 days ahead)
        days.filter { day ->
            val d = runCatching { LocalDate.parse(day.dateShort, DATE_FMT) }.getOrNull()
            d != null && !d.isBefore(todayIstanbul)
        }.take(10).forEach { day ->
            val localDate = runCatching { LocalDate.parse(day.dateShort, DATE_FMT) }.getOrNull()
                ?: return@forEach

            PrayerKey.entries.forEach { key ->
                val cfg = prefs.getAlertConfig(key)
                val timeParts = day.timeFor(key).split(":")
                if (timeParts.size != 2) return@forEach
                val hour = timeParts[0].toIntOrNull() ?: return@forEach
                val minute = timeParts[1].toIntOrNull() ?: return@forEach

                val exactZdt = ZonedDateTime.of(
                    localDate,
                    LocalTime.of(hour, minute),
                    ISTANBUL_ZONE
                )
                val exactMillis = exactZdt.toInstant().toEpochMilli()

                // 1. Pre-prayer alert (e.g. 45 minutes before)
                if (cfg.preNotificationEnabled && cfg.preMinutes > 0) {
                    val preMillis = exactMillis - cfg.preMinutes * 60_000L
                    if (preMillis > nowMillis) {
                        val reqCode = buildRequestCode(localDate, key, isPre = true)
                        scheduleSingle(
                            context = context,
                            alarmManager = alarmManager,
                            requestCode = reqCode,
                            triggerMillis = preMillis,
                            prayerKey = key,
                            isPreAlert = true,
                            preMinutes = cfg.preMinutes,
                            playAdhan = false,
                            dateShort = day.dateShort
                        )
                        scheduledCount++
                    }
                }

                // 2. Exact prayer time notification + Full Adhan playback
                if (exactMillis > nowMillis) {
                    val reqCode = buildRequestCode(localDate, key, isPre = false)
                    scheduleSingle(
                        context = context,
                        alarmManager = alarmManager,
                        requestCode = reqCode,
                        triggerMillis = exactMillis,
                        prayerKey = key,
                        isPreAlert = false,
                        preMinutes = 0,
                        playAdhan = cfg.adhanEnabled,
                        dateShort = day.dateShort
                    )
                    scheduledCount++
                }
            }
        }
        return scheduledCount
    }

    private fun buildRequestCode(date: LocalDate, key: PrayerKey, isPre: Boolean): Int {
        return (date.dayOfYear * 100) + (key.index * 2) + (if (isPre) 0 else 1)
    }

    private fun scheduleSingle(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        triggerMillis: Long,
        prayerKey: PrayerKey,
        isPreAlert: Boolean,
        preMinutes: Int,
        playAdhan: Boolean,
        dateShort: String
    ) {
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_KEY, prayerKey.name)
            putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_LABEL, prayerKey.labelTr)
            putExtra(PrayerAlarmReceiver.EXTRA_IS_PRE_ALERT, isPreAlert)
            putExtra(PrayerAlarmReceiver.EXTRA_PRE_MINUTES, preMinutes)
            putExtra(PrayerAlarmReceiver.EXTRA_PLAY_ADHAN, playAdhan)
            putExtra(PrayerAlarmReceiver.EXTRA_DEDUP_ID, "${dateShort}_${prayerKey.name}_${if (isPreAlert) "pre$preMinutes" else "exact"}")
        }

        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            val info = AlarmManager.AlarmClockInfo(triggerMillis, pending)
            alarmManager.setAlarmClock(info, pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pending)
        }
    }
}
