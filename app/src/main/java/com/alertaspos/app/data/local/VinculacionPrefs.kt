package com.alertaspos.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "alertas_pos_prefs")

data class CajeroVinculado(
    val id: String,
    val nombre: String,
)

class VinculacionPrefs(private val context: Context) {
    private val keyId = stringPreferencesKey("cajero_id")
    private val keyNombre = stringPreferencesKey("cajero_nombre")
    private val keyServicioFondo = booleanPreferencesKey("servicio_segundo_plano")

    val cajeroVinculado: Flow<CajeroVinculado?> = context.dataStore.data.map { prefs ->
        val id = prefs[keyId]
        val nombre = prefs[keyNombre]
        if (!id.isNullOrBlank() && !nombre.isNullOrBlank()) {
            CajeroVinculado(id = id, nombre = nombre)
        } else {
            null
        }
    }

    val servicioSegundoPlano: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[keyServicioFondo] ?: false
    }

    suspend fun vincular(id: String, nombre: String) {
        context.dataStore.edit { prefs ->
            prefs[keyId] = id
            prefs[keyNombre] = nombre
        }
    }

    suspend fun setServicioSegundoPlano(activo: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[keyServicioFondo] = activo
        }
    }

    suspend fun desvincular() {
        context.dataStore.edit { prefs ->
            prefs.remove(keyId)
            prefs.remove(keyNombre)
        }
    }
}
