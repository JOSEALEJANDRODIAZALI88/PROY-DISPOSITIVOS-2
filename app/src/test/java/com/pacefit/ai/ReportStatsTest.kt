package com.pacefit.ai

import com.pacefit.ai.data.HeartRateSampleEntity
import com.pacefit.ai.report.ReportActivity
import com.pacefit.ai.report.ReportData
import com.pacefit.ai.report.ReportStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportStatsTest {
    private fun sample(bpm: Int, source: String, sessionId: String? = null, at: Long = 1) =
        HeartRateSampleEntity(sessionId = sessionId, bpm = bpm, source = source, quality = "OK", note = null, measuredAt = at)

    private fun activity(id: String, start: Long, distance: Double, ended: Long? = start + 600_000, state: String = "FINISHED") =
        ReportActivity(id = id, startedAt = start, endedAt = ended, state = state, durationMillis = 600_000, distanceM = distance)

    @Test
    fun heartRateSummarySeparatesSources() {
        val summary = ReportStats.summarizeHeartRate(listOf(sample(70, "BLE"), sample(90, "BLE"), sample(80, "MANUAL")))
        assertNotNull(summary)
        assertEquals(3, summary!!.count)
        assertEquals(70, summary.min)
        assertEquals(90, summary.max)
        assertEquals(80.0, summary.avg, 0.001)
        assertEquals(2, summary.bleCount)
        assertEquals(1, summary.manualCount)
    }

    @Test
    fun emptyHeartRateHasNoSummary() {
        assertNull(ReportStats.summarizeHeartRate(emptyList()))
    }

    @Test
    fun summaryOnlyAddsCompletedActivities() {
        val data = ReportData(
            userName = "Ana",
            generatedAtMs = 10,
            appVersion = "test",
            activities = listOf(
                activity("a", 1_000, 1_000.0),
                activity("b", 2_000, 3_000.0),
                activity("c", 3_000, 0.0, ended = null, state = "INTERRUPTED"),
            ),
            heartRate = listOf(sample(72, "BLE", "a"), sample(88, "MANUAL", "b")),
        )
        val summary = ReportStats.summarize(data)
        assertEquals(2, summary.totalActivities)
        assertEquals(4_000.0, summary.totalDistanceM, 0.001)
        assertEquals(1_200_000L, summary.totalDurationMillis)
        assertEquals(300.0, summary.avgPaceSecPerKm!!, 0.001)
        assertEquals(1, summary.incompleteCount)
        assertEquals(2, summary.heartRatePerActivity.size)
    }

    @Test
    fun trendNeedsFourActivitiesWithDistance() {
        val three = listOf(activity("a", 1, 100.0), activity("b", 2, 100.0), activity("c", 3, 100.0))
        assertNull(ReportStats.trend(three))
        val four = listOf(
            activity("a", 1, 100.0),
            activity("b", 2, 100.0),
            activity("c", 3, 200.0),
            activity("d", 4, 200.0),
        )
        assertEquals("La distancia media por actividad subió un 100 % respecto a la etapa anterior.",
            ReportStats.trend(four))
    }

    @Test
    fun formatHelpers() {
        assertEquals("01:05", ReportStats.formatDuration(65_000))
        assertEquals("1:00:00", ReportStats.formatDuration(3_600_000))
        assertEquals("5:00 min/km", ReportStats.formatPace(300.0))
        assertEquals("—", ReportStats.formatPace(null))
        assertTrue(ReportStats.recommendations(emptyList(), emptyList()).isNotEmpty())
    }
}
