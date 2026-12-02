package com.pacefit.ai.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pacefit.ai.BuildConfig
import com.pacefit.ai.PaceFitApplication
import com.pacefit.ai.report.PdfReportGenerator
import com.pacefit.ai.report.ReportActivity
import com.pacefit.ai.report.ReportData
import com.pacefit.ai.report.ReportStats
import com.pacefit.ai.report.ReportSummary
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReportUiState(
    val loading: Boolean = true,
    val generating: Boolean = false,
    val data: ReportData? = null,
    val summary: ReportSummary? = null,
    val generated: File? = null,
    val error: String? = null,
)

class ReportViewModel(application: Application) : AndroidViewModel(application) {
    private val app get() = getApplication<PaceFitApplication>()
    private val mutable = MutableStateFlow(ReportUiState())
    val state = mutable.asStateFlow()

    fun refresh(userName: String?) {
        viewModelScope.launch {
            mutable.update { it.copy(loading = true, error = null) }
            runCatching { buildData(userName) }
                .onSuccess { data ->
                    mutable.update {
                        it.copy(loading = false, data = data, summary = ReportStats.summarize(data))
                    }
                }
                .onFailure { error ->
                    mutable.update { it.copy(loading = false, error = error.message ?: "No se pudo preparar el informe.") }
                }
        }
    }

    fun generate(userName: String?) {
        viewModelScope.launch {
            mutable.update { it.copy(generating = true, error = null, generated = null) }
            runCatching {
                val data = buildData(userName)
                withContext(Dispatchers.IO) { PdfReportGenerator(app).generate(data) } to data
            }.onSuccess { (file, data) ->
                mutable.update {
                    it.copy(generating = false, data = data, summary = ReportStats.summarize(data), generated = file)
                }
            }.onFailure { error ->
                mutable.update { it.copy(generating = false, error = error.message ?: "No se pudo generar el PDF.") }
            }
        }
    }

    fun clearError() {
        mutable.update { it.copy(error = null) }
    }

    private suspend fun buildData(userName: String?): ReportData {
        val distances = app.activityRepository.walkingDistances.first()
            .associate { it.sessionId to it.meters }
        val sessions = app.activityRepository.sessions.first()
        val activities = sessions.map { session ->
            ReportActivity(
                id = session.id,
                startedAt = session.startedAt,
                endedAt = session.endedAt,
                state = session.state,
                durationMillis = session.durationMillis,
                distanceM = distances[session.id] ?: 0.0,
            )
        }
        return ReportData(
            userName = userName,
            generatedAtMs = System.currentTimeMillis(),
            appVersion = BuildConfig.VERSION_NAME,
            activities = activities,
            heartRate = app.heartRateRepository.all(),
        )
    }
}
