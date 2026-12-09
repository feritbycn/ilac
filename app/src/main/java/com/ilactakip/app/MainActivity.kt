package com.ilactakip.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Notifier.ensureChannels(this)
        setContent { IlacTheme { App() } }
    }
}

// ---------- Yardımcılar ----------

private val avatarColors = listOf(
    Color(0xFF0E7C86), Color(0xFFE76F51), Color(0xFF6A4C93),
    Color(0xFF2A9D8F), Color(0xFFD97706), Color(0xFF3B82F6)
)

fun colorFor(s: String): Color =
    avatarColors[(s.lowercase().hashCode() and 0x7fffffff) % avatarColors.size]

fun startOfDay(ms: Long): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = ms
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

fun fmtDay(ms: Long): String {
    val t = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
    val diff = Math.round((startOfDay(ms) - startOfDay(System.currentTimeMillis())) / 86_400_000.0).toInt()
    val prefix = when (diff) {
        0 -> "Bugün"
        1 -> "Yarın"
        -1 -> "Dün"
        else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(ms))
    }
    return "$prefix $t"
}

fun fmtDate(ms: Long): String {
    // DatePicker tarihi UTC gece yarısı olarak verir.
    val f = SimpleDateFormat("d MMMM yyyy", Locale.getDefault())
    f.timeZone = TimeZone.getTimeZone("UTC")
    return f.format(Date(ms))
}

fun fmtRemaining(ms: Long): String {
    val m = ms / 60_000
    if (m <= 0) return "şimdi"
    val h = m / 60
    val mm = m % 60
    return if (h > 0) "$h sa $mm dk sonra" else "$mm dk sonra"
}

fun nextOccurrence(h: Int, m: Int): Long {
    val c = Calendar.getInstance()
    c.set(Calendar.HOUR_OF_DAY, h)
    c.set(Calendar.MINUTE, m)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1)
    return c.timeInMillis
}

// ---------- Ana ekran ----------

@Composable
fun App() {
    val ctx = LocalContext.current
    // Her açılışta eksik izin varsa önce izin ekranı gösterilir.
    // Sadece zorunlu üç izin eksikse göster (Rahatsız Etme ve pil isteğe bağlı, Ayarlar'dan verilir).
    var showPerms by remember { mutableStateOf(!permsOk(ctx)) }
    var tab by remember { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var addChild by remember { mutableStateOf("") }
    var refreshKey by remember { mutableIntStateOf(0) }
    if (showPerms) {
        PermissionScreen(onDone = { showPerms = false })
    } else {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = { BottomBar(tab, onTab = { tab = it }, onAdd = { addChild = ""; showAdd = true }) }
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad)) {
                when (tab) {
                    0 -> MainScreen(refreshKey = refreshKey, onSettings = { tab = 3 })
                    1 -> ChildrenTab(
                        refreshKey = refreshKey,
                        onAddMed = { addChild = it; showAdd = true },
                        onSettings = { tab = 3 }
                    )
                    2 -> HistoryTab()
                    else -> SettingsScreen(firstRun = false, embedded = true, onDone = { tab = 0 })
                }
            }
        }
        if (showAdd) {
            val all = remember(showAdd, refreshKey) { Store.load(ctx) }
            AddDialog(
                children = (ChildStore.load(ctx).map { it.name } + all.map { it.child })
                    .filter { it.isNotBlank() }.distinct(),
                presetChild = addChild,
                onDismiss = { showAdd = false },
                onSave = { name, child, hours, time, startDate, note ->
                    val m = Store.add(ctx, name, child, hours, startDate ?: 0L, note)
                    ChildStore.ensure(ctx, child)
                    if (time != null) Actions.setAlarm(ctx, m.id, nextOccurrence(time.first, time.second))
                    showAdd = false
                    if (addChild.isBlank()) tab = 0
                    refreshKey++
                }
            )
        }
    }
}

@Composable
fun BottomBar(tab: Int, onTab: (Int) -> Unit, onAdd: () -> Unit) {
    val surface = MaterialTheme.colorScheme.surface
    Box(Modifier.fillMaxWidth()) {
        Surface(
            color = surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            shadowElevation = 14.dp,
            modifier = Modifier.fillMaxWidth().padding(top = 30.dp)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(68.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BarItem("💊", "İlaçlar", tab == 0, Modifier.weight(1f)) { onTab(0) }
                BarItem("🧒", "Çocuklar", tab == 1, Modifier.weight(1f)) { onTab(1) }
                Spacer(Modifier.weight(1f))
                BarItem("📜", "Geçmiş", tab == 2, Modifier.weight(1f)) { onTab(2) }
                BarItem("⚙️", "Ayarlar", tab == 3, Modifier.weight(1f)) { onTab(3) }
            }
        }
        // Ortadaki büyük "İlaç ekle" düğmesi
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .size(78.dp)
                .shadow(14.dp, CircleShape)
                .background(surface, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF0E7C86), Color(0xFF19B5B9))))
                    .clickable { onAdd() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Add, contentDescription = "İlaç ekle", tint = Color.White, modifier = Modifier.size(34.dp))
            }
        }
    }
}

@Composable
private fun BarItem(emoji: String, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).clickable { onClick() }.padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 22.sp, modifier = Modifier.alpha(if (selected) 1f else 0.5f))
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun MainScreen(
    refreshKey: Int,
    childFilter: String? = null,
    topContent: (@Composable () -> Unit)? = null,
    onSettings: () -> Unit,
) {
    val ctx = LocalContext.current
    var meds by remember { mutableStateOf(Store.load(ctx)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var layout by remember { mutableIntStateOf(Prefs.layout(ctx)) }
    val refresh = {
        meds = Store.load(ctx)
        now = System.currentTimeMillis()
        layout = Prefs.layout(ctx)
    }
    LaunchedEffect(refreshKey) {
        while (true) {
            refresh()
            delay(5000)
        }
    }

    var timeFor by remember { mutableStateOf<Medicine?>(null) }
    var finishFor by remember { mutableStateOf<Medicine?>(null) }
    var givenFor by remember { mutableStateOf<Medicine?>(null) }
    var copyFor by remember { mutableStateOf<Medicine?>(null) }
    var newChildFor by remember { mutableStateOf<Medicine?>(null) }
    var copyTarget by remember { mutableStateOf<Pair<Medicine, String>?>(null) }
    var deleteFor by remember { mutableStateOf<Medicine?>(null) }
    var historyFor by remember { mutableStateOf<Medicine?>(null) }

    var openId by remember { mutableStateOf<Int?>(null) }
    var showDone by remember { mutableStateOf(false) }
    val scoped = if (childFilter == null) meds else meds.filter { it.child.equals(childFilter, ignoreCase = true) }
    val active = scoped.filter { !it.finished }
    val done = scoped.filter { it.finished }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = pad.calculateTopPadding() + 8.dp,
                bottom = pad.calculateBottomPadding() + 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                if (childFilter != null) topContent?.invoke() else Header(active, onSettings)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !showDone, onClick = { showDone = false }, label = { Text("Aktif (${active.size})") })
                    FilterChip(selected = showDone, onClick = { showDone = true }, label = { Text("Biten (${done.size})") })
                }
            }
            if (childFilter == null && !showDone && !permsOk(ctx)) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth().clickable { onSettings() }
                    ) {
                        Text(
                            "⚠️ Alarmın kilit ekranında görünmesi için izinleri tamamla →",
                            modifier = Modifier.padding(14.dp),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            if (!showDone && active.isEmpty()) {
                item {
                    Text(
                        "Henüz ilaç yok.\nAlttaki ortadaki + düğmesiyle ilaç ekle.",
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            if (!showDone) medLayout(
                layout = layout,
                list = active,
                now = now,
                onOpen = { openId = it.id },
                onGiven = { m ->
                    // Alarm beklemiyorsa ve doz yakın zamanda verilmişse yanlışlıkla basılmış olabilir: onay iste.
                    val recent = m.pendingSince == 0L && m.lastGivenAt > 0 &&
                        System.currentTimeMillis() - m.lastGivenAt < m.intervalHours * 3_600_000L
                    if (recent) givenFor = m else { Actions.given(ctx, m.id); refresh() }
                },
            )
            if (showDone) {
                if (done.isEmpty()) {
                    item {
                        Text(
                            "Biten ilaç yok. \"İlaç bitti\" dediğin ilaçlar burada saklanır.",
                            modifier = Modifier.padding(vertical = 16.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(done, key = { it.id }) { m ->
                    DoneCard(
                        m = m,
                        onRestart = { Actions.restart(ctx, m.id); refresh() },
                        onDelete = { deleteFor = m },
                        onHistory = { historyFor = m },
                    )
                }
            }
        }
    }

    openId?.let { id ->
        val m = meds.firstOrNull { it.id == id && !it.finished }
        if (m != null) {
            MedSheet(
                m = m,
                now = now,
                onDismiss = { openId = null },
                onGiven = {
                    val recent = m.pendingSince == 0L && m.lastGivenAt > 0 &&
                        System.currentTimeMillis() - m.lastGivenAt < m.intervalHours * 3_600_000L
                    if (recent) givenFor = m else { Actions.given(ctx, m.id); refresh() }
                },
                onSetAlarm = { timeFor = m },
                onAlarmOff = { Actions.alarmOff(ctx, m.id); refresh() },
                onFinish = { finishFor = m },
                onHistory = { historyFor = m },
                onCopy = { copyFor = m },
            )
        }
    }

    timeFor?.let { m ->
        val cal = Calendar.getInstance()
        if (m.nextAt > 0) cal.timeInMillis = m.nextAt
        TimeDialog(
            initialH = cal.get(Calendar.HOUR_OF_DAY),
            initialM = cal.get(Calendar.MINUTE),
            onDismiss = { timeFor = null },
            onConfirm = { h, min ->
                Actions.setAlarm(ctx, m.id, nextOccurrence(h, min))
                timeFor = null
                refresh()
            }
        )
    }

    // 1. adım: hangi çocuğa eklenecek?
    copyFor?.let { m ->
        val all = ChildStore.load(ctx).filter { !it.name.equals(m.child, ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { copyFor = null },
            title = { Text("${m.name} ilacını kime ekleyelim?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (all.isEmpty()) {
                        Text("Kayıtlı başka çocuk yok. Yeni bir çocuk ekleyebilirsin.")
                    }
                    run {
                        all.forEach { c ->
                            val has = meds.any { !it.finished && it.child.equals(c.name, true) && it.name.equals(m.name, true) }
                            TextButton(
                                enabled = !has,
                                onClick = { copyTarget = m to c.name; copyFor = null },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (has) "${c.name} (zaten var)" else c.name, fontSize = 17.sp)
                            }
                        }
                        FilledTonalButton(
                            onClick = { newChildFor = m; copyFor = null },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) { Text("＋ Yeni çocuk ekle") }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { copyFor = null }) { Text("Vazgeç") } }
        )
    }

    // Yeni çocuk profili aç, sonra onay adımına geç
    newChildFor?.let { m ->
        ChildEditSheet(
            initial = null,
            onDismiss = { newChildFor = null },
            onSave = { name, age, weight, sick, note ->
                ChildStore.add(ctx, name, age, weight, sick, note)
                newChildFor = null
                copyTarget = m to name
            }
        )
    }

    // 2. adım: onay
    copyTarget?.let { (m, child) ->
        AlertDialog(
            onDismissRequest = { copyTarget = null },
            title = { Text("$child için eklensin mi?") },
            text = {
                val whenText = if (m.alarmOn && m.nextAt > 0) "Alarm saati aynı kalır (${fmtDay(m.nextAt)})." else "Alarm kapalı olarak eklenir."
                Text(
                    "${m.name} ilacı, ${m.intervalHours} saatte bir aralığı ve notuyla $child için ayrı bir kayıt olarak eklenecek. $whenText"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val nm = Store.add(ctx, m.name, child, m.intervalHours, m.startDate, m.note)
                    ChildStore.ensure(ctx, child)
                    if (m.alarmOn) {
                        val at = if (m.nextAt > System.currentTimeMillis()) m.nextAt else System.currentTimeMillis() + 60_000
                        Actions.setAlarm(ctx, nm.id, at)
                    }
                    copyTarget = null
                    refresh()
                    android.widget.Toast.makeText(ctx, "$child için eklendi", android.widget.Toast.LENGTH_SHORT).show()
                }) { Text("Evet, ekle") }
            },
            dismissButton = { TextButton(onClick = { copyTarget = null }) { Text("Vazgeç") } }
        )
    }

    givenFor?.let { m ->
        val ago = ((System.currentTimeMillis() - m.lastGivenAt) / 60_000).coerceAtLeast(0)
        val agoText = if (ago >= 60) "${ago / 60} sa ${ago % 60} dk" else "$ago dk"
        AlertDialog(
            onDismissRequest = { givenFor = null },
            title = { Text("Tekrar verildi mi?") },
            text = {
                Text(
                    "${m.name} için son doz $agoText önce (${fmtDay(m.lastGivenAt)}) verilmiş. " +
                        "Yanlışlıkla basmış olabilirsin. Yine de yeni doz olarak kaydedilsin mi? " +
                        "Sonraki alarm şu andan ${m.intervalHours} saat sonraya kurulur."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Actions.given(ctx, m.id)
                    givenFor = null
                    refresh()
                }) { Text("Evet, tekrar verdim") }
            },
            dismissButton = { TextButton(onClick = { givenFor = null }) { Text("Vazgeç") } }
        )
    }

    finishFor?.let { m ->
        AlertDialog(
            onDismissRequest = { finishFor = null },
            title = { Text("İlaç bitti mi?") },
            text = {
                Text(
                    m.name + (if (m.child.isBlank()) "" else " (${m.child})") +
                        " için alarm kalıcı olarak iptal edilecek ve bir daha çalmayacak."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Actions.finish(ctx, m.id)
                    finishFor = null
                    refresh()
                }) { Text("Evet, bitti", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { finishFor = null }) { Text("Vazgeç") } }
        )
    }

    historyFor?.let { m ->
        HistoryDialog(m = m, onDismiss = { historyFor = null })
    }

    deleteFor?.let { m ->
        AlertDialog(
            onDismissRequest = { deleteFor = null },
            title = { Text("Silinsin mi?") },
            text = { Text("${m.name} listeden tamamen silinecek.") },
            confirmButton = {
                TextButton(onClick = {
                    Actions.delete(ctx, m.id)
                    deleteFor = null
                    refresh()
                }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteFor = null }) { Text("Vazgeç") } }
        )
    }
}

@Composable
fun Header(active: List<Medicine>, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    val dark = when (ThemeState.mode) {
        1 -> false
        2 -> true
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    val next = active.filter { it.alarmOn && it.nextAt > 0 }.minByOrNull { it.nextAt }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0E7C86), Color(0xFF14A3A8))))
            .padding(16.dp)
    ) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f))
                .clickable {
                    val next = if (dark) 1 else 2
                    Prefs.setTheme(ctx, next)
                    ThemeState.mode = next
                },
            contentAlignment = Alignment.Center
        ) { Text(if (dark) "☀️" else "🌙", fontSize = 18.sp) }
        Column {
            Text("İlaç Takip", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            val line = if (next != null) {
                val who = if (next.child.isBlank()) "" else " · ${next.child}"
                "Sıradaki: ${next.name}$who · ${fmtDay(next.nextAt)}"
            } else {
                "Kurulu alarm yok"
            }
            Text(line, color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun Avatar(m: Medicine, dim: Boolean = false) {
    val label = (m.child.ifBlank { m.name }).first().uppercase()
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(colorFor(m.child.ifBlank { m.name }).copy(alpha = if (dim) 0.45f else 1f)),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    }
}

@Composable
fun MedCard(
    m: Medicine,
    now: Long,
    onGiven: () -> Unit,
    onSetAlarm: () -> Unit,
    onAlarmOff: () -> Unit,
    onFinish: () -> Unit,
    onHistory: () -> Unit,
    onCopy: () -> Unit,
) {
    val pending = m.pendingSince > 0
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Avatar(m)
                Column(Modifier.weight(1f)) {
                    Text(m.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    val who = if (m.child.isBlank()) "" else "${m.child} için · "
                    Text(
                        "$who${m.intervalHours} saatte bir",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (m.startDate > 0 || m.note.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (m.startDate > 0) {
                        Text(
                            "Başlangıç: ${fmtDate(m.startDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (m.note.isNotBlank()) {
                        Text(
                            "Not: ${m.note}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Durum + alarm anahtarı
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (pending) MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        when {
                            pending -> Text(
                                "⏰ İlaç saati geldi · verildi mi?",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            m.alarmOn -> {
                                Text(
                                    "Alarm: ${fmtDay(m.nextAt)}",
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    fmtRemaining(m.nextAt - now),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            else -> Text(
                                "Alarm kapalı",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        if (m.lastGivenAt > 0) {
                            Text(
                                "Son verilen: ${fmtDay(m.lastGivenAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (pending) MaterialTheme.colorScheme.onTertiaryContainer
                                else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    Switch(
                        checked = m.alarmOn,
                        onCheckedChange = { if (it) onSetAlarm() else onAlarmOff() }
                    )
                }
            }

            Button(
                onClick = onGiven,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("İlacı verdim ✓", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onSetAlarm,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) { Text(if (m.alarmOn) "Saati değiştir" else "Alarm kur") }
                OutlinedButton(
                    onClick = onFinish,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("İlaç bitti") }
            }
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = onHistory, modifier = Modifier.weight(1f)) { Text("Geçmiş ve notlar") }
                TextButton(onClick = onCopy, modifier = Modifier.weight(1f)) { Text("Başka çocuğa ekle") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedSheet(
    m: Medicine,
    now: Long,
    onDismiss: () -> Unit,
    onGiven: () -> Unit,
    onSetAlarm: () -> Unit,
    onAlarmOff: () -> Unit,
    onFinish: () -> Unit,
    onHistory: () -> Unit,
    onCopy: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            MedCard(m, now, onGiven, onSetAlarm, onAlarmOff, onFinish, onHistory, onCopy)
        }
    }
}

@Composable
fun DoneCard(m: Medicine, onRestart: () -> Unit, onDelete: () -> Unit, onHistory: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Avatar(m, dim = true)
            Column(Modifier.weight(1f)) {
                Text(m.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    (if (m.child.isBlank()) "" else "${m.child} · ") +
                        (if (m.finishedAt > 0) "Bitti: ${fmtDay(m.finishedAt)}" else "Bitti"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (m.startDate > 0) {
                    Text(
                        "Başlangıç: ${fmtDate(m.startDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TextButton(onClick = onHistory) { Text("Geçmiş") }
            TextButton(onClick = onRestart) { Text("Yeniden") }
            TextButton(onClick = onDelete) { Text("Sil", color = MaterialTheme.colorScheme.error) }
        }
    }
}

// ---------- Diyaloglar ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDialog(
    children: List<String>,
    presetChild: String = "",
    onDismiss: () -> Unit,
    onSave: (String, String, Int, Pair<Int, Int>?, Long?, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var child by remember { mutableStateOf(presetChild) }
    var kids by remember { mutableStateOf(children) }
    var newChild by remember { mutableStateOf(false) }
    var hours by remember { mutableIntStateOf(4) }
    var time by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var pick by remember { mutableStateOf(false) }
    var startDate by remember { mutableStateOf<Long?>(null) }
    var pickDate by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val field = RoundedCornerShape(16.dp)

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
            Text("Yeni ilaç", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("İlaç adı") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                placeholder = { Text("Örn. Parol") },
                singleLine = true,
                shape = field,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Kime veriliyor?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                kids.forEach { k ->
                    FilterChip(
                        selected = child.equals(k, ignoreCase = true),
                        onClick = { child = if (child.equals(k, ignoreCase = true)) "" else k },
                        label = { Text(k) }
                    )
                }
                FilterChip(selected = false, onClick = { newChild = true }, label = { Text("＋ Çocuk ekle") })
            }
            if (kids.isEmpty()) {
                Text(
                    "Henüz çocuk yok. \"Çocuk ekle\" ile profil oluştur; istersen boş bırakabilirsin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text("Kaç saatte bir?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(2, 4, 6, 8, 12, 24).forEach { h ->
                    FilterChip(selected = hours == h, onClick = { hours = h }, label = { Text("$h saat") })
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                FilledTonalIconButton(onClick = { if (hours > 1) hours-- }) { Text("−", fontSize = 22.sp) }
                Text("$hours saatte bir", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                FilledTonalIconButton(onClick = { if (hours < 24) hours++ }) { Text("+", fontSize = 22.sp) }
            }

            FilledTonalButton(
                onClick = { pick = true },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = field
            ) {
                val t = time
                Text(
                    if (t != null) "⏰  İlk alarm: %02d:%02d".format(t.first, t.second)
                    else "⏰  İlk alarm saatini seç"
                )
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Hızlı alarm:", style = MaterialTheme.typography.labelLarge)
                listOf("Hemen" to 1, "+30 dk" to 30, "+1 sa" to 60, "+2 sa" to 120).forEach { (label, mins) ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            val c = Calendar.getInstance()
                            c.add(Calendar.MINUTE, mins)
                            time = c.get(Calendar.HOUR_OF_DAY) to c.get(Calendar.MINUTE)
                        },
                        label = { Text(label) }
                    )
                }
            }
            FilledTonalButton(
                onClick = { pickDate = true },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = field
            ) {
                val d = startDate
                Text(if (d != null) "📅  Başlama: ${fmtDate(d)}" else "📅  İlaca başlama tarihi")
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Not (isteğe bağlı)") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                placeholder = { Text("Örn. Ateş için, yemekten sonra") },
                minLines = 2,
                shape = field,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                enabled = name.isNotBlank(),
                onClick = { onSave(name.titleTr(), child.titleTr(), hours, time, startDate, note.trim()) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(18.dp)
            ) { Text("İlacı ekle", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
        }
    }

    if (newChild) {
        val ctx2 = LocalContext.current
        ChildEditSheet(
            initial = null,
            onDismiss = { newChild = false },
            onSave = { n, age, weight, sick, note ->
                ChildStore.add(ctx2, n, age, weight, sick, note)
                kids = kids + n
                child = n
                newChild = false
            }
        )
    }

    if (pickDate) {
        DateDialog(
            onDismiss = { pickDate = false },
            onConfirm = { startDate = it; pickDate = false }
        )
    }
    if (pick) {
        val t = time
        TimeDialog(
            initialH = t?.first ?: 10,
            initialM = t?.second ?: 0,
            onDismiss = { pick = false },
            onConfirm = { h, m -> time = h to m; pick = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(initialH: Int, initialM: Int, onDismiss: () -> Unit, onConfirm: (Int, Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = initialH, initialMinute = initialM, is24Hour = true)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.padding(horizontal = 12.dp).widthIn(max = 380.dp)
        ) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Alarm saati",
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    style = MaterialTheme.typography.titleMedium
                )
                TimePicker(state = state)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("İptal") }
                    TextButton(onClick = { onConfirm(state.hour, state.minute) }) { Text("Tamam") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(onDismiss: () -> Unit, onConfirm: (Long?) -> Unit) {
    val state = rememberDatePickerState()
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onConfirm(state.selectedDateMillis) }) { Text("Tamam") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("İptal") } }
    ) {
        DatePicker(state = state)
    }
}

@Composable
fun HistoryDialog(m: Medicine, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val entries = remember(m) { History.forMed(ctx, m.id) }
    val given = entries.count { it.type == "given" }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(m.name + (if (m.child.isBlank()) "" else " · ${m.child}")) },
        text = {
            Column(
                Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (m.startDate > 0) Text("Başlangıç: ${fmtDate(m.startDate)}")
                if (m.finishedAt > 0) Text("Bitiş: ${fmtDay(m.finishedAt)}")
                if (m.note.isNotBlank()) Text("Not: ${m.note}")
                Text("Toplam verilen doz: $given", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                if (entries.isEmpty()) {
                    Text("Henüz kayıt yok.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                entries.forEach { e ->
                    Text(
                        (if (e.type == "given") "✓ Verildi" else "■ Bitti") + " · " + fmtDay(e.at),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
    )
}

private fun dayLabel(ms: Long): String {
    val diff = Math.round((startOfDay(ms) - startOfDay(System.currentTimeMillis())) / 86_400_000.0).toInt()
    return when (diff) {
        0 -> "Bugün"
        -1 -> "Dün"
        else -> SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(Date(ms))
    }
}

@Composable
fun HistoryTab() {
    val ctx = LocalContext.current
    var meds by remember { mutableStateOf(Store.load(ctx)) }
    var entries by remember { mutableStateOf(History.all(ctx)) }
    LaunchedEffect(Unit) {
        while (true) {
            meds = Store.load(ctx)
            entries = History.all(ctx)
            delay(3000)
        }
    }
    var filter by remember { mutableStateOf<String?>(null) }
    val byId = meds.associateBy { it.id }
    val children = meds.map { it.child }.filter { it.isNotBlank() }.distinct()
    val rows = entries
        .filter { e -> byId[e.medId]?.let { filter == null || it.child == filter } ?: false }
        .sortedByDescending { it.at }
    val todayStart = startOfDay(System.currentTimeMillis())
    val todayCount = rows.count { it.type == "given" && it.at >= todayStart }
    val groups = rows.groupBy { dayLabel(it.at) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Geçmiş", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Bugün $todayCount doz verildi",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (children.isNotEmpty()) {
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("Hepsi") })
                    children.forEach { c ->
                        FilterChip(selected = filter == c, onClick = { filter = c }, label = { Text(c) })
                    }
                }
            }
        }
        if (rows.isEmpty()) {
            item {
                Text(
                    "Henüz kayıt yok. İlaç verdikçe burada listelenir.",
                    modifier = Modifier.padding(vertical = 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        groups.forEach { (day, list) ->
            item {
                Text(
                    day,
                    modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(list) { e ->
                val m = byId[e.medId]
                if (m != null) HistoryRow(e, m)
            }
        }
    }
}

@Composable
fun HistoryRow(e: HistoryEntry, m: Medicine) {
    val given = e.type == "given"
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (given) Color(0xFF2E9E6B) else Color(0xFFE76F51)),
                contentAlignment = Alignment.Center
            ) {
                Text(if (given) "✓" else "■", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f)) {
                Text(m.name, fontWeight = FontWeight.SemiBold)
                Text(
                    (if (m.child.isBlank()) "" else "${m.child} · ") + (if (given) "Verildi" else "İlaç bitti"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(e.at)),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
