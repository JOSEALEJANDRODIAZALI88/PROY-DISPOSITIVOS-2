package com.pacefit.ai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pacefit.ai.data.RoutePointEntity
import com.pacefit.ai.ui.SurfaceCard
import com.pacefit.ai.ui.decimal
import com.pacefit.ai.ui.theme.PaceColors
import kotlin.math.roundToInt

@Composable
internal fun ElevationChart(points: List<RoutePointEntity>) {
    val samples = remember(points) {
        points.mapNotNull { it.altitudeMeters?.takeIf(Double::isFinite) }
    }
    if (samples.size < 2) return
    val min = remember(samples) { samples.min() }
    val max = remember(samples) { samples.max() }
    var selected by remember(samples) { mutableIntStateOf(samples.lastIndex) }
    SurfaceCard {
        Text("Altitud registrada", style = MaterialTheme.typography.titleLarge)
        Text("${decimal(samples[selected])} m", style = MaterialTheme.typography.headlineMedium)
        Canvas(Modifier.fillMaxWidth().height(96.dp).pointerInput(samples) {
            detectTapGestures { tap ->
                val usableWidth = (size.width - 16.dp.toPx()).coerceAtLeast(1f)
                selected = (((tap.x - 8.dp.toPx()) / usableWidth) * samples.lastIndex)
                    .roundToInt().coerceIn(samples.indices)
            }
        }) {
            val inset = 8.dp.toPx()
            val width = (size.width - inset * 2).coerceAtLeast(1f)
            val height = (size.height - inset * 2).coerceAtLeast(1f)
            val span = (max - min).coerceAtLeast(1.0)
            fun point(index: Int) = Offset(inset + width * index / samples.lastIndex,
                inset + height * (1f - ((samples[index] - min) / span).toFloat()))
            repeat(3) { index ->
                val y = inset + height * index / 2
                drawLine(PaceColors.Outline, Offset(inset, y), Offset(inset + width, y), 1.dp.toPx())
            }
            val path = Path().apply {
                val stride = (samples.size / (width.toInt().coerceAtLeast(1))).coerceAtLeast(1)
                val start = point(0)
                moveTo(start.x, start.y)
                for (index in stride until samples.lastIndex step stride) {
                    val value = point(index)
                    lineTo(value.x, value.y)
                }
                val end = point(samples.lastIndex)
                lineTo(end.x, end.y)
            }
            drawPath(path, PaceColors.Red, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(PaceColors.LightSurface, 4.dp.toPx(), point(selected))
        }
        Slider(value = selected.toFloat(), onValueChange = { selected = it.roundToInt().coerceIn(samples.indices) },
            valueRange = 0f..samples.lastIndex.toFloat(),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Seleccionar lectura de altitud" })
        Text("Mín. ${decimal(min)} m · Máx. ${decimal(max)} m",
            style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
    }
}
