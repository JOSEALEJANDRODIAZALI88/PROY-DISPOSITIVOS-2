# Integrante 3 — PF-002, PF-005, PF-013 y PF-018

## Resumen de integración y estética

Esta entrega implementa los cuatro tickets asignados al Integrante 3 sobre la base Android del proyecto (`PaceFitRoot`, `ProfileViewModel` y Room `pacefit-health.db` versión 2 con `MIGRATION_1_2`) y adopta el sistema visual oficial **PaceFit v2** (`ui/theme/PaceFitTheme.kt` y `ui/components/PaceButtons.kt`), alineado con `recursos/estetica/PaceFit_Studio.html` y con la rama del Integrante 4.

Dentro de la cuarta entrada de la barra inferior (**Integrante 3**) la interfaz se organiza en cuatro pestañas orientadas al usuario final: **Hoy**, **Rutas**, **Social** y **Ajustes**.

## Archivos implementados / modificados

- `app/src/main/AndroidManifest.xml`: permisos de ubicación (`ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`) y red (`INTERNET`, `ACCESS_NETWORK_STATE`).
- `app/src/main/java/com/pacefit/ai/ui/theme/PaceFitTheme.kt`: tokens de color, tipografía y formas PaceFit v2.
- `app/src/main/java/com/pacefit/ai/ui/components/PaceButtons.kt`: `PaceButton`, `PaceOutlinedButton` y `PaceFilterChip` (altura mínima táctil 48 dp).
- `app/src/main/java/com/pacefit/ai/modules/DeviceEnvironmentHelper.kt`: gestión de permisos en tiempo de ejecución, lectura puntual de GPS + barómetro (`Sensor.TYPE_PRESSURE`) y proveedor online `OpenMeteoUvProvider` (implementa `UvProvider`) con respaldo offline automático.
- `app/src/main/java/com/pacefit/ai/modules/PaceFitIntegrante3Engines.kt`: catálogo por defecto (`ParameterCatalogDefaults`), motor de hidratación/UV/TMB (`DailyHealthEngine`, `LaPazUvEstimator`), almacenamiento local de lugares guardados (`SavedPlacesStorage`), circuitos recomendados de La Paz y El Alto (`LaPazRecommendedRoutes`), comparador de rutas (`LaPazStreetGraphProvider` implementando `StreetGraphProvider`) y vista previa local de comunidad (`LocalPreviewSocialRepository` implementando `SocialRepository`).
- `app/src/main/java/com/pacefit/ai/ui/PaceFitRoutesMap.kt`: componente nativo `osmdroid` (OpenStreetMap) con filtro nocturno, atribución, manejo de gestos táctiles y pulsación larga para guardar puntos.
- `app/src/main/java/com/pacefit/ai/ui/Integrante3Screen.kt` y `PaceFitUi.kt`: pantallas del módulo con la estética PaceFit v2.
- `app/src/test/java/com/pacefit/ai/modules/Integrante3EnginesTest.kt`: pruebas unitarias de los cuatro tickets.

## Detalle por ticket

### PF-002 — Catálogo de parámetros y fuentes (pestaña Ajustes)

- Precarga 11 parámetros del Anexo A en Room (`pace_parameters`) con nombre, valor numérico, unidad, fuente bibliográfica y estado (`RESPALDADO`, `PROVISIONAL`, `REFERENCIA`, `DISENO`).
- Permite filtrar por categoría (*Hidratación*, *Radiación UV*, *Calorías*, *Social*), consultar la fuente, editar, añadir parámetros propios y restaurar los valores base.
- Cualquier cambio persiste en Room y recalcula inmediatamente los valores de **Hoy** sin modificar código.

### PF-005 — Altitud, hidratación, UV y resumen diario (pestaña Hoy)

- Solicita permiso de ubicación de forma explícita y recuperable; si se deniega, explica qué se pierde, ofrece acceso a *Ajustes* del sistema y permite continuar en modo manual.
- Lee altitud real combinando GPS y barómetro físico cuando el dispositivo dispone de sensor de presión, avisando transparentemente cuando solo se dispone de GPS.
- Consulta clima e índice UV real mediante Open-Meteo (gratuito, sin clave ni tarjeta) y cae automáticamente al estimador solar offline de La Paz/El Alto (ángulo cenital + ozono + incremento OMS por altitud) cuando no hay conexión.
- Calcula meta diaria de hidratación (peso × base + extra sobre 2.500 m + actividad + factor solar), avisa sobre reposición de electrolitos a partir de 60 min de actividad, estima calorías basales con Mifflin-St Jeor y registra consumos de agua en Room (`water_logs`).
- Toda cifra se etiqueta como estimación orientativa y no como diagnóstico ni prescripción médica.

### PF-018 — Ruta de menor esfuerzo (pestaña Rutas)

- Mapa interactivo con **OpenStreetMap (`osmdroid`)** adaptado con filtro visual nocturno.
- **Cerca y recomendadas:** permite guardar múltiples puntos propios (*Mi casa*, *Casa tía*, *Trabajo*, etc.) mediante GPS o manteniendo presionado el mapa, generando circuitos locales y mostrando rutas recomendadas de La Paz y El Alto (incluyendo **Parque Urbano Central**, El Prado, Av. del Poeta, Miraflores, Sopocachi, Costanera Zona Sur y Av. Panorámica en El Alto) con filtro por *Caminar*, *Trotar* y *Correr*.
- **Comparar A → B:** utiliza Dijkstra sobre la zona de prueba junto con Tobler (tiempo) y Minetti (energía, pendiente recortada a `[-0.45, 0.45]`) para comparar **Ruta más suave** frente a **Ruta más corta**, aceptando cualquier punto guardado o la ubicación actual exacta como origen o destino, con gráfico de perfil de elevación e indicador de subida/bajada. Declara explícitamente que no refleja escalinatas.

### PF-013 — Corredores, solicitudes, chat y bloqueo (pestaña Social)

- Implementa el flujo completo sobre el contrato `SocialRepository` de `ModuleContracts.kt`: visibilidad *opt-in* con celda redondeada a 3 decimales (~100 m) y expiración automática de 60 s, lista de cercanos, envío de solicitudes, aceptar (crea match), ignorar (silencioso y excluye al usuario), chat con saludos rápidos y filtro básico de moderación, reporte y bloqueo con confirmación que elimina match, mensajes y visibilidad.
- Estado de integración: opera en **modo vista previa local** (`LocalPreviewSocialRepository`) hasta conectar las tablas sociales (`runner_live`, `follows`, `matches`, `messages`, `blocks`) y políticas RLS en el proyecto Supabase compartido con PF-010 y PF-011.

## Puntos pendientes de integración grupal

- **PF-003 / PF-004 → PF-005:** reemplazar el selector manual de minutos de actividad por el consumo real de actividades guardadas y persistir la entidad `DailySummary` (7 días) para PF-012 cuando se unifique el esquema Room con la rama del Integrante 4 (versión 3).
- **PF-010 / PF-011 → PF-013:** inyectar el adaptador Supabase + RLS implementando `SocialRepository` en lugar de `LocalPreviewSocialRepository`.

## Verificación

Ejecutar desde la raíz del proyecto:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug