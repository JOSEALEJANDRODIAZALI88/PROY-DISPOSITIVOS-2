package com.pacefit.ai.domain

import org.junit.Assert.*
import org.junit.Test

class MapPositionPolicyTest {
    private val fresh = MapPosition(-16.5, -68.1, 5f, 100_000)
    @Test fun recentPositionIsUsable() { assertTrue(MapPositionPolicy.usable(fresh, 101_000)) }
    @Test fun invalidCoordinatesAreRejected() {
        listOf(fresh.copy(latitude = Double.NaN), fresh.copy(latitude = 91.0),
            fresh.copy(longitude = Double.POSITIVE_INFINITY), fresh.copy(longitude = -181.0)).forEach {
            assertFalse(MapPositionPolicy.usable(it, 101_000))
        }
    }
    @Test fun staleFutureOrInvalidAccuracyIsNotCurrentLocation() {
        assertFalse(MapPositionPolicy.usable(fresh, 131_001))
        assertFalse(MapPositionPolicy.usable(fresh, 99_999))
        assertFalse(MapPositionPolicy.usable(fresh.copy(accuracyMeters = Float.NaN), 101_000))
        assertFalse(MapPositionPolicy.usable(fresh.copy(accuracyMeters = 5001f), 101_000))
    }
    @Test fun recentPreciseFixDoesNotJumpToPoorNetworkFix() {
        assertEquals(fresh, MapPositionPolicy.choose(fresh, fresh.copy(accuracyMeters = 2000f, elapsedMillis = 101_000), 101_000))
    }
    @Test fun newFixReplacesOldPositionEvenWhenApproximate() {
        val next = fresh.copy(accuracyMeters = 500f, elapsedMillis = 140_000)
        assertEquals(next, MapPositionPolicy.choose(fresh, next, 140_000))
    }
    @Test fun neitherInvalidCandidateNorExpiredCurrentIsShown() {
        assertNull(MapPositionPolicy.choose(fresh, fresh.copy(latitude = 100.0), 140_000))
    }
}
