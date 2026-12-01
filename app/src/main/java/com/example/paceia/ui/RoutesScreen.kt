package com.example.paceia.ui

import android.text.InputType
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.example.paceia.MainActivity
import com.example.paceia.auth.AiConfig
import com.example.paceia.auth.AuthResult
import com.example.paceia.data.Bg
import com.example.paceia.data.RouteRecord
import com.example.paceia.paceApp
import com.example.paceia.route.DrawingProcessor
import com.example.paceia.route.LocalShapeGenerator
import com.example.paceia.route.Pt
import com.example.paceia.route.RemoteShapeGenerator
import com.example.paceia.route.RouteGeometry
import com.example.paceia.route.RouteTransform
import com.example.paceia.route.ShapeLibrary
import com.example.paceia.route.ShapeResult
import com.example.paceia.route.ShapeRules
import java.util.Locale

class RoutesScreen(host: MainActivity) : BaseScreen(host) {
    private val app = host.paceApp
    private val moveStepM = 100.0

    private lateinit var msg: TextView
    private lateinit var pointsInput: android.widget.EditText
    private lateinit var promptInput: android.widget.EditText
    private lateinit var aiCheck: CheckBox
    private lateinit var drawing: DrawingView
    private lateinit var previewCard: LinearLayout
    private lateinit var map: RouteMapView
    private lateinit var infoText: TextView
    private lateinit var sizeBar: SeekBar
    private lateinit var rotBar: SeekBar
    private lateinit var nameInput: android.widget.EditText
    private lateinit var closedCheck: CheckBox
    private lateinit var savedBox: LinearLayout

    private var points: List<Pt>? = null
    private var closed = false
    private var shapeName = "Dibujo"
    private var transform = RouteTransform()

    override fun build(): View {
        val (scroll, c) = ctx.page()
        c.addView(ctx.screenTitle("Recorridos GPS"))
        msg = ctx.label("", 13f, Pace.Error).apply { visibility = View.GONE }
        c.addView(msg)

        val warn = ctx.card(true)
        warn.addView(ctx.label("⚠ Seguridad y accesibilidad", 15f, Pace.Warning, true))
        warn.addView(ctx.secondary(ActivityScreen.SAFETY_WARNING))
        c.addView(warn)

        val create = ctx.card()
        create.addView(ctx.heading("1. Crea una figura"))
        pointsInput = ctx.input("Puntos del recorrido (${ShapeRules.MIN_POINTS}–${ShapeRules.MAX_POINTS})", InputType.TYPE_CLASS_NUMBER)
        pointsInput.setText(ShapeRules.DEFAULT_POINTS.toString())
        create.addView(pointsInput)
        val quick = ctx.hstack()
        quick.addView(ctx.smallButton("❤ Corazón") { fromName("corazón") })
        quick.addView(ctx.smallButton("🐱 Gato") { fromName("gato") })
        quick.addView(ctx.smallButton("🏠 Casa") { fromName("casa") })
        create.addView(quick)
        promptInput = ctx.input("O describe una figura (corazón, gato, casa)")
        create.addView(promptInput)
        if (AiConfig.isConfigured) {
            aiCheck = CheckBox(ctx).apply { text = "Usar IA remota (se te pedirá confirmar qué se envía)"; setTextColor(Pace.Text) }
            create.addView(aiCheck)
        } else {
            aiCheck = CheckBox(ctx).apply { visibility = View.GONE }
            create.addView(aiCheck)
            create.addView(ctx.secondary("IA remota no configurada: se usa el generador local (corazón, gato, casa y tus dibujos)."))
        }
        create.addView(ctx.primaryButton("Generar a partir del texto") { fromPrompt() })
        create.addView(ctx.secondary("…o dibuja tu figura con el dedo:"))
        drawing = DrawingView(ctx)
        create.addView(drawing, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = ctx.dp(6) })
        val drow = ctx.hstack()
        drow.addView(ctx.smallButton("Limpiar") { drawing.clear() })
        drow.addView(ctx.smallButton("Procesar dibujo", true) { fromDrawing() })
        create.addView(drow)
        c.addView(create)

        previewCard = ctx.card()
        previewCard.visibility = View.GONE
        previewCard.addView(ctx.heading("2. Edita el recorrido"))
        map = RouteMapView(ctx)
        previewCard.addView(map, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        infoText = ctx.label("", 14f, Pace.Text, true).apply { setPadding(0, ctx.dp(8), 0, ctx.dp(4)) }
        previewCard.addView(infoText)
        previewCard.addView(ctx.secondary("Tamaño (distancia total del recorrido)"))
        sizeBar = SeekBar(ctx).apply {
            max = 190 // 0,5 km .. 10 km en pasos de 0,05
            progress = ((ShapeRules.DEFAULT_KM - ShapeRules.MIN_KM) / 0.05).toInt()
            contentDescription = "Tamaño del recorrido en kilómetros"
            setOnSeekBarChangeListener(seekListener)
        }
        previewCard.addView(sizeBar)
        previewCard.addView(ctx.secondary("Orientación (giro horario)"))
        rotBar = SeekBar(ctx).apply {
            max = 359
            contentDescription = "Orientación del recorrido en grados"
            setOnSeekBarChangeListener(seekListener)
        }
        previewCard.addView(rotBar)
        previewCard.addView(ctx.secondary("Mover el punto de partida (${moveStepM.toInt()} m por toque)"))
        val up = ctx.hstack(); up.addView(ctx.smallButton("↑ Norte") { move(0.0, moveStepM) })
        val mid = ctx.hstack()
        mid.addView(ctx.smallButton("← Oeste") { move(-moveStepM, 0.0) })
        mid.addView(ctx.smallButton("↓ Sur") { move(0.0, -moveStepM) })
        mid.addView(ctx.smallButton("→ Este") { move(moveStepM, 0.0) })
        previewCard.addView(up); previewCard.addView(mid)
        closedCheck = CheckBox(ctx).apply { text = "Recorrido cerrado (vuelve al inicio)"; setTextColor(Pace.Text) }
        closedCheck.setOnCheckedChangeListener { _, checked -> if (points != null && checked != closed) { closed = checked; refreshPreview() } }
        previewCard.addView(closedCheck)
        previewCard.addView(ctx.secondaryButton("Restablecer tamaño, giro y posición") { resetTransform() })
        nameInput = ctx.input("Nombre del recorrido")
        previewCard.addView(nameInput)
        previewCard.addView(ctx.primaryButton("Guardar recorrido (privado)") { saveRoute() })
        c.addView(previewCard)

        c.addView(ctx.heading("Mis recorridos"))
        savedBox = ctx.vstack()
        c.addView(savedBox)
        return scroll
    }

    override fun onShow() { loadSaved() }

    private val seekListener = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
            if (!fromUser) return
            transform = transform.copy(
                targetKm = ShapeRules.MIN_KM + sizeBar.progress * 0.05,
                rotationDeg = rotBar.progress.toDouble()
            )
            refreshPreview()
        }
        override fun onStartTrackingTouch(sb: SeekBar?) {}
        override fun onStopTrackingTouch(sb: SeekBar?) {}
    }

    // ---------------------------------------------------------- generación
    private fun pointCount(): Int? {
        val n = pointsInput.text.toString().trim().toIntOrNull()
        if (n == null || n < ShapeRules.MIN_POINTS || n > ShapeRules.MAX_POINTS) {
            msg.showError("El número de puntos debe estar entre ${ShapeRules.MIN_POINTS} y ${ShapeRules.MAX_POINTS}.")
            return null
        }
        return n
    }

    private fun fromName(name: String) {
        val n = pointCount() ?: return
        val res = ShapeLibrary.byName(name, n) ?: ShapeResult.Invalid("Figura desconocida.")
        applyShape(res, name.replaceFirstChar { it.uppercase() })
    }

    private fun fromPrompt() {
        val n = pointCount() ?: return
        val prompt = promptInput.text.toString().trim()
        if (prompt.isBlank()) { msg.showError("Escribe qué figura quieres o usa los botones."); return }
        if (aiCheck.visibility == View.VISIBLE && aiCheck.isChecked) {
            confirmRemote("Se enviará a tu endpoint de IA SOLO este texto: \"$prompt\" y el número de puntos ($n). No se envían datos de salud, GPS ni identificadores.") {
                runGenerator(prompt, n, null, true)
            }
        } else runGenerator(prompt, n, null, false)
    }

    private fun fromDrawing() {
        val n = pointCount() ?: return
        if (!drawing.hasDrawing()) { msg.showError("Dibuja primero una figura."); return }
        val strokes = drawing.strokesCopy()
        if (aiCheck.visibility == View.VISIBLE && aiCheck.isChecked) {
            confirmRemote("Se enviará a tu endpoint de IA SOLO la silueta de tu dibujo como ~$n coordenadas normalizadas (0 a 1) para limpiarla. No se envían datos de salud ni GPS.") {
                val local = DrawingProcessor.process(strokes, n)
                if (local is ShapeResult.Ok) runGenerator("Limpia este boceto", n, local.points, true)
                else applyShape(local, "Dibujo")
            }
        } else applyShape(DrawingProcessor.process(strokes, n), "Dibujo")
    }

    private fun confirmRemote(text: String, onOk: () -> Unit) {
        AlertDialog.Builder(host).setTitle("Enviar a la IA").setMessage(text)
            .setPositiveButton("Enviar") { _, _ -> onOk() }.setNegativeButton("Cancelar", null).show()
    }

    private fun runGenerator(prompt: String, n: Int, sketch: List<Pt>?, remote: Boolean) {
        msg.showError(null)
        Bg.run({
            val gen = if (remote) RemoteShapeGenerator(AiConfig.endpoint) else LocalShapeGenerator()
            gen.generate(prompt, n, sketch)
        }) { r ->
            r.onSuccess { res ->
                if (res is ShapeResult.Invalid && remote) {
                    // Respuesta de IA inválida: se informa y se ofrece la alternativa local.
                    msg.showError("${res.reason} Prueba de nuevo o desmarca la IA remota para usar el generador local.")
                } else applyShape(res, prompt.replaceFirstChar { it.uppercase() })
            }
            r.onFailure { msg.showError("Error al generar: ${it.message}") }
        }
    }

    private fun applyShape(res: ShapeResult, name: String) {
        when (res) {
            is ShapeResult.Invalid -> msg.showError(res.reason)
            is ShapeResult.Ok -> {
                msg.showError(null)
                points = res.points
                closed = res.closed
                shapeName = name
                transform = RouteTransform()
                sizeBar.progress = ((ShapeRules.DEFAULT_KM - ShapeRules.MIN_KM) / 0.05).toInt()
                rotBar.progress = 0
                closedCheck.isChecked = closed
                nameInput.setText("$name ${"%.1f".format(Locale.US, transform.targetKm)} km")
                previewCard.visibility = View.VISIBLE
                refreshPreview()
            }
        }
    }

    // ------------------------------------------------------------ edición
    private fun move(east: Double, north: Double) {
        if (points == null) return
        transform = transform.copy(offsetEastM = transform.offsetEastM + east, offsetNorthM = transform.offsetNorthM + north)
        refreshPreview()
    }

    private fun resetTransform() {
        transform = RouteTransform()
        sizeBar.progress = ((ShapeRules.DEFAULT_KM - ShapeRules.MIN_KM) / 0.05).toInt()
        rotBar.progress = 0
        refreshPreview()
    }

    private fun refreshPreview() {
        val p = points ?: return
        val local = RouteGeometry.toLocalMeters(p, closed, transform)
        map.setData(local, closed, showOrigin = true)
        val dist = RouteGeometry.estimatedDistanceM(p, closed, transform)
        infoText.text = "${p.size} puntos · ${if (closed) "cerrado" else "abierto"} · ≈ ${"%.2f".format(Locale.US, dist / 1000.0)} km · giro ${transform.rotationDeg.toInt()}° · desplazamiento (${transform.offsetEastM.toInt()} E, ${transform.offsetNorthM.toInt()} N) m"
    }

    private fun saveRoute() {
        val p = points ?: return
        val name = nameInput.text.toString().trim().ifBlank { shapeName }
        val rec = RouteRecord(
            0, name, shapeName, closed, p, transform.targetKm, transform.rotationDeg,
            transform.offsetEastM, transform.offsetNorthM, false, System.currentTimeMillis()
        )
        Bg.run({ app.repo.saveRoute(rec) }) { r ->
            r.onSuccess { host.toast("Recorrido guardado (privado)"); loadSaved() }
            r.onFailure { msg.showError("No se pudo guardar: ${it.message}") }
        }
    }

    // --------------------------------------------------------- guardados
    private fun loadSaved() {
        Bg.run({ app.repo.routes().map { it to app.repo.repetitionsForRoute(it.id) } }) { r ->
            savedBox.removeAllViews()
            val list = r.getOrDefault(emptyList())
            if (list.isEmpty()) { savedBox.addView(ctx.secondary("Aún no has guardado recorridos.")); return@run }
            list.forEach { (route, reps) -> savedBox.addView(routeCard(route, reps)) }
        }
    }

    private fun routeCard(route: RouteRecord, reps: Int): View {
        val card = ctx.card()
        card.addView(ctx.label(route.name, 16f, Pace.Text, true))
        card.addView(ctx.secondary(
            "${"%.1f".format(Locale.US, route.targetKm)} km · ${route.points.size} puntos · " +
                (if (route.closed) "cerrado" else "abierto") + " · $reps repeticiones · " +
                (if (route.published) "publicado" else "privado")
        ))
        val mini = RouteMapView(ctx)
        val t = RouteTransform(route.targetKm, route.rotationDeg, route.offsetEastM, route.offsetNorthM)
        mini.setData(RouteGeometry.toLocalMeters(route.points, route.closed, t), route.closed)
        card.addView(mini, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = ctx.dp(8) })
        card.addView(ctx.primaryButton("Iniciar actividad con este recorrido") { host.startGuidedActivity(route.id) })
        val row = ctx.hstack()
        row.addView(ctx.smallButton(if (route.published) "Ya publicado" else "Publicar") { publish(route) })
        row.addView(ctx.smallButton("Eliminar") { confirmDelete(route) })
        card.addView(row)
        return card
    }

    private fun publish(route: RouteRecord) {
        if (route.published) return
        if (!app.auth.configured || !app.auth.isSignedIn) {
            msg.showError("Para publicar necesitas una cuenta (pestaña Perfil) y Supabase configurado. Tus recorridos siguen siendo privados.")
            return
        }
        AlertDialog.Builder(host).setTitle("Publicar recorrido")
            .setMessage("Se publicará SOLO el nombre y la forma normalizada del dibujo (coordenadas de 0 a 1). No se publica ninguna ubicación GPS, actividad ni dato de salud. ¿Continuar?")
            .setPositiveButton("Publicar") { _, _ ->
                Bg.run({ app.auth.publishRoute(route.name, route.points, route.closed) }) { r ->
                    val res = r.getOrNull()
                    if (res is AuthResult.Success) {
                        Bg.run({ app.repo.setPublished(route.id, true) }) { loadSaved() }
                        host.toast(res.message ?: "Publicado")
                    } else msg.showError((res as? AuthResult.Failure)?.message ?: "No se pudo publicar.")
                }
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun confirmDelete(route: RouteRecord) {
        AlertDialog.Builder(host).setTitle("¿Eliminar recorrido?")
            .setMessage("Las actividades ya realizadas se conservan.")
            .setPositiveButton("Eliminar") { _, _ -> Bg.run({ app.repo.deleteRoute(route.id) }) { loadSaved() } }
            .setNegativeButton("Cancelar", null).show()
    }
}
