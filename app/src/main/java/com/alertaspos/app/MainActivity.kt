package com.alertaspos.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alertaspos.app.ui.AlertasScreen
import com.alertaspos.app.ui.AlertasViewModel
import com.alertaspos.app.ui.BatteryGuideDialog

class MainActivity : ComponentActivity() {
    private val viewModel: AlertasViewModel by viewModels()

    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            MaterialTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                var mostrarGuiaBateria by remember { mutableStateOf(false) }

                AlertasScreen(
                    state = state,
                    onSelectCajero = viewModel::vincularCajero,
                    onDesvincular = viewModel::desvincularCajero,
                    onRefrescar = viewModel::reconectarYRefrescar,
                    onProbarSonido = viewModel::probarSonido,
                    onAbrirGuiaBateria = { mostrarGuiaBateria = true },
                    onToggleServicioFondo = viewModel::toggleServicioSegundoPlano,
                )

                if (mostrarGuiaBateria) {
                    BatteryGuideDialog(onDismiss = { mostrarGuiaBateria = false })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.setEnSegundoPlano(false)
        viewModel.reconectarYRefrescar()
    }

    override fun onStop() {
        super.onStop()
        viewModel.setEnSegundoPlano(true)
    }
}
