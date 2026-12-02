package com.pacefit.ai.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pacefit.ai.PaceFitApplication
import com.pacefit.ai.data.PlannedRouteEntity
import com.pacefit.ai.data.PlannedRouteRepository
import com.pacefit.ai.route.DrawingProcessor
import com.pacefit.ai.route.LocalShapeGenerator
import com.pacefit.ai.route.Pt
import com.pacefit.ai.route.RouteGeometry
import com.pacefit.ai.route.RouteTransform
import com.pacefit.ai.route.ShapeResult
import com.pacefit.ai.route.ShapeRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class RouteGuidance(
    val centerLat: Double,
    val centerLon: Double,
    val localPoints: List<Pt>,
    val closed: Boolean,
    val repetitions: Int,
)

data class RouteUiState(
    val shapeName: String = "",
    val points: List<Pt> = emptyList(),
    val closed: Boolean = false,
    val targetKm: Double = ShapeRules.DEFAULT_KM,
    val rotationDeg: Double = 0.0,
    val offsetEastM: Double = 0.0,
    val offsetNorthM: Double = 0.0,
    val repetitions: Int = 1,
    val name: String = "",
    val error: String? = null,
    val notice: String? = null,
) {
    val transform: RouteTransform
        get() = RouteTransform(targetKm, rotationDeg, offsetEastM, offsetNorthM)
}

class RouteViewModel(application: Application) : AndroidViewModel(application) {
    private val app get() = getApplication<PaceFitApplication>()
    private val mutable = MutableStateFlow(RouteUiState())
    val state = mutable.asStateFlow()
    private val mutableGuidance = MutableStateFlow<RouteGuidance?>(null)
    val guidance = mutableGuidance.asStateFlow()
    val routes = app.plannedRouteRepository.routes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun generate(prompt: String, pointCount: Int = ShapeRules.DEFAULT_POINTS) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) {
            mutable.update { it.copy(error = "Escribe una figura o usa los botones.", notice = null) }
            return
        }
        when (val result = LocalShapeGenerator().generate(trimmed, pointCount)) {
            is ShapeResult.Invalid -> mutable.update { it.copy(error = result.reason, notice = null) }
            is ShapeResult.Ok -> applyShape(trimmed.replaceFirstChar { it.uppercase() }, result.points, result.closed)
        }
    }

    fun processDrawing(strokes: List<List<Pt>>) {
        when (val result = DrawingProcessor.process(strokes, ShapeRules.DEFAULT_POINTS)) {
            is ShapeResult.Invalid -> mutable.update { it.copy(error = result.reason, notice = null) }
            is ShapeResult.Ok -> applyShape("Dibujo", result.points, result.closed)
        }
    }

    private fun applyShape(shapeName: String, points: List<Pt>, closed: Boolean) {
        mutable.update {
            it.copy(
                shapeName = shapeName,
                points = points,
                closed = closed,
                targetKm = ShapeRules.DEFAULT_KM,
                rotationDeg = 0.0,
                offsetEastM = 0.0,
                offsetNorthM = 0.0,
                repetitions = 1,
                name = defaultName(shapeName, ShapeRules.DEFAULT_KM),
                error = null,
                notice = "${points.size} puntos generados. Ajusta el tamaño, giro y posición.",
            )
        }
    }

    fun setTargetKm(value: Double) {
        mutable.update { it.copy(targetKm = value.coerceIn(ShapeRules.MIN_KM, ShapeRules.MAX_KM)) }
    }

    fun setRotation(value: Double) {
        mutable.update { it.copy(rotationDeg = value.coerceIn(-180.0, 180.0)) }
    }

    fun setOffsetEast(value: Double) {
        mutable.update { it.copy(offsetEastM = value.coerceIn(-1000.0, 1000.0)) }
    }

    fun setOffsetNorth(value: Double) {
        mutable.update { it.copy(offsetNorthM = value.coerceIn(-1000.0, 1000.0)) }
    }

    fun setRepetitions(value: Int) {
        mutable.update { it.copy(repetitions = value.coerceIn(1, 10)) }
    }

    fun setName(value: String) {
        mutable.update { it.copy(name = value.take(60)) }
    }

    fun setClosed(value: Boolean) {
        mutable.update { it.copy(closed = value) }
    }

    fun resetTransform() {
        mutable.update {
            it.copy(targetKm = ShapeRules.DEFAULT_KM, rotationDeg = 0.0, offsetEastM = 0.0, offsetNorthM = 0.0,
                repetitions = 1)
        }
    }

    fun useSaved(route: PlannedRouteEntity) {
        val points = PlannedRouteRepository.decode(route.pointsJson)
        if (points.isEmpty()) {
            mutable.update { it.copy(error = "El recorrido guardado no tiene puntos válidos.", notice = null) }
            return
        }
        mutable.update {
            it.copy(
                shapeName = route.shapeName,
                points = points,
                closed = route.closed,
                targetKm = route.targetKm,
                rotationDeg = route.rotationDeg,
                offsetEastM = route.offsetEastM,
                offsetNorthM = route.offsetNorthM,
                repetitions = route.repetitions,
                name = route.name,
                error = null,
                notice = "Recorrido cargado. Puedes ajustarlo o guardarlo de nuevo.",
            )
        }
    }

    fun save() {
        val current = mutable.value
        if (current.points.isEmpty()) {
            mutable.update { it.copy(error = "Genera o dibuja una figura antes de guardar.", notice = null) }
            return
        }
        viewModelScope.launch {
            runCatching {
                app.plannedRouteRepository.save(
                    name = current.name.trim().ifBlank { defaultName(current.shapeName, current.targetKm) },
                    shapeName = current.shapeName.ifBlank { "Dibujo" },
                    points = current.points,
                    closed = current.closed,
                    transform = current.transform,
                    repetitions = current.repetitions,
                )
            }.onSuccess {
                mutable.update { it.copy(error = null, notice = "Recorrido guardado en este teléfono.") }
            }.onFailure { error ->
                mutable.update { it.copy(error = error.message ?: "No se pudo guardar el recorrido.", notice = null) }
            }
        }
    }

    fun useForActivity(centerLat: Double?, centerLon: Double?): Boolean {
        val current = mutable.value
        if (current.points.isEmpty()) {
            mutable.update { it.copy(error = "Genera o dibuja una figura antes de usarla en una actividad.", notice = null) }
            return false
        }
        if (centerLat == null || centerLon == null) {
            mutable.update { it.copy(error = "Concede ubicación precisa para centrar el recorrido en tu posición actual.", notice = null) }
            return false
        }
        val local = RouteGeometry.toLocalMeters(current.points, current.closed, current.transform)
        mutableGuidance.value = RouteGuidance(
            centerLat = centerLat,
            centerLon = centerLon,
            localPoints = local,
            closed = current.closed,
            repetitions = current.repetitions,
        )
        mutable.update { it.copy(error = null, notice = "Recorrido preparado en la pantalla Actividad.") }
        return true
    }

    fun clearGuidance() {
        mutableGuidance.value = null
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            runCatching { app.plannedRouteRepository.delete(id) }
                .onSuccess { mutable.update { it.copy(error = null, notice = "Recorrido eliminado.") } }
                .onFailure { error ->
                    mutable.update { it.copy(error = error.message ?: "No se pudo eliminar el recorrido.", notice = null) }
                }
        }
    }

    fun clearMessages() {
        mutable.update { it.copy(error = null, notice = null) }
    }

    private fun defaultName(shapeName: String, targetKm: Double) =
        "$shapeName ${String.format(Locale.US, "%.1f", targetKm)} km"
}
