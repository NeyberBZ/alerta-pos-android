package com.alertaspos.app.data.model

import com.alertaspos.app.data.local.PagoAlertaEntity
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PagoAlertaDto(
    val id: String,
    @SerialName("evento_key") val eventoKey: String = "",
    val billetera: String,
    val monto: Double? = null,
    val remitente: String? = null,
    @SerialName("texto_raw") val textoRaw: String? = null,
    @SerialName("creado_en") val creadoEn: String = "",
) {
    fun toEntity(): PagoAlertaEntity = PagoAlertaEntity(
        id = id,
        eventoKey = eventoKey,
        billetera = billetera,
        monto = monto,
        remitente = remitente,
        textoRaw = textoRaw,
        creadoEn = creadoEn,
    )
}
