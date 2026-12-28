package com.ilactakip.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Kilit ekranında ve diğer uygulamaların üzerinde açılan tam ekran alarm. */
class AlarmActivity : ComponentActivity() {
    private var medId by mutableIntStateOf(-1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        medId = intent.getIntExtra(EXTRA_ID, -1)
        setContent {
            IlacTheme { AlarmScreen(medId) { finish() } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        medId = intent.getIntExtra(EXTRA_ID, -1)
    }
}

private fun isWaiting(m: Medicine): Boolean =
    if (m.id == 0) AlarmService.isActive(0) else m.pendingSince > 0 && !m.finished

/**
 * Alarm ekranında gösterilecek ilaçlar: cevap bekleyenlerin hepsi + bu ekranda az önce işaretlenenler.
 * Sıra korunur ve işaretlenen satır yerinde kalır; satırlar kayıp yanlış ilaca basılmasın.
 */
fun alarmMeds(c: Context, id: Int, shown: List<Medicine>, openedAt: Long): List<Medicine> {
    if (id == 0) return listOf(Medicine(0, "Test alarmı", "", 4))
    val visible = Store.load(c).filter {
        isWaiting(it) || (it.finished && it.finishedAt >= openedAt) || (!it.finished && it.lastGivenAt >= openedAt)
    }
    val byId = visible.associateBy { it.id }
    val shownIds = shown.map { it.id }.toSet()
    return shown.mapNotNull { byId[it.id] } + visible.filter { it.id !in shownIds && isWaiting(it) }
}

@Composable
fun AlarmScreen(id: Int, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val openedAt = remember { System.currentTimeMillis() }
    var now by remember { mutableLongStateOf(openedAt) }
    var meds by remember { mutableStateOf(alarmMeds(ctx, id, emptyList(), openedAt)) }
    var finishFor by remember { mutableStateOf<Medicine?>(null) }
    var confirmAll by remember { mutableStateOf<List<Medicine>?>(null) }

    // Listeyi yeniler; cevap bekleyen ilaç kalmadıysa ekranı kapatır.
    fun refresh(): Boolean {
        now = System.currentTimeMillis()
        meds = alarmMeds(ctx, id, meds, openedAt)
        val open = meds.any { isWaiting(it) }
        if (!open) onClose()
        return open
    }

    fun give(list: List<Medicine>) {
        if (id == 0) {
            Actions.given(ctx, 0)
        } else {
            // Bu arada bildirimden işaretlenmiş olabilir; aynı dozu iki kez yazma.
            Actions.givenAll(ctx, list.map { it.id }.filter { i -> Store.get(ctx, i)?.let { isWaiting(it) } ?: false })
        }
        refresh()
    }

    LaunchedEffect(id) {
        while (refresh()) delay(1000)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF052F34), Color(0xFF0E7C86))))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(if (meds.size > 1) 20.dp else 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
            val single = meds.singleOrNull()
            if (single != null) {
                SingleMed(single, clock, Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()))
            } else {
                Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(12.dp))
                    Text(clock, color = Color.White.copy(alpha = 0.85f), fontSize = 22.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "💊 ${meds.count { isWaiting(it) }} ilacın vakti geldi",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        meds.forEach { m ->
                            AlarmRow(m, onGiven = { give(listOf(m)) }, onFinish = { finishFor = m })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (single != null || meds.count { isWaiting(it) } > 1) {
                    Button(
                        onClick = { if (single != null) give(listOf(single)) else confirmAll = meds.filter { isWaiting(it) } },
                        modifier = Modifier.fillMaxWidth().height(68.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0E7C86)
                        )
                    ) {
                        Text(
                            if (single != null) "İlacı verdim ✓" else "Hepsini verdim ✓",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        AlarmService.silence()
                        onClose()
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) {
                    Text("Sustur (sonra tekrar hatırlat)", fontSize = 16.sp)
                }
                if (single != null) {
                    TextButton(
                        onClick = { finishFor = single },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFFB4A8))
                    ) {
                        Text("İlaç bitti", fontSize = 16.sp)
                    }
                }
            }
        }
    }

    // Liste pencere açılırken sabitlenir; sonradan çalan ilaç yanlışlıkla "verildi" sayılmaz.
    confirmAll?.let { list ->
        AlertDialog(
            onDismissRequest = { confirmAll = null },
            title = { Text("Hepsi verildi mi?") },
            text = {
                Text(list.joinToString("\n") { "• " + it.name + (if (it.child.isBlank()) "" else " (${it.child})") })
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmAll = null
                    give(list)
                }) { Text("Evet, hepsini verdim") }
            },
            dismissButton = { TextButton(onClick = { confirmAll = null }) { Text("Vazgeç") } }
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
}

/** Tek ilaç çalarken büyük görünüm. */
@Composable
private fun SingleMed(m: Medicine, clock: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(12.dp))
        Text(clock, color = Color.White.copy(alpha = 0.85f), fontSize = 22.sp)
        Spacer(Modifier.height(18.dp))
        Box(
            Modifier.size(90.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text("💊", fontSize = 42.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text("İlaç vakti", color = Color.White.copy(alpha = 0.8f), fontSize = 18.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            m.name,
            color = Color.White,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        if (m.child.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text("${m.child} için", color = Color.White.copy(alpha = 0.9f), fontSize = 22.sp)
        }
    }
}

/** Aynı anda birden fazla ilaç çalarken her ilacın kendi satırı ve düğmeleri. */
@Composable
private fun AlarmRow(m: Medicine, onGiven: () -> Unit, onFinish: () -> Unit) {
    val waiting = isWaiting(m)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = if (waiting) 0.16f else 0.07f))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                m.name,
                color = Color.White.copy(alpha = if (waiting) 1f else 0.7f),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (m.child.isNotBlank()) {
                Text("${m.child} için", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
            }
        }
        if (waiting) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Button(
                    onClick = onGiven,
                    modifier = Modifier.height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0E7C86)
                    )
                ) {
                    Text("Verdim ✓", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = onFinish,
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFFB4A8))
                ) {
                    Text("İlaç bitti", fontSize = 14.sp)
                }
            }
        } else {
            Text(
                if (m.finished) "Bitti" else "✓ Verildi",
                color = Color(0xFF9BE7C4),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
