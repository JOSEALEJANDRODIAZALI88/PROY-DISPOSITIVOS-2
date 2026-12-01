package com.example.paceia.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView

/** Paleta de PaceIA (modo oscuro, deportivo, verde lima). */
object Pace {
    val Bg = Color.parseColor("#100C0D")              // Background
    val Card = Color.parseColor("#1B1517")            // Surface
    val SurfaceVariant = Color.parseColor("#261B1E")  // Controles
    val Primary = Color.parseColor("#FF5C58")         // Acción principal
    val Accent = Color.parseColor("#FF9180")          // Énfasis
    val Text = Color.parseColor("#FFF7F5")            // On background
    val TextSecondary = Color.parseColor("#B4A3A8")   // Muted
    val Border = Color.parseColor("#39292E")          // Outline
    val Success = Color.parseColor("#91D4B3")
    val Info = Color.parseColor("#94C6FF")
    val Warning = Color.parseColor("#FFC68B")
    val Error = Warning                               // Errores: ámbar + icono ⚠ (no solo color)
    val HeroStart = Color.parseColor("#3A1D21")       // Degradado de tarjeta destacada
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.roundedBg(fill: Int, stroke: Int? = null, radiusDp: Int = 22): GradientDrawable =
    GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

fun Context.label(text: String, size: Float = 14f, color: Int = Pace.Text, bold: Boolean = false): TextView =
    TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

fun Context.secondary(text: String): TextView = label(text, 13f, Pace.TextSecondary)

fun Context.heading(text: String): TextView = label(text, 18f, Pace.Text, true).apply { setPadding(0, dp(4), 0, dp(4)) }

fun Context.screenTitle(text: String): TextView = label(text, 27f, Pace.Text, true).apply { setPadding(0, dp(8), 0, dp(12)) }

fun Context.card(highlight: Boolean = false): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(16), dp(16), dp(16), dp(16))
    background = if (highlight) {
        // PaceHeroCard: superficie con degradado
        GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Pace.HeroStart, Pace.Card)).apply {
            cornerRadius = dp(22).toFloat()
            setStroke(dp(1), Pace.Border)
        }
    } else roundedBg(Pace.Card, Pace.Border, 22)
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = dp(12)
    }
}

fun Context.primaryButton(text: String, onClick: () -> Unit): Button = Button(this).apply {
    this.text = text
    isAllCaps = false
    setTextColor(Pace.Bg)
    setTypeface(typeface, Typeface.BOLD)
    background = roundedBg(Pace.Primary, null, 16)
    minHeight = dp(48)
    minimumHeight = dp(48)
    stateListAnimator = null
    setOnClickListener { onClick() }
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        topMargin = dp(6)
    }
}

fun Context.secondaryButton(text: String, onClick: () -> Unit): Button = Button(this).apply {
    this.text = text
    isAllCaps = false
    setTextColor(Pace.Text)
    background = roundedBg(Pace.SurfaceVariant, Pace.Border, 16)
    minHeight = dp(48)
    minimumHeight = dp(48)
    stateListAnimator = null
    setOnClickListener { onClick() }
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        topMargin = dp(6)
    }
}

fun Context.input(hint: String, inputType: Int = InputType.TYPE_CLASS_TEXT): EditText = EditText(this).apply {
    this.hint = hint
    this.inputType = inputType
    setTextColor(Pace.Text)
    setHintTextColor(Pace.TextSecondary)
    textSize = 15f
    background = roundedBg(Pace.SurfaceVariant, Pace.Border, 13)
    setPadding(dp(14), dp(12), dp(14), dp(12))
    minHeight = dp(48)
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        topMargin = dp(6)
    }
}

fun Context.spinner(items: List<String>): Spinner = Spinner(this).apply {
    adapter = object : ArrayAdapter<String>(context, android.R.layout.simple_spinner_item, items) {
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
            (super.getView(position, convertView, parent) as TextView).apply { setTextColor(Pace.Text); setPadding(dp(8), dp(12), dp(8), dp(12)) }

        override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View =
            (super.getDropDownView(position, convertView, parent) as TextView).apply {
                setTextColor(Pace.Text); setBackgroundColor(Pace.Card); setPadding(dp(16), dp(14), dp(16), dp(14))
            }
    }.also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
    background = roundedBg(Pace.SurfaceVariant, Pace.Border, 13)
    minimumHeight = dp(48)
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        topMargin = dp(6)
    }
}

fun Context.vstack(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

fun Context.hstack(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
}

/** Botón pequeño para filas (peso 1). */
fun Context.smallButton(text: String, primary: Boolean = false, onClick: () -> Unit): Button =
    (if (primary) primaryButton(text, onClick) else secondaryButton(text, onClick)).apply {
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            topMargin = dp(6); marginStart = dp(3); marginEnd = dp(3)
        }
    }

fun Context.page(): Pair<ScrollView, LinearLayout> {
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(8), dp(20), dp(24))
    }
    val scroll = ScrollView(this).apply {
        setBackgroundColor(Pace.Bg)
        isFillViewport = true
        addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }
    return Pair(scroll, content)
}

fun LinearLayout.gap(heightDp: Int) {
    addView(View(context), LinearLayout.LayoutParams(1, context.dp(heightDp)))
}

fun TextView.showError(msg: String?) {
    text = if (msg.isNullOrBlank()) "" else "⚠ $msg"
    setTextColor(Pace.Error)
    visibility = if (msg.isNullOrBlank()) View.GONE else View.VISIBLE
}
