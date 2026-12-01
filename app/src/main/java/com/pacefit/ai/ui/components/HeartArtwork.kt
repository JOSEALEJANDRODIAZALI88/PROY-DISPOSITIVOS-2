package com.pacefit.ai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform

/** Decorative original SVG from the local kit, drawn natively; not a medical signal. */
@Composable
fun HeartArtwork(modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(330f / 170f)) {
        withTransform({ scale(size.width / 330f, size.height / 170f, pivot = Offset.Zero) }) {
            drawOval(Brush.radialGradient(listOf(Color(0xA6E60000), Color.Transparent),
                center = Offset(165f, 83f), radius = 150f), Offset(15f, 3f), Size(300f, 160f))
            listOf(136f to 62f, 112f to 45f, 91f to 30f).forEach { (x, y) ->
                drawOval(Color(0x40FF665B), Offset(165f - x, 85f - y),
                    Size(x * 2, y * 2), style = Stroke(1f))
            }
            val heart = Path().apply {
                moveTo(165f, 145f); cubicTo(145f, 129f, 81f, 91f, 88f, 54f)
                cubicTo(94f, 17f, 139f, 10f, 165f, 41f)
                cubicTo(191f, 10f, 236f, 17f, 242f, 54f)
                cubicTo(249f, 91f, 185f, 129f, 165f, 145f); close()
            }
            drawPath(heart, Brush.linearGradient(
                0f to Color(0xFFFF665B), .3f to Color(0xFFFF0808),
                .75f to Color(0xFF800D05), 1f to Color(0xFF310703),
                start = Offset(88f, 20f), end = Offset(242f, 145f)))
            drawPath(heart, Color(0xB3FFD0BC), style = Stroke(1f))
            val shine = Path().apply { moveTo(102f, 64f); cubicTo(105f, 41f, 127f, 33f, 142f, 42f) }
            drawPath(shine, Color(0x8CFFF1E1), style = Stroke(5f, cap = StrokeCap.Round))
            val line = Path().apply {
                moveTo(30f, 92f); lineTo(123f, 92f); lineTo(137f, 75f); lineTo(151f, 110f)
                lineTo(166f, 61f); lineTo(185f, 92f); lineTo(300f, 92f)
            }
            drawPath(line, Color(0xFFFFF4EE), style = Stroke(2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(Color(0xFFFFB6A5), 3f, Offset(37f, 92f))
            drawCircle(Color(0xFFFFB6A5), 3f, Offset(293f, 92f))
        }
    }
}
