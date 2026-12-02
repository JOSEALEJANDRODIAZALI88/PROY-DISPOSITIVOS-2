package com.pacefit.ai.ui

import android.location.Location
import com.pacefit.ai.data.RoutePointEntity

internal fun RoutePointEntity.connectsTo(next: RoutePointEntity): Boolean =
    sessionId == next.sessionId && next.timeMillis - timeMillis in 1L..15_000L

internal fun recordedRouteMeters(points: List<RoutePointEntity>): Double {
    val result = FloatArray(1)
    return points.asSequence().zipWithNext().sumOf { (from, to) ->
        if (!from.connectsTo(to)) {
            0.0
        } else {
            Location.distanceBetween(from.latitude, from.longitude, to.latitude, to.longitude, result)
            result[0].toDouble()
        }
    }
}
