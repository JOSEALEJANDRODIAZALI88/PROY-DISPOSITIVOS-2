package com.pacefit.ai.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReportException(message: String) : Exception(message)

class PdfReportGenerator(private val context: Context) {
    private val pageWidth = 595
    private val pageHeight = 842
    private val margin = 40f
    private val ink = Color.parseColor("#100C0D")
    private val accent = Color.parseColor("#FF5C58")
    private val grey = Color.parseColor("#6E5F64")
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    private lateinit var document: PdfDocument
    private var page: PdfDocument.Page? = null
    private var canvas: Canvas? = null
    private var y = 0f
    private var pageNumber = 0
    private lateinit var generatedLabel: String
    private lateinit var versionLabel: String

    private fun paint(size: Float, color: Int = Color.BLACK, bold: Boolean = false) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    fun generate(data: ReportData): File {
        val directory = File(context.filesDir, "reports")
        if (!directory.exists() && !directory.mkdirs()) {
            throw ReportException("No se pudo crear la carpeta de informes.")
        }
        if (directory.usableSpace < 5L * 1024 * 1024) {
            throw ReportException("Almacenamiento insuficiente para generar el PDF.")
        }
        val summary = ReportStats.summarize(data)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(data.generatedAtMs))
        val file = File(directory, "PaceFit_Informe_$stamp.pdf")
        generatedLabel = dateFormat.format(Date(data.generatedAtMs))
        versionLabel = data.appVersion
        document = PdfDocument()
        try {
            newPage()
            header(data)
            summarySection(summary, data)
            heartRateSection(summary)
            activitiesTable(data, summary)
            chartsSection(data, summary)
            recommendationsSection(summary)
            consentSection()
            finishPage()
            FileOutputStream(file).use { document.writeTo(it) }
        } catch (error: IOException) {
            file.delete()
            throw ReportException("No se pudo escribir el PDF: ${error.message}")
        } catch (error: ReportException) {
            file.delete()
            throw error
        } catch (error: Exception) {
            file.delete()
            throw ReportException("Error al generar el PDF: ${error.message}")
        } finally {
            document.close()
        }
        return file
    }

    private fun newPage() {
        pageNumber++
        page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        canvas = page!!.canvas
        y = margin
    }

    private fun finishPage() {
        val current = canvas ?: return
        current.drawText(
            "PaceFit AI v$versionLabel · Generado $generatedLabel · Página $pageNumber",
            margin,
            pageHeight - 22f,
            paint(8f, grey),
        )
        document.finishPage(page)
        page = null
        canvas = null
    }

    private fun ensure(height: Float) {
        if (y + height > pageHeight - 50f) {
            finishPage()
            newPage()
        }
    }

    private fun wrap(text: String, paint: Paint, width: Float): List<String> {
        val lines = ArrayList<String>()
        var current = StringBuilder()
        for (word in text.split(" ")) {
            val trial = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(trial) <= width) {
                current = StringBuilder(trial)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }

    private fun paragraph(
        text: String,
        size: Float = 10f,
        color: Int = Color.BLACK,
        bold: Boolean = false,
        indent: Float = 0f,
    ) {
        val textPaint = paint(size, color, bold)
        for (line in wrap(text, textPaint, pageWidth - 2 * margin - indent)) {
            ensure(size + 5f)
            y += size + 2f
            canvas!!.drawText(line, margin + indent, y, textPaint)
            y += 3f
        }
    }

    private fun heading(text: String) {
        ensure(40f)
        y += 14f
        val current = canvas!!
        current.drawRect(margin, y, margin + 4f, y + 16f, Paint().apply { color = accent })
        current.drawText(text, margin + 10f, y + 13f, paint(14f, ink, true))
        y += 24f
    }

    private fun header(data: ReportData) {
        val current = canvas!!
        current.drawRect(0f, 0f, pageWidth.toFloat(), 96f, Paint().apply { color = ink })
        current.drawRect(0f, 96f, pageWidth.toFloat(), 100f, Paint().apply { color = accent })
        current.drawText("PaceFit AI", margin, 46f, paint(26f, accent, true))
        current.drawText("Informe de actividad", margin, 68f, paint(13f, Color.WHITE))
        val right = paint(9f, Color.WHITE)
        val lines = listOfNotNull(
            "Generado: $generatedLabel",
            "Versión de la app: ${data.appVersion}",
            data.userName?.takeIf { it.isNotBlank() }?.let { "Usuario: $it" },
        )
        var lineY = 40f
        for (line in lines) {
            current.drawText(line, pageWidth - margin - right.measureText(line), lineY, right)
            lineY += 14f
        }
        y = 116f
    }

    private fun summarySection(summary: ReportSummary, data: ReportData) {
        heading("Resumen de actividades")
        if (summary.totalActivities == 0) {
            paragraph("No hay actividades completadas en el historial. El informe no incluye estadísticas porque no se inventan datos.", color = grey)
            if (summary.incompleteCount > 0) {
                paragraph("Actividades interrumpidas o sin finalizar: ${summary.incompleteCount}.", color = grey)
            }
            return
        }
        val first = data.activities.minOf { it.startedAt }
        val last = data.activities.maxOf { it.startedAt }
        paragraph("Periodo: ${dateFormat.format(Date(first))} a ${dateFormat.format(Date(last))}")
        paragraph("Actividades completadas: ${summary.totalActivities}")
        paragraph("Duración total: ${ReportStats.formatDuration(summary.totalDurationMillis)} (media ${ReportStats.formatDuration(summary.avgDurationMillis)})")
        paragraph(
            if (summary.totalDistanceM > 0) {
                String.format(
                    Locale.getDefault(),
                    "Distancia a pie total: %.2f km · Ritmo medio: %s",
                    summary.totalDistanceM / 1000.0,
                    ReportStats.formatPace(summary.avgPaceSecPerKm),
                )
            } else {
                "Distancia: sin datos de caminata en las actividades."
            },
        )
        summary.trendText?.let { paragraph("Tendencia: $it") }
        if (summary.incompleteCount > 0) {
            paragraph("Actividades interrumpidas o sin finalizar (no incluidas en los totales): ${summary.incompleteCount}.", color = grey)
        }
    }

    private fun heartRateSection(summary: ReportSummary) {
        heading("Frecuencia cardíaca")
        val heartRate = summary.heartRate
        if (heartRate == null) {
            paragraph("No hay mediciones de frecuencia cardíaca registradas.", color = grey)
            return
        }
        paragraph(String.format(Locale.getDefault(), "Mediciones: %d (banda BLE: %d, manuales: %d)",
            heartRate.count, heartRate.bleCount, heartRate.manualCount))
        paragraph(String.format(Locale.getDefault(), "Mínimo: %d BPM · Máximo: %d BPM · Media: %.0f BPM",
            heartRate.min, heartRate.max, heartRate.avg))
        paragraph("Las mediciones manuales se identifican como tales y no se presentan como mediciones de la banda.",
            color = grey, size = 9f)
    }

    private fun activitiesTable(data: ReportData, summary: ReportSummary) {
        heading("Actividades realizadas")
        val activities = data.activities.sortedByDescending { it.startedAt }.take(40)
        if (activities.isEmpty()) {
            paragraph("Sin actividades.", color = grey)
            return
        }
        val columns = floatArrayOf(130f, 90f, 80f, 100f, 100f)
        row(arrayOf("Fecha", "Duración", "Dist. (km)", "Pulso medio", "Estado"), columns, true)
        for (activity in activities) {
            val heartRate = summary.heartRatePerActivity[activity.id]
            row(
                arrayOf(
                    dateFormat.format(Date(activity.startedAt)),
                    ReportStats.formatDuration(activity.durationMillis),
                    if (activity.distanceM > 0) String.format(Locale.getDefault(), "%.2f", activity.distanceM / 1000.0) else "—",
                    heartRate?.let { String.format(Locale.getDefault(), "%.0f BPM", it.avg) } ?: "—",
                    when {
                        activity.state == "INTERRUPTED" -> "Interrumpida"
                        activity.endedAt == null -> "En curso"
                        else -> "Completada"
                    },
                ),
                columns,
                false,
            )
        }
        if (data.activities.size > activities.size) {
            paragraph("Se muestran las ${activities.size} actividades más recientes.", size = 8f, color = grey)
        }
    }

    private fun row(cells: Array<String>, columns: FloatArray, header: Boolean) {
        ensure(18f)
        val current = canvas!!
        val rowHeight = 16f
        if (header) {
            current.drawRect(margin, y, pageWidth - margin, y + rowHeight, Paint().apply { color = ink })
        } else {
            current.drawLine(margin, y + rowHeight, pageWidth - margin, y + rowHeight,
                Paint().apply { color = Color.LTGRAY; strokeWidth = 0.5f })
        }
        val textPaint = paint(8f, if (header) Color.WHITE else Color.BLACK, header)
        var x = margin + 3f
        for (index in cells.indices) {
            var text = cells[index]
            while (text.length > 1 && textPaint.measureText(text) > columns[index] - 4f) {
                text = text.dropLast(1)
            }
            current.drawText(text, x, y + 11.5f, textPaint)
            x += columns[index]
        }
        y += rowHeight
    }

    private fun chartsSection(data: ReportData, summary: ReportSummary) {
        val completed = data.activities.filter { it.endedAt != null }.sortedBy { it.startedAt }
        val distances = completed.filter { it.distanceM > 0 }.takeLast(10)
        val heartRates = completed.mapNotNull { activity ->
            summary.heartRatePerActivity[activity.id]?.let { activity to it.avg }
        }.takeLast(10)
        if (distances.size < 2 && heartRates.size < 2) return
        heading("Tendencias")
        if (distances.size >= 2) {
            barChart(
                "Distancia por actividad (km)",
                distances.map { it.distanceM / 1000.0 },
                distances.map { SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(it.startedAt)) },
            )
        }
        if (heartRates.size >= 2) {
            lineChart(
                "Pulso medio por actividad (BPM)",
                heartRates.map { it.second },
                heartRates.map { SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(it.first.startedAt)) },
            )
        }
    }

    private fun barChart(title: String, values: List<Double>, labels: List<String>) {
        val height = 120f
        ensure(height + 30f)
        val current = canvas!!
        paragraph(title, 10f, ink, true)
        val x0 = margin + 5f
        val width = pageWidth - 2 * margin - 10f
        val top = y + 6f
        val maximum = (values.maxOrNull() ?: 1.0).coerceAtLeast(0.001)
        val barWidth = width / values.size
        val barPaint = Paint().apply { color = accent }
        val labelPaint = paint(7.5f, grey)
        for (index in values.indices) {
            val barHeight = (values[index] / maximum * (height - 28f)).toFloat()
            val x = x0 + index * barWidth + barWidth * 0.15f
            current.drawRect(x, top + (height - 18f) - barHeight, x + barWidth * 0.7f, top + (height - 18f), barPaint)
            val value = String.format(Locale.getDefault(), "%.1f", values[index])
            current.drawText(value, x + barWidth * 0.35f - labelPaint.measureText(value) / 2,
                top + (height - 21f) - barHeight, labelPaint)
            current.drawText(labels[index], x + barWidth * 0.35f - labelPaint.measureText(labels[index]) / 2,
                top + height - 6f, labelPaint)
        }
        current.drawLine(x0, top + height - 18f, x0 + width, top + height - 18f,
            Paint().apply { color = Color.GRAY; strokeWidth = 0.7f })
        y = top + height + 6f
    }

    private fun lineChart(title: String, values: List<Double>, labels: List<String>) {
        val height = 120f
        ensure(height + 30f)
        val current = canvas!!
        paragraph(title, 10f, ink, true)
        val x0 = margin + 20f
        val width = pageWidth - 2 * margin - 40f
        val top = y + 6f
        val minimum = (values.minOrNull() ?: 0.0) - 5
        val maximum = (values.maxOrNull() ?: 1.0) + 5
        val range = (maximum - minimum).coerceAtLeast(1.0)
        val plotHeight = height - 28f
        fun px(index: Int) = x0 + width * index / (values.size - 1).coerceAtLeast(1)
        fun py(value: Double) = top + 4f + plotHeight - ((value - minimum) / range * plotHeight).toFloat()
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; strokeWidth = 2f }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }
        val labelPaint = paint(7.5f, grey)
        for (index in 1 until values.size) {
            current.drawLine(px(index - 1), py(values[index - 1]), px(index), py(values[index]), linePaint)
        }
        for (index in values.indices) {
            current.drawCircle(px(index), py(values[index]), 3f, dotPaint)
            val value = String.format(Locale.getDefault(), "%.0f", values[index])
            current.drawText(value, px(index) - labelPaint.measureText(value) / 2, py(values[index]) - 6f, labelPaint)
            current.drawText(labels[index], px(index) - labelPaint.measureText(labels[index]) / 2,
                top + height - 6f, labelPaint)
        }
        y = top + height + 6f
    }

    private fun recommendationsSection(summary: ReportSummary) {
        heading("Recomendaciones orientativas")
        for (recommendation in summary.recommendations) paragraph("• $recommendation", indent = 4f)
    }

    private fun consentSection() {
        heading("Aviso y consentimiento para compartir")
        paragraph("Este informe NO constituye un diagnóstico médico ni sustituye la opinión de un profesional de la salud. Los datos proceden de lo que registraste en la app y de sensores de consumo que pueden presentar variaciones.", size = 9f)
        paragraph("Contiene datos de salud y se generó solo en tu dispositivo; PaceFit AI no lo sube a ningún servidor. Antes de compartirlo, la app te pide tu consentimiento expreso: tú decides cuándo y con quién.", size = 9f)
    }
}
