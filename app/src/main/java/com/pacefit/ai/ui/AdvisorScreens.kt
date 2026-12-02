package com.pacefit.ai.ui

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pacefit.ai.PaceFitApplication
import com.pacefit.ai.data.buildAdvisorSummaries
import com.pacefit.ai.domain.AdvisorContext
import com.pacefit.ai.domain.AdvisorSafety
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import com.pacefit.ai.ui.theme.PaceColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** PF-012: asesor orientativo. La conversación vive en Room; las consultas a la IA son opcionales. */
class AdvisorViewModel(application: Application) : AndroidViewModel(application) {
    private val app get() = getApplication<PaceFitApplication>()
    val messages = app.advisorRepository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val mutableBusy = MutableStateFlow(false)
    val busy = mutableBusy.asStateFlow()
    private val mutableNotice = MutableStateFlow<String?>(null)
    val notice = mutableNotice.asStateFlow()

    fun dismissNotice() { mutableNotice.value = null }

    fun ask(question: String, includeSummaries: Boolean, onSent: () -> Unit) {
        if (!mutableBusy.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val weight = app.healthRepository.observe().first()?.weightKg
                val summaries = if (includeSummaries) buildAdvisorSummaries(app.database, weight) else emptyList()
                app.advisorRepository.ask(question, summaries)
                onSent()
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalArgumentException) {
                mutableNotice.value = error.message ?: "Pregunta no válida."
            } catch (_: Exception) {
                mutableNotice.value = "No se pudo guardar la conversación en este teléfono."
            } finally {
                mutableBusy.value = false
            }
        }
    }

    fun clear() {
        viewModelScope.launch {
            try {
                app.advisorRepository.clear()
                mutableNotice.value = "Conversación borrada de este teléfono."
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableNotice.value = "No se pudo borrar la conversación."
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun AdvisorScreen(viewModel: AdvisorViewModel = viewModel()) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    var question by rememberSaveable { mutableStateOf("") }
    var includeSummaries by rememberSaveable { mutableStateOf(false) } // desactivado por defecto: consentimiento explícito
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val problem = if (question.isBlank()) null else AdvisorSafety.questionProblem(question)

    Page("Asesor IA", "Orientación general; no es un servicio médico") {
        Notice("El asesor da orientación general a partir de estimaciones. No diagnostica ni indica medicamentos o dosis. " +
            "Si tienes síntomas graves, busca atención médica inmediata.")
        SurfaceCard {
            Row(Modifier.fillMaxWidth().toggleable(includeSummaries, enabled = !busy, role = Role.Switch,
                onValueChange = { includeSummaries = it }),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Incluir mis últimos ${AdvisorContext.MAX_SUMMARIES} días en esta consulta", Modifier.weight(1f))
                Switch(includeSummaries, null, enabled = !busy)
            }
            Text(if (includeSummaries) "Se enviarán, por día: fecha, distancia a pie, duración, subida, energía estimada y agua " +
                "registrada. No se envían ubicación, nombre, correo ni tus medidas de salud."
            else "Sin esta opción solo se envía tu pregunta.",
                style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
            OutlinedTextField(question, { question = it.take(AdvisorContext.MAX_QUESTION) }, Modifier.fillMaxWidth(),
                label = { Text("Tu pregunta") }, minLines = 2, maxLines = 5, enabled = !busy,
                isError = problem != null, supportingText = { Text(problem ?: "${question.length}/${AdvisorContext.MAX_QUESTION}") })
            Button({ viewModel.ask(question, includeSummaries) { question = "" } }, Modifier.fillMaxWidth(),
                enabled = !busy && question.isNotBlank() && problem == null) {
                Text(if (busy) "Consultando…" else "Preguntar")
            }
        }
        notice?.let { text ->
            Notice(text)
            TextButton({ viewModel.dismissNotice() }) { Text("Cerrar aviso") }
        }
        if (messages.isEmpty()) Text("Aún no hay conversación. Todo se guarda solo en este teléfono.", color = PaceColors.Muted)
        messages.asReversed().forEach { message ->
            if (message.role == "USER") {
                SurfaceCard {
                    Text("Tú", style = MaterialTheme.typography.labelLarge, color = PaceColors.Muted)
                    Text(message.text)
                }
            } else if (message.urgent) {
                Notice(message.text, error = true)
            } else {
                SurfaceCard {
                    val label = when (message.source) {
                        "AI" -> "Asesor IA"
                        "RULES" -> "Regla de seguridad (sin IA)"
                        else -> "Respaldo automático (sin IA)"
                    }
                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(message.text)
                    message.reason?.let {
                        Text("Motivo del respaldo: $it", style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                    }
                }
            }
        }
        if (messages.isNotEmpty()) {
            FlowRow { OutlinedButton({ confirmClear = true }, enabled = !busy) { Text("Borrar conversación") } }
        }
    }
    if (confirmClear) ConfirmDialog("¿Borrar la conversación?",
        "Se eliminarán de este teléfono todas las preguntas y respuestas. No se puede deshacer.",
        { confirmClear = false }) { viewModel.clear(); confirmClear = false }
}
