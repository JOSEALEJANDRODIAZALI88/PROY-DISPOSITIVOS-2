package com.pacefit.ai.report

import com.pacefit.ai.data.HeartRateSampleEntity
import java.util.Locale

object ReportStats {
    fun summarizeHeartRate(samples: List<HeartRateSampleEntity>): HrSummary? {
        if (samples.isEmpty()) return null
        return HrSummary(
            count = samples.size,
            min = samples.minOf { it.bpm },
            max = samples.maxOf { it.bpm },
            avg = samples.sumOf { it.bpm }.toDouble() / samples.size,
            bleCount = samples.count { it.source == "BLE" },
            manualCount = samples.count { it.source == "MANUAL" },
        )
    }

    fun trend(activitiesAscending: List<ReportActivity>): String? {
        val withDistance = activitiesAscending.filter { it.distanceM > 0 }
        if (withDistance.size < 4) return null
        val half = withDistance.size / 2
        val older = withDistance.take(half).map { it.distanceM }.average()
        val recent = withDistance.takeLast(half).map { it.distanceM }.average()
        if (older <= 0) return null
        val percentage = (recent - older) / older * 100.0
        val rounded = Math.round(percentage).toInt()
        return when {
            rounded > 5 -> "La distancia media por actividad subió un $rounded % respecto a la etapa anterior."
            rounded < -5 -> "La distancia media por actividad bajó un ${-rounded} % respecto a la etapa anterior."
            else -> "La distancia media por actividad se mantiene estable (variación de $rounded %)."
        }
    }

    fun summarize(data: ReportData): ReportSummary {
        val activities = data.activities.sortedBy { it.startedAt }
        val completed = activities.filter { it.endedAt != null }
        val totalDuration = completed.sumOf { it.durationMillis }
        val totalDistance = completed.sumOf { it.distanceM }
        val averageDuration = if (completed.isEmpty()) 0L else totalDuration / completed.size
        val pace = if (totalDistance >= 100.0 && totalDuration > 0) {
            totalDuration / 1000.0 / (totalDistance / 1000.0)
        } else {
            null
        }
        val perActivity = data.heartRate.filter { it.sessionId != null }
            .groupBy { it.sessionId!! }
            .mapValues { summarizeHeartRate(it.value)!! }
        return ReportSummary(
            totalActivities = completed.size,
            totalDurationMillis = totalDuration,
            totalDistanceM = totalDistance,
            avgDurationMillis = averageDuration,
            avgPaceSecPerKm = pace,
            heartRate = summarizeHeartRate(data.heartRate),
            heartRatePerActivity = perActivity,
            trendText = trend(completed),
            incompleteCount = activities.size - completed.size,
            recommendations = recommendations(completed, data.heartRate),
        )
    }

    fun recommendations(completed: List<ReportActivity>, heartRate: List<HeartRateSampleEntity>): List<String> {
        val result = ArrayList<String>()
        if (completed.isEmpty()) {
            result.add("Aún no hay actividades completadas. Registra algunas para obtener un resumen útil.")
        } else {
            val spanDays = ((completed.last().startedAt - completed.first().startedAt) / 86_400_000L).coerceAtLeast(1)
            val perWeek = completed.size * 7.0 / spanDays
            if (completed.size >= 3 && perWeek < 2.0) {
                result.add("Intenta repartir tu actividad en al menos 2 o 3 sesiones por semana si te resulta cómodo.")
            }
            result.add("Aumenta la carga de forma gradual y deja días de descanso entre sesiones intensas.")
        }
        if (heartRate.isNotEmpty()) {
            result.add("Los valores de pulso son orientativos; las bandas de consumo pueden variar unos latidos respecto a un equipo médico.")
        }
        result.add("Si notas mareo, dolor en el pecho o falta de aire, detén la actividad y consulta a un profesional de la salud.")
        return result
    }

    fun formatDuration(millis: Long): String {
        val seconds = millis / 1000
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val remaining = seconds % 60
        return if (hours > 0) {
            String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, remaining)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", minutes, remaining)
        }
    }

    fun formatPace(secondsPerKm: Double?): String {
        if (secondsPerKm == null) return "—"
        val total = Math.round(secondsPerKm).toInt()
        return String.format(Locale.getDefault(), "%d:%02d min/km", total / 60, total % 60)
    }
}
