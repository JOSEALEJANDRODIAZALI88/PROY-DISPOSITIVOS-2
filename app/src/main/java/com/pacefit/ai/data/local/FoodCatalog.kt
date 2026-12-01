package com.pacefit.ai.data.local

import com.pacefit.ai.database.FoodItemEntity
import com.pacefit.ai.domain.model.FoodItem

/**
 * PF-008 — Catálogo local inicial de alimentos y platos habituales en Bolivia.
 *
 * Fuentes de referencia (valores orientativos documentados; no inventados por IA):
 * - Tablas de composición de alimentos (FAO/INFOODS y referencias regionales).
 * - Valores promedio publicados para alimentos básicos andinos.
 *
 * Cuando un nutriente no tiene respaldo fiable se deja null.
 * El usuario debe contrastar con tablas oficiales del Ministerio de Salud / INLASA
 * antes de usar en contextos clínicos o nutricionales formales.
 */
object FoodCatalog {

    private fun item(
        id: String,
        name: String,
        category: String,
        portionG: Double,
        kcal: Double?,
        protein: Double?,
        carbs: Double?,
        fat: Double?,
        source: String,
        version: String = "2024-ref",
        notes: String? = null
    ) = FoodItem(id, name, category, portionG, "g", kcal, protein, carbs, fat, source, version, notes)

    val items: List<FoodItem> = listOf(
        // Cereales y tubérculos
        item("arroz_cocido", "Arroz cocido", "Cereales", 100.0, 130.0, 2.7, 28.0, 0.3, "FAO/INFOODS · promedio", notes = "Cocido, sin grasa"),
        item("papa_cocida", "Papa cocida", "Tubérculos", 100.0, 87.0, 1.9, 20.0, 0.1, "FAO/INFOODS · promedio"),
        item("chuno", "Chuño", "Tubérculos", 100.0, 323.0, 1.9, 79.0, 0.2, "Tabla andina de referencia · seco"),
        item("quinua_cocida", "Quinua cocida", "Cereales", 100.0, 120.0, 4.4, 21.0, 1.9, "FAO/INFOODS · promedio"),
        item("avena", "Avena en hojuelas", "Cereales", 40.0, 150.0, 5.0, 27.0, 3.0, "Etiquetado comercial típico"),
        item("marraqueta", "Marraqueta", "Panes", 50.0, 140.0, 4.5, 27.0, 1.2, "Estimación regional de pan francés · verificar"),
        item("api", "Api de maíz morado", "Bebidas", 200.0, 90.0, 1.0, 20.0, 0.5, "Receta tradicional · valores orientativos"),

        // Proteínas
        item("huevo_entero", "Huevo entero", "Proteínas", 50.0, 72.0, 6.3, 0.4, 4.8, "USDA / FAO equivalente"),
        item("pollo_cocido", "Pollo cocido (sin piel)", "Proteínas", 100.0, 165.0, 31.0, 0.0, 3.6, "FAO/INFOODS · promedio"),
        item("carne_res", "Carne de res magra cocida", "Proteínas", 100.0, 250.0, 26.0, 0.0, 15.0, "FAO/INFOODS · promedio"),
        item("pescado_blanco", "Pescado blanco cocido", "Proteínas", 100.0, 100.0, 20.0, 0.0, 2.0, "FAO/INFOODS · promedio"),
        item("leche_entera", "Leche entera", "Lácteos", 200.0, 122.0, 6.4, 9.6, 6.6, "FAO/INFOODS · 3.5% grasa"),

        // Frutas
        item("platano", "Plátano", "Frutas", 100.0, 89.0, 1.1, 23.0, 0.3, "FAO/INFOODS"),
        item("manzana", "Manzana", "Frutas", 100.0, 52.0, 0.3, 14.0, 0.2, "FAO/INFOODS"),
        item("naranja", "Naranja", "Frutas", 100.0, 47.0, 0.9, 12.0, 0.1, "FAO/INFOODS"),
        item("durazno", "Durazno", "Frutas", 100.0, 39.0, 0.9, 10.0, 0.3, "FAO/INFOODS"),

        // Platos paceños / bolivianos (valores orientativos de recetas estándar)
        item("sopa_mani", "Sopa de maní", "Platos", 300.0, 280.0, 12.0, 25.0, 14.0, "Receta tradicional paceña · valores orientativos", notes = "Porción típica de plato"),
        item("plato_paceno", "Plato paceño", "Platos", 350.0, 420.0, 18.0, 45.0, 18.0, "Receta tradicional · valores orientativos"),
        item("silpancho", "Silpancho", "Platos", 400.0, 650.0, 35.0, 40.0, 35.0, "Receta cochabambina · valores orientativos"),
        item("sajta_pollo", "Sajta de pollo", "Platos", 350.0, 380.0, 28.0, 25.0, 18.0, "Receta tradicional · valores orientativos"),
        item("fricase", "Fricasé", "Platos", 350.0, 450.0, 25.0, 20.0, 28.0, "Receta paceña · valores orientativos"),
        item("saltena", "Salteña", "Platos", 150.0, 320.0, 12.0, 30.0, 16.0, "Empanada boliviana · valores orientativos"),
        item("chairo", "Chairo", "Platos", 300.0, 220.0, 10.0, 30.0, 6.0, "Sopa andina · valores orientativos"),
        item("pique_macho", "Pique macho", "Platos", 400.0, 700.0, 40.0, 45.0, 40.0, "Plato cochabambino · valores orientativos"),
        item("anticucho", "Anticucho", "Platos", 120.0, 250.0, 22.0, 5.0, 15.0, "Brocheta · valores orientativos"),
        item("empanada_queso", "Empanada de queso", "Platos", 100.0, 280.0, 8.0, 28.0, 15.0, "Valores orientativos"),

        // Otros básicos
        item("aceite_vegetal", "Aceite vegetal", "Grasas", 10.0, 88.0, 0.0, 0.0, 10.0, "FAO/INFOODS"),
        item("azucar", "Azúcar blanca", "Endulzantes", 10.0, 40.0, 0.0, 10.0, 0.0, "FAO/INFOODS"),
        item("pan_integral", "Pan integral", "Panes", 40.0, 100.0, 4.0, 18.0, 1.5, "Etiquetado típico"),
        item("yogurt_natural", "Yogurt natural", "Lácteos", 150.0, 90.0, 5.0, 10.0, 3.5, "Etiquetado típico"),
        item("queso_fresco", "Queso fresco", "Lácteos", 30.0, 80.0, 6.0, 1.0, 6.0, "Valores orientativos regionales"),
        item("tomate", "Tomate", "Verduras", 100.0, 18.0, 0.9, 3.9, 0.2, "FAO/INFOODS"),
        item("cebolla", "Cebolla", "Verduras", 100.0, 40.0, 1.1, 9.3, 0.1, "FAO/INFOODS"),
        item("zanahoria", "Zanahoria", "Verduras", 100.0, 41.0, 0.9, 10.0, 0.2, "FAO/INFOODS"),
        item("lechuga", "Lechuga", "Verduras", 50.0, 8.0, 0.7, 1.5, 0.1, "FAO/INFOODS"),
        item("habas", "Habas cocidas", "Legumbres", 100.0, 110.0, 8.0, 19.0, 0.4, "FAO/INFOODS · promedio"),
        item("lentejas", "Lentejas cocidas", "Legumbres", 100.0, 116.0, 9.0, 20.0, 0.4, "FAO/INFOODS"),
        item("garbanzos", "Garbanzos cocidos", "Legumbres", 100.0, 164.0, 8.9, 27.0, 2.6, "FAO/INFOODS"),
        item("maiz_choclo", "Choclo (maíz tierno)", "Cereales", 100.0, 96.0, 3.4, 21.0, 1.5, "FAO/INFOODS"),
        item("oca", "Oca", "Tubérculos", 100.0, 61.0, 1.0, 14.0, 0.3, "Tabla andina de referencia"),
        item("yuca", "Yuca cocida", "Tubérculos", 100.0, 112.0, 0.6, 27.0, 0.2, "FAO/INFOODS"),
        item("cafe_negro", "Café negro (taza)", "Bebidas", 150.0, 2.0, 0.1, 0.0, 0.0, "Sin azúcar · FAO"),
        item("mate_de_coca", "Mate de coca", "Bebidas", 200.0, 5.0, 0.2, 1.0, 0.0, "Infusión · valores orientativos"),
        item("refresco_cola", "Refresco tipo cola", "Bebidas", 250.0, 105.0, 0.0, 26.0, 0.0, "Etiquetado comercial típico"),
        item("agua", "Agua", "Bebidas", 250.0, 0.0, 0.0, 0.0, 0.0, "—"),
        item("mani_tostado", "Maní tostado", "Frutos secos", 30.0, 170.0, 7.0, 5.0, 14.0, "FAO/INFOODS"),
        item("chocolate_caliente", "Chocolate caliente", "Bebidas", 200.0, 180.0, 5.0, 25.0, 7.0, "Receta casera · valores orientativos"),
        item("buñuelo", "Buñuelo", "Dulces", 40.0, 150.0, 3.0, 20.0, 7.0, "Frito · valores orientativos"),
        item("tawa_tawas", "Tawa tawas", "Dulces", 50.0, 180.0, 3.0, 22.0, 9.0, "Dulce tradicional · valores orientativos"),
        item("huminta", "Huminta", "Platos", 120.0, 220.0, 5.0, 35.0, 7.0, "Maíz · valores orientativos"),
        item("tamal", "Tamal", "Platos", 150.0, 280.0, 8.0, 30.0, 14.0, "Valores orientativos"),
        item("sopa_quinua", "Sopa de quinua", "Platos", 300.0, 180.0, 8.0, 28.0, 4.0, "Receta andina · valores orientativos"),
        item("charque", "Charque de res", "Proteínas", 50.0, 140.0, 25.0, 0.0, 4.0, "Carne deshidratada · valores orientativos"),
        item("chicharron", "Chicharrón de cerdo", "Proteínas", 80.0, 350.0, 20.0, 0.0, 30.0, "Valores orientativos"),
        item("mote", "Mote de maíz", "Cereales", 100.0, 120.0, 3.0, 25.0, 1.0, "Maíz pelado · valores orientativos"),
        item("llajua", "Llajua", "Condimentos", 20.0, 10.0, 0.5, 2.0, 0.1, "Salsa de ají · valores orientativos"),
        item("aji_amarillo", "Ají amarillo (pasta)", "Condimentos", 15.0, 15.0, 0.5, 3.0, 0.2, "Valores orientativos"),
        item("aceite_oliva", "Aceite de oliva", "Grasas", 10.0, 88.0, 0.0, 0.0, 10.0, "FAO/INFOODS"),
        item("mantequilla", "Mantequilla", "Grasas", 10.0, 72.0, 0.1, 0.0, 8.1, "FAO/INFOODS"),
        item("miel", "Miel", "Endulzantes", 15.0, 46.0, 0.0, 12.0, 0.0, "FAO/INFOODS"),
        item("gelatina", "Gelatina", "Dulces", 100.0, 60.0, 1.5, 14.0, 0.0, "Preparada · valores orientativos"),
        item("helado_crema", "Helado de crema", "Dulces", 80.0, 160.0, 2.5, 18.0, 9.0, "Comercial típico"),
        item("galleta_soda", "Galleta de soda", "Panes", 25.0, 110.0, 2.0, 18.0, 3.5, "Etiquetado típico"),
        item("cereal_desayuno", "Cereal de desayuno", "Cereales", 30.0, 110.0, 2.0, 24.0, 1.0, "Etiquetado típico"),
        item("jugo_naranja", "Jugo de naranja natural", "Bebidas", 200.0, 90.0, 1.4, 21.0, 0.4, "FAO/INFOODS · exprimido"),
        item("te_negro", "Té negro", "Bebidas", 200.0, 2.0, 0.0, 0.5, 0.0, "Sin azúcar"),
        item("cebada", "Cebada cocida", "Cereales", 100.0, 123.0, 2.3, 28.0, 0.4, "FAO/INFOODS"),
        item("trigo_mote", "Trigo mote", "Cereales", 100.0, 130.0, 4.0, 26.0, 0.8, "Valores orientativos"),
        item("habas_tostadas", "Habas tostadas", "Legumbres", 30.0, 110.0, 7.0, 15.0, 2.5, "Snack andino · valores orientativos"),
        item("choclo_con_queso", "Choclo con queso", "Platos", 200.0, 280.0, 10.0, 35.0, 10.0, "Valores orientativos"),
        item("papas_fritas", "Papas fritas caseras", "Tubérculos", 100.0, 220.0, 3.0, 30.0, 10.0, "Con aceite · valores orientativos"),
        item("ensalada_mixta", "Ensalada mixta", "Verduras", 150.0, 45.0, 2.0, 8.0, 1.0, "Sin aderezo · valores orientativos"),
        item("sopa_verduras", "Sopa de verduras", "Platos", 300.0, 90.0, 3.0, 15.0, 2.0, "Valores orientativos"),
        item("arroz_con_pollo", "Arroz con pollo", "Platos", 300.0, 380.0, 22.0, 40.0, 12.0, "Valores orientativos"),
        item("milanesa", "Milanesa de res", "Proteínas", 120.0, 320.0, 22.0, 15.0, 18.0, "Empanada y frita · valores orientativos"),
        item("lomito", "Lomito", "Platos", 250.0, 450.0, 30.0, 25.0, 25.0, "Sándwich paceño · valores orientativos")
    )

    fun allEntities(): List<FoodItemEntity> = items.map {
        FoodItemEntity(
            id = it.id,
            name = it.name,
            category = it.category,
            portionSizeGrams = it.portionSizeGrams,
            unit = it.unit,
            caloriesKcal = it.caloriesKcal,
            proteinG = it.proteinG,
            carbsG = it.carbsG,
            fatG = it.fatG,
            source = it.source,
            referenceVersion = it.referenceVersion,
            notes = it.notes
        )
    }
}
