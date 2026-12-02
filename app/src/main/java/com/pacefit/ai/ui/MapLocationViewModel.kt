package com.pacefit.ai.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import com.pacefit.ai.domain.MapPosition
import com.pacefit.ai.domain.MapPositionPolicy
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MapLocationState(
    val position: MapPosition? = null,
    val permitted: Boolean = false,
    val precise: Boolean = false,
    val servicesEnabled: Boolean = true,
    val searching: Boolean = false,
    val message: String = "Toca Mi ubicación para verte en el mapa.",
)

/** Visible-map updates only. Recording has its independent foreground-service lifecycle. */
class MapLocationViewModel(application: Application) : AndroidViewModel(application), LocationListener {
    private val manager = application.getSystemService(LocationManager::class.java)
    private val mutable = MutableStateFlow(MapLocationState())
    val state = mutable.asStateFlow()
    private var viewers = 0
    private var expiry: Job? = null
    private var observingProviders = false
    private val providersChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (viewers > 0 && intent?.action == LocationManager.PROVIDERS_CHANGED_ACTION) refresh()
        }
    }

    fun attach() {
        viewers++
        if (!observingProviders) {
            // With every provider disabled there is no LocationListener left to report re-enabling.
            ContextCompat.registerReceiver(getApplication(), providersChanged,
                IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
            observingProviders = true
        }
        refresh()
    }
    fun detach() {
        viewers = (viewers - 1).coerceAtLeast(0)
        if (viewers == 0) { stop(); stopObservingProviders() }
    }

    @SuppressLint("MissingPermission")
    fun refresh() {
        stop()
        val app = getApplication<Application>()
        val fine = app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val allowed = fine || app.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter {
            runCatching { manager.isProviderEnabled(it) }.getOrDefault(false)
        }
        val available = if (fine) providers else providers.filter { it != LocationManager.GPS_PROVIDER }
        val previous = mutable.value
        mutable.update { it.copy(permitted = allowed, precise = fine, servicesEnabled = providers.isNotEmpty(),
            position = it.position?.takeIf { p -> allowed && available.isNotEmpty() && !(previous.precise && !fine) &&
                MapPositionPolicy.usable(p, SystemClock.elapsedRealtime()) },
            searching = viewers > 0 && allowed && available.isNotEmpty(),
            message = when {
                !allowed -> "Permite la ubicación para verte en el mapa."
                providers.isEmpty() -> "La ubicación del teléfono está desactivada."
                available.isEmpty() -> "Activa la ubicación por red o permite la ubicación precisa para usar GPS."
                else -> "Buscando tu ubicación…"
            }) }
        if (!allowed || available.isEmpty() || viewers == 0) return
        var registered = false
        available.forEach { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()?.let(::onLocationChanged)
            runCatching {
                manager.requestLocationUpdates(provider, 3_000L, 0f, this, Looper.getMainLooper())
                registered = true
            }
        }
        if (!registered) mutable.update { it.copy(searching = false, message = "No se pudo acceder a la ubicación. Revisa los permisos y vuelve a intentarlo.") }
        expiry = viewModelScope.launch {
            val started = SystemClock.elapsedRealtime()
            while (true) {
                delay(5_000)
                val now = SystemClock.elapsedRealtime()
                mutable.update { old ->
                    if (old.position != null && !MapPositionPolicy.usable(old.position, now))
                        old.copy(position = null, searching = true, message = "Se perdió la señal. Buscando tu ubicación…")
                    else if (old.position == null && now - started >= 30_000)
                        old.copy(searching = false, message = "Aún no pudimos ubicarte. Prueba en un lugar abierto o vuelve a intentarlo.")
                    else old
                }
            }
        }
    }

    override fun onLocationChanged(location: Location) {
        if (viewers == 0 || !location.hasAccuracy()) return
        val candidate = MapPosition(location.latitude, location.longitude, location.accuracy, location.elapsedRealtimeNanos / 1_000_000)
        val chosen = MapPositionPolicy.choose(mutable.value.position, candidate, SystemClock.elapsedRealtime()) ?: return
        mutable.update { it.copy(position = chosen, searching = false,
            message = if (!it.precise || chosen.accuracyMeters > 100) "Ubicación aproximada · ±${chosen.accuracyMeters.toInt()} m"
                else "Tu ubicación · precisión ±${chosen.accuracyMeters.toInt()} m") }
    }
    override fun onProviderEnabled(provider: String) { refresh() }
    override fun onProviderDisabled(provider: String) { refresh() }
    @Deprecated("Platform callback")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    private fun stop() { expiry?.cancel(); expiry = null; manager.removeUpdates(this) }
    private fun stopObservingProviders() {
        if (observingProviders) {
            getApplication<Application>().unregisterReceiver(providersChanged)
            observingProviders = false
        }
    }
    override fun onCleared() { stop(); stopObservingProviders() }
}

@Composable
fun ObserveMapLocation(model: MapLocationViewModel) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, model) {
        var attached = false
        fun update() {
            val visible = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (visible && !attached) { attached = true; model.attach() }
            else if (!visible && attached) { attached = false; model.detach() }
        }
        val observer = LifecycleEventObserver { _, _ -> update() }
        owner.lifecycle.addObserver(observer); update()
        onDispose { owner.lifecycle.removeObserver(observer); if (attached) model.detach() }
    }
}
