package com.pacefit.ai.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZonePolicyTest {
    @Test fun cellIdUsesFlooredThousandths() {
        assertEquals("0_0", ZonePolicy.cellId(0.0, 0.0))
        assertEquals("-16501_-68151", ZonePolicy.cellId(-16.5005, -68.1505))
    }

    @Test fun distanceUsesMeters() {
        assertEquals(111.19, ZonePolicy.distanceMeters(0.0, 0.0, 0.001, 0.0), 0.2)
    }

    @Test fun legsSplitAtCellsAndCallLimit() {
        val distance = ZonePolicy.distanceMeters(0.0, 0.0, 0.0, 0.012)
        val legs = ZonePolicy.legs("session", 1, 2, 0.0, 0.0, 0.0, 0.012, distance)
        assertEquals(distance, legs.sumOf { it.meters }, 0.01)
        assertTrue(legs.all { it.meters in 0.001..ZonePolicy.MAX_METERS_PER_CALL })
        assertTrue(legs.map { it.requestId }.toSet().size == legs.size)
        val repeated = ZonePolicy.legs("session", 1, 2, 0.0, 0.0, 0.0, 0.012, distance)
        assertEquals(legs.map { it.requestId }, repeated.map { it.requestId })
    }

    @Test fun longLegNeverExceedsServerLimit() {
        val distance = 3_000.0
        val legs = ZonePolicy.legs("session", 7, 9, 0.0, 0.0, 0.0, 0.03, distance)
        assertTrue(legs.isNotEmpty())
        assertTrue(legs.all { it.meters <= ZonePolicy.MAX_METERS_PER_CALL })
        assertEquals(distance, legs.sumOf { it.meters }, 0.02)
    }

    @Test fun zeroDistanceProducesNoLegs() {
        assertTrue(ZonePolicy.legs("session", 1, 2, 0.0, 0.0, 0.0, 0.0, 0.0).isEmpty())
    }
}
