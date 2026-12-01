package com.example.paceia.data

import com.example.paceia.route.Pt

object Source {
    const val BLE = "BLE"
    const val MANUAL = "MANUAL"
}

object ActStatus {
    const val ACTIVE = "ACTIVE"
    const val COMPLETED = "COMPLETED"
    const val INTERRUPTED = "INTERRUPTED"
}

data class ActivityRecord(
    val id: Long,
    val type: String,
    val startedAt: Long,
    val endedAt: Long?,
    val durationSec: Long,
    val distanceM: Double,
    val routeId: Long?,
    val repetitions: Int,
    val status: String
)

data class HrSample(
    val id: Long,
    val activityId: Long?,
    val bpm: Int,
    val timestamp: Long,
    val source: String,
    val deviceId: String?,
    val quality: String
)

data class RouteRecord(
    val id: Long,
    val name: String,
    val shape: String,
    val closed: Boolean,
    val points: List<Pt>,
    val targetKm: Double,
    val rotationDeg: Double,
    val offsetEastM: Double,
    val offsetNorthM: Double,
    val published: Boolean,
    val createdAt: Long
)

data class TrackPoint(val lat: Double, val lon: Double, val ts: Long, val accuracy: Float)
