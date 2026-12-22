package com.ilactakip.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale
import java.util.UUID

/** Ruhsat kaydı, tıbbi uygunluk veya reçete değildir. Yaş kuralı yalnızca ürünün KÜB/KT belgesinden elle doğrulanan satırlarda bulunur. */
data class CatalogMedicine(
    val id: String,
    val name: String,
    val ingredient: String = "",
    val barcode: String = "",
    val status: String = "ACTIVE",
    val ageGroup: String = "UNKNOWN",
    val minMonths: Int = -1,
    val maxMonths: Int = -1,
    val source: String = "",
) {
    val searchKey: String = catalogNormalize("$name $ingredient $barcode")
    val isCustom: Boolean get() = id.startsWith("custom:")
    val canPlan: Boolean get() = status == "ACTIVE"
    val ageLabel: String get() = when {
        status == "SUSPENDED" -> "Ruhsat askıda"
        status == "SPECIAL" -> "Özel izin / tescil"
        status != "ACTIVE" -> "Ruhsat durumu belirsiz"
        ageGroup == "CHILD" -> "Çocuk formu"
        ageGroup == "ADULT" -> "Yetişkin formu"
        ageGroup == "BOTH" -> "Yaş koşullu · Çocuk / yetişkin"
        isCustom -> "Özel kayıt · Doğrulama gerekli"
        else -> "Yaş bilgisi doğrulanmadı"
    }

    /** Null: yaş filtresinden geçer; tıbbi uygunluk anlamına gelmez. */
    fun blockedReason(person: ChildProfile): String? {
        if (!canPlan) return "Bu ürün için alarm oluşturulamaz."
        val kind = person.effectiveKind()
        if (ageGroup == "CHILD" && kind != "CHILD") return "Çocuk formu; yetişkin profile kapalı."
        if (ageGroup == "ADULT" && kind != "ADULT") return "Yetişkin formu; çocuk profile kapalı."
        if (ageGroup == "UNKNOWN") return null // yalnızca bu kişi için reçete doğrulamasıyla hatırlatma
        val months = person.ageMonths()
        if (months == null && (minMonths >= 0 || maxMonths >= 0)) return "Önce kişinin doğum tarihini girin."
        if (months != null && ((minMonths >= 0 && months < minMonths) || (maxMonths >= 0 && months > maxMonths)))
            return "KÜB/KT yaş sınırı nedeniyle bu profile kapalı."
        return null
    }
}

private val combiningMarks = Regex("\\p{M}+")
fun catalogNormalize(input: String): String = Normalizer.normalize(
    input.replace('ı', 'i').replace('İ', 'I'), Normalizer.Form.NFD
).replace(combiningMarks, "").lowercase(Locale.ROOT).trim()

/** Kept independent of Android I/O for catalogue verification tests. */
fun parseCatalogLines(lines: Sequence<String>): List<CatalogMedicine> = lines.filter { it.isNotBlank() }
    .map { line ->
        val a = line.split('\t')
        require(a.size == 9) { "Bozuk katalog satırı" }
        require(a[0].isNotBlank() && a[1].isNotBlank())
        require(a[4] in setOf("ACTIVE", "SUSPENDED", "SPECIAL", "UNKNOWN"))
        require(a[5] in setOf("CHILD", "ADULT", "BOTH", "UNKNOWN"))
        CatalogMedicine(a[0], a[1], a[2], a[3], a[4], a[5], a[6].toInt(), a[7].toInt(), a[8])
    }.toList().also { require(it.map(CatalogMedicine::id).distinct().size == it.size) }

object CatalogStore {
    const val DATA_DATE = "18 Aralık 2026"
    const val SOURCE_URL = "https://www.titck.gov.tr/dinamikmodul/85"
    const val KUB_URL = "https://www.titck.gov.tr/kubkt"
    private const val PREF = "drug_catalog_custom"
    @Volatile private var cached: List<CatalogMedicine>? = null

    @Synchronized
    fun official(context: Context): List<CatalogMedicine> {
        cached?.let { return it }
        val rows = context.applicationContext.assets.open("drug_catalog.tsv")
            .bufferedReader(Charsets.UTF_8).useLines { parseCatalogLines(it) }
        check(rows.isNotEmpty()) { "Katalog dosyası boş." }
        cached = rows
        return rows
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("ilac_takip", Context.MODE_PRIVATE)

    @Synchronized
    fun custom(context: Context): List<CatalogMedicine> = try {
        val arr = JSONArray(prefs(context).getString(PREF, "[]"))
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").trim()
            val id = o.optString("id")
            if (name.isBlank() || !id.startsWith("custom:")) null else CatalogMedicine(id, name)
        }
    } catch (_: Exception) { emptyList() }

    private fun writeCustom(context: Context, list: List<CatalogMedicine>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name)) }
        prefs(context).edit().putString(PREF, arr.toString()).apply()
    }

    @Synchronized
    fun addCustom(context: Context, raw: String): CatalogMedicine? {
        val name = raw.trim().take(200)
        if (name.isBlank()) return null
        val normalized = catalogNormalize(name)
        val official = official(context)
        official.firstOrNull { catalogNormalize(it.name) == normalized }?.let { return it }
        // Avoid a custom alias bypassing a known product's age/registration gate.
        val short = normalized.filter(Char::isLetterOrDigit)
        if (short.length < 3 || official.any { catalogNormalize(it.name).filter(Char::isLetterOrDigit).startsWith(short) }) return null
        val rows = custom(context)
        rows.firstOrNull { catalogNormalize(it.name) == normalized }?.let { return it }
        val product = CatalogMedicine("custom:" + UUID.randomUUID().toString(), name)
        writeCustom(context, rows + product)
        return product
    }

    @Synchronized
    fun removeCustom(context: Context, id: String) {
        if (id.startsWith("custom:")) writeCustom(context, custom(context).filter { it.id != id })
    }

    fun planBlockedReason(context: Context, medicine: Medicine): String? {
        if (medicine.catalogId.isBlank()) return null // previous version's already existing plan
        val product = runCatching { find(context, medicine.catalogId) }.getOrNull()
        if (product == null) return if (medicine.catalogId.startsWith("custom:")) null else "Ürün doğrulanamadı."
        val person = ChildStore.load(context).firstOrNull { it.owns(medicine) } ?: return "Kişi profili bulunamadı."
        return product.blockedReason(person)
    }

    fun find(context: Context, id: String): CatalogMedicine? =
        if (id.startsWith("custom:")) custom(context).firstOrNull { it.id == id }
        else official(context).firstOrNull { it.id == id }
}
