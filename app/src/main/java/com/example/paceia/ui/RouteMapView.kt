package com.example.paceia.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import com.example.paceia.route.Pt
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Mapa esquemático (sin teselas): dibuja en metros locales el recorrido objetivo, el recorrido real y la
 * posición actual. Norte arriba. No ajusta nada a calles: la geometría es exactamente la del dibujo.
 */
class RouteMapView(context: Context) : View(context) {
    private var planned: List<Pt> = emptyList()
    private var closed = false
    private var track: List<Pt> = emptyList()
    private var current: Pt? = null
    private var showOrigin = false

    private val plannedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Pace.Primary; style = Paint.Style.STROKE; strokeWidth = context.dp(3).toFloat()
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color_WHITE; style = Paint.Style.STROKE; strokeWidth = context.dp(2).toFloat()
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val gridPaint = Paint().apply { color = Pace.Border; strokeWidth = 1f }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Pace.TextSecondary; textSize = context.dp(11).toFloat() }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Pace.Info }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color_WHITE; style = Paint.Style.STROKE; strokeWidth = context.dp(2).toFloat()
    }
    private val startPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Pace.Success }

    init {
        background = context.roundedBg(Pace.SurfaceVariant, Pace.Border, 22)
        contentDescription = "Mapa esquemático del recorrido"
    }

    fun setData(planned: List<Pt>, closed: Boolean, track: List<Pt> = emptyList(), current: Pt? = null, showOrigin: Boolean = false) {
        this.planned = planned
        this.closed = closed
        this.track = track
        this.current = current
        this.showOrigin = showOrigin
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, w)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val all = ArrayList<Pt>(planned.size + track.size + 2)
        all.addAll(planned); all.addAll(track)
        current?.let { all.add(it) }
        if (showOrigin) all.add(Pt(0.0, 0.0))
        if (all.isEmpty()) {
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("Sin recorrido", width / 2f, height / 2f, textPaint)
            return
        }
        var minX = all.minOf { it.x }; var maxX = all.maxOf { it.x }
        var minY = all.minOf { it.y }; var maxY = all.maxOf { it.y }
        val span = max(max(maxX - minX, maxY - minY), 50.0) // mínimo 50 m visibles
        val cx = (minX + maxX) / 2; val cy = (minY + maxY) / 2
        val pad = context.dp(24).toFloat()
        val scale = ((min(width, height) - 2 * pad) / span).toFloat()
        fun sx(x: Double) = width / 2f + ((x - cx) * scale).toFloat()
        fun sy(y: Double) = height / 2f - ((y - cy) * scale).toFloat()

        // Cuadrícula con paso "redondo" (50, 100, 250, 500, 1000 m...)
        val step = niceStep(span / 4)
        var gx = Math.floor((cx - span) / step) * step
        while (gx <= cx + span) { canvas.drawLine(sx(gx), 0f, sx(gx), height.toFloat(), gridPaint); gx += step }
        var gy = Math.floor((cy - span) / step) * step
        while (gy <= cy + span) { canvas.drawLine(0f, sy(gy), width.toFloat(), sy(gy), gridPaint); gy += step }

        if (planned.size > 1) {
            val p = Path()
            planned.forEachIndexed { i, pt -> if (i == 0) p.moveTo(sx(pt.x), sy(pt.y)) else p.lineTo(sx(pt.x), sy(pt.y)) }
            if (closed) p.close()
            canvas.drawPath(p, plannedPaint)
            canvas.drawCircle(sx(planned[0].x), sy(planned[0].y), context.dp(6).toFloat(), startPaint) // inicio
        }
        if (track.size > 1) {
            val p = Path()
            track.forEachIndexed { i, pt -> if (i == 0) p.moveTo(sx(pt.x), sy(pt.y)) else p.lineTo(sx(pt.x), sy(pt.y)) }
            canvas.drawPath(p, trackPaint)
        }
        if (showOrigin) {
            val r = context.dp(5).toFloat()
            canvas.drawLine(sx(0.0) - r, sy(0.0), sx(0.0) + r, sy(0.0), ringPaint)
            canvas.drawLine(sx(0.0), sy(0.0) - r, sx(0.0), sy(0.0) + r, ringPaint)
        }
        current?.let {
            canvas.drawCircle(sx(it.x), sy(it.y), context.dp(7).toFloat(), dotPaint)
            canvas.drawCircle(sx(it.x), sy(it.y), context.dp(7).toFloat(), ringPaint)
        }
        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("N ↑   cuadrícula ${step.toInt()} m", pad / 2, height - pad / 2, textPaint)
    }

    private fun niceStep(raw: Double): Double {
        val options = doubleArrayOf(25.0, 50.0, 100.0, 250.0, 500.0, 1000.0, 2500.0)
        for (o in options) if (o >= raw) return o
        return options.last()
    }

    companion object {
        private val Color_WHITE = android.graphics.Color.WHITE
    }
}
