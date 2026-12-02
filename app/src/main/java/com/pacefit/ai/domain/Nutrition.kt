package com.pacefit.ai.domain

import java.text.Normalizer
import kotlin.math.roundToLong

/**
 * PF-008 · Alimentos y comidas. Lógica pura (sin Android) para poder probarla en la JVM.
 *
 * Todos los valores nutricionales del catálogo salen de USDA FoodData Central (SR Legacy), ver
 * [FoodCatalogData] y docs/ALIMENTOS_FUENTES.md. Los nutrientes de una comida se CALCULAN a partir
 * de los gramos que la persona confirma; nunca se estiman con IA ni se escriben a mano.
 */
data class PortionSeed(val label: String, val grams: Double, val usdaModifier: String)

data class FoodSeed(
    val fdcId: Int,
    val nameEs: String,
    val nameEn: String,
    val category: String,
    val isDrink: Boolean,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val fiber: Double?,
    val sugars: Double?,
    val sodiumMg: Double?,
    val portions: List<PortionSeed>,
) {
    val id: String get() = idFor(fdcId)

    companion object {
        fun idFor(fdcId: Int) = "usda-$fdcId"
    }
}

enum class MealType(val label: String) {
    BREAKFAST("Desayuno"), LUNCH("Almuerzo"), SNACK("Merienda"), DINNER("Cena");

    companion object {
        fun parse(name: String?): MealType = entries.firstOrNull { it.name == name } ?: SNACK
    }
}

/** Nutrientes por 100 g de un alimento (los tres últimos pueden faltar en la fuente). */
data class NutrientsPer100(
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val fiber: Double? = null,
    val sugars: Double? = null,
    val sodiumMg: Double? = null,
)

/** Nutrientes de una cantidad concreta. Los opcionales son null si la fuente no los publica. */
data class Nutrients(
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val fiber: Double? = null,
    val sugars: Double? = null,
    val sodiumMg: Double? = null,
)

data class NutrientTotals(
    val entries: Int,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val fiber: Double,
    val sugars: Double,
    val sodiumMg: Double,
    /** true si alguna entrada no tenía fibra/azúcares/sodio: esos totales son un mínimo, no el total real. */
    val optionalIncomplete: Boolean,
)

object NutritionCalculator {
    /** Cota de error de dedo (p. ej. 5 kg de una sola comida), no una recomendación nutricional. */
    const val MAX_GRAMS = 5000.0
    const val MIN_GRAMS = 0.1

    /** Acepta coma decimal española. Devuelve null si no es un número finito positivo y razonable. */
    fun parseGrams(text: String): Double? =
        text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it in MIN_GRAMS..MAX_GRAMS }

    /** Cantidades confirmadas como "n porciones × gramos de porción". */
    fun gramsForPortions(count: Double, portionGrams: Double): Double? {
        if (!count.isFinite() || !portionGrams.isFinite() || count <= 0.0 || portionGrams <= 0.0) return null
        return (count * portionGrams).takeIf { it in MIN_GRAMS..MAX_GRAMS }
    }

    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    fun scale(per100: NutrientsPer100, grams: Double): Nutrients {
        require(grams.isFinite() && grams > 0.0) { "Los gramos deben ser positivos." }
        val factor = grams / 100.0
        fun part(value: Double?) = value?.let { round2(it * factor) }
        return Nutrients(
            kcal = round2(per100.kcal * factor),
            protein = round2(per100.protein * factor),
            fat = round2(per100.fat * factor),
            carbs = round2(per100.carbs * factor),
            fiber = part(per100.fiber),
            sugars = part(per100.sugars),
            sodiumMg = part(per100.sodiumMg),
        )
    }

    fun total(items: List<Nutrients>): NutrientTotals = NutrientTotals(
        entries = items.size,
        kcal = round2(items.sumOf { it.kcal }),
        protein = round2(items.sumOf { it.protein }),
        fat = round2(items.sumOf { it.fat }),
        carbs = round2(items.sumOf { it.carbs }),
        fiber = round2(items.sumOf { it.fiber ?: 0.0 }),
        sugars = round2(items.sumOf { it.sugars ?: 0.0 }),
        sodiumMg = round2(items.sumOf { it.sodiumMg ?: 0.0 }),
        optionalIncomplete = items.any { it.fiber == null || it.sugars == null || it.sodiumMg == null },
    )

    /** Energía que implican los macros con factores de Atwater generales (4/4/9). Solo para comprobar datos. */
    fun atwaterKcal(protein: Double, fat: Double, carbs: Double): Double = 4 * protein + 9 * fat + 4 * carbs
}

object FoodSearch {
    fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^a-z0-9% ]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /**
     * Búsqueda local, sin internet: ignora mayúsculas y tildes y exige todas las palabras escritas.
     * Orden: nombre que empieza como la consulta, luego palabra que empieza, luego el resto.
     * Consulta vacía devuelve todo en orden alfabético.
     */
    fun <T> search(items: List<T>, query: String, name: (T) -> String, extra: (T) -> String = { "" }): List<T> {
        val tokens = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return items.sortedBy { normalize(name(it)) }
        return items.mapNotNull { item ->
            val primary = normalize(name(item))
            val haystack = primary + " " + normalize(extra(item))
            if (tokens.any { it !in haystack }) return@mapNotNull null
            val words = primary.split(' ')
            val rank = when {
                primary.startsWith(tokens.first()) -> 0
                tokens.all { token -> words.any { it.startsWith(token) } } -> 1
                else -> 2
            }
            Triple(item, rank, primary)
        }.sortedWith(compareBy({ it.second }, { it.third.length }, { it.third })).map { it.first }
    }
}
