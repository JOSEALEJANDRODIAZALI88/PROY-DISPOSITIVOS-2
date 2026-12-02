package com.pacefit.ai.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pacefit.ai.domain.ActivityHint
import com.pacefit.ai.domain.DetectedSegment
import com.pacefit.ai.domain.TransportClass
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ZoneStorageTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "zone-test-${UUID.randomUUID()}.db"
    private val root = File(context.filesDir, "zone-test-${UUID.randomUUID()}")
    private lateinit var database: HealthDatabase
    private lateinit var local: LocalRepository
    private lateinit var activity: ActivityRepository

    private fun open() {
        database = Room.databaseBuilder(context, HealthDatabase::class.java, name)
            .addMigrations(HealthDatabase.MIGRATION_1_2, HealthDatabase.MIGRATION_2_3,
                HealthDatabase.MIGRATION_3_4, HealthDatabase.MIGRATION_4_5)
            .build()
        local = LocalRepository(database, PrivatePhotoStore(context, root), context.getDatabasePath(name))
        activity = ActivityRepository(database, local) { "cuenta-de-prueba" }
    }

    @Before fun prepare() = open()

    @After fun clean() {
        database.close()
        context.deleteDatabase(name)
        root.deleteRecursively()
    }

    @Test fun activeLegsQueueOnceAndSurviveReopen() = runBlocking {
        val session = activity.start()
        activity.point(RoutePointEntity(sessionId = session.id, timeMillis = 0, latitude = -16.5005,
            longitude = -68.1505, accuracy = 5.0, speedKmh = 6.0, altitudeMeters = null, pressureHpa = null), 0)
        activity.point(RoutePointEntity(sessionId = session.id, timeMillis = 5_000, latitude = -16.5005,
             longitude = -68.1503, accuracy = 5.0, speedKmh = 6.0, altitudeMeters = null, pressureHpa = null), 5_000)
        activity.segment(session.id, DetectedSegment(0, 5_000, 106.0, 6.0, 10,
            ActivityHint.WALK, TransportClass.ACTIVE))
        activity.change(session.id, "FINISHED", 0)
        activity.creditZones(session.id)
        val queued = database.localDao().pendingZoneMeters()
        assertTrue(queued.isNotEmpty())
        assertTrue(database.localDao().pendingForOwner("otra-cuenta").isEmpty())
        assertTrue(queued.all { it.meters in 0.001..500.0 })
        activity.creditZones(session.id)
        assertEquals(queued.size, database.localDao().pendingZoneMeters().size)
        database.close()
        open()
        assertEquals(queued.map { it.requestId }.toSet(),
            database.localDao().pendingZoneMeters().map { it.requestId }.toSet())
    }

    @Test fun vehicleSegmentsDoNotQueueZones() = runBlocking {
        val session = activity.start()
        activity.point(RoutePointEntity(sessionId = session.id, timeMillis = 0, latitude = 0.0,
            longitude = 0.0, accuracy = 5.0, speedKmh = 40.0, altitudeMeters = null, pressureHpa = null), 0)
        activity.point(RoutePointEntity(sessionId = session.id, timeMillis = 5_000, latitude = 0.0,
            longitude = 0.002, accuracy = 5.0, speedKmh = 40.0, altitudeMeters = null, pressureHpa = null), 5_000)
        activity.segment(session.id, DetectedSegment(0, 5_000, 222.0, 40.0, null,
            ActivityHint.VEHICLE, TransportClass.VEHICLE))
        activity.change(session.id, "FINISHED", 0)
        activity.creditZones(session.id)
        assertTrue(database.localDao().pendingZoneMeters().isEmpty())
    }

    @Test fun eraseClearsPendingZones() = runBlocking {
        val session = activity.start()
        activity.point(RoutePointEntity(sessionId = session.id, timeMillis = 0, latitude = 0.0,
            longitude = 0.0, accuracy = 5.0, speedKmh = 6.0, altitudeMeters = null, pressureHpa = null), 0)
        activity.point(RoutePointEntity(sessionId = session.id, timeMillis = 5_000, latitude = 0.0,
            longitude = 0.0002, accuracy = 5.0, speedKmh = 6.0, altitudeMeters = null, pressureHpa = null), 5_000)
        activity.segment(session.id, DetectedSegment(0, 5_000, 111.0, 6.0, 10,
            ActivityHint.WALK, TransportClass.ACTIVE))
        activity.change(session.id, "FINISHED", 0)
        activity.creditZones(session.id)
        assertTrue(database.localDao().pendingZoneMeters().isNotEmpty())
        local.eraseAll()
        assertTrue(database.localDao().pendingZoneMeters().isEmpty())
    }
}
