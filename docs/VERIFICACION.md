# Verificación — PF-020

## Comandos reproducibles

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug
```

## Pruebas unitarias incluidas

- `EffortCalculatorTest`: Tobler, Minetti, clamp, rutas plana/subida/bajada, masa 0, precisión 0, precisión, carrera pendiente.
- `NutritionScaleTest`: escalado de porciones, catálogo 50–100, fuentes presentes.

## Dispositivos

| Entorno | API | Qué se comprobó | Fecha | Resultado |
|---------|-----|-----------------|-------|-----------|
| Emulador / físico | — | Pendiente de ejecución por el equipo | — | No ejecutada |

Registrar aquí tras instalar el APK:

1. Inicio muestra 4 módulos.
2. Esfuerzo: detalle y comparación plana vs subida (más kcal en subida).
3. Nutrición: buscar, añadir, historial, eliminar; datos tras reinicio.
4. Asesor: mensaje demo marcado.
5. Rotación no pierde el formulario de añadir comida durante la vida del proceso.
6. Airplane mode: nutrición y esfuerzo OK; asesor muestra respaldo.

## APK

Si la compilación en este entorno no fue posible (sin SDK Android completo), el APK no se incluye como artefacto ficticio. Generarlo localmente con `assembleDebug` y copiarlo a `entregables/app-debug.apk`.

## Integridad

No se afirman pruebas en dispositivo real ni métricas de batería/GPS sin ejecución. Los parámetros de carrera quedan explícitamente pendientes de validación.
