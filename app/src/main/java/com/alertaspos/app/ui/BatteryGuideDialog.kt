package com.alertaspos.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
fun BatteryGuideDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Batería e inicio automático") },
        text = {
            Text(
                "En Xiaomi/HyperOS, Samsung o similares:\n" +
                    "1. Cambia Batería de Payme a 'Sin restricciones'.\n" +
                    "2. Activa 'Inicio automático' en segundo plano.\n" +
                    "3. Bloquea la app en Recientes si el equipo cierra procesos.",
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    runCatching { context.startActivity(intent) }
                    onDismiss()
                },
            ) {
                Text("Ajustes batería")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        },
    )
}
