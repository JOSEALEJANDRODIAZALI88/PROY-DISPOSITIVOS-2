package com.example.paceia

import com.example.paceia.auth.Validators
import com.example.paceia.data.ActStatus
import com.example.paceia.data.ActivityRecord
import com.example.paceia.data.HrSample
import com.example.paceia.data.Repository
import com.example.paceia.data.Source
import com.example.paceia.report.ReportData
import com.example.paceia.report.ReportStats
import com.example.paceia.route.Pt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportAndValidatorsTest {
    private fun act(id: Long, start: Long, dur: Long, dist: Double, status: String = ActStatus.COMPLETED) =
        ActivityRecord(id, "Correr", start, start + dur * 1000, dur, dist, null, 0, status)

    private fun hr(id: Long, act: Long?, bpm: Int, src: String = Source.BLE) = HrSample(id, act, bpm, 0L, src, null, "OK")

    @Test fun emptyHistoryDoesNotInventData() {
        val s = ReportStats.summarize(ReportData(null, 0L, "1.0", emptyList(), emptyList()))
        assertEquals(0, s.totalActivities)
        assertNull(s.hr)
        assertNull(s.trendText)
        assertNull(s.avgPaceSecPerKm)
        assertTrue(s.recommendations.isNotEmpty())
    }

    @Test fun totalsOnlyCountCompleted() {
        val acts = listOf(act(1, 0, 600, 2000.0), act(2, 100000, 1200, 4000.0), act(3, 200000, 50, 100.0, ActStatus.INTERRUPTED))
        val s = ReportStats.summarize(ReportData("Ana", 0L, "1.0", acts, emptyList()))
        assertEquals(2, s.totalActivities)
        assertEquals(1800L, s.totalDurationSec)
        assertEquals(6000.0, s.totalDistanceM, 1e-9)
        assertEquals(1, s.incompleteCount)
        assertEquals(900L, s.avgDurationSec)
        assertEquals(300.0, s.avgPaceSecPerKm!!, 1e-9) // 1800 s / 6 km
    }

    @Test fun hrSummaryAndSources() {
        val h = ReportStats.summarizeHr(listOf(hr(1, 1, 60), hr(2, 1, 80), hr(3, null, 100, Source.MANUAL)))!!
        assertEquals(3, h.count)
        assertEquals(60, h.min)
        assertEquals(100, h.max)
        assertEquals(80.0, h.avg, 1e-9)
        assertEquals(2, h.bleCount)
        assertEquals(1, h.manualCount)
        assertNull(ReportStats.summarizeHr(emptyList()))
    }

    @Test fun hrPerActivityGrouping() {
        val acts = listOf(act(1, 0, 600, 1000.0))
        val s = ReportStats.summarize(ReportData(null, 0L, "1", acts, listOf(hr(1, 1, 70), hr(2, 1, 90), hr(3, null, 50))))
        assertEquals(80.0, s.hrPerActivity[1L]!!.avg, 1e-9)
        assertEquals(1, s.hrPerActivity.size)
    }

    @Test fun trendNeedsFourActivities() {
        val three = (1L..3L).map { act(it, it * 1000, 600, 1000.0 * it) }
        assertNull(ReportStats.trend(three))
        val rising = listOf(1000.0, 1000.0, 2000.0, 2000.0).mapIndexed { i, d -> act(i + 1L, i * 1000L, 600, d) }
        assertTrue(ReportStats.trend(rising)!!.contains("subió"))
        val falling = listOf(2000.0, 2000.0, 1000.0, 1000.0).mapIndexed { i, d -> act(i + 1L, i * 1000L, 600, d) }
        assertTrue(ReportStats.trend(falling)!!.contains("bajó"))
        val flat = listOf(1000.0, 1000.0, 1000.0, 1000.0).mapIndexed { i, d -> act(i + 1L, i * 1000L, 600, d) }
        assertTrue(ReportStats.trend(flat)!!.contains("estable"))
    }

    @Test fun formatting() {
        assertEquals("01:05", ReportStats.formatDuration(65))
        assertEquals("1:01:05", ReportStats.formatDuration(3665))
        assertEquals("—", ReportStats.formatPace(null))
        assertEquals("5:00 min/km", ReportStats.formatPace(300.0))
    }

    @Test fun recommendationsAlwaysIncludeMedicalCaution() {
        val r = ReportStats.recommendations(emptyList(), emptyList())
        assertTrue(r.any { it.contains("profesional de la salud") })
    }

    @Test fun emailValidation() {
        assertNotNull(Validators.email(""))
        assertNotNull(Validators.email("sin-arroba"))
        assertNotNull(Validators.email("a@b"))
        assertNull(Validators.email("ana.perez+test@correo.com"))
    }

    @Test fun passwordValidation() {
        assertNotNull(Validators.password(""))
        assertNotNull(Validators.password("abc123"))
        assertNotNull(Validators.password("abcdefgh"))
        assertNotNull(Validators.password("12345678"))
        assertNull(Validators.password("abcdefg1"))
    }

    @Test fun displayNameValidation() {
        assertNotNull(Validators.displayName("A"))
        assertNotNull(Validators.displayName("x".repeat(41)))
        assertNull(Validators.displayName("  Ana  "))
        assertTrue(Validators.avatarUrl(""))
        assertTrue(Validators.avatarUrl("https://x.y/z.jpg"))
        assertFalse(Validators.avatarUrl("http://x.y/z.jpg"))
    }

    @Test fun pointEncodingRoundTrip() {
        val pts = listOf(Pt(0.1, 0.2), Pt(0.5, 0.75), Pt(1.0, 0.0))
        assertEquals(pts, Repository.decodePoints(Repository.encodePoints(pts)))
        assertTrue(Repository.decodePoints("").isEmpty())
        assertEquals(1, Repository.decodePoints("0.1,0.2;basura;0.3").size)
    }
}
