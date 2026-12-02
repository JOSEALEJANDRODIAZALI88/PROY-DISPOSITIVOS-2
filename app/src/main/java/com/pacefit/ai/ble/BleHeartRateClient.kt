package com.pacefit.ai.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.os.SystemClock
import androidx.core.content.ContextCompat
import java.util.concurrent.CopyOnWriteArrayList

object BlePermissions {
    fun required(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
        }

    fun granted(context: Context): Boolean = required().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
}

enum class ConnState { DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING }

data class FoundDevice(val name: String?, val address: String, val rssi: Int, val hasHrService: Boolean)

interface BleListener {
    fun onScanState(scanning: Boolean) {}
    fun onDevices(devices: List<FoundDevice>) {}
    fun onConnState(state: ConnState, deviceName: String?) {}
    fun onMeasurement(measurement: HeartRateMeasurement) {}
    fun onError(message: String) {}
}

@SuppressLint("MissingPermission")
class BleHeartRateClient(private val appContext: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<BleListener>()
    private val preferences = appContext.getSharedPreferences("ble", Context.MODE_PRIVATE)

    private val adapter: BluetoothAdapter? =
        (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private var gatt: BluetoothGatt? = null
    private var scanning = false
    private var scanCallback: ScanCallback? = null
    private val found = LinkedHashMap<String, FoundDevice>()
    private var userDisconnect = false
    private var reconnectAttempts = 0
    private var currentAddress: String? = null
    private var currentName: String? = null

    var state: ConnState = ConnState.DISCONNECTED
        private set
    var lastMeasurement: HeartRateMeasurement? = null
        private set
    var lastMeasurementAtElapsed: Long = 0L
        private set
    val connectedDeviceName: String? get() = currentName
    val connectedAddress: String? get() = currentAddress
    val isScanning: Boolean get() = scanning

    private val stopScanRunnable = Runnable { stopScan() }

    fun addListener(listener: BleListener) { listeners.addIfAbsent(listener) }
    fun removeListener(listener: BleListener) { listeners.remove(listener) }

    fun isSupported(): Boolean =
        appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) && adapter != null

    fun isBluetoothOn(): Boolean = adapter?.isEnabled == true

    fun lastDevice(): Pair<String?, String?> =
        Pair(preferences.getString("addr", null), preferences.getString("name", null))

    fun freshMeasurement(maxAgeMs: Long): HeartRateMeasurement? {
        val measurement = lastMeasurement ?: return null
        return if (SystemClock.elapsedRealtime() - lastMeasurementAtElapsed <= maxAgeMs) measurement else null
    }

    fun startScan(showAll: Boolean) {
        if (scanning) return
        if (!isSupported()) { error("Este dispositivo no admite Bluetooth Low Energy."); return }
        if (!BlePermissions.granted(appContext)) { error("Faltan permisos de Bluetooth."); return }
        if (!isBluetoothOn()) { error("Activa el Bluetooth para buscar bandas."); return }
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null) { error("No se pudo iniciar el escáner Bluetooth."); return }

        found.clear()
        notifyDevices()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                handler.post { onResult(result) }
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                handler.post { results.forEach { onResult(it) } }
            }

            override fun onScanFailed(errorCode: Int) {
                handler.post {
                    scanning = false
                    scanCallback = null
                    listeners.forEach { it.onScanState(false) }
                    error("Falló el escaneo (código $errorCode).")
                }
            }
        }
        val filters = if (showAll) emptyList() else listOf(
            ScanFilter.Builder().setServiceUuid(ParcelUuid(BleConstants.HR_SERVICE)).build(),
        )
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            scanner.startScan(filters, settings, callback)
        } catch (e: SecurityException) {
            error("Permiso de Bluetooth denegado.")
            return
        } catch (e: IllegalStateException) {
            error("Bluetooth no disponible.")
            return
        }
        scanCallback = callback
        scanning = true
        listeners.forEach { it.onScanState(true) }
        handler.postDelayed(stopScanRunnable, SCAN_TIMEOUT_MS)
    }

    fun stopScan() {
        handler.removeCallbacks(stopScanRunnable)
        if (!scanning) return
        try {
            if (BlePermissions.granted(appContext)) {
                scanCallback?.let { adapter?.bluetoothLeScanner?.stopScan(it) }
            }
        } catch (ignored: Exception) {
        }
        scanning = false
        scanCallback = null
        listeners.forEach { it.onScanState(false) }
    }

    private fun onResult(result: ScanResult) {
        val device = result.device ?: return
        val hasHeartRate = result.scanRecord?.serviceUuids?.any { it.uuid == BleConstants.HR_SERVICE } == true
        val name = try {
            device.name ?: result.scanRecord?.deviceName
        } catch (ignored: SecurityException) {
            null
        }
        found[device.address] = FoundDevice(name, device.address, result.rssi, hasHeartRate)
        notifyDevices()
    }

    private fun notifyDevices() {
        val devices = found.values.sortedByDescending { it.rssi }
        listeners.forEach { it.onDevices(devices) }
    }

    fun connect(address: String, name: String?) {
        if (!isSupported()) { error("Este dispositivo no admite Bluetooth Low Energy."); return }
        if (!BlePermissions.granted(appContext)) { error("Faltan permisos de Bluetooth."); return }
        if (!isBluetoothOn()) { error("Activa el Bluetooth para conectar."); return }
        if (state == ConnState.CONNECTING || state == ConnState.CONNECTED) {
            error("Ya hay una conexión activa. Desconecta primero.")
            return
        }
        stopScan()
        userDisconnect = false
        reconnectAttempts = 0
        currentAddress = address
        currentName = name
        openGatt(address)
    }

    fun reconnectLast(): Boolean {
        val (address, name) = lastDevice()
        if (address == null) { error("No hay ninguna banda vinculada anteriormente."); return false }
        connect(address, name)
        return true
    }

    private fun openGatt(address: String) {
        closeGatt()
        val device: BluetoothDevice = try {
            adapter?.getRemoteDevice(address) ?: run {
                error("Bluetooth no disponible.")
                setState(ConnState.DISCONNECTED)
                return
            }
        } catch (e: IllegalArgumentException) {
            error("Dirección Bluetooth inválida.")
            setState(ConnState.DISCONNECTED)
            return
        }
        setState(if (reconnectAttempts > 0) ConnState.RECONNECTING else ConnState.CONNECTING)
        try {
            gatt = device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (e: SecurityException) {
            error("Permiso de Bluetooth denegado.")
            setState(ConnState.DISCONNECTED)
        }
        if (gatt == null && state != ConnState.DISCONNECTED) {
            error("No se pudo iniciar la conexión.")
            setState(ConnState.DISCONNECTED)
        }
    }

    fun disconnect() {
        userDisconnect = true
        handler.removeCallbacksAndMessages(null)
        stopScan()
        val current = gatt
        if (current == null) { setState(ConnState.DISCONNECTED); return }
        try { current.disconnect() } catch (ignored: Exception) {}
        handler.postDelayed({
            closeGatt()
            setState(ConnState.DISCONNECTED)
        }, 400)
    }

    private fun closeGatt() {
        try { gatt?.close() } catch (ignored: Exception) {}
        gatt = null
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            handler.post { handleConnection(gatt, status, newState) }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            handler.post { handleServices(gatt, status) }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            handler.post {
                if (gatt === this@BleHeartRateClient.gatt) {
                    if (status == BluetoothGatt.GATT_SUCCESS) {
                        reconnectAttempts = 0
                        preferences.edit().putString("addr", currentAddress).putString("name", currentName).apply()
                        setState(ConnState.CONNECTED)
                    } else {
                        error("No se pudieron activar las notificaciones de pulso.")
                        disconnect()
                    }
                }
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handler.post { handleData(gatt, characteristic, value) }
        }

        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            val value = characteristic.value
            handler.post { handleData(gatt, characteristic, value) }
        }
    }

    private fun handleConnection(gatt: BluetoothGatt, status: Int, newState: Int) {
        if (gatt !== this.gatt) {
            try { gatt.close() } catch (ignored: Exception) {}
            return
        }
        if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
            try {
                gatt.discoverServices()
            } catch (e: SecurityException) {
                error("Permiso de Bluetooth denegado.")
                disconnect()
            }
        } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
            closeGatt()
            if (userDisconnect) setState(ConnState.DISCONNECTED) else attemptReconnect(status)
        }
    }

    private fun attemptReconnect(status: Int) {
        val address = currentAddress
        if (address != null && reconnectAttempts < MAX_RECONNECTS) {
            reconnectAttempts++
            setState(ConnState.RECONNECTING)
            handler.postDelayed({ if (!userDisconnect) openGatt(address) }, 2000L * reconnectAttempts)
        } else {
            setState(ConnState.DISCONNECTED)
            error("Se perdió la conexión con la banda (código $status). Pulsa Reconectar para intentarlo de nuevo.")
        }
    }

    private fun handleServices(gatt: BluetoothGatt, status: Int) {
        if (gatt !== this.gatt) return
        if (status != BluetoothGatt.GATT_SUCCESS) {
            error("No se pudieron leer los servicios de la banda.")
            disconnect()
            return
        }
        val characteristic = gatt.getService(BleConstants.HR_SERVICE)
            ?.getCharacteristic(BleConstants.HR_MEASUREMENT)
        if (characteristic == null) {
            error("Este dispositivo no es compatible: no ofrece el servicio estándar de frecuencia cardíaca (0x180D). Usa la medición manual.")
            disconnect()
            return
        }
        val indicate = (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) == 0 &&
            (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
        val descriptor = characteristic.getDescriptor(BleConstants.CCCD)
        if (descriptor == null || !gatt.setCharacteristicNotification(characteristic, true)) {
            error("No se pudo suscribir a las notificaciones de pulso.")
            disconnect()
            return
        }
        val value = if (indicate) {
            BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        } else {
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(descriptor, value)
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = value
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
            }
        } catch (e: SecurityException) {
            error("Permiso de Bluetooth denegado.")
            disconnect()
        }
    }

    private fun handleData(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray?,
    ) {
        if (gatt !== this.gatt || characteristic.uuid != BleConstants.HR_MEASUREMENT) return
        when (val result = HeartRateParser.parse(value)) {
            is HrParse.Ok -> {
                lastMeasurement = result.measurement
                lastMeasurementAtElapsed = SystemClock.elapsedRealtime()
                listeners.forEach { it.onMeasurement(result.measurement) }
            }
            is HrParse.Malformed -> Unit
        }
    }

    private fun setState(state: ConnState) {
        this.state = state
        listeners.forEach { it.onConnState(state, currentName) }
    }

    private fun error(message: String) {
        listeners.forEach { it.onError(message) }
    }

    companion object {
        private const val SCAN_TIMEOUT_MS = 15_000L
        private const val MAX_RECONNECTS = 3
    }
}
