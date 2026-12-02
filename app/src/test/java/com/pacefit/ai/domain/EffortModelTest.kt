package com.pacefit.ai.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PF-004. Los valores de referencia se calcularon aparte con los polinomios publicados de
 * Minetti et al. (2002) y la fórmula de Tobler (1993) (ver docs/PENDIENTE_ESFUERZO.md).
 */
class EffortModelTest {
    private val metersPerDegree = 111_194.93 // R = 6 371 000 m, igual que haversineMeters

    /** Recorrido recto hacia el norte; [altitude] recibe la distancia recorrida en metros. */
    private fun track(
        totalMeters: Double,
        stepMeters: Double,
        stepMillis: Long = 1_000,
        altitude: (Double) -> Double?,
    ): List<TrackPoint> {
        val count = (totalMeters / stepMeters).toInt()
        return (0..count).map { n ->
            val d = n * stepMeters
            TrackPoint(n * stepMillis, -16.5 + d / metersPerDegree, -68.15, altitude(d))
        }
    }

    // ---- Coeficientes de referencia ----------------------------------------------------------

    @Test
    fun minettiWalkingMatchesPublishedPolynomial() {
        assertEquals(2.5, EffortModel.minettiCost(Gait.WALK, 0.0), 1e-9)
        assertEquals(4.8991, EffortModel.minettiCost(Gait.WALK, 0.1), 1e-3)
        assertEquals(7.8774, EffortModel.minettiCost(Gait.WALK, 0.2), 1e-3)
        assertEquals(1.1271, EffortModel.minettiCost(Gait.WALK, -0.1), 1e-3)
        assertEquals(1.0867, EffortModel.minettiCost(Gait.WALK, -0.2), 1e-3)
        assertEquals(17.6003, EffortModel.minettiCost(Gait.WALK, 0.45), 1e-3)
        assertEquals(3.6051, EffortModel.minettiCost(Gait.WALK, -0.45), 1e-3)
    }

    @Test
    fun minettiRunningMatchesPublishedPolynomial() {
        assertEquals(3.6, EffortModel.minettiCost(Gait.RUN, 0.0), 1e-9)
        assertEquals(5.9682, EffortModel.minettiCost(Gait.RUN, 0.1), 1e-3)
        assertEquals(9.0067, EffortModel.minettiCost(Gait.RUN, 0.2), 1e-3)
        assertEquals(2.1517, EffortModel.minettiCost(Gait.RUN, -0.1), 1e-3)
        assertEquals(1.8, EffortModel.minettiCost(Gait.RUN, -0.2), 1e-3)
        assertEquals(19.426, EffortModel.minettiCost(Gait.RUN, 0.45), 1e-3)
        assertEquals(4.0323, EffortModel.minettiCost(Gait.RUN, -0.45), 1e-3)
    }

    @Test
    fun walkingAndRunningCurvesAreNotInterchanged() {
        for (slope in listOf(-0.3, -0.1, 0.0, 0.1, 0.3)) {
            assertTrue(
                "En $slope la carrera debe costar más que la marcha en este rango",
                EffortModel.minettiCost(Gait.RUN, slope) > EffortModel.minettiCost(Gait.WALK, slope),
            )
        }
    }

    @Test
    fun toblerMatchesReferenceSpeeds() {
        assertEquals(6.0, EffortModel.toblerSpeedKmh(-0.05), 1e-9) // máximo
        assertEquals(5.0367, EffortModel.toblerSpeedKmh(0.0), 1e-3)
        assertEquals(3.5493, EffortModel.toblerSpeedKmh(0.1), 1e-3)
        assertEquals(2.5012, EffortModel.toblerSpeedKmh(0.2), 1e-3)
        assertEquals(1.0426, EffortModel.toblerSpeedKmh(0.45), 1e-3)
        // Simétrica alrededor de −0,05.
        assertEquals(EffortModel.toblerSpeedKmh(0.05), EffortModel.toblerSpeedKmh(-0.15), 1e-9)
    }

    @Test
    fun slopeIsClampedToValidatedRangeAndNonFiniteBecomesFlat() {
        assertEquals(0.45, EffortModel.clampSlope(3.0), 0.0)
        assertEquals(-0.45, EffortModel.clampSlope(-3.0), 0.0)
        assertEquals(0.0, EffortModel.clampSlope(Double.NaN), 0.0)
        assertEquals(0.0, EffortModel.clampSlope(Double.POSITIVE_INFINITY), 0.0)
        assertEquals(EffortModel.minettiCost(Gait.WALK, 0.45), EffortModel.minettiCost(Gait.WALK, 0.9), 0.0)
        assertEquals(EffortModel.toblerSpeedKmh(-0.45), EffortModel.toblerSpeedKmh(-0.9), 0.0)
    }

    @Test
    fun jouleKilocalorieConversionIsPhysical() {
        assertEquals(1.0, EffortModel.joulesToKcal(4184.0), 1e-12)
        assertEquals(4184.0, EffortModel.kcalToJoules(1.0), 1e-9)
        // 70 kg caminando 1 km en plano: 2,5 J/(kg·m) · 70 · 1000 = 175 kJ ≈ 41,83 kcal.
        val flat = EffortModel.estimate(listOf(0.0 to 3600.0, 1000.0 to 3600.0), 1000.0, Gait.WALK, 70.0)
        assertEquals(41.826, flat.kcal!!, 0.01)
        val run = EffortModel.estimate(listOf(0.0 to 3600.0, 1000.0 to 3600.0), 1000.0, Gait.RUN, 70.0)
        assertEquals(60.229, run.kcal!!, 0.01)
    }

    // ---- Suavizado en ventanas de 30 m ---------------------------------------------------------

    @Test
    fun windowsCoverTheWholeDistanceAndMergeShortTails() {
        fun lengths(total: Double) = EffortModel.smooth(emptyList(), total).map { it.lengthMeters }
        assertEquals(listOf(20.0), lengths(20.0))
        assertEquals(listOf(40.0), lengths(40.0)) // cola de 10 m se fusiona
        assertEquals(listOf(30.0, 20.0), lengths(50.0)) // cola de 20 m queda aparte
        assertEquals(listOf(30.0, 30.0, 30.0), lengths(90.0))
        assertTrue(EffortModel.smooth(emptyList(), 0.0).isEmpty())
        assertTrue(EffortModel.smooth(emptyList(), Double.NaN).isEmpty())
        for (total in listOf(33.0, 61.0, 100.0, 297.5)) {
            assertEquals(total, lengths(total).sum(), 1e-9)
        }
    }

    @Test
    fun smoothingRemovesPointToPointAltitudeNoise() {
        // Ruta plana de 600 m con ruido alterno de ±3 m cada 2 m: punto a punto daría pendientes enormes.
        val points = track(600.0, 2.0) { d -> 3600.0 + if ((d / 2.0).toInt() % 2 == 0) 3.0 else -3.0 }
        val estimate = EffortModel.estimate(points, Gait.WALK, 70.0)
        assertTrue(estimate.slopeKnown)
        assertTrue("pendiente suavizada ${estimate.maxAbsSlope}", estimate.maxAbsSlope < 0.05)
        assertEquals(600.0, estimate.distanceMeters, 1.0)
    }

    // ---- Plano frente a subida comparable ------------------------------------------------------

    @Test
    fun flatRouteVersusComparableClimb() {
        val flat = EffortModel.estimate(track(600.0, 10.0, 7_000) { 3600.0 }, Gait.WALK, 70.0)
        val climb = EffortModel.estimate(track(600.0, 10.0, 7_000) { d -> 3600.0 + 0.10 * d }, Gait.WALK, 70.0)
        // Misma distancia.
        assertEquals(flat.distanceMeters, climb.distanceMeters, 1e-6)
        assertEquals(600.0, flat.distanceMeters, 1.0)
        // Energía: 2,5 vs 4,8991 J/(kg·m) ⇒ 25,09 vs 49,18 kcal para 70 kg · 600 m.
        assertEquals(25.096, flat.kcal!!, 0.3)
        assertEquals(49.18, climb.kcal!!, 0.6)
        assertTrue(climb.kcal!! > flat.kcal!! * 1.9)
        // Tiempo: 600 m a 5,0367 km/h = 428,9 s; a 3,5493 km/h = 608,6 s.
        assertEquals(428.9, flat.walkingSeconds, 3.0)
        assertEquals(608.6, climb.walkingSeconds, 5.0)
        // El plano no tiene efecto de pendiente y la subida sí.
        assertEquals(0.0, flat.kcalFromSlope!!, 1e-6)
        assertTrue(climb.kcalFromSlope!! > 20.0)
        assertEquals(60.0, climb.ascentMeters, 2.0)
        assertEquals(0.0, flat.ascentMeters, 1e-6)
        assertEquals(0.10, climb.maxAbsSlope, 0.005)
        // La subida respecto de su referencia plana se explica en el texto.
        assertTrue(climb.explanation().contains("añade"))
        assertFalse(flat.explanation().contains("añade"))
    }

    @Test
    fun descentCostsLessThanFlatAtModerateGrades() {
        val flat = EffortModel.estimate(track(600.0, 10.0, 7_000) { 3600.0 }, Gait.WALK, 70.0)
        val down = EffortModel.estimate(track(600.0, 10.0, 7_000) { d -> 3600.0 - 0.10 * d }, Gait.WALK, 70.0)
        assertTrue(down.kcal!! < flat.kcal!!)
        assertTrue(down.kcalFromSlope!! < 0.0)
        assertEquals(60.0, down.descentMeters, 2.0)
        assertTrue(down.explanation().contains("resta"))
    }

    @Test
    fun runningClimbUsesRunningCurveNotWalkingCurve() {
        val points = track(600.0, 10.0, 7_000) { d -> 3600.0 + 0.10 * d }
        val walk = EffortModel.estimate(points, Gait.WALK, 70.0)
        val run = EffortModel.estimate(points, Gait.RUN, 70.0)
        assertEquals(5.9682 * 70.0 * 600.0 / 4184.0, run.kcal!!, 0.8)
        assertEquals(4.8991 * 70.0 * 600.0 / 4184.0, walk.kcal!!, 0.8)
        assertTrue(run.kcal!! > walk.kcal!!)
    }

    // ---- Casos límite --------------------------------------------------------------------------

    @Test
    fun extremeCliffIsClampedAndCounted() {
        // 100 m de subida en 30 m horizontales: 333 %. Se limita al rango validado.
        val points = track(120.0, 2.0) { d -> if (d < 60.0) 3600.0 else 3700.0 }
        val estimate = EffortModel.estimate(points, Gait.WALK, 70.0)
        assertEquals(0.45, estimate.maxAbsSlope, 1e-9)
        assertTrue(estimate.clampedWindows >= 1)
        assertTrue(estimate.windows.all { kotlin.math.abs(it.slope) <= 0.45 })
        assertTrue(estimate.kcal!!.isFinite())
    }

    @Test
    fun missingAltitudeAssumesFlatAndSaysSo() {
        val estimate = EffortModel.estimate(track(300.0, 10.0, 7_000) { null }, Gait.WALK, 70.0)
        assertFalse(estimate.slopeKnown)
        assertEquals(0.0, estimate.maxAbsSlope, 0.0)
        assertEquals(estimate.flatKcal!!, estimate.kcal!!, 1e-9)
        assertTrue(estimate.explanation().contains("terreno plano"))
        assertTrue(estimate.explanation().contains("Estimación"))
    }

    @Test
    fun singleAltitudeSampleIsNotEnoughForSlope() {
        val estimate = EffortModel.estimate(listOf(10.0 to 3600.0), 300.0, Gait.WALK, 70.0)
        assertFalse(estimate.slopeKnown)
    }

    @Test
    fun noWeightMeansNoEnergyButStillTime() {
        val estimate = EffortModel.estimate(track(300.0, 10.0, 7_000) { d -> 3600.0 + 0.05 * d }, Gait.WALK, null)
        assertNull(estimate.kcal)
        assertNull(estimate.flatKcal)
        assertNull(estimate.kcalFromSlope)
        assertTrue(estimate.walkingSeconds > 0)
        assertNull(EffortModel.estimate(emptyList<Pair<Double, Double>>(), 300.0, Gait.WALK, 0.0).kcal)
        assertNull(EffortModel.estimate(emptyList<Pair<Double, Double>>(), 300.0, Gait.WALK, Double.NaN).kcal)
        assertNull(EffortModel.estimate(emptyList<Pair<Double, Double>>(), 300.0, Gait.WALK, -5.0).kcal)
    }

    @Test
    fun emptyAndSinglePointTracksAreZero() {
        val empty = EffortModel.estimate(emptyList<TrackPoint>(), Gait.WALK, 70.0)
        assertEquals(0.0, empty.distanceMeters, 0.0)
        assertEquals(0.0, empty.kcal!!, 0.0)
        assertTrue(empty.windows.isEmpty())
        val one = EffortModel.estimate(listOf(TrackPoint(0, -16.5, -68.15, 3600.0)), Gait.WALK, 70.0)
        assertEquals(0.0, one.distanceMeters, 0.0)
    }

    @Test
    fun gpsGapsAndVehicleSegmentsDoNotAddDistance() {
        val base = track(100.0, 10.0, 7_000) { 3600.0 }
        val full = EffortModel.buildSamples(base).second
        assertEquals(100.0, full, 0.5)
        // Hueco de 40 s entre dos puntos: ese tramo no suma (no se inventa distancia).
        val withGap = base.mapIndexed { i, p -> if (i >= 5) p.copy(timeMillis = p.timeMillis + 40_000) else p }
        assertEquals(90.0, EffortModel.buildSamples(withGap).second, 0.5)
        // Puntos en vehículo: ni distancia ni altitud.
        val vehicle = base.mapIndexed { i, p -> if (i in 3..6) p.copy(excluded = true) else p }
        val (samples, distance) = EffortModel.buildSamples(vehicle)
        assertEquals(50.0, distance, 0.5)
        assertEquals(base.size - 4, samples.size)
        // Tiempo no creciente: no suma.
        val reversed = listOf(base[1], base[0])
        assertEquals(0.0, EffortModel.buildSamples(reversed).second, 0.0)
    }

    @Test
    fun gaitChoiceFollowsRecordedTypeThenSpeed() {
        assertEquals(Gait.RUN, EffortModel.chooseGait(800.0, 200.0, 5.0))
        assertEquals(Gait.WALK, EffortModel.chooseGait(200.0, 800.0, 12.0))
        assertEquals(Gait.WALK, EffortModel.chooseGait(0.0, 100.0, 12.0))
        assertEquals(Gait.RUN, EffortModel.chooseGait(0.0, 0.0, 9.0))
        assertEquals(Gait.WALK, EffortModel.chooseGait(0.0, 0.0, 5.0))
        assertEquals(Gait.WALK, EffortModel.chooseGait(0.0, 0.0, Double.NaN))
    }

    @Test
    fun explanationIsAlwaysLabelledAsEstimate() {
        val estimate = EffortModel.estimate(track(300.0, 10.0, 7_000) { d -> 3600.0 + 0.10 * d }, Gait.WALK, 70.0)
        val text = estimate.explanation()
        assertTrue(text.startsWith("Estimación"))
        assertTrue(text.contains("30 m"))
        assertTrue(text.contains("45 %"))
        assertNotNull(estimate.kcalFromSlope)
    }
}
