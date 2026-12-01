# Instalación — PaceFit AI

## 1. Abrir en Android Studio

1. File → Open → seleccionar la carpeta `PaceFit_AI`.
2. Esperar sincronización de Gradle.
3. Si falta el wrapper: Terminal → `gradle wrapper --gradle-version 8.5`.

## 2. Compilar

```bash
./gradlew assembleDebug
```

Salida esperada: `BUILD SUCCESSFUL`. APK en:

`app/build/outputs/apk/debug/app-debug.apk`

## 3. Probar en emulador o dispositivo

- Crear AVD API 26+ (recomendado API 30–34).
- Run ▶ o `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

## 4. Pruebas unitarias

```bash
./gradlew testDebugUnitTest
```

Cubre Tobler, Minetti, límites de pendiente, comparación plana vs subida, escalado de porciones y tamaño del catálogo.

## 5. Lint

```bash
./gradlew lintDebug
```

## 6. Primer uso

1. **Inicio** → tarjetas de los cuatro módulos.
2. **Esfuerzo** → elegir ruta de prueba, ver resultados; comparar plana vs subida.
3. **Nutrición** → buscar alimentos, añadir comida, historial (persiste tras cerrar).
4. **Asesor** → modo demo por defecto; mensajes marcados como demostración.
5. **Ajustes** → alternar demo / URL Supabase.

## 7. Sin Internet

Esfuerzo y nutrición funcionan offline. El asesor muestra respaldo o respuestas demo.
