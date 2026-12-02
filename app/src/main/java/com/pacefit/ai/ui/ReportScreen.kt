package com.pacefit.ai.ui

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pacefit.ai.BuildConfig
import com.pacefit.ai.report.ReportStats
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import com.pacefit.ai.ui.theme.PaceColors
import java.util.Locale

@Composable
fun ReportScreen(viewModel: ReportViewModel, userName: String?) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var consent by remember { mutableStateOf(false) }
    LaunchedEffect(userName) { viewModel.refresh(userName) }

    Page("Informe PDF", "Se genera en este teléfono, sin conexión y sin subir tus datos.") {
        state.error?.let { Notice(it, true) }
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        val summary = state.summary
        if (summary != null) {
            SurfaceCard {
                Text("Resumen", style = MaterialTheme.typography.titleMedium, color = PaceColors.Accent)
                Text("${summary.totalActivities} actividades completadas", style = MaterialTheme.typography.headlineSmall)
                Text("${String.format(Locale.getDefault(), "%.2f", summary.totalDistanceM / 1000.0)} km a pie")
                Text("Duración total: ${ReportStats.formatDuration(summary.totalDurationMillis)}")
                Text("Ritmo medio: ${ReportStats.formatPace(summary.avgPaceSecPerKm)}")
                summary.heartRate?.let { heartRate ->
                    Text("Pulso: ${heartRate.min}–${heartRate.max} BPM · media ${String.format(Locale.getDefault(), "%.0f", heartRate.avg)} BPM")
                    Text("${heartRate.bleCount} lecturas BLE y ${heartRate.manualCount} manuales", color = PaceColors.Muted)
                } ?: Text("Sin mediciones de pulso.", color = PaceColors.Muted)
                if (summary.incompleteCount > 0) {
                    Text("${summary.incompleteCount} actividades en curso o interrumpidas no se incluyen en los totales.",
                        color = PaceColors.Muted)
                }
                summary.trendText?.let { Text(it) }
            }
            SurfaceCard {
                Text("Recomendaciones", style = MaterialTheme.typography.titleMedium, color = PaceColors.Accent)
                summary.recommendations.forEach { recommendation ->
                    Text("• $recommendation", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else if (!state.loading) {
            Notice("No hay datos suficientes para preparar el resumen.")
        }

        SurfaceCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(consent, { consent = it })
                Column(Modifier.weight(1f)) {
                    Text("Entiendo que el PDF contiene datos de salud.", fontWeight = FontWeight.SemiBold)
                    Text("Solo se compartirá si yo elijo hacerlo.", style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                }
            }
            Button({ viewModel.generate(userName) }, Modifier.fillMaxWidth(),
                enabled = consent && !state.generating && !state.loading) {
                Icon(Icons.Default.Description, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (state.generating) "Generando PDF…" else "Generar informe PDF")
            }
            if (state.generating) LinearProgressIndicator(Modifier.fillMaxWidth())
            val file = state.generated
            if (file != null) {
                Text("Informe listo: ${file.name}", fontWeight = FontWeight.SemiBold)
                Text("Guardado en el almacenamiento privado de la app.", style = MaterialTheme.typography.bodySmall,
                    color = PaceColors.Muted)
                OutlinedButton({
                    val authority = "${context.packageName}${if (BuildConfig.DEBUG) ".debug.files" else ".fileprovider"}"
                    val uri = FileProvider.getUriForFile(context, authority, file)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Informe de actividad PaceFit AI")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(send, "Compartir informe"))
                }, Modifier.fillMaxWidth(), enabled = consent) {
                    Icon(Icons.Default.Share, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Compartir PDF")
                }
            }
        }
        Notice("El informe no es un diagnóstico médico. Las lecturas de bandas de consumo son orientativas.")
    }
}
