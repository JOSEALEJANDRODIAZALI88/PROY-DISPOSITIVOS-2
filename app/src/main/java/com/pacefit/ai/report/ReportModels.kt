package com.pacefit.ai.report

import com.pacefit.ai.data.HeartRateSampleEntity

data class ReportActivity(
    val id: String,
    val startedAt: Long,
    val endedAt: Long?,
    val state: String,
    val durationMillis: Long,
    val distanceM: Double,
)

data class ReportData(
    val userName: String?,
    val generatedAtMs: Long,
    val appVersion: String,
    val activities: List<ReportActivity>,
    val heartRate: List<HeartRateSampleEntity>,
)

data class HrSummary(
    val count: Int,
    val min: Int,
    val max: Int,
    val avg: Double,
    val bleCount: Int,
    val manualCount: Int,
)

data class ReportSummary(
    val totalActivities: Int,
    val totalDurationMillis: Long,
    val totalDistanceM: Double,
    val avgDurationMillis: Long,
    val avgPaceSecPerKm: Double?,
    val heartRate: HrSummary?,
    val heartRatePerActivity: Map<String, HrSummary>,
    val trendText: String?,
    val incompleteCount: Int,
    val recommendations: List<String>,
)
