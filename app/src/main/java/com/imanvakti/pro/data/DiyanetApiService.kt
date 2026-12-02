package com.imanvakti.pro.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

object DiyanetApiService {
    private const val BASE_URL = "https://ezanvakti.emushaf.net"

    private suspend fun fetchJsonArray(urlStr: String): JSONArray = withContext(Dispatchers.IO) {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            throw IllegalStateException("Diyanet sunucusu HTTP $code hatası döndürdü.")
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        JSONArray(body)
    }

    suspend fun getTurkishCities(): Result<List<CityItem>> = runCatching {
        val arr = fetchJsonArray("$BASE_URL/sehirler/2")
        val list = mutableListOf<CityItem>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(CityItem(o.getString("SehirID"), o.getString("SehirAdi")))
        }
        list
    }

    suspend fun getDistricts(cityId: String): Result<List<DistrictItem>> = runCatching {
        val arr = fetchJsonArray("$BASE_URL/ilceler/$cityId")
        val list = mutableListOf<DistrictItem>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(DistrictItem(o.getString("IlceID"), o.getString("IlceAdi")))
        }
        list
    }

    private val STRICT_24H = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$")

    private fun validateHHMM(raw: String, field: String): String {
        val hhmm = raw.trim().take(5)
        if (!STRICT_24H.matches(hhmm)) {
            throw IllegalStateException("Geçersiz 24 saat vakit değeri ($field): $raw")
        }
        return hhmm
    }

    suspend fun getPrayerTimes(districtId: String): Result<List<DayPrayerSchedule>> = runCatching {
        val arr = fetchJsonArray("$BASE_URL/vakitler/$districtId")
        if (arr.length() == 0) {
            throw IllegalStateException("Diyanet servisinden boş vakit listesi döndü.")
        }
        val list = mutableListOf<DayPrayerSchedule>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val gmtOffset = o.optInt("GreenwichOrtalamaZamani", 3)
            if (gmtOffset != 3) {
                throw IllegalStateException("Diyanet API saat dilimi hatası: Beklenen GMT+3, gelen GMT+$gmtOffset")
            }
            val iso = o.optString("MiladiTarihUzunIso8601", "")
            if (iso.isNotEmpty() && !iso.endsWith("+03:00")) {
                throw IllegalStateException("Diyanet API tarih saat dilimi +03:00 değil: $iso")
            }
            list.add(
                DayPrayerSchedule(
                    dateShort = o.getString("MiladiTarihKisa"),
                    gregorianLong = o.getString("MiladiTarihUzun"),
                    hijriLong = o.getString("HicriTarihUzun"),
                    imsak = validateHHMM(o.getString("Imsak"), "İmsak"),
                    gunes = validateHHMM(o.getString("Gunes"), "Güneş"),
                    ogle = validateHHMM(o.getString("Ogle"), "Öğle"),
                    ikindi = validateHHMM(o.getString("Ikindi"), "İkindi"),
                    aksam = validateHHMM(o.getString("Aksam"), "Akşam"),
                    yatsi = validateHHMM(o.getString("Yatsi"), "Yatsı")
                )
            )
        }
        list
    }
}
