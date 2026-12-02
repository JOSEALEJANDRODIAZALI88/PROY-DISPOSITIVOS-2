package com.pacefit.ai.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import com.pacefit.ai.domain.ActivityHint
import com.pacefit.ai.domain.Coordinates
import com.pacefit.ai.domain.DetectedSegment
import com.pacefit.ai.domain.MovementReading
import com.pacefit.ai.domain.TransportDetector
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.sqrt

/** GPS/step sampler. Its owner (the foreground service) controls its lifetime. */
class ForegroundMovementMonitor(
    context: Context,
    windowSeconds: Int,
    private val activity: () -> ActivityHint,
    private val onReading: (Double, Boolean) -> Unit,
    private val onSegment: (DetectedSegment) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onFix: (Location, Double, Double?) -> Unit = { _, _, _ -> },
    private val onSteps: (Long) -> Unit = {},
    private val onPendingSegment: (DetectedSegment?) -> Unit = {},
) : LocationListener, SensorEventListener {
    private val locations = context.getSystemService(LocationManager::class.java)
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val detector = TransportDetector(windowSeconds)
    private val mayReadSteps = Build.VERSION.SDK_INT < 29 ||
        context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
    private var steps: Long? = null
    val hasStepSensor: Boolean get() = registeredAccelerometer || registeredStepDetector || registeredSensor
    private var previous: Location? = null
    private var registeredSensor = false
    private var registeredStepDetector = false
    private var registeredAccelerometer = false
    private var gravity = SensorManager.GRAVITY_EARTH.toDouble()
    private var aboveThreshold = false
    private var lastStepNanos: Long? = null
    private var detectedSteps = 0L
    private var running = false
    private var pressure: Double? = null

    @SuppressLint("MissingPermission")
    fun start() {
        check(locations.isProviderEnabled(LocationManager.GPS_PROVIDER)) { "Activa el GPS para detectar transporte." }
        try {
            running = true
            if (mayReadSteps) {
                sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                    registeredAccelerometer = sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
                }
                if (!registeredAccelerometer) {
                    sensors.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)?.let {
                        registeredStepDetector = sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST)
                    }
                }
                sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let {
                    registeredSensor = sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
                }
            }
            sensors.getDefaultSensor(Sensor.TYPE_PRESSURE)?.let {
                sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            }
            locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5_000L, 0f, this, Looper.getMainLooper())
        } catch (error: Exception) {
            stop()
            throw error
        }
        onStatus(if (hasStepSensor) "Esperando GPS y pasos…" else "Sin sensor de pasos: indica la actividad o el resultado será no determinado.")
    }

    fun stop() {
        running = false
        locations.removeUpdates(this)
        sensors.unregisterListener(this)
        detector.reset()
        previous = null
        steps = null
        registeredSensor = false
        registeredStepDetector = false
        registeredAccelerometer = false
        gravity = SensorManager.GRAVITY_EARTH.toDouble()
        aboveThreshold = false
        lastStepNanos = null
        detectedSteps = 0L
    }

    fun finishSegment(): DetectedSegment? = detector.finish()

    override fun onLocationChanged(location: Location) {
        if (!running) return
        if (!location.hasAccuracy() || !location.accuracy.isFinite() || location.accuracy !in 0f..20f ||
            !location.latitude.isFinite() || location.latitude !in -90.0..90.0 ||
            !location.longitude.isFinite() || location.longitude !in -180.0..180.0 ||
            SystemClock.elapsedRealtime() - location.elapsedRealtimeNanos / 1_000_000 !in 0L..15_000L
        ) {
            onStatus("Esperando una ubicación reciente con precisión de 20 m o mejor.")
            return
        }
        val previousLocation = previous
        previous = location
        val gap = previousLocation?.let { (location.elapsedRealtimeNanos - it.elapsedRealtimeNanos) / 1e9 }
        val displacement = previousLocation?.takeIf { gap != null && gap in 0.001..15.0 }
            ?.distanceTo(location)?.toDouble()
        if (previousLocation != null && displacement == null) detector.finish()?.let(onSegment)
        val speed = if (location.hasSpeed()) location.speed.toDouble() * 3.6
            else if (displacement != null && gap != null) displacement / gap * 3.6 else 0.0
        if (!speed.isFinite() || speed !in 0.0..250.0) {
            detector.reset()
            previous = null
            onPendingSegment(null)
            onStatus("Lectura de velocidad no válida; esperando GPS.")
            return
        }
        onReading(speed, steps != null)
        onFix(location, speed, pressure)
        detector.add(MovementReading(
            location.time, location.elapsedRealtimeNanos / 1_000_000, speed,
            if (registeredAccelerometer || registeredStepDetector) detectedSteps else steps, activity(), displacement,
        ))?.let(onSegment)
        onPendingSegment(detector.pending())
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!running) return
        if (registeredAccelerometer && event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            observeAcceleration(event.values, event.timestamp)
        }
        if (registeredStepDetector && event.sensor.type == Sensor.TYPE_STEP_DETECTOR &&
            event.values.firstOrNull() == 1f
        ) {
            countStep()
        }
        if (event.sensor.type == Sensor.TYPE_STEP_COUNTER) {
            val reading = event.values.firstOrNull()?.takeIf { it.isFinite() && it >= 0 }?.toLong()
            if (reading != null) {
                val delta = steps?.let { (reading - it).coerceAtLeast(0) } ?: 0L
                steps = reading
                if (!registeredAccelerometer && !registeredStepDetector) onSteps(delta)
            }
        }
        if (event.sensor.type == Sensor.TYPE_PRESSURE) {
            pressure = event.values.firstOrNull()?.toDouble()?.takeIf { it.isFinite() && it in 300.0..1100.0 }
        }
    }

    private fun observeAcceleration(values: FloatArray, timestamp: Long) {
        if (values.size < 3) return
        val (x, y, z) = values
        val magnitude = sqrt((x * x + y * y + z * z).toDouble())
        if (!magnitude.isFinite()) return
        gravity += (magnitude - gravity) * 0.05
        val motion = magnitude - gravity
        if (motion < 0.35) aboveThreshold = false
        if (motion < 1.2 || aboveThreshold) return
        aboveThreshold = true
        val previous = lastStepNanos
        if (previous == null || timestamp - previous >= 280_000_000L) {
            lastStepNanos = timestamp
            countStep()
        }
    }

    private fun countStep() {
        detectedSteps++
        onSteps(1L)
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    override fun onProviderDisabled(provider: String) {
        detector.finish()?.let(onSegment)
        previous = null
        onPendingSegment(null)
        onStatus("GPS desactivado. No se están generando tramos.")
    }
    override fun onProviderEnabled(provider: String) = Unit
    @Deprecated("Platform callback")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
}

@SuppressLint("MissingPermission")
suspend fun captureCoordinates(context: Context): Coordinates = withTimeout(30_000) {
    suspendCancellableCoroutine { continuation ->
        val manager = context.getSystemService(LocationManager::class.java)
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (location.hasAccuracy() && location.accuracy.isFinite() && location.accuracy in 0f..20f &&
                    location.latitude.isFinite() && location.latitude in -90.0..90.0 &&
                    location.longitude.isFinite() && location.longitude in -180.0..180.0 &&
                    SystemClock.elapsedRealtime() - location.elapsedRealtimeNanos / 1_000_000 in 0L..15_000L &&
                    continuation.isActive
                ) {
                    manager.removeUpdates(this)
                    continuation.resume(Coordinates(location.latitude, location.longitude))
                }
            }
            @Deprecated("Platform callback")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        continuation.invokeOnCancellation { manager.removeUpdates(listener) }
        try {
            check(manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) { "Activa el GPS o escribe las coordenadas." }
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, listener, Looper.getMainLooper())
        } catch (error: Exception) {
            manager.removeUpdates(listener)
            if (continuation.isActive) continuation.resumeWithException(error)
        }
    }
}
