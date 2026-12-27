package com.alertaspos.app

import android.app.Application
import com.alertaspos.app.notifications.NotificacionPagoService

class AlertasPosApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificacionPagoService(this).crearCanalSiNoExiste()
    }
}
