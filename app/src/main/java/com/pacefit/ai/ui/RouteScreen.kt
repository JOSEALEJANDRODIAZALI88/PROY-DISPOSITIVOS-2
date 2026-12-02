package com.pacefit.ai.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pacefit.ai.data.PlannedRouteEntity
import com.pacefit.ai.data.RoutePointEntity
import com.pacefit.ai.route.GeoMath
import com.pacefit.ai.route.PlannedRoute
import com.pacefit.ai.route.Pt
import com.pacefit.ai.route.RouteGeometry
import com.pacefit.ai.route.ShapeRules
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import com.pacefit.ai.ui.theme.PaceColors
import org.osmdroid.util.GeoPoint
import java.util.Locale

@Composable
fun RouteScreen(
    viewModel: RouteViewModel,
    location: MapLocationViewModel,
    requestGps: (String) -> Unit,
    onGuidanceReady: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saved by viewModel.routes.collectAsStateWithLifecycle()
    val position by location.state.collectAsStateWithLifecycle()
    ObserveMapLocation(location)
    val centerLat = position.position?.latitude ?: DEFAULT_LAT
    val centerLon = position.position?.longitude ?: DEFAULT_LON
    val local = remember(state.points, state.closed, state.transform) {
        RouteGeometry.toLocalMeters(state.points, state.closed, state.transform)
    }
    val routePoints = remember(local, state.closed, centerLat, centerLon) {
        val source = if (state.closed && local.isNotEmpty()) local + local.first() else local
        source.mapIndexed { index, point ->
            val (lat, lon) = GeoMath.toLatLon(point.x, point.y, centerLat, centerLon)
            RoutePointEntity(
                sessionId = "planned",
                timeMillis = index.toLong(),
                latitude = lat,
                longitude = lon,
                accuracy = 0.0,
                speedKmh = 0.0,
                altitudeMeters = null,
                pressureHpa = null,
            )
        }
    }
    val route = remember(local, state.closed, centerLat, centerLon) {
        if (local.isEmpty()) null else PlannedRoute(centerLat, centerLon, local, state.closed)
    }
    val totalKm = remember(local, state.closed, state.targetKm, state.repetitions) {
        RouteGeometry.estimatedDistanceM(state.points, state.closed, state.transform) * state.repetitions / 1000.0
    }
    val distanceToRoute = remember(route, position.position) {
        val fix = position.position ?: return@remember null
        route?.distanceFrom(fix.latitude, fix.longitude)
    }
    val strokes = remember { mutableStateListOf<List<Pt>>() }
    var prompt by remember { mutableStateOf("") }

    Page("Dibujo GPS", "Crea una figura, ajústala y guíate por el mapa. El recorrido no se ajusta a calles.") {
        state.error?.let { Notice(it, true) }
        state.notice?.let { Notice(it) }
        Notice("Seguridad y accesibilidad: revisa que el recorrido no cruce vías peligrosas, zonas privadas ni obstáculos. La app no conoce el estado real de las calles.")
        SectionTitle("1. Crea la figura")
        SurfaceCard {
            OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Describe una figura: corazón, gato o casa") })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ prompt = "corazón"; viewModel.generate("corazón") }) { Text("Corazón") }
                OutlinedButton({ prompt = "gato"; viewModel.generate("gato") }) { Text("Gato") }
                OutlinedButton({ prompt = "casa"; viewModel.generate("casa") }) { Text("Casa") }
            }
            Button({ viewModel.generate(prompt) }, Modifier.fillMaxWidth(), enabled = prompt.isNotBlank()) {
                Text("Generar figura")
            }
            Text("También puedes dibujar con el dedo. Se usarán 80 puntos validados.",
                style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
            DrawingBoard(strokes) { stroke ->
                if (stroke.size > 2) strokes.add(stroke)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ strokes.clear() }) { Text("Limpiar") }
                Button({ viewModel.processDrawing(strokes.toList()); strokes.clear() },
                    enabled = strokes.isNotEmpty()) { Text("Procesar dibujo") }
            }
        }

        if (state.points.isNotEmpty()) {
            SectionTitle("2. Ajusta el recorrido")
            SurfaceCard {
                Text("${state.points.size} puntos · ${if (state.closed) "cerrado" else "abierto"}",
                    style = MaterialTheme.typography.titleMedium)
                Text("${String.format(Locale.US, "%.2f", totalKm)} km totales con ${state.repetitions} repeticiones",
                    style = MaterialTheme.typography.titleLarge)
                TransformSlider("Tamaño del recorrido", String.format(Locale.US, "%.1f km", state.targetKm),
                    state.targetKm.toFloat(), ShapeRules.MIN_KM.toFloat()..ShapeRules.MAX_KM.toFloat(), 0) {
                    viewModel.setTargetKm(it.toDouble())
                }
                TransformSlider("Giro horario", "${state.rotationDeg.toInt()}°",
                    state.rotationDeg.toFloat(), -180f..180f, 0) { viewModel.setRotation(it.toDouble()) }
                TransformSlider("Mover al este", "${state.offsetEastM.toInt()} m",
                    state.offsetEastM.toFloat(), -1000f..1000f, 0) { viewModel.setOffsetEast(it.toDouble()) }
                TransformSlider("Mover al norte", "${state.offsetNorthM.toInt()} m",
                    state.offsetNorthM.toFloat(), -1000f..1000f, 0) { viewModel.setOffsetNorth(it.toDouble()) }
                TransformSlider("Repeticiones", "${state.repetitions}",
                    state.repetitions.toFloat(), 1f..10f, 8) { viewModel.setRepetitions(it.toInt()) }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(state.closed, { viewModel.setClosed(it) })
                    Text("Recorrido cerrado (vuelve al inicio)")
                }
                OutlinedButton({ viewModel.resetTransform() }, Modifier.fillMaxWidth()) { Text("Restablecer ajustes") }
            }

            SectionTitle("3. Vista previa y guía")
            MapPanel(
                points = routePoints,
                location = position,
                onLocate = { requestGps("MAP") },
                initialCenter = GeoPoint(centerLat, centerLon),
                mapHeight = 300.dp,
                title = "Recorrido planificado",
            )
            if (position.position == null) {
                Notice("Concede ubicación para centrar el recorrido en tu posición real.")
            } else {
                Text("Estás a ${distanceToRoute?.let { "${it.toInt()} m" } ?: "—"} de la ruta planificada.",
                    style = MaterialTheme.typography.bodyMedium)
            }
            SurfaceCard {
                OutlinedTextField(state.name, viewModel::setName, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Nombre del recorrido") })
                Button({
                    if (viewModel.useForActivity(position.position?.latitude, position.position?.longitude)) {
                        onGuidanceReady()
                    }
                }, Modifier.fillMaxWidth(), enabled = position.position != null) {
                    Text("Usar este recorrido en Actividad")
                }
                Button({ viewModel.save() }, Modifier.fillMaxWidth()) { Text("Guardar recorrido privado") }
                Text("Se guarda solo en este teléfono. No se publica ni se envía a un servidor.",
                    style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
            }
        }

        SectionTitle("Mis recorridos")
        if (saved.isEmpty()) Notice("Aún no has guardado recorridos.")
        saved.forEach { route ->
            SavedRouteCard(route, { viewModel.useSaved(route) }, { viewModel.delete(route.id) })
        }
    }
}

@Composable
private fun DrawingBoard(strokes: List<List<Pt>>, finishStroke: (List<Pt>) -> Unit) {
    val strokeColor = PaceColors.Accent
    val background = PaceColors.SurfaceVariant
    val active = remember { mutableStateListOf<Pt>() }
    Canvas(
        Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp)).background(background)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        active.clear()
                        active.add(Pt(offset.x.toDouble(), offset.y.toDouble()))
                    },
                    onDragEnd = {
                        if (active.size > 2) finishStroke(active.toList())
                        active.clear()
                    },
                    onDragCancel = { active.clear() },
                ) { change, _ ->
                    change.consume()
                    active.add(Pt(change.position.x.toDouble(), change.position.y.toDouble()))
                }
            },
    ) {
        fun draw(stroke: List<Pt>) {
            if (stroke.size < 2) return
            val path = Path()
            path.moveTo(stroke.first().x.toFloat(), stroke.first().y.toFloat())
            for (point in stroke.drop(1)) path.lineTo(point.x.toFloat(), point.y.toFloat())
            drawPath(path, strokeColor, style = Stroke(width = 5f))
        }
        strokes.forEach(::draw)
        draw(active)
    }
    Text("Dibuja aquí con el dedo", style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
}

@Composable
private fun TransformSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
) {
    Text("$label: $valueLabel", style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
    Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
}

@Composable
private fun SavedRouteCard(route: PlannedRouteEntity, use: () -> Unit, delete: () -> Unit) {
    val totalKm = route.targetKm * route.repetitions
    SurfaceCard {
        Text(route.name, style = MaterialTheme.typography.titleMedium)
        Text("${String.format(Locale.US, "%.1f", route.targetKm)} km × ${route.repetitions} = ${String.format(Locale.US, "%.1f", totalKm)} km",
            style = MaterialTheme.typography.bodyMedium)
        Text("${route.shapeName} · ${if (route.closed) "cerrado" else "abierto"} · ${formatDate(route.createdAt)}",
            style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ use() }, Modifier.weight(1f)) { Text("Usar recorrido") }
            OutlinedButton({ delete() }, Modifier.weight(1f)) { Text("Eliminar") }
        }
    }
}

private const val DEFAULT_LAT = -16.5
private const val DEFAULT_LON = -68.15
