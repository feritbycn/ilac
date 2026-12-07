package com.ilactakip.app

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri

data class BuiltInSound(val res: String, val label: String)

/** Uygulamayla gelen alarm sesleri + telefonun sesleri. Ayar değeri: null (varsayılan), "raw:ad" veya bir Uri. */
object Sounds {
    val builtIn = listOf(
        BuiltInSound("snd_bell", "Yumuşak çan"),
        BuiltInSound("snd_chime", "Kristal zil"),
        BuiltInSound("snd_melody", "Melodi"),
        BuiltInSound("snd_alarm_clock", "Klasik çalar saat"),
        BuiltInSound("snd_digital", "Dijital bip"),
        BuiltInSound("snd_siren", "Acil alarm"),
    )

    fun uriFor(c: Context, key: String?): Uri? {
        if (key == null) return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        if (key.startsWith("raw:")) {
            return Uri.parse("android.resource://${c.packageName}/raw/${key.removePrefix("raw:")}")
        }
        return Uri.parse(key)
    }

    fun label(c: Context, key: String?): String {
        if (key == null) return "Varsayılan alarm (telefon)"
        if (key.startsWith("raw:")) {
            return builtIn.firstOrNull { "raw:${it.res}" == key }?.label ?: "Alarm sesi"
        }
        return try {
            RingtoneManager.getRingtone(c, Uri.parse(key))?.getTitle(c) ?: "Telefondan seçilen ses"
        } catch (e: Exception) {
            "Telefondan seçilen ses"
        }
    }

    private var preview: MediaPlayer? = null

    fun stopPreview() {
        try { preview?.stop() } catch (e: Exception) {}
        try { preview?.release() } catch (e: Exception) {}
        preview = null
    }

    fun preview(c: Context, key: String?) {
        stopPreview()
        try {
            preview = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(c, uriFor(c, key)!!)
                isLooping = false
                prepare()
                start()
                setOnCompletionListener { stopPreview() }
            }
        } catch (e: Exception) {
            stopPreview()
        }
    }
}
