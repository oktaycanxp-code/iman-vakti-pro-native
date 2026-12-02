package com.imanvakti.pro.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PrayerPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("iman_vakti_prefs", Context.MODE_PRIVATE)

    var cityName: String
        get() = prefs.getString("city_name", "ADANA") ?: "ADANA"
        set(value) = prefs.edit().putString("city_name", value).apply()

    var districtName: String
        get() = prefs.getString("district_name", "SEYHAN (Reşatbey)") ?: "SEYHAN (Reşatbey)"
        set(value) = prefs.edit().putString("district_name", value).apply()

    var districtId: String
        get() = prefs.getString("district_id", "9146") ?: "9146"
        set(value) = prefs.edit().putString("district_id", value).apply()

    var selectedEzan: EzanVoice
        get() {
            val name = prefs.getString("selected_ezan", EzanVoice.TURKIYE.name)
            return EzanVoice.entries.find { it.name == name } ?: EzanVoice.TURKIYE
        }
        set(value) = prefs.edit().putString("selected_ezan", value.name).apply()

    var customAudioPath: String?
        get() = prefs.getString("custom_audio_path", null)
        set(value) = prefs.edit().putString("custom_audio_path", value).apply()

    var customAudioName: String?
        get() = prefs.getString("custom_audio_name", null)
        set(value) = prefs.edit().putString("custom_audio_name", value).apply()

    fun hasValidCustomAudio(): Boolean {
        val path = customAudioPath ?: return false
        val f = java.io.File(path)
        return f.exists() && f.isFile && f.length() > 0L
    }

    var volume: Float
        get() = prefs.getFloat("ezan_volume", 0.9f)
        set(value) = prefs.edit().putFloat("ezan_volume", value.coerceIn(0f, 1f)).apply()

    var darkTheme: Boolean
        get() = prefs.getBoolean("dark_theme", true)
        set(value) = prefs.edit().putBoolean("dark_theme", value).apply()

    var tasbihCount: Int
        get() = prefs.getInt("tasbih_count", 0)
        set(value) = prefs.edit().putInt("tasbih_count", value).apply()

    var tasbihTarget: Int
        get() = prefs.getInt("tasbih_target", 33)
        set(value) = prefs.edit().putInt("tasbih_target", value).apply()

    fun getAlertConfig(key: PrayerKey): PrayerAlertConfig {
        val defaultAdhan = key != PrayerKey.GUNES
        return PrayerAlertConfig(
            preNotificationEnabled = prefs.getBoolean("pre_en_${key.name}", true),
            preMinutes = prefs.getInt("pre_min_${key.name}", 45),
            adhanEnabled = prefs.getBoolean("adhan_en_${key.name}", defaultAdhan)
        )
    }

    fun setAlertConfig(key: PrayerKey, cfg: PrayerAlertConfig) {
        prefs.edit()
            .putBoolean("pre_en_${key.name}", cfg.preNotificationEnabled)
            .putInt("pre_min_${key.name}", cfg.preMinutes)
            .putBoolean("adhan_en_${key.name}", cfg.adhanEnabled)
            .apply()
    }

    fun saveCachedDays(districtId: String, days: List<DayPrayerSchedule>) {
        val arr = JSONArray()
        days.forEach { d ->
            arr.put(
                JSONObject().apply {
                    put("dateShort", d.dateShort)
                    put("gregorianLong", d.gregorianLong)
                    put("hijriLong", d.hijriLong)
                    put("imsak", d.imsak)
                    put("gunes", d.gunes)
                    put("ogle", d.ogle)
                    put("ikindi", d.ikindi)
                    put("aksam", d.aksam)
                    put("yatsi", d.yatsi)
                }
            )
        }
        prefs.edit()
            .putString("cached_days_$districtId", arr.toString())
            .apply()
    }

    fun loadCachedDays(districtId: String): List<DayPrayerSchedule> {
        val raw = prefs.getString("cached_days_$districtId", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<DayPrayerSchedule>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    DayPrayerSchedule(
                        dateShort = o.getString("dateShort"),
                        gregorianLong = o.getString("gregorianLong"),
                        hijriLong = o.getString("hijriLong"),
                        imsak = o.getString("imsak"),
                        gunes = o.getString("gunes"),
                        ogle = o.getString("ogle"),
                        ikindi = o.getString("ikindi"),
                        aksam = o.getString("aksam"),
                        yatsi = o.getString("yatsi")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }
}
