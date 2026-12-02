# PaceFit AI

Android en español · **0.3.0-beta.5 + PF-013/PF-014 local** · rama `integrante-1-ronald`.
Fuente: [`recursos/PaceFit_AI_informe_final_Kanban.docx`](recursos/PaceFit_AI_informe_final_Kanban.docx).

Instalación, demostración y criterios de cierre de los cuatro tickets:
**[Entrega de fase del Integrante 4](ESTADO_ENTREGA.md)**.

## Una interfaz, seis espacios

La revisión UX beta3 prioriza tareas: mapa visible antes de grabar, **Mi ubicación** con
precisión real, controles de grabación separados del historial, registro de lugares
tocando el mapa y un perfil con salud/cuenta/privacidad diferenciadas. No confunde una
ciudad predeterminada o una ruta histórica con tu posición. [Guía UX](docs/UX.md).
En beta4, los mapas se pueden ampliar, el nombre y la foto se editan en Perfil, y el
correo de la sesión se muestra solo en Cuenta.
En beta3, la compilación, 44 unitarias y 28 instrumentadas en cada Android 8 y 15 aprobaron
con el mismo APK (`6826c97f…`). Se revisaron capturas reales de las cuatro secciones/Cuenta,
el punto de ubicación, fuente al 200 % y avisos de permisos, GPS desactivado y falta de Internet.
Esto no sustituye la aceptación en teléfonos ni una prueba de usabilidad con personas.
Los resultados beta2 de abajo son históricos.

La integración local PF-013 añade la entrada **Social** entre Actividad y Ciudad:
presencia opt-in solo durante actividad, corredores a 1500 m con coordenadas redondeadas,
solicitudes, matches, bloqueo bidireccional y chat con moderación determinista + IA `moderate`
en servidor. PF-014 añade **Zonas y ranking** desde Inicio, con metros agregados por celda.
Las migraciones `202611300004_zones.sql`, `202611300002_social.sql` y
`202611300003_social_ai_moderation.sql` y sus pruebas pgTAP están validadas en Supabase local;
Social y su función de chat ya están desplegados en Supabase Free. Zonas, la prueba
con dos dispositivos y la aceptación física siguen pendientes. No se marcan
PF-013 ni PF-014 como Done. La compilación actual aprobó 49 unitarias, Lint sin errores y el APK
de pruebas. En el emulador API 36 se abrieron Inicio y Social; 22 instrumentadas pasaron, 1 cloud
se omitió y 9 de navegación fallaron por una incompatibilidad de Espresso con API 36
(`InputManager.getInstance`), no por un fallo funcional observado.

La edición visual sigue el kit local `recursos/estetica`: fondo burdeos oscuro, coral,
tarjetas con degradado, controles redondeados e ilustración nativa decorativa.
Se mantienen las seis secciones reales; las 36 vistas y métricas ficticias del prototipo
no se presentan como funcionalidades. Detalle: [`docs/ESTETICA.md`](docs/ESTETICA.md).

- **Inicio:** resumen de tus registros y acceso para retomar una actividad sin finalizar.
- **Actividad:** iniciar, pausar, continuar y finalizar; notificación de grabación, GPS con pantalla
  apagada, pasos/barómetro opcionales, mapa, historial y detalle. Rutas en SQLite, no en Supabase.
  Los segmentos vehículo/no determinado se conservan y no suman metros deportivos.
  El detector combina velocidad, pasos disponibles y actividad indicada por el usuario; no equivale
  a reconocimiento automático validado en campo.
- **Social:** comunidad opt-in con presencia aproximada solo durante actividad. Permite seguir,
  aceptar/ignorar solicitudes, crear matches mutuos, bloquear y conversar con moderación en servidor.
  No comparte salud, rutas ni coordenadas exactas.
- **Ciudad:** mapa de consulta y registros propios. Alta guiada:
  foto → clasificación manual o sugerencia automática corregible → ubicación → guardado.
  La IA es opcional y su autorización se recuerda para esa cuenta en el teléfono.
  Las fotos se guardan sin EXIF y solo se publican con autorización.
- **Comunidad:** publicaciones compartidas en mapa o lista con sus detalles. Se consulta con
  una cuenta y un nombre de perfil; los puntos publicados los calcula el servidor.
- **Perfil:** nombre, foto y visibilidad en **Editar perfil**. El perfil de salud es privado
  y el correo y la seguridad se gestionan en **Cuenta**. Privacidad y datos está en **Ajustes**.

Los formularios de plogging e incidencias no comparten borradores. Los historiales muestran
resultados progresivamente sin truncar los totales a las primeras 50/200 filas.
Se mantienen los datos existentes mediante migraciones Room 1→2→3→4→5→6, sin reiniciar la base.

## Estado real

El código Android y el backend están implementados. El backend local pasó pruebas reales de
Auth/RLS/Storage/Edge Functions con tres usuarios, incluida cuota concurrente de IA y borrado de cuenta.
El **25/11/2026** también se creó y desplegó el proyecto exclusivo **PaceFit AI** en Supabase,
**plan Free**, región São Paulo, sin modificar los otros proyectos del usuario.
En el despliegue inicial aprobaron **27 comprobaciones HTTPS** contra el servidor cloud,
con cuentas desechables. Beta4 incorporó la migración y la función de fotos de perfil.
La integración anterior se probó contra ese servidor desde Android 8 y 15.
La revisión UX beta3 recompiló correctamente: 44 unitarias y Lint sin errores
(19 advertencias). Las 28 instrumentadas aprobaron en cada API 26 y 35 sobre el mismo APK,
con borrado real de la cuenta de prueba verificado en el servidor.
Las migraciones de zonas PF-014 y sociales PF-013 están preparadas en el repositorio,
sin aplicar aún al proyecto cloud. La implementación local de PF-014 añade 5 unitarias de
política de zonas (49 en total) y 3 instrumentadas de cola, compiladas pero todavía sin
ejecutar; no se acredita aún la aceptación de zonas.
La URL y clave pública están configuradas localmente, nunca la clave de servidor.
El **27/11/2026** se conectaron la clave y el modelo Gemini privadamente al servidor;
su presencia se verificó sin mostrar valores.
El gateway actualizado distingue errores seguros y valida respuestas estructuradas.
La prueba controlada posterior recibió **503 `UNAVAILABLE` de Google**:
3.8 no respondió. Se seleccionó manualmente **3.6 Flash**, disponible para la clave y
compatible con cuota gratuita; una inferencia sintética real aprobó. La clave no cambió,
no se activaron pagos ni se reenviaron automáticamente las fotos del usuario.
**Pendientes: inferencia real con cinco fotos y aceptación en teléfonos físicos.**
SMTP Gmail y la confirmación por código en Cuenta pasaron sus pruebas; además, el usuario recibió
un correo real y completó OTP, renovación/cierre y limpieza de cuenta mediante el asistente
de escritorio. Falta completar ese recorrido desde un teléfono físico.
La confirmación de correo
sigue activada; no se desactiva para aparentar un registro funcional.
Sin configuración, Cuenta dice «Servidor sin conectar»: no inventa sesiones, mapas compartidos ni IA.
El perfil, las rutas y los registros urbanos privados funcionan sin cuenta.

Las pruebas de campo GPS y la aceptación del flujo Android con correo/fotografías reales requieren
participación con teléfonos físicos.
La heurística de transporte no es una clasificación clínicamente validada ni demuestra
una recogida real. No se afirma «100 % verificado» por compilar.
Evidencia, comandos y pendientes: [`docs/VERIFICACION.md`](docs/VERIFICACION.md).

Alcance: **PF-001, PF-007, PF-011 y PF-015**, con dependencias necesarias de PF-003/010
y únicamente la tarea de fotografía de PF-012. No se implementan BLE, comidas, asesor semanal,
chat, zonas competitivas, PDF, aclimatación ni dibujo. [`TICKETS.md`](TICKETS.md) conserva los
requisitos originales y distingue desarrollo, pruebas y despliegue.

## Compilar e instalar

JDK **21**, SDK **36**, min API **26**, target **35**, Gradle **8.13**, AGP **8.13.0**,
Kotlin **2.2.10**, bytecode Java **17**.
Abrir esta carpeta como proyecto, **no `C:\Users\DIAZ`**. `local.properties` es local y no se versiona.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest
adb install -r "app/build/outputs/apk/debug/app-debug.apk"
```

Linux/macOS: sustituir `.\gradlew.bat` por `./gradlew`.
APK: **`app/build/outputs/apk/debug/app-debug.apk`**, firma debug para desarrollo, no Play Store.

## Activar cuentas, publicación e IA

Guía completa: **[`docs/SERVIDOR.md`](docs/SERVIDOR.md)**.

El proyecto del propietario ya está desplegado. Para otra instalación:
1. Crear un proyecto Supabase y aplicar `supabase/migrations`.
2. Desplegar las Edge Functions (incluida `social-message`); configurar SMTP manteniendo la confirmación por correo.
3. Configurar `SUPABASE_URL` HTTPS y `SUPABASE_ANON_KEY` pública en `local.properties` y recompilar.
4. Guardar `GEMINI_API_KEY` y `GEMINI_MODEL` **solo en los secretos del servidor**.

Nunca poner `service_role`/claves Gemini en Android ni enviarlas por chat.
La app rechaza HTTP y certificados no confiables. Para el backend local HTTP se ofrece una
prueba Node; integrar Android local exige un proxy HTTPS válido o un proyecto HTTPS de desarrollo.

```powershell
npx --yes supabase start
npx --yes supabase migration up
npx --yes supabase test db
# Otra terminal:
npx --yes supabase functions serve --env-file .env.example
# Con las funciones sirviendo:
node scripts/test-backend.mjs
```

Docker Desktop y Node/npm necesarios solo para el backend local.

## SQLite, directorios y pruebas Android

Las tablas internas se consultan desde **Android Studio → App Inspection → Database Inspector**.
Esquema, rutas, migraciones y consultas: [`docs/SQLITE.md`](docs/SQLITE.md).

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

Usar un **emulador de pruebas sin datos personales**: Gradle puede desinstalar la aplicación
y borrar sus datos al terminar. Compilar las pruebas no equivale a ejecutarlas.
El runner instrumentado usa una base, directorio y sesión de prueba separados, no los registros
de producción. La prueba FGS usa GPS simulado y no reemplaza caminar/correr/viajar con teléfono real.

Verificación del 25/11/2026: **32 unitarias**, **24 instrumentadas en cada API 26 y 35**
con el APK conectado a Supabase real, **34 pruebas SQL** y **27 comprobaciones HTTP locales**,
además de **27 comprobaciones HTTPS cloud**, aprobadas. Lint: **0 errores y 17 advertencias**.
La prueba Android cloud requiere la cuenta desechable del controlador descrito en
`docs/SERVIDOR.md`; sin ese fixture se omite, no se cuenta como aprobada.
El caso cloud rechaza un código incorrecto y acepta uno generado por Auth para la cuenta de
prueba. Esto comprueba la verificación OTP, no la entrega de un mensaje por Gmail.
Resultados, APK y límites en `docs/VERIFICACION.md`.
La revalidación posterior ejecutó de nuevo las 24 instrumentadas en cada API sobre el APK
local anterior `a4e74835…`, con hashes iguales antes/después y borrado de la cuenta de prueba
verificado también en el servidor. No invocó Gradle ni repitió unitarias/Lint: los 32/0/17
son los últimos informes guardados de esas tareas. Véanse el SHA vigente y las etapas en
[`ESTADO_ENTREGA.md`](ESTADO_ENTREGA.md).
La segunda prueba de correo real aprobó: recepción por el usuario, OTP público,
renovación/cierre de sesión y eliminación verificada de su cuenta desechable, sin OTP administrativo.
Registro sin datos sensibles en `app/build/verification/email-delivery/`; cliente de escritorio,
no una prueba de la UI Android en teléfono.
Guía para el GPS y otras pruebas físicas: [`docs/ACEPTACION_FISICA.md`](docs/ACEPTACION_FISICA.md).

Las herramientas posteriores aprobaron **83 pruebas Python**, **16 pruebas Node del gateway**
(Google simulado) y tipos Deno en las cinco Edge Functions (cuatro desplegadas y la nueva
`social-message`). La regresión HTTPS de Ciudad
comprobó foto preexistente intacta, publicación idempotente y puntos sin duplicar. También aprobaron un ensayo real de
respaldo cifrado/restauración de aplicación en PostgreSQL aislado, excluyendo una
cuenta realmente eliminada. La tarea limitada del usuario actual está instalada
(03:00 + inicio de sesión) y aprobó una captura completa/purga real, resultado Windows 0.
No restaura producción/Auth/PITR ni garantiza retención con el PC apagado o sin sesión:
[`docs/RESPALDOS.md`](docs/RESPALDOS.md).
Hay un analizador SQLite de tiempos GPS y un asistente privado de cinco fotos Gemini;
ni los datos sintéticos ni las pruebas offline acreditan campo/inferencia.
La conexión de un teléfono personal no autoriza instalar, borrar o instrumentar sus datos;
esa aceptación física permanece pendiente.

## Privacidad

- Peso, talla, edad, sexo y rutas completas no se envían a Supabase/Gemini.
- Fotos urbanas solo se publican con consentimiento; la sugerencia IA tiene consentimiento separado.
- Las fotos se recomprimen sin EXIF en `files/pacefit/photos/{plogging,reports}`.
- Sesión de cuenta cifrada mediante Android Keystore; Room **no** añade cifrado propio.
- Sin analítica, cámara, almacenamiento amplio ni `ACCESS_BACKGROUND_LOCATION`.
  Ubicación/pasos/notificaciones se solicitan al iniciar sus funciones; el perfil no los necesita.
- Grabación FGS iniciada desde la app visible, con notificación; no se reinicia GPS automáticamente
  tras muerte del proceso. La actividad se recupera como interrumpida.
- Backup y transferencia Android siguen excluidos. Sin promesa de borrado forense ni de originales
  del selector. El operador cloud debe demostrar retención de respaldos ≤30 días.
- OpenStreetMap recibe solicitudes de teselas/IP/área visible; no se prometen mapas offline.

## Estructura

`domain/`: validación y detector · `data/`: Room, migraciones, directorios, repositorios, FGS y cliente
HTTPS · `ui/`: Navigation Compose/pantallas/ViewModels · `supabase/`: SQL/RLS/Storage/Edge Functions
y pgTAP · `scripts/`: integración local/cloud, administración e ingreso privado de configuración.

Repositorio independiente: <https://github.com/JOSEALEJANDRODIAZALI88/PROY-DISPOSITIVOS-2>.
La actualización visual `0.3.0-beta.2` está publicada en
[`integrante-4-diaz`](https://github.com/JOSEALEJANDRODIAZALI88/PROY-DISPOSITIVOS-2/tree/integrante-4-diaz),
con el historial funcional `0.3.0-beta.1` y `0.2.0-local.1` conservado. No cambiar el remoto del repositorio padre ni
sobrescribir `main` o `primera-version`. La publicación no implica cerrar los pendientes de aceptación.
La revisión UX `0.3.0-beta.3` todavía es local; no se ha publicado una nueva actualización.
