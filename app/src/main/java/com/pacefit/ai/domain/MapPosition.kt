package com.pacefit.ai.domain

/** Ephemeral map position, never a recorded route or an automatically published location. */
data class MapPosition(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val elapsedMillis: Long,
)

object MapPositionPolicy {
    fun usable(position: MapPosition, nowElapsed: Long): Boolean =
        position.latitude.isFinite() && position.latitude in -90.0..90.0 &&
            position.longitude.isFinite() && position.longitude in -180.0..180.0 &&
            position.accuracyMeters.isFinite() && position.accuracyMeters in 0f..5_000f &&
            nowElapsed - position.elapsedMillis in 0L..30_000L

    fun choose(current: MapPosition?, candidate: MapPosition, nowElapsed: Long): MapPosition? {
        if (!usable(candidate, nowElapsed)) return current?.takeIf { usable(it, nowElapsed) }
        return if (current != null && usable(current, nowElapsed) &&
            nowElapsed - current.elapsedMillis < 10_000 &&
            candidate.accuracyMeters > current.accuracyMeters * 2 + 20) current else candidate
    }
}
