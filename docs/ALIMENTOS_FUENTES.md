# PF-008 — Alimentos locales y comidas

Catálogo local de **100 alimentos y bebidas** (límite del ticket: 50–100) que funciona sin internet. Tabla completa
con FDC ID, nutrientes y porciones: [ALIMENTOS_TABLA.md](ALIMENTOS_TABLA.md) (generada).

## Fuente y licencia

- **USDA FoodData Central, SR Legacy** (abril de 2018; fecha de publicación en FDC: 2019-04-01), <https://fdc.nal.usda.gov/>.
- Licencia: dominio público (CC0 1.0). Archivo usado: `FoodData_Central_sr_legacy_food_csv_2018-04.zip`
  (descargado el 01/12/2026, ≈ 6 MB). No se versiona en Git.
- Cada alimento conserva su **FDC ID** y el nombre original en inglés (`nameEn`). El nombre en español (`nameEs`) es
  una traducción del proyecto.
- Valores por **100 g de parte comestible**: energía (kcal), proteína, grasa, carbohidratos, fibra, azúcares totales y
  sodio. Fibra, azúcares y sodio son opcionales: si USDA no los publica quedan vacíos, **no se rellenan con 0**, y los
  totales avisan de que son mínimos.
- **Porciones documentadas**: cada porción sale de `food_portion.csv` de USDA (`modifier` y `gram_weight`); el
  generador falla si la porción no existe. Siempre se puede escribir una cantidad en gramos.

## Cómo se calculan los nutrientes

`nutriente = valor por 100 g × gramos confirmados / 100`, redondeado a 2 decimales (`NutritionCalculator`). Los gramos
los confirma la persona: o bien elige una porción documentada (gramos de USDA) o bien escribe los gramos (0,1–5000 g,
admite coma decimal). Nada se estima con IA ni se escribe a mano. Cada comida guarda una copia de los nutrientes
calculados, así el historial no cambia si el catálogo se actualiza.

## Regenerar el catálogo

```powershell
.\scripts\generate-food-catalog.ps1 -DataDir C:\ruta\FoodData_Central_sr_legacy_food_csv_2018-04
```

Lee `scripts/food-catalog-spec.txt` (FDC ID, nombre, categoría, bebida/alimento y porciones) y reescribe
`domain/FoodCatalogData.kt` y `docs/ALIMENTOS_TABLA.md`. Subir `CATALOG_VERSION` si cambia el contenido: la app
resiembra Room al abrir.

## Qué se probó

- `NutritionTest` (JVM, 16 pruebas): 50–100 alimentos con FDC únicos; valores y porciones válidos; coherencia de
  energía con macronutrientes (Atwater 4/4/9, salvo alcohol); valores de referencia (arroz cocido 130 kcal/100 g,
  1 taza = 158 g → 205,4 kcal); porciones × gramos; comas decimales; búsqueda sin tildes y por nombre USDA; totales
  con opcionales faltantes.
- `FoodStorageTest` (instrumentada, **no ejecutada**: sin Android SDK): siembra única, registro, corrección,
  eliminación, persistencia tras reabrir, rechazo de cantidades inválidas, borrado local y migración 6→7.

## Limitaciones

- Son valores de referencia de tablas estadounidenses, no medidas de un plato real; la composición varía por
  variedad, preparación y origen. No sustituyen la etiqueta ni el consejo de un profesional.
- **Platos bolivianos compuestos (salteña, silpancho, sopa de maní…) no están**: no hay datos respaldados en SR Legacy
  y no se inventan. Se registran por ingredientes. Alimentos andinos presentes: quinua, kiwicha, papa, camote, yuca,
  choclo, habas, queso fresco y trucha. Faltan chuño, tunta, llama, api, entre otros.
- Sin tablas de composición boliviana (p. ej. INLASA). Si el equipo las consigue, añadirlas a `food-catalog-spec.txt`
  con su fuente documentada.
- PF-009 (comida por foto) sigue en Backlog; cuando exista, solo propondrá un alimento y los nutrientes saldrán de
  este catálogo.
