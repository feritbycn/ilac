package com.ilactakip.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Medicine(
    val id: Int,
    val name: String,
    val child: String,
    val intervalHours: Int,
    val nextAt: Long = 0L,
    val alarmOn: Boolean = false,
    val finished: Boolean = false,
    val lastGivenAt: Long = 0L,
    val pendingSince: Long = 0L,
    val startDate: Long = 0L,
    val note: String = "",
    val finishedAt: Long = 0L,
    val personId: Int = 0,
    val catalogId: String = "",
    val prescriptionConfirmedAt: Long = 0L,
    /** Sabit alarm saati (günün dakikası, 08:00 = 480). -1: sonraki alarm verildiği andan sayılır. */
    val fixedMinute: Int = -1,
) {
    val isFixed: Boolean get() = fixedMinute >= 0 && canFixTime(intervalHours)
}

/** Saat yalnızca tam gün aralıklarında (24, 48, ... saat) sabit kalabilir. */
fun canFixTime(hours: Int): Boolean = hours > 0 && hours % 24 == 0

/** Sabit saatte iki doz arasında en az bu kadar süre bırakılır (erken basınca alarm aynı gün yeniden çalmasın). */
private const val FIXED_MIN_GAP_MS = 6 * 3_600_000L

/** [now] anında verilen dozdan sonraki alarm zamanı. */
fun nextDoseAt(m: Medicine, now: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Long {
    if (!m.isFixed) return now + m.intervalHours * 3_600_000L
    val earliest = now + (m.intervalHours - 24) * 3_600_000L + FIXED_MIN_GAP_MS
    val time = java.time.LocalTime.of(m.fixedMinute / 60, m.fixedMinute % 60)
    var day = java.time.Instant.ofEpochMilli(earliest).atZone(zone).toLocalDate()
    while (true) {
        val at = day.atTime(time).atZone(zone).toInstant().toEpochMilli()
        if (at >= earliest) return at
        day = day.plusDays(1)
    }
}

/** Alarmın asıl saati (tekrar hatırlatma saati değil); alarm yoksa 0. */
fun plannedAt(m: Medicine): Long = if (m.pendingSince > 0) m.pendingSince else m.nextAt

fun minuteOfDay(at: Long): Int =
    java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).let { it.hour * 60 + it.minute }

/** "24 saatte bir" / "24 saatte bir · sabit 08:00" */
fun intervalText(m: Medicine): String = "${m.intervalHours} saatte bir" +
    if (m.isFixed) " · sabit %02d:%02d".format(m.fixedMinute / 60, m.fixedMinute % 60) else ""

object Store {
    private const val PREFS = "ilac_takip"
    private const val KEY = "medicines"
    private const val KEY_NEXT_ID = "next_id"

    private fun prefs(c: Context) =
        c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun load(c: Context): List<Medicine> {
        val raw = prefs(c).getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Medicine(
                    id = o.getInt("id"),
                    name = o.getString("name"),
                    child = o.optString("child", ""),
                    intervalHours = o.optInt("intervalHours", 4),
                    nextAt = o.optLong("nextAt", 0L),
                    alarmOn = o.optBoolean("alarmOn", false),
                    finished = o.optBoolean("finished", false),
                    lastGivenAt = o.optLong("lastGivenAt", 0L),
                    pendingSince = o.optLong("pendingSince", 0L),
                    startDate = o.optLong("startDate", 0L),
                    note = o.optString("note", ""),
                    finishedAt = o.optLong("finishedAt", 0L),
                    personId = o.optInt("personId", 0),
                    catalogId = o.optString("catalogId", ""),
                    prescriptionConfirmedAt = o.optLong("prescriptionConfirmedAt", 0L),
                    fixedMinute = o.optInt("fixedMinute", -1),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun write(c: Context, list: List<Medicine>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("name", m.name)
                    .put("child", m.child)
                    .put("intervalHours", m.intervalHours)
                    .put("nextAt", m.nextAt)
                    .put("alarmOn", m.alarmOn)
                    .put("finished", m.finished)
                    .put("lastGivenAt", m.lastGivenAt)
                    .put("pendingSince", m.pendingSince)
                    .put("startDate", m.startDate)
                    .put("note", m.note)
                    .put("finishedAt", m.finishedAt)
                    .put("personId", m.personId)
                    .put("catalogId", m.catalogId)
                    .put("prescriptionConfirmedAt", m.prescriptionConfirmedAt)
                    .put("fixedMinute", m.fixedMinute)
            )
        }
        prefs(c).edit().putString(KEY, arr.toString()).apply()
    }

    @Synchronized
    fun add(c: Context, name: String, child: String, hours: Int, startDate: Long, note: String,
            personId: Int = 0, catalogId: String = "", prescriptionConfirmedAt: Long = 0L): Medicine {
        val p = prefs(c)
        val id = p.getInt(KEY_NEXT_ID, 1)
        p.edit().putInt(KEY_NEXT_ID, id + 1).apply()
        val m = Medicine(id = id, name = name, child = child, intervalHours = hours, startDate = startDate, note = note,
            personId = personId, catalogId = catalogId, prescriptionConfirmedAt = prescriptionConfirmedAt)
        write(c, load(c) + m)
        return m
    }

    @Synchronized
    fun update(c: Context, id: Int, f: (Medicine) -> Medicine): Medicine? {
        var result: Medicine? = null
        val list = load(c).map { m ->
            if (m.id == id) f(m).also { result = it } else m
        }
        write(c, list)
        return result
    }

    @Synchronized
    fun remove(c: Context, id: Int) {
        write(c, load(c).filter { it.id != id })
    }

    @Synchronized
    fun renameChild(c: Context, old: String, new: String) {
        write(c, load(c).map { if (it.child.equals(old, ignoreCase = true)) it.copy(child = new) else it })
    }

    fun get(c: Context, id: Int): Medicine? = load(c).firstOrNull { it.id == id }
}

data class HistoryEntry(val medId: Int, val type: String, val at: Long)

/** Verilen dozlar ve bitirme kayıtları. type: "given" veya "finished". */
object History {
    private const val KEY = "history"

    private fun prefs(c: Context) =
        c.applicationContext.getSharedPreferences("ilac_takip", Context.MODE_PRIVATE)

    @Synchronized
    fun all(c: Context): List<HistoryEntry> {
        val raw = prefs(c).getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                HistoryEntry(o.getInt("m"), o.getString("t"), o.getLong("a"))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun write(c: Context, list: List<HistoryEntry>) {
        val arr = JSONArray()
        list.takeLast(3000).forEach {
            arr.put(JSONObject().put("m", it.medId).put("t", it.type).put("a", it.at))
        }
        prefs(c).edit().putString(KEY, arr.toString()).apply()
    }

    @Synchronized
    fun log(c: Context, medId: Int, type: String, at: Long) {
        write(c, all(c) + HistoryEntry(medId, type, at))
    }

    fun forMed(c: Context, medId: Int): List<HistoryEntry> =
        all(c).filter { it.medId == medId }.sortedByDescending { it.at }

    @Synchronized
    fun removeFor(c: Context, medId: Int) {
        write(c, all(c).filter { it.medId != medId })
    }
}

/** Kullanıcı ayarları: alarm sesi, titreşim, tekrar aralığı, ilk kurulum. */
object Prefs {
    private fun p(c: Context) =
        c.applicationContext.getSharedPreferences("ilac_ayar", Context.MODE_PRIVATE)

    fun soundUri(c: Context): android.net.Uri? =
        p(c).getString("sound", null)?.let { android.net.Uri.parse(it) }

    fun setSound(c: Context, u: android.net.Uri?) {
        p(c).edit().putString("sound", u?.toString()).apply()
    }

    fun soundKey(c: Context): String? = p(c).getString("sound", null)
    fun setSoundKey(c: Context, k: String?) {
        p(c).edit().putString("sound", k).apply()
    }

    fun vibrate(c: Context) = p(c).getBoolean("vibrate", true)
    fun setVibrate(c: Context, v: Boolean) = p(c).edit().putBoolean("vibrate", v).apply()

    fun nagMinutes(c: Context) = p(c).getInt("nag", 5)
    fun setNagMinutes(c: Context, m: Int) = p(c).edit().putInt("nag", m).apply()
    fun nagMs(c: Context) = nagMinutes(c) * 60_000L

    /** 0 = sistem, 1 = açık, 2 = koyu */
    fun theme(c: Context) = p(c).getInt("theme", 0)
    fun setTheme(c: Context, m: Int) = p(c).edit().putInt("theme", m).apply()

    /** Ana ekran düzeni 1..10 (varsayılan 1: sıradaki kart ve liste). */
    fun layout(c: Context) = p(c).getInt("layout", Layouts.DEFAULT)
    fun setLayout(c: Context, v: Int) = p(c).edit().putInt("layout", v).apply()

    /** Alarm ses seviyesi (%). */
    fun volume(c: Context) = p(c).getInt("volume", 100)
    fun setVolume(c: Context, v: Int) = p(c).edit().putInt("volume", v).apply()

    /** Ekstra güçlendirme (%): sistem ses seviyesinin üstüne ek kazanç. */
    fun boost(c: Context) = p(c).getInt("boost", 40)
    fun setBoost(c: Context, v: Int) = p(c).edit().putInt("boost", v).apply()

    fun setupDone(c: Context) = p(c).getBoolean("setup_done", false)
    fun setSetupDone(c: Context) = p(c).edit().putBoolean("setup_done", true).apply()
}

/** Her kelimenin baş harfini büyütür (Türkçe i/İ kurallarıyla). */
fun String.titleTr(): String = trim().split(" ").filter { it.isNotEmpty() }.joinToString(" ") { w ->
    w.substring(0, 1).uppercase(java.util.Locale("tr", "TR")) + w.substring(1)
}
