package com.pacefit.ai.domain.usecase

import com.pacefit.ai.domain.model.*
import kotlin.math.*

/**
 * PF-004 — Cálculo de pendiente y esfuerzo.
 *
 * Tobler: W = 6 * exp(-3.5 * |S + 0.05|)  → velocidad (km/h) y tiempo.
 * Minetti (caminar): Cw(i) = 280.5 i^5 − 58.7 i^4 − 76.8 i^3 + 51.9 i^2 + 19.6 i + 2.5
 *   (J·kg⁻¹·m⁻¹). Energía = Cw * masa_kg * distancia_m.
 * Conversión: 1 J = 0.000239006 kcal.
 *
 * Pendiente limitada a [-0.45, 0.45]. Suavizado en ventanas ~30 m.
 * Lecturas con precisión horizontal > 20 m se descartan cuando el dato existe.
 * Coeficientes de carrera NO implementados (pendientes de validación).
 */
object EffortCalculator {

    const val MIN_SLOPE = -0.45
    const val MAX_SLOPE = 0.45
    const val SMOOTH_WINDOW_METERS = 30.0
    const val MAX_HORIZONTAL_ACCURACY_M = 20.0
    const val KCAL_PER_JOULE = 0.000239006
    const val EARTH_RADIUS_M = 6_371_000.0

    // Minetti walking coefficients (verified source: Minetti et al. 2002)
    private val MINETTI_WALK = doubleArrayOf(280.5, -58.7, -76.8, 51.9, 19.6, 2.5)

    fun haversineMeters(a: TrackPoint, b: TrackPoint): Double {
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /**
     * Suaviza altitudes en ventanas de ~30 m de distancia acumulada.
     */
    fun smoothAltitudes(points: List<TrackPoint>): List<TrackPoint> {
        if (points.size < 2) return points
        val result = mutableListOf<TrackPoint>()
        var i = 0
        while (i < points.size) {
            var dist = 0.0
            var sumAlt = 0.0
            var count = 0
            var j = i
            while (j < points.size && dist < SMOOTH_WINDOW_METERS) {
                if (j > i) {
                    dist += haversineMeters(points[j - 1], points[j])
                }
                sumAlt += points[j].altitudeMeters
                count++
                j++
            }
            val avgAlt = if (count > 0) sumAlt / count else points[i].altitudeMeters
            result.add(points[i].copy(altitudeMeters = avgAlt))
            i++
        }
        return result
    }

    fun clampSlope(raw: Double): Double = raw.coerceIn(MIN_SLOPE, MAX_SLOPE)

    /**
     * Tobler: velocidad estimada en km/h.
     */
    fun toblerSpeedKmh(slope: Double): Double {
        val s = clampSlope(slope)
        return 6.0 * exp(-3.5 * abs(s + 0.05))
    }

    /**
     * Minetti cost for walking (J·kg⁻¹·m⁻¹).
     * Only walking coefficients are used; running is marked pending validation.
     */
    fun minettiCostWalking(slope: Double): Double {
        val i = clampSlope(slope)
        val c = MINETTI_WALK
        return c[0] * i.pow(5) + c[1] * i.pow(4) + c[2] * i.pow(3) +
                c[3] * i.pow(2) + c[4] * i + c[5]
    }

    fun energyKcal(costJPerKgM: Double, massKg: Double, distanceM: Double): Double {
        if (massKg <= 0 || distanceM <= 0) return 0.0
        val joules = costJPerKgM * massKg * distanceM
        return joules * KCAL_PER_JOULE
    }

    /**
     * Calcula el esfuerzo completo a partir de una lista de puntos.
     */
    fun calculate(
        routeId: String,
        routeName: String,
        points: List<TrackPoint>,
        massKg: Double,
        movementType: MovementType = MovementType.WALKING
    ): EffortResult {
        val warnings = mutableListOf<String>()

        if (points.size < 2) {
            warnings.add("Se necesitan al menos dos puntos de ruta.")
            return EffortResult(
                routeId, routeName, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0,
                movementType, emptyList(), warnings
            )
        }

        if (massKg <= 0) {
            warnings.add("Peso corporal no válido; energía = 0.")
        }

        // Filter by accuracy when available
        val filtered = points.filter { p ->
            val acc = p.horizontalAccuracyMeters
            acc == null || acc <= MAX_HORIZONTAL_ACCURACY_M
        }
        if (filtered.size < points.size) {
            warnings.add("Se descartaron ${points.size - filtered.size} puntos por precisión > 20 m.")
        }
        val usable = if (filtered.size >= 2) filtered else points

        val smoothed = smoothAltitudes(usable)
        val segments = mutableListOf<RouteSegment>()
        var totalDist = 0.0
        var posElev = 0.0
        var negElev = 0.0
        var slopeSum = 0.0
        var energy = 0.0
        var timeHours = 0.0

        for (i in 0 until smoothed.size - 1) {
            val a = smoothed[i]
            val b = smoothed[i + 1]
            val horiz = haversineMeters(a, b)
            if (horiz <= 0.0) continue

            val elevDelta = b.altitudeMeters - a.altitudeMeters
            val rawSlope = elevDelta / horiz
            val slope = clampSlope(rawSlope)
            if (rawSlope != slope) {
                // only note once
            }

            segments.add(
                RouteSegment(
                    start = a, end = b,
                    horizontalDistanceMeters = horiz,
                    elevationDeltaMeters = elevDelta,
                    slope = slope,
                    rawSlope = rawSlope,
                    smoothed = true
                )
            )

            totalDist += horiz
            if (elevDelta > 0) posElev += elevDelta else negElev += abs(elevDelta)
            slopeSum += slope

            if (movementType == MovementType.WALKING) {
                val cost = minettiCostWalking(slope)
                energy += energyKcal(cost, massKg.coerceAtLeast(0.0), horiz)
            } else {
                warnings.add("Modalidad carrera pendiente de validación de coeficientes; energía no calculada.")
            }

            val speed = toblerSpeedKmh(slope)
            if (speed > 0) {
                timeHours += (horiz / 1000.0) / speed
            }
        }

        if (segments.any { it.rawSlope != it.slope }) {
            warnings.add("Algunas pendientes se limitaron al rango validado [-0.45, 0.45].")
        }
        warnings.add("Resultados son estimaciones (Tobler + Minetti caminar). No son mediciones clínicas.")

        val avgSlope = if (segments.isNotEmpty()) slopeSum / segments.size else 0.0

        return EffortResult(
            routeId = routeId,
            routeName = routeName,
            totalDistanceMeters = totalDist,
            positiveElevationMeters = posElev,
            negativeElevationMeters = negElev,
            averageSlope = avgSlope,
            estimatedTimeHours = timeHours,
            estimatedEnergyKcal = energy,
            movementType = movementType,
            segments = segments,
            warnings = warnings.distinct()
        )
    }

    fun compare(a: EffortResult, b: EffortResult): RouteComparison {
        return RouteComparison(
            routeA = a,
            routeB = b,
            energyDifferenceKcal = b.estimatedEnergyKcal - a.estimatedEnergyKcal,
            distanceDifferenceMeters = b.totalDistanceMeters - a.totalDistanceMeters,
            elevationDifferenceMeters = b.positiveElevationMeters - a.positiveElevationMeters
        )
    }
}
