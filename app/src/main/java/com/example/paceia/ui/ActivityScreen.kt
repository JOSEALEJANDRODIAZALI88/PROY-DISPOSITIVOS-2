package com.example.paceia.ui

import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.example.paceia.MainActivity
import com.example.paceia.ble.ConnState
import com.example.paceia.data.ActStatus
import com.example.paceia.data.ActivityRecord
import com.example.paceia.data.Bg
import com.example.paceia.data.RouteRecord
import com.example.paceia.paceApp
import com.example.paceia.report.ReportStats
import com.example.paceia.route.FinishSummary
import com.example.paceia.route.GpsStatus
import com.example.paceia.route.TrackerState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ActivityScreen(host: MainActivity) : BaseScreen(host) {
    private val app = host.paceApp
    private val tracker = app.tracker
    private val types = listOf("Caminar", "Correr", "Otro")
    private val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

    private lateinit var idleBox: LinearLayout
    private lateinit var activeBox: LinearLayout
    private lateinit var typeSpinner: Spinner
    private lateinit var routeLabel: TextView
    private lateinit var gpsCheck: CheckBox
    private lateinit var msg: TextView
    private lateinit var timerText: TextView
    private lateinit var distText: TextView
    private lateinit var hrText: TextView
    private lateinit var gpsText: TextView
    private lateinit var guideText: TextView
    private lateinit var repText: TextView
    private lateinit var map: RouteMapView
    private lateinit var historyBox: LinearLayout

    private var selectedRoute: RouteRecord? = null

    private val trackerListener: (TrackerState) -> Unit = { render(it) }

    override fun build(): View {
        val (scroll, c) = ctx.page()
        c.addView(ctx.screenTitle("Actividad"))
        msg = ctx.label("", 13f, Pace.Error).apply { visibility = View.GONE }
        c.addView(msg)

        idleBox = ctx.vstack()
        val start = ctx.card(true)
        start.addView(ctx.heading("Nueva actividad"))
        typeSpinner = ctx.spinner(types)
        start.addView(typeSpinner)
        routeLabel = ctx.secondary("Sin recorrido guiado")
        start.addView(routeLabel)
        start.addView(ctx.secondaryButton("Quitar recorrido") { selectedRoute = null; renderRoute() })
        gpsCheck = CheckBox(ctx).apply { text = "Registrar GPS"; isChecked = true; setTextColor(Pace.Text) }
        start.addView(gpsCheck)
        start.addView(ctx.secondary("Los datos de GPS y pulso se guardan solo en este dispositivo."))
        start.addView(ctx.primaryButton("Iniciar actividad") { onStartClicked() })
        idleBox.addView(start)
        c.addView(idleBox)

        activeBox = ctx.vstack()
        val live = ctx.card(true)
        timerText = ctx.label("00:00", 48f, Pace.Accent, true).apply { contentDescription = "Tiempo transcurrido" }
        distText = ctx.label("0.00 km", 20f)
        hrText = ctx.label("Pulso: —", 16f)
        gpsText = ctx.secondary("GPS: —")
        guideText = ctx.label("", 14f, Pace.Text, true)
        live.addView(timerText); live.addView(distText); live.addView(hrText); live.addView(gpsText); live.addView(guideText)
        activeBox.addView(live)
        map = RouteMapView(ctx)
        activeBox.addView(map, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = ctx.dp(12) })
        val reps = ctx.card()
        reps.addView(ctx.heading("Repeticiones del recorrido"))
        val repRow = ctx.hstack()
        repRow.addView(ctx.smallButton("−") { tracker.removeRepetition() })
        repText = ctx.label("0", 24f, Pace.Text, true).apply { gravity = android.view.Gravity.CENTER }
        repRow.addView(repText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        repRow.addView(ctx.smallButton("+", true) { tracker.addRepetition() })
        reps.addView(repRow)
        activeBox.addView(reps)
        activeBox.addView(ctx.primaryButton("Finalizar y guardar") { finish() })
        activeBox.addView(ctx.secondaryButton("Cancelar actividad") { confirmCancel() })
        c.addView(activeBox)

        c.gap(12)
        c.addView(ctx.heading("Historial"))
        historyBox = ctx.vstack()
        c.addView(historyBox)
        return scroll
    }

    override fun onShow() {
        tracker.addListener(trackerListener)
        render(tracker.state)
        renderRoute()
        loadHistory()
    }

    override fun onHide() {
        tracker.removeListener(trackerListener)
    }

    /** Llamado desde Rutas: prepara una actividad con un recorrido objetivo. */
    fun prepareRoute(routeId: Long) {
        Bg.run({ app.repo.route(routeId) }) { r ->
            selectedRoute = r.getOrNull()
            renderRoute()
        }
    }

    private fun renderRoute() {
        val r = selectedRoute
        routeLabel.text = if (r == null) "Sin recorrido guiado" else "Recorrido: ${r.name} (${"%.1f".format(Locale.US, r.targetKm)} km)"
    }

    // ------------------------------------------------------------- inicio
    private fun onStartClicked() {
        msg.showError(null)
        val route = selectedRoute
        if (route != null) {
            AlertDialog.Builder(host)
                .setTitle("Revisa el recorrido")
                .setMessage(SAFETY_WARNING)
                .setPositiveButton("He revisado el recorrido") { _, _ -> beginWithPermissions(route) }
                .setNegativeButton("Cancelar", null).show()
        } else beginWithPermissions(null)
    }

    private fun beginWithPermissions(route: RouteRecord?) {
        val wantGps = gpsCheck.isChecked || route != null
        if (!wantGps) { doStart(route, false); return }
        host.requestPerms(
            host.locationPerms(),
            "PaceIA usa tu ubicación para medir la distancia y mostrar tu recorrido mientras haces la actividad. Los datos se guardan solo en tu teléfono."
        ) { granted, permanent ->
            if (granted) {
                if (!tracker.isGpsEnabled()) {
                    AlertDialog.Builder(host).setTitle("GPS desactivado")
                        .setMessage("La ubicación está desactivada. Puedes activarla ahora o continuar sin GPS.")
                        .setPositiveButton("Abrir ajustes") { _, _ -> host.openLocationSettings() }
                        .setNegativeButton("Continuar") { _, _ -> doStart(route, true) }.show()
                } else doStart(route, true)
            } else {
                msg.showError(
                    if (route != null) "Sin permiso de ubicación no se puede guiar el recorrido."
                    else "Sin permiso de ubicación la actividad se registrará sin GPS."
                )
                if (permanent) AlertDialog.Builder(host).setMessage("Puedes activar la ubicación en los ajustes de la app.")
                    .setPositiveButton("Abrir ajustes") { _, _ -> host.openAppSettings() }.setNegativeButton("Cerrar", null).show()
                if (route == null) doStart(null, false)
            }
        }
    }

    private fun doStart(route: RouteRecord?, useGps: Boolean) {
        val type = types[typeSpinner.selectedItemPosition]
        tracker.start(type, route, useGps) { r ->
            r.onFailure { msg.showError("No se pudo iniciar: ${it.message}") }
        }
    }

    private fun finish() {
        tracker.finish { s -> showSummary(s); loadHistory() }
    }

    private fun confirmCancel() {
        AlertDialog.Builder(host).setTitle("¿Cancelar actividad?")
            .setMessage("Se eliminará la actividad y sus datos de GPS y pulso.")
            .setPositiveButton("Cancelar actividad") { _, _ -> tracker.cancel { loadHistory() } }
            .setNegativeButton("Seguir", null).show()
    }

    private fun showSummary(s: FinishSummary) {
        val sb = StringBuilder()
        sb.append("Duración: ${ReportStats.formatDuration(s.durationSec)}\n")
        sb.append("Distancia: ${"%.2f".format(Locale.US, s.distanceM / 1000.0)} km\n")
        sb.append("Repeticiones: ${s.repetitions}")
        s.coverage?.let { sb.append("\nRecorrido planeado cubierto (±30 m): ${Math.round(it * 100)} %") }
        AlertDialog.Builder(host).setTitle("Actividad guardada").setMessage(sb.toString()).setPositiveButton("OK", null).show()
    }

    // ---------------------------------------------------------- renderizado
    private fun render(s: TrackerState) {
        idleBox.visibility = if (s.active) View.GONE else View.VISIBLE
        activeBox.visibility = if (s.active) View.VISIBLE else View.GONE
        if (!s.active) return
        timerText.text = ReportStats.formatDuration(s.elapsedSec)
        distText.text = "${"%.2f".format(Locale.US, s.distanceM / 1000.0)} km"
        val hr = if (app.ble.state == ConnState.CONNECTED) app.ble.freshMeasurement(6000) else null
        hrText.text = if (hr != null) "Pulso: ${hr.bpm} BPM (banda)" else "Pulso: sin banda conectada"
        gpsText.text = when (s.gps) {
            GpsStatus.OFF -> "GPS: no se registra"
            GpsStatus.NO_PERMISSION -> "GPS: sin permiso de ubicación"
            GpsStatus.DISABLED -> "GPS: ubicación desactivada — actívala para registrar el recorrido"
            GpsStatus.WAITING_FIX -> "GPS: buscando señal…"
            GpsStatus.OK -> "GPS: señal correcta"
            GpsStatus.LOST -> "GPS: señal perdida — la distancia no se acumula hasta recuperarla"
        }
        gpsText.setTextColor(if (s.gps == GpsStatus.OK || s.gps == GpsStatus.OFF) Pace.TextSecondary else Pace.Error)
        repText.text = s.repetitions.toString()
        val route = s.route
        val planned = tracker.plannedRoute
        if (route != null && planned == null) {
            guideText.text = "Esperando el primer punto GPS para colocar el recorrido…"
        } else if (route != null && s.offRouteM != null) {
            val off = s.offRouteM
            guideText.text = if (off <= 30) "Sobre el recorrido (a ${Math.round(off)} m del trazado)"
            else "Fuera del trazado: a ${Math.round(off)} m. Vuelve hacia la línea verde."
            guideText.setTextColor(if (off <= 30) Pace.Success else Pace.Error)
        } else guideText.text = ""
        map.visibility = if (planned != null || tracker.trackLocal.isNotEmpty()) View.VISIBLE else View.GONE
        map.setData(planned?.local ?: emptyList(), planned?.closed ?: false, tracker.trackLocal.toList(), tracker.currentLocal())
    }

    private fun loadHistory() {
        Bg.run({ app.repo.activities(20) }) { r ->
            historyBox.removeAllViews()
            val list = r.getOrDefault(emptyList()).filter { it.status != ActStatus.ACTIVE }
            if (list.isEmpty()) { historyBox.addView(ctx.secondary("Todavía no hay actividades. Inicia la primera.")); return@run }
            list.forEach { historyBox.addView(historyRow(it)) }
        }
    }

    private fun historyRow(a: ActivityRecord): View {
        val card = ctx.card()
        val extra = if (a.status == ActStatus.INTERRUPTED) " · interrumpida" else ""
        card.addView(ctx.label("${a.type} · ${fmt.format(Date(a.startedAt))}$extra", 15f, Pace.Text, true))
        card.addView(ctx.secondary(
            "${ReportStats.formatDuration(a.durationSec)} · ${"%.2f".format(Locale.US, a.distanceM / 1000.0)} km" +
                if (a.routeId != null || a.repetitions > 0) " · ${a.repetitions} rep." else ""
        ))
        card.addView(ctx.secondaryButton("Eliminar") {
            AlertDialog.Builder(host).setTitle("¿Eliminar actividad?")
                .setMessage("Se borrarán también sus mediciones de pulso y su recorrido GPS.")
                .setPositiveButton("Eliminar") { _, _ -> Bg.run({ app.repo.deleteActivity(a.id) }) { loadHistory() } }
                .setNegativeButton("Cancelar", null).show()
        })
        return card
    }

    companion object {
        const val SAFETY_WARNING =
            "Los recorridos generados pueden atravesar zonas inseguras, terrenos privados o lugares inaccesibles. " +
                "La figura NO representa necesariamente calles o senderos reales y PaceIA no la ajusta a ellos. " +
                "Revisa el recorrido antes de realizarlo, respeta las normas de tránsito y la propiedad privada y detente si no es seguro."
    }
}
