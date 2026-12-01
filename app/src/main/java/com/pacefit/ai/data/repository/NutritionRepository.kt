package com.pacefit.ai.data.repository

import com.pacefit.ai.database.*
import com.pacefit.ai.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class NutritionRepository(
    private val foodDao: FoodDao,
    private val mealDao: MealDao,
    private val mealItemDao: MealItemDao
) {
    fun observeFoods(): Flow<List<FoodItem>> = foodDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    fun searchFoods(query: String): Flow<List<FoodItem>> =
        foodDao.search(query).map { list -> list.map { it.toDomain() } }

    suspend fun getFood(id: String): FoodItem? = foodDao.getById(id)?.toDomain()

    fun observeMealEntities(): Flow<List<MealEntity>> = mealDao.observeAll()

    suspend fun itemsForMeal(mealId: Long): List<MealItem> =
        mealItemDao.getByMealId(mealId).map { it.toDomain() }

    suspend fun saveMeal(
        category: MealCategory,
        dateEpochDay: Long,
        notes: String?,
        items: List<Pair<FoodItem, Double>>
    ): Long {
        val mealId = mealDao.insert(
            MealEntity(
                category = category.name,
                dateEpochDay = dateEpochDay,
                notes = notes,
                createdAtMs = System.currentTimeMillis()
            )
        )
        val entities = items.map { (food, grams) ->
            val nutrients = food.scaleTo(grams)
            MealItemEntity(
                mealId = mealId,
                foodId = food.id,
                foodName = food.name,
                quantityGrams = grams,
                caloriesKcal = nutrients.caloriesKcal,
                proteinG = nutrients.proteinG,
                carbsG = nutrients.carbsG,
                fatG = nutrients.fatG
            )
        }
        mealItemDao.insertAll(entities)
        return mealId
    }

    suspend fun deleteMeal(mealId: Long) {
        mealItemDao.deleteByMealId(mealId)
        mealDao.deleteById(mealId)
    }

    companion object {
        fun todayEpochDay(): Long = LocalDate.now().toEpochDay()
    }
}

private fun FoodItemEntity.toDomain() = FoodItem(
    id, name, category, portionSizeGrams, unit,
    caloriesKcal, proteinG, carbsG, fatG, source, referenceVersion, notes
)

private fun MealItemEntity.toDomain() = MealItem(
    id, mealId, foodId, foodName, quantityGrams, caloriesKcal, proteinG, carbsG, fatG
)

fun MealEntity.asDomain(items: List<MealItem>) = Meal(
    id, MealCategory.valueOf(category), dateEpochDay, notes, createdAtMs, items
)
