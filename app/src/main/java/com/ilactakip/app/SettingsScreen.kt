package com.ilactakip.app

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.delay

fun hasNotif(c: Context) =
    Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

fun hasFullScreen(c: Context) =
    Build.VERSION.SDK_INT < 34 ||
        c.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

fun hasDnd(c: Context) =
    c.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

fun hasOverlay(c: Context) = Settings.canDrawOverlays(c)

fun hasBattery(c: Context) =
    c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)

/** Alarmın kilit ekranında/üstünde görünmesi için gereken izinler tamam mı? */
fun permsOk(c: Context) = hasNotif(c) && hasFullScreen(c) && hasOverlay(c) && Scheduler.canExact(c)

fun openSafe(c: Context, i: Intent) {
    try {
        c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        try {
            c.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }
}

private fun soundTitle(c: Context): String {
    val u = Prefs.soundUri(c) ?: return "Varsayılan alarm"
    return try {
        RingtoneManager.getRingtone(c, u)?.getTitle(c) ?: "Özel ses"
    } catch (e: Exception) {
        "Özel ses"
    }
}

@Composable
fun SettingsScreen(firstRun: Boolean, embedded: Boolean = false, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var section by remember { mutableStateOf(if (firstRun) "permissions" else "") }
    BackHandler(enabled = !firstRun) { if (section.isNotBlank()) section = "" else onDone() }

    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            tick++
        }
    }
    var vibrate by remember { mutableStateOf(Prefs.vibrate(ctx)) }
    var nag by remember { mutableIntStateOf(Prefs.nagMinutes(ctx)) }
    var soundKey by remember { mutableStateOf(Prefs.soundKey(ctx)) }
    DisposableEffect(Unit) { onDispose { Sounds.stopPreview() } }
    var theme by remember { mutableIntStateOf(Prefs.theme(ctx)) }
    var layoutSel by remember { mutableIntStateOf(Prefs.layout(ctx)) }
    var volume by remember { mutableIntStateOf(Prefs.volume(ctx)) }
    var boost by remember { mutableIntStateOf(Prefs.boost(ctx)) }
    var layoutMenu by remember { mutableStateOf(false) }
    var soundMenu by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) {
            openSafe(
                ctx,
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            )
        }
    }
    val soundLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val d = r.data
        if (r.resultCode == Activity.RESULT_OK && d != null) {
            val u = IntentCompat.getParcelableExtra(d, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            Prefs.setSoundKey(ctx, u?.toString())
            soundKey = Prefs.soundKey(ctx)
            Sounds.preview(ctx, soundKey)
        }
    }

    val notifOk = remember(tick) { hasNotif(ctx) }
    val fullOk = remember(tick) { hasFullScreen(ctx) }
    val overlayOk = remember(tick) { hasOverlay(ctx) }
    val batteryOk = remember(tick) { hasBattery(ctx) }
    val dndOk = remember(tick) { hasDnd(ctx) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(if (embedded) Modifier else Modifier.statusBarsPadding().navigationBarsPadding())
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!firstRun && section.isNotBlank()) TextButton(onClick = { section = ""; Sounds.stopPreview() }) { Text("‹ Ayarlar") }
            Text(
                if (firstRun) "İzinler" else when(section) { "permissions" -> "İzinler"; "appearance" -> "Görünüm"; "alarm" -> "Alarm ve ses"; else -> "Ayarlar" },
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = if (firstRun) 4.dp else 0.dp)
            )
        }
        if (firstRun) {
            Text(
                "Alarmın telefon kilitliyken ve başka uygulamalar açıkken de çalması için aşağıdaki izinleri ver. " +
                    "Kesin alarm izni kapalıysa hatırlatmalar gecikebilir; diğer izinler kapalıysa alarm ekranı kendiliğinden açılmayabilir.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!firstRun && section.isBlank()) {
            SettingsMenuRow("Alarm ve ses", "Zil sesi, titreşim ve tekrar süresi", "🔔") { section = "alarm" }
            val missing = listOf(notifOk, fullOk, overlayOk, batteryOk, dndOk, Scheduler.canExact(ctx)).count { !it }
            SettingsMenuRow("İzinler", if (missing == 0) "Tüm izinler açık" else "$missing izin eksik", "🛡") { section = "permissions" }
            SettingsMenuRow("Görünüm", "Tema ve ilaç ekranı düzeni", "◐") { section = "appearance" }
            OutlinedButton(onClick = { AlarmService.start(ctx, 0) }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Alarmı test et") }
        }
        if (section == "permissions") { PermissionCards() }

        if (section == "appearance") {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tema", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Sistem", 1 to "Açık", 2 to "Koyu").forEach { (v, label) ->
                        FilterChip(
                            selected = theme == v,
                            onClick = {
                                theme = v
                                Prefs.setTheme(ctx, v)
                                ThemeState.mode = v
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Text("İlaçlar ekranı düzeni", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                Box(Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { layoutMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(Layouts.all.firstOrNull { it.first == layoutSel }?.second ?: "Düzen seç")
                    }
                    DropdownMenu(expanded = layoutMenu, onDismissRequest = { layoutMenu = false }) {
                        Layouts.all.forEach { (id, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                layoutSel = id; Prefs.setLayout(ctx, id); layoutMenu = false
                            })
                        }
                    }
                }
            }
        }
        }

        if (section == "alarm") {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text(
                    "Alarm sesi",
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp)
                )
                val options: List<Pair<String?, String>> =
                    listOf<Pair<String?, String>>(null to "Varsayılan alarm (telefon)") +
                        Sounds.builtIn.map { ("raw:" + it.res) to it.label }
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    OutlinedButton(onClick = { soundMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(Sounds.label(ctx, soundKey))
                    }
                    DropdownMenu(expanded = soundMenu, onDismissRequest = { soundMenu = false }) {
                        options.forEach { (key, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                Prefs.setSoundKey(ctx, key)
                                soundKey = key
                                soundMenu = false
                                Sounds.preview(ctx, key)
                            })
                        }
                        DropdownMenuItem(text = { Text("Telefondaki diğer sesler…") }, onClick = {
                            soundMenu = false
                            soundLauncher.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Telefon sesleri")
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Sounds.uriFor(ctx, soundKey)))
                        })
                    }
                }
            }
        }
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Titreşim", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Switch(checked = vibrate, onCheckedChange = {
                        vibrate = it
                        Prefs.setVibrate(ctx, it)
                    })
                }
                Text("Alarm ses seviyesi: %$volume", fontWeight = FontWeight.SemiBold)
                Slider(
                    value = volume.toFloat(),
                    onValueChange = { volume = it.toInt() },
                    onValueChangeFinished = { Prefs.setVolume(ctx, volume) },
                    valueRange = 20f..100f
                )
                Text("Ekstra güçlendirme: %$boost (daha yüksek ses)", fontWeight = FontWeight.SemiBold)
                Slider(
                    value = boost.toFloat(),
                    onValueChange = { boost = it.toInt() },
                    onValueChangeFinished = { Prefs.setBoost(ctx, boost) },
                    valueRange = 0f..100f
                )
                Text(
                    "Cevap verilmezse her tekrarda alarm biraz daha yüksek çalar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("Cevap verilmezse tekrar hatırlat", fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(2, 5, 10, 15, 30).forEach { mnt ->
                        FilterChip(
                            selected = nag == mnt,
                            onClick = {
                                nag = mnt
                                Prefs.setNagMinutes(ctx, mnt)
                            },
                            label = { Text("$mnt dk") }
                        )
                    }
                }
            }
        }
        OutlinedButton(
            onClick = { AlarmService.start(ctx, 0) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp)
        ) { Text("Alarmı test et") }
        }

        if (firstRun) {
            Button(
                onClick = {
                    Prefs.setSetupDone(ctx)
                    onDone()
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(18.dp)
            ) { Text("Başla", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsMenuRow(title: String, description: String, glyph: String, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center) { Text(glyph, fontSize = 21.sp) }
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", fontSize = 24.sp)
        }
    }
}

@Composable
private fun SectionTitle(t: String) {
    Text(
        t,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun PermCard(title: String, desc: String, ok: Boolean, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (ok) Color(0xFF2E9E6B) else Color(0xFFE76F51)),
                contentAlignment = Alignment.Center
            ) {
                Text(if (ok) "✓" else "!", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!ok) {
                Button(onClick = onClick, shape = RoundedCornerShape(12.dp)) { Text("İzin ver") }
            }
        }
    }
}

/** Beş izin kartı; her birinde "İzin ver" düğmesi ilgili izin ekranını açar. */
@Composable
fun PermissionCards() {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(800)
            tick++
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) {
            openSafe(
                ctx,
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            )
        }
    }
    val pkg = Uri.parse("package:${ctx.packageName}")
    val notifOk = remember(tick) { hasNotif(ctx) }
    val fullOk = remember(tick) { hasFullScreen(ctx) }
    val overlayOk = remember(tick) { hasOverlay(ctx) }
    val dndOk = remember(tick) { hasDnd(ctx) }
    val batteryOk = remember(tick) { hasBattery(ctx) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PermCard("Kesin alarm izni", "Kapalıysa yeni saatli plan kurulamaz; eski alarmlar gecikebilir.", remember(tick) { Scheduler.canExact(ctx) }) {
            if (Build.VERSION.SDK_INT >= 31) openSafe(ctx, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg))
        }
        PermCard("Bildirim izni", "Alarm bildirimini ve düğmelerini gösterir.", notifOk) {
            if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        PermCard("Tam ekran bildirim", "Telefon kilitliyken alarm ekranı kendiliğinden açılır.", fullOk) {
            openSafe(ctx, Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", pkg))
        }
        PermCard("Diğer uygulamaların üzerinde göster", "Başka bir uygulama açıkken de alarm ekranı üstte belirir.", overlayOk) {
            openSafe(ctx, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg))
        }
        PermCard("Rahatsız Etme modunu aş", "Rahatsız Etme açıkken de alarm çalsın.", dndOk) {
            openSafe(ctx, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }
        PermCard("Pil kısıtlaması yok", "Telefon uykudayken alarmın kaçmaması için.", batteryOk) {
            openSafe(ctx, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg))
        }
    }
}

/** Açılışta eksik izin varsa gösterilen ekran: kullanıcı kartlardaki "İzin ver"e basar. */
@Composable
fun PermissionScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(800)
            tick++
        }
    }
    val allOk = remember(tick) {
        permsOk(ctx) && hasDnd(ctx) && hasBattery(ctx)
    }
    val requiredOk = remember(tick) { permsOk(ctx) }
    LaunchedEffect(allOk) { if (allOk) onDone() }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("İzinler", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(
            "Alarmın kilit ekranında ve başka uygulamaların üzerinde de çalışması için her izinin yanındaki " +
                "\"İzin ver\" düğmesine bas, açılan ekranda izni aç ve geri dön. Hepsi yeşil olunca uygulama açılır.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PermissionCards()
        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(18.dp)
        ) { Text(if (requiredOk) "Devam et" else "Şimdilik geç", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(16.dp))
    }
}
