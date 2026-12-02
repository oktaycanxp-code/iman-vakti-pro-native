package com.imanvakti.pro.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.imanvakti.pro.data.DiyanetApiService
import com.imanvakti.pro.data.PrayerPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootAndTimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action in listOf(
                Intent.ACTION_BOOT_COMPLETED,
                "android.intent.action.QUICKBOOT_POWERON",
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_DATE_CHANGED
            )
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val prefs = PrayerPreferences(context)
                    val districtId = prefs.districtId
                    val fresh = DiyanetApiService.getPrayerTimes(districtId).getOrNull()
                    val daysToSchedule = if (!fresh.isNullOrEmpty()) {
                        prefs.saveCachedDays(districtId, fresh)
                        fresh
                    } else {
                        prefs.loadCachedDays(districtId)
                    }
                    if (daysToSchedule.isNotEmpty()) {
                        PrayerAlarmScheduler.scheduleFromDays(context, daysToSchedule)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
