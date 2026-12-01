package com.example.paceia.report

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.paceia.data.ActStatus
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReportException(message: String) : Exception(message)

/**
 * Genera el informe PDF 100 % en el dispositivo (android.graphics.pdf.PdfDocument): sin red, sin subir nada.
 * Página A4 (595x842 pt) clara para impresión, con la identidad de color de PaceIA.
 */
class PdfReportGenerator(private val ctx: Context) {

    private val pageW = 595
    private val pageH = 842
    private val margin = 40f
    private val navy = Color.parseColor("#100C0D")
    private val lime = Color.parseColor("#FF5C58") // Primary
    private val teal = Color.parseColor("#FF5C58") // barras/líneas: Primary
    private val grey = Color.parseColor("#6E5F64")
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    private lateinit var doc: PdfDocument
    private var page: PdfDocument.Page? = null
    private var canvas: android.graphics.Canvas? = null
    private var y = 0f
    private var pageNo = 0
    private lateinit var generatedLabel: String
    private lateinit var versionLabel: String

    private fun paint(size: Float, color: Int = Color.BLACK, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    fun generate(data: ReportData): File {
        val dir = File(ctx.filesDir, "reports")
        if (!dir.exists() && !dir.mkdirs()) throw ReportException("No se pudo crear la carpeta de informes.")
        if (dir.usableSpace < 5L * 1024 * 1024) throw ReportException("Almacenamiento insuficiente para generar el PDF.")
        val summary = ReportStats.summarize(data)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(data.generatedAtMs))
        val file = File(dir, "PaceIA_Informe_$stamp.pdf")
        generatedLabel = dateFmt.format(Date(data.generatedAtMs))
        versionLabel = data.appVersion
        doc = PdfDocument()
        try {
            newPage()
            header(data)
            summarySection(summary, data)
            hrSection(summary)
            activitiesTable(data, summary)
            chartsSection(data, summary)
            recommendationsSection(summary)
            consentSection()
            finishPage()
            FileOutputStream(file).use { doc.writeTo(it) }
        } catch (e: IOException) {
            file.delete()
            throw ReportException("No se pudo escribir el PDF: ${e.message}")
        } catch (e: ReportException) {
            file.delete()
            throw e
        } catch (e: Exception) {
            file.delete()
            throw ReportException("Error al generar el PDF: ${e.message}")
        } finally {
            doc.close()
        }
        return file
    }

    // ------------------------------------------------------------- páginas
    private fun newPage() {
        pageNo++
        val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create()
        page = doc.startPage(info)
        canvas = page!!.canvas
        y = margin
        if (pageNo > 1) y += 10f
    }

    private fun finishPage() {
        val c = canvas ?: return
        val p = paint(8f, grey)
        c.drawText("PaceIA v$versionLabel · Generado $generatedLabel · Página $pageNo", margin, pageH - 22f, p)
        doc.finishPage(page)
        page = null
        canvas = null
    }

    private fun ensure(h: Float) {
        if (y + h > pageH - 50f) {
            finishPage()
            newPage()
        }
    }

    private fun wrap(text: String, p: Paint, width: Float): List<String> {
        val lines = ArrayList<String>()
        var cur = StringBuilder()
        for (word in text.split(" ")) {
            val trial = if (cur.isEmpty()) word else "$cur $word"
            if (p.measureText(trial) <= width) {
                cur = StringBuilder(trial)
            } else {
                if (cur.isNotEmpty()) lines.add(cur.toString())
                cur = StringBuilder(word)
            }
        }
        if (cur.isNotEmpty()) lines.add(cur.toString())
        return lines
    }

    private fun paragraph(text: String, size: Float = 10f, color: Int = Color.BLACK, bold: Boolean = false, indent: Float = 0f) {
        val p = paint(size, color, bold)
        for (line in wrap(text, p, pageW - 2 * margin - indent)) {
            ensure(size + 5f)
            y += size + 2f
            canvas!!.drawText(line, margin + indent, y, p)
            y += 3f
        }
    }

    private fun heading(text: String) {
        ensure(40f)
        y += 14f
        val c = canvas!!
        c.drawRect(margin, y, margin + 4f, y + 16f, Paint().apply { color = lime })
        c.drawText(text, margin + 10f, y + 13f, paint(14f, navy, true))
        y += 24f
    }

    // ------------------------------------------------------------- secciones
    private fun header(data: ReportData) {
        val c = canvas!!
        c.drawRect(0f, 0f, pageW.toFloat(), 96f, Paint().apply { color = navy })
        c.drawRect(0f, 96f, pageW.toFloat(), 100f, Paint().apply { color = lime })
        c.drawText("PaceIA", margin, 46f, paint(26f, lime, true))
        c.drawText("Informe de actividad", margin, 68f, paint(13f, Color.WHITE))
        val right = paint(9f, Color.WHITE)
        val lines = listOfNotNull(
            "Generado: $generatedLabel", "Versión de la app: ${data.appVersion}",
            data.userName?.takeIf { it.isNotBlank() }?.let { "Usuario: $it" }
        )
        var yy = 40f
        for (l in lines) {
            c.drawText(l, pageW - margin - right.measureText(l), yy, right)
            yy += 14f
        }
        y = 116f
    }

    private fun summarySection(s: ReportSummary, data: ReportData) {
        heading("Resumen de actividades")
        if (s.totalActivities == 0) {
            paragraph("No hay actividades completadas en el historial. El informe no incluye estadísticas porque no se inventan datos.", color = grey)
            if (s.incompleteCount > 0) paragraph("Actividades interrumpidas o sin finalizar: ${s.incompleteCount}.", color = grey)
            return
        }
        val first = data.activities.minOf { it.startedAt }
        val last = data.activities.maxOf { it.startedAt }
        paragraph("Periodo: ${dateFmt.format(Date(first))} a ${dateFmt.format(Date(last))}")
        paragraph("Actividades completadas: ${s.totalActivities}")
        paragraph("Duración total: ${ReportStats.formatDuration(s.totalDurationSec)} (media ${ReportStats.formatDuration(s.avgDurationSec)})")
        paragraph(
            if (s.totalDistanceM > 0) String.format(Locale.getDefault(), "Distancia total (GPS): %.2f km · Ritmo medio: %s", s.totalDistanceM / 1000.0, ReportStats.formatPace(s.avgPaceSecPerKm))
            else "Distancia: sin datos de GPS en las actividades."
        )
        s.trendText?.let { paragraph("Tendencia: $it") }
        if (s.incompleteCount > 0) paragraph("Actividades interrumpidas o sin finalizar (no incluidas en los totales): ${s.incompleteCount}.", color = grey)
    }

    private fun hrSection(s: ReportSummary) {
        heading("Frecuencia cardíaca")
        val h = s.hr
        if (h == null) {
            paragraph("No hay mediciones de frecuencia cardíaca registradas.", color = grey)
            return
        }
        paragraph(String.format(Locale.getDefault(), "Mediciones: %d (banda BLE: %d, manuales: %d)", h.count, h.bleCount, h.manualCount))
        paragraph(String.format(Locale.getDefault(), "Mínimo: %d BPM · Máximo: %d BPM · Media: %.0f BPM", h.min, h.max, h.avg))
        paragraph("Las mediciones manuales se identifican como tales y no se presentan como mediciones de la banda.", color = grey, size = 9f)
    }

    private fun activitiesTable(data: ReportData, s: ReportSummary) {
        heading("Actividades realizadas")
        val acts = data.activities.sortedByDescending { it.startedAt }.take(40)
        if (acts.isEmpty()) {
            paragraph("Sin actividades.", color = grey)
            return
        }
        val cols = floatArrayOf(110f, 70f, 60f, 60f, 40f, 85f, 90f)
        val titles = arrayOf("Fecha", "Tipo", "Duración", "Dist. (km)", "Rep.", "Pulso medio", "Estado")
        rowOf(titles, cols, true)
        for (a in acts) {
            val hr = s.hrPerActivity[a.id]
            rowOf(
                arrayOf(
                    dateFmt.format(Date(a.startedAt)), a.type, ReportStats.formatDuration(a.durationSec),
                    if (a.distanceM > 0) String.format(Locale.getDefault(), "%.2f", a.distanceM / 1000.0) else "—",
                    a.repetitions.toString(), hr?.let { String.format(Locale.getDefault(), "%.0f BPM", it.avg) } ?: "—",
                    when (a.status) { ActStatus.COMPLETED -> "Completada"; ActStatus.INTERRUPTED -> "Interrumpida"; else -> "En curso" }
                ),
                cols, false
            )
        }
        if (data.activities.size > acts.size) paragraph("Se muestran las ${acts.size} actividades más recientes.", size = 8f, color = grey)
    }

    private fun rowOf(cells: Array<String>, cols: FloatArray, head: Boolean) {
        ensure(18f)
        val c = canvas!!
        val rowH = 16f
        if (head) c.drawRect(margin, y, pageW - margin, y + rowH, Paint().apply { color = navy })
        else c.drawLine(margin, y + rowH, pageW - margin, y + rowH, Paint().apply { color = Color.LTGRAY; strokeWidth = 0.5f })
        val p = paint(8.5f, if (head) Color.WHITE else Color.BLACK, head)
        var x = margin + 3f
        for (i in cells.indices) {
            var t = cells[i]
            while (t.length > 1 && p.measureText(t) > cols[i] - 4f) t = t.dropLast(1)
            c.drawText(t, x, y + 11.5f, p)
            x += cols[i]
        }
        y += rowH
    }

    private fun chartsSection(data: ReportData, s: ReportSummary) {
        val done = data.activities.filter { it.status == ActStatus.COMPLETED }.sortedBy { it.startedAt }
        val dist = done.filter { it.distanceM > 0 }.takeLast(10)
        val hrPoints = done.mapNotNull { a -> s.hrPerActivity[a.id]?.let { a to it.avg } }.takeLast(10)
        if (dist.size < 2 && hrPoints.size < 2) return
        heading("Tendencias")
        if (dist.size >= 2) barChart("Distancia por actividad (km)", dist.map { it.distanceM / 1000.0 }, dist.map { SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(it.startedAt)) })
        if (hrPoints.size >= 2) lineChart("Pulso medio por actividad (BPM)", hrPoints.map { it.second }, hrPoints.map { SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(it.first.startedAt)) })
    }

    private fun barChart(title: String, values: List<Double>, labels: List<String>) {
        val h = 120f
        ensure(h + 30f)
        val c = canvas!!
        paragraph(title, 10f, navy, true)
        val x0 = margin + 5f
        val w = pageW - 2 * margin - 10f
        val top = y + 6f
        val maxV = (values.maxOrNull() ?: 1.0).coerceAtLeast(0.001)
        val bw = w / values.size
        val bar = Paint().apply { color = teal }
        val lp = paint(7.5f, grey)
        for (i in values.indices) {
            val bh = (values[i] / maxV * (h - 28f)).toFloat()
            val bx = x0 + i * bw + bw * 0.15f
            c.drawRect(bx, top + (h - 18f) - bh, bx + bw * 0.7f, top + (h - 18f), bar)
            val v = String.format(Locale.getDefault(), "%.1f", values[i])
            c.drawText(v, bx + bw * 0.35f - lp.measureText(v) / 2, top + (h - 21f) - bh, lp)
            c.drawText(labels[i], bx + bw * 0.35f - lp.measureText(labels[i]) / 2, top + h - 6f, lp)
        }
        c.drawLine(x0, top + h - 18f, x0 + w, top + h - 18f, Paint().apply { color = Color.GRAY; strokeWidth = 0.7f })
        y = top + h + 6f
    }

    private fun lineChart(title: String, values: List<Double>, labels: List<String>) {
        val h = 120f
        ensure(h + 30f)
        val c = canvas!!
        paragraph(title, 10f, navy, true)
        val x0 = margin + 20f
        val w = pageW - 2 * margin - 40f
        val top = y + 6f
        val minV = (values.minOrNull() ?: 0.0) - 5
        val maxV = (values.maxOrNull() ?: 1.0) + 5
        val range = (maxV - minV).coerceAtLeast(1.0)
        val plotH = h - 28f
        fun px(i: Int) = x0 + w * i / (values.size - 1).coerceAtLeast(1)
        fun py(v: Double) = top + 4f + plotH - ((v - minV) / range * plotH).toFloat()
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = teal; strokeWidth = 2f }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy }
        val lp = paint(7.5f, grey)
        for (i in 1 until values.size) c.drawLine(px(i - 1), py(values[i - 1]), px(i), py(values[i]), line)
        for (i in values.indices) {
            c.drawCircle(px(i), py(values[i]), 3f, dot)
            val v = String.format(Locale.getDefault(), "%.0f", values[i])
            c.drawText(v, px(i) - lp.measureText(v) / 2, py(values[i]) - 6f, lp)
            c.drawText(labels[i], px(i) - lp.measureText(labels[i]) / 2, top + h - 6f, lp)
        }
        y = top + h + 6f
    }

    private fun recommendationsSection(s: ReportSummary) {
        heading("Recomendaciones orientativas")
        for (r in s.recommendations) paragraph("• $r", indent = 4f)
    }

    private fun consentSection() {
        heading("Aviso y consentimiento para compartir")
        paragraph("Este informe NO constituye un diagnóstico médico ni sustituye la opinión de un profesional de la salud. Los datos proceden de lo que registraste en la app y de sensores de consumo que pueden presentar variaciones.", size = 9f)
        paragraph("Contiene datos de salud y se generó solo en tu dispositivo; PaceIA no lo sube a ningún servidor. Antes de compartirlo, la app te pide tu consentimiento expreso: tú decides cuándo y con quién.", size = 9f)
    }
}
