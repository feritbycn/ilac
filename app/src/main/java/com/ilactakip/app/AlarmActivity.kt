package com.ilactakip.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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

@Composable
fun AlarmScreen(id: Int, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirm by remember { mutableStateOf(false) }
    val m = if (id == 0) Medicine(0, "Test alarmı", "", 4) else Store.get(ctx, id)

    LaunchedEffect(id) {
        while (true) {
            delay(1500)
            now = System.currentTimeMillis()
            val alive = if (id == 0) AlarmService.isActive(0)
            else Store.get(ctx, id)?.let { it.pendingSince > 0 && !it.finished } ?: false
            if (!alive) {
                onClose()
                break
            }
        }
    }

    if (m == null) {
        onClose()
        return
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
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(12.dp))
                Text(
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 22.sp
                )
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

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        Actions.given(ctx, id)
                        onClose()
                    },
                    modifier = Modifier.fillMaxWidth().height(68.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0E7C86)
                    )
                ) {
                    Text("İlacı verdim ✓", fontSize = 20.sp, fontWeight = FontWeight.Bold)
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
                TextButton(
                    onClick = { confirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFFB4A8))
                ) {
                    Text("İlaç bitti", fontSize = 16.sp)
                }
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("İlaç bitti mi?") },
            text = { Text("Bu ilaç için alarm kalıcı olarak iptal edilecek ve bir daha çalmayacak.") },
            confirmButton = {
                TextButton(onClick = {
                    Actions.finish(ctx, id)
                    confirm = false
                    onClose()
                }) { Text("Evet, bitti", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Vazgeç") } }
        )
    }
}
