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
            .setContentTitle("Payme activo")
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
            "Conexión en vivo Payme",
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
