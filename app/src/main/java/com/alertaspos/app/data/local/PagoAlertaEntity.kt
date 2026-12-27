package com.alertaspos.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "pagos_alerta",
    indices = [Index(value = ["creadoEn"])],
)
data class PagoAlertaEntity(
    @PrimaryKey val id: String,
    val eventoKey: String,
    val billetera: String,
    val monto: Double?,
    val remitente: String?,
    val textoRaw: String?,
    val creadoEn: String,
)
