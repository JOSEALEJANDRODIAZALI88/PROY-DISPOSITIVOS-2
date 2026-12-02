package com.pacefit.ai.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pacefit.ai.domain.HealthProfile
import com.pacefit.ai.domain.ProfileSex
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

private fun SupportSQLiteDatabase.hasColumn(table: String, column: String): Boolean =
    query("PRAGMA table_info(`$table`)").use { cursor ->
        val index = cursor.getColumnIndex("name")
        var found = false
        while (cursor.moveToNext()) {
            if (cursor.getString(index) == column) {
                found = true
                break
            }
        }
        found
    }

private fun SupportSQLiteDatabase.ensureColumn(table: String, column: String, definition: String) {
    if (!hasColumn(table, column)) execSQL("ALTER TABLE `$table` ADD COLUMN `$column` $definition")
}

@Entity(tableName = "health_profile")
data class HealthProfileEntity(
    @PrimaryKey val id: Int = 1,
    val weightKg: Double,
    val heightCm: Double,
    val age: Int,
    val sex: String,
    val updatedAt: Long,
)

@Dao
interface HealthProfileDao {
    @Query("SELECT * FROM health_profile WHERE id = 1")
    fun observe(): Flow<HealthProfileEntity?>

    @Upsert
    suspend fun save(profile: HealthProfileEntity)

    @Query("DELETE FROM health_profile")
    suspend fun delete()
}

@Entity(tableName = "pace_parameters")
data class PaceParameterEntity(
    @PrimaryKey val key: String,
    val label: String,
    val value: Double,
    val unit: String,
    val source: String,
    val status: String,
    val updatedAt: Long,
)

@Entity(tableName = "heart_rate_samples", indices = [Index("measuredAt"), Index("sessionId")])
data class HeartRateSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String?,
    val bpm: Int,
    val source: String,
    val quality: String,
    val note: String?,
    val measuredAt: Long,
)

@Dao
interface HeartRateDao {
    @Query("SELECT * FROM heart_rate_samples ORDER BY measuredAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<HeartRateSampleEntity>>

    @Query("SELECT * FROM heart_rate_samples ORDER BY measuredAt")
    suspend fun all(): List<HeartRateSampleEntity>

    @Insert
    suspend fun add(sample: HeartRateSampleEntity)

    @Query("DELETE FROM heart_rate_samples")
    suspend fun deleteAll()
}

@Entity(tableName = "planned_routes")
data class PlannedRouteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val shapeName: String,
    val closed: Boolean,
    val pointsJson: String,
    val targetKm: Double,
    val rotationDeg: Double,
    val offsetEastM: Double,
    val offsetNorthM: Double,
    val repetitions: Int,
    val createdAt: Long,
)

@Dao
interface PlannedRouteDao {
    @Query("SELECT * FROM planned_routes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PlannedRouteEntity>>

    @Insert
    suspend fun add(route: PlannedRouteEntity): Long

    @Query("DELETE FROM planned_routes WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM planned_routes")
    suspend fun deleteAll()
}

@Entity(tableName = "water_logs")
data class WaterLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val milliliters: Int,
    val loggedAt: Long,
)

@Dao
interface PaceFitModulesDao {
    @Query("SELECT * FROM pace_parameters ORDER BY label")
    fun observeParameters(): Flow<List<PaceParameterEntity>>

    @Upsert
    suspend fun saveParameter(parameter: PaceParameterEntity)

    @Query("DELETE FROM pace_parameters WHERE `key` = :key")
    suspend fun deleteParameter(key: String)

    @Query("SELECT * FROM water_logs WHERE loggedAt >= :start AND loggedAt < :end ORDER BY loggedAt DESC")
    fun observeWaterLogs(start: Long, end: Long): Flow<List<WaterLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addWaterLog(log: WaterLogEntity)

    @Query("SELECT COALESCE(SUM(milliliters), 0) FROM water_logs WHERE loggedAt >= :start AND loggedAt < :end")
    suspend fun waterBetween(start: Long, end: Long): Int

    @Query("DELETE FROM water_logs WHERE id = :id")
    suspend fun deleteWaterLog(id: Long)
}

/** Public identity is deliberately separate from the private singleton health profile. */
@Entity(tableName = "social_profile")
data class SocialProfileEntity(
    @PrimaryKey val id: Int = 1,
    val userId: String,
    val photoName: String?,
    val isPublic: Boolean,
)

@Dao
interface SocialProfileDao {
    @Query("SELECT * FROM social_profile WHERE id = 1")
    fun observe(): Flow<SocialProfileEntity?>

    @Query("SELECT * FROM social_profile WHERE id = 1")
    suspend fun get(): SocialProfileEntity?

    @Upsert
    suspend fun save(profile: SocialProfileEntity)

    @Query("DELETE FROM social_profile")
    suspend fun delete()
}

@Database(
    entities = [HealthProfileEntity::class, TransportSegmentEntity::class, PloggingEntity::class,
        UrbanReportEntity::class, LocalSettingsEntity::class, ActivitySessionEntity::class,
        RoutePointEntity::class, SessionSegmentEntity::class, PublicationEntity::class,
        PendingZoneMeterEntity::class, SocialProfileEntity::class, PhotoAiPreference::class,
        PaceParameterEntity::class, WaterLogEntity::class, HeartRateSampleEntity::class,
        PlannedRouteEntity::class, FoodItemEntity::class, FoodPortionEntity::class,
        MealEntryEntity::class, AdvisorMessageEntity::class],
    version = 10,
    exportSchema = true,
)
abstract class HealthDatabase : RoomDatabase() {
    abstract fun profileDao(): HealthProfileDao
    abstract fun localDao(): LocalDao
    abstract fun activityDao(): ActivityDao
    abstract fun publicationDao(): PublicationDao
    abstract fun socialProfileDao(): SocialProfileDao
    abstract fun modulesDao(): PaceFitModulesDao
    abstract fun heartRateDao(): HeartRateDao
    abstract fun plannedRouteDao(): PlannedRouteDao
    abstract fun foodDao(): FoodDao
    abstract fun advisorDao(): AdvisorDao

    companion object {
        /** PF-008/PF-012: catálogo de alimentos, comidas y conversación del asesor. Solo añade tablas. */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE activity_sessions ADD COLUMN zoneOwner TEXT")
                db.execSQL("ALTER TABLE pending_zone_meters ADD COLUMN owner TEXT")
                db.execSQL("ALTER TABLE pending_zone_meters ADD COLUMN duration INTEGER")
                db.execSQL("ALTER TABLE pending_zone_meters ADD COLUMN deltaLat REAL")
                db.execSQL("ALTER TABLE pending_zone_meters ADD COLUMN deltaLng REAL")
            }
        }
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `food_items` (`id` TEXT NOT NULL, `fdcId` INTEGER NOT NULL, `nameEs` TEXT NOT NULL, `nameEn` TEXT NOT NULL, `category` TEXT NOT NULL, `isDrink` INTEGER NOT NULL, `kcal100` REAL NOT NULL, `protein100` REAL NOT NULL, `fat100` REAL NOT NULL, `carbs100` REAL NOT NULL, `fiber100` REAL, `sugars100` REAL, `sodiumMg100` REAL, `catalogVersion` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `food_portions` (`foodId` TEXT NOT NULL, `label` TEXT NOT NULL, `grams` REAL NOT NULL, `usdaModifier` TEXT NOT NULL, PRIMARY KEY(`foodId`, `label`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `meal_entries` (`id` TEXT NOT NULL, `foodId` TEXT NOT NULL, `foodName` TEXT NOT NULL, `mealType` TEXT NOT NULL, `grams` REAL NOT NULL, `portionLabel` TEXT, `loggedAt` INTEGER NOT NULL, `kcal` REAL NOT NULL, `proteinG` REAL NOT NULL, `fatG` REAL NOT NULL, `carbsG` REAL NOT NULL, `fiberG` REAL, `sugarsG` REAL, `sodiumMg` REAL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_entries_loggedAt` ON `meal_entries` (`loggedAt`)")
                // PF-012: conversación del asesor, solo local.
                db.execSQL("CREATE TABLE IF NOT EXISTS `advisor_messages` (`id` TEXT NOT NULL, `role` TEXT NOT NULL, `text` TEXT NOT NULL, `source` TEXT, `reason` TEXT, `urgent` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advisor_messages_createdAt` ON `advisor_messages` (`createdAt`)")
            }
        }
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `planned_routes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `shapeName` TEXT NOT NULL, `closed` INTEGER NOT NULL, `pointsJson` TEXT NOT NULL, `targetKm` REAL NOT NULL, `rotationDeg` REAL NOT NULL, `offsetEastM` REAL NOT NULL, `offsetNorthM` REAL NOT NULL, `repetitions` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
            }
        }
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `heart_rate_samples` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sessionId` TEXT, `bpm` INTEGER NOT NULL, `source` TEXT NOT NULL, `quality` TEXT NOT NULL, `note` TEXT, `measuredAt` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_heart_rate_samples_measuredAt` ON `heart_rate_samples` (`measuredAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_heart_rate_samples_sessionId` ON `heart_rate_samples` (`sessionId`)")
            }
        }
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.ensureColumn("local_settings", "sharePresence", "INTEGER NOT NULL DEFAULT 0")
                db.ensureColumn("local_settings", "citySetupSeen", "INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE TABLE IF NOT EXISTS `pending_zone_meters` (`requestId` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `meters` REAL NOT NULL, `createdAt` INTEGER NOT NULL, `attempts` INTEGER NOT NULL, PRIMARY KEY(`requestId`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `photo_ai_preferences` (`userId` TEXT NOT NULL, `enabled` INTEGER NOT NULL, PRIMARY KEY(`userId`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `social_profile` (`id` INTEGER NOT NULL, `userId` TEXT NOT NULL, `photoName` TEXT, `isPublic` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `pace_parameters` (`key` TEXT NOT NULL, `label` TEXT NOT NULL, `value` REAL NOT NULL, `unit` TEXT NOT NULL, `source` TEXT NOT NULL, `status` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`key`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `water_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `milliliters` INTEGER NOT NULL, `loggedAt` INTEGER NOT NULL)")
            }
        }
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.ensureColumn("local_settings", "sharePresence", "INTEGER NOT NULL DEFAULT 0")
                db.ensureColumn("local_settings", "citySetupSeen", "INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE TABLE IF NOT EXISTS `pending_zone_meters` (`requestId` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `meters` REAL NOT NULL, `createdAt` INTEGER NOT NULL, `attempts` INTEGER NOT NULL, PRIMARY KEY(`requestId`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `photo_ai_preferences` (`userId` TEXT NOT NULL, `enabled` INTEGER NOT NULL, PRIMARY KEY(`userId`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `social_profile` (`id` INTEGER NOT NULL, `userId` TEXT NOT NULL, `photoName` TEXT, `isPublic` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            }
        }
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `pending_zone_meters` (`requestId` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `meters` REAL NOT NULL, `createdAt` INTEGER NOT NULL, `attempts` INTEGER NOT NULL, PRIMARY KEY(`requestId`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `social_profile` (`id` INTEGER NOT NULL, `userId` TEXT NOT NULL, `photoName` TEXT, `isPublic` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            }
        }
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS activity_sessions (id TEXT NOT NULL PRIMARY KEY, startedAt INTEGER NOT NULL, endedAt INTEGER, state TEXT NOT NULL, durationMillis INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS route_points (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, sessionId TEXT NOT NULL, timeMillis INTEGER NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, accuracy REAL NOT NULL, speedKmh REAL NOT NULL, altitudeMeters REAL, pressureHpa REAL, FOREIGN KEY(sessionId) REFERENCES activity_sessions(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_route_points_sessionId ON route_points(sessionId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS session_segments (segmentId TEXT NOT NULL PRIMARY KEY, sessionId TEXT NOT NULL, FOREIGN KEY(sessionId) REFERENCES activity_sessions(id) ON DELETE CASCADE, FOREIGN KEY(segmentId) REFERENCES transport_segments(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_session_segments_sessionId ON session_segments(sessionId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS city_publications (localId TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, remoteId TEXT NOT NULL, kind TEXT NOT NULL)")
            }
        }
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS transport_segments (id TEXT NOT NULL PRIMARY KEY, startedAt INTEGER NOT NULL, endedAt INTEGER NOT NULL, distanceMeters REAL NOT NULL, averageSpeedKmh REAL NOT NULL, steps INTEGER, activity TEXT NOT NULL, classification TEXT NOT NULL, includedInMetrics INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS plogging_entries (id TEXT NOT NULL PRIMARY KEY, quantity TEXT NOT NULL, points INTEGER NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, photoName TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS urban_reports (id TEXT NOT NULL PRIMARY KEY, kind TEXT NOT NULL, description TEXT NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, photoName TEXT NOT NULL, resolved INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS local_settings (id INTEGER NOT NULL PRIMARY KEY, detectionWindowSeconds INTEGER NOT NULL)")
            }
        }
    }
}

interface HealthRepository {
    fun observe(): Flow<HealthProfile?>
    suspend fun save(profile: HealthProfile)
    suspend fun delete()
}

class RoomHealthRepository(
    private val dao: HealthProfileDao,
    private val localStorage: LocalRepository? = null,
    private val awaitReady: suspend () -> Unit = {},
) : HealthRepository {
    override fun observe(): Flow<HealthProfile?> = flow {
        awaitReady()
        localStorage?.initialize()
        emitAll(dao.observe().map { row ->
            row?.let {
                HealthProfile(
                    it.weightKg, it.heightCm, it.age,
                    ProfileSex.entries.firstOrNull { sex -> sex.name == it.sex } ?: ProfileSex.UNSPECIFIED,
                    it.updatedAt,
                )
            }
        })
    }

    override suspend fun save(profile: HealthProfile) = access {
        dao.save(
            HealthProfileEntity(
                weightKg = profile.weightKg,
                heightCm = profile.heightCm,
                age = profile.age,
                sex = profile.sex.name,
                updatedAt = profile.updatedAt,
            )
        )
    }

    override suspend fun delete() = access { dao.delete() }

    private suspend fun <T> access(block: suspend () -> T): T {
        awaitReady()
        return if (localStorage != null) localStorage.access(block) else block()
    }
}
