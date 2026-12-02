# PF-020 — Validación y entrega

Plantilla viva de validación. **No contiene resultados inventados**: cada estado indica de dónde sale. Los
estados siguen el informe (sección 8 y anexo F): **Pasa**, **Falla**, **Bloqueada**, **No ejecutada**.
Una prueba solo es «Pasa» si cumple todos sus criterios tal como están definidos en la tabla 22 del informe.

**Quién ejecuta qué.** Las filas «No ejecutada» exigen teléfonos reales, campo, otra persona o el
backend: esta sesión no puede ejecutarlas. La herramienta del tablero, los responsables y los accesos los
confirma el equipo. Los cambios de esta fase (PF-004, PF-008, PF-012) están **sin compilar con el SDK de
Android** (el equipo que los escribió no tenía Android Studio) y **sin commit**: ver «Verificación pendiente».

Leyenda de la columna *Fuente*: **R** = registro previo del repositorio (`docs/VERIFICACION.md`, `TICKETS.md`),
no re-ejecutado en esta sesión · **J** = ejecutado en esta sesión como prueba JVM de lógica pura ·
**—** = sin evidencia.

## 1. Versión identificable

| Dato | Valor |
|---|---|
| Versión de la app en el código | `0.3.0-beta.5` (código 7), `app/build.gradle.kts` |
| APK de compilación | `app/build/outputs/apk/debug/app-debug.apk` |
| SHA-256 del APK con PF-004/008/012 | **Pendiente**: el APK no se pudo generar sin Android SDK. Calcularlo con `Get-FileHash app\build\outputs\apk\debug\app-debug.apk -Algorithm SHA256` tras compilar |
| Último APK verificado antes de esta fase | `8b03340f…6e56c` (distancia GPS) y `45fd4a7a…17038`; no verifican las ediciones posteriores |
| Esquema Room | v7 (nuevo `MIGRATION_6_7`: `food_items`, `food_portions`, `meal_entries`, `advisor_messages`). **`app/schemas/…/7.json` aún no existe**: lo genera el primer `assembleDebug`; hay que subirlo al repositorio |
| Commit | Ninguno de esta fase (no se hicieron commits a petición del equipo). Base: `b8f5e69` (rama `primera-version-con-supabase`) |

## 2. Instalación reproducible

1. JDK 21, SDK Android 36 y `local.properties` con `sdk.dir` (archivo local, nunca en Git).
2. `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest`
3. Instalar sobre un APK previo **con el mismo certificado**, sin desinstalar: `adb install -r app\build\outputs\apk\debug\app-debug.apk`.
   Room migra de v6 a v7 conservando los datos; no se borra nada.
4. Instrumentación solo en **emuladores desechables** y con serial explícito; nunca `connectedDebugAndroidTest` sin
   alcance si hay un teléfono personal conectado (Gradle puede desinstalar la app).
5. Pruebas del gateway (Node 22+): `node --experimental-strip-types --test scripts/test-ai-gateway.mjs scripts/test-ai-tasks.mjs`.
   `deno check` para las Edge Functions. Para SQL: `supabase test db`.
6. Servicios remotos: la Edge Function `ai-gateway` modificada **no está desplegada** (sin autorización; ver PF-012).

**Notas de versión (cambios sin liberar)**: tarjeta «Esfuerzo estimado» en el detalle de actividad (PF-004);
«Comidas y bebidas» con catálogo USDA de 100 alimentos, sin internet (PF-008); «Asesor IA» con conversación local y
respaldo explícito, y gateway con seis tareas (PF-012). Ninguna de las tres tiene aceptación en teléfono.

**Reversión.** Datos: la migración 6→7 solo añade tablas; volver a v6 exige reinstalar el APK anterior (Room no baja
de versión), así que antes de probar en un teléfono con datos reales hay que usar un teléfono de pruebas.
Servicios: el despliegue de `ai-gateway` se revierte volviendo a desplegar la versión anterior desde `git`
(`supabase/functions/ai-gateway/index.ts` y `_shared/gemini.ts` del commit `b8f5e69`); no hay migración SQL nueva.

**Incidencias abiertas de esta fase**

| ID | Incidencia | Efecto |
|---|---|---|
| I-01 | Cambios Android sin compilar ni probar con Gradle | Pueden existir errores de compilación; no se debe liberar |
| I-02 | `app/schemas/…/7.json` ausente | Falla `runMigrationsAndValidate` hasta compilar y subir el archivo |
| I-03 | Pruebas Node/Deno del gateway no ejecutadas (sin Node ni Deno en el equipo) | `test-ai-tasks.mjs` y `deno check` pendientes |
| I-04 | Coeficientes de Minetti verificados por fuentes secundarias (el PDF dio HTTP 403) | Cotejar con el artículo original y registrarlo en PF-002 |
| I-05 | Catálogo de alimentos sin platos bolivianos compuestos | Se componen por ingredientes; ver `docs/ALIMENTOS_FUENTES.md` |
| I-06 | El asesor envía resúmenes de actividad a Supabase/Gemini solo con consentimiento por consulta | `AGENTS.md` pide excluir salud del payload de IA; el ticket PF-012 exige 7 resúmenes. Confirmar la decisión con el equipo |

## 3. Casos de prueba (informe, tabla 22)

| # | Prueba | Estado | Fuente | Observación / evidencia |
|---:|---|---|:-:|---|
| 1 | Pendiente y esfuerzo | **No ejecutada** | J | Falta caminar plano y subida (Prado/Sopocachi). Evidencia parcial: `EffortModelTest` (19 pruebas) — subida 10 % da ≈ 49,2 kcal frente a ≈ 25,1 kcal en plano, y 429 s frente a 609 s |
| 2 | Comparación con otra app | **No ejecutada** | — | Requiere el mismo recorrido con otra aplicación |
| 3 | Barómetro | **No ejecutada** | — | Requiere el mismo recorrido con y sin barómetro |
| 4 | Agua y UV | **No ejecutada** | — | Módulo de Integrante 3 (PF-005); sin ejecución registrada en esta fase |
| 5 | Segundo plano (20 min, pantalla apagada) | **No ejecutada** | R | El FGS se probó con GPS simulado; «no acredita precisión, batería ni 20 minutos reales» |
| 6 | Batería ≤ 20 %/h | **No ejecutada** | — | Requiere equipo de referencia identificado y una hora de medición |
| 7 | Corredores cercanos (dos celulares) | **No ejecutada** | R | Presencia y match mutuo verificados con cuentas desechables por API (01/12/2026), no con dos teléfonos |
| 8 | Chat | **Pasa** (nivel servidor) | R | Con tres cuentas desechables, el tercero no lee el chat (01/12/2026). Pendiente en teléfonos |
| 9 | Bloqueo | **Pasa** (nivel servidor) | R | El bloqueo oculta mensaje y presencia (01/12/2026). Pendiente en teléfonos |
| 10 | Zonas | **No ejecutada** | R | Migración `…0004_zones.sql` sin aplicar al proyecto |
| 11 | Zonas: servidor y semana | **No ejecutada** | R | pgTAP local (`zones.test.sql`), sin cambio de semana real ni ataque a la nube |
| 12 | Dibujo (corazón, gato, casa) | **No ejecutada** | — | PF-019 en Backlog; el gateway ya valida 40–120 puntos (PF-012) |
| 13 | Plogging y reporte (5 fotos reales) | **No ejecutada** | R | Solo una inferencia con imagen sintética; faltan cinco fotos consentidas |
| 14 | Moderación (5 normales + 5 insultos) | **No ejecutada** | R | Verificado un mensaje real; M-4 exige 5/5 y 5/5 |
| 15 | Sin internet (ruta en modo avión) | **No ejecutada** | R | Perfil y almacenamiento sí se comprobaron en modo avión (PF-001); falta una ruta |
| 16 | IA caída (clave inválida) | **No ejecutada** | J | Respaldo cubierto por `AdvisorTest`; falta probarlo con el servidor y una clave inválida |
| 17 | Usuarios (5–10 personas, dos días) | **No ejecutada** | — | Ver encuesta en la sección 6 |
| 18 | Registro y login | **Pasa** (emuladores) | R | OTP real, sesión persistente y errores claros en API 26/35; aceptación en teléfono pendiente |
| 19 | Privacidad del perfil | **Pasa** | R | Auditoría de esquema de Supabase sin columnas de peso/estatura/edad/sexo (PF-001) |
| 20 | Parámetros configurables | **No ejecutada** | — | Catálogo editable de Integrante 3; falta la prueba de reinicio |
| 21 | Resumen diario (WorkManager) | **No ejecutada** | — | Sin evidencia de WorkManager en los registros |
| 22 | Límite de IA (41 llamadas) | **No ejecutada** | R | Extremo a extremo no ejecutado. Parcial: pgTAP deniega la 41.ª en `reserve_ai_call` y el script de backend prueba concurrencia |
| 23 | Permisos denegados | **No ejecutada** | R | Ubicación denegada comprobada en parte; faltan notificaciones y cámara |
| 24 | Borrar cuenta (con match y mensajes) | **No ejecutada** | R | Borrado de cuenta temporal confirmado; sin el escenario con match y mensajes |
| 25 | BLE | **No ejecutada** | — | PF-006 en Backlog |
| 26 | PDF sin conexión | **No ejecutada** | — | PF-016 en Backlog |
| 27 | Comida por foto | **No ejecutada** | — | PF-009 en Backlog; el catálogo local (PF-008) ya existe |
| 28 | Aclimatación (si se implementa) | **No ejecutada** | — | PF-017 opcional, Backlog |
| 29 | Ruta de menor esfuerzo (si se implementa) | **No ejecutada** | — | PF-018 opcional; hay un comparador de Integrante 3 sin aceptación |

Resumen: 29 casos · **Pasa 4** (8, 9, 18, 19; todos por registro previo, sin re-ejecutar) · **Falla 0** ·
**Bloqueada 0** · **No ejecutada 25**. Las fallas conocidas del repositorio se registran en `docs/VERIFICACION.md`
(p. ej. 9 pruebas de navegación fallan en API 36 por Espresso, no por un fallo funcional observado).

## 4. Métricas de aceptación (tabla 23)

| Métrica | Meta | Resultado | Estado |
|---|---|---|---|
| M-1 Distancia vs. recorrido real | ±5 % | Sin medición con recorrido conocido | No ejecutada |
| M-2 Huecos > 30 s en 20 min con pantalla apagada | 0 | Sin medición en teléfono | No ejecutada |
| M-3 Clasificación de 5 fotos reales | ≥ 4/5 | Sin fotos consentidas | No ejecutada |
| M-4 Moderación | 5/5 y 5/5 | Sin lote de prueba | No ejecutada |
| M-5 Ignorar no genera aviso | 0 avisos | Verificado solo a nivel de servidor | No ejecutada |
| M-6 Sin crash ante IA caída / sin internet / sin permisos | 0 | Sin ejecución en teléfono | No ejecutada |
| M-7 Límite de IA | 41.ª con error controlado | Solo SQL (pgTAP) | No ejecutada |
| M-8 Datos de salud en Supabase | 0 filas | Auditoría de esquema de PF-001 | **Pasa** (R) |
| M-9 Encuesta | ≥ 4,0/5 | Sin encuesta | No ejecutada |
| M-10 Pulso BLE | ≤ 5 lpm | PF-006 en Backlog | No ejecutada |
| M-11 PDF sin conexión | 100 % | PF-016 en Backlog | No ejecutada |
| M-12 Batería en una hora | ≤ 20 % | Sin equipo de referencia ni medición | No ejecutada |
| M-13 Celdas falsas aceptadas | 0 | pgTAP local; sin ataque a la nube | No ejecutada |

## 5. Matriz RF → ticket → prueba → resultado → artefacto/commit

Los artefactos son rutas del repositorio. «Commit»: lo anterior a esta fase está en `b8f5e69` o antes; **los cambios de
PF-004/008/012/020 no tienen commit**.

| RF | Ticket | Prueba(s) | Resultado | Artefacto | Commit |
|---|---|---|---|---|---|
| RF01 Perfil local | PF-001 | caso 19, M-8 | Pasa (R) | `docs/VERIFICACION.md`, `TICKETS.md` | anterior |
| RF02 Registro de actividad | PF-003 | casos 5, 6, 15; M-1, M-2, M-12 | No ejecutada | `ActivityRecordingService`, `docs/ACEPTACION_FISICA.md` | anterior |
| RF03 Pendiente y esfuerzo | **PF-004** | caso 1; `EffortModelTest` | JVM 19/19 (J); campo No ejecutada | `domain/EffortModel.kt`, `ui/EffortCard.kt`, `docs/PENDIENTE_ESFUERZO.md` | sin commit |
| RF04 Altitud, agua, UV | PF-005 (Integrante 3) | casos 3, 4, 20, 21 | No ejecutada | `modules/PaceFitIntegrante3Engines.kt` | anterior |
| RF05 Pulso BLE | PF-006 | caso 25; M-10 | No ejecutada (Backlog) | — | — |
| RF06 Transporte | PF-007 | `LocalFeaturesTest`; campo | Unitaria (R); campo No ejecutada | `domain/LocalFeatures.kt` | anterior |
| RF07 Comidas | **PF-008** (PF-009 foto) | caso 27; `NutritionTest` | JVM 16/16 (J); Room y UI sin compilar | `domain/Nutrition.kt`, `domain/FoodCatalogData.kt`, `data/FoodRepository.kt`, `ui/NutritionScreens.kt`, `docs/ALIMENTOS_FUENTES.md` | sin commit |
| RF08 Asesor IA | **PF-012** | casos 16, 22; M-6, M-7; `AdvisorTest`, `test-ai-tasks.mjs` | JVM 14/14 (J); Node/Deno e instrumentadas No ejecutadas | `domain/Advisor.kt`, `data/AdvisorRepository.kt`, `ui/AdvisorScreens.kt`, `supabase/functions/_shared/ai_tasks.ts`, `ai-gateway/index.ts` | sin commit |
| RF09 Aclimatación | PF-017 | caso 28 | No ejecutada (opcional) | — | — |
| RF10 Menor esfuerzo | PF-018 | caso 29 | No ejecutada (opcional) | `modules/…Engines.kt` (comparador) | anterior |
| RF11 PDF | PF-016 | caso 26; M-11 | No ejecutada (Backlog) | — | — |
| RF12 Zonas | PF-014 | casos 10, 11; M-13 | No ejecutada | `supabase/migrations/202611300004_zones.sql` | anterior |
| RF13 Comunidad | PF-013 | casos 7, 8, 9, 14; M-4, M-5 | 8 y 9 Pasa a nivel servidor (R); resto No ejecutada | `supabase/migrations/202611300002_social.sql` | anterior |
| RF14 Ciudad | PF-015 | casos 13; M-3 | No ejecutada | `ui/CityScreens.kt`, `supabase/functions/city-submit` | anterior |
| RF15 Dibujo GPS | PF-019 | caso 12 | No ejecutada (opcional; solo contrato de gateway) | `ai_tasks.ts` (`draw`) | sin commit |
| RF16 Cuenta y borrado | PF-010/011 | casos 18, 24 | 18 Pasa en emuladores (R); 24 No ejecutada | `docs/VERIFICACION.md` | anterior |

## 6. Encuesta de usuarios (caso 17, M-9)

Preparar con **5 a 10 personas** que usen la app dos días. Resultados reales en el anexo C del informe. Estado actual:
**sin respuestas**. No se rellenan cifras de muestra ni se presenta como estudio clínico: la muestra es pequeña.

Preguntas (escala 1 = muy mal … 5 = muy bien, más un campo de texto):

1. Facilidad de uso de la app.
2. Utilidad del consejo de agua.
3. Motivación para caminar o correr.
4. Sensación de seguridad en el módulo social.
5. Sugerencias y problemas encontrados (texto libre).

| Participante | Fecha | Teléfono / Android | P1 | P2 | P3 | P4 | Sugerencias |
|---|---|---|---|---|---|---|---|
| *(vacío: completar solo con respuestas reales)* | | | | | | | |

Promedio y n se calculan al terminar; meta M-9 ≥ 4,0/5. Anotar consentimiento informado y que no se recogen datos
personales de salud. Sin validación clínica de ningún valor.

## 7. Tablero Kanban real (anexo F)

La herramienta, responsables y accesos los confirma el equipo. Configuración exigida por el informe:

| Columna | Límite | Entrada | Salida |
|---|---|---|---|
| Backlog | sin límite | necesidad registrada y priorizada | cumple DoR y hay capacidad |
| To Do | 5 (cola) | criterio, responsable, tamaño y dependencias definidos | alguien lo toma y hay espacio en Análisis |
| Análisis | 2 | tarjeta con responsable | requerimiento, diseño, parámetros y prueba definidos |
| Desarrollo | 3 | análisis concluido | integrado, compila, pruebas previstas/ejecutadas |
| Testing | 2 | desarrollo terminado y versión identificable | criterios verificados y evidencia |
| Despliegue | 1 | testing aprobado, paquete listo | instalado en el entorno, comprobado y con plan de reversión |
| Done | sin límite | DoD cumplida | cierre comunicado y archivado |

WIP activo máximo: 8 (2 + 3 + 2 + 1). Estado de esta fase en el tablero (proponer, el equipo ratifica):
PF-004, PF-008 y PF-012 → **Testing no puede iniciar** hasta compilar con el SDK (I-01); PF-020 → Desarrollo.

**Plantilla de acta de replenishment/retrospectiva**: fecha · asistentes · tarjetas aceptadas · responsable · fecha
objetivo · bloqueos · acuerdos. **Métricas** (una fila por semana, datos del tablero real):

| Semana | Throughput | Lead time | Cycle time | WIP máx. | Bloqueos | Mejora / responsable |
|---|---|---|---|---|---|---|
| Pendiente de medición | — | — | — | — | — | Completar tras la primera semana con tablero real |

Exportaciones pendientes de generar desde la herramienta real: URL y captura con siete columnas, CSV de tarjetas,
CFD o registro manual, actas.

## 8. Verificación pendiente (checklist para la máquina con Android Studio)

- [ ] `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest` en verde.
- [ ] Subir `app/schemas/com.pacefit.ai.data.HealthDatabase/7.json` generado.
- [ ] Emulador desechable: `FoodStorageTest`, `AdvisorStorageTest`, `LocalStorageTest` (migración 6→7).
- [ ] `node --experimental-strip-types --test scripts/test-ai-gateway.mjs scripts/test-ai-tasks.mjs` y `deno check`.
- [ ] Con autorización: desplegar `ai-gateway` y probar la llamada 41, entradas malformadas y revisión de payloads
      contra el proyecto Free; sin reintentos de pago ni cambios de facturación.
- [ ] Actualizar `docs/VERIFICACION.md` con resultados reales y el SHA-256 del APK.
