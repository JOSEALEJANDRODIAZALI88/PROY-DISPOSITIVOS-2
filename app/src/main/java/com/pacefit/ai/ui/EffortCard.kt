package com.pacefit.ai.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.pacefit.ai.domain.EffortEstimate
import com.pacefit.ai.ui.theme.PaceColors
import kotlin.math.roundToInt

@Composable
fun EffortCard(estimate: EffortEstimate, hasWeight: Boolean) {
    SurfaceCard {
        Text("Esfuerzo estimado", style = MaterialTheme.typography.titleLarge)
        Column(
            Modifier.semantics {
                contentDescription = "Estimación de esfuerzo: ${estimate.gait.label}, " +
                    "${estimate.ascentMeters.roundToInt()} metros de subida"
            },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("${estimate.gait.label} · ${decimal(estimate.distanceMeters)} m a pie con altitud válida")
            if (estimate.slopeKnown) {
                Text("Subida ${estimate.ascentMeters.roundToInt()} m · bajada ${estimate.descentMeters.roundToInt()} m · " +
                    "pendiente máx. ${decimal(estimate.maxAbsSlope * 100)} %")
                if (estimate.clampedWindows > 0) {
                    Text("${estimate.clampedWindows} ventana(s) superaron el rango validado ±45 % y se limitaron.",
                        style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                }
            } else {
                Text("Sin altitud suficiente: se asumió terreno plano.")
            }
            Text("Tiempo orientativo a pie (Tobler): ${duration((estimate.walkingSeconds * 1000).toLong())}")
            if (estimate.kcal != null) {
                Text("Energía estimada: ≈ ${estimate.kcal!!.roundToInt()} kcal")
            } else if (!hasWeight) {
                Text("Completa tu peso en el perfil de salud para estimar la energía.")
            }
            Text(estimate.explanation(), style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
        }
    }
}
