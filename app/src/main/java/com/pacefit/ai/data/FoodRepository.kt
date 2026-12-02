package com.pacefit.ai.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.withTransaction
import com.pacefit.ai.domain.FoodCatalogData
import com.pacefit.ai.domain.MealType
import com.pacefit.ai.domain.NutrientsPer100
import com.pacefit.ai.domain.NutritionCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import java.util.UUID

/** PF-008. Catálogo local de alimentos (USDA SR Legacy), sembrado desde [FoodCatalogData]; sin internet. */
@Entity(tableName = "food_items")
data class FoodItemEntity(
    @PrimaryKey val id: String,
    val fdcId: Int,
    val nameEs: String,
    val nameEn: String,
    val category: String,
    val isDrink: Boolean,
    val kcal100: Double,
    val protein100: Double,
    val fat100: Double,
    val carbs100: Double,
    val fiber100: Double?,
    val sugars100: Double?,
    val sodiumMg100: Double?,
    val catalogVersion: Int,
) {
    fun per100() = NutrientsPer100(kcal100, protein100, fat100, carbs100, fiber100, sugars100, sodiumMg100)
}

@Entity(tableName = "food_portions", primaryKeys = ["foodId", "label"])
data class FoodPortionEntity(
    val foodId: String,
    val label: String,
    val grams: Double,
    val usdaModifier: String,
)

data class FoodWithPortions(
    @Embedded val food: FoodItemEntity,
    @Relation(parentColumn = "id", entityColumn = "foodId") val portions: List<FoodPortionEntity>,
)

/**
 * Comida o bebida registrada. Guarda una copia de los nutrientes calculados al confirmar la cantidad,
 * de modo que el historial no cambia si el catálogo se actualiza. No hay clave foránea al catálogo a propósito.
 */
@Entity(tableName = "meal_entries", indices = [Index("loggedAt")])
data class MealEntryEntity(
    @PrimaryKey val id: String,
    val foodId: String,
    val foodName: String,
    val mealType: String,
    val grams: Double,
    val portionLabel: String?,
    val loggedAt: Long,
    val kcal: Double,
    val proteinG: Double,
    val fatG: Double,
    val carbsG: Double,
    val fiberG: Double?,
    val sugarsG: Double?,
    val sodiumMg: Double?,
    val updatedAt: Long,
)

@Dao
interface FoodDao {
    @Transaction
    @Query("SELECT * FROM food_items ORDER BY nameEs")
    fun observeFoods(): Flow<List<FoodWithPortions>>

    @Query("SELECT COUNT(*) FROM food_items")
    suspend fun foodCount(): Int

    @Query("SELECT MIN(catalogVersion) FROM food_items")
    suspend fun oldestCatalogVersion(): Int?

    @Query("SELECT * FROM food_items WHERE id = :id")
    suspend fun food(id: String): FoodItemEntity?

    @Upsert
    suspend fun upsertFoods(items: List<FoodItemEntity>)

    @Query("DELETE FROM food_portions")
    suspend fun clearPortions()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPortions(items: List<FoodPortionEntity>)

    @Query("DELETE FROM food_items WHERE catalogVersion <> :version")
    suspend fun deleteOtherVersions(version: Int)

    @Query("SELECT * FROM meal_entries WHERE loggedAt >= :start AND loggedAt < :end ORDER BY loggedAt, id")
    fun observeMeals(start: Long, end: Long): Flow<List<MealEntryEntity>>

    @Query("SELECT * FROM meal_entries WHERE id = :id")
    suspend fun meal(id: String): MealEntryEntity?

    @Upsert
    suspend fun saveMeal(meal: MealEntryEntity)

    @Query("DELETE FROM meal_entries WHERE id = :id")
    suspend fun deleteMeal(id: String)

    @Query("DELETE FROM meal_entries")
    suspend fun deleteAllMeals()
}

class FoodRepository(
    private val database: HealthDatabase,
    private val local: LocalRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val idFactory: () -> String = { UUID.randomUUID().toString() },
) {
    private val dao get() = database.foodDao()

    /** Siembra o actualiza el catálogo (solo si falta o cambió la versión) y emite los alimentos locales. */
    fun foods(): Flow<List<FoodWithPortions>> = flow {
        local.access { seedCatalog() }
        emitAll(dao.observeFoods())
    }

    fun meals(startMillis: Long, endMillis: Long): Flow<List<MealEntryEntity>> = dao.observeMeals(startMillis, endMillis)

    internal suspend fun seedCatalog() {
        val seeds = FoodCatalogData.foods
        if (dao.foodCount() == seeds.size && dao.oldestCatalogVersion() == FoodCatalogData.CATALOG_VERSION) return
        database.withTransaction {
            dao.upsertFoods(seeds.map {
                FoodItemEntity(it.id, it.fdcId, it.nameEs, it.nameEn, it.category, it.isDrink, it.kcal, it.protein,
                    it.fat, it.carbs, it.fiber, it.sugars, it.sodiumMg, FoodCatalogData.CATALOG_VERSION)
            })
            dao.deleteOtherVersions(FoodCatalogData.CATALOG_VERSION)
            dao.clearPortions()
            dao.insertPortions(seeds.flatMap { seed ->
                seed.portions.map { FoodPortionEntity(seed.id, it.label, it.grams, it.usdaModifier) }
            })
        }
    }

    /** Registra una comida/bebida con una cantidad en gramos ya confirmada por la persona. */
    suspend fun log(
        foodId: String, mealType: MealType, grams: Double, portionLabel: String?, loggedAt: Long = clock(),
    ): MealEntryEntity = local.access {
        val entry = build(idFactory(), foodId, mealType, grams, portionLabel, loggedAt)
        dao.saveMeal(entry)
        entry
    }

    /** Corrige alimento, cantidad, tipo o fecha de una comida existente; recalcula los nutrientes. */
    suspend fun correct(
        id: String, foodId: String, mealType: MealType, grams: Double, portionLabel: String?, loggedAt: Long,
    ): MealEntryEntity = local.access {
        require(dao.meal(id) != null) { "La comida ya no existe." }
        val entry = build(id, foodId, mealType, grams, portionLabel, loggedAt)
        dao.saveMeal(entry)
        entry
    }

    suspend fun delete(id: String) = local.access { dao.deleteMeal(id) }

    private suspend fun build(
        id: String, foodId: String, mealType: MealType, grams: Double, portionLabel: String?, loggedAt: Long,
    ): MealEntryEntity {
        require(grams.isFinite() && grams in NutritionCalculator.MIN_GRAMS..NutritionCalculator.MAX_GRAMS) {
            "Indica una cantidad entre ${NutritionCalculator.MIN_GRAMS} y ${NutritionCalculator.MAX_GRAMS.toInt()} g."
        }
        require(loggedAt > 0) { "Fecha no válida." }
        val food = requireNotNull(dao.food(foodId)) { "Alimento no encontrado en el catálogo local." }
        val nutrients = NutritionCalculator.scale(food.per100(), grams)
        return MealEntryEntity(
            id = id, foodId = food.id, foodName = food.nameEs, mealType = mealType.name,
            grams = grams, portionLabel = portionLabel?.take(80), loggedAt = loggedAt,
            kcal = nutrients.kcal, proteinG = nutrients.protein, fatG = nutrients.fat, carbsG = nutrients.carbs,
            fiberG = nutrients.fiber, sugarsG = nutrients.sugars, sodiumMg = nutrients.sodiumMg,
            updatedAt = clock(),
        )
    }
}
