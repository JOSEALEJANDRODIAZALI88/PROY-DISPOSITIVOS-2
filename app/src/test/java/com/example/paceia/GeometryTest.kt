package com.example.paceia

import com.example.paceia.route.DrawingProcessor
import com.example.paceia.route.GeoMath
import com.example.paceia.route.PathMath
import com.example.paceia.route.Pt
import com.example.paceia.route.RouteGeometry
import com.example.paceia.route.RouteTransform
import com.example.paceia.route.ShapeJsonParser
import com.example.paceia.route.ShapeLibrary
import com.example.paceia.route.ShapeResult
import com.example.paceia.route.ShapeValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GeometryTest {
    private fun ok(r: ShapeResult) = r as ShapeResult.Ok

    @Test fun libraryShapesHaveRequestedPointCounts() {
        for (n in listOf(40, 80, 120)) {
            assertEquals(n, ok(ShapeLibrary.heart(n)).points.size)
            assertEquals(n, ok(ShapeLibrary.cat(n)).points.size)
            assertEquals(n, ok(ShapeLibrary.house(n)).points.size)
        }
    }

    @Test fun libraryShapesAreInRangeAndClosed() {
        for (r in listOf(ShapeLibrary.heart(80), ShapeLibrary.cat(80), ShapeLibrary.house(80))) {
            val s = ok(r)
            assertTrue(s.closed)
            assertTrue(s.points.all { it.x in 0.0..1.0 && it.y in 0.0..1.0 })
        }
    }

    @Test fun heartIsRoughlySymmetricAndWiderAtTop() {
        val pts = ok(ShapeLibrary.heart(120)).points
        val cx = pts.map { it.x }.average()
        assertEquals(0.5, cx, 0.05)
        val top = pts.filter { it.y < 0.4 }
        val bottom = pts.filter { it.y > 0.8 }
        val wTop = top.maxOf { it.x } - top.minOf { it.x }
        val wBottom = bottom.maxOf { it.x } - bottom.minOf { it.x }
        assertTrue(wTop > wBottom)
    }

    @Test fun outOfPointRangeRejected() {
        val base = ok(ShapeLibrary.heart(80)).points
        assertTrue(ShapeValidator.validate(base.take(39), true) is ShapeResult.Invalid)
        assertTrue(ShapeValidator.validate(base + base.take(41), true) is ShapeResult.Invalid) // 121
        assertTrue(ShapeValidator.validate(base.take(40), true) is ShapeResult.Ok)
        assertTrue(ShapeValidator.validate(ok(ShapeLibrary.heart(120)).points, true) is ShapeResult.Ok)
    }

    @Test fun outOfRangeCoordinatesRejected() {
        val base = ok(ShapeLibrary.heart(60)).points.toMutableList()
        base[3] = Pt(1.2, 0.5)
        assertTrue(ShapeValidator.validate(base, true) is ShapeResult.Invalid)
        base[3] = Pt(Double.NaN, 0.5)
        assertTrue(ShapeValidator.validate(base, true) is ShapeResult.Invalid)
        base[3] = Pt(0.5, -0.0001)
        assertTrue(ShapeValidator.validate(base, true) is ShapeResult.Invalid)
    }

    @Test fun malformedAiResponseIsInvalid() {
        assertTrue(ShapeJsonParser.parse("esto no es json") is ShapeResult.Invalid)
        assertTrue(ShapeJsonParser.parse("{\"closed\":true}") is ShapeResult.Invalid)
        assertTrue(ShapeJsonParser.parse("{\"points\":[[0.1],[0.2,0.3]]}") is ShapeResult.Invalid)
        assertTrue(ShapeJsonParser.parse("{\"points\":[[0.1,0.2],[0.3,0.4]]}") is ShapeResult.Invalid) // pocos puntos
    }

    @Test fun validAiResponseAccepted() {
        val pts = ok(ShapeLibrary.house(50)).points
        val json = "{\"closed\":true,\"points\":[" + pts.joinToString(",") { "[${it.x},${it.y}]" } + "]}"
        val r = ok(ShapeJsonParser.parse(json))
        assertEquals(50, r.points.size)
        assertTrue(r.closed)
    }

    @Test fun defaultScaleIs2Km() {
        val pts = ok(ShapeLibrary.heart(80)).points
        val d = RouteGeometry.estimatedDistanceM(pts, true, RouteTransform())
        assertEquals(2000.0, d, 1.0)
    }

    @Test fun sizeChangesDistance() {
        val pts = ok(ShapeLibrary.cat(80)).points
        assertEquals(5000.0, RouteGeometry.estimatedDistanceM(pts, true, RouteTransform(targetKm = 5.0)), 1.0)
    }

    @Test fun rotationAndMoveDoNotDeform() {
        val pts = ok(ShapeLibrary.cat(80)).points
        val a = RouteGeometry.toLocalMeters(pts, true, RouteTransform())
        val b = RouteGeometry.toLocalMeters(pts, true, RouteTransform(rotationDeg = 137.0, offsetEastM = 300.0, offsetNorthM = -120.0))
        for (i in 0 until pts.size - 1 step 7) {
            for (j in i + 1 until pts.size step 11) {
                assertEquals(PathMath.dist(a[i], a[j]), PathMath.dist(b[i], b[j]), 1e-6)
            }
        }
        assertEquals(PathMath.length(a, true), PathMath.length(b, true), 1e-6)
    }

    @Test fun rotation90ClockwiseMapsEastToSouth() {
        val pts = listOf(Pt(0.0, 0.5), Pt(1.0, 0.5)) // línea este-oeste
        val local = RouteGeometry.toLocalMeters(pts, false, RouteTransform(targetKm = 1.0, rotationDeg = 90.0))
        // Antes: punto 2 al este; tras girar 90° horario queda al sur.
        assertEquals(0.0, local[1].x, 1e-6)
        assertTrue(local[1].y < 0)
    }

    @Test fun moveShiftsCentre() {
        val pts = ok(ShapeLibrary.house(60)).points
        val local = RouteGeometry.toLocalMeters(pts, true, RouteTransform(offsetEastM = 500.0, offsetNorthM = 250.0))
        val b = PathMath.bounds(local)
        assertEquals(500.0, (b[0] + b[2]) / 2, 1e-6)
        assertEquals(250.0, (b[1] + b[3]) / 2, 1e-6)
    }

    @Test fun openAndClosedLengthsDiffer() {
        val pts = ok(ShapeLibrary.house(60)).points
        assertTrue(PathMath.length(pts, true) > PathMath.length(pts, false))
    }

    @Test fun drawingProcessorClosedCircle() {
        val circle = (0..60).map { val t = it * 2 * Math.PI / 60; Pt(200 + 100 * Math.cos(t), 200 + 100 * Math.sin(t)) }
        val r = ok(DrawingProcessor.process(listOf(circle), 80))
        assertEquals(80, r.points.size)
        assertTrue(r.closed)
    }

    @Test fun drawingProcessorOpenLine() {
        val line = (0..30).map { Pt(10.0 + it * 5, 50.0 + it * 2.0) }
        val r = ok(DrawingProcessor.process(listOf(line), 40))
        assertFalse(r.closed)
        assertEquals(40, r.points.size)
    }

    @Test fun drawingProcessorRejectsTinyOrBadInput() {
        assertTrue(DrawingProcessor.process(emptyList(), 80) is ShapeResult.Invalid)
        assertTrue(DrawingProcessor.process(listOf(listOf(Pt(1.0, 1.0), Pt(2.0, 2.0))), 80) is ShapeResult.Invalid)
        assertTrue(DrawingProcessor.process(listOf((0..20).map { Pt(it.toDouble(), 0.0) }), 10) is ShapeResult.Invalid)
    }

    @Test fun geoMath() {
        val d = GeoMath.haversine(0.0, 0.0, 0.0, 0.01)
        assertEquals(1111.95, d, 1.0)
        val (lat, lon) = GeoMath.toLatLon(1000.0, 1000.0, -16.5, -68.15)
        val back = GeoMath.toLocal(lat, lon, -16.5, -68.15)
        assertEquals(1000.0, back.x, 0.5)
        assertEquals(1000.0, back.y, 0.5)
    }

    @Test fun distanceToPolylineAndCoverage() {
        val line = listOf(Pt(0.0, 0.0), Pt(100.0, 0.0))
        assertEquals(10.0, GeoMath.distanceToPolyline(Pt(50.0, 10.0), line, false), 1e-9)
        assertEquals(5.0, GeoMath.distanceToPolyline(Pt(105.0, 0.0), line, false), 1e-9)
        val cov = GeoMath.coverage(line + Pt(500.0, 0.0), listOf(Pt(1.0, 1.0), Pt(99.0, 0.0)), 10.0)
        assertEquals(2.0 / 3.0, cov, 1e-9)
        assertTrue(abs(cov) <= 1.0)
    }
}
