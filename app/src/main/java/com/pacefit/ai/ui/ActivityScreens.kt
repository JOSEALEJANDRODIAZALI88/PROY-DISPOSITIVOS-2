package com.pacefit.ai.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.filled.ExpandMore
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import com.pacefit.ai.ui.components.PaceFilterChip as FilterChip
import com.pacefit.ai.ui.components.ElevationChart
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pacefit.ai.data.ActivitySessionEntity
import com.pacefit.ai.data.RoutePointEntity
import com.pacefit.ai.data.effortFor
import com.pacefit.ai.domain.ActivityHint
import com.pacefit.ai.domain.TransportClass
import com.pacefit.ai.route.GeoMath
import com.pacefit.ai.route.PlannedRoute
import com.pacefit.ai.ui.theme.PaceColors

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun ActivityScreen(viewModel: ActivityViewModel, local: LocalViewModel, location: MapLocationViewModel,
    routeModel: RouteViewModel, requestGps: (String) -> Unit, detail: (String) -> Unit, history: () -> Unit) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val recording by viewModel.recording.collectAsStateWithLifecycle()
    val hint by viewModel.hint.collectAsStateWithLifecycle()
    val storage by local.state.collectAsStateWithLifecycle()
    val points by viewModel.points.collectAsStateWithLifecycle()
    val segments by viewModel.segments.collectAsStateWithLifecycle()
    val position by location.state.collectAsStateWithLifecycle()
    val guidance by routeModel.guidance.collectAsStateWithLifecycle()
    ObserveMapLocation(location)
    val guidancePoints = remember(guidance) {
        val plan = guidance ?: return@remember emptyList()
        val source = if (plan.closed && plan.localPoints.isNotEmpty()) plan.localPoints + plan.localPoints.first()
            else plan.localPoints
        source.mapIndexed { index, point ->
            val (lat, lon) = GeoMath.toLatLon(point.x, point.y, plan.centerLat, plan.centerLon)
            RoutePointEntity(sessionId = "guidance", timeMillis = index.toLong(), latitude = lat,
                longitude = lon, accuracy = 0.0, speedKmh = 0.0, altitudeMeters = null, pressureHpa = null)
        }
    }
    val plannedRoute = remember(guidance) {
        guidance?.let { PlannedRoute(it.centerLat, it.centerLon, it.localPoints, it.closed) }
    }
    val distanceToPlanned = remember(plannedRoute, position.position) {
        val fix = position.position ?: return@remember null
        plannedRoute?.distanceFrom(fix.latitude, fix.longitude)
    }
    val current = sessions.firstOrNull { it.endedAt == null }
    val route = remember(points, current?.id) { points.filter { it.sessionId == current?.id } }
    val routeMeters = remember(route) { recordedRouteMeters(route) }
    var finish by rememberSaveable { mutableStateOf(false) }
    var modes by remember { mutableStateOf(false) }
    LaunchedEffect(current?.id) { viewModel.selectedId.value = current?.id }
    val large = LocalDensity.current.fontScale > 1.4f
    val mapHeight = if (large) 360.dp else 320.dp
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (current == null) {
            Text("¿Cómo te mueves?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Box {
                OutlinedButton({ modes = true }) {
                    Text("Actividad: ${hint.label}"); Spacer(Modifier.width(8.dp))
                    Icon(Icons.Default.ExpandMore, "Cambiar actividad", Modifier.size(20.dp))
                }
                DropdownMenu(modes, { modes = false }) {
                    ActivityHint.entries.forEach { option ->
                        DropdownMenuItem(text = { Text(option.label) },
                            onClick = { viewModel.choose(option); modes = false })
                    }
                }
            }
            MapPanel(location = position, onLocate = { requestGps("MAP") }, mapHeight = mapHeight,
                title = "Mapa de actividad", plannedPoints = guidancePoints)
            if (guidance != null) {
                Notice("Recorrido planificado activo: ${guidance!!.repetitions} repeticiones. " +
                    (distanceToPlanned?.let { "Estás a ${it.toInt()} m de la ruta." } ?: "Esperando tu ubicación."))
                TextButton({ routeModel.clearGuidance() }) { Text("Quitar recorrido planificado") }
            }
            Button({ requestGps("START") }, enabled = storage.loaded && !storage.busy && !storage.storageError,
                modifier = Modifier.fillMaxWidth()) { Text("Iniciar actividad") }
            Text("Ver el mapa no graba una actividad.", style = MaterialTheme.typography.bodySmall,
                color = PaceColors.Muted)
            TextButton(history, Modifier.fillMaxWidth()) {
                Text("Mis actividades")
            }
        } else {
            SurfaceCard {
                Text(when (current.state) {
                    "ACTIVE" -> "Actividad en curso"
                    "PAUSED" -> "Actividad en pausa"
                    else -> "Actividad interrumpida"
                }, style = MaterialTheme.typography.titleMedium, color = PaceColors.Accent)
                val confirmed = segments.filter { it.includedInMetrics }.sumOf { it.distanceMeters }
                val lastSavedEnd = segments.maxOfOrNull { it.endedAt } ?: Long.MIN_VALUE
                val pending = recording.takeIf { it.running && it.sessionId == current.id }?.pendingSegment
                    ?.takeIf { it.includedInMetrics && it.startedAt >= lastSavedEnd }
                Text("${decimal(confirmed + (pending?.distanceMeters ?: 0.0))} m a pie",
                    style = MaterialTheme.typography.displaySmall)
                Text("${decimal(routeMeters)} m", color = PaceColors.Muted)
                Text("Recorrido total por GPS", color = PaceColors.Muted)
                Text(duration(current.durationMillis), style = MaterialTheme.typography.headlineSmall)
                if (recording.running) Text(recording.status, style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
            }
            SurfaceCard {
                Text("Pasos", style = MaterialTheme.typography.titleMedium, color = PaceColors.Accent)
                val stepState = recording.takeIf { it.sessionId == current.id }
                val count = stepState?.steps
                if (count != null) Text(count.toString(), style = MaterialTheme.typography.displaySmall)
                if (stepState?.running == true && !stepState.stepCounterAvailable) {
                    Text("Sensor de pasos no disponible o permiso de actividad física sin conceder.", color = PaceColors.Muted)
                } else if (count == null) {
                    Text(if (stepState?.running == true) "Esperando la primera lectura del sensor…"
                        else "Disponible mientras grabas con un sensor de pasos.", color = PaceColors.Muted)
                }
            }
            MapPanel(points = route, segments = segments, location = position,
                onLocate = { requestGps("MAP") }, mapHeight = mapHeight, title = "Mapa de actividad",
                plannedPoints = guidancePoints)
            if (guidance != null) {
                Notice("Recorrido planificado activo: ${guidance!!.repetitions} repeticiones. " +
                    (distanceToPlanned?.let { "Estás a ${it.toInt()} m de la ruta." } ?: "Esperando tu ubicación."))
                TextButton({ routeModel.clearGuidance() }) { Text("Quitar recorrido planificado") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (recording.running) Button({ viewModel.command("PAUSE") }) { Text("Pausar") }
                else Button({ requestGps("RESUME") }) { Text("Continuar") }
                OutlinedButton({ finish = true }) { Text("Finalizar") }
            }
            if (recording.running) Text("La grabación sigue con la pantalla apagada.",
                style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton({ detail(current.id) }) { Text("Ver detalles") }
                TextButton(history) { Text("Mis actividades") }
            }
        }
    }
    if (finish) AlertDialog(onDismissRequest = { finish = false }, title = { Text("¿Finalizar actividad?") },
        text = { Text("Tu recorrido se guardará en Mis actividades. Después podrás consultar la ruta y sus tramos.") },
        confirmButton = { TextButton({ finish = false; viewModel.command("FINISH") }) { Text("Finalizar y guardar") } },
        dismissButton = { TextButton({ finish = false }) { Text("Seguir") } })
}

@Composable
fun ActivityHistory(viewModel: ActivityViewModel, detail: (String) -> Unit) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val walkingDistances by viewModel.walkingDistances.collectAsStateWithLifecycle()
    var shown by rememberSaveable { mutableIntStateOf(20) }
    var dayKey by rememberSaveable { mutableStateOf<Long?>(null) }
    val days = remember(sessions) { sessions.map { historyDay(it.startedAt) }.distinct().sortedDescending() }
    val day = days.firstOrNull { it.toEpochDay() == dayKey }
    val visible = remember(sessions, day) {
        sessions.filter { day == null || historyDay(it.startedAt) == day }.sortedByDescending { it.startedAt }
    }
    Page("") {
        HistoryDates(days, day) { dayKey = it?.toEpochDay(); shown = 20 }
        if (sessions.isEmpty()) Notice("Aún no has registrado actividades. Empieza una desde Actividad.")
        visible.take(shown).forEach { session ->
            SessionCard(session, walkingDistances[session.id] ?: 0.0) { detail(session.id) }
        }
        if (visible.size > shown) OutlinedButton({ shown += 20 }) { Text("Mostrar más actividades") }
    }
}

@Composable
fun ActivityDetail(id: String, viewModel: ActivityViewModel) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val points by viewModel.points.collectAsStateWithLifecycle()
    val segments by viewModel.segments.collectAsStateWithLifecycle()
    LaunchedEffect(id) { viewModel.select(id) }
    val session = sessions.firstOrNull { it.id == id }
    val route = remember(points, id) { points.filter { it.sessionId == id } }
    val routeMeters = remember(route) { recordedRouteMeters(route) }
    val weightKg by viewModel.weightKg.collectAsStateWithLifecycle()
    val effort = remember(route, segments, weightKg) { effortFor(route, segments, weightKg) }
    var shown by rememberSaveable(id) { mutableIntStateOf(30) }
    Page("Resumen de actividad", session?.let { formatDate(it.startedAt) } ?: "Cargando actividad…") {
        if (session == null) Notice("No se encontró la actividad o todavía se está cargando.")
        else {
            SurfaceCard {
                Text("${duration(session.durationMillis)} de actividad", style = MaterialTheme.typography.titleLarge)
                Text("${decimal(segments.filter { it.includedInMetrics }.sumOf { it.distanceMeters })} m a pie",
                    style = MaterialTheme.typography.titleLarge)
                Text("${decimal(routeMeters)} m de recorrido por GPS")
                Text("${decimal(segments.filter { !it.includedInMetrics }.sumOf { it.distanceMeters })} m excluidos de métricas deportivas")
                Text("${route.size} ubicaciones precisas · ${segments.size} tramos")
            }
            MapPanel(points = route, segments = segments, title = "Recorrido guardado")
            ElevationChart(route)
            effort?.let { EffortCard(it, hasWeight = weightKg != null) }
            Notice("Los tramos en vehículo o sin clasificar se conservan en el mapa, pero no suman distancia a pie.")
            Text("Tramos detectados", style = MaterialTheme.typography.titleLarge)
            if (segments.isEmpty()) Text("No se completó ninguna ventana. Las ubicaciones válidas sí quedan en la ruta.")
            segments.take(shown).forEach { segment ->
                SurfaceCard {
                    Text(TransportClass.entries.firstOrNull { it.name == segment.classification }?.label ?: segment.classification,
                        fontWeight = FontWeight.Bold)
                    Text("${formatDate(segment.startedAt)} → ${formatDate(segment.endedAt)}")
                    Text("${decimal(segment.distanceMeters)} m · ${decimal(segment.averageSpeedKmh)} km/h · ${segment.steps?.let { "$it pasos" } ?: "sin lectura de pasos"}")
                    Text(if (segment.includedInMetrics) "Incluido en metros a pie" else "Excluido de metros, energía y zonas deportivas")
                }
            }
            if (segments.size > shown) OutlinedButton({ shown += 30 }) { Text("Mostrar más tramos") }
        }
    }
}

@Composable
fun SessionCard(session: ActivitySessionEntity, walkingMeters: Double, open: () -> Unit) {
    OutlinedCard(onClick = open, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(formatDate(session.startedAt), fontWeight = FontWeight.Bold)
            Text("${duration(session.durationMillis)} · ${if (session.endedAt == null) "En curso" else "Finalizada"}")
            Text("${decimal(walkingMeters)} m a pie")
            Text("Ver ruta y transporte →", color = MaterialTheme.colorScheme.primary)
        }
    }
}
fun duration(millis: Long): String = "%02d:%02d:%02d".format(millis / 3600000, millis / 60000 % 60, millis / 1000 % 60)

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun <T> Choices(values: List<T>, selected: T, label: (T) -> String, choose: (T) -> Unit, enabled: Boolean = true) {
    // Wrap rather than hide choices in a horizontal scroller, including at large font scales.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        values.forEach { FilterChip(selected == it, { choose(it) }, label = { Text(label(it)) }, enabled = enabled) }
    }
}
