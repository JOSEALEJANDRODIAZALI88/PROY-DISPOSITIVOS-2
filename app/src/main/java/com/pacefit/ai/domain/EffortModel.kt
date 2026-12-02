package com.pacefit.ai.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * PF-004 · Pendiente y esfuerzo. Lógica pura, sin Android, para poder probarla en la JVM.
 *
 * Fuentes (ver docs/PENDIENTE_ESFUERZO.md):
 *  - Tobler (1993), "Three presentations on geographical analysis and modeling": velocidad de marcha
 *    v = 6·exp(−3,5·|s + 0,05|) km/h, con s = desnivel/distancia horizontal.
 *  - Minetti et al. (2002), J Appl Physiol 93:1039–1046: coste metabólico bruto en J/(kg·m),
 *    polinomios de 5.º grado válidos para pendientes entre −0,45 y +0,45. Son DOS curvas distintas:
 *    marcha (Cw) y carrera (Cr); no se intercambian.
 *
 * Todo resultado es una ESTIMACIÓN poblacional (no medida) y no sustituye una valoración clínica.
 */
enum class Gait(val label: String) { WALK("Marcha"), RUN("Carrera") }

/** Punto del recorrido. [excluded] marca tramos en vehículo/no determinados (no suman distancia). */
data class TrackPoint(
    val timeMillis: Long,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double?,
    val excluded: Boolean = false,
)

/** Una ventana de ~30 m del recorrido tras el suavizado. [slope] ya está limitada a ±0,45. */
data class SlopeWindow(
    val lengthMeters: Double,
    val slope: Double,
    val meanAltitudeMeters: Double?,
)

data class EffortEstimate(
    val gait: Gait,
    val distanceMeters: Double,
    val windows: List<SlopeWindow>,
    /** false si no hubo altitud suficiente: la pendiente se asume 0 y se avisa al usuario. */
    val slopeKnown: Boolean,
    val ascentMeters: Double,
    val descentMeters: Double,
    val maxAbsSlope: Double,
    val clampedWindows: Int,
    val walkingSeconds: Double,
    val flatWalkingSeconds: Double,
    val kcal: Double?,
    val flatKcal: Double?,
) {
    val kcalFromSlope: Double? get() = if (kcal != null && flatKcal != null) kcal - flatKcal else null

    /** Texto breve y honesto para la pantalla. Siempre se presenta como estimación. */
    fun explanation(): String = buildString {
        append("Estimación (no medida) con el modelo de ").append(gait.label.lowercase())
        append(" de Minetti 2002 y Tobler 1993; pendiente suavizada en ventanas de 30 m y limitada a ±45 %. ")
        if (!slopeKnown) {
            append("No hubo altitud suficiente: se asumió terreno plano, así que el efecto de la subida no está incluido. ")
        } else if (kcalFromSlope != null) {
            val delta = (kcal!! - flatKcal!!).roundToInt()
            append("Frente a una ruta plana de la misma distancia, el perfil de pendiente ")
            append(
                when {
                    delta > 0 -> "añade unas $delta kcal: la subida encarece cada metro."
                    delta < 0 -> "resta unas ${-delta} kcal: predomina la bajada."
                    else -> "no cambia la energía de forma apreciable."
                },
            )
            append(' ')
        }
        append("La energía es gasto bruto (incluye el basal) y puede diferir de tu valor real.")
    }
}

object EffortModel {
    const val WINDOW_METERS = 30.0
    /** Una cola menor que esto se fusiona con la ventana anterior para no crear pendientes ruidosas. */
    const val MIN_TAIL_METERS = 15.0
    const val MAX_ABS_SLOPE = 0.45
    const val JOULES_PER_KCAL = 4184.0
    /** Transición marcha→carrera ≈ 2 m/s; provisional, solo cuando el tipo registrado no lo dice. */
    const val RUN_THRESHOLD_KMH = 7.2
    private const val MAX_GAP_MILLIS = 15_000L
    private const val EARTH_RADIUS_M = 6_371_000.0

    fun clampSlope(slope: Double): Double =
        if (slope.isFinite()) slope.coerceIn(-MAX_ABS_SLOPE, MAX_ABS_SLOPE) else 0.0

    /** Tobler: velocidad de marcha en km/h. Máximo 6 km/h en pendiente −0,05. */
    fun toblerSpeedKmh(slope: Double): Double = 6.0 * exp(-3.5 * abs(clampSlope(slope) + 0.05))

    /** Minetti 2002: coste metabólico bruto en J/(kg·m). */
    fun minettiCost(gait: Gait, slope: Double): Double {
        val i = clampSlope(slope)
        return when (gait) {
            // Cw = 280,5i⁵ − 58,7i⁴ − 76,8i³ + 51,9i² + 19,6i + 2,5
            Gait.WALK -> ((((280.5 * i - 58.7) * i - 76.8) * i + 51.9) * i + 19.6) * i + 2.5
            // Cr = 155,4i⁵ − 30,4i⁴ − 43,3i³ + 46,3i² + 19,5i + 3,6
            Gait.RUN -> ((((155.4 * i - 30.4) * i - 43.3) * i + 46.3) * i + 19.5) * i + 3.6
        }
    }

    fun joulesToKcal(joules: Double): Double = joules / JOULES_PER_KCAL
    fun kcalToJoules(kcal: Double): Double = kcal * JOULES_PER_KCAL

    /** Tipo de paso: predomina el tipo registrado por metros; si no hay, se usa la velocidad media. */
    fun chooseGait(runMeters: Double, walkMeters: Double, averageSpeedKmh: Double): Gait = when {
        runMeters > walkMeters && runMeters > 0 -> Gait.RUN
        walkMeters > 0 -> Gait.WALK
        averageSpeedKmh.isFinite() && averageSpeedKmh >= RUN_THRESHOLD_KMH -> Gait.RUN
        else -> Gait.WALK
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = (lat2 - lat1) * PI / 180.0
        val dLon = (lon2 - lon1) * PI / 180.0
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1 * PI / 180.0) * cos(lat2 * PI / 180.0) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_M * atan2(sqrt(a), sqrt(1 - a))
    }

    /**
     * Suaviza la altitud en ventanas de [WINDOW_METERS] a lo largo de la distancia y devuelve la
     * pendiente de cada ventana (diferencia central entre ventanas vecinas con datos), limitada a ±0,45.
     * [samples]: pares (distancia acumulada m, altitud m). [totalMeters]: distancia real del recorrido.
     */
    fun smooth(samples: List<Pair<Double, Double>>, totalMeters: Double): List<SlopeWindow> {
        if (!totalMeters.isFinite() || totalMeters <= 0.0) return emptyList()
        val count = (totalMeters / WINDOW_METERS).let {
            val whole = floor(it).toInt()
            val tail = totalMeters - whole * WINDOW_METERS
            if (whole == 0) 1 else if (tail >= MIN_TAIL_METERS) whole + 1 else whole
        }
        fun lengthOf(index: Int): Double =
            if (index == count - 1) totalMeters - index * WINDOW_METERS else WINDOW_METERS

        val buckets = Array(count) { mutableListOf<Pair<Double, Double>>() }
        samples.filter { it.first.isFinite() && it.second.isFinite() && it.first >= 0.0 }.forEach { sample ->
            buckets[floor(sample.first / WINDOW_METERS).toInt().coerceIn(0, count - 1)] += sample
        }
        val centers = buckets.map { b -> if (b.isEmpty()) null else b.sumOf { it.first } / b.size }
        val means = buckets.map { b -> if (b.isEmpty()) null else b.sumOf { it.second } / b.size }
        val withData = means.indices.filter { means[it] != null }
        val slopes = DoubleArray(count)
        if (withData.size >= 2) {
            for (position in withData.indices) {
                val low = withData[(position - 1).coerceAtLeast(0)]
                val high = withData[(position + 1).coerceAtMost(withData.lastIndex)]
                val run = centers[high]!! - centers[low]!!
                slopes[withData[position]] = if (run > 0) clampSlope((means[high]!! - means[low]!!) / run) else 0.0
            }
            // Ventanas sin altitud heredan la pendiente de la ventana con datos más cercana.
            for (index in 0 until count) {
                if (means[index] == null) slopes[index] = slopes[withData.minBy { abs(it - index) }]
            }
        }
        return (0 until count).map { SlopeWindow(lengthOf(it), slopes[it], means[it]) }
    }

    /** Distancia acumulada y altitudes de un recorrido; los saltos >15 s y los tramos excluidos no suman. */
    fun buildSamples(points: List<TrackPoint>): Pair<List<Pair<Double, Double>>, Double> {
        var distance = 0.0
        val samples = mutableListOf<Pair<Double, Double>>()
        points.forEachIndexed { index, point ->
            if (index > 0) {
                val previous = points[index - 1]
                val gap = point.timeMillis - previous.timeMillis
                if (!point.excluded && !previous.excluded && gap in 1L..MAX_GAP_MILLIS) {
                    distance += haversineMeters(previous.latitude, previous.longitude, point.latitude, point.longitude)
                }
            }
            val altitude = point.altitudeMeters
            if (!point.excluded && altitude != null && altitude.isFinite()) samples += distance to altitude
        }
        return samples to distance
    }

    fun estimate(points: List<TrackPoint>, gait: Gait, weightKg: Double?): EffortEstimate {
        val (samples, total) = buildSamples(points)
        return estimate(samples, total, gait, weightKg)
    }

    fun estimate(
        samples: List<Pair<Double, Double>>,
        totalMeters: Double,
        gait: Gait,
        weightKg: Double?,
    ): EffortEstimate {
        val distance = if (totalMeters.isFinite() && totalMeters > 0) totalMeters else 0.0
        val smoothed = smooth(samples, distance)
        val hasSlope = smoothed.count { it.meanAltitudeMeters != null } >= 2
        val windows = if (hasSlope) smoothed else smoothed.map { it.copy(slope = 0.0) }
        var ascent = 0.0
        var descent = 0.0
        // Desnivel = pendiente suavizada × longitud de cada ventana (cubre todo el recorrido, sin ruido punto a punto).
        windows.forEach { window ->
            val delta = window.slope * window.lengthMeters
            if (delta > 0) ascent += delta else descent -= delta
        }
        val mass = weightKg?.takeIf { it.isFinite() && it > 0 }
        var seconds = 0.0
        var flatSeconds = 0.0
        var joules = 0.0
        var flatJoules = 0.0
        windows.forEach { window ->
            seconds += window.lengthMeters / (toblerSpeedKmh(window.slope) / 3.6)
            flatSeconds += window.lengthMeters / (toblerSpeedKmh(0.0) / 3.6)
            if (mass != null) {
                joules += minettiCost(gait, window.slope) * mass * window.lengthMeters
                flatJoules += minettiCost(gait, 0.0) * mass * window.lengthMeters
            }
        }
        return EffortEstimate(
            gait = gait,
            distanceMeters = distance,
            windows = windows,
            slopeKnown = hasSlope,
            ascentMeters = ascent,
            descentMeters = descent,
            maxAbsSlope = windows.maxOfOrNull { abs(it.slope) } ?: 0.0,
            clampedWindows = windows.count { abs(it.slope) >= MAX_ABS_SLOPE - 1e-9 },
            walkingSeconds = seconds,
            flatWalkingSeconds = flatSeconds,
            kcal = if (mass != null) joulesToKcal(joules) else null,
            flatKcal = if (mass != null) joulesToKcal(flatJoules) else null,
        )
    }
}
