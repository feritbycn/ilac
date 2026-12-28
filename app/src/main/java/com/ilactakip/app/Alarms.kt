package com.ilactakip.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat

const val EXTRA_ID = "med_id"
const val ACTION_GIVEN = "com.ilactakip.app.GIVEN"

object Scheduler {
    fun canExact(c: Context): Boolean = Build.VERSION.SDK_INT < 31 ||
        c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /** Kesin izin bulunmazsa mevcut hatırlatmaları tamamen kaybetmemek için yaklaşık alarm.
     * Kullanıcı arayüzü yeni katalog planlarında kesin izni şart koşar. */
    private fun alarmIntent(c: Context, id: Int): PendingIntent =
        PendingIntent.getBroadcast(
            c,
            id,
            Intent(c, AlarmReceiver::class.java).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun schedule(c: Context, id: Int, at: Long) {
        val am = c.getSystemService(AlarmManager::class.java)
        val show = PendingIntent.getActivity(
            c, 0, Intent(c, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val intent = alarmIntent(c, id)
        if (canExact(c)) {
            try { am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), intent); return }
            catch (_: SecurityException) { }
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
    }

    fun cancel(c: Context, id: Int) {
        c.getSystemService(AlarmManager::class.java).cancel(alarmIntent(c, id))
    }
}

object Notifier {
    /** startForeground/notify için kimlik 0 olamaz; ilaç kimliğine sabit ekle. */
    fun nid(id: Int) = id + 1000

    const val CH_SILENT = "med_alarm_silent_v3"
    const val CH_SOUND = "med_alarm_sound_v3"

    fun ensureChannels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH_SILENT) == null) {
            // Sesi AlarmService kendisi çalar; kanal sessiz.
            val ch = NotificationChannel(CH_SILENT, "İlaç alarmı", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "İlaç saati geldiğinde tam ekran alarm"
                setSound(null, null)
                enableVibration(false)
                setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(ch)
        }
        if (nm.getNotificationChannel(CH_SOUND) == null) {
            // Servis başlatılamazsa yedek: sesi bildirim kanalı çalar.
            val ch = NotificationChannel(CH_SOUND, "İlaç alarmı (yedek)", NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                setBypassDnd(true)
                vibrationPattern = longArrayOf(0, 700, 300, 700, 300, 700)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun build(c: Context, m: Medicine, withSound: Boolean): Notification {
        ensureChannels(c)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val given = PendingIntent.getBroadcast(
            c, m.id * 10 + 1,
            Intent(c, ActionReceiver::class.java).setAction(ACTION_GIVEN).putExtra(EXTRA_ID, m.id),
            flags
        )
        // "İlaç bitti" doğrudan işlem yapmaz; önce onay penceresi açar (yanlışlıkla basılmasın diye).
        val finish = PendingIntent.getActivity(
            c, m.id * 10 + 2,
            Intent(c, ConfirmFinishActivity::class.java)
                .putExtra(EXTRA_ID, m.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            flags
        )
        val alarmScreen = PendingIntent.getActivity(
            c, m.id * 10 + 4,
            Intent(c, AlarmActivity::class.java)
                .putExtra(EXTRA_ID, m.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            flags
        )

        val who = if (m.child.isBlank()) "" else "${m.child} için "
        val text = "${who}${m.name} saati geldi. Verdin mi?"

        val n = NotificationCompat.Builder(c, if (withSound) CH_SOUND else CH_SILENT)
            .setSmallIcon(R.drawable.ic_pill)
            .setContentTitle("💊 ${m.name}")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(alarmScreen)
            .setFullScreenIntent(alarmScreen, true)
            .addAction(0, "İlacı verdim ✓", given)
            .addAction(0, "İlaç bitti", finish)
            .build()
        if (withSound) n.flags = n.flags or Notification.FLAG_INSISTENT
        return n
    }

    /** Yedek yol: servis başlatılamadıysa bildirimle (kanal sesiyle) haber ver. */
    fun show(c: Context, m: Medicine) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.cancel(nid(m.id))
        nm.notify(nid(m.id), build(c, m, withSound = true))
    }

    fun cancel(c: Context, id: Int) {
        c.getSystemService(NotificationManager::class.java).cancel(nid(id))
        AlarmService.release(id)
    }
}

object Actions {
    /** İlaç verildi: bildirimi kapat, [aralık] saat sonrasına yeni alarm kur. */
    fun given(c: Context, id: Int) {
        if (id == 0) { Notifier.cancel(c, 0); return } // test alarmı
        givenAll(c, listOf(id))
    }

    /**
     * Birden fazla ilaç aynı anda verildi: her biri ayrı ayrı geçmişe yazılır ve
     * sonraki alarmı kurulur. Önce tüm kayıtlar, sonra bildirimler kapatılır.
     */
    fun givenAll(c: Context, ids: List<Int>) {
        val now = System.currentTimeMillis()
        val saved = ids.filter { id ->
            val m = Store.get(c, id)
            if (m == null || m.finished) return@filter false
            val next = nextDoseAt(m, now)
            Store.update(c, id) {
                it.copy(lastGivenAt = now, nextAt = next, alarmOn = true, pendingSince = 0L)
            }
            History.log(c, id, "given", now)
            Scheduler.schedule(c, id, next)
            true
        }
        saved.forEach { Notifier.cancel(c, it) }
    }

    /** Hastalık/ilaç bitti: alarmı kalıcı olarak iptal et. */
    fun finish(c: Context, id: Int) {
        if (id == 0) { Notifier.cancel(c, 0); return }
        Scheduler.cancel(c, id)
        val now = System.currentTimeMillis()
        Store.update(c, id) {
            it.copy(finished = true, alarmOn = false, nextAt = 0L, pendingSince = 0L, finishedAt = now)
        }
        History.log(c, id, "finished", now)
        Notifier.cancel(c, id)
    }

    /** [fixed]: alarm geç cevaplansa bile hep [at] ile aynı saatte çalsın (yalnızca tam gün aralıklarında). */
    fun setAlarm(c: Context, id: Int, at: Long, fixed: Boolean) {
        val prior = Store.get(c, id) ?: return
        if (prior.finished) return
        val minute = if (fixed && canFixTime(prior.intervalHours)) minuteOfDay(at) else -1
        Scheduler.schedule(c, id, at)
        try {
            Store.update(c, id) { it.copy(alarmOn = true, nextAt = at, pendingSince = 0L, fixedMinute = minute) }
        } catch (e: Exception) {
            Scheduler.cancel(c, id)
            throw e
        }
        Notifier.cancel(c, id)
    }

    /**
     * Kurulu alarmın saatini sabitler veya serbest bırakır; bekleyen alarm değişmez.
     * İlaç cevap bekliyorsa nextAt tekrar hatırlatma saatidir, asıl saat pendingSince'tedir.
     */
    fun setFixed(c: Context, id: Int, fixed: Boolean) {
        Store.update(c, id) {
            val base = plannedAt(it)
            val minute = if (fixed && base > 0 && canFixTime(it.intervalHours)) minuteOfDay(base) else -1
            it.copy(fixedMinute = minute)
        }
    }

    fun alarmOff(c: Context, id: Int) {
        Scheduler.cancel(c, id)
        Notifier.cancel(c, id)
        Store.update(c, id) { it.copy(alarmOn = false, nextAt = 0L, pendingSince = 0L) }
    }

    fun restart(c: Context, id: Int) {
        Store.update(c, id) {
            it.copy(finished = false, alarmOn = false, nextAt = 0L, pendingSince = 0L, finishedAt = 0L)
        }
    }

    fun delete(c: Context, id: Int) {
        // Önce kayıt ve alarm durumunu kaldır; eski bildirim eylemleri bundan sonra geçersizdir.
        Store.remove(c, id)
        Scheduler.cancel(c, id)
        Notifier.cancel(c, id)
        History.removeFor(c, id)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getIntExtra(EXTRA_ID, -1)
        val m = Store.get(c, id) ?: return
        if (m.finished || !m.alarmOn) return

        val now = System.currentTimeMillis()
        val nag = now + Prefs.nagMs(c)
        val updated = Store.update(c, id) {
            it.copy(
                pendingSince = if (it.pendingSince == 0L) now else it.pendingSince,
                nextAt = nag
            )
        } ?: return
        // Cevap verilmezse ayarlardaki süre sonra tekrar çalsın.
        Scheduler.schedule(c, id, nag)
        if (!AlarmService.start(c, id)) Notifier.show(c, updated)
    }
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getIntExtra(EXTRA_ID, -1)
        if (i.action == ACTION_GIVEN) Actions.given(c, id)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action !in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)) return
        if (i.action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED && !Scheduler.canExact(c)) return
        val now = System.currentTimeMillis()
        Store.load(c)
            .filter { it.alarmOn && !it.finished && it.nextAt > 0 }
            .forEach { Scheduler.schedule(c, it.id, maxOf(it.nextAt, now + 3000)) }
    }
}
