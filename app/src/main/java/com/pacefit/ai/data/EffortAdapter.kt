package com.pacefit.ai.data

import com.pacefit.ai.domain.ActivityHint
import com.pacefit.ai.domain.EffortEstimate
import com.pacefit.ai.domain.EffortModel
import com.pacefit.ai.domain.TrackPoint

/**
 * PF-004: convierte la ruta guardada en una estimación de esfuerzo; null si no hay ruta suficiente.
 * Los tramos en vehículo o no determinados (includedInMetrics = false) no suman distancia ni altitud.
 */
internal fun effortFor(
    route: List<RoutePointEntity>,
    segments: List<TransportSegmentEntity>,
    weightKg: Double?,
): EffortEstimate? {
    if (route.size < 2) return null
    val excluded = segments.filter { !it.includedInMetrics }
    val track = route.map { point ->
        TrackPoint(
            point.timeMillis, point.latitude, point.longitude, point.altitudeMeters,
            excluded = excluded.any { point.timeMillis in it.startedAt..it.endedAt },
        )
    }
    val active = segments.filter { it.includedInMetrics }
    val runMeters = active.filter { it.activity == ActivityHint.RUN.name }.sumOf { it.distanceMeters }
    val walkMeters = active.filter { it.activity == ActivityHint.WALK.name }.sumOf { it.distanceMeters }
    val seconds = active.sumOf { (it.endedAt - it.startedAt) / 1000.0 }
    val speedKmh = if (seconds > 0) active.sumOf { it.distanceMeters } / seconds * 3.6 else 0.0
    return EffortModel.estimate(track, EffortModel.chooseGait(runMeters, walkMeters, speedKmh), weightKg)
}
