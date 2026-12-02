package com.imanvakti.pro.data

enum class PrayerKey(val labelTr: String, val index: Int) {
    IMSAK("İmsak", 0),
    GUNES("Güneş", 1),
    OGLE("Öğle", 2),
    IKINDI("İkindi", 3),
    AKSAM("Akşam", 4),
    YATSI("Yatsı", 5)
}

enum class EzanVoice(val labelTr: String, val rawName: String) {
    TURKIYE("Türkiye / İstanbul Üslubu", "ezan_turkiye"),
    MEKKE("Mekke — Mescid-i Haram", "ezan_mekke"),
    MEDINE("Medine — Mescid-i Nebevî", "ezan_medine"),
    SABAH("Sabah Ezanı (Fecr)", "ezan_sabah"),
    AFASY("Mişari Raşid el-Afasi", "ezan_afasy"),
    CUSTOM("Cihazdan Seçilen MP3 / WAV", "custom_ezan")
}

data class PrayerAlertConfig(
    val preNotificationEnabled: Boolean = true,
    val preMinutes: Int = 45,
    val adhanEnabled: Boolean = true
)

data class DayPrayerSchedule(
    val dateShort: String, // DD.MM.YYYY
    val gregorianLong: String,
    val hijriLong: String,
    val imsak: String,
    val gunes: String,
    val ogle: String,
    val ikindi: String,
    val aksam: String,
    val yatsi: String
) {
    fun timeFor(key: PrayerKey): String = when (key) {
        PrayerKey.IMSAK -> imsak
        PrayerKey.GUNES -> gunes
        PrayerKey.OGLE -> ogle
        PrayerKey.IKINDI -> ikindi
        PrayerKey.AKSAM -> aksam
        PrayerKey.YATSI -> yatsi
    }
}

data class CityItem(val id: String, val name: String)
data class DistrictItem(val id: String, val name: String)
