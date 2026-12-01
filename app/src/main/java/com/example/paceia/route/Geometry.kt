package com.example.paceia.route

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Punto 2D. En figuras normalizadas: x,y en [0,1], y crece hacia abajo (como la pantalla). */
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
        for (i in 1 until points.size) total += dist(points[i - 1], points[i])
        if (closed) total += dist(points.last(), points.first())
        return total
    }

    /** [minX, minY, maxX, maxY] */
    fun bounds(points: List<Pt>): DoubleArray {
        var minX = Double.MAX_VALUE
        var minY = Double.MAX_VALUE
        var maxX = -Double.MAX_VALUE
        var maxY = -Double.MAX_VALUE
        for (p in points) {
            minX = min(minX, p.x); maxX = max(maxX, p.x)
            minY = min(minY, p.y); maxY = max(maxY, p.y)
        }
        return doubleArrayOf(minX, minY, maxX, maxY)
    }
}

/** Valida SIEMPRE las figuras (también las que vengan de una IA externa): 40–120 puntos, finitos, dentro de 0..1. */
object ShapeValidator {
    fun validate(points: List<Pt>, closed: Boolean): ShapeResult {
        if (points.size < ShapeRules.MIN_POINTS) {
            return ShapeResult.Invalid("La figura tiene ${points.size} puntos; el mínimo es ${ShapeRules.MIN_POINTS}.")
        }
        if (points.size > ShapeRules.MAX_POINTS) {
            return ShapeResult.Invalid("La figura tiene ${points.size} puntos; el máximo es ${ShapeRules.MAX_POINTS}.")
        }
        for ((i, p) in points.withIndex()) {
            if (!p.x.isFinite() || !p.y.isFinite()) {
                return ShapeResult.Invalid("El punto ${i + 1} no es un número válido.")
            }
            if (p.x < 0.0 || p.x > 1.0 || p.y < 0.0 || p.y > 1.0) {
                return ShapeResult.Invalid("El punto ${i + 1} está fuera del rango 0 a 1.")
            }
        }
        if (PathMath.length(points, closed) < 0.2) {
            return ShapeResult.Invalid("La figura es demasiado pequeña o degenerada.")
        }
        return ShapeResult.Ok(points, closed)
    }
}

object Resampler {
    /** Reparte n puntos equidistantes sobre la polilínea. En cerradas no repite el primer punto al final. */
    fun resample(points: List<Pt>, closed: Boolean, n: Int): List<Pt> {
        require(n >= 2) { "n debe ser >= 2" }
        require(points.isNotEmpty()) { "sin puntos" }
        val pts = if (closed && points.first() != points.last()) points + points.first() else points
        val cum = DoubleArray(pts.size)
        for (i in 1 until pts.size) cum[i] = cum[i - 1] + PathMath.dist(pts[i - 1], pts[i])
        val total = cum[pts.size - 1]
        if (total <= 1e-12) return List(n) { pts.first() }
        val step = if (closed) total / n else total / (n - 1)
        val out = ArrayList<Pt>(n)
        var seg = 1
        for (k in 0 until n) {
            val target = k * step
            while (seg < pts.size - 1 && cum[seg] < target) seg++
            val segLen = cum[seg] - cum[seg - 1]
            val t = if (segLen <= 1e-12) 0.0 else ((target - cum[seg - 1]) / segLen).coerceIn(0.0, 1.0)
            val a = pts[seg - 1]
            val b = pts[seg]
            out.add(Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t))
        }
        return out
    }
}

object ShapeNormalizer {
    /** Escala uniforme (sin deformar) para que el lado mayor mida 1 y centra en el cuadrado unidad. */
    fun normalize(points: List<Pt>): List<Pt> {
        if (points.isEmpty()) return points
        val b = PathMath.bounds(points)
        val w = b[2] - b[0]
        val h = b[3] - b[1]
        val side = max(w, h)
        if (side <= 1e-9) return points.map { Pt(0.5, 0.5) }
        val offX = (1.0 - w / side) / 2.0
        val offY = (1.0 - h / side) / 2.0
        return points.map {
            Pt(((it.x - b[0]) / side + offX).coerceIn(0.0, 1.0), ((it.y - b[1]) / side + offY).coerceIn(0.0, 1.0))
        }
    }

    /** Un trazo se considera cerrado si termina cerca de donde empezó (en el cuadrado unidad). */
    fun looksClosed(normalized: List<Pt>): Boolean =
        normalized.size > 2 && PathMath.dist(normalized.first(), normalized.last()) < 0.12

    fun smooth(points: List<Pt>, closed: Boolean, passes: Int = 2): List<Pt> {
        var cur = points
        for (pass in 0 until passes) {
            val n = cur.size
            if (n < 3) return cur
            val src = cur
            cur = List(n) { i ->
                if (!closed && (i == 0 || i == n - 1)) src[i] else {
                    val a = src[(i - 1 + n) % n]
                    val c = src[(i + 1) % n]
                    val b = src[i]
                    Pt((a.x + 2 * b.x + c.x) / 4.0, (a.y + 2 * b.y + c.y) / 4.0)
                }
            }
        }
        return cur
    }
}

/** Convierte los trazos dibujados (en píxeles) en una figura normalizada de n puntos. */
object DrawingProcessor {
    fun process(strokes: List<List<Pt>>, n: Int): ShapeResult {
        if (n < ShapeRules.MIN_POINTS || n > ShapeRules.MAX_POINTS) {
            return ShapeResult.Invalid("El número de puntos debe estar entre ${ShapeRules.MIN_POINTS} y ${ShapeRules.MAX_POINTS}.")
        }
        val raw = strokes.flatten()
        if (raw.size < 8) return ShapeResult.Invalid("Dibuja una figura más larga.")
        val norm = ShapeNormalizer.normalize(raw)
        val closed = ShapeNormalizer.looksClosed(norm)
        if (PathMath.length(norm, closed) < 0.5) return ShapeResult.Invalid("El dibujo es demasiado pequeño.")
        val dense = Resampler.resample(norm, closed, n * 2)
        val smooth = ShapeNormalizer.smooth(dense, closed)
        val finalPts = ShapeNormalizer.normalize(Resampler.resample(smooth, closed, n))
        return ShapeValidator.validate(finalPts, closed)
    }
}

/** Figuras predefinidas reconocibles (corazón, gato, casa), generadas localmente y sin red. */
object ShapeLibrary {
    private val HOUSE = listOf(
        Pt(0.10, 0.90), Pt(0.40, 0.90), Pt(0.40, 0.65), Pt(0.60, 0.65), Pt(0.60, 0.90), Pt(0.90, 0.90),
        Pt(0.90, 0.45), Pt(0.50, 0.10), Pt(0.10, 0.45)
    )

    // Contorno de cabeza de gato con dos orejas puntiagudas.
    private val CAT = listOf(
        Pt(0.15, 0.50), Pt(0.15, 0.10), Pt(0.38, 0.27), Pt(0.50, 0.25), Pt(0.62, 0.27), Pt(0.85, 0.10),
        Pt(0.85, 0.50), Pt(0.92, 0.70), Pt(0.75, 0.90), Pt(0.50, 0.95), Pt(0.25, 0.90), Pt(0.08, 0.70)
    )

    fun heart(n: Int): ShapeResult = build(heartCurve(), n)
    fun house(n: Int): ShapeResult = build(HOUSE, n)
    fun cat(n: Int): ShapeResult = build(CAT, n)

    /** Devuelve null si el nombre no es una figura conocida. */
    fun byName(name: String, n: Int): ShapeResult? = when (name.trim().lowercase()) {
        "corazón", "corazon", "heart" -> heart(n)
        "gato", "cat" -> cat(n)
        "casa", "house" -> house(n)
        else -> null
    }

    private fun heartCurve(): List<Pt> {
        val out = ArrayList<Pt>(400)
        for (i in 0 until 400) {
            val t = 2 * PI * i / 400
            val x = 16 * sin(t) * sin(t) * sin(t)
            val y = 13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)
            out.add(Pt(x, -y)) // y de pantalla hacia abajo
        }
        return out
    }

    private fun build(base: List<Pt>, n: Int): ShapeResult {
        if (n < ShapeRules.MIN_POINTS || n > ShapeRules.MAX_POINTS) {
            return ShapeResult.Invalid("El número de puntos debe estar entre ${ShapeRules.MIN_POINTS} y ${ShapeRules.MAX_POINTS}.")
        }
        val norm = ShapeNormalizer.normalize(base)
        val res = ShapeNormalizer.normalize(Resampler.resample(norm, true, n))
        return ShapeValidator.validate(res, true)
    }
}

data class RouteTransform(
    val targetKm: Double = ShapeRules.DEFAULT_KM,
    /** Giro en sentido horario, en grados (como un rumbo de brújula). */
    val rotationDeg: Double = 0.0,
    val offsetEastM: Double = 0.0,
    val offsetNorthM: Double = 0.0
)

/**
 * Escala: el perímetro (longitud total del recorrido) equivale a targetKm (2 km por defecto).
 * metrosPorUnidad = targetKm*1000 / longitudEnUnidadesNormalizadas. La escala es isotrópica,
 * por lo que mover, rotar o cambiar el tamaño nunca deforma la figura.
 */
object RouteGeometry {
    fun metersPerUnit(points: List<Pt>, closed: Boolean, targetKm: Double): Double {
        val len = PathMath.length(points, closed)
        return if (len <= 1e-12) 0.0 else targetKm * 1000.0 / len
    }

    /** Metros (este, norte) respecto al centro de la figura, tras escalar, rotar y desplazar. */
    fun toLocalMeters(points: List<Pt>, closed: Boolean, t: RouteTransform): List<Pt> {
        if (points.isEmpty()) return emptyList()
        val k = metersPerUnit(points, closed, t.targetKm)
        val b = PathMath.bounds(points)
        val cx = (b[0] + b[2]) / 2.0
        val cy = (b[1] + b[3]) / 2.0
        val a = Math.toRadians(t.rotationDeg)
        val ca = cos(a)
        val sa = sin(a)
        return points.map {
            val dx = (it.x - cx) * k
            val dy = -(it.y - cy) * k // norte hacia arriba
            val e = dx * ca + dy * sa
            val nn = -dx * sa + dy * ca
            Pt(e + t.offsetEastM, nn + t.offsetNorthM)
        }
    }

    fun estimatedDistanceM(points: List<Pt>, closed: Boolean, t: RouteTransform): Double =
        PathMath.length(toLocalMeters(points, closed, t), closed)
}

object GeoMath {
    const val EARTH_R = 6371000.0

    fun haversine(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dp = p2 - p1
        val dl = Math.toRadians(lon2 - lon1)
        val h = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return 2 * EARTH_R * atan2(sqrt(h), sqrt(1 - h))
    }

    /** Proyección local plana (válida para unos pocos km). */
    fun toLatLon(eastM: Double, northM: Double, lat0: Double, lon0: Double): Pair<Double, Double> {
        val lat = lat0 + Math.toDegrees(northM / EARTH_R)
        val lon = lon0 + Math.toDegrees(eastM / (EARTH_R * cos(Math.toRadians(lat0))))
        return Pair(lat, lon)
    }

    fun toLocal(lat: Double, lon: Double, lat0: Double, lon0: Double): Pt {
        val n = Math.toRadians(lat - lat0) * EARTH_R
        val e = Math.toRadians(lon - lon0) * EARTH_R * cos(Math.toRadians(lat0))
        return Pt(e, n)
    }

    fun distanceToSegment(p: Pt, a: Pt, b: Pt): Double {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len2 = dx * dx + dy * dy
        if (len2 <= 1e-12) return PathMath.dist(p, a)
        val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / len2).coerceIn(0.0, 1.0)
        return PathMath.dist(p, Pt(a.x + dx * t, a.y + dy * t))
    }

    fun distanceToPolyline(p: Pt, poly: List<Pt>, closed: Boolean): Double {
        if (poly.isEmpty()) return Double.MAX_VALUE
        if (poly.size == 1) return PathMath.dist(p, poly[0])
        var best = Double.MAX_VALUE
        for (i in 1 until poly.size) best = min(best, distanceToSegment(p, poly[i - 1], poly[i]))
        if (closed) best = min(best, distanceToSegment(p, poly.last(), poly.first()))
        return best
    }

    /** Fracción (0..1) de vértices planificados que quedan a <= tolM de algún punto realmente recorrido. */
    fun coverage(planned: List<Pt>, track: List<Pt>, tolM: Double): Double {
        if (planned.isEmpty() || track.isEmpty()) return 0.0
        var hit = 0
        for (v in planned) {
            var near = false
            for (q in track) {
                if (abs(v.x - q.x) <= tolM && abs(v.y - q.y) <= tolM && PathMath.dist(v, q) <= tolM) {
                    near = true
                    break
                }
            }
            if (near) hit++
        }
        return hit.toDouble() / planned.size
    }
}

/** Recorrido objetivo ya georreferenciado alrededor de una posición GPS real (sin ajuste a calles). */
class PlannedRoute(
    val centerLat: Double,
    val centerLon: Double,
    val local: List<Pt>,
    val closed: Boolean
) {
    fun distanceFrom(lat: Double, lon: Double): Double =
        GeoMath.distanceToPolyline(GeoMath.toLocal(lat, lon, centerLat, centerLon), local, closed)

    companion object {
        fun build(points: List<Pt>, closed: Boolean, t: RouteTransform, lat: Double, lon: Double): PlannedRoute =
            PlannedRoute(lat, lon, RouteGeometry.toLocalMeters(points, closed, t), closed)
    }
}
