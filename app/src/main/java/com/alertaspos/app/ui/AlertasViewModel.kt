package com.alertaspos.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alertaspos.app.data.local.AlertasDatabase
import com.alertaspos.app.data.local.CajeroVinculado
import com.alertaspos.app.data.local.PagoAlertaEntity
import com.alertaspos.app.data.local.VinculacionPrefs
import com.alertaspos.app.data.model.CajeroDto
import com.alertaspos.app.data.repository.AlertasRepository
import com.alertaspos.app.notifications.NotificacionPagoService
import com.alertaspos.app.notifications.RealtimeForegroundService
import com.alertaspos.app.util.NetworkMonitor
import com.alertaspos.app.util.SoundPlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AlertasUiState(
    val cajeros: List<CajeroDto> = emptyList(),
    val cajeroVinculado: CajeroVinculado? = null,
    val pagos: List<PagoAlertaEntity> = emptyList(),
    val ultimoPagoBanner: PagoAlertaEntity? = null,
    val estadoConexion: String = "Desconectado",
    val cargando: Boolean = false,
    val error: String? = null,
    val servicioSegundoPlano: Boolean = false,
)

class AlertasViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AlertasDatabase.create(app)
    private val repository = AlertasRepository(db.pagoAlertaDao())
    private val prefs = VinculacionPrefs(app)
    private val notifService = NotificacionPagoService(app)
    private val networkMonitor = NetworkMonitor(app)

    private val _cajeros = MutableStateFlow<List<CajeroDto>>(emptyList())
    private val _banner = MutableStateFlow<PagoAlertaEntity?>(null)
    private val _estadoConexion = MutableStateFlow("Desconectado")
    private val _cargando = MutableStateFlow(false)
    private val _error = MutableStateFlow<String?>(null)

    private var realtimeJob: Job? = null
    private var enSegundoPlano = false

    val uiState: StateFlow<AlertasUiState> = combine(
        _cajeros,
        prefs.cajeroVinculado,
        prefs.servicioSegundoPlano,
        repository.observePagosLocales(30),
        _banner,
        _estadoConexion,
        _cargando,
        _error,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val cajeros = values[0] as List<CajeroDto>
        val vinculado = values[1] as CajeroVinculado?
        val servicioFondo = values[2] as Boolean
        @Suppress("UNCHECKED_CAST")
        val pagos = values[3] as List<PagoAlertaEntity>
        val banner = values[4] as PagoAlertaEntity?
        val estado = values[5] as String
        val cargando = values[6] as Boolean
        val error = values[7] as String?

        AlertasUiState(
            cajeros = cajeros,
            cajeroVinculado = vinculado,
            pagos = pagos,
            ultimoPagoBanner = banner ?: pagos.firstOrNull(),
            estadoConexion = estado,
            cargando = cargando,
            error = error,
            servicioSegundoPlano = servicioFondo,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlertasUiState())

    init {
        notifService.crearCanalSiNoExiste()
        cargarCajeros()
        observarRed()
        reconectarYRefrescar()
    }

    fun setEnSegundoPlano(background: Boolean) {
        enSegundoPlano = background
    }

    fun cargarCajeros() {
        viewModelScope.launch {
            runCatching { repository.fetchCajerosActivos() }
                .onSuccess { _cajeros.value = it }
                .onFailure { _error.value = "No se pudo cargar cajeros: ${it.message}" }
        }
    }

    fun vincularCajero(cajero: CajeroDto) {
        viewModelScope.launch {
            prefs.vincular(cajero.id, cajero.nombre)
            _error.value = null
        }
    }

    fun desvincularCajero() {
        viewModelScope.launch {
            prefs.desvincular()
        }
    }

    fun toggleServicioSegundoPlano(activar: Boolean) {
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

    fun probarSonido() {
        SoundPlayer.sonarCampanaPrueba()
    }

    fun reconectarYRefrescar() {
        viewModelScope.launch {
            _cargando.value = true
            _error.value = null
            runCatching { repository.refreshPagosDesdeRemoto(30) }
                .onFailure { _error.value = "Sin conexión al refrescar: ${it.message}" }
            _cargando.value = false
        }

        realtimeJob?.cancel()
        realtimeJob = viewModelScope.launch {
            while (true) {
                try {
                    repository.observarInsertsRealtime(
                        onNuevoPago = { pago ->
                            _banner.value = pago
                            SoundPlayer.sonarCampanaPrueba()
                            if (enSegundoPlano && RealtimeForegroundService.marcarYComprobarNuevo(pago.id)) {
                                notifService.mostrarAlertaPago(pago)
                            }
                        },
                        onStatus = { _estadoConexion.value = it },
                    )
                } catch (e: Exception) {
                    _estadoConexion.value = "Reconectando..."
                    delay(4_000)
                }
            }
        }
    }

    private fun observarRed() {
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                if (online) {
                    reconectarYRefrescar()
                } else {
                    _estadoConexion.value = "Sin red (caché local)"
                }
            }
        }
    }
}
