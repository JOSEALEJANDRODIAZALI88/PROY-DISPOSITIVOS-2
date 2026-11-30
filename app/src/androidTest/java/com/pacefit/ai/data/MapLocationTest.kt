package com.pacefit.ai.data

import android.Manifest
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pacefit.ai.MainActivity
import com.pacefit.ai.PaceFitApplication
import com.pacefit.ai.ui.MapLocationViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** A simulated map fix is not field evidence. Never run on a personal phone. */
@RunWith(AndroidJUnit4::class)
class MapLocationTest {
    @Suppress("DEPRECATION")
    @Test fun visibleMapShowsFreshPositionWithoutRecordingAndStopsAfterDetach() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<PaceFitApplication>()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        fun shell(command: String) { instrumentation.uiAutomation.executeShellCommand(command).use {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use { input -> input.readBytes() }
        } }
        shell("pm grant ${app.packageName} ${Manifest.permission.ACCESS_FINE_LOCATION}")
        shell("pm grant ${app.packageName} ${Manifest.permission.ACCESS_COARSE_LOCATION}")
        shell("appops set ${app.packageName} android:mock_location allow")
        val manager = app.getSystemService(LocationManager::class.java)
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val model = MapLocationViewModel(app)
        try {
            app.initialization.join(); app.localRepository.eraseAll()
            manager.addTestProvider(LocationManager.GPS_PROVIDER, false, true, false, false, true, true, true,
                Criteria.POWER_LOW, Criteria.ACCURACY_FINE)
            manager.setTestProviderEnabled(LocationManager.GPS_PROVIDER, true)
            instrumentation.runOnMainSync { model.attach() }
            fun fix(latitude: Double) { manager.setTestProviderLocation(LocationManager.GPS_PROVIDER,
                Location(LocationManager.GPS_PROVIDER).apply {
                    this.latitude = latitude; longitude = -0.12; accuracy = 5f
                    time = System.currentTimeMillis(); elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                })
            }
            fix(51.5)
            val state = withTimeout(15_000) { model.state.first { it.position?.latitude == 51.5 } }
            assertEquals(5f, state.position!!.accuracyMeters)
            assertNull(app.activityRepository.unfinished())
            assertTrue(app.activityRepository.sessions.first().isEmpty())
            instrumentation.runOnMainSync { model.detach() }
            fix(51.6); delay(600)
            assertEquals(51.5, model.state.value.position!!.latitude, .00001)
        } finally {
            instrumentation.runOnMainSync { model.detach() }
            runCatching { manager.removeTestProvider(LocationManager.GPS_PROVIDER) }
            shell("appops set ${app.packageName} android:mock_location default")
            scenario.close()
        }
    }
}
