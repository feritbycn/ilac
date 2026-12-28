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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
    var showPerms by remember { mutableStateOf(!permsOk(ctx)) }
    var tab by remember { mutableIntStateOf(0) }
    var addChild by remember { mutableStateOf("") }
    var prefill by remember { mutableStateOf("") }
    var refreshKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { ChildStore.syncFromMeds(ctx) }
    val openCatalog: (String, String) -> Unit = { person, drug ->
        addChild = person
        prefill = drug
        tab = 1
    }
    if (showPerms) {
        PermissionScreen(onDone = { showPerms = false })
    } else {
        BackHandler(enabled = tab != 0) { tab = 0; addChild = ""; prefill = "" }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                BottomBar(tab, onTab = { next ->
                    if (tab != next) { addChild = ""; prefill = "" }
                    tab = next
                })
            }
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad)) {
                when (tab) {
                    0 -> MainScreen(
                        refreshKey = refreshKey,
                        onSettings = { tab = 4 },
                        onAdd = { openCatalog("", "") },
                        onCopyToPerson = { openCatalog("", it.name) }
                    )
                    1 -> CatalogScreen(
                        presetPerson = addChild,
                        initialQuery = prefill,
                        onSaved = { refreshKey++; tab = 0; addChild = ""; prefill = "" },
                        onClearPerson = { addChild = "" },
                        onBack = { tab = if (addChild.isNotBlank()) 2 else 0; addChild = ""; prefill = "" },
                        onSettings = { tab = 4 }
                    )
                    2 -> ChildrenTab(
                        refreshKey = refreshKey,
                        onAddMed = { openCatalog(it, "") },
                        onCopyMed = { openCatalog("", it.name) },
                        onSettings = { tab = 4 }
                    )
                    3 -> HistoryTab()
                    else -> SettingsScreen(firstRun = false, embedded = true, onDone = { tab = 0 })
                }
            }
        }
    }
}

private data class NavDestination(val title: String, val icon: ImageVector)

@Composable
fun BottomBar(tab: Int, onTab: (Int) -> Unit) {
    val destinations = listOf(
        NavDestination("Bugün", Icons.Filled.Home),
        NavDestination("İlaçlar", Icons.Filled.List),
        NavDestination("Kişiler", Icons.Filled.Person),
        NavDestination("Geçmiş", Icons.Filled.DateRange),
        NavDestination("Ayarlar", Icons.Filled.Settings)
    )
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        destinations.forEachIndexed { index, destination ->
            NavigationBarItem(
                selected = tab == index,
                onClick = { onTab(index) },
                icon = { Icon(destination.icon, contentDescription = destination.title) },
                label = { Text(destination.title, fontSize = 10.sp, maxLines = 1) },
                alwaysShowLabel = true
            )
        }
    }
}

@Composable
fun MainScreen(
    refreshKey: Int,
    childFilter: String? = null,
    topContent: (@Composable () -> Unit)? = null,
    onSettings: () -> Unit,
    onAdd: () -> Unit,
    onCopyToPerson: (Medicine) -> Unit,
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
                bottom = pad.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                if (childFilter != null) topContent?.invoke() else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Bugün", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Text(SimpleDateFormat("d MMMM, EEEE", Locale("tr", "TR")).format(Date()), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = onAdd, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Yeni alarm")
                        }
                    }
                }
            }
            if (childFilter == null && (active.isEmpty() || layout in listOf(2, 4, 6, 7, 9))) {
                item { Header(active, onSettings) }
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
                            if (!Scheduler.canExact(ctx)) "⚠ Kesin alarm izni kapalı; hatırlatmalar gecikebilir. İzinleri aç →" else "⚠ Kilit ekranı alarm izinlerini tamamla →",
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
                        "Henüz ilaç planı yok. Katalogdan ilaç seçip alarm oluşturabilirsin.",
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
                        onRestart = { onCopyToPerson(m) },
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
                onFixed = { on ->
                    // Alarm kapalıysa sabitlenecek saat yok: önce saat seçtir.
                    if (on && !m.alarmOn) timeFor = m else { Actions.setFixed(ctx, m.id, on); refresh() }
                },
                onAlarmOff = { Actions.alarmOff(ctx, m.id); refresh() },
                onFinish = { finishFor = m },
                onHistory = { historyFor = m },
                onCopy = { openId = null; onCopyToPerson(m) },
                onDelete = { openId = null; deleteFor = m },
            )
        }
    }

    timeFor?.let { m ->
        val cal = Calendar.getInstance()
        if (plannedAt(m) > 0) cal.timeInMillis = plannedAt(m)
        var fixed by remember(m.id) { mutableStateOf(m.isFixed) }
        TimeDialog(
            initialH = if (m.isFixed) m.fixedMinute / 60 else cal.get(Calendar.HOUR_OF_DAY),
            initialM = if (m.isFixed) m.fixedMinute % 60 else cal.get(Calendar.MINUTE),
            extra = { FixedTimeCheck(fixed, canFixTime(m.intervalHours)) { fixed = it } },
            onDismiss = { timeFor = null },
            onConfirm = { h, min ->
                timeFor = null
                val restriction = CatalogStore.planBlockedReason(ctx, m)
                if (restriction != null) Toast.makeText(ctx, restriction, Toast.LENGTH_LONG).show()
                else if (!Scheduler.canExact(ctx)) {
                    Toast.makeText(ctx, "Önce Ayarlar > İzinler bölümünden kesin alarm iznini açın.", Toast.LENGTH_LONG).show()
                } else {
                    runCatching { Actions.setAlarm(ctx, m.id, nextOccurrence(h, min), fixed) }
                        .onFailure { Toast.makeText(ctx, "Alarm kurulamadı. Alarm izinlerini kontrol edin.", Toast.LENGTH_LONG).show() }
                }
                refresh()
            }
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
                        "Sonraki alarm: ${fmtDay(nextDoseAt(m, System.currentTimeMillis()))}."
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
            text = { Text("${m.name} adlı ilaç planı, alarmları ve geçmiş kayıtları kalıcı olarak silinecek. Katalogdaki ürün kaydı silinmez.") },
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
    val next = active.filter { it.alarmOn && it.nextAt > 0 }.minByOrNull { it.nextAt }
    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Sıradaki hatırlatma", style = MaterialTheme.typography.labelLarge)
            if (next != null) {
                Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(next.nextAt)), fontSize = 30.sp, fontWeight = FontWeight.Bold)
                // Aynı dakikada birden fazla ilaç varsa hepsini yaz.
                active.filter { it.alarmOn && it.nextAt > 0 && it.nextAt / 60_000 == next.nextAt / 60_000 }.forEach { m ->
                    Text(
                        m.name + (if (m.child.isBlank()) "" else " · ${m.child}"),
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(fmtDay(next.nextAt), style = MaterialTheme.typography.bodySmall)
            } else Text("Kurulu alarm yok", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
    onFixed: (Boolean) -> Unit,
    onAlarmOff: () -> Unit,
    onFinish: () -> Unit,
    onHistory: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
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
                        who + intervalText(m),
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

            FixedTimeCheck(m.isFixed, canFixTime(m.intervalHours), onFixed)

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
                TextButton(onClick = onHistory, modifier = Modifier.weight(1f)) { Text("Geçmiş") }
                TextButton(onClick = onCopy, modifier = Modifier.weight(1f)) { Text("Başka kişiye ekle") }
            }
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) { Text("İlaç planını sil") }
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
    onFixed: (Boolean) -> Unit,
    onAlarmOff: () -> Unit,
    onFinish: () -> Unit,
    onHistory: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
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
            MedCard(m, now, onGiven, onSetAlarm, onFixed, onAlarmOff, onFinish, onHistory, onCopy, onDelete)
        }
    }
}

@Composable
fun DoneCard(m: Medicine, onRestart: () -> Unit, onDelete: () -> Unit, onHistory: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Avatar(m, dim = true)
                Column(Modifier.weight(1f)) {
                    Text(m.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(listOf(m.child, if (m.finishedAt > 0) "Bitti: ${fmtDay(m.finishedAt)}" else "Bitti").filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onHistory, modifier = Modifier.weight(1f)) { Text("Geçmiş") }
                TextButton(onClick = onRestart, modifier = Modifier.weight(1f)) { Text("Yeniden") }
                TextButton(onClick = onDelete, modifier = Modifier.weight(1f)) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

// ---------- Diyaloglar ----------

/** "Saat sabit kalsın" kutucuğu: geç basılsa da alarm hep kurulan saatte çalar. */
@Composable
fun FixedTimeCheck(checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled) { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked && enabled, enabled = enabled, onCheckedChange = onChange)
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text("Saat sabit kalsın", fontWeight = FontWeight.SemiBold)
            Text(
                if (enabled) "Geç bassan da hep bu saatte çalar. Geç verilen dozdan sonra ara kısalır."
                else "Yalnızca 24 saatte bir (veya tam gün) aralıklarda kullanılır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(
    initialH: Int,
    initialM: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
    extra: @Composable () -> Unit = {},
) {
    val state = rememberTimePickerState(initialHour = initialH, initialMinute = initialM, is24Hour = true)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.padding(horizontal = 12.dp).widthIn(max = 380.dp)
        ) {
            Column(Modifier.padding(20.dp)) {
                Column(
                    // Küçük ekranda içerik kayar, Tamam düğmesi hep görünür.
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Alarm saati",
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        style = MaterialTheme.typography.titleMedium
                    )
                    extra()
                    Spacer(Modifier.height(8.dp))
                    TimePicker(state = state)
                }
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
fun DateDialog(onDismiss: () -> Unit, onConfirm: (Long?) -> Unit, initialDate: Long? = null) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialDate)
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
