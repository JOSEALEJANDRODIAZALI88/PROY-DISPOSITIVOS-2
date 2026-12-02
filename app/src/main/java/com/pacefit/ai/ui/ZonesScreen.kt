package com.pacefit.ai.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pacefit.ai.data.ZoneCell
import com.pacefit.ai.domain.ZonePolicy
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.theme.PaceColors
import java.util.Locale

private fun zoneBounds(cell: ZoneCell): MapZone? {
    val parts = cell.cellId.split('_')
    val latitudeCell = parts.getOrNull(0)?.toLongOrNull() ?: return null
    val longitudeCell = parts.getOrNull(1)?.toLongOrNull() ?: return null
    val south = latitudeCell * ZonePolicy.CELL_DEGREES
    val west = longitudeCell * ZonePolicy.CELL_DEGREES
    return MapZone(cell.cellId, south, west, south + ZonePolicy.CELL_DEGREES, west + ZonePolicy.CELL_DEGREES,
        cell.ownerId, cell.meters, cell.disputed, false)
}

@Composable
fun ZonesScreen(zones: ZoneViewModel, location: MapLocationViewModel, locate: () -> Unit, account: () -> Unit) {
    val state by zones.state.collectAsStateWithLifecycle()
    val session by zones.session.collectAsStateWithLifecycle()
    val position by location.state.collectAsStateWithLifecycle()
    ObserveMapLocation(location)
    LaunchedEffect(session?.userId) { if (session != null) zones.refresh() }
    val mine = session?.userId
    val week = state.ranking.firstOrNull()?.week ?: state.cells.firstOrNull()?.week
    val grid = state.cells.mapNotNull { cell ->
        zoneBounds(cell)?.copy(mine = cell.ownerId == mine)
    }
    Page("Zonas y competencia", "Acumula metros por celda mientras te mueves. La semana empieza el lunes en La Paz.") {
        when {
            !zones.configured -> Notice("Falta conectar el servidor. Consulta Configuración del servidor; las zonas no se simulan.", true)
            session == null -> SurfaceCard {
                Text("Inicia sesión para competir por zonas", style = MaterialTheme.typography.titleMedium)
                Text("Los metros de tus actividades se guardan en el teléfono y se envían solo si autorizas una cuenta.",
                    style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                Button(account, Modifier.fillMaxWidth()) { Text("Ir a Cuenta") }
            }
            else -> {
                if (week != null) Text("Semana del $week", style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                MapPanel(zones = grid, location = position, onLocate = locate, mapHeight = 300.dp)
                MetricGrid(listOf(
                    "${state.cells.count { it.ownerId == mine }}" to "Celdas que lideras",
                    "${state.pending}" to "Tramos pendientes",
                ))
                state.error?.let { Notice(it, true) }
                state.message?.let { Notice(it) }
                if (state.pending > 0) {
                    Text("Envía solo los tramos de esta cuenta: celda aproximada, hora, duración y desplazamiento sin dirección. El servidor calcula los metros; los tramos de semanas anteriores no puntúan.")
                    Button({ zones.refresh(share = true) }, enabled = !state.busy) { Text("Compartir mis tramos") }
                }
                SectionTitle("Ranking semanal", {
                    TextButton({ zones.refresh() }, enabled = !state.busy) { Text("Actualizar") }
                })
                if (state.ranking.isEmpty()) {
                    Text("Todavía no hay metros registrados esta semana. Finaliza una actividad caminando o corriendo.",
                        style = MaterialTheme.typography.bodyMedium, color = PaceColors.Muted)
                } else {
                    GroupCard {
                        state.ranking.forEachIndexed { index, rank ->
                            if (index > 0) HorizontalDivider(color = PaceColors.Outline)
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Default.EmojiEvents, null, tint = PaceColors.Apricot, modifier = Modifier.size(22.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(if (rank.userId == mine) "Tú" else "Corredor ${rank.userId.take(4)}",
                                        style = MaterialTheme.typography.titleSmall)
                                    Text("${rank.cells} celdas", style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                                }
                                Text(String.format(Locale.forLanguageTag("es"), "%.0f m", rank.meters),
                                    style = MaterialTheme.typography.titleMedium, color = PaceColors.Apricot)
                            }
                        }
                    }
                }
                if (state.cells.any { it.disputed }) Notice("Hay celdas empatadas: se muestran como disputa hasta que alguien acumule más metros.")
                Notice("Consultar el ranking no envía tramos. Tus coordenadas GPS exactas y tus datos de salud permanecen en el teléfono.")
            }
        }
    }
}
