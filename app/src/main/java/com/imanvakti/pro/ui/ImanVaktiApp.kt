package com.imanvakti.pro.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.imanvakti.pro.alarm.PrayerAlarmReceiver
import com.imanvakti.pro.alarm.PrayerAlarmScheduler
import com.imanvakti.pro.data.*
import com.imanvakti.pro.service.AdhanForegroundService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Composable
fun ImanVaktiApp(onRequestPermissions: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { PrayerPreferences(context) }
    val scope = rememberCoroutineScope()

    var darkTheme by remember { mutableStateOf(prefs.darkTheme) }
    var activeTab by remember { mutableStateOf(0) }
    var days by remember { mutableStateOf<List<DayPrayerSchedule>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var audioErrorMsg by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isEzanPlaying by remember { mutableStateOf(false) }
    var nowZdt by remember { mutableStateOf(ZonedDateTime.now(ZoneId.of("Europe/Istanbul"))) }

    var selectedEzan by remember { mutableStateOf(prefs.selectedEzan) }
    var customAudioName by remember { mutableStateOf(prefs.customAudioName) }
    var volume by remember { mutableStateOf(prefs.volume) }
    var cityName by remember { mutableStateOf(prefs.cityName) }
    var districtName by remember { mutableStateOf(prefs.districtName) }
    var alertsVersion by remember { mutableStateOf(0) }

    val bg = if (darkTheme) Color(0xFF060A17) else Color(0xFFF8FAFC)
    val surface = if (darkTheme) Color(0xFF0C1326) else Color.White
    val textPrimary = if (darkTheme) Color(0xFFF4EFE6) else Color(0xFF0F172A)
    val textSecondary = if (darkTheme) Color(0xFFA9B4C9) else Color(0xFF475569)
    val gold = Color(0xFFD4AF37)

    // Native Android System File Picker (SAF) for MP3 & WAV
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        CustomAudioManager.copyToPermanentStorage(context, uri)
            .onSuccess { (_, displayName) ->
                customAudioName = displayName
                selectedEzan = EzanVoice.CUSTOM
                audioErrorMsg = null
                statusText = "\"$displayName\" kalıcı depolamaya kopyalandı ve ezan seçildi."
                if (days.isNotEmpty()) {
                    PrayerAlarmScheduler.scheduleFromDays(context, days)
                }
            }
            .onFailure { err ->
                audioErrorMsg = err.message ?: "Seçilen ses dosyası kaydedilemedi."
            }
    }

    // Listen to AdhanForegroundService live status & error broadcasts
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action == AdhanForegroundService.ACTION_EZAN_STATUS) {
                    isEzanPlaying = intent.getBooleanExtra(AdhanForegroundService.EXTRA_IS_PLAYING, false)
                    val err = intent.getStringExtra(AdhanForegroundService.EXTRA_ERROR_MSG)
                    if (!err.isNullOrBlank()) {
                        audioErrorMsg = err
                    }
                }
            }
        }
        val filter = IntentFilter(AdhanForegroundService.ACTION_EZAN_STATUS)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            context.unregisterReceiver(receiver)
        }
    }

    fun startEzan(label: String = "Önizleme") {
        if (selectedEzan == EzanVoice.CUSTOM && !prefs.hasValidCustomAudio()) {
            audioErrorMsg = "Seçilen özel ezan dosyası bulunamadı. Lütfen Ayarlar'dan MP3 veya WAV dosyası seçin."
            return
        }
        audioErrorMsg = null
        val intent = Intent(context, AdhanForegroundService::class.java).apply {
            putExtra(AdhanForegroundService.EXTRA_PRAYER_LABEL, label)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopEzan() {
        val stop = Intent(context, AdhanForegroundService::class.java).apply {
            action = AdhanForegroundService.ACTION_STOP_EZAN
        }
        context.startService(stop)
        isEzanPlaying = false
    }

    fun loadDiyanetData() {
        loading = true
        errorMsg = null
        scope.launch {
            val res = DiyanetApiService.getPrayerTimes(prefs.districtId)
            res.onSuccess { list ->
                days = list
                prefs.saveCachedDays(prefs.districtId, list)
                val count = PrayerAlarmScheduler.scheduleFromDays(context, list)
                statusText = "Diyanet vakitleri güncellendi · $count alarm planlandı"
                loading = false
            }.onFailure { err ->
                val cached = prefs.loadCachedDays(prefs.districtId)
                if (cached.isNotEmpty()) {
                    days = cached
                    errorMsg = "Diyanet sunucusuna ulaşılamadı; önbellek gösteriliyor."
                } else {
                    errorMsg = err.message ?: "Diyanet namaz vakti verisi alınamadı."
                }
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (selectedEzan == EzanVoice.CUSTOM && !prefs.hasValidCustomAudio()) {
            audioErrorMsg = "Özel ezan dosyası bulunamadı. Ayarlar'dan MP3 veya WAV dosyası seçiniz."
        }
        loadDiyanetData()
        var lastDateShort = nowZdt.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        while (true) {
            nowZdt = ZonedDateTime.now(ZoneId.of("Europe/Istanbul"))
            val curDateShort = nowZdt.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
            if (curDateShort != lastDateShort) {
                lastDateShort = curDateShort
                loadDiyanetData()
            }
            delay(1000)
        }
    }

    val todayShort = nowZdt.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    val todaySchedule = days.find { it.dateShort == todayShort }
    val showDec2DiffBanner =
        todaySchedule != null &&
        todaySchedule.dateShort == "02.12.2026" &&
        prefs.districtId == "9146" &&
        todaySchedule.ogle != "12:35"

    Scaffold(
        containerColor = bg,
        bottomBar = {
            NavigationBar(containerColor = surface) {
                NavigationBarItem(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    icon = { Icon(Icons.Default.Schedule, contentDescription = null) },
                    label = { Text("Vakitler") }
                )
                NavigationBarItem(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                    label = { Text("Takvim") }
                )
                NavigationBarItem(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Ayarlar") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            if (errorMsg != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF451A03)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(errorMsg!!, color = Color(0xFFFDE68A), fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { loadDiyanetData() }) {
                            Text("Tekrar Dene", color = gold)
                        }
                    }
                }
            }

            if (audioErrorMsg != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF7F1D1D)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(audioErrorMsg!!, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { audioErrorMsg = null }) {
                            Text("Kapat", color = Color(0xFFFDE68A))
                        }
                    }
                }
            }

            if (showDec2DiffBanner && todaySchedule != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF451A03)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "2 Aralık 2026 Referans Farkı (Adana / Seyhan)",
                            color = gold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Öğle: Diyanet API ${todaySchedule.ogle} · Referans 12:35 (+2 dk fark; Diyanet +5 dk temkin nedeniyle 12:33 döndürmektedir, veri değiştirilmedi).",
                            color = Color(0xFFFDE68A),
                            fontSize = 11.sp
                        )
                    }
                }
            }

            when (activeTab) {
                0 -> {
                    // ANA SAYFA
                    Card(
                        colors = CardDefaults.cardColors(containerColor = surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, gold.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text("$cityName / $districtName · Diyanet (UTC+03:00)", color = gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                nowZdt.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                                color = textPrimary,
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${todaySchedule?.gregorianLong ?: "-"} · ${todaySchedule?.hijriLong ?: "-"}",
                                color = textSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { startEzan("Önizleme") },
                            colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = Color(0xFF060A17))
                        ) {
                            Text("Ezanı Dinle", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { stopEzan() },
                            enabled = isEzanPlaying,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White)
                        ) {
                            Text("Ezanı Durdur", fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    if (loading && todaySchedule == null) {
                        CircularProgressIndicator(color = gold)
                    } else if (todaySchedule != null) {
                        val currentVersion = alertsVersion
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PrayerKey.entries) { key ->
                                @Suppress("UNUSED_VARIABLE")
                                val v = currentVersion
                                val cfg = prefs.getAlertConfig(key)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(surface, RoundedCornerShape(14.dp))
                                        .border(1.dp, textSecondary.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(key.labelTr, color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${if (cfg.preNotificationEnabled) "${cfg.preMinutes} dk önce" else "Ön bildirim kapalı"} · ${if (cfg.adhanEnabled) "Ezan açık" else "Ezan kapalı"}",
                                            color = textSecondary,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Text(todaySchedule.timeFor(key), color = gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // TAKVİM
                    Text("Aylık Diyanet Takvimi", color = textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(days) { d ->
                            Card(colors = CardDefaults.cardColors(containerColor = surface)) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("${d.gregorianLong} · ${d.hijriLong}", color = gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "İmsak ${d.imsak} | Güneş ${d.gunes} | Öğle ${d.ogle} | İkindi ${d.ikindi} | Akşam ${d.aksam} | Yatsı ${d.yatsi}",
                                        color = textPrimary,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // AYARLAR
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            Text("Ayarlar, MP3/WAV Ezan ve Arka Plan", color = textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            if (statusText != null) {
                                Text(statusText!!, color = gold, fontSize = 12.sp)
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().background(surface, RoundedCornerShape(14.dp)).padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Karanlık Tema", color = textPrimary)
                                Switch(
                                    checked = darkTheme,
                                    onCheckedChange = {
                                        darkTheme = it
                                        prefs.darkTheme = it
                                    }
                                )
                            }
                        }

                        item {
                            Text("Ezan Sesi Seçimi (MP3 / WAV)", color = textPrimary, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = {
                                    audioPickerLauncher.launch(
                                        arrayOf("audio/mpeg", "audio/wav", "audio/x-wav", "audio/wave", "audio/*")
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = Color(0xFF060A17))
                            ) {
                                Text("Cihazdan MP3 / WAV Seç", fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { startEzan("Test") }, modifier = Modifier.weight(1f)) {
                                    Text("Ezanı Dinle", color = textPrimary)
                                }
                                OutlinedButton(
                                    onClick = { stopEzan() },
                                    enabled = isEzanPlaying,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Ezanı Durdur", color = Color(0xFFEF4444))
                                }
                            }
                            if (customAudioName != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Kalıcı Depoda Kayıtlı: $customAudioName",
                                    color = gold,
                                    fontSize = 12.sp
                                )
                            }
                            EzanVoice.entries.forEach { voice ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedEzan = voice
                                            prefs.selectedEzan = voice
                                            if (voice == EzanVoice.CUSTOM && !prefs.hasValidCustomAudio()) {
                                                audioErrorMsg = "Özel ses dosyası bulunamadı. Cihazdan MP3 veya WAV seçiniz."
                                            } else {
                                                audioErrorMsg = null
                                            }
                                        }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selectedEzan == voice, onClick = {
                                        selectedEzan = voice
                                        prefs.selectedEzan = voice
                                    })
                                    Text(
                                        if (voice == EzanVoice.CUSTOM && customAudioName != null) {
                                            "${voice.labelTr} ($customAudioName)"
                                        } else {
                                            voice.labelTr
                                        },
                                        color = textPrimary
                                    )
                                }
                            }
                            Text("Ses Seviyesi: ${(volume * 100).toInt()}%", color = textSecondary, fontSize = 12.sp)
                            Slider(value = volume, onValueChange = {
                                volume = it
                                prefs.volume = it
                            })
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Vakitlere Ezan Sesini Bağla", color = textPrimary, fontWeight = FontWeight.SemiBold)
                                TextButton(onClick = {
                                    PrayerKey.entries.forEach { key ->
                                        val cur = prefs.getAlertConfig(key)
                                        prefs.setAlertConfig(key, cur.copy(adhanEnabled = true))
                                    }
                                    alertsVersion++
                                    if (days.isNotEmpty()) {
                                        PrayerAlarmScheduler.scheduleFromDays(context, days)
                                    }
                                    statusText = "Seçili ezan sesi tüm namaz vakitlerine bağlandı."
                                }) {
                                    Text("Tüm Vakitlere Bağla", color = gold)
                                }
                            }
                        }

                        items(PrayerKey.entries) { key ->
                            @Suppress("UNUSED_VARIABLE")
                            val v = alertsVersion
                            val cfg = prefs.getAlertConfig(key)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(surface, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(key.labelTr, color = textPrimary, fontWeight = FontWeight.Medium)
                                    Text("${cfg.preMinutes} dk önce bildirim", color = textSecondary, fontSize = 11.sp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (cfg.adhanEnabled) "Ezan Açık" else "Ezan Kapalı", color = if (cfg.adhanEnabled) gold else textSecondary, fontSize = 12.sp)
                                    Switch(
                                        checked = cfg.adhanEnabled,
                                        onCheckedChange = { enabled ->
                                            prefs.setAlertConfig(key, cfg.copy(adhanEnabled = enabled))
                                            alertsVersion++
                                            if (days.isNotEmpty()) {
                                                PrayerAlarmScheduler.scheduleFromDays(context, days)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onRequestPermissions) {
                                    Text("Bildirim & Alarm İzni")
                                }
                                OutlinedButton(onClick = {
                                    val testIntent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                                        putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_LABEL, "Öğle")
                                        putExtra(PrayerAlarmReceiver.EXTRA_IS_PRE_ALERT, true)
                                        putExtra(PrayerAlarmReceiver.EXTRA_PRE_MINUTES, 45)
                                        putExtra(PrayerAlarmReceiver.EXTRA_DEDUP_ID, "test_${System.currentTimeMillis()}")
                                    }
                                    context.sendBroadcast(testIntent)
                                }) {
                                    Text("Test Bildirimi", color = textPrimary)
                                }
                            }
                        }

                        item {
                            OutlinedButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                        val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        context.startActivity(i)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Pil Optimizasyonunu Kapat (Arka Plan İçin)", color = gold)
                            }
                        }
                    }
                }
            }
        }
    }
}
