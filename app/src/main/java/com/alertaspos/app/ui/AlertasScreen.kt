package com.alertaspos.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.alertaspos.app.data.local.PagoAlertaEntity
import com.alertaspos.app.data.model.CajeroDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertasScreen(
    state: AlertasUiState,
    onSelectCajero: (CajeroDto) -> Unit,
    onDesvincular: () -> Unit,
    onRefrescar: () -> Unit,
    onProbarSonido: () -> Unit,
    onAbrirGuiaBateria: () -> Unit,
    onToggleServicioFondo: (Boolean) -> Unit,
) {
    var menuAbierto by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Payme", fontWeight = FontWeight.Bold)
                        Text(
                            text = state.cajeroVinculado?.let { "Vinculado: ${it.nombre}" } ?: "Sin cajero vinculado",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onProbarSonido) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Sonido de prueba")
                    }
                    IconButton(onClick = onRefrescar) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refrescar")
                    }
                    IconButton(onClick = onAbrirGuiaBateria) {
                        Icon(Icons.Default.BatteryAlert, contentDescription = "Guía batería")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = state.estadoConexion == "En vivo",
                        onClick = onRefrescar,
                        label = { Text(state.estadoConexion) },
                    )
                    if (state.cargando) {
                        Text("Sincronizando...", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Cajero en este dispositivo", style = MaterialTheme.typography.titleSmall)

                        ExposedDropdownMenuBox(
                            expanded = menuAbierto,
                            onExpandedChange = { menuAbierto = !menuAbierto },
                        ) {
                            OutlinedTextField(
                                value = state.cajeroVinculado?.nombre ?: "Seleccionar cajero",
                                onValueChange = {},
                                readOnly = true,
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuAbierto) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth(),
                            )
                            DropdownMenu(
                                expanded = menuAbierto,
                                onDismissRequest = { menuAbierto = false },
                            ) {
                                state.cajeros.forEach { cajero ->
                                    DropdownMenuItem(
                                        text = { Text(cajero.nombre) },
                                        onClick = {
                                            menuAbierto = false
                                            onSelectCajero(cajero)
                                        },
                                    )
                                }
                            }
                        }

                        if (state.cajeroVinculado != null) {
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
                        }
                    }
                }
            }

            state.error?.let { err ->
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    ) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            state.ultimoPagoBanner?.let { banner ->
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("ÚLTIMO PAGO · ${banner.billetera.uppercase()}", style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = banner.monto?.let { "S/ ${String.format("%.2f", it)}" } ?: "Abono recibido",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = banner.textoRaw ?: banner.remitente ?: "Confirmado",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Últimos pagos (${state.pagos.size}/30)",
                    style = MaterialTheme.typography.titleSmall,
                )
            }

            items(state.pagos, key = { it.id }) { pago ->
                PagoRow(pago)
            }

            if (state.pagos.isEmpty() && !state.cargando) {
                item {
                    Button(onClick = onRefrescar, modifier = Modifier.fillMaxWidth()) {
                        Text("Cargar pagos")
                    }
                }
            }
        }
    }
}

@Composable
private fun PagoRow(pago: PagoAlertaEntity) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(pago.billetera, fontWeight = FontWeight.SemiBold)
                Text(
                    text = pago.textoRaw ?: pago.remitente ?: "—",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = pago.monto?.let { "S/ ${String.format("%.2f", it)}" } ?: "—",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = pago.creadoEn.takeLast(8).take(5),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}
