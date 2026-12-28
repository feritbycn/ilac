package com.ilactakip.app

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

private val groups = listOf(
    "ALL" to "Tümü", "CHILD" to "Çocuk", "ADULT" to "Yetişkin",
    "BOTH" to "Her ikisi", "UNKNOWN" to "Doğrulama", "SPECIAL" to "Askıda / özel",
    "CUSTOM" to "Özel kayıtlar"
)
private fun matchGroup(m: CatalogMedicine, group: String): Boolean = when (group) {
    "ALL" -> true
    "SPECIAL" -> !m.canPlan
    "CUSTOM" -> m.isCustom
    else -> m.canPlan && m.ageGroup == group
}

@Composable
fun CatalogScreen(
    presetPerson: String = "",
    initialQuery: String = "",
    onSaved: () -> Unit,
    onClearPerson: () -> Unit,
    onBack: () -> Unit,
    onSettings: () -> Unit
) {
    val ctx = LocalContext.current
    var rows by remember { mutableStateOf<List<CatalogMedicine>?>(null) }
    var custom by remember { mutableStateOf(CatalogStore.custom(ctx)) }
    var failure by remember { mutableStateOf(false) }
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var group by remember { mutableStateOf("ALL") }
    var selected by remember { mutableStateOf<CatalogMedicine?>(null) }
    var customDialog by remember { mutableStateOf(false) }
    var removeCustom by remember { mutableStateOf<CatalogMedicine?>(null) }
    var retry by remember { mutableStateOf(0) }
    val preset = ChildStore.load(ctx).firstOrNull { it.name.equals(presetPerson, true) }
    LaunchedEffect(retry) {
        failure = false
        rows = null
        try { rows = withContext(Dispatchers.IO) { CatalogStore.official(ctx) } }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { failure = true }
    }
    val filtered = remember(rows, custom, query, group) {
        val tokens = catalogNormalize(query).split(Regex("\\s+")).filter { it.isNotBlank() }
        (custom + rows.orEmpty()).filter { m -> matchGroup(m, group) && tokens.all { m.searchKey.contains(it) } }
    }
    val officialCount = rows?.size ?: 0
    BackHandler(enabled = presetPerson.isNotBlank() && selected == null && !customDialog) { onBack() }
    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("İlaç kataloğu", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("İlaç adı, etkin madde veya barkod ile ara", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (preset != null) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${preset.name} · ${preset.kindLabel()}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = onClearPerson) { Text("Temizle") }
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                label = { Text("İlaç ara") }, placeholder = { Text("Ad, etkin madde, barkod") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                groups.forEach { (key, title) ->
                    FilterChip(selected = key == group, onClick = { group = key }, label = { Text(title) })
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp)) {
                    Text("TİTCK · ${CatalogStore.DATA_DATE}", fontWeight = FontWeight.SemiBold)
                    Text(if (officialCount > 0) "$officialCount resmi ürün kaydı. Yaş bilgisi olmayan ürünleri reçeteye göre doğrulayın." else "Resmi ürün kataloğu", style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton(onClick = { openSafe(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(CatalogStore.SOURCE_URL))) }) { Text("Resmi liste") }
                        TextButton(onClick = { openSafe(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(CatalogStore.KUB_URL))) }) { Text("KÜB / KT") }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${filtered.size} sonuç", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { customDialog = true }, enabled = rows != null) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Özel kayıt")
                }
            }
        }
        if (failure) item {
            Text("Katalog yüklenemedi.", color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = { retry++ }) { Text("Tekrar dene") }
        }
        else if (rows == null) item { CircularProgressIndicator(Modifier.padding(16.dp)) }
        else if (filtered.isEmpty()) item { Text("Aramanıza uygun ilaç bulunamadı.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(filtered, key = { it.id }) { m ->
            Card(
                onClick = { selected = m }, shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(11.dp), modifier = Modifier.size(40.dp)) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) { Text("💊", fontSize = 19.sp) }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(m.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        if (m.ingredient.isNotBlank()) Text(m.ingredient, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (preset != null) m.blockedReason(preset) ?: m.ageLabel else m.ageLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!m.canPlan || (preset != null && m.blockedReason(preset) != null)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(if (m.canPlan) "›" else "🔒", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    selected?.let { drug ->
        CatalogPlanSheet(
            product = drug, preset = preset, onDismiss = { selected = null }, onSaved = {
                selected = null
                onSaved()
            },
            onRemoveCustom = { selected = null; removeCustom = drug }
        )
    }
    if (customDialog) {
        var name by remember { mutableStateOf(query.take(200)) }
        var customError by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { customDialog = false },
            title = { Text("Katalogda olmayan ilaç") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Kutudaki tam ürün adı, formu ve gücüyle özel bir kayıt oluşturun. Yaş uygunluğu otomatik kabul edilmez.")
                    OutlinedTextField(name, { name = it.take(200); customError = false }, label = { Text("Tam ürün adı") }, singleLine = false)
                    if (customError) Text("Bu adla eşleşen resmi ürün var. Katalogdan tam ürün ve ambalajı seçin.", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val found = CatalogStore.addCustom(ctx, name)
                    if (found == null) { customError = true } else {
                        selected = found
                        custom = CatalogStore.custom(ctx)
                        customDialog = false
                    }
                }) { Text("Kaydet ve seç") }
            },
            dismissButton = { TextButton(onClick = { customDialog = false }) { Text("Vazgeç") } }
        )
    }
    removeCustom?.let { drug ->
        AlertDialog(
            onDismissRequest = { removeCustom = null },
            title = { Text("Özel katalog kaydı silinsin mi?") },
            text = { Text("${drug.name} özel katalogdan silinir. Mevcut kişilere atanmış planları Bugün veya Kişiler sayfasından ayrıca silebilirsiniz.") },
            confirmButton = { TextButton(onClick = {
                CatalogStore.removeCustom(ctx, drug.id)
                custom = CatalogStore.custom(ctx)
                removeCustom = null
            }) { Text("Sil", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { removeCustom = null }) { Text("Vazgeç") } }
        )
    }
}

private fun alarmAt(date: Long?, time: Pair<Int, Int>): Long {
    val now = System.currentTimeMillis()
    val usual = nextOccurrence(time.first, time.second)
    if (date == null) return usual
    val day = Instant.ofEpochMilli(date).atZone(ZoneOffset.UTC).toLocalDate()
    val value = day.atTime(LocalTime.of(time.first, time.second)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return if (value > now) value else usual
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogPlanSheet(
    product: CatalogMedicine,
    preset: ChildProfile?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onRemoveCustom: () -> Unit
) {
    val ctx = LocalContext.current
    var people by remember { mutableStateOf(ChildStore.load(ctx)) }
    var pickedId by remember { mutableStateOf(preset?.takeIf { product.blockedReason(it) == null }?.id) }
    var confirmed by remember { mutableStateOf(false) }
    var hours by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var time by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var fixed by remember { mutableStateOf(false) }
    var startDate by remember { mutableStateOf<Long?>(null) }
    var pickTime by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ChildProfile?>(null) }
    var exact by remember { mutableStateOf(Scheduler.canExact(ctx)) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            exact = Scheduler.canExact(ctx)
            delay(800)
        }
    }
    val person = people.firstOrNull { it.id == pickedId }
    val existing = remember(person, product.id) { Store.load(ctx).any { m ->
        !m.finished && person?.owns(m) == true &&
            (m.catalogId == product.id || catalogNormalize(m.name) == catalogNormalize(product.name))
    } }
    val h = hours.toIntOrNull()
    val enabled = product.canPlan && person != null && product.blockedReason(person) == null &&
        confirmed && h != null && h in 1..168 && time != null && exact && !existing && !busy
    if (adding || editing != null) {
        val original = editing
        ChildEditSheet(
            initial = original,
            onDismiss = { editing = null; adding = false },
            onSave = { name, age, weight, sick, memo, kind, birth ->
                val saved = if (original == null) ChildStore.add(ctx, name, age, weight, sick, memo, kind, birth)
                else {
                    if (name != original.name) Store.renameChild(ctx, original.name, name)
                    ChildStore.update(ctx, original.id) { it.copy(name = name, age = age, weight = weight, sickSince = sick, note = memo, kind = kind, birthDate = birth) }
                    ChildStore.load(ctx).firstOrNull { it.id == original.id }
                }
                people = ChildStore.load(ctx)
                pickedId = saved?.takeIf { product.blockedReason(it) == null }?.id
                confirmed = false
                editing = null
                adding = false
            }
        )
        return
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Alarm oluştur", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text(product.name, fontWeight = FontWeight.Bold)
                    if (product.ingredient.isNotBlank()) Text(product.ingredient, style = MaterialTheme.typography.bodySmall)
                    if (product.barcode.isNotBlank()) Text("Barkod: ${product.barcode}", style = MaterialTheme.typography.bodySmall)
                    Text(product.ageLabel, style = MaterialTheme.typography.labelMedium)
                    if (product.source.isNotBlank()) TextButton(onClick = {
                        openSafe(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(product.source)))
                    }) { Text("Ürünün resmi KÜB / KT belgesi") }
                }
            }
            if (!product.canPlan) {
                Text("Bu kayıt bilgi amaçlı gösterilir. Yeni alarm oluşturulamaz.", color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Kapat") }
            } else {
                Text("Kişi seç", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (people.isEmpty()) Text("Önce bir kişi profili oluşturun.")
                people.forEach { p ->
                    val reason = product.blockedReason(p)
                    val chosen = pickedId == p.id && reason == null
                    Surface(shape = RoundedCornerShape(12.dp),
                        color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) {
                        Row(Modifier.fillMaxWidth().clickable(enabled = reason == null) { pickedId = p.id; confirmed = false }
                            .padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ChildAvatar(p.name, 34)
                            Column(Modifier.weight(1f)) {
                                Text(p.name, fontWeight = FontWeight.SemiBold)
                                Text(reason ?: p.kindLabel(), style = MaterialTheme.typography.bodySmall,
                                    color = if (reason == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
                            }
                            if (reason != null && p.birthDate == NO_BIRTH_DATE && product.ageGroup != "UNKNOWN") {
                                TextButton(onClick = { editing = p }) { Text("Düzenle") }
                            } else RadioButton(selected = chosen, enabled = reason == null, onClick = { pickedId = p.id; confirmed = false })
                        }
                    }
                }
                OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text("Kişi ekle")
                }
                Text(
                    if (product.ageGroup == "UNKNOWN") "Bu ürünün yaş bilgisi katalogda doğrulanmamış. Yalnızca bu kişi için hekim veya eczacı tarafından doğrulanmış mevcut kullanım talimatını kaydedin."
                    else "Yaş filtresi tek başına uygunluk anlamına gelmez. Kilo, hastalık, doz ve diğer kullanım şartlarını sağlık uzmanıyla doğrulayın.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(Modifier.fillMaxWidth().clickable(enabled = person != null) { confirmed = !confirmed },
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = confirmed, enabled = person != null, onCheckedChange = { confirmed = it })
                    Text("Bu ürünün formunu ve bu kişiye özel hekim/eczacı kullanım talimatını doğruladım.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
                HorizontalDivider()
                OutlinedTextField(
                    value = hours, onValueChange = { hours = it.filter(Char::isDigit).take(3) },
                    label = { Text("Reçetedeki tekrar aralığı (saat)") },
                    placeholder = { Text("Saat aralığını girin") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.fillMaxWidth(), isError = hours.isNotEmpty() && (h == null || h !in 1..168),
                    supportingText = { Text("Doz veya saat aralığı otomatik önerilmez.") }
                )
                FilledTonalButton(onClick = { pickTime = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Text(time?.let { "İlk alarm: %02d:%02d".format(it.first, it.second) } ?: "İlk alarm saatini seç")
                }
                FixedTimeCheck(fixed, h != null && h in 1..168 && canFixTime(h)) { fixed = it }
                FilledTonalButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Text(startDate?.let { "Başlangıç: ${fmtDate(it)}" } ?: "İlaca başlama tarihi (isteğe bağlı)")
                }
                OutlinedTextField(note, { note = it.take(500) }, label = { Text("Reçete notu (isteğe bağlı)") },
                    minLines = 2, modifier = Modifier.fillMaxWidth())
                if (existing) Text("Bu kişiye ait aktif ilaç planı zaten bulunuyor.", color = MaterialTheme.colorScheme.error)
                if (!exact) {
                    Text("Kesin alarm izni kapalı. Saatli hatırlatma oluşturmak için izin verin.", color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = {
                        openSafe(ctx, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}")))
                    }, modifier = Modifier.fillMaxWidth()) { Text("Alarm izni ver") }
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                Button(onClick = save@{
                    val live = ChildStore.load(ctx).firstOrNull { it.id == pickedId } ?: return@save
                    val delayHours = hours.toIntOrNull() ?: return@save
                    val alarmTime = time ?: return@save
                    if (product.blockedReason(live) != null || !confirmed || delayHours !in 1..168 || !Scheduler.canExact(ctx)) {
                        error = "Bilgileri ve alarm iznini yeniden kontrol edin."; return@save
                    }
                    if (Store.load(ctx).any { !it.finished && live.owns(it) && (it.catalogId == product.id || catalogNormalize(it.name) == catalogNormalize(product.name)) }) {
                        error = "Bu kişiye ait aktif ilaç planı zaten var."; return@save
                    }
                    busy = true
                    val med = Store.add(ctx, product.name, live.name, delayHours, startDate ?: 0L, note.trim(),
                        personId = live.id, catalogId = product.id, prescriptionConfirmedAt = System.currentTimeMillis())
                    try {
                        Actions.setAlarm(ctx, med.id, alarmAt(startDate, alarmTime), fixed)
                    } catch (_: Exception) {
                        Actions.delete(ctx, med.id)
                        busy = false
                        error = "Alarm kurulamadı. Alarm izinlerini kontrol edip yeniden deneyin."
                        return@save
                    }
                    Toast.makeText(ctx, "İlaç planı ve alarm kaydedildi.", Toast.LENGTH_SHORT).show()
                    onSaved()
                }, enabled = enabled, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("Alarmı kaydet", fontWeight = FontWeight.SemiBold)
                }
            }
            if (product.isCustom) TextButton(onClick = onRemoveCustom, modifier = Modifier.fillMaxWidth()) {
                Text("Özel katalog kaydını sil", color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (pickTime) {
        val current = time
        val now = LocalTime.now().plusMinutes(1)
        TimeDialog(current?.first ?: now.hour, current?.second ?: now.minute,
            onDismiss = { pickTime = false }, onConfirm = { h0, m0 -> time = h0 to m0; pickTime = false })
    }
    if (pickDate) DateDialog(onDismiss = { pickDate = false }, onConfirm = { startDate = it; pickDate = false })
}
