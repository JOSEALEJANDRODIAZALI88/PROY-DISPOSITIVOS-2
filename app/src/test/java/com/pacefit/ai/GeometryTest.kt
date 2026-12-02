package com.pacefit.ai

import com.pacefit.ai.route.DrawingProcessor
import com.pacefit.ai.route.GeoMath
import com.pacefit.ai.route.PathMath
import com.pacefit.ai.route.Pt
import com.pacefit.ai.route.RouteGeometry
import com.pacefit.ai.route.RouteTransform
import com.pacefit.ai.route.ShapeJsonParser
import com.pacefit.ai.route.ShapeLibrary
import com.pacefit.ai.route.ShapeResult
import com.pacefit.ai.route.ShapeValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GeometryTest {
    private fun ok(result: ShapeResult) = result as ShapeResult.Ok

    @Test
    fun libraryShapesHaveRequestedPointCounts() {
        for (count in listOf(40, 80, 120)) {
            assertEquals(count, ok(ShapeLibrary.heart(count)).points.size)
            assertEquals(count, ok(ShapeLibrary.cat(count)).points.size)
            assertEquals(count, ok(ShapeLibrary.house(count)).points.size)
        }
    }

    @Test
    fun libraryShapesAreClosedAndInRange() {
        for (result in listOf(ShapeLibrary.heart(80), ShapeLibrary.cat(80), ShapeLibrary.house(80))) {
            val shape = ok(result)
            assertTrue(shape.closed)
            assertTrue(shape.points.all { it.x in 0.0..1.0 && it.y in 0.0..1.0 })
        }
    }

    @Test
    fun invalidPointCountsAndCoordinatesAreRejected() {
        val base = ok(ShapeLibrary.heart(80)).points
        assertTrue(ShapeValidator.validate(base.take(39), true) is ShapeResult.Invalid)
        assertTrue(ShapeValidator.validate(base + base.take(41), true) is ShapeResult.Invalid)
        assertTrue(ShapeValidator.validate(base.take(40), true) is ShapeResult.Ok)
        val outside = ok(ShapeLibrary.heart(60)).points.toMutableList()
        outside[3] = Pt(1.2, 0.5)
        assertTrue(ShapeValidator.validate(outside, true) is ShapeResult.Invalid)
        outside[3] = Pt(Double.NaN, 0.5)
        assertTrue(ShapeValidator.validate(outside, true) is ShapeResult.Invalid)
    }

    @Test
    fun malformedAiResponseIsInvalid() {
        assertTrue(ShapeJsonParser.parse("esto no es json") is ShapeResult.Invalid)
        assertTrue(ShapeJsonParser.parse("{\"closed\":true}") is ShapeResult.Invalid)
        assertTrue(ShapeJsonParser.parse("{\"points\":[[0.1],[0.2,0.3]]}") is ShapeResult.Invalid)
        assertTrue(ShapeJsonParser.parse("{\"points\":[[0.1,0.2],[0.3,0.4]]}") is ShapeResult.Invalid)
    }

    @Test
    fun validAiResponseIsAccepted() {
        val points = ok(ShapeLibrary.house(50)).points
        val json = "{\"closed\":true,\"points\":[" + points.joinToString(",") { "[${it.x},${it.y}]" } + "]}"
        val shape = ok(ShapeJsonParser.parse(json))
        assertEquals(50, shape.points.size)
        assertTrue(shape.closed)
    }

    @Test
    fun defaultAndChangedScaleMatchKilometres() {
        val heart = ok(ShapeLibrary.heart(80)).points
        assertEquals(2000.0, RouteGeometry.estimatedDistanceM(heart, true, RouteTransform()), 1.0)
        val cat = ok(ShapeLibrary.cat(80)).points
        assertEquals(5000.0, RouteGeometry.estimatedDistanceM(cat, true, RouteTransform(targetKm = 5.0)), 1.0)
    }

    @Test
    fun rotationAndMovementDoNotDeform() {
        val points = ok(ShapeLibrary.cat(80)).points
        val first = RouteGeometry.toLocalMeters(points, true, RouteTransform())
        val second = RouteGeometry.toLocalMeters(points, true,
            RouteTransform(rotationDeg = 137.0, offsetEastM = 300.0, offsetNorthM = -120.0))
        for (i in 0 until points.size - 1 step 7) {
            for (j in i + 1 until points.size step 11) {
                assertEquals(PathMath.dist(first[i], first[j]), PathMath.dist(second[i], second[j]), 1e-6)
            }
        }
        assertEquals(PathMath.length(first, true), PathMath.length(second, true), 1e-6)
    }

    @Test
    fun clockwiseRotationTurnsEastIntoSouth() {
        val points = listOf(Pt(0.0, 0.5), Pt(1.0, 0.5))
        val local = RouteGeometry.toLocalMeters(points, false,
            RouteTransform(targetKm = 1.0, rotationDeg = 90.0))
        assertEquals(0.0, local[1].x, 1e-6)
        assertTrue(local[1].y < 0)
    }

    @Test
    fun drawingProcessorAcceptsAndRejectsInput() {
        val circle = (0..60).map {
            val angle = it * 2 * Math.PI / 60
            Pt(200 + 100 * Math.cos(angle), 200 + 100 * Math.sin(angle))
        }
        val shape = ok(DrawingProcessor.process(listOf(circle), 80))
        assertEquals(80, shape.points.size)
        assertTrue(shape.closed)
        val line = (0..30).map { Pt(10.0 + it * 5, 50.0 + it * 2.0) }
        val open = ok(DrawingProcessor.process(listOf(line), 40))
        assertFalse(open.closed)
        assertTrue(DrawingProcessor.process(emptyList(), 80) is ShapeResult.Invalid)
        assertTrue(DrawingProcessor.process(listOf(listOf(Pt(1.0, 1.0), Pt(2.0, 2.0))), 80) is ShapeResult.Invalid)
    }

    @Test
    fun geoMathProjectionAndDistance() {
        val distance = GeoMath.haversine(0.0, 0.0, 0.0, 0.01)
        assertEquals(1111.95, distance, 1.0)
        val (lat, lon) = GeoMath.toLatLon(1000.0, 1000.0, -16.5, -68.15)
        val back = GeoMath.toLocal(lat, lon, -16.5, -68.15)
        assertEquals(1000.0, back.x, 0.5)
        assertEquals(1000.0, back.y, 0.5)
    }

    @Test
    fun polylineDistanceAndCoverage() {
        val line = listOf(Pt(0.0, 0.0), Pt(100.0, 0.0))
        assertEquals(10.0, GeoMath.distanceToPolyline(Pt(50.0, 10.0), line, false), 1e-9)
        assertEquals(5.0, GeoMath.distanceToPolyline(Pt(105.0, 0.0), line, false), 1e-9)
        val coverage = GeoMath.coverage(line + Pt(500.0, 0.0), listOf(Pt(1.0, 1.0), Pt(99.0, 0.0)), 10.0)
        assertEquals(2.0 / 3.0, coverage, 1e-9)
        assertTrue(abs(coverage) <= 1.0)
    }
}
