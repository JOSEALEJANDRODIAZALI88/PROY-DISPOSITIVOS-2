package com.pacefit.ai

import android.app.Application
import androidx.room.Room
import com.pacefit.ai.data.HealthDatabase
import com.pacefit.ai.data.HealthRepository
import com.pacefit.ai.data.RoomHealthRepository
import com.pacefit.ai.data.LocalRepository
import com.pacefit.ai.data.PrivatePhotoStore
import com.pacefit.ai.data.ActivityRepository
import com.pacefit.ai.data.AdvisorRepository
import com.pacefit.ai.data.FoodRepository
import com.pacefit.ai.data.HeartRateRepository
import com.pacefit.ai.data.PlannedRouteRepository
import com.pacefit.ai.data.RemoteRepository
import kotlinx.coroutines.*

open class PaceFitApplication : Application() {
    open val databaseName get() = DATABASE_NAME
    open val dataRoot get() = java.io.File(filesDir, "pacefit")
    val database: HealthDatabase by lazy {
        Room.databaseBuilder(this, HealthDatabase::class.java, databaseName)
            .addMigrations(
                HealthDatabase.MIGRATION_1_2,
                HealthDatabase.MIGRATION_2_3,
                HealthDatabase.MIGRATION_3_4,
                HealthDatabase.MIGRATION_4_5,
                HealthDatabase.MIGRATION_5_6,
                HealthDatabase.MIGRATION_6_7,
                HealthDatabase.MIGRATION_7_8,
                HealthDatabase.MIGRATION_8_9,
                HealthDatabase.MIGRATION_9_10,
            )
            .build()
    }
    val healthRepository: HealthRepository by lazy {
        RoomHealthRepository(database.profileDao(), localRepository) { initialization.join() }
    }
    val localRepository: LocalRepository by lazy {
        LocalRepository(database, PrivatePhotoStore(this, dataRoot), getDatabasePath(databaseName))
    }
    val activityRepository by lazy { ActivityRepository(database, localRepository) { remoteRepository.session.value?.userId } }
    val foodRepository by lazy { FoodRepository(database, localRepository) }
    val advisorRepository by lazy { AdvisorRepository(database, localRepository, remoteRepository::advise) }
    val heartRateRepository by lazy { HeartRateRepository(database, localRepository) }
    val plannedRouteRepository by lazy { PlannedRouteRepository(database, localRepository) }
    val remoteRepository by lazy { RemoteRepository(this, database, localRepository) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal fun recordInterruption(id: String, extraMillis: Long) {
        scope.launch { runCatching { activityRepository.change(id, "INTERRUPTED", extraMillis) } }
    }
    internal fun publishPresence(latitude: Double, longitude: Double) {
        scope.launch {
            runCatching {
                if (localRepository.presenceEnabled()) remoteRepository.publishRunnerPosition(latitude, longitude)
            }
        }
    }
    internal fun clearPresence() {
        scope.launch { runCatching { remoteRepository.clearRunnerPosition() } }
    }
    lateinit var initialization: Job
        private set
    var accountRecoveryError: Boolean = false
        private set
    override fun onCreate() {
        super.onCreate()
        initialization = scope.launch {
            // Complete acknowledged erasure BEFORE profile drafts can be restored or edited.
            runCatching { remoteRepository.restore() }.onFailure { accountRecoveryError = true }
            runCatching {
                PrivatePhotoStore(this@PaceFitApplication, java.io.File(cacheDir, "ai-preview")).clearPhotos()
                localRepository.initialize()
                activityRepository.recoverInterrupted() // Never silently resumes GPS after process death.
            }
        }
    }

    companion object { const val DATABASE_NAME = "pacefit-health.db" }
}
