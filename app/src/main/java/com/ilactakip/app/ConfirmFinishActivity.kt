package com.ilactakip.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton

/** Bildirimdeki "İlaç bitti" düğmesine basılınca açılan onay penceresi. */
class ConfirmFinishActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(EXTRA_ID, -1)
        val m = Store.get(this, id)
        if (m == null || m.finished) {
            finish()
            return
        }
        setContent {
            IlacTheme {
                AlertDialog(
                    onDismissRequest = { finish() },
                    title = { Text("İlaç bitti mi?") },
                    text = {
                        Text(
                            "${m.name}" + (if (m.child.isBlank()) "" else " (${m.child})") +
                                " için alarm kalıcı olarak iptal edilecek ve bir daha çalmayacak."
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            Actions.finish(this@ConfirmFinishActivity, id)
                            finish()
                        }) {
                            Text("Evet, bitti", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { finish() }) { Text("Vazgeç") }
                    }
                )
            }
        }
    }
}
