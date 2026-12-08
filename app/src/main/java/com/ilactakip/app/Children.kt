package com.ilactakip.app

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

data class ChildProfile(
    val id: Int,
    val name: String,
    val age: String = "",
    val weight: String = "",
    val sickSince: Long = 0L,
    val note: String = "",
)

object ChildStore {
    private const val KEY = "children"
    private const val KEY_NEXT = "child_next_id"
    private const val KEY_SYNCED = "children_synced"

    private fun prefs(c: Context) =
        c.applicationContext.getSharedPreferences("ilac_takip", Context.MODE_PRIVATE)

    @Synchronized
    fun load(c: Context): List<ChildProfile> {
        val raw = prefs(c).getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ChildProfile(
                    id = o.getInt("id"),
                    name = o.getString("name"),
                    age = o.optString("age", ""),
                    weight = o.optString("weight", ""),
                    sickSince = o.optLong("sickSince", 0L),
                    note = o.optString("note", ""),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun write(c: Context, list: List<ChildProfile>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id).put("name", it.name).put("age", it.age)
                    .put("weight", it.weight).put("sickSince", it.sickSince).put("note", it.note)
            )
        }
        prefs(c).edit().putString(KEY, arr.toString()).apply()
    }

    @Synchronized
    fun add(c: Context, name: String, age: String, weight: String, sick: Long, note: String): ChildProfile {
        val p = prefs(c)
        val id = p.getInt(KEY_NEXT, 1)
        p.edit().putInt(KEY_NEXT, id + 1).apply()
        val child = ChildProfile(id, name, age, weight, sick, note)
        write(c, load(c) + child)
        return child
    }

    @Synchronized
    fun update(c: Context, id: Int, f: (ChildProfile) -> ChildProfile) {
        write(c, load(c).map { if (it.id == id) f(it) else it })
    }

    @Synchronized
    fun remove(c: Context, id: Int) {
        write(c, load(c).filter { it.id != id })
    }

    /** Profili olmayan bir isim kullanıldıysa sadece isimli bir profil oluşturur. */
    @Synchronized
    fun ensure(c: Context, name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        if (load(c).none { it.name.equals(n, ignoreCase = true) }) add(c, n, "", "", 0L, "")
    }

    /** Eski kayıtlardaki çocuk isimlerinden bir kez profil üretir. */
    @Synchronized
    fun syncFromMeds(c: Context) {
        if (prefs(c).getBoolean(KEY_SYNCED, false)) return
        Store.load(c).map { it.child }.filter { it.isNotBlank() }.distinct().forEach { ensure(c, it) }
        prefs(c).edit().putBoolean(KEY_SYNCED, true).apply()
    }
}

@Composable
fun ChildAvatar(name: String, size: Int = 52) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(colorFor(name)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().firstOrNull()?.uppercase() ?: "?",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size * 0.4).sp
        )
    }
}

private fun facts(c: ChildProfile): String =
    listOf(c.age, c.weight).filter { it.isNotBlank() }.joinToString(" · ")

private fun sickText(c: ChildProfile): String? {
    if (c.sickSince <= 0) return null
    val days = ((System.currentTimeMillis() - c.sickSince) / 86_400_000L).toInt()
    val whenText = if (days <= 0) "bugün başladı" else "$days gün önce başladı"
    return "🤒 Hastalık: ${fmtDate(c.sickSince)} ($whenText)"
}

@Composable
fun ChildrenTab(refreshKey: Int, onAddMed: (String) -> Unit, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    var children by remember { mutableStateOf(ChildStore.load(ctx)) }
    var meds by remember { mutableStateOf(Store.load(ctx)) }
    LaunchedEffect(refreshKey) {
        ChildStore.syncFromMeds(ctx)
        while (true) {
            children = ChildStore.load(ctx)
            meds = Store.load(ctx)
            delay(3000)
        }
    }
    var openId by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ChildProfile?>(null) }
    var deleting by remember { mutableStateOf<ChildProfile?>(null) }
    val open = children.firstOrNull { it.id == openId }

    Box(Modifier.fillMaxSize()) {
    if (open != null) {
        BackHandler { openId = null }
        MainScreen(
            refreshKey = refreshKey,
            childFilter = open.name,
            topContent = {
                ChildInfoCard(
                    c = open,
                    all = children,
                    onSelect = { openId = it },
                    onNewChild = { adding = true },
                    onBack = { openId = null },
                    onEdit = { editing = open },
                    onDelete = { deleting = open },
                    onAddMed = { onAddMed(open.name) }
                )
            },
            onSettings = onSettings
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Çocuklar", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Profil aç, ilaçlarını ve saatlerini tek yerden gör",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (children.isEmpty()) {
                item {
                    Text(
                        "Henüz çocuk yok. Sağ alttaki \"Çocuk ekle\" düğmesiyle yaş, kilo ve notlarıyla bir profil oluştur.",
                        modifier = Modifier.padding(vertical = 24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item { Spacer(Modifier.height(0.dp)) }
            items(children, key = { it.id }) { c ->
                val mine = meds.filter { !it.finished && it.child.equals(c.name, ignoreCase = true) }
                val next = mine.filter { it.alarmOn && it.nextAt > 0 }.minByOrNull { it.nextAt }
                Card(
                    onClick = { openId = c.id },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ChildAvatar(c.name)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(c.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            val f = facts(c)
                            if (f.isNotBlank()) {
                                Text(f, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            sickText(c)?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                if (mine.isEmpty()) "Aktif ilaç yok"
                                else "${mine.size} aktif ilaç" +
                                    (if (next != null) " · Sıradaki: ${next.name} ${fmtDay(next.nextAt)}" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text("›", fontSize = 26.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (open == null) {
        ExtendedFloatingActionButton(
            onClick = { adding = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Çocuk ekle", fontWeight = FontWeight.SemiBold) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(20.dp)
        )
    }
    }

    if (adding) {
        ChildEditSheet(
            initial = null,
            onDismiss = { adding = false },
            onSave = { name, age, weight, sick, note ->
                ChildStore.add(ctx, name, age, weight, sick, note)
                adding = false
                children = ChildStore.load(ctx)
            }
        )
    }
    editing?.let { c ->
        ChildEditSheet(
            initial = c,
            onDismiss = { editing = null },
            onSave = { name, age, weight, sick, note ->
                if (!name.equals(c.name, ignoreCase = false)) Store.renameChild(ctx, c.name, name)
                ChildStore.update(ctx, c.id) { it.copy(name = name, age = age, weight = weight, sickSince = sick, note = note) }
                editing = null
                children = ChildStore.load(ctx)
                meds = Store.load(ctx)
            }
        )
    }
    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Profil silinsin mi?") },
            text = { Text("${c.name} profili silinir. İlaç kayıtları ve geçmiş silinmez.") },
            confirmButton = {
                TextButton(onClick = {
                    ChildStore.remove(ctx, c.id)
                    deleting = null
                    openId = null
                    children = ChildStore.load(ctx)
                }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Vazgeç") } }
        )
    }
}

@Composable
fun ChildInfoCard(
    c: ChildProfile,
    all: List<ChildProfile>,
    onSelect: (Int) -> Unit,
    onNewChild: () -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddMed: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Çocuklar") }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                all.forEach { k ->
                    FilterChip(selected = k.id == c.id, onClick = { onSelect(k.id) }, label = { Text(k.name) })
                }
                FilterChip(selected = false, onClick = onNewChild, label = { Text("＋ Çocuk ekle") })
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ChildAvatar(c.name, 64)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(c.name, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    val f = facts(c)
                    if (f.isNotBlank()) {
                        Text(f, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            sickText(c)?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (c.note.isNotBlank()) {
                Text("📝 ${c.note}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = onAddMed,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text("＋ ${c.name} için ilaç ekle", fontWeight = FontWeight.SemiBold) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                    Text("Düzenle")
                }
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Profili sil") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChildEditSheet(
    initial: ChildProfile?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, String) -> Unit,
) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var age by remember { mutableStateOf(initial?.age ?: "") }
    var weight by remember { mutableStateOf(initial?.weight ?: "") }
    var sick by remember { mutableStateOf(initial?.sickSince ?: 0L) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var pickDate by remember { mutableStateOf(false) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val field = RoundedCornerShape(16.dp)
    val dup = remember(name) {
        ChildStore.load(ctx).any { it.name.equals(name.trim(), ignoreCase = true) && it.id != initial?.id }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                if (initial == null) "Çocuk ekle" else "Profili düzenle",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Adı") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true,
                isError = dup,
                supportingText = if (dup) ({ Text("Bu isimde bir profil zaten var") }) else null,
                shape = field,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = age,
                    onValueChange = { age = it },
                    label = { Text("Yaş") },
                    placeholder = { Text("4 yaş") },
                    singleLine = true,
                    shape = field,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = weight,
                    onValueChange = { weight = it },
                    label = { Text("Kilo") },
                    placeholder = { Text("18 kg") },
                    singleLine = true,
                    shape = field,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = { pickDate = true },
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = field
                ) { Text(if (sick > 0) "🤒 Hasta oldu: ${fmtDate(sick)}" else "🤒 Ne zaman hasta oldu?") }
                if (sick > 0) TextButton(onClick = { sick = 0L }) { Text("Temizle") }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Not") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                placeholder = { Text("Örn. ateşi var, alerji, doktor önerisi") },
                minLines = 3,
                shape = field,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                enabled = name.isNotBlank() && !dup,
                onClick = { onSave(name.titleTr(), age.trim(), weight.trim(), sick, note.trim()) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(18.dp)
            ) { Text("Kaydet", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
            Spacer(Modifier.height(4.dp))
        }
    }

    if (pickDate) {
        DateDialog(
            onDismiss = { pickDate = false },
            onConfirm = { if (it != null) sick = it; pickDate = false }
        )
    }
}
