package com.example.paceia.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import com.example.paceia.route.Pt

/** Lienzo donde el usuario dibuja la figura a mano (uno o varios trazos). */
class DrawingView(context: Context) : View(context) {
    private val strokes = ArrayList<MutableList<Pt>>()
    private val paths = ArrayList<Path>()
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Pace.Primary
        style = Paint.Style.STROKE
        strokeWidth = context.dp(4).toFloat()
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Pace.TextSecondary
        textSize = context.dp(14).toFloat()
        textAlign = Paint.Align.CENTER
    }

    init {
        background = context.roundedBg(Pace.SurfaceVariant, Pace.Border, 22)
        contentDescription = "Lienzo para dibujar la figura del recorrido"
    }

    fun strokesCopy(): List<List<Pt>> = strokes.map { it.toList() }
    fun hasDrawing(): Boolean = strokes.any { it.size > 1 }

    fun clear() {
        strokes.clear(); paths.clear(); invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, w) // lienzo cuadrado
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                strokes.add(mutableListOf(Pt(event.x.toDouble(), event.y.toDouble())))
                paths.add(Path().apply { moveTo(event.x, event.y) })
            }
            MotionEvent.ACTION_MOVE -> {
                val s = strokes.lastOrNull() ?: return true
                val p = paths.last()
                for (i in 0 until event.historySize) {
                    s.add(Pt(event.getHistoricalX(i).toDouble(), event.getHistoricalY(i).toDouble()))
                    p.lineTo(event.getHistoricalX(i), event.getHistoricalY(i))
                }
                s.add(Pt(event.x.toDouble(), event.y.toDouble()))
                p.lineTo(event.x, event.y)
            }
            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        invalidate()
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (paths.isEmpty()) canvas.drawText("Dibuja aquí tu figura", width / 2f, height / 2f, hint)
        for (p in paths) canvas.drawPath(p, linePaint)
    }
}
