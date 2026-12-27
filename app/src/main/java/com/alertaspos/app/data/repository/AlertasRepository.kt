package com.alertaspos.app.data.repository

import com.alertaspos.app.data.local.PagoAlertaDao
import com.alertaspos.app.data.local.PagoAlertaEntity
import com.alertaspos.app.data.model.CajeroDto
import com.alertaspos.app.data.model.PagoAlertaDto
import com.alertaspos.app.data.remote.SupabaseClientProvider
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json

class AlertasRepository(
    private val dao: PagoAlertaDao,
) {
    private val client = SupabaseClientProvider.client
    private val json = Json { ignoreUnknownKeys = true }

    fun observePagosLocales(limit: Int = 30): Flow<List<PagoAlertaEntity>> =
        dao.observeLatest(limit)

    suspend fun fetchCajerosActivos(): List<CajeroDto> =
        client.from("usuarios_pos")
            .select {
                filter {
                    eq("rol", "cajero")
                    eq("activo", true)
                }
                order("nombre", Order.ASCENDING)
            }
            .decodeList<CajeroDto>()

    suspend fun refreshPagosDesdeRemoto(limit: Int = 30) {
        val remotos = client.from("pagos_digitales_alertas")
            .select {
                order("creado_en", Order.DESCENDING)
                limit(limit.toLong())
            }
            .decodeList<PagoAlertaDto>()

        dao.upsertAll(remotos.map { it.toEntity() })
        dao.trimTo(limit)
    }

    suspend fun observarInsertsRealtime(
        onNuevoPago: suspend (PagoAlertaEntity) -> Unit,
        onStatus: (String) -> Unit,
    ) {
        val channelName = "pagos-digitales-android"
        val channel = client.channel(channelName)
        val inserts = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "pagos_digitales_alertas"
        }

        onStatus("Conectando...")
        channel.subscribe()
        onStatus("En vivo")

        inserts.collect { action ->
            val raw = action.record.toString()
            val dto = json.decodeFromString<PagoAlertaDto>(raw)
            val entity = dto.toEntity()
            dao.upsert(entity)
            dao.trimTo(30)
            onNuevoPago(entity)
        }
    }

    suspend fun desconectarRealtime() {
        runCatching {
            val ch = client.realtime.subscriptions["pagos-digitales-android"]
            if (ch != null) client.realtime.removeChannel(ch)
        }
    }
}
