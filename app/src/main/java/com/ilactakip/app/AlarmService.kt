package com.ilactakip.app

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Alarm sesini ve titreşimini kendisi çalar. Bildirim izni kapalı olsa bile ses çalar.
 * "Diğer uygulamaların üzerinde göster" izni varsa alarm ekranını doğrudan açar.
 */
class AlarmService : Service() {

    companion object {
        private const val ACT_START = "com.ilactakip.app.ALARM_START"
        private const val AUTO_STOP_MS = 5 * 60 * 1000L
        private val active = mutableSetOf<Int>()

        @Volatile
        private var instance: AlarmService? = null

        fun start(c: Context, id: Int): Boolean = try {
            ContextCompat.startForegroundService(
                c,
                Intent(c, AlarmService::class.java).setAction(ACT_START).putExtra(EXTRA_ID, id)
            )
            true
        } catch (e: Exception) {
            false
        }

        fun release(id: Int) {
            instance?.releaseId(id)
        }

        fun silence() {
            instance?.stopSound()
        }

        fun isActive(id: Int): Boolean = synchronized(active) { id in active }
    }

    private var player: MediaPlayer? = null
    private var enhancer: LoudnessEnhancer? = null
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())
    private val autoStop = Runnable { stopSound() }

    /** Ön plan bildirimi hangi ilaca ait. Servisin tek ön plan bildirimi olabilir; diğerleri normal bildirimdir. */
    private var foregroundId = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onDestroy() {
        stopSound()
        synchronized(active) { active.clear() }
        instance = null
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getIntExtra(EXTRA_ID, -1) ?: -1
        val m = if (id == 0) Medicine(0, "Test alarmı", "", 4) else Store.get(this, id)

        if (m == null || m.finished || (id != 0 && !m.alarmOn)) {
            // startForegroundService sonrası startForeground çağrılmak zorunda.
            Notifier.ensureChannels(this)
            val n: Notification = NotificationCompat.Builder(this, Notifier.CH_SILENT)
                .setSmallIcon(R.drawable.ic_pill)
                .setContentTitle("İlaç Takip")
                .build()
            startForegroundCompat(999_999, n)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        synchronized(active) { active.add(m.id) }
        try {
            // Aynı anda başka ilaç da çalıyorsa onun bildirimi ön planda kalır, yenisi yanına eklenir.
            // (Ön plan kimliği değişirse Android önceki ilacın bildirimini siler.)
            val owner = if (foregroundId != m.id) waiting(foregroundId) else null
            if (owner != null) {
                startForegroundCompat(Notifier.nid(owner.id), Notifier.build(this, owner, withSound = false))
                getSystemService(NotificationManager::class.java)
                    .notify(Notifier.nid(m.id), Notifier.build(this, m, withSound = false))
            } else {
                startForegroundCompat(Notifier.nid(m.id), Notifier.build(this, m, withSound = false))
                foregroundId = m.id
            }
        } catch (e: Exception) {
            // Servis ön plana alınamazsa bildirim kanalının sesiyle haber ver.
            synchronized(active) { active.remove(m.id) }
            Notifier.show(this, m)
            stopSelf()
            return START_NOT_STICKY
        }
        startSound(m)

        if (Settings.canDrawOverlays(this)) {
            try {
                startActivity(
                    Intent(this, AlarmActivity::class.java)
                        .putExtra(EXTRA_ID, m.id)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
            } catch (e: Exception) {
                // tam ekran bildirimi yedek olarak devrede
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(id: Int, n: Notification) {
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, id, n, type)
    }

    /** İlaç bu serviste çalıyor ve hâlâ cevap bekliyorsa kaydını döndürür. */
    private fun waiting(id: Int): Medicine? {
        if (!isActive(id)) return null
        if (id == 0) return Medicine(0, "Test alarmı", "", 4)
        return Store.get(this, id)?.takeIf { it.pendingSince > 0 && !it.finished }
    }

    fun releaseId(id: Int) {
        val rest = synchronized(active) {
            active.remove(id)
            active.toList()
        }
        val next = rest.firstNotNullOfOrNull { waiting(it) }
        if (next == null) {
            stopSound()
            foregroundId = -1
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else if (foregroundId == id) {
            // Ön plan bildirimi kapanan ilaca aitti; bekleyen diğer ilaca devret.
            foregroundId = next.id
            startForegroundCompat(Notifier.nid(next.id), Notifier.build(this, next, withSound = false))
        }
    }

    private fun makePlayer(uri: Uri?): MediaPlayer? {
        if (uri == null) return null
        return try {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@AlarmService, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun startSound(m: Medicine) {
        stopSound()
        // Telefon sessiz/titreşimdeyken de duyulsun: alarm kanalı ses seviyesini ayarla.
        try {
            val am = getSystemService(AudioManager::class.java)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val target = (max * Prefs.volume(this) / 100).coerceIn(1, max)
            am.setStreamVolume(AudioManager.STREAM_ALARM, target, 0)
        } catch (e: Exception) {
        }
        player = makePlayer(Sounds.uriFor(this, Prefs.soundKey(this)))
            ?: makePlayer(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
            ?: makePlayer(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))

        // Ekstra güçlendirme + cevap verilmedikçe her tekrarda daha yüksek (uyuyup kalma durumu için).
        try {
            val rings = if (m.pendingSince > 0) ((System.currentTimeMillis() - m.pendingSince) / Prefs.nagMs(this)).toInt() else 0
            val gain = (Prefs.boost(this) * 15 + rings.coerceAtMost(4) * 300).coerceAtMost(2400)
            val sid = player?.audioSessionId
            if (sid != null && gain > 0) {
                enhancer = LoudnessEnhancer(sid).apply {
                    setTargetGain(gain)
                    enabled = true
                }
            }
        } catch (e: Exception) {
        }

        if (Prefs.vibrate(this)) {
            vibrator = getSystemService(Vibrator::class.java)
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 400, 700, 400), 0))
        }
        // Çok uzun çalmasın; cevap verilmezse tekrar alarmı zaten gelecek.
        handler.postDelayed(autoStop, AUTO_STOP_MS)
    }

    fun stopSound() {
        handler.removeCallbacks(autoStop)
        try {
            player?.stop()
        } catch (e: Exception) {
        }
        try {
            player?.release()
        } catch (e: Exception) {
        }
        player = null
        try {
            enhancer?.release()
        } catch (e: Exception) {
        }
        enhancer = null
        try {
            vibrator?.cancel()
        } catch (e: Exception) {
        }
        vibrator = null
    }
}
