package com.example.paceia.route

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.paceia.ble.BleHeartRateClient
import com.example.paceia.ble.ConnState
import com.example.paceia.data.ActStatus
import com.example.paceia.data.Bg
import com.example.paceia.data.Repository
import com.example.paceia.data.RouteRecord
import com.example.paceia.data.Source
import com.example.paceia.data.TrackPoint

enum class GpsStatus { OFF, NO_PERMISSION, DISABLED, WAITING_FIX, OK, LOST }

data class TrackerState(
    val active: Boolean = false,
    val activityId: Long? = null,
    val type: String = "",
    val elapsedSec: Long = 0,
    val distanceM: Double = 0.0,
    val gps: GpsStatus = GpsStatus.OFF,
    val repetitions: Int = 0,
    val route: RouteRecord? = null,
    val offRouteM: Double? = null,
    val lastLat: Double? = null,
    val lastLon: Double? = null
)

data class FinishSummary(val durationSec: Long, val distanceM: Double, val coverage: Double?, val repetitions: Int)

/**
 * Orquesta una actividad: cronómetro, GPS (LocationManager), recorrido objetivo y registro de pulso BLE.
 * Funciona mientras la app está en primer plano o el proceso vive (no hay servicio en segundo plano).
 * Todo se guarda localmente. Se usa solo desde el hilo principal.
 */
class ActivityTracker(
    private val appCtx: Context,
    private val repo: Repository,
    private val ble: BleHeartRateClient
) {
    private val handler = Handler(Looper.getMainLooper())
    private val listeners = ArrayList<(TrackerState) -> Unit>()
    private var startElapsed = 0L
    private var ticks = 0
    private var lastFixElapsed = 0L
    private var lastGood: Location? = null
    private var planned: PlannedRoute? = null
    private var locationManager: LocationManager? = null

    var state = TrackerState()
        private set

    /** Puntos reales recorridos en metros locales respecto al centro del recorrido objetivo (o al primer fix). */
    val trackLocal = ArrayList<Pt>()
    val plannedRoute: PlannedRoute? get() = planned
    private var trackOrigin: Pair<Double, Double>? = null

    fun addListener(l: (TrackerState) -> Unit) { listeners.add(l) }
    fun removeListener(l: (TrackerState) -> Unit) { listeners.remove(l) }

    private fun update(s: TrackerState) {
        state = s
        listeners.toList().forEach { it(s) }
    }

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(appCtx, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun isGpsEnabled(): Boolean =
        (appCtx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager)?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true

    fun start(type: String, route: RouteRecord?, useGps: Boolean, onResult: (Result<Long>) -> Unit) {
        if (state.active) { onResult(Result.failure(IllegalStateException("Ya hay una actividad en curso."))); return }
        val now = System.currentTimeMillis()
        Bg.run({ repo.createActivity(type, now, route?.id) }) { r ->
            r.onSuccess { id ->
                planned = null
                trackOrigin = null
                trackLocal.clear()
                lastGood = null
                ticks = 0
                startElapsed = SystemClock.elapsedRealtime()
                update(TrackerState(active = true, activityId = id, type = type, route = route, gps = GpsStatus.OFF))
                if (useGps) startGps()
                handler.postDelayed(tick, 1000)
                onResult(Result.success(id))
            }
            r.onFailure { onResult(Result.failure(it)) }
        }
    }

    fun addRepetition() { if (state.active) update(state.copy(repetitions = state.repetitions + 1)) }
    fun removeRepetition() { if (state.active && state.repetitions > 0) update(state.copy(repetitions = state.repetitions - 1)) }

    fun finish(onDone: (FinishSummary) -> Unit) {
        val s = state
        val id = s.activityId ?: return
        stopAll()
        val duration = s.elapsedSec
        val cov = planned?.let { p ->
            if (trackLocal.isEmpty()) 0.0 else GeoMath.coverage(p.local, trackLocal, 30.0)
        }
        val summary = FinishSummary(duration, s.distanceM, cov, s.repetitions)
        update(TrackerState())
        Bg.run({
            repo.finishActivity(id, System.currentTimeMillis(), duration, s.distanceM, s.repetitions, ActStatus.COMPLETED)
        }) { onDone(summary) }
    }

    /** Cancela y elimina la actividad con todos sus datos. */
    fun cancel(onDone: () -> Unit) {
        val id = state.activityId ?: return
        stopAll()
        update(TrackerState())
        Bg.run({ repo.deleteActivity(id) }) { onDone() }
    }

    private fun stopAll() {
        handler.removeCallbacks(tick)
        stopGps()
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!state.active) return
            ticks++
            val elapsed = (SystemClock.elapsedRealtime() - startElapsed) / 1000
            var gps = state.gps
            if (gps == GpsStatus.OK && SystemClock.elapsedRealtime() - lastFixElapsed > 15_000) gps = GpsStatus.LOST
            update(state.copy(elapsedSec = elapsed, gps = gps))
            if (ticks % 5 == 0) recordHr()
            handler.postDelayed(this, 1000)
        }
    }

    private fun recordHr() {
        val id = state.activityId ?: return
        if (ble.state != ConnState.CONNECTED) return
        val m = ble.freshMeasurement(6_000) ?: return
        val dev = ble.connectedAddress
        Bg.fire { repo.addHr(id, m.bpm, System.currentTimeMillis(), Source.BLE, dev, m.quality) }
    }

    // -------------------------------------------------------------------- GPS
    private val locListener = object : LocationListener {
        override fun onLocationChanged(location: Location) { onFix(location) }
        override fun onProviderEnabled(provider: String) {
            if (state.active && state.gps == GpsStatus.DISABLED) update(state.copy(gps = GpsStatus.WAITING_FIX))
        }
        override fun onProviderDisabled(provider: String) {
            if (state.active) update(state.copy(gps = GpsStatus.DISABLED))
        }
    }

    @SuppressLint("MissingPermission")
    private fun startGps() {
        if (!hasLocationPermission()) { update(state.copy(gps = GpsStatus.NO_PERMISSION)); return }
        val lm = appCtx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) { update(state.copy(gps = GpsStatus.DISABLED)); return }
        locationManager = lm
        update(state.copy(gps = if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) GpsStatus.WAITING_FIX else GpsStatus.DISABLED))
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 2f, locListener, Looper.getMainLooper())
        } catch (e: SecurityException) {
            update(state.copy(gps = GpsStatus.NO_PERMISSION))
        } catch (e: IllegalArgumentException) {
            update(state.copy(gps = GpsStatus.DISABLED))
        }
    }

    private fun stopGps() {
        try { locationManager?.removeUpdates(locListener) } catch (ignored: Exception) {}
        locationManager = null
    }

    private fun onFix(loc: Location) {
        val id = state.activityId ?: return
        lastFixElapsed = SystemClock.elapsedRealtime()
        if (loc.hasAccuracy() && loc.accuracy > 50f) {
            update(state.copy(gps = GpsStatus.WAITING_FIX)) // señal imprecisa: no se usa
            return
        }
        // El recorrido objetivo se coloca alrededor del primer fix fiable (más el desplazamiento elegido).
        val route = state.route
        if (planned == null && route != null) {
            planned = PlannedRoute.build(
                route.points, route.closed,
                RouteTransform(route.targetKm, route.rotationDeg, route.offsetEastM, route.offsetNorthM),
                loc.latitude, loc.longitude
            )
        }
        if (trackOrigin == null) trackOrigin = Pair(planned?.centerLat ?: loc.latitude, planned?.centerLon ?: loc.longitude)
        val origin = trackOrigin!!

        var dist = state.distanceM
        val prev = lastGood
        if (prev != null) {
            val d = prev.distanceTo(loc).toDouble()
            val dt = (loc.time - prev.time) / 1000.0
            val spike = dt > 0 && d / dt > 12.0 // >43 km/h a pie/corriendo: salto de GPS
            if (!spike && d >= 1.5) { dist += d; lastGood = loc }
        } else {
            lastGood = loc
        }
        trackLocal.add(GeoMath.toLocal(loc.latitude, loc.longitude, origin.first, origin.second))
        val tp = TrackPoint(loc.latitude, loc.longitude, System.currentTimeMillis(), loc.accuracy)
        Bg.fire { repo.addTrackPoint(id, tp) }
        val off = planned?.distanceFrom(loc.latitude, loc.longitude)
        update(state.copy(distanceM = dist, gps = GpsStatus.OK, offRouteM = off, lastLat = loc.latitude, lastLon = loc.longitude))
    }

    /** Posición actual en metros locales (para dibujarla), o null. */
    fun currentLocal(): Pt? {
        val lat = state.lastLat ?: return null
        val lon = state.lastLon ?: return null
        val o = trackOrigin ?: return null
        return GeoMath.toLocal(lat, lon, o.first, o.second)
    }
}
