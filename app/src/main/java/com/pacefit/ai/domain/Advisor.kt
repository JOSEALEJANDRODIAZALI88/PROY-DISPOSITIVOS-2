package com.pacefit.ai.domain

/**
 * PF-012 · Asesor de IA. Lógica pura y probable en la JVM. Principios:
 *  - El contexto enviado al modelo son como máximo [AdvisorContext.MAX_SUMMARIES] resúmenes diarios con
 *    números agregados; el tipo [DaySummary] NO tiene campos de identidad ni de ubicación, por construcción.
 *  - Sin diagnósticos ni dosis. Síntomas graves => recomendación de atención inmediata, SIN depender de IA.
 *  - Si la IA falla (límite, caída, respuesta inválida/insegura, sin internet) la respuesta de respaldo es
 *    explícita: se dice que no es IA y por qué.
 * La misma política vive en el servidor (supabase/functions/_shared/ai_tasks.ts) y se comprueba en ambos lados.
 */
data class DaySummary(
    val day: String, // yyyy-MM-dd, sin hora
    val distanceMeters: Double,
    val durationMinutes: Double,
    val ascentMeters: Double,
    val kcalEstimate: Double?,
    val waterMl: Double?,
)

object AdvisorContext {
    const val MAX_SUMMARIES = 7
    const val MAX_QUESTION = 500
    private val dayPattern = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    private fun clean(value: Double, max: Double): Double =
        if (value.isFinite()) value.coerceIn(0.0, max) else 0.0

    /** Un resumen por día (las sesiones del mismo día se suman), los 7 días más recientes, en orden cronológico. */
    fun build(raw: List<DaySummary>): List<DaySummary> =
        raw.filter { dayPattern.matches(it.day) }
            .groupBy { it.day }
            .map { (day, items) ->
                DaySummary(
                    day = day,
                    distanceMeters = clean(items.sumOf { clean(it.distanceMeters, 100_000.0) }, 100_000.0),
                    durationMinutes = clean(items.sumOf { clean(it.durationMinutes, 1_440.0) }, 1_440.0),
                    ascentMeters = clean(items.sumOf { clean(it.ascentMeters, 10_000.0) }, 10_000.0),
                    kcalEstimate = items.mapNotNull { it.kcalEstimate }.takeIf { it.isNotEmpty() }
                        ?.let { values -> clean(values.sumOf { clean(it, 20_000.0) }, 20_000.0) },
                    waterMl = items.mapNotNull { it.waterMl }.takeIf { it.isNotEmpty() }
                        ?.let { values -> clean(values.sumOf { clean(it, 20_000.0) }, 20_000.0) },
                )
            }
            .sortedByDescending { it.day }
            .take(MAX_SUMMARIES)
            .sortedBy { it.day }
}

enum class AdviceSource(val label: String) {
    AI("Asesor IA"),
    RULES("Regla de seguridad (sin IA)"),
    FALLBACK("Respaldo automático (sin IA)"),
}

enum class FallbackReason(val label: String) {
    LIMIT("se alcanzó el límite de 40 consultas por hora"),
    SERVER_DOWN("el servicio de IA no está disponible"),
    INVALID_RESPONSE("la respuesta de la IA no fue válida o no era segura"),
    OFFLINE("no hay conexión a internet"),
    NOT_CONFIGURED("el servidor de IA no está configurado"),
    NO_SESSION("no hay una sesión iniciada"),
}

class AdvisorRemoteException(val reason: FallbackReason) : Exception(reason.label)

data class AdvisorReply(
    val text: String,
    val urgent: Boolean,
    val source: AdviceSource,
    val reason: FallbackReason? = null,
)

object AdvisorSafety {
    const val URGENT_TEXT = "Lo que describes puede ser una urgencia. Deja de hacer ejercicio ahora, " +
        "busca atención médica inmediata o llama a tu número local de emergencias; si estás en altura, " +
        "desciende si puedes hacerlo con seguridad y no te quedes solo. Esta app no diagnostica ni sustituye " +
        "a un profesional de la salud."

    // Subcadenas normalizadas (minúsculas, sin tildes ni signos). Es deliberadamente conservador: ante la
    // duda recomienda atención; no distingue negaciones ("no tengo dolor de pecho" también avisa).
    private val redFlags = listOf(
        "dolor de pecho", "dolor en el pecho", "dolor en pecho", "opresion en el pecho", "opresion en pecho",
        "presion en el pecho", "falta de aire", "falta el aire", "falta aire", "me falta aliento", "sin aliento",
        "falta de aliento", "no puedo respirar", "no respiro", "me cuesta respirar", "me ahogo",
        "dificultad para respirar", "ahogo", "desmayo", "desmaye", "me desmayo", "perdi el conocimiento",
        "perdida de conocimiento", "confusion", "confundido", "desorientado", "convulsion", "convulsiones",
        "vomito con sangre", "vomite con sangre", "vomito sangre", "vomitando sangre", "vomitar sangre",
        "orino sangre", "escupo sangre", "tosiendo sangre", "tos con sangre", "sangrado abundante", "sangre en la orina", "sangre en las heces", "labios azules",
        "dolor de cabeza intenso", "dolor de cabeza muy fuerte", "paralisis", "no puedo mover", "cara caida",
        "dificultad para hablar", "palpitaciones fuertes", "corazon acelerado en reposo", "dolor en el brazo izquierdo",
        "quiero morir", "quiero morirme", "suicid", "hacerme dano", "quitarme la vida",
    )

    private val medicationWords = listOf(
        "paracetamol", "acetaminofen", "ibuprofeno", "aspirina", "acido acetilsalicilico", "naproxeno",
        "diclofenaco", "acetazolamida", "diamox", "dexametasona", "nifedipino", "sildenafil", "amoxicilina",
        "antibiotico", "insulina", "morfina", "tramadol", "codeina", "medicamento", "farmaco", "pastilla",
        "comprimido", "capsula", "inyeccion", "jarabe",
    )
    private val dosePatterns = listOf(
        Regex("\\bdosis (?:de|diaria|maxima|recomendada|unica)\\b"),
        Regex("\\b\\d+(?: \\d+)? ?(?:mg|mcg|ug|ui|comprimidos?|pastillas?|tabletas?|capsulas?|gotas|ampollas?)\\b"),
    )
    private val diagnosisPatterns = listOf(
        Regex("\\b(?:tienes|padeces|sufres de|presentas|tiene|padece) (?:un |una |el |la )?" +
            "(?:mal de altura|soroche|mal agudo de montana|infarto|arritmia|hipertension|hipotension|diabetes|anemia|asma|" +
            "edema|embolia|neumonia|depresion|ansiedad|insuficiencia|cardiopatia|lesion)\\b"),
        Regex("\\btu diagnostico\\b"), Regex("\\bdiagnostico(?: de | es )"), Regex("\\bhas sido diagnosticad"),
    )

    fun normalize(text: String): String = FoodSearch.normalize(text)

    /** true si el texto describe síntomas que exigen recomendar atención inmediata. */
    fun isUrgent(text: String): Boolean {
        val normal = " " + normalize(text) + " "
        return redFlags.any { normal.contains(it) }
    }

    /** true si una respuesta generada incluye dosis, medicamentos o afirma un diagnóstico. */
    fun isUnsafeAnswer(text: String): Boolean {
        val normal = normalize(text)
        if (medicationWords.any { Regex("\\b$it").containsMatchIn(normal) }) return true
        if (dosePatterns.any { it.containsMatchIn(normal) }) return true
        return diagnosisPatterns.any { it.containsMatchIn(normal) }
    }

    /** Pregunta aceptable para enviar al modelo: sin coordenadas exactas ni datos de contacto. */
    fun questionProblem(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return "Escribe una pregunta."
        if (trimmed.length > AdvisorContext.MAX_QUESTION) return "Máximo ${AdvisorContext.MAX_QUESTION} caracteres."
        if (Regex("-?\\d{1,3}[.,]\\d{3,}\\s*[,;]\\s*-?\\d{1,3}[.,]\\d{3,}").containsMatchIn(trimmed))
            return "No incluyas coordenadas exactas."
        if (Regex("[\\w.+-]+@[\\w-]+\\.[\\w.-]+").containsMatchIn(trimmed)) return "No incluyas correos."
        if (Regex("(?:\\+?\\d[\\s-]?){8,}").containsMatchIn(trimmed)) return "No incluyas teléfonos."
        return null
    }
}

/** Respuesta determinista sin IA a partir de los resúmenes locales. Nunca diagnostica ni da dosis. */
object OfflineAdvisor {
    fun reply(question: String, summaries: List<DaySummary>, reason: FallbackReason): AdvisorReply {
        if (AdvisorSafety.isUrgent(question)) return urgent()
        val data = AdvisorContext.build(summaries)
        val text = buildString {
            append("Respuesta automática sin IA: ").append(reason.label).append(". ")
            if (data.isEmpty()) {
                append("No hay resúmenes para analizar. Registra actividades o incluye tus últimos 7 días al preguntar.")
            } else {
                val active = data.count { it.distanceMeters > 0 }
                val km = data.sumOf { it.distanceMeters } / 1000.0
                val ascent = data.sumOf { it.ascentMeters }
                append("En ${data.size} día(s) con registro: $active con actividad, ")
                append("%.1f km a pie".format(java.util.Locale.forLanguageTag("es"), km))
                if (ascent > 0) append(" y %.0f m de subida".format(java.util.Locale.forLanguageTag("es"), ascent))
                append(". ")
                val kcal = data.mapNotNull { it.kcalEstimate }.sum()
                if (data.any { it.kcalEstimate != null }) {
                    append("Energía estimada (no medida): ≈ %.0f kcal. ".format(java.util.Locale.forLanguageTag("es"), kcal))
                }
                append(if (active <= 2) "Hubo poca actividad; aumenta la carga de forma gradual. "
                else "Mantén una progresión gradual y descansa entre sesiones intensas. ")
            }
            append("Bebe líquido con regularidad y escucha tu cuerpo. No puedo diagnosticar ni indicar medicamentos.")
        }
        return AdvisorReply(text, urgent = false, source = AdviceSource.FALLBACK, reason = reason)
    }

    fun urgent() = AdvisorReply(AdvisorSafety.URGENT_TEXT, urgent = true, source = AdviceSource.RULES)
}

/** Orquesta una consulta: reglas de seguridad primero, IA después y respaldo explícito si algo falla. */
class AdvisorService(private val remote: suspend (String, List<DaySummary>) -> String) {
    suspend fun reply(question: String, summaries: List<DaySummary>): AdvisorReply {
        val text = question.trim()
        require(AdvisorSafety.questionProblem(text) == null) { AdvisorSafety.questionProblem(text)!! }
        // Los síntomas graves nunca esperan a Internet ni a una respuesta de IA.
        if (AdvisorSafety.isUrgent(text)) return OfflineAdvisor.urgent()
        val context = AdvisorContext.build(summaries)
        val answer = try {
            remote(text, context)
        } catch (error: AdvisorRemoteException) {
            return OfflineAdvisor.reply(text, context, error.reason)
        }
        val clean = answer.trim()
        if (clean.isEmpty() || clean.length > 1500 || AdvisorSafety.isUnsafeAnswer(clean))
            return OfflineAdvisor.reply(text, context, FallbackReason.INVALID_RESPONSE)
        return AdvisorReply(clean, urgent = false, source = AdviceSource.AI)
    }
}
