package com.example.paceia.report

import com.example.paceia.data.ActStatus
import com.example.paceia.data.ActivityRecord
import com.example.paceia.data.HrSample
import com.example.paceia.data.Source

data class HrSummary(val count: Int, val min: Int, val max: Int, val avg: Double, val bleCount: Int, val manualCount: Int)

data class ReportData(
    val userName: String?,
    val generatedAtMs: Long,
    val appVersion: String,
    val activities: List<ActivityRecord>,
    val hr: List<HrSample>
)

data class ReportSummary(
    val totalActivities: Int,
    val totalDurationSec: Long,
    val totalDistanceM: Double,
    val avgDurationSec: Long,
    val avgPaceSecPerKm: Double?,
    val hr: HrSummary?,
    val hrPerActivity: Map<Long, HrSummary>,
    val trendText: String?,
    val incompleteCount: Int,
    val recommendations: List<String>
)

/** Estadísticas calculadas SOLO a partir de datos reales; si no hay datos, no se inventan. */
object ReportStats {

    fun summarizeHr(samples: List<HrSample>): HrSummary? {
        if (samples.isEmpty()) return null
        return HrSummary(
            count = samples.size,
            min = samples.minOf { it.bpm },
            max = samples.maxOf { it.bpm },
            avg = samples.sumOf { it.bpm }.toDouble() / samples.size,
            bleCount = samples.count { it.source == Source.BLE },
            manualCount = samples.count { it.source == Source.MANUAL }
        )
    }

    /** Compara la media de distancia de la mitad reciente con la de la mitad anterior (>= 4 actividades con distancia). */
    fun trend(activitiesAsc: List<ActivityRecord>): String? {
        val withDist = activitiesAsc.filter { it.distanceM > 0 }
        if (withDist.size < 4) return null
        val half = withDist.size / 2
        val older = withDist.take(half).map { it.distanceM }.average()
        val recent = withDist.takeLast(half).map { it.distanceM }.average()
        if (older <= 0) return null
        val pct = (recent - older) / older * 100.0
        val rounded = Math.round(pct).toInt()
        return when {
            rounded > 5 -> "La distancia media por actividad subió un $rounded % respecto a la etapa anterior."
            rounded < -5 -> "La distancia media por actividad bajó un ${-rounded} % respecto a la etapa anterior."
            else -> "La distancia media por actividad se mantiene estable (variación de $rounded %)."
        }
    }

    fun summarize(data: ReportData): ReportSummary {
        val acts = data.activities.sortedBy { it.startedAt }
        val done = acts.filter { it.status == ActStatus.COMPLETED }
        val totalDur = done.sumOf { it.durationSec }
        val totalDist = done.sumOf { it.distanceM }
        val avgDur = if (done.isEmpty()) 0L else totalDur / done.size
        val pace = if (totalDist >= 100.0 && totalDur > 0) totalDur / (totalDist / 1000.0) else null
        val perAct = data.hr.filter { it.activityId != null }.groupBy { it.activityId!! }
            .mapValues { summarizeHr(it.value)!! }
        return ReportSummary(
            totalActivities = done.size,
            totalDurationSec = totalDur,
            totalDistanceM = totalDist,
            avgDurationSec = avgDur,
            avgPaceSecPerKm = pace,
            hr = summarizeHr(data.hr),
            hrPerActivity = perAct,
            trendText = trend(done),
            incompleteCount = acts.size - done.size,
            recommendations = recommendations(done, data.hr)
        )
    }

    /** Recomendaciones ORIENTATIVAS y genéricas; no son diagnóstico. */
    fun recommendations(done: List<ActivityRecord>, hr: List<HrSample>): List<String> {
        val out = ArrayList<String>()
        if (done.isEmpty()) {
            out.add("Aún no hay actividades completadas. Registra algunas para obtener un resumen útil.")
        } else {
            val spanDays = ((done.last().startedAt - done.first().startedAt) / 86_400_000L).coerceAtLeast(1)
            val perWeek = done.size * 7.0 / spanDays
            if (done.size >= 3 && perWeek < 2.0) out.add("Intenta repartir tu actividad en al menos 2 o 3 sesiones por semana si te resulta cómodo.")
            out.add("Aumenta la carga de forma gradual y deja días de descanso entre sesiones intensas.")
        }
        if (hr.isNotEmpty()) {
            out.add("Los valores de pulso son orientativos; las bandas de consumo pueden variar unos latidos respecto a un equipo médico.")
        }
        out.add("Si notas mareo, dolor en el pecho o falta de aire, detén la actividad y consulta a un profesional de la salud.")
        return out
    }

    fun formatDuration(sec: Long): String {
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    }

    fun formatPace(secPerKm: Double?): String {
        if (secPerKm == null) return "—"
        val total = Math.round(secPerKm).toInt()
        return String.format("%d:%02d min/km", total / 60, total % 60)
    }
}
