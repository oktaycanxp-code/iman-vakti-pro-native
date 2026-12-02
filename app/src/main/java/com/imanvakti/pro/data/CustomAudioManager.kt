package com.imanvakti.pro.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream

object CustomAudioManager {

    private val ALLOWED_MIMES = setOf(
        "audio/mpeg",
        "audio/mp3",
        "audio/wav",
        "audio/x-wav",
        "audio/wave",
        "audio/vnd.wave"
    )

    fun copyToPermanentStorage(context: Context, uri: Uri): Result<Pair<String, String>> = runCatching {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)?.lowercase() ?: ""
        val displayName = queryDisplayName(context, uri) ?: "ozel_ezan.mp3"
        val lowerName = displayName.lowercase()

        val ext = when {
            lowerName.endsWith(".wav") || mime.contains("wav") -> "wav"
            lowerName.endsWith(".mp3") || mime == "audio/mpeg" || mime == "audio/mp3" -> "mp3"
            else -> throw IllegalArgumentException(
                "Desteklenmeyen dosya formatı ($displayName). Lütfen MP3 veya WAV dosyası seçin."
            )
        }

        if (mime.isNotEmpty() && !ALLOWED_MIMES.contains(mime) && !lowerName.endsWith(".mp3") && !lowerName.endsWith(".wav")) {
            throw IllegalArgumentException(
                "Geçersiz ses formatı ($mime). Lütfen MP3 veya WAV dosyası seçin."
            )
        }

        val audioDir = File(context.filesDir, "ezan_audio").apply {
            if (!exists()) mkdirs()
        }
        // Remove previous custom audio files in internal storage
        audioDir.listFiles()?.forEach { it.delete() }

        val destFile = File(audioDir, "custom_ezan.$ext")
        val input = resolver.openInputStream(uri)
            ?: throw IllegalStateException("Seçilen dosya okunamadı. Lütfen başka bir dosya seçin.")

        input.use { stream ->
            FileOutputStream(destFile).use { out ->
                stream.copyTo(out)
                out.flush()
            }
        }

        if (!destFile.exists() || destFile.length() == 0L) {
            destFile.delete()
            throw IllegalStateException("Dosya kopyalandı ancak içeriği boş görünüyor.")
        }

        val prefs = PrayerPreferences(context)
        prefs.customAudioPath = destFile.absolutePath
        prefs.customAudioName = displayName
        prefs.selectedEzan = EzanVoice.CUSTOM

        destFile.absolutePath to displayName
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
    }
}
