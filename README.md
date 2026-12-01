# PaceFit AI — PF-004 · PF-008 · PF-012 · PF-020

Aplicación Android de orientación de esfuerzo (pendiente) y nutrición local para el contexto de La Paz, con gateway de IA seguro.

**No es un dispositivo médico.** Los resultados son estimaciones.

## Tickets implementados

| Ticket | Descripción |
|--------|-------------|
| **PF-004** | Pendiente y esfuerzo: Tobler (tiempo), Minetti caminar (energía), suavizado 30 m, límites ±0,45, comparación de rutas |
| **PF-008** | Comidas y alimentos: catálogo local 50–100 ítems con fuente, Room, porciones, historial |
| **PF-012** | Gateway y asesor: contrato `{task,payload}` → `{ok,data}`, 6 tareas, límite 40/h, modo demo local |
| **PF-020** | Validación y entrega: pruebas unitarias, matriz, documentación, estructura reproducible |

## Requisitos

- Android Studio Hedgehog o superior (o compatible con AGP 8.2)
- JDK 17
- Android SDK 34, minSdk 26
- (Opcional) cuenta Supabase para el gateway real

## Compilar e instalar

```bash
# Desde la raíz del proyecto
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug

# Windows
gradlew.bat assembleDebug
gradlew.bat testDebugUnitTest
```

APK de depuración: `app/build/outputs/apk/debug/app-debug.apk`

Si el wrapper no está generado:

```bash
gradle wrapper --gradle-version 8.5
```

## Modo demo vs real (IA)

Por defecto la app usa **modo demostración local**: respuestas simuladas claramente marcadas, sin llamadas de red al modelo.

Para modo real:

1. Desplegar `supabase/functions/ai-gateway`
2. Ejecutar `supabase/migrations/001_ai_usage.sql`
3. `supabase secrets set GEMINI_API_KEY=...`
4. En Ajustes de la app: desactivar demo, pegar URL del proyecto y anon key pública

**La clave del modelo nunca va en el APK ni en Git.**

## Estructura

```
PaceFit_AI/
├── app/src/main/java/com/pacefit/ai/
│   ├── presentation/   # Compose UI
│   ├── domain/         # Modelos y EffortCalculator
│   ├── data/           # Repositorios y catálogos
│   ├── database/       # Room
│   ├── network/        # AiGateway
│   └── core/
├── app/src/test/       # JUnit (Tobler, Minetti, porciones)
├── supabase/           # Edge Function + migración
└── docs/               # Instalación, arquitectura, matriz de pruebas
```

## Documentación

- [INSTALACION.md](docs/INSTALACION.md)
- [ARQUITECTURA.md](docs/ARQUITECTURA.md)
- [VERIFICACION.md](docs/VERIFICACION.md)
- [MATRIZ_PRUEBAS.md](docs/MATRIZ_PRUEBAS.md)
- [CONFIGURACION_SUPABASE.md](docs/CONFIGURACION_SUPABASE.md)
- [FUENTES_NUTRICIONALES.md](docs/FUENTES_NUTRICIONALES.md)

## Licencia académica

Proyecto académico Universidad Mayor de San Andrés — INF-254. Uso conforme a las políticas de la materia.
