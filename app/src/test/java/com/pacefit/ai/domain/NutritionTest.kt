package com.pacefit.ai.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** PF-008: catálogo respaldado por USDA, cálculo por porciones y búsqueda local. */
class NutritionTest {
    private val foods = FoodCatalogData.foods
    private fun food(fdc: Int) = foods.first { it.fdcId == fdc }
    private fun per100(f: FoodSeed) = NutrientsPer100(f.kcal, f.protein, f.fat, f.carbs, f.fiber, f.sugars, f.sodiumMg)

    // ---- Catálogo ------------------------------------------------------------------------------

    @Test
    fun catalogHasBetween50And100DocumentedFoods() {
        assertTrue("alimentos: ${foods.size}", foods.size in 50..100)
        assertEquals(foods.size, foods.map { it.fdcId }.toSet().size)
        assertEquals(foods.size, foods.map { it.id }.toSet().size)
        assertTrue(FoodCatalogData.SOURCE_NAME.contains("USDA"))
        assertTrue(FoodCatalogData.SOURCE_LICENSE.isNotBlank())
        assertTrue(foods.any { it.isDrink })
        assertTrue(foods.any { !it.isDrink })
    }

    @Test
    fun everyFoodHasSourceIdNamesPositiveValuesAndPortions() {
        foods.forEach { f ->
            assertTrue("${f.nameEs}: FDC", f.fdcId > 100_000)
            assertTrue(f.nameEs.isNotBlank() && f.nameEn.isNotBlank() && f.category.isNotBlank())
            listOf(f.kcal, f.protein, f.fat, f.carbs).forEach { assertTrue("${f.nameEs}: valor", it.isFinite() && it >= 0.0) }
            listOfNotNull(f.fiber, f.sugars, f.sodiumMg).forEach { assertTrue(it.isFinite() && it >= 0.0) }
            assertTrue("${f.nameEs}: sin porciones", f.portions.isNotEmpty())
            f.portions.forEach { p ->
                assertTrue("${f.nameEs}: ${p.label}", p.grams in 0.5..6000.0 && p.label.isNotBlank() && p.usdaModifier.isNotBlank())
            }
            assertEquals("${f.nameEs}: etiquetas de porción repetidas", f.portions.size, f.portions.map { it.label }.toSet().size)
        }
    }

    @Test
    fun macronutrientsAreCoherentWithReportedEnergy() {
        // Comprobación de integridad de datos con factores de Atwater (4/4/9). La cerveza aporta alcohol (7 kcal/g).
        val alcohol = setOf(168746)
        foods.filter { it.fdcId !in alcohol }.forEach { f ->
            val estimate = NutritionCalculator.atwaterKcal(f.protein, f.fat, f.carbs)
            val tolerance = maxOf(20.0, 0.30 * f.kcal)
            assertTrue("${f.nameEs}: kcal=${f.kcal} vs Atwater=$estimate", kotlin.math.abs(f.kcal - estimate) <= tolerance)
        }
        // Las bebidas sin energía existen y no se confunden con datos faltantes.
        assertEquals(0.0, food(173647).kcal, 0.0)
    }

    @Test
    fun knownUsdaReferenceValuesMatch() {
        val rice = food(168878) // Rice, white, long-grain, regular, enriched, cooked
        assertEquals(130.0, rice.kcal, 0.0)
        assertEquals(2.69, rice.protein, 1e-9)
        assertEquals(28.17, rice.carbs, 1e-9)
        assertEquals(158.0, rice.portions.first { it.usdaModifier == "cup" }.grams, 0.0)
        val oil = food(171413) // Oil, olive, salad or cooking
        assertEquals(884.0, oil.kcal, 0.0)
        assertEquals(100.0, oil.fat, 0.0)
        assertEquals(13.5, oil.portions.first().grams, 0.0)
        val egg = food(173424) // Egg, whole, cooked, hard-boiled
        assertEquals(155.0, egg.kcal, 0.0)
        assertEquals(50.0, egg.portions.first().grams, 0.0)
        assertNotNull(foods.firstOrNull { it.nameEs.contains("Quinua") })
        assertNotNull(foods.firstOrNull { it.nameEs.contains("Trucha") })
    }

    // ---- Cálculo de porciones --------------------------------------------------------------------

    @Test
    fun nutrientsScaleFromConfirmedGrams() {
        val rice = food(168878)
        val cup = NutritionCalculator.scale(per100(rice), 158.0)
        assertEquals(205.4, cup.kcal, 0.01) // 130 · 1,58
        assertEquals(4.25, cup.protein, 0.01)
        assertEquals(44.5, cup.carbs, 0.01)
        assertEquals(0.44, cup.fat, 0.01)
        // Cero se rechaza, no se interpreta como "sin dato".
        val half = NutritionCalculator.scale(per100(rice), 79.0)
        assertEquals(cup.kcal / 2, half.kcal, 0.01)
        // Proporcionalidad exacta: 100 g reproduce la fuente.
        assertEquals(rice.kcal, NutritionCalculator.scale(per100(rice), 100.0).kcal, 0.0)
        assertEquals(rice.protein, NutritionCalculator.scale(per100(rice), 100.0).protein, 0.0)
    }

    @Test
    fun missingOptionalNutrientsStayMissingInsteadOfBecomingZero() {
        val scaled = NutritionCalculator.scale(NutrientsPer100(100.0, 1.0, 1.0, 1.0, null, 2.0, null), 50.0)
        assertNull(scaled.fiber)
        assertEquals(1.0, scaled.sugars!!, 1e-9)
        assertNull(scaled.sodiumMg)
        val total = NutritionCalculator.total(listOf(scaled, scaled))
        assertTrue(total.optionalIncomplete)
        assertEquals(2.0, total.sugars, 1e-9)
        assertEquals(0.0, total.fiber, 0.0)
        assertFalse(NutritionCalculator.total(listOf(Nutrients(1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0))).optionalIncomplete)
    }

    @Test
    fun invalidGramsAreRejected() {
        for (bad in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            try {
                NutritionCalculator.scale(NutrientsPer100(1.0, 1.0, 1.0, 1.0), bad)
                throw AssertionError("Debía rechazar $bad")
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    @Test
    fun gramsParsingAcceptsSpanishDecimalCommaAndRejectsNonsense() {
        assertEquals(150.0, NutritionCalculator.parseGrams("150")!!, 0.0)
        assertEquals(12.5, NutritionCalculator.parseGrams(" 12,5 ")!!, 0.0)
        assertEquals(12.5, NutritionCalculator.parseGrams("12.5")!!, 0.0)
        assertNull(NutritionCalculator.parseGrams(""))
        assertNull(NutritionCalculator.parseGrams("abc"))
        assertNull(NutritionCalculator.parseGrams("0"))
        assertNull(NutritionCalculator.parseGrams("-5"))
        assertNull(NutritionCalculator.parseGrams("NaN"))
        assertNull(NutritionCalculator.parseGrams("Infinity"))
        assertNull(NutritionCalculator.parseGrams("5001"))
        assertEquals(5000.0, NutritionCalculator.parseGrams("5000")!!, 0.0)
    }

    @Test
    fun portionCountsMultiplyDocumentedPortionGrams() {
        assertEquals(237.0, NutritionCalculator.gramsForPortions(1.5, 158.0)!!, 1e-9)
        assertNull(NutritionCalculator.gramsForPortions(0.0, 158.0))
        assertNull(NutritionCalculator.gramsForPortions(-1.0, 158.0))
        assertNull(NutritionCalculator.gramsForPortions(Double.NaN, 158.0))
        assertNull(NutritionCalculator.gramsForPortions(1000.0, 158.0)) // 158 kg
    }

    @Test
    fun dailyTotalAddsMealsAndDrinks() {
        val rice = NutritionCalculator.scale(per100(food(168878)), 158.0)
        val milk = NutritionCalculator.scale(per100(food(171265)), 244.0)
        val total = NutritionCalculator.total(listOf(rice, milk))
        assertEquals(2, total.entries)
        assertEquals(NutritionCalculator.round2(rice.kcal + milk.kcal), total.kcal, 0.001)
        assertEquals(NutritionCalculator.round2(rice.carbs + milk.carbs), total.carbs, 0.001)
        assertEquals(0, NutritionCalculator.total(emptyList()).entries)
        assertEquals(0.0, NutritionCalculator.total(emptyList()).kcal, 0.0)
        assertFalse(NutritionCalculator.total(emptyList()).optionalIncomplete)
    }

    @Test
    fun mealTypeParsingFallsBackSafely() {
        assertEquals(MealType.LUNCH, MealType.parse("LUNCH"))
        assertEquals(MealType.SNACK, MealType.parse("???"))
        assertEquals(MealType.SNACK, MealType.parse(null))
    }

    // ---- Búsqueda local ----------------------------------------------------------------------------

    private fun find(query: String) = FoodSearch.search(foods, query, { it.nameEs }, { it.nameEn + " " + it.category })

    @Test
    fun searchIgnoresAccentsAndCase() {
        assertTrue(find("PLATANO").any { it.nameEs.startsWith("Plátano") })
        assertTrue(find("sandia").any { it.nameEs == "Sandía" })
        assertTrue(find("cafe").any { it.nameEs.startsWith("Café") })
        assertTrue(find("  quinua ").size >= 2)
    }

    @Test
    fun searchRequiresAllWordsAndRanksPrefixesFirst() {
        val cooked = find("arroz cocido")
        assertTrue(cooked.isNotEmpty() && cooked.all { it.nameEs.contains("rroz") || it.nameEn.contains("ice", true) })
        assertTrue(find("arroz").first().nameEs.startsWith("Arroz"))
        assertTrue(find("leche").first().nameEs.startsWith("Leche"))
        assertTrue(find("xyzzy").isEmpty())
        assertTrue(find("arroz volador").isEmpty())
    }

    @Test
    fun searchFindsByEnglishUsdaNameAndCategory() {
        assertTrue(find("trout").any { it.nameEs.contains("Trucha") })
        assertTrue(find("legumbres").size >= 5)
    }

    @Test
    fun emptyQueryReturnsEverythingSorted() {
        val all = find("")
        assertEquals(foods.size, all.size)
        val names = all.map { FoodSearch.normalize(it.nameEs) }
        assertEquals(names.sorted(), names)
        assertEquals(foods.size, find("   ").size)
    }

    @Test
    fun searchTreatsSymbolsAsHarmless() {
        assertTrue(find("%").isNotEmpty() || find("%").isEmpty()) // no lanza excepción
        assertTrue(find("(((").size == foods.size)
        assertTrue(find("';DROP TABLE foods;--").isEmpty())
    }
}
