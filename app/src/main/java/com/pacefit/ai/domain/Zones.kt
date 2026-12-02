package com.pacefit.ai.domain

import java.util.UUID
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

data class ZoneLeg(val requestId: String, val latitude: Double, val longitude: Double, val meters: Double)

object ZonePolicy {
    const val CELL_DEGREES = 0.001
    const val MAX_METERS_PER_CALL = 500.0
    private const val STEP_METERS = 50.0

    fun cellId(latitude: Double, longitude: Double): String {
        require(latitude.isFinite() && latitude in -90.0..90.0) { "Latitud no válida." }
        require(longitude.isFinite() && longitude in -180.0..180.0) { "Longitud no válida." }
        return "${floor(latitude / CELL_DEGREES).toLong()}_${floor(longitude / CELL_DEGREES).toLong()}"
    }

    fun distanceMeters(latitudeA: Double, longitudeA: Double, latitudeB: Double, longitudeB: Double): Double {
        require(latitudeA.isFinite() && latitudeA in -90.0..90.0)
        require(longitudeA.isFinite() && longitudeA in -180.0..180.0)
        require(latitudeB.isFinite() && latitudeB in -90.0..90.0)
        require(longitudeB.isFinite() && longitudeB in -180.0..180.0)
        val rad = Math.PI / 180.0
        val deltaLat = (latitudeB - latitudeA) * rad
        val deltaLng = (longitudeB - longitudeA) * rad
        val a = sin(deltaLat / 2).pow(2) +
            cos(latitudeA * rad) * cos(latitudeB * rad) * sin(deltaLng / 2).pow(2)
        return 2 * 6_371_000.0 * atan2(sqrt(a), sqrt(1 - a))
    }

    fun legs(sessionId: String, fromPointId: Long, toPointId: Long,
             latitudeA: Double, longitudeA: Double, latitudeB: Double, longitudeB: Double,
             distanceMeters: Double): List<ZoneLeg> {
        if (!distanceMeters.isFinite() || distanceMeters <= 0) return emptyList()
        cellId(latitudeA, longitudeA)
        cellId(latitudeB, longitudeB)
        val steps = ceil(distanceMeters / STEP_METERS).toInt().coerceAtLeast(1)
        val stepMeters = distanceMeters / steps
        val chunks = mutableListOf<ZoneLeg>()
        var cell = ""
        var meters = 0.0
        var latitude = latitudeA
        var longitude = longitudeA
        for (step in 0 until steps) {
            val midpoint = (step + 0.5) / steps
            val stepLatitude = latitudeA + (latitudeB - latitudeA) * midpoint
            val stepLongitude = longitudeA + (longitudeB - longitudeA) * midpoint
            val stepCell = cellId(stepLatitude, stepLongitude)
            if (stepCell != cell || meters + stepMeters > MAX_METERS_PER_CALL) {
                cell = stepCell
                meters = 0.0
                latitude = stepLatitude
                longitude = stepLongitude
            }
            meters = min(meters + stepMeters, MAX_METERS_PER_CALL)
            val previous = chunks.lastOrNull()
            if (previous != null && previous.latitude == latitude && previous.longitude == longitude) {
                chunks[chunks.lastIndex] = previous.copy(meters = meters)
            } else {
                chunks += ZoneLeg("", latitude, longitude, meters)
            }
        }
        return chunks.mapIndexed { index, leg ->
            leg.copy(
                requestId = UUID.nameUUIDFromBytes(
                    "pacefit-zone:$sessionId:$fromPointId:$toPointId:$index".toByteArray(Charsets.UTF_8)
                ).toString(),
                meters = round(leg.meters * 1_000) / 1_000,
            )
        }.filter { it.meters > 0 }
    }
}
