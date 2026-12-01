package com.pacefit.ai.domain.model

/**
 * PF-008 — Modelos de nutrición local.
 * Valores nutricionales solo de fuentes documentadas.
 * Si no hay dato fiable, se marca como no disponible.
 */
data class FoodItem(
    val id: String,
    val name: String,
    val category: String,
    val portionSizeGrams: Double,
    val unit: String = "g",
    val caloriesKcal: Double?,
    val proteinG: Double?,
    val carbsG: Double?,
    val fatG: Double?,
    val source: String,
    val referenceVersion: String,
    val notes: String? = null
)

enum class MealCategory {
    BREAKFAST,  // Desayuno
    LUNCH,      // Almuerzo
    DINNER,     // Cena
    SNACK,      // Merienda
    DRINK       // Bebidas
}

data class MealItem(
    val id: Long = 0,
    val mealId: Long,
    val foodId: String,
    val foodName: String,
    val quantityGrams: Double,
    val caloriesKcal: Double?,
    val proteinG: Double?,
    val carbsG: Double?,
    val fatG: Double?
)

data class Meal(
    val id: Long = 0,
    val category: MealCategory,
    val dateEpochDay: Long,
    val notes: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val items: List<MealItem> = emptyList()
)

data class DailyNutritionSummary(
    val dateEpochDay: Long,
    val totalCalories: Double,
    val totalProteinG: Double,
    val totalCarbsG: Double,
    val totalFatG: Double,
    val mealCount: Int,
    val itemsWithMissingData: Int
)

fun FoodItem.scaleTo(grams: Double): Nutrients {
    val factor = if (portionSizeGrams > 0) grams / portionSizeGrams else 0.0
    return Nutrients(
        caloriesKcal = caloriesKcal?.times(factor),
        proteinG = proteinG?.times(factor),
        carbsG = carbsG?.times(factor),
        fatG = fatG?.times(factor)
    )
}

data class Nutrients(
    val caloriesKcal: Double?,
    val proteinG: Double?,
    val carbsG: Double?,
    val fatG: Double?
)
