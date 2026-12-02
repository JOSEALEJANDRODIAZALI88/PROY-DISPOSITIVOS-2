package com.pacefit.ai.domain

// GENERADO por scripts/generate-food-catalog.ps1 desde USDA FoodData Central (SR Legacy). NO EDITAR A MANO.
// Valores por 100 g de parte comestible tal como los publica USDA; cada porcion usa gram_weight de food_portion.csv.
object FoodCatalogData {
    const val CATALOG_VERSION = 1
    const val SOURCE_NAME = "USDA FoodData Central, SR Legacy"
    const val SOURCE_RELEASE = "SR Legacy, abril de 2018 (fecha de publicacion en FDC: 2019-04-01)"
    const val SOURCE_LICENSE = "Dominio publico (CC0 1.0)"
    const val SOURCE_URL = "https://fdc.nal.usda.gov/"

    private val part1: List<FoodSeed> = listOf(
        FoodSeed(168878, "Arroz blanco cocido", "Rice, white, long-grain, regular, enriched, cooked", "Cereales y tubérculos", false, 130.0, 2.69, 0.28, 28.17, 0.4, 0.05, 1.0, listOf(PortionSeed("1 taza", 158.0, "cup"))),
        FoodSeed(169704, "Arroz integral cocido", "Rice, brown, long-grain, cooked (Includes foods for USDA's Food Distribution Program)", "Cereales y tubérculos", false, 123.0, 2.74, 0.97, 25.58, 1.6, 0.24, 4.0, listOf(PortionSeed("1 taza", 202.0, "cup"))),
        FoodSeed(169737, "Pasta cocida (sin sal)", "Pasta, cooked, enriched, without added salt", "Cereales y tubérculos", false, 158.0, 5.8, 0.93, 30.86, 1.8, 0.56, 1.0, listOf(PortionSeed("1 taza de espagueti", 124.0, "cup spaghetti not packed"))),
        FoodSeed(174924, "Pan blanco de molde", "Bread, white, commercially prepared (includes soft bread crumbs)", "Cereales y tubérculos", false, 266.0, 8.85, 3.33, 49.42, 2.7, 5.67, 490.0, listOf(PortionSeed("1 rebanada grande", 30.0, "slice, large"), PortionSeed("1 oz", 28.35, "oz"))),
        FoodSeed(172688, "Pan integral de molde", "Bread, whole-wheat, commercially prepared", "Cereales y tubérculos", false, 252.0, 12.45, 3.5, 42.71, 6.0, 4.34, 455.0, listOf(PortionSeed("1 rebanada", 32.0, "slice"))),
        FoodSeed(172675, "Pan francés o vienés", "Bread, french or vienna (includes sourdough)", "Cereales y tubérculos", false, 272.0, 10.75, 2.42, 51.88, 2.2, 4.62, 602.0, listOf(PortionSeed("1 oz", 28.35, "oz"))),
        FoodSeed(173905, "Avena cocida con agua", "Cereals, oats, regular and quick, unenriched, cooked with water (includes boiling and microwaving), without salt", "Cereales y tubérculos", false, 71.0, 2.54, 1.52, 12.0, 1.7, 0.27, 4.0, listOf(PortionSeed("1 taza", 234.0, "cup"))),
        FoodSeed(173904, "Avena en hojuelas (seca)", "Cereals, oats, regular and quick, not fortified, dry", "Cereales y tubérculos", false, 379.0, 13.15, 6.52, 67.7, 10.1, 0.99, 6.0, listOf(PortionSeed("1 taza", 81.0, "cup"))),
        FoodSeed(168917, "Quinua cocida", "Quinoa, cooked", "Cereales y tubérculos", false, 120.0, 4.4, 1.92, 21.3, 2.8, 0.87, 7.0, listOf(PortionSeed("1 taza", 185.0, "cup"))),
        FoodSeed(168874, "Quinua cruda", "Quinoa, uncooked", "Cereales y tubérculos", false, 368.0, 14.12, 6.07, 64.16, 7.0, null, 5.0, listOf(PortionSeed("1 taza", 170.0, "cup"))),
        FoodSeed(170683, "Kiwicha (amaranto) cocida", "Amaranth grain, cooked", "Cereales y tubérculos", false, 102.0, 3.8, 1.58, 18.69, 2.1, null, 6.0, listOf(PortionSeed("1 taza", 246.0, "cup"))),
        FoodSeed(170438, "Papa hervida con cáscara", "Potatoes, boiled, cooked in skin, flesh, without salt", "Cereales y tubérculos", false, 87.0, 1.87, 0.1, 20.13, 1.8, 0.91, 4.0, listOf(PortionSeed("½ taza", 78.0, "cup"))),
        FoodSeed(170440, "Papa hervida sin cáscara", "Potatoes, boiled, cooked without skin, flesh, without salt", "Cereales y tubérculos", false, 86.0, 1.71, 0.1, 20.01, 1.8, 0.89, 5.0, listOf(PortionSeed("1 papa mediana", 167.0, "medium (2-1/4\" to 3-1/4\" dia.)"))),
        FoodSeed(170093, "Papa al horno con cáscara", "Potatoes, baked, flesh and skin, without salt", "Cereales y tubérculos", false, 93.0, 2.5, 0.13, 21.15, 2.2, 1.18, 10.0, listOf(PortionSeed("1 papa mediana", 173.0, "potato medium"))),
        FoodSeed(168483, "Camote (batata) al horno con cáscara", "Sweet potato, cooked, baked in skin, flesh, without salt", "Cereales y tubérculos", false, 90.0, 2.01, 0.15, 20.71, 3.3, 6.48, 36.0, listOf(PortionSeed("1 taza", 200.0, "cup"), PortionSeed("1 pequeño", 60.0, "small"))),
        FoodSeed(169985, "Yuca (mandioca) cruda", "Cassava, raw", "Cereales y tubérculos", false, 160.0, 1.36, 0.28, 38.06, 1.8, 1.7, 14.0, listOf(PortionSeed("1 taza", 206.0, "cup"), PortionSeed("1 raíz", 408.0, "root"))),
        FoodSeed(169130, "Plátano amarillo para cocinar, crudo", "Plantains, yellow, raw", "Cereales y tubérculos", false, 122.0, 1.3, 0.35, 31.89, 1.7, 17.51, 4.0, listOf(PortionSeed("1 plátano", 270.0, "plantain"))),
        FoodSeed(169999, "Choclo (maíz dulce) hervido", "Corn, sweet, yellow, cooked, boiled, drained, without salt", "Cereales y tubérculos", false, 96.0, 3.41, 1.5, 20.98, 2.4, 4.54, 1.0, listOf(PortionSeed("1 taza de granos", 149.0, "cup cut"))),
        FoodSeed(175036, "Tortilla de maíz", "Tortillas, ready-to-bake or -fry, corn", "Cereales y tubérculos", false, 218.0, 5.7, 2.85, 44.64, 6.3, 0.88, 45.0, listOf(PortionSeed("1 tortilla", 24.0, "tortilla"))),
        FoodSeed(168894, "Harina de trigo blanca", "Wheat flour, white, all-purpose, enriched, bleached", "Cereales y tubérculos", false, 364.0, 10.33, 0.98, 76.31, 2.7, 0.27, 2.0, listOf(PortionSeed("1 taza", 125.0, "cup"))),
        FoodSeed(173740, "Frijol rojo cocido", "Beans, kidney, all types, mature seeds, cooked, boiled, without salt", "Legumbres y frutos secos", false, 127.0, 8.67, 0.5, 22.8, 6.4, 0.32, 1.0, listOf(PortionSeed("1 taza", 177.0, "cup"))),
        FoodSeed(173735, "Frijol negro cocido", "Beans, black, mature seeds, cooked, boiled, without salt", "Legumbres y frutos secos", false, 132.0, 8.86, 0.54, 23.71, 8.7, 0.32, 1.0, listOf(PortionSeed("1 taza", 172.0, "cup"))),
        FoodSeed(175200, "Frijol pinto cocido", "Beans, pinto, mature seeds, cooked, boiled, without salt", "Legumbres y frutos secos", false, 143.0, 9.01, 0.65, 26.22, 9.0, 0.34, 1.0, listOf(PortionSeed("1 taza", 171.0, "cup"))),
        FoodSeed(172421, "Lentejas cocidas", "Lentils, mature seeds, cooked, boiled, without salt", "Legumbres y frutos secos", false, 116.0, 9.02, 0.38, 20.13, 7.9, 1.8, 2.0, listOf(PortionSeed("1 taza", 198.0, "cup"))),
        FoodSeed(173757, "Garbanzos cocidos", "Chickpeas (garbanzo beans, bengal gram), mature seeds, cooked, boiled, without salt", "Legumbres y frutos secos", false, 164.0, 8.86, 2.59, 27.42, 7.6, 4.8, 7.0, listOf(PortionSeed("1 taza", 164.0, "cup")))
    )

    private val part2: List<FoodSeed> = listOf(
        FoodSeed(173753, "Habas cocidas", "Broadbeans (fava beans), mature seeds, cooked, boiled, without salt", "Legumbres y frutos secos", false, 110.0, 7.6, 0.4, 19.65, 5.4, 1.82, 5.0, listOf(PortionSeed("1 taza", 170.0, "cup"))),
        FoodSeed(170420, "Arvejas cocidas", "Peas, green, cooked, boiled, drained, without salt", "Legumbres y frutos secos", false, 84.0, 5.36, 0.22, 15.63, 5.5, 5.93, 3.0, listOf(PortionSeed("1 taza", 160.0, "cup"))),
        FoodSeed(172430, "Maní crudo", "Peanuts, all types, raw", "Legumbres y frutos secos", false, 567.0, 25.8, 49.24, 16.13, 8.5, 4.72, 18.0, listOf(PortionSeed("1 oz", 28.35, "oz"))),
        FoodSeed(170567, "Almendras", "Nuts, almonds", "Legumbres y frutos secos", false, 579.0, 21.15, 49.93, 21.55, 12.5, 4.35, 1.0, listOf(PortionSeed("1 oz (23 almendras)", 28.35, "oz (23 whole kernels)"))),
        FoodSeed(170187, "Nueces", "Nuts, walnuts, english", "Legumbres y frutos secos", false, 654.0, 15.23, 65.21, 13.71, 6.7, 2.61, 2.0, listOf(PortionSeed("1 oz (14 mitades)", 28.35, "oz (14 halves)"))),
        FoodSeed(174266, "Mantequilla de maní", "Peanut butter, smooth style, with salt (Includes foods for USDA's Food Distribution Program)", "Legumbres y frutos secos", false, 598.0, 22.21, 51.36, 22.31, 5.0, 10.49, 426.0, listOf(PortionSeed("2 cucharadas", 32.0, "tbsp"))),
        FoodSeed(174033, "Carne molida de res 85 % magra, cocida", "Beef, ground, 85% lean meat / 15% fat, patty, cooked, pan-broiled", "Carnes, pescados y huevos", false, 232.0, 24.62, 14.02, 0.0, 0.0, 0.0, 79.0, listOf(PortionSeed("1 hamburguesa (1/4 lb cruda)", 83.0, "patty ( yield from 1/4 lb raw meat )"), PortionSeed("3 oz", 85.0, "oz"))),
        FoodSeed(168649, "Carne de res, nalga magra (bistec), cocida", "Beef, round, top round steak, boneless, separable lean only, trimmed to 0\" fat, all grades, cooked, grilled", "Carnes, pescados y huevos", false, 162.0, 30.09, 3.77, 0.0, 0.0, 0.0, 75.0, listOf(PortionSeed("3 oz", 85.0, "oz"))),
        FoodSeed(171477, "Pechuga de pollo asada sin piel", "Chicken, broilers or fryers, breast, meat only, cooked, roasted", "Carnes, pescados y huevos", false, 165.0, 31.02, 3.57, 0.0, 0.0, 0.0, 74.0, listOf(PortionSeed("½ pechuga", 86.0, "breast, bone and skin removed"))),
        FoodSeed(172388, "Muslo de pollo asado sin piel", "Chicken, broilers or fryers, thigh, meat only, cooked, roasted", "Carnes, pescados y huevos", false, 179.0, 24.76, 8.15, 0.0, 0.0, 0.0, 106.0, listOf(PortionSeed("1 muslo", 116.0, "thigh without skin"))),
        FoodSeed(168233, "Lomo de cerdo magro asado", "Pork, fresh, loin, whole, separable lean only, cooked, roasted", "Carnes, pescados y huevos", false, 209.0, 28.62, 9.63, 0.0, 0.0, 0.0, 58.0, listOf(PortionSeed("3 oz", 85.0, "oz"))),
        FoodSeed(174614, "Salchicha de res (frankfurter) caliente", "Frankfurter, beef, heated", "Carnes, pescados y huevos", false, 322.0, 11.69, 29.36, 2.66, 0.0, 1.27, 852.0, listOf(PortionSeed("1 salchicha", 48.0, "frankfurter"))),
        FoodSeed(173718, "Trucha arcoíris de cultivo, cocida", "Fish, trout, rainbow, farmed, cooked, dry heat", "Carnes, pescados y huevos", false, 168.0, 23.8, 7.38, 0.0, 0.0, 0.0, 61.0, listOf(PortionSeed("1 filete", 71.0, "fillet"), PortionSeed("3 oz", 85.0, "oz"))),
        FoodSeed(173709, "Atún claro en agua, escurrido", "Fish, tuna, light, canned in water, drained solids (Includes foods for USDA's Food Distribution Program)", "Carnes, pescados y huevos", false, 86.0, 19.44, 0.96, 0.0, 0.0, 0.0, 247.0, listOf(PortionSeed("1 taza", 154.0, "cup, solid or chunks"), PortionSeed("3 oz", 85.0, "oz"))),
        FoodSeed(175139, "Sardinas en aceite, escurridas con espina", "Fish, sardine, Atlantic, canned in oil, drained solids with bone", "Carnes, pescados y huevos", false, 208.0, 24.62, 11.45, 0.0, 0.0, 0.0, 307.0, listOf(PortionSeed("1 lata (3,75 oz)", 92.0, "can (3.75 oz)"))),
        FoodSeed(175177, "Tilapia cocida", "Fish, tilapia, cooked, dry heat", "Carnes, pescados y huevos", false, 128.0, 26.15, 2.65, 0.0, 0.0, 0.0, 56.0, listOf(PortionSeed("1 filete", 87.0, "fillet"))),
        FoodSeed(173424, "Huevo entero duro", "Egg, whole, cooked, hard-boiled", "Carnes, pescados y huevos", false, 155.0, 12.58, 10.61, 1.12, 0.0, 1.12, 124.0, listOf(PortionSeed("1 grande", 50.0, "large"))),
        FoodSeed(173423, "Huevo entero frito", "Egg, whole, cooked, fried", "Carnes, pescados y huevos", false, 196.0, 13.61, 14.84, 0.83, 0.0, 0.4, 207.0, listOf(PortionSeed("1 grande", 46.0, "large"))),
        FoodSeed(171265, "Leche entera", "Milk, whole, 3.25% milkfat, with added vitamin D", "Lácteos", true, 61.0, 3.15, 3.25, 4.8, 0.0, 5.05, 43.0, listOf(PortionSeed("1 taza", 244.0, "cup"))),
        FoodSeed(171267, "Leche semidescremada (2 %)", "Milk, reduced fat, fluid, 2% milkfat, with added vitamin A and vitamin D", "Lácteos", true, 50.0, 3.3, 1.98, 4.8, 0.0, 5.06, 47.0, listOf(PortionSeed("1 taza", 244.0, "cup"))),
        FoodSeed(170879, "Leche chocolatada entera", "Milk, chocolate, fluid, commercial, whole, with added vitamin A and vitamin D", "Lácteos", true, 83.0, 3.17, 3.39, 10.34, 0.8, 9.54, 60.0, listOf(PortionSeed("1 taza", 250.0, "cup"))),
        FoodSeed(171284, "Yogur natural entero", "Yogurt, plain, whole milk", "Lácteos", false, 61.0, 3.47, 3.25, 4.66, 0.0, 4.66, 46.0, listOf(PortionSeed("1 pote (6 oz)", 170.0, "container (6 oz)"))),
        FoodSeed(170886, "Yogur natural bajo en grasa", "Yogurt, plain, low fat", "Lácteos", false, 63.0, 5.25, 1.55, 7.04, 0.0, 7.04, 70.0, listOf(PortionSeed("1 pote (6 oz)", 170.0, "container (6 oz)"))),
        FoodSeed(172223, "Queso fresco", "Cheese, fresh, queso fresco", "Lácteos", false, 299.0, 18.09, 23.82, 2.98, 0.0, 2.32, 751.0, listOf(PortionSeed("1 taza desmenuzado", 122.0, "cup, crumbled"))),
        FoodSeed(170845, "Queso mozzarella de leche entera", "Cheese, mozzarella, whole milk", "Lácteos", false, 299.0, 22.17, 22.14, 2.4, 0.0, 0.0, 486.0, listOf(PortionSeed("1 oz", 28.35, "oz")))
    )

    private val part3: List<FoodSeed> = listOf(
        FoodSeed(173414, "Queso cheddar", "Cheese, cheddar (Includes foods for USDA's Food Distribution Program)", "Lácteos", false, 403.0, 22.87, 33.31, 3.37, 0.0, 0.48, 653.0, listOf(PortionSeed("1 rebanada (1 oz)", 28.0, "slice (1 oz)"))),
        FoodSeed(172179, "Requesón cremoso", "Cheese, cottage, creamed, large or small curd", "Lácteos", false, 98.0, 11.12, 4.3, 3.38, 0.0, 2.67, 315.0, listOf(PortionSeed("1 taza", 225.0, "cup, small curd (not packed)"))),
        FoodSeed(173410, "Mantequilla con sal", "Butter, salted", "Lácteos", false, 717.0, 0.85, 81.11, 0.06, 0.0, 0.06, 643.0, listOf(PortionSeed("1 cucharada", 14.2, "tbsp"))),
        FoodSeed(171688, "Manzana con cáscara", "Apples, raw, with skin (Includes foods for USDA's Food Distribution Program)", "Frutas", false, 52.0, 0.26, 0.17, 13.81, 2.4, 10.39, 1.0, listOf(PortionSeed("1 mediana", 182.0, "medium (3\" dia)"), PortionSeed("1 taza en rodajas", 109.0, "cup slices"))),
        FoodSeed(173944, "Banana (guineo)", "Bananas, raw", "Frutas", false, 89.0, 1.09, 0.33, 22.84, 2.6, 12.23, 1.0, listOf(PortionSeed("1 mediana", 118.0, "medium (7\" to 7-7/8\" long)"))),
        FoodSeed(169097, "Naranja", "Oranges, raw, all commercial varieties", "Frutas", false, 47.0, 0.94, 0.12, 11.75, 2.4, 9.35, 0.0, listOf(PortionSeed("1 unidad", 131.0, "fruit (2-5/8\" dia)"))),
        FoodSeed(169105, "Mandarina", "Tangerines, (mandarin oranges), raw", "Frutas", false, 53.0, 0.81, 0.31, 13.34, 1.8, 10.58, 2.0, listOf(PortionSeed("1 mediana", 88.0, "medium (2-1/2\" dia)"))),
        FoodSeed(167762, "Frutillas (fresas)", "Strawberries, raw", "Frutas", false, 32.0, 0.67, 0.3, 7.68, 2.0, 4.89, 1.0, listOf(PortionSeed("1 taza", 144.0, "cup, whole"), PortionSeed("1 mediana", 12.0, "medium (1-1/4\" dia)"))),
        FoodSeed(174683, "Uvas", "Grapes, red or green (European type, such as Thompson seedless), raw", "Frutas", false, 69.0, 0.72, 0.16, 18.1, 0.9, 15.48, 2.0, listOf(PortionSeed("1 taza", 151.0, "cup"))),
        FoodSeed(169926, "Papaya", "Papayas, raw", "Frutas", false, 43.0, 0.47, 0.26, 10.82, 1.7, 7.82, 8.0, listOf(PortionSeed("1 taza en trozos", 145.0, "cup 1\" pieces"))),
        FoodSeed(169124, "Piña", "Pineapple, raw, all varieties", "Frutas", false, 50.0, 0.54, 0.12, 13.12, 1.4, 9.85, 1.0, listOf(PortionSeed("1 rodaja", 84.0, "slice (3-1/2\" dia x 3/4\" thick)"))),
        FoodSeed(171706, "Palta (aguacate) california", "Avocados, raw, California", "Frutas", false, 167.0, 1.96, 15.41, 8.64, 6.8, 0.3, 8.0, listOf(PortionSeed("1 unidad sin cáscara ni semilla", 136.0, "fruit, without skin and seed"))),
        FoodSeed(169910, "Mango", "Mangos, raw", "Frutas", false, 60.0, 0.82, 0.38, 14.98, 1.6, 13.66, 1.0, listOf(PortionSeed("1 taza en trozos", 165.0, "cup pieces"))),
        FoodSeed(167765, "Sandía", "Watermelon, raw", "Frutas", false, 30.0, 0.61, 0.15, 7.55, 0.4, 6.2, 1.0, listOf(PortionSeed("1 porción (1/16 de sandía)", 286.0, "wedge (approx 1/16 of melon)"))),
        FoodSeed(169928, "Durazno", "Peaches, yellow, raw", "Frutas", false, 39.0, 0.91, 0.25, 9.54, 1.5, 8.39, 0.0, listOf(PortionSeed("1 mediano", 150.0, "medium (2-2/3\" dia)"))),
        FoodSeed(169118, "Pera", "Pears, raw", "Frutas", false, 57.0, 0.36, 0.14, 15.23, 3.1, 9.75, 1.0, listOf(PortionSeed("1 mediana", 178.0, "medium"))),
        FoodSeed(168153, "Kiwi", "Kiwifruit, green, raw", "Frutas", false, 61.0, 1.14, 0.52, 14.66, 3.0, 8.99, 3.0, listOf(PortionSeed("1 unidad", 69.0, "fruit (2\" dia)"))),
        FoodSeed(170457, "Tomate", "Tomatoes, red, ripe, raw, year round average", "Verduras", false, 18.0, 0.88, 0.2, 3.89, 1.2, 2.63, 5.0, listOf(PortionSeed("1 mediano", 123.0, "medium whole (2-3/5\" dia)"))),
        FoodSeed(170000, "Cebolla", "Onions, raw", "Verduras", false, 40.0, 1.1, 0.1, 9.34, 1.7, 4.24, 4.0, listOf(PortionSeed("1 mediana", 110.0, "medium (2-1/2\" dia)"))),
        FoodSeed(170393, "Zanahoria cruda", "Carrots, raw", "Verduras", false, 41.0, 0.93, 0.24, 9.58, 2.8, 4.74, 69.0, listOf(PortionSeed("1 mediana", 61.0, "medium"))),
        FoodSeed(169247, "Lechuga romana", "Lettuce, cos or romaine, raw", "Verduras", false, 17.0, 1.23, 0.3, 3.29, 2.1, 1.19, 8.0, listOf(PortionSeed("1 taza picada", 47.0, "cup shredded"))),
        FoodSeed(168409, "Pepino con cáscara", "Cucumber, with peel, raw", "Verduras", false, 15.0, 0.65, 0.11, 3.63, 0.5, 1.67, 2.0, listOf(PortionSeed("1 pepino", 301.0, "cucumber (8-1/4\")"))),
        FoodSeed(169967, "Brócoli hervido", "Broccoli, cooked, boiled, drained, without salt", "Verduras", false, 35.0, 2.38, 0.41, 7.18, 3.3, 1.39, 41.0, listOf(PortionSeed("½ taza picado", 78.0, "cup, chopped"))),
        FoodSeed(168462, "Espinaca cruda", "Spinach, raw", "Verduras", false, 23.0, 2.86, 0.39, 3.63, 2.2, 0.42, 79.0, listOf(PortionSeed("1 taza", 30.0, "cup"))),
        FoodSeed(169975, "Repollo crudo", "Cabbage, raw", "Verduras", false, 25.0, 1.28, 0.1, 5.8, 2.5, 3.2, 18.0, listOf(PortionSeed("1 taza picado", 89.0, "cup, chopped")))
    )

    private val part4: List<FoodSeed> = listOf(
        FoodSeed(170108, "Pimiento rojo crudo", "Peppers, sweet, red, raw", "Verduras", false, 26.0, 0.99, 0.3, 6.03, 2.1, 4.2, 4.0, listOf(PortionSeed("1 mediano", 119.0, "medium (approx 2-3/4\" long, 2-1/2 dia.)"))),
        FoodSeed(170490, "Zapallo (calabaza de invierno) al horno", "Squash, winter, all varieties, cooked, baked, without salt", "Verduras", false, 37.0, 0.89, 0.35, 8.85, 2.8, 3.3, 1.0, listOf(PortionSeed("1 taza en cubos", 205.0, "cup, cubes"))),
        FoodSeed(169291, "Zapallito italiano (zucchini) crudo", "Squash, summer, zucchini, includes skin, raw", "Verduras", false, 17.0, 1.21, 0.32, 3.11, 1.0, 2.5, 8.0, listOf(PortionSeed("1 mediano", 196.0, "medium"))),
        FoodSeed(169145, "Remolacha (betarraga) cruda", "Beets, raw", "Verduras", false, 43.0, 1.61, 0.17, 9.56, 2.8, 6.76, 78.0, listOf(PortionSeed("1 unidad", 82.0, "beet (2\" dia)"))),
        FoodSeed(169986, "Coliflor cruda", "Cauliflower, raw", "Verduras", false, 25.0, 1.92, 0.28, 4.97, 2.0, 1.91, 30.0, listOf(PortionSeed("1 taza picada", 107.0, "cup chopped (1/2\" pieces)"))),
        FoodSeed(169230, "Ajo crudo", "Garlic, raw", "Verduras", false, 149.0, 6.36, 0.5, 33.06, 2.1, 1.0, 17.0, listOf(PortionSeed("1 diente", 3.0, "clove"))),
        FoodSeed(169251, "Champiñón blanco crudo", "Mushrooms, white, raw", "Verduras", false, 22.0, 3.09, 0.34, 3.26, 1.0, 1.98, 5.0, listOf(PortionSeed("1 taza", 70.0, "cup, pieces or slices"))),
        FoodSeed(171413, "Aceite de oliva", "Oil, olive, salad or cooking", "Grasas, azúcares y preparados", false, 884.0, 0.0, 100.0, 0.0, 0.0, 0.0, 2.0, listOf(PortionSeed("1 cucharada", 13.5, "tablespoon"))),
        FoodSeed(171411, "Aceite de soya", "Oil, soybean, salad or cooking", "Grasas, azúcares y preparados", false, 884.0, 0.0, 100.0, 0.0, 0.0, 0.0, 0.0, listOf(PortionSeed("1 cucharada", 13.6, "tbsp"))),
        FoodSeed(169655, "Azúcar blanca", "Sugars, granulated", "Grasas, azúcares y preparados", false, 387.0, 0.0, 0.0, 99.98, 0.0, 99.8, 1.0, listOf(PortionSeed("1 cucharadita", 4.2, "tsp"))),
        FoodSeed(169640, "Miel", "Honey", "Grasas, azúcares y preparados", false, 304.0, 0.3, 0.0, 82.4, 0.2, 82.12, 4.0, listOf(PortionSeed("1 cucharada", 21.0, "tbsp"))),
        FoodSeed(170273, "Chocolate negro 70–85 % cacao", "Chocolate, dark, 70-85% cacao solids", "Grasas, azúcares y preparados", false, 598.0, 7.79, 42.63, 45.9, 10.9, 23.99, 20.0, listOf(PortionSeed("1 oz", 28.35, "oz"))),
        FoodSeed(172746, "Galletas saladas (saltines)", "Crackers, saltines (includes oyster, soda, soup)", "Grasas, azúcares y preparados", false, 418.0, 9.46, 8.64, 74.05, 2.8, 1.29, 941.0, listOf(PortionSeed("5 galletas", 14.9, "crackers"))),
        FoodSeed(172725, "Galletas de avena", "Cookies, oatmeal, commercially prepared, regular", "Grasas, azúcares y preparados", false, 450.0, 6.2, 18.1, 68.7, 2.8, 24.66, 520.0, listOf(PortionSeed("1 grande", 18.0, "large"))),
        FoodSeed(172909, "Sopa de pollo con fideos, enlatada, preparada con agua", "Soup, chicken noodle, canned, prepared with equal volume water", "Grasas, azúcares y preparados", false, 24.0, 1.16, 0.76, 2.97, 0.5, 0.0, 335.0, listOf(PortionSeed("1 taza", 248.0, "serving 1 cup"))),
        FoodSeed(173647, "Agua potable (de grifo)", "Beverages, water, tap, drinking", "Bebidas", true, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 4.0, listOf(PortionSeed("1 vaso (8 fl oz)", 237.0, "serving 8 fl oz"))),
        FoodSeed(174852, "Gaseosa tipo cola", "Beverages, carbonated, cola, regular", "Bebidas", true, 42.0, 0.0, 0.25, 10.36, 0.0, 9.94, 3.0, listOf(PortionSeed("1 lata (12 fl oz)", 370.0, "can or bottle (12 fl oz)"))),
        FoodSeed(171890, "Café negro preparado", "Beverages, coffee, brewed, prepared with tap water", "Bebidas", true, 1.0, 0.12, 0.02, 0.0, 0.0, 0.0, 2.0, listOf(PortionSeed("1 taza (8 fl oz)", 237.0, "cup (8 fl oz)"))),
        FoodSeed(173227, "Té negro preparado", "Beverages, tea, black, brewed, prepared with tap water", "Bebidas", true, 1.0, 0.0, 0.0, 0.3, 0.0, 0.0, 3.0, listOf(PortionSeed("1 taza (8 fl oz)", 237.0, "cup (8 fl oz)"))),
        FoodSeed(168746, "Cerveza regular", "Alcoholic beverage, beer, regular, all", "Bebidas", true, 43.0, 0.46, 0.0, 3.55, 0.0, 0.0, 4.0, listOf(PortionSeed("1 lata (12 fl oz)", 356.0, "can"))),
        FoodSeed(169098, "Jugo de naranja natural", "Orange juice, raw (Includes foods for USDA's Food Distribution Program)", "Bebidas", true, 45.0, 0.7, 0.2, 10.4, 0.2, 8.4, 1.0, listOf(PortionSeed("1 vaso", 248.0, "cup"))),
        FoodSeed(173933, "Jugo de manzana sin azúcar añadida", "Apple juice, canned or bottled, unsweetened, without added ascorbic acid", "Bebidas", true, 46.0, 0.1, 0.13, 11.3, 0.2, 9.62, 4.0, listOf(PortionSeed("1 vaso", 248.0, "cup"))),
        FoodSeed(172446, "Bebida de soya (original)", "Soymilk, original and vanilla, unfortified", "Bebidas", true, 54.0, 3.27, 1.75, 6.28, 0.6, 3.99, 51.0, listOf(PortionSeed("1 vaso", 243.0, "cup"))),
        FoodSeed(171935, "Bebida energética (Monster)", "Beverages, Energy Drink, Monster, fortified with vitamins C, B2, B3, B6, B12", "Bebidas", true, 47.0, 0.47, 0.0, 11.28, 0.0, 10.93, 77.0, listOf(PortionSeed("1 porción", 240.0, "serving"))),
        FoodSeed(173236, "Refresco de naranja en polvo, preparado con agua", "Beverages, orange-flavor drink, breakfast type, powder, prepared with water", "Bebidas", true, 49.0, 0.0, 0.0, 12.65, 0.1, 11.8, 5.0, listOf(PortionSeed("1 vaso (6 fl oz)", 203.0, "fl oz")))
    )

    val foods: List<FoodSeed> = part1 + part2 + part3 + part4
}
