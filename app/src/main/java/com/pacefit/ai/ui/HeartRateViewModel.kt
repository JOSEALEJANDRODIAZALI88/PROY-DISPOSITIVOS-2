package com.pacefit.ai.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pacefit.ai.PaceFitApplication
import com.pacefit.ai.ble.AccuracyComparison
import com.pacefit.ai.ble.BleHeartRateClient
import com.pacefit.ai.ble.BleListener
import com.pacefit.ai.ble.BlePermissions
import com.pacefit.ai.ble.ConnState
import com.pacefit.ai.ble.FoundDevice
import com.pacefit.ai.ble.HeartRateMeasurement
import com.pacefit.ai.ble.ManualHr
import com.pacefit.ai.data.HeartRateSampleEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HeartRateUiState(
    val supported: Boolean = true,
    val enabled: Boolean = false,
    val permissionGranted: Boolean = false,
    val scanning: Boolean = false,
    val connection: ConnState = ConnState.DISCONNECTED,
    val deviceName: String? = null,
    val devices: List<FoundDevice> = emptyList(),
    val measurement: HeartRateMeasurement? = null,
    val error: String? = null,
    val notice: String? = null,
)

class HeartRateViewModel(application: Application) : AndroidViewModel(application), BleListener {
    private val app get() = getApplication<PaceFitApplication>()
    private val client = BleHeartRateClient(application)
    private val mutable = MutableStateFlow(HeartRateUiState())
    val state = mutable.asStateFlow()
    val recent: kotlinx.coroutines.flow.StateFlow<List<HeartRateSampleEntity>> =
        app.heartRateRepository.recent.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private var lastAutoSaveAt = 0L

    init {
        client.addListener(this)
        refresh()
    }

    fun refresh() {
        mutable.update {
            it.copy(
                supported = client.isSupported(),
                enabled = client.isBluetoothOn(),
                permissionGranted = BlePermissions.granted(app),
                deviceName = client.connectedDeviceName,
            )
        }
    }

    fun scan(showAll: Boolean) {
        mutable.update { it.copy(error = null, notice = null) }
        client.startScan(showAll)
        refresh()
    }

    fun stopScan() {
        client.stopScan()
    }

    fun connect(address: String, name: String?) {
        mutable.update { it.copy(error = null, notice = null) }
        client.connect(address, name)
        refresh()
    }

    fun reconnect() {
        mutable.update { it.copy(error = null, notice = null) }
        client.reconnectLast()
        refresh()
    }

    fun disconnect() {
        client.disconnect()
        refresh()
    }

    fun saveCurrent() {
        val measurement = client.freshMeasurement(FRESH_MEASUREMENT_MS)
        if (measurement == null) {
            mutable.update { it.copy(error = "No hay una lectura reciente de la banda.") }
            return
        }
        viewModelScope.launch {
            runCatching {
                val session = app.activityRepository.unfinished()?.id
                app.heartRateRepository.saveMeasurement(measurement, session)
            }.onSuccess {
                mutable.update { it.copy(error = null, notice = "Lectura de ${measurement.bpm} BPM guardada.") }
            }.onFailure { error ->
                mutable.update { it.copy(error = error.message ?: "No se pudo guardar la lectura.") }
            }
        }
    }

    fun saveManual(text: String) {
        when (val result = ManualHr.validate(text)) {
            is ManualHr.Result.Invalid -> mutable.update { it.copy(error = result.message, notice = null) }
            is ManualHr.Result.Valid -> viewModelScope.launch {
                runCatching {
                    val session = app.activityRepository.unfinished()?.id
                    app.heartRateRepository.saveManual(result.bpm, session)
                }.onSuccess {
                    mutable.update { it.copy(error = null, notice = "Pulso manual de ${result.bpm} BPM guardado.") }
                }.onFailure { error ->
                    mutable.update { it.copy(error = error.message ?: "No se pudo guardar el pulso manual.") }
                }
            }
        }
    }

    fun compare(text: String) {
        val measurement = client.freshMeasurement(FRESH_MEASUREMENT_MS)
        if (measurement == null) {
            mutable.update { it.copy(error = "Conecta la banda y espera una lectura antes de comparar.", notice = null) }
            return
        }
        when (val result = ManualHr.validate(text)) {
            is ManualHr.Result.Invalid -> mutable.update { it.copy(error = result.message, notice = null) }
            is ManualHr.Result.Valid -> {
                val outcome = AccuracyComparison.evaluate(measurement.bpm, result.bpm)
                viewModelScope.launch {
                    runCatching {
                        val session = app.activityRepository.unfinished()?.id
                        app.heartRateRepository.saveComparison(measurement.bpm, result.bpm, session)
                    }.onSuccess {
                        mutable.update {
                            it.copy(error = null, notice = if (outcome.withinTolerance) {
                                "Banda ${measurement.bpm} BPM y manual ${result.bpm} BPM: diferencia ${outcome.differenceBpm} BPM dentro de ±${AccuracyComparison.TOLERANCE_BPM}."
                            } else {
                                "Diferencia de ${outcome.differenceBpm} BPM: supera la tolerancia de ±${AccuracyComparison.TOLERANCE_BPM} BPM."
                            })
                        }
                    }.onFailure { error ->
                        mutable.update { it.copy(error = error.message ?: "No se pudo guardar la comparación.") }
                    }
                }
            }
        }
    }

    fun clearMessages() {
        mutable.update { it.copy(error = null, notice = null) }
    }

    override fun onScanState(scanning: Boolean) {
        mutable.update { it.copy(scanning = scanning) }
    }

    override fun onDevices(devices: List<FoundDevice>) {
        mutable.update { it.copy(devices = devices) }
    }

    override fun onConnState(state: ConnState, deviceName: String?) {
        mutable.update { it.copy(connection = state, deviceName = deviceName ?: it.deviceName) }
    }

    override fun onMeasurement(measurement: HeartRateMeasurement) {
        mutable.update { it.copy(measurement = measurement) }
        val now = SystemClock.elapsedRealtime()
        if (now - lastAutoSaveAt < AUTO_SAVE_INTERVAL_MS) return
        lastAutoSaveAt = now
        viewModelScope.launch {
            runCatching {
                val session = app.activityRepository.unfinished()?.id
                if (session != null) app.heartRateRepository.saveMeasurement(measurement, session)
            }
        }
    }

    override fun onError(message: String) {
        mutable.update { it.copy(error = message) }
    }

    override fun onCleared() {
        client.removeListener(this)
        client.disconnect()
        super.onCleared()
    }

    companion object {
        private const val FRESH_MEASUREMENT_MS = 20_000L
        private const val AUTO_SAVE_INTERVAL_MS = 5_000L
    }
}
