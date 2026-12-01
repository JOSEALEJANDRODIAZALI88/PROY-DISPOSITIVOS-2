package com.example.paceia.ble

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
    /** Android 12+: BLUETOOTH_SCAN/CONNECT. Android 11 o menos: ubicación (requerida para escanear BLE). */
    fun required(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
        }

    fun granted(ctx: Context): Boolean = required().all {
        ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
    }
}

enum class ConnState { DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING }

data class FoundDevice(val name: String?, val address: String, val rssi: Int, val hasHrService: Boolean)

interface BleListener {
    fun onScanState(scanning: Boolean) {}
    fun onDevices(devices: List<FoundDevice>) {}
    fun onConnState(state: ConnState, deviceName: String?) {}
    fun onMeasurement(m: HeartRateMeasurement) {}
    fun onError(message: String) {}
}

/**
 * Cliente BLE para bandas de frecuencia cardíaca (Heart Rate Service 0x180D).
 * Todo el estado se manipula en el hilo principal. Los permisos se comprueban antes de cada operación.
 */
@SuppressLint("MissingPermission")
class BleHeartRateClient(private val appCtx: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<BleListener>()
    private val prefs = appCtx.getSharedPreferences("ble", Context.MODE_PRIVATE)

    private val adapter: BluetoothAdapter? =
        (appCtx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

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

    fun addListener(l: BleListener) { listeners.addIfAbsent(l) }
    fun removeListener(l: BleListener) { listeners.remove(l) }

    fun isSupported(): Boolean = appCtx.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) && adapter != null
    fun isBluetoothOn(): Boolean = adapter?.isEnabled == true
    fun lastDevice(): Pair<String?, String?> = Pair(prefs.getString("addr", null), prefs.getString("name", null))

    /** Lectura reciente (últimos maxAgeMs) o null si no hay datos frescos. */
    fun freshMeasurement(maxAgeMs: Long): HeartRateMeasurement? {
        val m = lastMeasurement ?: return null
        return if (SystemClock.elapsedRealtime() - lastMeasurementAtElapsed <= maxAgeMs) m else null
    }

    // ---------------------------------------------------------------- escaneo
    fun startScan(showAll: Boolean) {
        if (scanning) return // evita múltiples escaneos simultáneos
        if (!isSupported()) { error("Este dispositivo no admite Bluetooth Low Energy."); return }
        if (!BlePermissions.granted(appCtx)) { error("Faltan permisos de Bluetooth."); return }
        if (!isBluetoothOn()) { error("Activa el Bluetooth para buscar bandas."); return }
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null) { error("No se pudo iniciar el escáner Bluetooth."); return }

        found.clear()
        notifyDevices()
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) { handler.post { onResult(result) } }
            override fun onBatchScanResults(results: MutableList<ScanResult>) { handler.post { results.forEach { onResult(it) } } }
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
            ScanFilter.Builder().setServiceUuid(ParcelUuid(BleConstants.HR_SERVICE)).build()
        )
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            scanner.startScan(filters, settings, cb)
        } catch (e: SecurityException) {
            error("Permiso de Bluetooth denegado."); return
        } catch (e: IllegalStateException) {
            error("Bluetooth no disponible."); return
        }
        scanCallback = cb
        scanning = true
        listeners.forEach { it.onScanState(true) }
        handler.postDelayed(stopScanRunnable, SCAN_TIMEOUT_MS) // ahorro de batería
    }

    fun stopScan() {
        handler.removeCallbacks(stopScanRunnable)
        if (!scanning) return
        try {
            if (BlePermissions.granted(appCtx)) scanCallback?.let { adapter?.bluetoothLeScanner?.stopScan(it) }
        } catch (ignored: Exception) {
        }
        scanning = false
        scanCallback = null
        listeners.forEach { it.onScanState(false) }
    }

    private fun onResult(r: ScanResult) {
        val dev = r.device ?: return
        val hasHr = r.scanRecord?.serviceUuids?.any { it.uuid == BleConstants.HR_SERVICE } == true
        val name = try { dev.name ?: r.scanRecord?.deviceName } catch (ignored: SecurityException) { null }
        found[dev.address] = FoundDevice(name, dev.address, r.rssi, hasHr)
        notifyDevices()
    }

    private fun notifyDevices() {
        val list = found.values.sortedByDescending { it.rssi }
        listeners.forEach { it.onDevices(list) }
    }

    // ---------------------------------------------------------------- conexión
    fun connect(address: String, name: String?) {
        if (!isSupported()) { error("Este dispositivo no admite Bluetooth Low Energy."); return }
        if (!BlePermissions.granted(appCtx)) { error("Faltan permisos de Bluetooth."); return }
        if (!isBluetoothOn()) { error("Activa el Bluetooth para conectar."); return }
        if (state == ConnState.CONNECTING || state == ConnState.CONNECTED) { error("Ya hay una conexión activa. Desconecta primero."); return }
        stopScan()
        userDisconnect = false
        reconnectAttempts = 0
        currentAddress = address
        currentName = name
        openGatt(address)
    }

    fun reconnectLast(): Boolean {
        val (addr, name) = lastDevice()
        if (addr == null) { error("No hay ninguna banda vinculada anteriormente."); return false }
        connect(addr, name)
        return true
    }

    private fun openGatt(address: String) {
        closeGatt()
        val device: BluetoothDevice = try {
            adapter?.getRemoteDevice(address) ?: run { error("Bluetooth no disponible."); setState(ConnState.DISCONNECTED); return }
        } catch (e: IllegalArgumentException) {
            error("Dirección Bluetooth inválida."); setState(ConnState.DISCONNECTED); return
        }
        setState(if (reconnectAttempts > 0) ConnState.RECONNECTING else ConnState.CONNECTING)
        try {
            gatt = device.connectGatt(appCtx, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (e: SecurityException) {
            error("Permiso de Bluetooth denegado."); setState(ConnState.DISCONNECTED)
        }
        if (gatt == null && state != ConnState.DISCONNECTED) {
            error("No se pudo iniciar la conexión."); setState(ConnState.DISCONNECTED)
        }
    }

    fun disconnect() {
        userDisconnect = true
        handler.removeCallbacksAndMessages(null)
        stopScan()
        val g = gatt
        if (g == null) { setState(ConnState.DISCONNECTED); return }
        try { g.disconnect() } catch (ignored: Exception) {}
        handler.postDelayed({ closeGatt(); setState(ConnState.DISCONNECTED) }, 400)
    }

    private fun closeGatt() {
        try { gatt?.close() } catch (ignored: Exception) {}
        gatt = null
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            handler.post { handleConnection(g, status, newState) }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            handler.post { handleServices(g, status) }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            handler.post {
                if (g !== gatt) return@post
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    reconnectAttempts = 0
                    prefs.edit().putString("addr", currentAddress).putString("name", currentName).apply()
                    setState(ConnState.CONNECTED)
                } else {
                    error("No se pudieron activar las notificaciones de pulso.")
                    disconnect()
                }
            }
        }

        // Android 13+
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            handler.post { handleData(g, c, value) }
        }

        // Android 12 e inferior
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            val v = c.value
            handler.post { handleData(g, c, v) }
        }
    }

    private fun handleConnection(g: BluetoothGatt, status: Int, newState: Int) {
        if (g !== gatt) { try { g.close() } catch (ignored: Exception) {}; return }
        if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
            try { g.discoverServices() } catch (e: SecurityException) { error("Permiso de Bluetooth denegado."); disconnect() }
        } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
            closeGatt()
            if (userDisconnect) {
                setState(ConnState.DISCONNECTED)
            } else {
                attemptReconnect(status)
            }
        }
    }

    private fun attemptReconnect(status: Int) {
        val addr = currentAddress
        if (addr != null && reconnectAttempts < MAX_RECONNECTS) {
            reconnectAttempts++
            setState(ConnState.RECONNECTING)
            handler.postDelayed({ if (!userDisconnect) openGatt(addr) }, 2000L * reconnectAttempts)
        } else {
            setState(ConnState.DISCONNECTED)
            error("Se perdió la conexión con la banda (código $status). Pulsa Reconectar para intentarlo de nuevo.")
        }
    }

    private fun handleServices(g: BluetoothGatt, status: Int) {
        if (g !== gatt) return
        if (status != BluetoothGatt.GATT_SUCCESS) { error("No se pudieron leer los servicios de la banda."); disconnect(); return }
        val ch = g.getService(BleConstants.HR_SERVICE)?.getCharacteristic(BleConstants.HR_MEASUREMENT)
        if (ch == null) {
            error("Este dispositivo no es compatible: no ofrece el servicio estándar de frecuencia cardíaca (0x180D). Usa la medición manual.")
            disconnect()
            return
        }
        val indicate = (ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) == 0 &&
            (ch.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
        val cccd = ch.getDescriptor(BleConstants.CCCD)
        if (cccd == null || !g.setCharacteristicNotification(ch, true)) {
            error("No se pudo suscribir a las notificaciones de pulso.")
            disconnect()
            return
        }
        val value = if (indicate) BluetoothGattDescriptor.ENABLE_INDICATION_VALUE else BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeDescriptor(cccd, value)
            } else {
                @Suppress("DEPRECATION")
                cccd.value = value
                @Suppress("DEPRECATION")
                g.writeDescriptor(cccd)
            }
        } catch (e: SecurityException) {
            error("Permiso de Bluetooth denegado."); disconnect()
        }
    }

    private fun handleData(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray?) {
        if (g !== gatt || c.uuid != BleConstants.HR_MEASUREMENT) return
        when (val r = HeartRateParser.parse(value)) {
            is HrParse.Ok -> {
                lastMeasurement = r.measurement
                lastMeasurementAtElapsed = SystemClock.elapsedRealtime()
                listeners.forEach { it.onMeasurement(r.measurement) }
            }
            is HrParse.Malformed -> Unit // paquete descartado sin provocar crash
        }
    }

    private fun setState(s: ConnState) {
        state = s
        listeners.forEach { it.onConnState(s, currentName) }
    }

    private fun error(msg: String) {
        listeners.forEach { it.onError(msg) }
    }

    companion object {
        private const val SCAN_TIMEOUT_MS = 15_000L
        private const val MAX_RECONNECTS = 3
    }
}
