package com.example.paceia.ui

import android.content.Intent
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import com.example.paceia.BuildConfig
import com.example.paceia.MainActivity
import com.example.paceia.data.Bg
import com.example.paceia.paceApp
import com.example.paceia.report.PdfReportGenerator
import com.example.paceia.report.ReportData
import com.example.paceia.report.ReportException
import com.example.paceia.report.ReportStats
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReportScreen(host: MainActivity) : BaseScreen(host) {
    private val app = host.paceApp
    private lateinit var summaryText: TextView
    private lateinit var msg: TextView
    private lateinit var lastText: TextView
    private lateinit var generateBtn: android.widget.Button
    private lateinit var shareBtn: android.widget.Button
    private var lastFile: File? = null

    override fun build(): View {
        val (scroll, c) = ctx.page()
        c.addView(ctx.screenTitle("Informe PDF"))
        val info = ctx.card(true)
        info.addView(ctx.heading("Tu informe, solo en tu teléfono"))
        info.addView(ctx.secondary("El PDF se genera sin conexión, se guarda en el almacenamiento privado de la app y nunca se sube a ningún servidor. Tú decides cuándo y con quién compartirlo."))
        c.addView(info)

        val data = ctx.card()
        data.addView(ctx.heading("Datos disponibles"))
        summaryText = ctx.secondary("Cargando…")
        data.addView(summaryText)
        c.addView(data)

        msg = ctx.label("", 13f, Pace.Error).apply { visibility = View.GONE }
        c.addView(msg)
        generateBtn = ctx.primaryButton("Generar informe PDF") { generate() }
        c.addView(generateBtn)
        lastText = ctx.secondary("Aún no has generado ningún informe en esta sesión.")
        c.addView(lastText)
        shareBtn = ctx.secondaryButton("Compartir último informe") { askConsent() }
        shareBtn.isEnabled = false
        c.addView(shareBtn)
        c.addView(ctx.secondary("Este informe no constituye un diagnóstico médico."))
        return scroll
    }

    override fun onShow() {
        refreshSummary()
        if (lastFile?.exists() != true) { lastFile = findLatest(); updateLast() }
    }

    private fun findLatest(): File? =
        File(ctx.filesDir, "reports").listFiles { f -> f.extension == "pdf" }?.maxByOrNull { it.lastModified() }

    private fun updateLast() {
        val f = lastFile
        if (f != null && f.exists()) {
            lastText.text = "Último informe: ${f.name} (${SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(f.lastModified()))})"
            shareBtn.isEnabled = true
        } else {
            lastText.text = "Aún no hay informes generados."
            shareBtn.isEnabled = false
        }
    }

    private fun refreshSummary() {
        Bg.run({ Pair(app.repo.allActivities(), app.repo.allHr()) }) { r ->
            r.onSuccess { (acts, hr) ->
                val done = acts.count { it.status == "COMPLETED" }
                summaryText.text = when {
                    acts.isEmpty() && hr.isEmpty() -> "Sin historial todavía. Puedes generar el PDF igualmente: indicará que no hay datos."
                    else -> "$done actividades completadas · ${acts.size - done} sin finalizar · ${hr.size} mediciones de pulso"
                }
            }
            r.onFailure { summaryText.text = "No se pudo leer el historial: ${it.message}" }
        }
    }

    private fun generate() {
        msg.showError(null)
        generateBtn.isEnabled = false
        generateBtn.text = "Generando…"
        val userName = runCatching { app.auth.session()?.email?.substringBefore('@') }.getOrNull()
        Bg.run({
            val acts = app.repo.allActivities()
            val hr = app.repo.allHr()
            val data = ReportData(profileName(userName), System.currentTimeMillis(), BuildConfig.VERSION_NAME, acts, hr)
            Pair(PdfReportGenerator(ctx).generate(data), acts.isEmpty())
        }) { r ->
            generateBtn.isEnabled = true
            generateBtn.text = "Generar informe PDF"
            r.onSuccess { (file, empty) ->
                lastFile = file
                updateLast()
                host.toast(if (empty) "PDF generado sin historial (no hay datos)" else "PDF generado")
            }
            r.onFailure { e ->
                msg.showError(if (e is ReportException) e.message else "No se pudo generar el PDF: ${e.message}")
            }
        }
    }

    /** Nombre mostrado en el informe: solo si el usuario inició sesión (nombre guardado en el perfil local). */
    private fun profileName(fallback: String?): String? =
        ctx.getSharedPreferences("profile_cache", android.content.Context.MODE_PRIVATE).getString("display_name", null)
            ?: if (app.auth.isSignedIn) fallback else null

    private fun askConsent() {
        val f = lastFile
        if (f == null || !f.exists()) { msg.showError("El archivo del informe ya no existe. Genera uno nuevo."); updateLast(); return }
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(ctx.dp(20), ctx.dp(8), ctx.dp(20), 0) }
        box.addView(ctx.label(
            "El informe contiene datos de salud (actividades, pulso y distancias). Al compartirlo, la aplicación que elijas lo recibirá y PaceIA no podrá controlarlo.",
            14f, Pace.Text
        ))
        val check = CheckBox(ctx).apply { text = "Doy mi consentimiento para compartir este informe" }
        box.addView(check)
        val dlg = AlertDialog.Builder(host).setTitle("Consentimiento para compartir").setView(box)
            .setPositiveButton("Compartir") { _, _ -> share(f) }
            .setNegativeButton("Cancelar", null).create()
        dlg.show()
        val ok = dlg.getButton(AlertDialog.BUTTON_POSITIVE)
        ok.isEnabled = false
        check.setOnCheckedChangeListener { _, checked -> ok.isEnabled = checked }
    }

    private fun share(f: File) {
        if (!f.exists()) { msg.showError("Archivo no encontrado."); updateLast(); return }
        try {
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Informe de actividad PaceIA")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            host.startActivity(Intent.createChooser(send, "Compartir informe"))
        } catch (e: Exception) {
            msg.showError("No se pudo compartir el informe: ${e.message}")
        }
    }

}
