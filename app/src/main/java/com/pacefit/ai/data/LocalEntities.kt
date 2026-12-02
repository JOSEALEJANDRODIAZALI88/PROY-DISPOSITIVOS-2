package com.pacefit.ai.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "transport_segments")
data class TransportSegmentEntity(
    @PrimaryKey val id: String,
    val startedAt: Long,
    val endedAt: Long,
    val distanceMeters: Double,
    val averageSpeedKmh: Double,
    val steps: Long?,
    val activity: String,
    val classification: String,
    val includedInMetrics: Boolean,
)

@Entity(tableName = "plogging_entries")
data class PloggingEntity(
    @PrimaryKey val id: String,
    val quantity: String,
    val points: Int,
    val latitude: Double,
    val longitude: Double,
    val photoName: String,
    val createdAt: Long,
)

@Entity(tableName = "urban_reports")
data class UrbanReportEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val photoName: String,
    val resolved: Boolean,
    val createdAt: Long,
)

@Entity(tableName = "local_settings")
data class LocalSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val detectionWindowSeconds: Int = 30,
    @ColumnInfo(defaultValue = "0") val sharePresence: Boolean = false,
    @ColumnInfo(defaultValue = "0") val citySetupSeen: Boolean = false,
)

@Entity(tableName = "pending_zone_meters")
data class PendingZoneMeterEntity(
    @PrimaryKey val requestId: String,
    val latitude: Double,
    val longitude: Double,
    val meters: Double,
    val createdAt: Long,
    val attempts: Int = 0,
    val owner: String? = null,
    val duration: Long? = null,
    val deltaLat: Double? = null,
    val deltaLng: Double? = null,
)

@Entity(tableName = "photo_ai_preferences")
data class PhotoAiPreference(@PrimaryKey val userId: String, val enabled: Boolean)

@Dao
interface LocalDao {
    @Query("SELECT * FROM transport_segments ORDER BY startedAt DESC")
    fun observeSegments(): Flow<List<TransportSegmentEntity>>

    @Query("SELECT * FROM plogging_entries ORDER BY createdAt DESC")
    fun observePlogging(): Flow<List<PloggingEntity>>

    @Query("SELECT * FROM urban_reports ORDER BY createdAt DESC")
    fun observeReports(): Flow<List<UrbanReportEntity>>

    @Query("SELECT * FROM local_settings WHERE id = 1")
    suspend fun settings(): LocalSettingsEntity?
    @Query("SELECT * FROM local_settings WHERE id = 1")
    fun observeSettings(): Flow<LocalSettingsEntity?>
    @Query("SELECT * FROM photo_ai_preferences")
    fun observePhotoAiPreferences(): Flow<List<PhotoAiPreference>>
    @Query("SELECT * FROM plogging_entries WHERE id = :id") suspend fun findPlogging(id: String): PloggingEntity?
    @Query("SELECT * FROM urban_reports WHERE id = :id") suspend fun findReport(id: String): UrbanReportEntity?

    @Upsert suspend fun saveSettings(settings: LocalSettingsEntity)
    @Upsert suspend fun savePhotoAiPreference(preference: PhotoAiPreference)
    @Insert suspend fun insertSegment(segment: TransportSegmentEntity)
    @Insert suspend fun insertPlogging(entry: PloggingEntity)
    @Insert suspend fun insertReport(report: UrbanReportEntity)

    @Query("UPDATE urban_reports SET resolved = :resolved WHERE id = :id")
    suspend fun resolveReport(id: String, resolved: Boolean)

    @Query("SELECT photoName FROM urban_reports WHERE id = :id")
    suspend fun reportPhoto(id: String): String?

    @Query("SELECT photoName FROM plogging_entries WHERE id = :id")
    suspend fun ploggingPhoto(id: String): String?

    @Query("DELETE FROM urban_reports WHERE id = :id")
    suspend fun deleteReport(id: String)

    @Query("DELETE FROM plogging_entries WHERE id = :id")
    suspend fun deletePlogging(id: String)

    @Query("SELECT photoName FROM urban_reports")
    suspend fun reportPhotos(): List<String>

    @Query("SELECT photoName FROM plogging_entries")
    suspend fun ploggingPhotos(): List<String>

    @Query("SELECT * FROM pending_zone_meters ORDER BY createdAt, requestId")
    suspend fun pendingZoneMeters(): List<PendingZoneMeterEntity>

    @Query("SELECT * FROM pending_zone_meters WHERE owner = :owner ORDER BY createdAt, requestId")
    suspend fun pendingForOwner(owner: String): List<PendingZoneMeterEntity>

    @Query("SELECT COUNT(*) FROM pending_zone_meters WHERE owner = :owner")
    fun countForOwner(owner: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM pending_zone_meters")
    fun observeZoneMeterCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertZoneMeter(entry: PendingZoneMeterEntity)

    @Query("DELETE FROM pending_zone_meters WHERE requestId = :requestId")
    suspend fun deleteZoneMeter(requestId: String)

    @Query("UPDATE pending_zone_meters SET attempts = attempts + 1 WHERE requestId = :requestId")
    suspend fun retryZoneMeter(requestId: String)

    @Query("DELETE FROM pending_zone_meters") suspend fun deleteZoneMeters()

    @Query("DELETE FROM transport_segments") suspend fun deleteSegments()
    @Query("DELETE FROM plogging_entries") suspend fun deletePlogging()
    @Query("DELETE FROM urban_reports") suspend fun deleteReports()
    @Query("DELETE FROM local_settings") suspend fun deleteSettings()
    @Query("DELETE FROM photo_ai_preferences") suspend fun deletePhotoAiPreferences()
}
