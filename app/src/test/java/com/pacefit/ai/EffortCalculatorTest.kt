package com.pacefit.ai

import com.pacefit.ai.domain.model.MovementType
import com.pacefit.ai.domain.model.TrackPoint
import com.pacefit.ai.domain.usecase.EffortCalculator
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

/**
 * PF-004 / PF-020 — Pruebas unitarias de pendiente y esfuerzo.
 */
class EffortCalculatorTest {

    private val mass = 70.0 // kg

    private fun point(lat: Double, lon: Double, alt: Double, acc: Double? = 5.0) =
        TrackPoint(lat, lon, alt, acc)

    @Test
    fun tobler_flat_slope_near_base_speed() {
        val w = EffortCalculator.toblerSpeedKmh(0.0)
        // W = 6 * exp(-3.5 * |0.05|) ≈ 6 * exp(-0.175) ≈ 5.03
        assertTrue("Tobler flat should be around 5 km/h, was $w", w in 4.5..5.5)
    }

    @Test
    fun tobler_uphill_slower_than_flat() {
        val flat = EffortCalculator.toblerSpeedKmh(0.0)
        val up = EffortCalculator.toblerSpeedKmh(0.2)
        assertTrue("Uphill must be slower", up < flat)
    }

    @Test
    fun minetti_walking_positive_cost() {
        val cost = EffortCalculator.minettiCostWalking(0.1)
        assertTrue("Cost must be positive", cost > 0)
    }

    @Test
    fun minetti_uphill_higher_cost_than_flat() {
        val flat = EffortCalculator.minettiCostWalking(0.0)
        val up = EffortCalculator.minettiCostWalking(0.2)
        assertTrue("Uphill cost > flat cost ($up vs $flat)", up > flat)
    }

    @Test
    fun slope_clamped_to_max() {
        assertEquals(0.45, EffortCalculator.clampSlope(0.9), 1e-9)
        assertEquals(-0.45, EffortCalculator.clampSlope(-0.9), 1e-9)
        assertEquals(0.1, EffortCalculator.clampSlope(0.1), 1e-9)
    }

    @Test
    fun flat_route_near_zero_elevation() {
        val points = listOf(
            point(-16.50, -68.15, 3600.0),
            point(-16.51, -68.14, 3601.0),
            point(-16.52, -68.13, 3600.0)
        )
        val r = EffortCalculator.calculate("flat", "Flat", points, mass)
        assertTrue("Distance > 0", r.totalDistanceMeters > 0)
        assertTrue("Positive elev small", r.positiveElevationMeters < 50)
        assertTrue("Energy > 0", r.estimatedEnergyKcal > 0)
        assertTrue(r.isEstimate)
    }

    @Test
    fun uphill_more_energy_than_flat() {
        val flatPts = listOf(
            point(-16.500, -68.150, 3600.0),
            point(-16.505, -68.145, 3601.0)
        )
        val upPts = listOf(
            point(-16.500, -68.150, 3600.0),
            point(-16.505, -68.145, 3750.0)
        )
        val flat = EffortCalculator.calculate("f", "Flat", flatPts, mass)
        val up = EffortCalculator.calculate("u", "Up", upPts, mass)
        assertTrue(
            "Uphill energy (${up.estimatedEnergyKcal}) must exceed flat (${flat.estimatedEnergyKcal})",
            up.estimatedEnergyKcal > flat.estimatedEnergyKcal
        )
        assertTrue(up.positiveElevationMeters > flat.positiveElevationMeters)
    }

    @Test
    fun downhill_negative_elevation() {
        val pts = listOf(
            point(-16.50, -68.15, 3800.0),
            point(-16.51, -68.14, 3600.0)
        )
        val r = EffortCalculator.calculate("d", "Down", pts, mass)
        assertTrue(r.negativeElevationMeters > 100)
        assertTrue(r.positiveElevationMeters < 20)
    }

    @Test
    fun zero_distance_returns_zero_energy() {
        val p = point(-16.5, -68.15, 3600.0)
        val r = EffortCalculator.calculate("z", "Zero", listOf(p, p.copy()), mass)
        assertEquals(0.0, r.totalDistanceMeters, 1e-6)
        assertEquals(0.0, r.estimatedEnergyKcal, 1e-6)
    }

    @Test
    fun invalid_mass_zero_energy() {
        val pts = listOf(
            point(-16.50, -68.15, 3600.0),
            point(-16.51, -68.14, 3650.0)
        )
        val r = EffortCalculator.calculate("m", "Mass0", pts, 0.0)
        assertEquals(0.0, r.estimatedEnergyKcal, 1e-9)
        assertTrue(r.warnings.any { it.contains("Peso") })
    }

    @Test
    fun accuracy_filter_discards_noisy_points() {
        val pts = listOf(
            point(-16.50, -68.15, 3600.0, 5.0),
            point(-16.501, -68.149, 3610.0, 50.0), // > 20 m → discard
            point(-16.502, -68.148, 3620.0, 5.0)
        )
        val r = EffortCalculator.calculate("acc", "Acc", pts, mass)
        assertTrue(r.warnings.any { it.contains("precisión") || it.contains("descart") })
    }

    @Test
    fun running_mode_pending_validation() {
        val pts = listOf(
            point(-16.50, -68.15, 3600.0),
            point(-16.51, -68.14, 3650.0)
        )
        val r = EffortCalculator.calculate(
            "run", "Run", pts, mass,
            MovementType.RUNNING_PENDING_VALIDATION
        )
        assertTrue(r.warnings.any { it.contains("carrera") || it.contains("validación") })
        assertEquals(0.0, r.estimatedEnergyKcal, 1e-9)
    }

    @Test
    fun energy_conversion_factor() {
        // 1 J * 0.000239006 = kcal
        val kcal = EffortCalculator.energyKcal(1.0, 1.0, 1.0)
        assertEquals(0.000239006, kcal, 1e-12)
    }

    @Test
    fun slope_at_limits() {
        val costMax = EffortCalculator.minettiCostWalking(0.45)
        val costMin = EffortCalculator.minettiCostWalking(-0.45)
        assertTrue(costMax.isFinite() && costMin.isFinite())
    }
}
