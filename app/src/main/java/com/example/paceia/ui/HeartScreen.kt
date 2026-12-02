package com.example.paceia.ui

import android.text.InputType
import android.view.View
import android.widget.AdapterView
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.example.paceia.MainActivity
import com.example.paceia.ble.AccuracyComparison
import com.example.paceia.ble.BlePermissions
import com.example.paceia.ble.BleListener
import com.example.paceia.ble.ConnState
import com.example.paceia.ble.FoundDevice
import com.example.paceia.ble.HeartRateMeasurement
import com.example.paceia.ble.ManualHr
import com.example.paceia.ble.Quality
import com.example.paceia.data.ActivityRecord
import com.example.paceia.data.Bg
import com.example.paceia.data.Source
import com.example.paceia.paceApp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HeartScreen(host: MainActivity) : BaseScreen(host) {
    private val app = host.paceApp
    private val timeFmt = SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault())

    private lateinit var stateText: TextView
    private lateinit var bpmText: TextView
    private lateinit var lastText: TextView
    private lateinit var errorText: TextView
    private lateinit var scanBtn: android.widget.Button
    private lateinit var disconnectBtn: android.widget.Button
    private lateinit var reconnectBtn: android.widget.Button
    private lateinit var devicesBox: LinearLayout
    private lateinit var showAll: CheckBox
    private lateinit var activitySpinner: Spinner
    private lateinit var manualInput: android.widget.EditText
    private lateinit var compareInput: android.widget.EditText
    private lateinit var compareResult: TextView
    private lateinit var samplesBox: LinearLayout

    private var choices: List<ActivityRecord?> = listOf(null)

    private val listener = object : BleListener {
        override fun onScanState(scanning: Boolean) { scanBtn.text = if (scanning) "Detener búsqueda" else "Buscar bandas" }
        override fun onDevices(devices: List<FoundDevice>) { renderDevices(devices) }
        override fun onConnState(state: ConnState, deviceName: String?) { renderState() }
        override fun onMeasurement(m: HeartRateMeasurement) { renderMeasurement(m) }
        override fun onError(message: String) { errorText.showError(message) }
    }

    override fun build(): View {
        val (scroll, c) = ctx.page()
        c.addView(ctx.screenTitle("Pulso cardíaco"))

        val status = ctx.card(true)
        stateText = ctx.secondary("Desconectado")
        bpmText = ctx.label("— BPM", 48f, Pace.Accent, true).apply { contentDescription = "Frecuencia cardíaca actual" }
        lastText = ctx.secondary("Sin lecturas todavía")
        errorText = ctx.label("", 13f, Pace.Error).apply { visibility = View.GONE }
        status.addView(stateText); status.addView(bpmText); status.addView(lastText); status.addView(errorText)
        c.addView(status)

        val conn = ctx.card()
        conn.addView(ctx.heading("Banda Bluetooth"))
        conn.addView(ctx.secondary("Compatible con bandas que usan el servicio estándar de frecuencia cardíaca (0x180D)."))
        scanBtn = ctx.primaryButton("Buscar bandas") { toggleScan() }
        conn.addView(scanBtn)
        showAll = CheckBox(ctx).apply { text = "Mostrar todos los dispositivos BLE"; setTextColor(Pace.TextSecondary) }
        conn.addView(showAll)
        devicesBox = ctx.vstack()
        conn.addView(devicesBox)
        val row = ctx.hstack()
        disconnectBtn = ctx.smallButton("Desconectar") { app.ble.disconnect() }
        reconnectBtn = ctx.smallButton("Reconectar última") { reconnect() }
        row.addView(disconnectBtn); row.addView(reconnectBtn)
        conn.addView(row)
        c.addView(conn)

        val save = ctx.card()
        save.addView(ctx.heading("Asociar a una actividad"))
        activitySpinner = ctx.spinner(listOf("Sin actividad"))
        save.addView(activitySpinner)
        save.addView(ctx.primaryButton("Guardar lectura actual de la banda") { saveBle() })
        c.addView(save)

        val manual = ctx.card()
        manual.addView(ctx.heading("Medición manual"))
        manual.addView(ctx.secondary("Si no tienes banda compatible: cuenta pulsaciones durante 15 s y multiplica por 4. Se guardará como MANUAL."))
        manualInput = ctx.input("Pulso (BPM)", InputType.TYPE_CLASS_NUMBER)
        manual.addView(manualInput)
        manual.addView(ctx.primaryButton("Guardar medición manual") { saveManual() })
        c.addView(manual)

        val cmp = ctx.card()
        cmp.addView(ctx.heading("Comparar banda y manual (reposo)"))
        cmp.addView(ctx.secondary("Con la banda conectada y en reposo, introduce tu pulso manual. Se acepta una diferencia de ≤ ${AccuracyComparison.TOLERANCE_BPM} BPM."))
        compareInput = ctx.input("Pulso manual en reposo (BPM)", InputType.TYPE_CLASS_NUMBER)
        cmp.addView(compareInput)
        cmp.addView(ctx.primaryButton("Comparar") { compare() })
        compareResult = ctx.label("", 14f)
        cmp.addView(compareResult)
        cmp.addView(ctx.secondary("Aviso: es una comprobación orientativa. Las bandas de consumo no son equipos médicos y pueden variar."))
        c.addView(cmp)

        val recent = ctx.card()
        recent.addView(ctx.heading("Últimas mediciones"))
        samplesBox = ctx.vstack()
        recent.addView(samplesBox)
        c.addView(recent)
        return scroll
    }

    override fun onShow() {
        app.ble.addListener(listener)
        renderState()
        app.ble.lastMeasurement?.let { renderMeasurement(it) }
        loadChoices()
        loadSamples()
        scanBtn.text = if (app.ble.isScanning) "Detener búsqueda" else "Buscar bandas"
    }

    override fun onHide() {
        app.ble.removeListener(listener)
        app.ble.stopScan()
    }

    // ------------------------------------------------------------- acciones
    private fun toggleScan() {
        errorText.showError(null)
        if (app.ble.isScanning) { app.ble.stopScan(); return }
        if (!app.ble.isSupported()) {
            errorText.showError("Este dispositivo no admite Bluetooth Low Energy. Usa la medición manual.")
            return
        }
        host.requestPerms(
            BlePermissions.required(),
            "PaceIA necesita permiso de Bluetooth para buscar y conectar tu banda de pulso. " +
                "En Android 11 o inferior, Android exige además el permiso de ubicación para escanear dispositivos BLE; PaceIA no usa tu ubicación para esto."
        ) { granted, permanent ->
            if (granted) {
                if (!app.ble.isBluetoothOn()) {
                    errorText.showError("El Bluetooth está apagado. Actívalo y vuelve a buscar.")
                    AlertDialog.Builder(host).setMessage("El Bluetooth está apagado.").setPositiveButton("Abrir ajustes") { _, _ -> host.openBluetoothSettings() }
                        .setNegativeButton("Cancelar", null).show()
                } else app.ble.startScan(showAll.isChecked)
            } else if (permanent) {
                errorText.showError("Permisos de Bluetooth denegados de forma permanente. Actívalos en los ajustes de la app.")
                AlertDialog.Builder(host).setMessage("Para buscar bandas debes conceder el permiso en los ajustes.")
                    .setPositiveButton("Abrir ajustes") { _, _ -> host.openAppSettings() }.setNegativeButton("Cancelar", null).show()
            } else errorText.showError("Sin permisos de Bluetooth no se puede buscar la banda. Puedes usar la medición manual.")
        }
    }

    private fun reconnect() {
        errorText.showError(null)
        host.requestPerms(BlePermissions.required(), "PaceIA necesita permiso de Bluetooth para reconectar con tu banda.") { granted, permanent ->
            if (granted) app.ble.reconnectLast()
            else errorText.showError(if (permanent) "Permisos denegados de forma permanente. Actívalos en los ajustes de la app." else "Sin permisos no se puede reconectar.")
        }
    }

    private fun connect(d: FoundDevice) {
        errorText.showError(null)
        app.ble.connect(d.address, d.name)
    }

    private fun selectedActivityId(): Long? = choices.getOrNull(activitySpinner.selectedItemPosition)?.id

    private fun saveBle() {
        val m = app.ble.freshMeasurement(10_000)
        if (m == null || app.ble.state != ConnState.CONNECTED) {
            errorText.showError("No hay una lectura reciente de la banda. Conecta la banda y espera unos segundos.")
            return
        }
        val id = selectedActivityId()
        val dev = app.ble.connectedAddress
        Bg.run({ app.repo.addHr(id, m.bpm, System.currentTimeMillis(), Source.BLE, dev, m.quality) }) {
            it.onSuccess { host.toast("Lectura de ${m.bpm} BPM guardada (BLE)"); loadSamples() }
            it.onFailure { e -> errorText.showError("No se pudo guardar: ${e.message}") }
        }
    }

    private fun saveManual() {
        when (val v = ManualHr.validate(manualInput.text.toString())) {
            is ManualHr.Result.Invalid -> errorText.showError(v.message)
            is ManualHr.Result.Valid -> {
                errorText.showError(null)
                val id = selectedActivityId()
                Bg.run({ app.repo.addHr(id, v.bpm, System.currentTimeMillis(), Source.MANUAL, null, Quality.MANUAL) }) {
                    it.onSuccess { manualInput.setText(""); host.toast("Medición manual de ${v.bpm} BPM guardada"); loadSamples() }
                    it.onFailure { e -> errorText.showError("No se pudo guardar: ${e.message}") }
                }
            }
        }
    }

    private fun compare() {
        val band = app.ble.freshMeasurement(5_000)
        if (band == null || app.ble.state != ConnState.CONNECTED) {
            compareResult.setTextColor(Pace.Error)
            compareResult.text = "Necesitas la banda conectada con lecturas recientes para comparar."
            return
        }
        when (val v = ManualHr.validate(compareInput.text.toString())) {
            is ManualHr.Result.Invalid -> { compareResult.setTextColor(Pace.Error); compareResult.text = v.message }
            is ManualHr.Result.Valid -> {
                val o = AccuracyComparison.evaluate(band.bpm, v.bpm)
                compareResult.setTextColor(if (o.withinTolerance) Pace.Success else Pace.Error)
                compareResult.text = "Banda: ${band.bpm} BPM · Manual: ${v.bpm} BPM · Diferencia: ${o.differenceBpm} BPM\n" +
                    if (o.withinTolerance) "Dentro de la tolerancia (≤ ${AccuracyComparison.TOLERANCE_BPM} BPM)."
                    else "Fuera de la tolerancia (> ${AccuracyComparison.TOLERANCE_BPM} BPM). Repite en reposo y con buen contacto."
                val id = selectedActivityId()
                Bg.fire {
                    app.repo.addHr(id, v.bpm, System.currentTimeMillis(), Source.MANUAL, null, Quality.COMPARISON)
                }
                loadSamples()
            }
        }
    }

    // ----------------------------------------------------------- renderizado
    private fun renderState() {
        val b = app.ble
        val name = b.connectedDeviceName ?: b.lastDevice().second ?: ""
        stateText.text = when (b.state) {
            ConnState.DISCONNECTED -> "Desconectado"
            ConnState.CONNECTING -> "Conectando${if (name.isNotBlank()) " con $name" else ""}…"
            ConnState.CONNECTED -> "Conectado${if (name.isNotBlank()) " · $name" else ""}"
            ConnState.RECONNECTING -> "Reconectando${if (name.isNotBlank()) " con $name" else ""}…"
        }
        stateText.setTextColor(if (b.state == ConnState.CONNECTED) Pace.Success else Pace.TextSecondary)
        disconnectBtn.isEnabled = b.state != ConnState.DISCONNECTED
        reconnectBtn.isEnabled = b.state == ConnState.DISCONNECTED
        if (b.state == ConnState.DISCONNECTED) bpmText.text = "— BPM"
    }

    private fun renderMeasurement(m: HeartRateMeasurement) {
        bpmText.text = "${m.bpm} BPM"
        val q = when (m.quality) {
            Quality.NO_CONTACT -> " · sin contacto con la piel"
            Quality.ATYPICAL -> " · valor atípico"
            else -> ""
        }
        lastText.text = "Última lectura: ${timeFmt.format(Date())}$q"
    }

    private fun renderDevices(devices: List<FoundDevice>) {
        devicesBox.removeAllViews()
        if (devices.isEmpty()) {
            devicesBox.addView(ctx.secondary(if (app.ble.isScanning) "Buscando dispositivos cercanos…" else "No se encontraron dispositivos."))
            return
        }
        for (d in devices) {
            val row = ctx.hstack()
            val info = ctx.vstack()
            info.addView(ctx.label(d.name ?: "Dispositivo sin nombre", 15f, Pace.Text, true))
            info.addView(ctx.secondary("${d.address} · ${d.rssi} dBm" + if (d.hasHrService) " · pulso ✓" else ""))
            row.addView(info, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val btn = ctx.smallButton("Conectar", true) { connect(d) }
            btn.layoutParams = LinearLayout.LayoutParams(ctx.dp(110), LinearLayout.LayoutParams.WRAP_CONTENT)
            row.addView(btn)
            row.setPadding(0, ctx.dp(6), 0, ctx.dp(6))
            devicesBox.addView(row)
        }
    }

    private fun loadChoices() {
        Bg.run({ app.repo.activities(10) }) { r ->
            val list = r.getOrDefault(emptyList())
            choices = listOf<ActivityRecord?>(null) + list
            val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
            val labels = listOf("Sin actividad") + list.map { "${it.type} · ${fmt.format(Date(it.startedAt))}" + if (it.status == "ACTIVE") " (en curso)" else "" }
            val adapter = android.widget.ArrayAdapter(ctx, android.R.layout.simple_spinner_item, labels)
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            activitySpinner.adapter = adapter
            val activeId = app.tracker.state.activityId
            val idx = choices.indexOfFirst { it != null && it.id == activeId }
            activitySpinner.setSelection(if (idx >= 0) idx else 0)
            activitySpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    (v as? TextView)?.setTextColor(Pace.Text)
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
    }

    private fun loadSamples() {
        Bg.run({ app.repo.recentHr(8) }) { r ->
            samplesBox.removeAllViews()
            val list = r.getOrDefault(emptyList())
            if (list.isEmpty()) { samplesBox.addView(ctx.secondary("Aún no hay mediciones guardadas.")); return@run }
            for (s in list) {
                val tag = if (s.source == Source.BLE) "BLE" else "MANUAL"
                samplesBox.addView(ctx.label("${s.bpm} BPM · $tag · ${timeFmt.format(Date(s.timestamp))}" +
                    if (s.activityId != null) " · act. #${s.activityId}" else "", 13f, Pace.Text).apply { setPadding(0, ctx.dp(3), 0, ctx.dp(3)) })
            }
        }
    }
}
