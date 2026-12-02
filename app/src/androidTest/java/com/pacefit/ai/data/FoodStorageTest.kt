package com.pacefit.ai.data

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pacefit.ai.domain.FoodCatalogData
import com.pacefit.ai.domain.FoodSearch
import com.pacefit.ai.domain.MealType
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** PF-008: catálogo local, registro/corrección/borrado de comidas y persistencia sin internet. */
@RunWith(AndroidJUnit4::class)
class FoodStorageTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "food-test-${UUID.randomUUID()}.db"
    private val root = File(context.filesDir, "food-test-${UUID.randomUUID()}")
    private lateinit var database: HealthDatabase
    private lateinit var local: LocalRepository
    private lateinit var foods: FoodRepository

    @get:Rule
    val migration = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(), HealthDatabase::class.java, emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private fun open() {
        database = Room.databaseBuilder(context, HealthDatabase::class.java, name).build()
        local = LocalRepository(database, PrivatePhotoStore(context, root), context.getDatabasePath(name))
        foods = FoodRepository(database, local)
    }

    @Before fun prepare() = open()

    @After fun clean() {
        database.close()
        context.deleteDatabase(name)
        root.deleteRecursively()
    }

    private suspend fun catalog() = foods.foods().first()

    @Test fun seedsDocumentedCatalogOnceAndOffline() = runBlocking {
        val first = catalog()
        assertEquals(FoodCatalogData.foods.size, first.size)
        assertTrue(first.size in 50..100)
        assertTrue(first.all { it.portions.isNotEmpty() })
        assertEquals(FoodCatalogData.foods.sumOf { it.portions.size }, first.sumOf { it.portions.size })
        // Segunda siembra no duplica nada.
        assertEquals(first.size, catalog().size)
        assertEquals(FoodCatalogData.foods.sumOf { it.portions.size }, first.sumOf { it.portions.size })
        // Búsqueda local sobre filas de Room.
        val found = FoodSearch.search(first, "platano", { it.food.nameEs }, { it.food.nameEn })
        assertTrue(found.any { it.food.nameEs.startsWith("Plátano") })
    }

    @Test fun logsMealWithNutrientsCalculatedFromConfirmedGrams() = runBlocking {
        val rice = catalog().first { it.food.fdcId == 168878 }
        val cup = rice.portions.first { it.label == "1 taza" }
        val saved = foods.log(rice.food.id, MealType.LUNCH, cup.grams, cup.label, loggedAt = 1_700_000_000_000)
        assertEquals(205.4, saved.kcal, 0.01) // 130 kcal/100 g × 158 g
        assertEquals("Arroz blanco cocido", saved.foodName)
        assertEquals("LUNCH", saved.mealType)
        val day = foods.meals(1_699_999_000_000, 1_700_001_000_000).first()
        assertEquals(listOf(saved.id), day.map { it.id })
        assertTrue(foods.meals(0, 1_000).first().isEmpty())
    }

    @Test fun correctsFoodAndAmountThenDeletesAndPersistsAcrossReopen() = runBlocking {
        val all = catalog()
        val rice = all.first { it.food.fdcId == 168878 }.food
        val quinoa = all.first { it.food.fdcId == 168917 }.food
        val entry = foods.log(rice.id, MealType.LUNCH, 100.0, null, loggedAt = 1_700_000_000_000)
        val corrected = foods.correct(entry.id, quinoa.id, MealType.DINNER, 200.0, "2 × 100 g", 1_700_000_100_000)
        assertEquals(entry.id, corrected.id)
        assertEquals(quinoa.nameEs, corrected.foodName)
        assertEquals(quinoa.kcal100 * 2, corrected.kcal, 0.01)
        database.close()
        open()
        val reopened = foods.meals(0, Long.MAX_VALUE).first()
        assertEquals(1, reopened.size)
        assertEquals(corrected.kcal, reopened.single().kcal, 0.0)
        assertEquals("DINNER", reopened.single().mealType)
        foods.delete(entry.id)
        assertTrue(foods.meals(0, Long.MAX_VALUE).first().isEmpty())
    }

    @Test fun rejectsInvalidQuantitiesUnknownFoodsAndMissingMeals() = runBlocking {
        val rice = catalog().first().food
        for (bad in listOf(0.0, -3.0, Double.NaN, Double.POSITIVE_INFINITY, 5001.0)) {
            assertThrows(IllegalArgumentException::class.java) { runBlocking { foods.log(rice.id, MealType.SNACK, bad, null) } }
        }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { foods.log("usda-0", MealType.SNACK, 10.0, null) } }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { foods.correct("missing", rice.id, MealType.SNACK, 10.0, null, 1L) }
        }
        assertTrue(foods.meals(0, Long.MAX_VALUE).first().isEmpty())
    }

    @Test fun eraseAllRemovesMealsButKeepsPublicCatalog() = runBlocking {
        val rice = catalog().first().food
        foods.log(rice.id, MealType.SNACK, 50.0, null)
        local.eraseAll()
        assertTrue(foods.meals(0, Long.MAX_VALUE).first().isEmpty())
        assertEquals(FoodCatalogData.foods.size, catalog().size)
        assertEquals(0L, local.inspect("meal_entries").count)
    }

    @Test fun migrationFromVersion6AddsEmptyFoodTablesAndKeepsData() {
        database.close()
        migration.createDatabase(name, 6).apply {
            execSQL("INSERT INTO health_profile VALUES (1, 70.5, 175.0, 25, 'UNSPECIFIED', 123)")
            close()
        }
        migration.runMigrationsAndValidate(name, 7, true, HealthDatabase.MIGRATION_6_7).use { db ->
            db.query("SELECT weightKg FROM health_profile WHERE id = 1").use {
                assertTrue(it.moveToFirst())
                assertEquals(70.5, it.getDouble(0), 0.001)
            }
            listOf("food_items", "food_portions", "meal_entries", "advisor_messages").forEach { table ->
                db.query("SELECT * FROM `$table`").use { cursor -> assertFalse("$table debe empezar vacía", cursor.moveToNext()) }
            }
        }
    }
}
