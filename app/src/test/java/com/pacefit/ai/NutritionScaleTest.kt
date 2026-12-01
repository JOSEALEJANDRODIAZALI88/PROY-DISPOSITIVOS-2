package com.pacefit.ai

import com.pacefit.ai.domain.model.FoodItem
import com.pacefit.ai.domain.model.scaleTo
import org.junit.Assert.*
import org.junit.Test

/**
 * PF-008 / PF-020 — Pruebas de escalado de porciones nutricionales.
 */
class NutritionScaleTest {

    private val sample = FoodItem(
        id = "test_arroz",
        name = "Arroz cocido",
        category = "Cereales",
        portionSizeGrams = 100.0,
        caloriesKcal = 130.0,
        proteinG = 2.7,
        carbsG = 28.0,
        fatG = 0.3,
        source = "test",
        referenceVersion = "test"
    )

    @Test
    fun double_portion_doubles_nutrients() {
        val n = sample.scaleTo(200.0)
        assertEquals(260.0, n.caloriesKcal!!, 0.01)
        assertEquals(5.4, n.proteinG!!, 0.01)
        assertEquals(56.0, n.carbsG!!, 0.01)
        assertEquals(0.6, n.fatG!!, 0.01)
    }

    @Test
    fun half_portion_halves_nutrients() {
        val n = sample.scaleTo(50.0)
        assertEquals(65.0, n.caloriesKcal!!, 0.01)
    }

    @Test
    fun zero_grams_zero_nutrients() {
        val n = sample.scaleTo(0.0)
        assertEquals(0.0, n.caloriesKcal!!, 0.01)
    }

    @Test
    fun null_nutrient_stays_null() {
        val incomplete = sample.copy(caloriesKcal = null, proteinG = null)
        val n = incomplete.scaleTo(150.0)
        assertNull(n.caloriesKcal)
        assertNull(n.proteinG)
        assertNotNull(n.carbsG)
    }

    @Test
    fun catalog_has_minimum_size() {
        val count = com.pacefit.ai.data.local.FoodCatalog.items.size
        assertTrue("Catalog should have 50–100 items, has $count", count in 50..120)
    }

    @Test
    fun catalog_items_have_source() {
        com.pacefit.ai.data.local.FoodCatalog.items.forEach { item ->
            assertTrue("${item.name} must have source", item.source.isNotBlank())
            assertTrue("${item.name} portion > 0", item.portionSizeGrams > 0)
        }
    }
}
