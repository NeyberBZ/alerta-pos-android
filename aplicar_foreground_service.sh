#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="${1:-.}"
MANIFEST="$ROOT_DIR/app/src/main/AndroidManifest.xml"
PKG_DIR="$ROOT_DIR/app/src/main/java/com/alertaspos/app"
PREFS_FILE="$PKG_DIR/data/local/VinculacionPrefs.kt"
SERVICE_FILE="$PKG_DIR/notifications/RealtimeForegroundService.kt"
VM_FILE="$PKG_DIR/ui/AlertasViewModel.kt"
SCREEN_FILE="$PKG_DIR/ui/AlertasScreen.kt"
MAIN_FILE="$PKG_DIR/MainActivity.kt"

for f in "$MANIFEST" "$PREFS_FILE" "$VM_FILE" "$SCREEN_FILE" "$MAIN_FILE"; do
  if [ ! -f "$f" ]; then
    echo "No se encontró: $f" >&2
    exit 1
  fi
done

# 1. Crear RealtimeForegroundService.kt
cat <<'EOT' > "$SERVICE_FILE"
package com.alertaspos.app.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.alertaspos.app.MainActivity
import com.alertaspos.app.data.local.AlertasDatabase
import com.alertaspos.app.data.repository.AlertasRepository
import com.alertaspos.app.util.SoundPlayer
import java.util.Collections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class RealtimeForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var streamJob: Job? = null

    private val repository by lazy {
        AlertasRepository(AlertasDatabase.create(this).pagoAlertaDao())
    }
    private val alertaNotif by lazy { NotificacionPagoService(this) }

    override fun onCreate() {
        super.onCreate()
        crearCanalServicio()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            detenerServicio()
            return START_NOT_STICKY
        }

        val notif = construirNotificacionServicio("Escuchando pagos en vivo")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIF_ID, notif)
        }

        iniciarEscuchaRealtime()
        return START_STICKY
    }

    private fun iniciarEscuchaRealtime() {
        streamJob?.cancel()
        streamJob = scope.launch {
            runCatching { repository.refreshPagosDesdeRemoto(30) }
            while (true) {
                try {
                    repository.observarInsertsRealtime(
                        onNuevoPago = { pago ->
                            if (marcarYComprobarNuevo(pago.id)) {
                                SoundPlayer.sonarCampanaPrueba()
                                alertaNotif.mostrarAlertaPago(pago)
                            }
                        },
                        onStatus = { estado ->
                            actualizarNotificacion("Realtime: $estado")
                        },
                    )
                } catch (_: Exception) {
                    actualizarNotificacion("Reconectando Realtime...")
                    delay(5_000)
                }
            }
        }
    }

    private fun actualizarNotificacion(texto: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIF_ID, construirNotificacionServicio(texto))
    }

    private fun construirNotificacionServicio(texto: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            this,
            9001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, RealtimeForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val pendingStop = PendingIntent.getService(
            this,
            9002,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_SERVICE_ID)
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setContentTitle("Alertas POS activo")
            .setContentText(texto)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingOpen)
            .addAction(0, "Detener", pendingStop)
            .build()
    }

    private fun crearCanalServicio() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_SERVICE_ID,
            "Conexión en vivo POS",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Mantiene la conexión de alertas activa con pantalla bloqueada"
            setShowBadge(false)
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    private fun detenerServicio() {
        streamJob?.cancel()
        scope.launch { repository.desconectarRealtime() }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        streamJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_SERVICE_ID = "alertas_pos_foreground_service"
        const val NOTIF_ID = 7701
        const val ACTION_STOP = "com.alertaspos.app.action.STOP_REALTIME_SERVICE"

        private val idsRecientes: MutableSet<String> =
            Collections.newSetFromMap(object : LinkedHashMap<String, Boolean>(100, 0.75f, false) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean =
                    size > 100
            })

        fun marcarYComprobarNuevo(id: String): Boolean = synchronized(idsRecientes) {
            idsRecientes.add(id)
        }

        fun start(context: Context) {
            val intent = Intent(context, RealtimeForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, RealtimeForegroundService::class.java).apply {
                    action = ACTION_STOP
                },
            )
        }
    }
}
EOT

# 2. Actualizar AndroidManifest.xml, VinculacionPrefs.kt, AlertasViewModel.kt, AlertasScreen.kt y MainActivity.kt
python3 - <<'PY'
from pathlib import Path

root = Path(".")

# AndroidManifest.xml
manifest_path = root / "app/src/main/AndroidManifest.xml"
m = manifest_path.read_text(encoding="utf-8")
perm_fg = '<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />'
perm_ds = '<uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />'
if perm_fg not in m:
    m = m.replace(
        '<uses-permission android:name="android.permission.WAKE_LOCK" />',
        f'<uses-permission android:name="android.permission.WAKE_LOCK" />\n    {perm_fg}\n    {perm_ds}',
    )
svc_block = """        <service
            android:name=".notifications.RealtimeForegroundService"
            android:exported="false"
            android:foregroundServiceType="dataSync" />
"""
if "RealtimeForegroundService" not in m:
    m = m.replace("    </application>", f"{svc_block}\n    </application>")
manifest_path.write_text(m, encoding="utf-8")

# VinculacionPrefs.kt
prefs_path = root / "app/src/main/java/com/alertaspos/app/data/local/VinculacionPrefs.kt"
p = prefs_path.read_text(encoding="utf-8")
if "booleanPreferencesKey" not in p:
    p = p.replace(
        "import androidx.datastore.preferences.core.edit",
        "import androidx.datastore.preferences.core.booleanPreferencesKey\nimport androidx.datastore.preferences.core.edit",
    )
if "servicioSegundoPlano" not in p:
    p = p.replace(
        '    private val keyNombre = stringPreferencesKey("cajero_nombre")',
        '    private val keyNombre = stringPreferencesKey("cajero_nombre")\n    private val keyServicioFondo = booleanPreferencesKey("servicio_segundo_plano")',
    )
    p = p.replace(
        "    suspend fun desvincular() {",
        """    val servicioSegundoPlano: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[keyServicioFondo] ?: false
    }

    suspend fun setServicioSegundoPlano(activo: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[keyServicioFondo] = activo
        }
    }

    suspend fun desvincular() {""",
    )
prefs_path.write_text(p, encoding="utf-8")

# AlertasViewModel.kt
vm_path = root / "app/src/main/java/com/alertaspos/app/ui/AlertasViewModel.kt"
vm = vm_path.read_text(encoding="utf-8")
if "RealtimeForegroundService" not in vm:
    vm = vm.replace(
        "import com.alertaspos.app.notifications.NotificacionPagoService",
        "import com.alertaspos.app.notifications.NotificacionPagoService\nimport com.alertaspos.app.notifications.RealtimeForegroundService",
    )
    vm = vm.replace(
        "    val error: String? = null,\n)",
        "    val error: String? = null,\n    val servicioSegundoPlano: Boolean = false,\n)",
    )
    vm = vm.replace(
        "        prefs.cajeroVinculado,\n        repository.observePagosLocales(30),",
        "        prefs.cajeroVinculado,\n        prefs.servicioSegundoPlano,\n        repository.observePagosLocales(30),",
    )
    vm = vm.replace(
        "        val vinculado = values[1] as CajeroVinculado?\n        @Suppress(\"UNCHECKED_CAST\")\n        val pagos = values[2] as List<PagoAlertaEntity>\n        val banner = values[3] as PagoAlertaEntity?\n        val estado = values[4] as String\n        val cargando = values[5] as Boolean\n        val error = values[6] as String?",
        "        val vinculado = values[1] as CajeroVinculado?\n        val servicioFondo = values[2] as Boolean\n        @Suppress(\"UNCHECKED_CAST\")\n        val pagos = values[3] as List<PagoAlertaEntity>\n        val banner = values[4] as PagoAlertaEntity?\n        val estado = values[5] as String\n        val cargando = values[6] as Boolean\n        val error = values[7] as String?",
    )
    vm = vm.replace(
        "            error = error,\n        )",
        "            error = error,\n            servicioSegundoPlano = servicioFondo,\n        )",
    )
    vm = vm.replace(
        "    fun probarSonido() {",
        """    fun toggleServicioSegundoPlano(activar: Boolean) {
        viewModelScope.launch {
            prefs.setServicioSegundoPlano(activar)
            val ctx = getApplication<Application>()
            if (activar) {
                RealtimeForegroundService.start(ctx)
            } else {
                RealtimeForegroundService.stop(ctx)
                reconectarYRefrescar()
            }
        }
    }

    fun probarSonido() {""",
    )
    vm = vm.replace(
        """                            if (enSegundoPlano) {
                                notifService.mostrarAlertaPago(pago)
                            }""",
        """                            if (enSegundoPlano && RealtimeForegroundService.marcarYComprobarNuevo(pago.id)) {
                                notifService.mostrarAlertaPago(pago)
                            }""",
    )
vm_path.write_text(vm, encoding="utf-8")

# AlertasScreen.kt
sc_path = root / "app/src/main/java/com/alertaspos/app/ui/AlertasScreen.kt"
sc = sc_path.read_text(encoding="utf-8")
if "Switch" not in sc:
    sc = sc.replace(
        "import androidx.compose.material3.TopAppBar",
        "import androidx.compose.material3.Switch\nimport androidx.compose.material3.TopAppBar",
    )
if "onToggleServicioFondo" not in sc:
    sc = sc.replace(
        "    onAbrirGuiaBateria: () -> Unit,\n)",
        "    onAbrirGuiaBateria: () -> Unit,\n    onToggleServicioFondo: (Boolean) -> Unit,\n)",
    )
    sc = sc.replace(
        """                        if (state.cajeroVinculado != null) {
                            OutlinedButton(
                                onClick = onDesvincular,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.LinkOff, contentDescription = null)
                                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                                Text("Desvincular cajero (conserva historial)")
                            }
                        }""",
        """                        if (state.cajeroVinculado != null) {
                            OutlinedButton(
                                onClick = onDesvincular,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.LinkOff, contentDescription = null)
                                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                                Text("Desvincular cajero (conserva historial)")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Mantener vivo con pantalla bloqueada", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text("Servicio en primer plano (HyperOS)", style = MaterialTheme.typography.labelSmall)
                            }
                            Switch(
                                checked = state.servicioSegundoPlano,
                                onCheckedChange = onToggleServicioFondo,
                            )
                        }""",
    )
sc_path.write_text(sc, encoding="utf-8")

# MainActivity.kt
main_path = root / "app/src/main/java/com/alertaspos/app/MainActivity.kt"
mn = main_path.read_text(encoding="utf-8")
if "onToggleServicioFondo" not in mn:
    mn = mn.replace(
        "                    onAbrirGuiaBateria = { mostrarGuiaBateria = true },\n                )",
        "                    onAbrirGuiaBateria = { mostrarGuiaBateria = true },\n                    onToggleServicioFondo = viewModel::toggleServicioSegundoPlano,\n                )",
    )
main_path.write_text(mn, encoding="utf-8")
print("ForegroundService aplicado correctamente.")
PY
