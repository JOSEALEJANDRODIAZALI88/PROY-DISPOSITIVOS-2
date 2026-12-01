package com.pacefit.ai.domain.model

/**
 * PF-004 — Modelos de ruta, pendiente y esfuerzo.
 * Las estimaciones no son mediciones clínicas.
 */
data class TrackPoint(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double,
    val horizontalAccuracyMeters: Double? = null,
    val timestampMs: Long = 0L
)

data class RouteSegment(
    val start: TrackPoint,
    val end: TrackPoint,
    val horizontalDistanceMeters: Double,
    val elevationDeltaMeters: Double,
    val slope: Double,          // clamped to [-0.45, 0.45]
    val rawSlope: Double,
    val smoothed: Boolean
)

data class EffortResult(
    val routeId: String,
    val routeName: String,
    val totalDistanceMeters: Double,
    val positiveElevationMeters: Double,
    val negativeElevationMeters: Double,
    val averageSlope: Double,
    val estimatedTimeHours: Double,
    val estimatedEnergyKcal: Double,
    val movementType: MovementType,
    val segments: List<RouteSegment>,
    val warnings: List<String>,
    val isEstimate: Boolean = true
)

enum class MovementType {
    WALKING,
    RUNNING_PENDING_VALIDATION  // coeficientes de carrera no verificados en este ticket
}

data class SampleRoute(
    val id: String,
    val name: String,
    val description: String,
    val points: List<TrackPoint>,
    val movementType: MovementType = MovementType.WALKING
)

data class RouteComparison(
    val routeA: EffortResult,
    val routeB: EffortResult,
    val energyDifferenceKcal: Double,
    val distanceDifferenceMeters: Double,
    val elevationDifferenceMeters: Double
)
