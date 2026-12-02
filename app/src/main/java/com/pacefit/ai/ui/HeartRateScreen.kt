package com.pacefit.ai.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pacefit.ai.ble.BlePermissions
import com.pacefit.ai.ble.ConnState
import com.pacefit.ai.data.HeartRateSampleEntity
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import com.pacefit.ai.ui.theme.PaceColors

@Composable
fun HeartRateScreen(viewModel: HeartRateViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val samples by viewModel.recent.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showAll by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf("") }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        viewModel.refresh()
        if (result.values.all { it }) viewModel.scan(showAll)
        else viewModel.clearMessages()
    }
    LaunchedEffect(Unit) { viewModel.refresh() }

    Page("Pulso y banda", "Conecta una banda BLE o registra tu pulso manualmente.") {
        state.error?.let { Notice(it, true) }
        state.notice?.let { Notice(it) }
        if (!state.supported) {
            Notice("Este teléfono no admite Bluetooth Low Energy. Puedes usar la medición manual.", true)
        }
        if (!state.enabled && state.supported) {
            Notice("Activa el Bluetooth del teléfono para buscar bandas.")
        }

        SurfaceCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.Favorite, null, tint = PaceColors.Red, modifier = Modifier.size(36.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(state.measurement?.let { "${it.bpm} BPM" } ?: "Sin lectura", style = MaterialTheme.typography.displaySmall)
                    Text(connectionLabel(state.connection, state.deviceName), color = PaceColors.Muted)
                }
            }
            state.measurement?.let { measurement ->
                Text("Calidad: ${qualityLabel(measurement.quality)}")
                if (measurement.sensorContactSupported) {
                    Text(if (measurement.sensorContactDetected) "Contacto de piel detectado." else "Sin contacto de piel.",
                        color = if (measurement.sensorContactDetected) PaceColors.Muted else PaceColors.Warning)
                }
                if (measurement.rrIntervalsMs.isNotEmpty()) {
                    Text("Intervalos RR: ${measurement.rrIntervalsMs.joinToString(", ")} ms", color = PaceColors.Muted)
                }
                Button({ viewModel.saveCurrent() }, Modifier.fillMaxWidth()) { Text("Guardar esta lectura") }
            }
        }

        SectionTitle("Buscar banda")
        SurfaceCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({
                    if (BlePermissions.granted(context)) viewModel.scan(showAll)
                    else permissions.launch(BlePermissions.required())
                }, enabled = state.supported && state.connection == ConnState.DISCONNECTED) {
                    Icon(Icons.Default.Search, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.scanning) "Buscando…" else "Buscar")
                }
                OutlinedButton({ showAll = !showAll; viewModel.scan(!showAll) }, enabled = state.supported) {
                    Text(if (showAll) "Solo bandas" else "Ver todo")
                }
                if (state.connection == ConnState.CONNECTED || state.connection == ConnState.CONNECTING) {
                    OutlinedButton({ viewModel.disconnect() }) { Text("Desconectar") }
                } else if (state.connection == ConnState.DISCONNECTED) {
                    OutlinedButton({ viewModel.reconnect() }) { Text("Reconectar") }
                }
            }
            if (state.scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (state.devices.isEmpty()) {
                Text(if (state.scanning) "Buscando dispositivos cercanos…" else "No hay dispositivos en la lista.",
                    style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
            } else {
                state.devices.forEach { device ->
                    OutlinedCard({ viewModel.connect(device.address, device.name) }, Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Bluetooth, null, tint = PaceColors.Accent)
                            Column(Modifier.weight(1f)) {
                                Text(device.name?.takeIf { it.isNotBlank() } ?: "Sin nombre", fontWeight = FontWeight.SemiBold)
                                Text(device.address, style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                            }
                            Text(if (device.hasHrService) "Pulso" else "${device.rssi} dBm",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (device.hasHrService) PaceColors.Success else PaceColors.Muted)
                        }
                    }
                }
            }
        }

        SectionTitle("Medición manual")
        SurfaceCard {
            OutlinedTextField(manual, { manual = it.filter { ch -> ch.isDigit() }.take(3) },
                Modifier.fillMaxWidth(), singleLine = true, label = { Text("BPM en reposo") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ viewModel.saveManual(manual); manual = "" }, enabled = manual.isNotBlank()) {
                    Text("Guardar manual")
                }
                Button({ viewModel.compare(manual) }, enabled = manual.isNotBlank() && state.measurement != null) {
                    Text("Comparar con banda")
                }
            }
            Text("La comparación acepta una diferencia de hasta 5 BPM. No sustituye una medición médica.",
                style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
        }

        SectionTitle("Últimas mediciones")
        if (samples.isEmpty()) Notice("Aún no hay mediciones guardadas.")
        samples.take(12).forEach { sample -> SampleCard(sample) }
    }
}

@Composable
private fun SampleCard(sample: HeartRateSampleEntity) {
    SurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${sample.bpm} BPM", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(sourceLabel(sample.source), color = PaceColors.Accent, modifier = Modifier.weight(1f))
            Text(formatDate(sample.measuredAt), style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
        }
        Text("Calidad: ${qualityLabel(sample.quality)}", style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
        sample.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (sample.sessionId != null) Text("Asociada a una actividad del teléfono.",
            style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
    }
}

private fun connectionLabel(state: ConnState, name: String?): String = when (state) {
    ConnState.DISCONNECTED -> "Banda desconectada"
    ConnState.CONNECTING -> "Conectando…"
    ConnState.CONNECTED -> name?.takeIf { it.isNotBlank() }?.let { "Conectada: $it" } ?: "Banda conectada"
    ConnState.RECONNECTING -> "Reconectando…"
}

private fun qualityLabel(quality: String): String = when (quality) {
    "OK" -> "Correcta"
    "SIN_CONTACTO" -> "Sin contacto de piel"
    "ATIPICO" -> "Valor atípico"
    "MANUAL" -> "Medición manual"
    "COMPARACION" -> "Comparación banda/manual"
    else -> quality
}

private fun sourceLabel(source: String): String = when (source) {
    "BLE" -> "Banda BLE"
    "MANUAL" -> "Manual"
    "COMPARISON" -> "Comparación"
    else -> source
}
