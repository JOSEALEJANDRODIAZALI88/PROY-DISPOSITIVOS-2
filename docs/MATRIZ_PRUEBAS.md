# Matriz de pruebas — PF-020

Estados: **Pasa** · **Falla** · **Bloqueada** · **No ejecutada**

Los resultados de pruebas en dispositivo físico se completan al ejecutarlas. No se inventan.

| ID | Módulo | Descripción | Entrada | Esperado | Resultado | Estado | Evidencia |
|----|--------|-------------|---------|----------|-----------|--------|-----------|
| T-01 | PF-004 | Tobler pendiente 0 | S=0 | ~5 km/h | — | No ejecutada (unit en CI) | EffortCalculatorTest |
| T-02 | PF-004 | Tobler subida más lenta | S=0.2 vs 0 | up < flat | — | No ejecutada | EffortCalculatorTest |
| T-03 | PF-004 | Minetti subida > plano | S=0.2 vs 0 | cost_up > cost_flat | — | No ejecutada | EffortCalculatorTest |
| T-04 | PF-004 | Clamp ±0.45 | S=0.9 / -0.9 | 0.45 / -0.45 | — | No ejecutada | EffortCalculatorTest |
| T-05 | PF-004 | Ruta plana vs subida | sample routes | energía subida mayor | — | No ejecutada | EffortCalculatorTest |
| T-06 | PF-004 | Distancia cero | 2 puntos iguales | energía 0 | — | No ejecutada | EffortCalculatorTest |
| T-07 | PF-004 | Masa inválida | mass=0 | energía 0 + warning | — | No ejecutada | EffortCalculatorTest |
| T-08 | PF-004 | Precisión >20 m | punto acc=50 | warning descarte | — | No ejecutada | EffortCalculatorTest |
| T-09 | PF-004 | Carrera no calculada | RUNNING_PENDING | energía 0 + warning | — | No ejecutada | EffortCalculatorTest |
| T-10 | PF-008 | Doble porción | 200 g de 100 g base | 2× nutrientes | — | No ejecutada | NutritionScaleTest |
| T-11 | PF-008 | Catálogo 50–100 | FoodCatalog | size in range | — | No ejecutada | NutritionScaleTest |
| T-12 | PF-008 | Fuente presente | cada ítem | source no vacío | — | No ejecutada | NutritionScaleTest |
| T-13 | PF-008 | Persistencia comida | guardar + reabrir | datos presentes | — | No ejecutada | Manual / instrumentada |
| T-14 | PF-012 | Modo demo | advisor sin URL | reply con [DEMO] | — | No ejecutada | Manual |
| T-15 | PF-012 | Límite 40 | 41.ª llamada | error controlado | — | No ejecutada | Requiere Supabase |
| T-16 | PF-012 | Sin internet | airplane + advisor | mensaje de respaldo | — | No ejecutada | Manual |
| T-17 | PF-020 | assembleDebug | gradlew | BUILD SUCCESSFUL | — | No ejecutada | Log Gradle |
| T-18 | PF-020 | testDebugUnitTest | gradlew | tests pass | — | No ejecutada | Log Gradle |
| T-19 | PF-020 | Rotación pantalla | girar dispositivo | estado UI conservado | — | No ejecutada | Manual |
| T-20 | PF-020 | Offline nutrición | sin red | CRUD funciona | — | No ejecutada | Manual |

**Nota:** Ejecutar `./gradlew testDebugUnitTest` para T-01…T-12. Completar columnas Resultado/Estado/Evidencia con capturas o logs reales.
