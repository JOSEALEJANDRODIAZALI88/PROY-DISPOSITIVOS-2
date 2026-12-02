package com.pacefit.ai.route

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class Pt(val x: Double, val y: Double)

object ShapeRules {
    const val MIN_POINTS = 40
    const val MAX_POINTS = 120
    const val DEFAULT_POINTS = 80
    const val DEFAULT_KM = 2.0
    const val MIN_KM = 0.5
    const val MAX_KM = 10.0
}

sealed class ShapeResult {
    data class Ok(val points: List<Pt>, val closed: Boolean) : ShapeResult()
    data class Invalid(val reason: String) : ShapeResult()
}

object PathMath {
    fun dist(a: Pt, b: Pt): Double {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return sqrt(dx * dx + dy * dy)
    }

    fun length(points: List<Pt>, closed: Boolean): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (index in 1 until points.size) total += dist(points[index - 1], points[index])
        if (closed) total += dist(points.last(), points.first())
        return total
    }

    fun bounds(points: List<Pt>): DoubleArray {
        var minX = Double.MAX_VALUE
        var minY = Double.MAX_VALUE
        var maxX = -Double.MAX_VALUE
        var maxY = -Double.MAX_VALUE
        for (point in points) {
            minX = min(minX, point.x)
            maxX = max(maxX, point.x)
            minY = min(minY, point.y)
            maxY = max(maxY, point.y)
        }
        return doubleArrayOf(minX, minY, maxX, maxY)
    }
}

object ShapeValidator {
    fun validate(points: List<Pt>, closed: Boolean): ShapeResult {
        if (points.size < ShapeRules.MIN_POINTS) {
            return ShapeResult.Invalid("La figura tiene ${points.size} puntos; el mínimo es ${ShapeRules.MIN_POINTS}.")
        }
        if (points.size > ShapeRules.MAX_POINTS) {
            return ShapeResult.Invalid("La figura tiene ${points.size} puntos; el máximo es ${ShapeRules.MAX_POINTS}.")
        }
        for ((index, point) in points.withIndex()) {
            if (!point.x.isFinite() || !point.y.isFinite()) {
                return ShapeResult.Invalid("El punto ${index + 1} no es un número válido.")
            }
            if (point.x < 0.0 || point.x > 1.0 || point.y < 0.0 || point.y > 1.0) {
                return ShapeResult.Invalid("El punto ${index + 1} está fuera del rango 0 a 1.")
            }
        }
        if (PathMath.length(points, closed) < 0.2) {
            return ShapeResult.Invalid("La figura es demasiado pequeña o degenerada.")
        }
        return ShapeResult.Ok(points, closed)
    }
}

object Resampler {
    fun resample(points: List<Pt>, closed: Boolean, count: Int): List<Pt> {
        require(count >= 2) { "count debe ser >= 2" }
        require(points.isNotEmpty()) { "sin puntos" }
        val source = if (closed && points.first() != points.last()) points + points.first() else points
        val cumulative = DoubleArray(source.size)
        for (index in 1 until source.size) {
            cumulative[index] = cumulative[index - 1] + PathMath.dist(source[index - 1], source[index])
        }
        val total = cumulative[source.size - 1]
        if (total <= 1e-12) return List(count) { source.first() }
        val step = if (closed) total / count else total / (count - 1)
        val result = ArrayList<Pt>(count)
        var segment = 1
        for (index in 0 until count) {
            val target = index * step
            while (segment < source.size - 1 && cumulative[segment] < target) segment++
            val segmentLength = cumulative[segment] - cumulative[segment - 1]
            val fraction = if (segmentLength <= 1e-12) 0.0 else {
                ((target - cumulative[segment - 1]) / segmentLength).coerceIn(0.0, 1.0)
            }
            val from = source[segment - 1]
            val to = source[segment]
            result.add(Pt(from.x + (to.x - from.x) * fraction, from.y + (to.y - from.y) * fraction))
        }
        return result
    }
}

object ShapeNormalizer {
    fun normalize(points: List<Pt>): List<Pt> {
        if (points.isEmpty()) return points
        val bounds = PathMath.bounds(points)
        val width = bounds[2] - bounds[0]
        val height = bounds[3] - bounds[1]
        val side = max(width, height)
        if (side <= 1e-9) return points.map { Pt(0.5, 0.5) }
        val offsetX = (1.0 - width / side) / 2.0
        val offsetY = (1.0 - height / side) / 2.0
        return points.map {
            Pt(
                ((it.x - bounds[0]) / side + offsetX).coerceIn(0.0, 1.0),
                ((it.y - bounds[1]) / side + offsetY).coerceIn(0.0, 1.0),
            )
        }
    }

    fun looksClosed(normalized: List<Pt>): Boolean =
        normalized.size > 2 && PathMath.dist(normalized.first(), normalized.last()) < 0.12

    fun smooth(points: List<Pt>, closed: Boolean, passes: Int = 2): List<Pt> {
        var current = points
        repeat(passes) {
            val count = current.size
            if (count < 3) return current
            val source = current
            current = List(count) { index ->
                if (!closed && (index == 0 || index == count - 1)) {
                    source[index]
                } else {
                    val previous = source[(index - 1 + count) % count]
                    val next = source[(index + 1) % count]
                    val point = source[index]
                    Pt(
                        (previous.x + 2 * point.x + next.x) / 4.0,
                        (previous.y + 2 * point.y + next.y) / 4.0,
                    )
                }
            }
        }
        return current
    }
}

object DrawingProcessor {
    fun process(strokes: List<List<Pt>>, count: Int): ShapeResult {
        if (count < ShapeRules.MIN_POINTS || count > ShapeRules.MAX_POINTS) {
            return ShapeResult.Invalid("El número de puntos debe estar entre ${ShapeRules.MIN_POINTS} y ${ShapeRules.MAX_POINTS}.")
        }
        val raw = strokes.flatten()
        if (raw.size < 8) return ShapeResult.Invalid("Dibuja una figura más larga.")
        val normalized = ShapeNormalizer.normalize(raw)
        val closed = ShapeNormalizer.looksClosed(normalized)
        if (PathMath.length(normalized, closed) < 0.5) return ShapeResult.Invalid("El dibujo es demasiado pequeño.")
        val dense = Resampler.resample(normalized, closed, count * 2)
        val smooth = ShapeNormalizer.smooth(dense, closed)
        val finalPoints = ShapeNormalizer.normalize(Resampler.resample(smooth, closed, count))
        return ShapeValidator.validate(finalPoints, closed)
    }
}

object ShapeLibrary {
    private val house = listOf(
        Pt(0.10, 0.90), Pt(0.40, 0.90), Pt(0.40, 0.65), Pt(0.60, 0.65), Pt(0.60, 0.90), Pt(0.90, 0.90),
        Pt(0.90, 0.45), Pt(0.50, 0.10), Pt(0.10, 0.45),
    )

    private val cat = listOf(
        Pt(0.15, 0.50), Pt(0.15, 0.10), Pt(0.38, 0.27), Pt(0.50, 0.25), Pt(0.62, 0.27), Pt(0.85, 0.10),
        Pt(0.85, 0.50), Pt(0.92, 0.70), Pt(0.75, 0.90), Pt(0.50, 0.95), Pt(0.25, 0.90), Pt(0.08, 0.70),
    )

    fun heart(count: Int): ShapeResult = build(heartCurve(), count)
    fun house(count: Int): ShapeResult = build(house, count)
    fun cat(count: Int): ShapeResult = build(cat, count)

    fun byName(name: String, count: Int): ShapeResult? = when (name.trim().lowercase()) {
        "corazón", "corazon", "heart" -> heart(count)
        "gato", "cat" -> cat(count)
        "casa", "house" -> house(count)
        else -> null
    }

    private fun heartCurve(): List<Pt> {
        val result = ArrayList<Pt>(400)
        for (index in 0 until 400) {
            val t = 2 * PI * index / 400
            val x = 16 * sin(t) * sin(t) * sin(t)
            val y = 13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)
            result.add(Pt(x, -y))
        }
        return result
    }

    private fun build(base: List<Pt>, count: Int): ShapeResult {
        if (count < ShapeRules.MIN_POINTS || count > ShapeRules.MAX_POINTS) {
            return ShapeResult.Invalid("El número de puntos debe estar entre ${ShapeRules.MIN_POINTS} y ${ShapeRules.MAX_POINTS}.")
        }
        val normalized = ShapeNormalizer.normalize(base)
        val result = ShapeNormalizer.normalize(Resampler.resample(normalized, true, count))
        return ShapeValidator.validate(result, true)
    }
}

data class RouteTransform(
    val targetKm: Double = ShapeRules.DEFAULT_KM,
    val rotationDeg: Double = 0.0,
    val offsetEastM: Double = 0.0,
    val offsetNorthM: Double = 0.0,
)

object RouteGeometry {
    fun metersPerUnit(points: List<Pt>, closed: Boolean, targetKm: Double): Double {
        val length = PathMath.length(points, closed)
        return if (length <= 1e-12) 0.0 else targetKm * 1000.0 / length
    }

    fun toLocalMeters(points: List<Pt>, closed: Boolean, transform: RouteTransform): List<Pt> {
        if (points.isEmpty()) return emptyList()
        val scale = metersPerUnit(points, closed, transform.targetKm)
        val bounds = PathMath.bounds(points)
        val centerX = (bounds[0] + bounds[2]) / 2.0
        val centerY = (bounds[1] + bounds[3]) / 2.0
        val angle = Math.toRadians(transform.rotationDeg)
        val cosine = cos(angle)
        val sine = sin(angle)
        return points.map {
            val dx = (it.x - centerX) * scale
            val dy = -(it.y - centerY) * scale
            val east = dx * cosine + dy * sine
            val north = -dx * sine + dy * cosine
            Pt(east + transform.offsetEastM, north + transform.offsetNorthM)
        }
    }

    fun estimatedDistanceM(points: List<Pt>, closed: Boolean, transform: RouteTransform): Double =
        PathMath.length(toLocalMeters(points, closed, transform), closed)
}

object GeoMath {
    const val EARTH_RADIUS = 6371000.0

    fun haversine(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val first = Math.toRadians(lat1)
        val second = Math.toRadians(lat2)
        val deltaLat = second - first
        val deltaLon = Math.toRadians(lon2 - lon1)
        val value = sin(deltaLat / 2) * sin(deltaLat / 2) +
            cos(first) * cos(second) * sin(deltaLon / 2) * sin(deltaLon / 2)
        return 2 * EARTH_RADIUS * atan2(sqrt(value), sqrt(1 - value))
    }

    fun toLatLon(eastM: Double, northM: Double, lat0: Double, lon0: Double): Pair<Double, Double> {
        val lat = lat0 + Math.toDegrees(northM / EARTH_RADIUS)
        val lon = lon0 + Math.toDegrees(eastM / (EARTH_RADIUS * cos(Math.toRadians(lat0))))
        return Pair(lat, lon)
    }

    fun toLocal(lat: Double, lon: Double, lat0: Double, lon0: Double): Pt {
        val north = Math.toRadians(lat - lat0) * EARTH_RADIUS
        val east = Math.toRadians(lon - lon0) * EARTH_RADIUS * cos(Math.toRadians(lat0))
        return Pt(east, north)
    }

    fun distanceToSegment(point: Pt, from: Pt, to: Pt): Double {
        val dx = to.x - from.x
        val dy = to.y - from.y
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared <= 1e-12) return PathMath.dist(point, from)
        val fraction = (((point.x - from.x) * dx + (point.y - from.y) * dy) / lengthSquared).coerceIn(0.0, 1.0)
        return PathMath.dist(point, Pt(from.x + dx * fraction, from.y + dy * fraction))
    }

    fun distanceToPolyline(point: Pt, polyline: List<Pt>, closed: Boolean): Double {
        if (polyline.isEmpty()) return Double.MAX_VALUE
        if (polyline.size == 1) return PathMath.dist(point, polyline[0])
        var best = Double.MAX_VALUE
        for (index in 1 until polyline.size) {
            best = min(best, distanceToSegment(point, polyline[index - 1], polyline[index]))
        }
        if (closed) best = min(best, distanceToSegment(point, polyline.last(), polyline.first()))
        return best
    }

    fun coverage(planned: List<Pt>, track: List<Pt>, toleranceMeters: Double): Double {
        if (planned.isEmpty() || track.isEmpty()) return 0.0
        var hits = 0
        for (vertex in planned) {
            val near = track.any { point ->
                abs(vertex.x - point.x) <= toleranceMeters &&
                    abs(vertex.y - point.y) <= toleranceMeters &&
                    PathMath.dist(vertex, point) <= toleranceMeters
            }
            if (near) hits++
        }
        return hits.toDouble() / planned.size
    }
}

class PlannedRoute(
    val centerLat: Double,
    val centerLon: Double,
    val local: List<Pt>,
    val closed: Boolean,
) {
    fun distanceFrom(lat: Double, lon: Double): Double =
        GeoMath.distanceToPolyline(GeoMath.toLocal(lat, lon, centerLat, centerLon), local, closed)

    companion object {
        fun build(
            points: List<Pt>,
            closed: Boolean,
            transform: RouteTransform,
            lat: Double,
            lon: Double,
        ): PlannedRoute = PlannedRoute(lat, lon, RouteGeometry.toLocalMeters(points, closed, transform), closed)
    }
}
