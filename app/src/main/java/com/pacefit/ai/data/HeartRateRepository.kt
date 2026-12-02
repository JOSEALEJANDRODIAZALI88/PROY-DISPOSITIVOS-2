package com.pacefit.ai.data

import com.pacefit.ai.ble.HeartRateMeasurement
import com.pacefit.ai.ble.Quality
import kotlinx.coroutines.flow.Flow

class HeartRateRepository(
    private val database: HealthDatabase,
    private val local: LocalRepository,
) {
    val recent: Flow<List<HeartRateSampleEntity>> = database.heartRateDao().observeRecent(80)

    suspend fun save(
        bpm: Int,
        source: String,
        quality: String,
        sessionId: String? = null,
        note: String? = null,
    ) = local.access {
        database.heartRateDao().add(
            HeartRateSampleEntity(
                sessionId = sessionId,
                bpm = bpm,
                source = source,
                quality = quality,
                note = note,
                measuredAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun saveMeasurement(measurement: HeartRateMeasurement, sessionId: String?) = save(
        bpm = measurement.bpm,
        source = "BLE",
        quality = measurement.quality,
        sessionId = sessionId,
    )

    suspend fun saveManual(bpm: Int, sessionId: String?) = save(
        bpm = bpm,
        source = "MANUAL",
        quality = Quality.MANUAL,
        sessionId = sessionId,
    )

    suspend fun saveComparison(bandBpm: Int, manualBpm: Int, sessionId: String?) = save(
        bpm = bandBpm,
        source = "COMPARISON",
        quality = Quality.COMPARISON,
        sessionId = sessionId,
        note = "Manual: $manualBpm BPM · diferencia ${kotlin.math.abs(bandBpm - manualBpm)} BPM",
    )

    suspend fun all(): List<HeartRateSampleEntity> = local.access { database.heartRateDao().all() }

    suspend fun deleteAll() = local.access { database.heartRateDao().deleteAll() }
}
