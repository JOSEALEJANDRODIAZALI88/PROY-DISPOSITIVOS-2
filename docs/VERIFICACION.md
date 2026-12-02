# PaceFit AI — Registro de verificación

## Zonas desplegadas y verificadas sin confiar en el cliente — 02/12/2026

Alcance autorizado: corregir los dos pendientes de la entrega anterior en `primera-version`
(rama renombrada después a `main`) y limitarse a PF-001/007/011/015 y sus dependencias
PF-003/010/012 ya autorizadas.

- Migración `202611300004_zones.sql` **aplicada** al proyecto Free autorizado
  `ymfypllkcrqwfwihqzpf`. El `db push --dry-run` previo listó únicamente esa migración y
  `--skip-vault` evitó reescribir secretos. No se activó facturación ni se creó otro proyecto.
- La RPC anterior que aceptaba metros y usuario desde el cliente fue sustituida por
  `submit_zone_leg(cell, deltaLat, deltaLng, startedMs, durationMs, requestId)`. El servidor
  deriva la celda de 0,001°, calcula los metros, rechaza velocidades superiores a ~10 m/s,
  rechaza solapamientos, ignora tramos de semanas anteriores y firma el dueño con `auth.uid()`.
- La cola Room guarda `owner`, `duration`, `deltaLat` y `deltaLng`; la migración 9→10 deja las
  filas antiguas sin dueño y **nunca se suben**. La pestaña Zonas solo lee el ranking: los
  tramos se envían con la acción explícita **Compartir mis tramos** y solo para la cuenta
  activa. Esto impide reutilizar tramos de una sesión cerrada o de otra cuenta.
- Dos cuentas desechables en el proyecto hosted: 50 m acreditados **por el servidor** en la
  misma celda, reintento con el mismo `requestId` idempotente y empate visible como disputa
  para ambos líderes. Los datos de prueba se eliminaron por UUID y la verificación SQL
  posterior confirmó que no quedaron filas.
- `supabase/tests/zones.test.sql` reescrito para la nueva RPC: **21 de 21 pgTAP aprobadas** en
  un contenedor `public.ecr.aws/supabase/postgres:17.12.0.002` aislado, incluidos anónimo,
  inserción/actualización directas, ledger privado, solapamiento, semana anterior y empate.
- Ensayo de la migración dentro de una transacción `begin … rollback` sobre el proyecto
  autorizado: aprobado, sin dejar objetos.
- Android: **138 pruebas unitarias**, 0 fallos y 0 omisiones; lint **0 errores y 31 avisos**.
  **14 pruebas instrumentadas** (`ZoneStorageTest` y `LocalStorageTest`) aprobadas en el
  emulador propio API 35, incluida la migración 9→10 con tramos heredados sin reclamar.
  El primer intento instrumentado abortó con `Process crashed`; dos ejecuciones posteriores
  limpias dieron `OK (14 tests)` y se registra aquí por transparencia.
- APK `0.3.0-beta.3`, **20.882.690 bytes**, SHA-256
  `a322660f38eef5c18bed5a508190fed5a557a80bde80bfa31ca17287bbff216b`; APK de pruebas
  `c5e2a73ac2dfbeb5096fcd6b6709f3cf526ad3e74ceb27bfba503a5886c33b9c`.

La pila local completa de `supabase start` sigue sin arrancar porque la CLI solicita una
etiqueta PostgREST inexistente (`v17.1`); no se sustituyó por una imagen distinta ni se dio por
aprobada. La verificación equivalente se ejecutó sobre el proyecto autorizado real (PostgREST,
GoTrue y RLS incluidos), que es más estricta que la pila local. Backup de datos de aplicación
creado con DPAPI antes de los cambios; sigue sin cubrir Auth/PITR ni recuperación completa.
No se marca PF-014 como Done: faltan dos dispositivos reales en campo y aceptación física.

## Búsqueda por nombre en `segunda-version-con-supabase` — 02/12/2026

- La entrada Social de Integrante 3 abre el Social conectado a Supabase.
- Migración `202612020001_public_profile_search.sql` aplicada al proyecto Free.
  Con dos cuentas desechables se verificaron coincidencias sin distinguir
  mayúsculas, exclusión de perfiles privados, de la propia cuenta y de bloqueos,
  y tratamiento literal de `%` y `_`. Se eliminaron ambas cuentas.
- Se aplicó únicamente la migración del buscador; Zonas continúa sin desplegar.
- Compilación y APK de pruebas correctos. Pasaron **138 pruebas unitarias
  de Android**, **83 pruebas Python**, **33 pruebas Node** con Gemini simulado
  y `deno check` en las seis Edge Functions. Lint: 0 errores, 31 avisos.
  APK SHA-256: `d7aab0853fc2497fe12cd1f4282e24f6ed80ad6c10664e406d57bbc8c99f3a47`.

## Social en Supabase Free — 01/12/2026

- Aplicadas las migraciones `202611300002` y `202611300003`. `social-message`
  está activa y rechaza solicitudes sin sesión con HTTP 401; el cliente
  autenticado no puede invocar directamente la escritura de mensajes moderados.
- Se confirmó RLS activa en presencia, follows, matches, bloqueos y mensajes.
  Pasaron `deno check` y 17 pruebas Node. Con dos cuentas desechables se verificó
  presencia, match mutuo y recepción de un mensaje moderado por Gemini Flash-Lite.
  Se eliminaron ambas cuentas de prueba.
- Una segunda prueba en Supabase con tres cuentas desechables confirmó que un
  tercero no puede leer el chat y que el bloqueo oculta el mensaje y la presencia.
  Se limpiaron las tres cuentas. Pasaron también las 83 pruebas Python.
- En `primera-version` pasaron las 63 pruebas unitarias de Android, sin fallos
  ni omisiones, y `lintDebug` terminó correctamente.
- Zonas permanece sin desplegar; salud y rutas privadas permanecen en el teléfono.

## Implementación local PF-013 (comunidad) — 30/11/2026

- Se añadió `supabase/migrations/202611300002_social.sql` con `runner_live`, `blocks`,
  `follows`, `matches` y `messages`; RLS habilitado, escrituras directas revocadas y RPCs
  `publish_runner_position`, `clear_runner_position`, `nearby_runners`, `follow_user`,
  `respond_follow`, `social_requests`, `my_matches`, `blocked_users`, `block_user`,
  `unblock_user` y `send_message` (sustituida después por `send_moderated_message`).
- La presencia es opt-in y solo se publica durante una actividad; el servidor redondea a tres
  decimales, vence a los 60 s, limita a 1500 m y excluye bloqueados. Los follows usan
  `PENDING`/`ACCEPTED`/`IGNORED`; los mutuos crean un match canónico. Bloquear elimina follows,
  match, mensajes y presencia de ambos; desbloquear no restaura el match.
- El chat tiene moderación determinista en servidor (URLs, correos, teléfonos y caracteres de
  control) y una segunda capa IA `moderate`. La migración
  `202611300003_social_ai_moderation.sql` añade `send_moderated_message`, revocada para
  `anon`/`authenticated` y ejecutable solo por `service_role`, y elimina `send_message` para
  impedir el bypass por RPC. La Edge Function `social-message` autentica, modera y llama a esa
  función; `ai-gateway` acepta `task: "moderate"`.
- `supabase/tests/social.test.sql` añade 62 pruebas pgTAP. `supabase db reset` aplicó las siete
  migraciones y `supabase test db` terminó **PASS: 3 archivos, 117 pruebas** (`security` 34,
  `social` 62, `zones` 21).
- Android integra `SocialViewModel`, `SocialScreen`, la pestaña **Social** y las RPCs sociales.
  Room sube a esquema 6 con `local_settings.sharePresence` y `MIGRATION_4_5`/`MIGRATION_5_6`. El servicio publica
  presencia cada ≥15 s durante una actividad y la limpia al pausar, finalizar o interrumpir.
  `RemoteRepository.sendMessage` llama a `social-message`, no a una RPC directa.
- Verificación ejecutada: `assembleDebug`, `testDebugUnitTest`, `lintDebug` y
  `assembleDebugAndroidTest` terminaron en **BUILD SUCCESSFUL**.
  **49 unitarias, 0 fallos/omisiones.** **Lint: 0 errores y 18 advertencias.**
  Las 16 pruebas Node del gateway pasan con Google simulado y sin red; `deno check` aprobó las
  cinco Edge Functions, incluida `social-message`; la inferencia real no se ejecutó.
- El 30/11/2026 se ejecutó `connectedDebugAndroidTest` en `Medium_Phone_API_36.1` (Android 16):
  **32 casos, 22 aprobados, 1 omitido** (`CloudConnectionTest` sin fixture) y **9 fallos** de
  `LocalNavigationTest` por `NoSuchMethodException: android.hardware.input.InputManager.getInstance`
  de Espresso en API 36. La app abrió manualmente Inicio y Social; Social mostró el aviso esperado
  de falta de servidor porque el APK no tiene URL cloud. El AVD `PaceFit_PF014_API36_20261130`
  quedó offline y se usó el AVD estándar; no se borraron datos personales.
- Límites explícitos: la migración no está aplicada al Supabase corporativo; no hay evidencia de
  dos dispositivos, RLS cloud, aceptación física ni inferencia Gemini real. No se marca PF-013
  como Done.

## Implementación local PF-014 (zonas) — 30/11/2026

- Se añadió la migración preparada `supabase/migrations/202611300004_zones.sql`:
  `zone_scores`, registro privado idempotente, `add_zone_meters`, vistas de propietario/ranking
  y RLS. **No se ha aplicado al proyecto Supabase** ni se ha desplegado Edge Function alguna.
- Room sube a esquema 6 con `pending_zone_meters` y `MIGRATION_3_4`/`MIGRATION_5_6`. `ZonePolicy` divide
  cada tramo en celdas de 0,001°, pasos de 50 m y llamadas de como máximo 500 m; los
  identificadores son deterministas por sesión/puntos para que un reintento no sume dos veces.
  Los segmentos `ACTIVE` alimentan la cola; los vehículos/desconocidos quedan excluidos.
- La cola se envía al abrir **Zonas**, con reintento que conserva los tramos ante falta de red,
  401/403, 408, 429 o 5xx, y los elimina tras éxito o rechazo definitivo. La pantalla muestra
  mapa de propietarios, pendientes y ranking semanal; sin sesión no envía nada.
- Verificación ejecutada: `assembleDebug`, `testDebugUnitTest`, `lintDebug` y
  `assembleDebugAndroidTest` terminaron en **BUILD SUCCESSFUL**.
  **49 unitarias, 0 fallos/omisiones** (las 44 anteriores y 5 nuevas de `ZonePolicyTest`).
  **Lint: 0 errores y 18 advertencias.** El APK de pruebas incluye tres casos nuevos
  `ZoneStorageTest`, pero **no se ejecutaron**: no se seleccionó un emulador desechable.
- Límites explícitos: no hay evidencia de dos corredores, cambio de semana real, empates
  adversariales ni RLS en PostgreSQL. La migración puede tener errores de sintaxis hasta
  ejecutarse en el backend local/cloud. No se marca PF-014 como Done ni se acredita aceptación
  física. Los informes quedan en `app/build/test-results/testDebugUnitTest/` y
  `app/build/reports/lint-results-debug.html`.

## Distancia GPS durante la actividad `0.3.0-beta.5`

- El recorrido se actualiza a partir de los puntos GPS de la sesión, sin
  esperar al cierre de una ventana de clasificación. Comparte con el mapa la
  regla de no unir puntos separados por más de 15 segundos.
- La distancia a pie confirmada conserva su clasificación anterior y se
  muestra por separado. El total GPS también está en el detalle guardado.
- Compilación, pruebas unitarias, lint y ensamblado de pruebas completados.
  SHA-256 del APK:
  `8b03340f5370e7aec6346f890f3be57b0644127de142fd3d2dea19ea34e6d56c`.
- En API 35 pasaron dos pruebas instrumentadas. Con puntos simulados, la
  pantalla mostró 111,3 m y luego 222,6 m sin tramos clasificados, y omitió
  el intervalo sin señal antes de sumar el siguiente par de puntos.

## Diseño negro y rojo e icono adaptativo `0.3.0-beta.5`

- Pasaron `assembleDebug`, `testDebugUnitTest` (44 pruebas),
  `lintDebug` (0 errores, 21 avisos) y `assembleDebugAndroidTest`.
- APK código 7, mínimo API 26, icono adaptativo verificado en el manifiesto
  empaquetado y firma V2 con el certificado anterior. SHA-256:
  `45fd4a7a1f805774ef3a8384558f3964911d65d06cf0dcf5413cae338ec17a79`.
- En API 35 pasaron 11 pruebas de navegación y ubicación. Se revisaron las
  capturas de Inicio y Ciudad con las ilustraciones y los títulos claros,
  el mapa ampliado y la navegación en una pantalla estrecha con letra al 200%.

## Sugerencias automáticas y permisos de Ciudad `0.3.0-beta.5` — 01/12/2026

- La galería concede acceso solamente a la foto seleccionada. Al configurar
  Ciudad se puede solicitar permiso de ubicación de Android; si se deniega, el
  mapa y las coordenadas manuales siguen disponibles.
- Las sugerencias están desactivadas hasta que la cuenta las autoriza. La
  elección se guarda por cuenta en el teléfono y se puede cambiar en Privacidad
  y datos. La categoría sugerida se marca al elegir una foto y se puede corregir.
  Compartir en Comunidad sigue requiriendo confirmación.
- Pasaron `assembleDebug`, `testDebugUnitTest` (44 pruebas), `lintDebug` (0
  errores, 19 avisos) y `assembleDebugAndroidTest`. APK código 7, firma V2
  verificada con el certificado anterior. SHA-256:
  `21c172690fd4e6a2310655e540d296499fe36f170ce4a15d76f9237afec11c4c`.
- Con la compilación anterior al ajuste final de la solicitud de ubicación
  (`516555c0…`), en API 35, después de denegar la ubicación en Android, un JPEG
  sintético elegido en la galería produjo una sola sugerencia real de Gemini.
  La categoría quedó marcada, se pudo corregir y se usaron coordenadas manuales.
  Al reiniciar se conservó la autorización; sin red se pudo clasificar
  manualmente y, al desactivar la IA en Privacidad, seleccionar otra foto no
  produjo otro envío.
- En el APK final, se confirmó en API 35 que la configuración se guarda antes
  de solicitar la ubicación de Android y que denegar el permiso y reiniciar no
  repite la configuración. Pasaron las 12 pruebas instrumentadas de Ciudad,
  ubicación y almacenamiento, incluida la migración 4→5.

## Clasificación de fotos y detalle de publicaciones `0.3.0-beta.4` — 01/12/2026

- Una clasificación fallida se muestra solo en el paso de clasificación. La
  persona puede elegir una categoría manualmente; el detalle publicado no hereda
  el aviso. Los avisos no muestran el texto de puntos de las recogidas y la ficha
  del autor distingue «1 publicación» y «1 punto».
- Con `3.6 Flash` el gateway devolvió `503 GEMINI_UNAVAILABLE` al probar un JPEG
  sintético. Tras una prueba directa aprobada se desplegó `ai-gateway` v5 en
  Supabase Free y se configuró `gemini-3.5-flash-lite`. Una llamada real, a través
  del gateway y con una cuenta desechable, devolvió `WASTE`, `unsafe=false`.
  Se eliminó la cuenta. La clave se conservó y no hubo reintentos automáticos.
  Las cinco fotos reales de aceptación siguen pendientes.
- Pasaron `assembleDebug`, `testDebugUnitTest` (44 pruebas), `lintDebug` (0
  errores y 19 avisos) y `assembleDebugAndroidTest`, además de 83 pruebas Python,
  13 pruebas Node con Google simulado y `deno check` para el gateway.
  APK de depuración, código 6,
  firma V2 verificada con el certificado anterior. SHA-256:
  `94ea7bb5f3aee2040df6d065c8af533cfe3f6028c4792aa7912754ced96a5695`.
- En API 35 se seleccionó un JPEG sintético desde la galería, se provocó un
  fallo de conexión en la clasificación y se comprobó que el aviso quedó en
  ese paso. Tras restaurar la conexión se publicó el aviso clasificado
  manualmente; Comunidad mostró «0 puntos · 1 publicación» sin el aviso de
  Gemini. Se eliminaron la publicación y la cuenta de prueba.
- Pasaron las 29 pruebas instrumentadas en API 35 con ese APK, incluida la
  integración con Supabase y el borrado de la cuenta de prueba y su avatar.

## Galería y permiso de ubicación `0.3.0-beta.4` — 01/12/2026

- Ciudad y Editar perfil usan el selector de fotos del sistema con acceso a una sola
  imagen; Android abre Archivos si el selector no está disponible. El APK no solicita
  permisos generales de fotos, almacenamiento o cámara.
- En el paso Ubicación de Ciudad, «Usar mi ubicación para este registro» puede pedir
  el permiso de Android. Concederlo no guarda ni publica la posición: se confirma en
  el mapa. Marcar el lugar o escribir coordenadas sigue disponible sin el permiso.
- Pasaron `assembleDebug`, `testDebugUnitTest` (44 pruebas), `lintDebug` (0 errores,
  19 avisos) y `assembleDebugAndroidTest`. El APK conserva el certificado anterior.
  SHA-256: `b4a3956831c2f5c350e3c526b3b5147884663adc1023f46b78f32ed5c614de6b`.
- En API 35 se abrió el selector real de Android y se eligió un JPEG sintético sin
  permisos generales de fotos ni ubicación. Se denegó y después se concedió la
  ubicación desde el registro: se pudo avanzar tras marcar una posición simulada
  sin iniciar una grabación. Pasaron 11 pruebas instrumentadas de selección,
  ubicación y almacenamiento local.
- En API 26 se comprobó que el sistema resuelve el selector alternativo en Archivos.
  Pasó la prueba instrumentada de selección y guardado de una foto con coordenadas
  manuales, sin pedir ubicación.

## Preparación de la entrega del Integrante 4 — 01/12/2026

- Se conservaron el APK `0.3.0-beta.4` y su SHA-256 `601ef6e098e1d6b7d02a2d7dbeaf217737cc2db36d868a127f573e24ab6e8167`.
  Los resultados de la pestaña Comunidad de la sección siguiente corresponden a ese APK.
- En el mismo APK pasaron **29 pruebas instrumentadas en cada API 26 y API 35**.
  La ejecución en API 26 terminó en 94,485 s e incluyó el flujo remoto con OTP
  generado por administración, publicación y limpieza verificada de la cuenta y el
  avatar desechables.
- **PF-001:** en API 26 y modo avión, sin cuenta, se guardó el perfil con coma
  decimal, se comprobó tras forzar el cierre, se canceló un borrado y se
  confirmó el siguiente. El perfil quedó vacío tras reabrir. Se verificó que
  el borrador de edición se conserva al rotar de vertical a horizontal y
  volver a vertical. Se acepta el emulador para este criterio.
- Se volvieron a ejecutar **83 pruebas Python** de las herramientas de aceptación y
  mantenimiento y **12 pruebas Node** del gateway con Google simulado. No se enviaron
  fotos ni se acredita una nueva inferencia.
- La auditoría de Supabase Free confirmó cinco migraciones, cinco funciones activas, RLS
  en las tres tablas de negocio verificadas y dos buckets de fotos privados. No
  se encontraron columnas de medidas de salud en el esquema `public`. La tarea
  de retención de uso de IA terminó correctamente el 01/12 a las 03:20 UTC; la consulta
  no encontró registros de uso de más de 30 días.
- Se confirmó que la tarea local de respaldo finalizó la purga y validó el descifrado
  de una copia completa reciente de datos de aplicación. Continúan sin constar copias
  del proveedor ni PITR en el proyecto Free; no se ejecutó una recuperación de Auth.
- La entrega y los criterios de aceptación pendientes están resumidos en
  [ESTADO_ENTREGA.md](../ESTADO_ENTREGA.md).

## Pestaña Comunidad `0.3.0-beta.4` — 01/12/2026

- **Comunidad** reúne el mapa y la lista de publicaciones, su actualización y sus detalles.
  Si hace falta, ofrece ir a Cuenta o a Editar perfil. **Ciudad** conserva el mapa de
  consulta, las recogidas, los avisos y el historial propio. Compartir un registro sigue
  requiriendo confirmación; no se modificaron las bases de datos.
- Pasaron `assembleDebug`, `testDebugUnitTest` (44 pruebas), `lintDebug` (0 errores,
  19 avisos) y `assembleDebugAndroidTest`. APK de depuración, código 6, firma V2
  verificada con el certificado anterior. SHA-256:
  `601ef6e098e1d6b7d02a2d7dbeaf217737cc2db36d868a127f573e24ab6e8167`.
- En el mismo APK pasaron 29 pruebas instrumentadas en el emulador API 35. Se
  verificaron la separación de Ciudad y Comunidad con una sesión de invitado, la
  navegación con el texto al 200 % y el flujo remoto de publicación y borrado con
  una cuenta desechable.
- Con otra cuenta desechable y una publicación de prueba se comprobó el mapa
  ampliado de Comunidad, la apertura del detalle desde la lista y la conservación
  de esa vista al volver de Ciudad. El perfil siguió privado; se eliminaron la
  publicación y la cuenta al terminar.

## Navegación simplificada `0.3.0-beta.4` — 01/12/2026

- Inicio resume los registros y solo ofrece volver a Actividad si queda una sin finalizar.
  Los historiales y las acciones siguen en Actividad y Ciudad.
- Ciudad dejó de mostrar el estado de cuenta y el correo. Solo ofrece iniciar sesión o
  editar el perfil cuando hace falta para acceder a las publicaciones de la comunidad.
  La edición de nombre, foto y visibilidad está reunida en Editar perfil.
- Se retiraron el visor de tablas SQLite y sus rutas internas de las pantallas de la app.
  Ajustes conserva la ventana de transporte y el acceso a Privacidad y datos, incluido
  el borrado local con confirmación. No se modificó el esquema de Room en esta revisión.
- Pasaron `assembleDebug`, `testDebugUnitTest` (44 pruebas), `lintDebug` (0 errores,
  19 avisos) y `assembleDebugAndroidTest`. APK de depuración, código 6, con la misma
  firma V2 que la compilación anterior. SHA-256:
  `43c4fafdff4d7500294615c2bf55502a95808b9ab0365c7599c31dbd6fa66c7a`.
- En el APK final pasaron 29 pruebas instrumentadas en API 35, incluidas la navegación
  de Invitado en Ciudad, el acceso a privacidad y transporte sin visor SQLite y la
  publicación y eliminación con una cuenta desechable.
- Con otra cuenta desechable se comprobó que el correo solo se muestra en Cuenta y
  que, al guardar el nombre en Editar perfil, Ciudad carga las publicaciones sin
  tener que hacer público el perfil.

## Mapa ampliado y perfil social `0.3.0-beta.4` — 30/11/2026

- Actividad y Ciudad comparten el mapa OpenStreetMap con vista ampliada, controles de
  zoom, reencuadre y acceso a Ajustes si la ubicación está desactivada. La posición del
  mapa sigue siendo temporal y no inicia la grabación.
- Perfil muestra avatar y nombre, visibilidad y, al publicarlo, los puntos y publicaciones
  de Ciudad. Los datos de salud permanecen en su pantalla privada. Las fotos se importan
  sin metadatos; la publicación del perfil requiere confirmación.
- En el proyecto Free autorizado se aplicó la migración `202611300001` y se desplegaron
  `profile-photo` y `account-delete`. Con dos cuentas desechables y un JPEG sintético se
  comprobó la carga, lectura del avatar mediante un enlace de 120 segundos tras dar el
  consentimiento, rechazo de nuevos enlaces antes de publicarlo y después de ocultarlo,
  y eliminación del archivo y la cuenta. La consulta anónima fue denegada. Se limpiaron
  ambas cuentas.
- Pasaron `assembleDebug`, `testDebugUnitTest` (44 pruebas), `lintDebug` (0 errores,
  19 avisos) y `assembleDebugAndroidTest`. APK de depuración, código 6 y firma V2
  verificada con el mismo certificado que la compilación anterior, SHA-256:
  `1f8484d555746f8276d519fefd3a78e089cc0b8533a6b9e0eb8e3eb18d2a6157`.
- En el emulador desechable API 35 (`emulator-5568`), el APK final se instaló sobre la
  compilación anterior. Se verificaron ambos mapas ampliados, zoom, cierre con el botón
  y con Atrás, posición simulada en Lima y el acceso a Ajustes con la ubicación
  desactivada. La atribución de OpenStreetMap queda visible sobre la barra del sistema.
  También pasaron tres pruebas instrumentadas del APK final: mapa ampliado, navegación
  con texto grande y ubicación de consulta sin iniciar la grabación. Capturas en
  `opencode/pacefit-map-social/`.
- La compilación inmediatamente anterior al ajuste final de márgenes del mapa
  (`6903161b78799801caec81b3f11201444d30cc5697cc7fc395f4f80ed9e2a679`)
  pasó las 29 pruebas instrumentadas en API 35, incluida la carga, publicación,
  ocultación y eliminación de un avatar con una cuenta desechable. Se usó un código
  generado por administración y una imagen sintética; no fue una prueba de correo
  recibido ni de GPS en un teléfono físico.

## Corrección del mapa `0.3.0-beta.4` — 30/11/2026

- Se reprodujo «API KEY REQUIRED» en Actividad: CARTO devolvía la leyenda como imagen
  con HTTP 200. El mapa vuelve a usar las teselas estándar de OpenStreetMap por HTTPS,
  sin clave de API; se actualizó la atribución y el texto de privacidad.
- En el emulador desechable API 35 (`emulator-5568`), se instaló el APK corregido sobre
  la versión que mostraba el error. Sin borrar la caché, Actividad y Ciudad mostraron
  calles, nombres y ubicación simulada en Lima. Se verificó la descarga de una tesela
  nueva de OpenStreetMap mientras la imagen anterior de CARTO seguía en caché. Capturas:
  `opencode/pacefit-map/{actividad-antes,actividad-corregido,ciudad-corregido}.png`.
- Pasaron `assembleDebug`, `testDebugUnitTest` (44 pruebas), `lintDebug` (0 errores,
  19 avisos) y `assembleDebugAndroidTest`. APK de depuración, código 6, SHA-256:
  `ff7f5d192c727aa82c70bd8f652177f33be5977450eaf11a2a478eb7d8c08303`.

## Revisión UX `0.3.0-beta.3` — 28–29/11/2026

- Cambios nativos de distribución, no de esquema: Inicio por tareas; Actividad y Ciudad
  priorizan mapas; historial independiente; perfil resumido; SQLite en Ajustes → Avanzado.
  Se mantienen borradores, validación, consentimiento, grabación FGS y eliminación recuperable.
- Posición de mapa efímera mientras la pantalla está visible: GPS/red, precisión, recenterado,
  pérdida de señal, falta de permisos/GPS y ausencia de Internet. La precisión aproximada
  sirve para consultar el mapa, no relaja el filtro del servicio de grabación.
  No se guarda una ruta ni se publica al consultar el mapa.
- Las cargas ordinarias son inline; cuenta eliminada/recuperación/cierre global siguen
  protegidos por exclusión crítica. Renovar tokens del mismo usuario no vacía publicaciones.
- Compilación final aprobada: `assembleDebug`, `testDebugUnitTest`, `lintDebug` y
  `assembleDebugAndroidTest`, con dos workers. **44 unitarias**, sin fallos ni omisiones:
  13 dominio local, 9 validación del perfil, 10 ViewModel, 6 contraste y 6 política de posición.
  **Lint: 0 errores y 19 advertencias**. Dos avisos son de accesibilidad de la integración
  nativa `MapView`/`setOnTouchListener`; no se han suprimido ni se acredita TalkBack completo.
- **28 instrumentadas aprobadas en cada API 26 y 35**, con posición simulada sin grabación,
  separación de historial/mapa/perfil/SQLite y flujo de coordenadas manuales conservado.
  Incluyen OTP incorrecto/correcto, nombre público, publicación, reapertura de sesión y
  borrado de cuenta temporal, confirmado en el servidor.
  Mismos hashes de aplicación y paquete de pruebas antes/después en ambas APIs.
  Son 28 casos y 56 ejecuciones, no 56 casos diferentes. Emuladores desechables
  `PaceFit_UX_API26_20261128` (serie `emulator-5556`) y `PaceFit_UX_API35_20261128`
  (serie `emulator-5554`).
- Dos intentos API 35 anteriores se conservaron como fallos, no como aceptación:
  `ux-api35-public-name-failure.txt` (consulta de nombre corregida para `user_id`) y
  `ux-api35-profile-wait-failure.txt` (espera explícita del destino de navegación).
  Se retuvieron las aserciones de perfil, archivos, coordenadas y borrado.
  Los informes están bajo `app/build/verification/`.
- **83 pruebas Python aprobadas**; los dobles HTTP/ADB no son aceptación física.
- APK final: código 5, **19.137.595 bytes**, SHA-256
  `6826c97f146fd75d65cce2b2c7e3022186fb0a0183b6192c0d76b0173791bc07`;
  paquete de pruebas `585af23ae14b6b119448baba6fab17dc75db86974c37c86ae0bc3171cbd67e63`.
  Firma V2 verificada, un firmante. Los resultados beta2 no se atribuyen a este APK.
  No se usa ningún teléfono personal.
- La primera redistribución (`b09f26be…`) falló 9 de 28 casos en API 26 por rótulos y
  controles que quedaban bajo el pliegue; se conserva como intento fallido, no como evidencia.
  Se corrigió el rótulo estable «Mi ubicación», la navegación con desplazamiento en los
  controles y los textos de destino; los 9 casos de interfaz volvieron a pasar antes de
  repetir la suite completa en ambas APIs con el APK final.
- Un primer intento API 26 con este APK final falló 1 de 28 porque el emulador desechable
  había quedado sin red (modo avión activo). Se restauró la red del AVD propio y la
  repetición pasó 28/28 con OTP real y borrado verificado en servidor. El intento sin red
  no se acredita como aprobación ni se atribuye al código.
- Revisión de capturas auténticas en API 26 sobre este APK final, temporales aprobados
  `opencode/pacefit-ux-api26/review-20261130-095518/` (Inicio, Actividad, Ciudad, Perfil,
  Cuenta, las cuatro secciones al 200 %, punto azul con posición **simulada** y precisión
  ±20 m, permiso denegado) y `opencode/pacefit-ux-api26/location-disabled-confirmed.png`
  y `offline-confirmed.png` (GPS desactivado y aviso de falta de Internet, comprobados
  después de que el primer intento de captura no acreditara esos estados). Los volcados
  de accesibilidad muestran «Mis actividades · 0» con 53 px de altura y el texto de
  «Reportar un problema» terminando antes de la barra inferior: el ajuste final a 240 dp
  corrigió los controles cortados. El contenido ampliado se desplaza; no hay ciudad
  predeterminada etiquetada como posición ni datos clínicos ficticios.
  No se guardaron registros personales ni se inició una actividad en esta revisión manual.
- Las primeras capturas por coordenadas fijas y las de GPS desactivado sin desactivar
  efectivamente ambos proveedores no se consideraron prueba de esos estados.
  Se verificaron los destinos con etiquetas accesibles y la posición con su semántica
  antes de aceptar las capturas. En API 26 `svc wifi` terminó con código 137; el aviso
  offline se comprobó después mediante el modo avión del emulador, sin atribuir ese
  fallo de la herramienta a un cierre de la app ni afirmar descarga de mapas sin red.
- Informes actuales:
  `app/build/verification/cloud-api{26,35}/{artifact.json,instrumentation.txt}`,
  `app/build/test-results/testDebugUnitTest/` y `app/build/reports/lint-results-debug.html`.
  Resumen: `app/build/verification/ux/result.json`, con hashes de los fotogramas revisados.
  Los pares de aplicación/informe anteriores permanecen en los subdirectorios históricos
  `cloud-{hash}-api{api}`; un intento fallido no conserva un puntero de éxito antiguo.
- No se realizan inferencias Gemini ni envíos de correo en esta revisión.
- La revisión está implementada, verificada localmente y **publicada en GitHub** en la rama
  `integrante-4-diaz` (commit `b3ba594`), sin tocar `main` ni `primera-version`.
  No cierra aceptación física, TalkBack completo, cinco fotos Gemini ni recuperación integral.

Detalles: [UX.md](UX.md).

## Edición visual nativa `0.3.0-beta.2` — 27–28/11/2026

- Basada en `recursos/estetica/PaceFit_Studio.html` y su guía: tema burdeos/coral,
  componentes, tarjetas, formularios, navegación y corazón decorativo nativo.
  La referencia Dribbble respondió 202 sin imagen utilizable en la consulta automática:
  no se afirma una comparación directa píxel a píxel con ella.
  No se incorporan las 36 demostraciones ni métricas clínicas ficticias.
- Compilación final aprobada mediante `assembleDebug`, `testDebugUnitTest`, `lintDebug`
  y `assembleDebugAndroidTest`, con dos workers. **38 unitarias aprobadas**:
  13 dominio local, 9 validación del perfil, 10 ViewModel y 6 contraste de la nueva paleta.
  Lint: **0 errores y 17 advertencias**. La paleta no acredita por sí sola TalkBack ni
  accesibilidad física completa.
- **24 instrumentadas aprobadas en cada API 26 y 35**, emuladores nuevos desechables
  `PaceFit_Style_API26_20261127` y `PaceFit_Style_API35_20261127`,
  utilizados sucesivamente con la serie explícita `emulator-5556`.
  Incluye perfil, borradores/rotación, tablas, fotografía/ubicación manual, GPS simulado,
  migraciones, archivos, sesión cifrada y flujo HTTPS con OTP incorrecto/correcto,
  publicación, sesión restaurada y borrado de cuenta temporal confirmado en el servidor.
  También se comprueba la etiqueta que distingue la ilustración de una lectura cardíaca.
  El helper verifica hashes antes/después y obtiene versión/código reales del APK con AAPT.
- La primera ejecución API 26 falló al buscar el historial después de guardar: las
  comprobaciones de fila, cantidad, coordenadas y foto ya habían aprobado.
  Se sincronizó la prueba con el cierre del aviso y la llegada a la pantalla, sin retirar
  esas comprobaciones; la repetición aprobó. El fallo se conserva en
  `app/build/verification/style-api26-first-failure.txt`.
- **83 pruebas Python aprobadas**: las 80 anteriores y tres nuevas del controlador de
  evidencias, con ADB/cloud simulados. Antes de cada ejecución se archiva el par anterior
  de metadatos/informe y se invalida su puntero actual: un fallo no hereda un éxito antiguo.
- Revisión de capturas reales: cuatro secciones y acceso a Cuenta en API 26; Inicio y Perfil
  con fuente al 200 % en API 35. Tarjetas y contenido se desplazan/reorganizan;
  la navegación usa una línea con elipsis y conserva el texto semántico completo.
  Las capturas están en el temporal aprobado `opencode/pacefit-style-api{26,35}-final/`,
  fuera de Git. No son una aceptación de TalkBack ni del teléfono físico.
- Un Android personal estaba conectado: **no se instaló, borró ni instrumentó**.
  No se ejecutó `connectedDebugAndroidTest` indiscriminadamente. No hubo llamadas Gemini,
  correos nuevos ni reenvío de fotografías del usuario en esta comprobación.
- APK: `app/build/outputs/apk/debug/app-debug.apk`, código 4,
  **19.011.436 bytes**, SHA-256
  `b2aff72ab5f65cd733ec6aa65a86065b1c12f8331d021784f7acbb0a85174b2d`.
  Firma V2 verificada, un firmante. Sin cambios a Room 3, migraciones o políticas de privacidad.
- Informes: `app/build/verification/cloud-api{26,35}/{artifact.json,instrumentation.txt}`,
  `app/build/test-results/testDebugUnitTest/` y `app/build/reports/lint-results-debug.html`.
  Compilación de las pruebas sincronizadas: `app/build/verification/style-test-sync-build.log`.
  Resumen final: `app/build/verification/visual-style/result.json`.
  Ambas APIs terminaron con el mismo APK de aplicación y de pruebas; se cerraron únicamente
  los emuladores dedicados iniciados para esta edición.
  Los informes de versiones anteriores se conservan separados.
  La edición visual no cierra cinco fotos Gemini, aceptación física ni recuperación integral.

Guía: [ESTETICA.md](ESTETICA.md).

## Gateway corregido: 3.8 indisponible y alternativa 3.6 operativa — 27/11/2026

- El asistente de cinco fotos mostró un 503 genérico. Ese mensaje no permitía atribuir
  por sí solo el fallo a la clave, la cuota, el proveedor o la respuesta.
  No se leyeron las fotos originales, el campo privado ni el portapapeles.
- El primer despliegue de esta corrección actualizó `ai-gateway`, versión 3, en el proyecto Free autorizado.
  Conserva JWT, perfil activo, recomprensión/validación JPEG, consentimiento del cliente
  y cuota atómica de 40/h. En ese despliegue inicial no se cambiaron secretos, modelo,
  facturación ni otros proyectos; el cambio manual posterior de modelo se registra abajo.
  El cliente de aceptación conserva solo códigos de error permitidos, nunca cuerpos libres.
- La nueva política usa esquema JSON, salida máxima 2048 y razonamiento `LOW` para el
  modelo 3.x configurado; rechaza truncamientos, respuestas inválidas y bloqueos de seguridad,
  y no devuelve partes de pensamiento. El presupuesto anterior de 300 podía agotarse,
  pero **no se afirma que fuese la causa del primer error**.
- **80 pruebas Python aprobadas**, sin errores u omisiones: 75 anteriores y cinco nuevas
  sobre códigos seguros, evidencia de fallo que nunca acredita aceptación y bloqueo del
  antiguo smoke cuando Gemini ya está configurado. Ese bloqueo precede a leer claves o lanzar Node.
  **12 pruebas Node/TypeScript aprobadas**, con Google simulado: petición, esquema,
  compatibilidad de razonamiento, respuestas, truncamiento/seguridad y cero reintentos.
  La comprobación de tipos Deno de las **cuatro Edge Functions** también aprobó.
  La comprobación de controles del asistente aprobó sin fotografías ni credenciales.
- Una única prueba diagnóstica posterior usó el pequeño JPEG sintético público del repositorio,
  no las fotos elegidas por el usuario, y una cuenta desechable propia. Recibió HTTP 503
  `GEMINI_UNAVAILABLE`; no se repitió ni publicó la imagen. La cuenta se eliminó y comprobó.
  La consulta sanitizada de su evento del gateway identificó **HTTP 503 del proveedor,
  estado Google `UNAVAILABLE`**. Esto identifica la prueba controlada actual, no demuestra
  retrospectivamente la causa de la primera captura.
  Evidencia sin datos privados:
  `app/build/verification/gemini/gateway-probe-bd4539f3242446889843cdc7a1771139.json`,
  intento `2026-11-27T13:37:19.577231+00:00`.
- **Cero inferencias exitosas confirmadas en esa prueba; cinco fotos no aprobadas.**
  La clasificación manual continúa disponible. Los errores tipados del asistente escriben
  recibos de fallo, no éxitos. No se activaron pagos ni se reintentaron las fotos del usuario.
- Se comprobó por HTTPS privado que la clave permite 3.6 Flash y mediante la documentación
  oficial que el modelo admite nivel gratuito. Se anunció y seleccionó manualmente
  `gemini-3.6-flash`, cambiando solo ese secreto y su copia privada local, no la clave.
  No se añadió fallback automático ni se activó facturación.
- **Una inferencia sintética real con 3.6 aprobó**: el gateway devolvió `OTHER`,
  `unsafe = false`; se verificó la eliminación de su cuenta temporal.
  La única imagen fue el JPEG público sintético del repositorio. No se reenviaron fotos
  del usuario ni guardaron explicaciones privadas. Evidencia:
  `app/build/verification/gemini/alternative-model-2bcf39240c45409098f19ddd7b74e362.json`,
  intento `2026-11-27T13:43:43.851299+00:00`. Esto comprueba la ruta real,
  **no sustituye cinco imágenes consentidas con revisión manual**.
- No se cambió/recompiló el APK, ni se repitieron unitarias/Lint Android. La evidencia de
  24 pruebas en cada API sigue correspondiendo al APK `a4e74835…`. Aceptación física y
  recuperación integral del proveedor siguen pendientes; no se inicia otro backlog.

### Regresión independiente de Ciudad

La comprobación de tipos conjunta detectó un acceso no acotado a `StorageError.statusCode`.
Se corrigió mediante estrechamiento de tipo, conservando el tratamiento de conflicto 409,
y se desplegó solo `city-submit`. No se cambiaron permisos ni cálculo de puntos.

Una prueba HTTPS con una cuenta temporal propia precargó su foto sintética privada y luego
publicó y repitió **el mismo identificador**. Aprobó: conflicto de archivo existente aceptado,
foto sin sobrescribir, una sola fila y **20 puntos calculados por el servidor** en ambas respuestas.
Se verificó la eliminación de la cuenta/foto de ensayo. No hubo llamadas a Gemini, fotos del
usuario ni actividad real. Evidencia:
`app/build/verification/city-regression/result-db9d57731397423585e8d4ac70afb044.json`.

## Conexión privada Gemini al servidor confirmada — 27/11/2026

- El usuario mostró «Gemini conectado al servidor. No se genero contenido» tras completar
  el formulario privado. Se comprobó independientemente con `python scripts/cloud-admin.py status`:
  plan Free, `geminiKeyDeployed = true`, `geminiModelDeployed = true` y archivo privado presente.
  Confirmación de correo/SMTP/OTP siguen activos. Solo se consultaron indicadores/nombres de
  secretos, nunca los valores, el campo privado ni el portapapeles.
- Esto acredita configuración y la validación de modelos previa al despliegue, **no inferencia**.
  No permite atribuir una causa concreta al rechazo genérico del intento anterior.
  Se preparó el asistente de cinco fotos; no hay aprobación hasta realizar las llamadas con
  consentimiento y registrar la revisión completa y limpieza de su cuenta temporal.
- No se modificó ni recompiló el APK. Aceptación física y recuperación integral siguen pendientes.

## Diagnóstico privado de validación Gemini — 27/11/2026

- El usuario mostró el formulario visible, con rechazo genérico durante la consulta de modelos.
  Ese mensaje no identifica por sí solo si la clave, los permisos, HTTPS o el código local fallaron.
  No se leyó el campo privado ni el portapapeles; no se reutilizó una clave del chat.
- Se unificó la validación de formulario/despliegue en `scripts/gemini_validation.py`.
  Solo permite el endpoint HTTPS de modelos; no realiza inferencia, activa pagos ni cambia permisos.
  La clave cruza una tubería privada y la cabecera `x-goog-api-key`, no argumentos ni URL.
  Los errores conservan únicamente HTTP/identificadores permitidos, sin mensajes o metadatos libres
  del proveedor. El formulario guarda solo esos diagnósticos públicos en una ruta ignorada.
- **75 pruebas Python aprobadas**, sin errores u omisiones: las 63 anteriores y 12 nuevas
  sobre diagnósticos redactados, TLS verificado, formatos opacos, selección de modelos y entrada
  privada. Google se simula en estas pruebas; no acreditan que la clave del usuario funcione.
- `configure-gemini.ps1 -CheckUi`: controles y puente real PowerShell/Python aprobados con una
  cadena sintética inválida, sin red, clave real, portapapeles ni escritura de archivos.
- Una consulta adicional **sin credenciales** al endpoint real recibió HTTP 403 por HTTPS
  verificado. Acredita conectividad de ese cliente Python, no aceptación de una clave ni del
  cliente PowerShell anterior. No se generó contenido.
- En esta etapa faltaba reabrir el formulario y repetir la validación privada.
  Después se completó la conexión, como consta arriba; las cinco fotos y la aceptación
  física continúan pendientes.
  No se modificó/recompiló el APK ni se reejecutaron unitarias/Lint Android.

## Mantenimiento local programado aprobado — 25/11/2026

- `python -m unittest discover -s scripts -p 'test_*.py'`: **63 aprobadas**,
  sin errores ni omisiones. Son las 51 de la etapa anterior y 12 de mantenimiento:
  bloqueo exclusivo real, purga antes de red, fallos sin éxito falso, cifrado/descifrado,
  antigüedad y procedencia completa/SHA para no reutilizar archivos de ensayos parciales.
  HTTP sigue con dobles; no son nuevas unitarias Android ni inferencias Gemini.
- `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/schedule-backup.ps1 -Action Install -RunNow`:
  tarea `PaceFitAI-Backup-ymfypllkcrqwfwihqzpf` instalada/verificada y ejecutada.
  Usuario actual, token interactivo, privilegios limitados, sin contraseña Windows guardada;
  disparadores 03:00 locales e inicio de sesión, `StartWhenAvailable`, sin ejecuciones paralelas.
  Se valida el SID real del XML registrado, no un nombre de usuario ambiguo.
- Evidencia final:
  `app/build/verification/backup-operation/result-becdd0f2c94948b9ad35daf132e1e86f.json`.
  Run `cf74465699054c42b850026f81b30076`, terminado `2026-11-26T03:01:26.240179+00:00`
  (25/11, 23:01 local): retención ejecutada, 0 archivos propios caducados eliminados,
  **copia completa creada y descifrada/validada**, alcance `all_active_application_accounts`.
  La consulta posterior `Get-ScheduledTaskInfo` confirmó `LastTaskResult = 0`;
  siguiente ejecución prevista el 26/11 a las 03:00 locales.
  Los estados/archivos privados permanecen en rutas ignoradas.
- Un primer intento reutilizaba una copia de ensayo; se añadió procedencia completa y SHA.
  Se corrigió compatibilidad Python 3.10 y se repitieron suite y ejecución real hasta la
  evidencia anterior. Los intentos fallidos no sustituyen ese resultado final.
- Inventario de proveedor consultado, sin modificarlo:
  `app/build/verification/backup-operation/provider-inventory.json`:
  **0 respaldos disponibles**, PITR desactivado. No se activaron facturación ni recuperación de pago.
- **Límites:** no se restauró Auth/producción/PITR; no se simuló el paso real de 29 días.
  La tarea requiere equipo encendido y ese usuario conectado. Una ejecución aprobada no
  garantiza plazos con el equipo apagado, copias externas o fallos operativos futuros.
  Gemini y aceptación física continúan pendientes. El APK no se modificó/recompiló;
  sus 24 casos por API siguen ligados a `a4e74835…`, unitarias/Lint son informes anteriores.
  Operación: [RESPALDOS.md](RESPALDOS.md).

## Etapa anterior: herramientas de aceptación y respaldo de aplicación — 25/11/2026

- **51 pruebas Python aprobadas**, sin errores ni omisiones:
  `python -m unittest discover -s scripts -p 'test_*.py'`.
  Incluyen 13 de correo, 8 SMTP, 7 de tiempos GPS, 12 de respaldos y 11 de
  diarios de cuentas temporales/validación de IA. HTTP/SMTP/IA se prueban con dobles;
  DPAPI Windows y la recomprensión de un JPEG sintético se ejecutan realmente.
  Estas 51 no son las 32 unitarias Android ni acreditan inferencia o GPS físico.
- `python scripts/check-gemini.py --check-ui`: controles verificados sin imágenes
  personales, credenciales, acceso al portapapeles ni inferencia.
- **Ensayo real de datos de aplicación aprobado**:
  `python scripts/cloud-backup.py rehearse`.
  Evidencia final:
  `app/build/verification/application-backup/result-8da0fe5c86cc4a8d96fc62edfe8f4c00.json`,
  registrada `2026-11-26T02:35:37.548230+00:00` (25/11 en la zona local).
  Se cifró/descifró con DPAPI una copia de dos cuentas sintéticas propias y sus fotos;
  se borró una por el endpoint real, se excluyó del plan y se restauró la restante
  en PostgreSQL 17 aislado. Se comprobaron un registro, 10 puntos generados,
  uso/cuota no vacíos y la foto restaurada con SHA-256 correcto.
  Caducidad/purga de 29 días comprobadas con reloj adelantado solo en una copia temporal.
  Ambas cuentas se eliminaron con verificación; el archivo de ese ensayo se retiró
  antes de escribir el resultado final.
- Un ensayo previo se interrumpió por reinicio, sin contarse como aprobado.
  Se recuperaron únicamente sus dos identificadores propios: uno ya estaba borrado,
  el otro se limpió tras comprobar su etiqueta administrativa. Se añadieron diarios
  durables sin contraseñas/tokens para recuperar futuros intentos ambiguos.
- **Límites:** no se restauró producción, Auth ni backups/PITR del proveedor.
  En esa etapa todavía no se había instalado la tarea diaria; se incorporó después
  como se registra arriba. La recuperación integral continúa pendiente.
  Procedimiento y límites: [RESPALDOS.md](RESPALDOS.md).
- El analizador SQLite de tiempos no consulta coordenadas/salud ni acredita pantalla
  apagada o teléfono real. El usuario indicó que ahora no tiene teléfono disponible:
  no se ejecutó ni se marca aprobada la aceptación física.
- El asistente de cinco fotos está implementado y probado sin IA real; exige secretos
  configurados y consentimiento antes de enviar imágenes. Falta la clave nueva privada
  y registrar las inferencias/revisiones reales. No se utiliza la clave expuesta en chat.
- No se modificó ni recompiló el APK en esta etapa: conserva `a4e74835…` y las
  24 instrumentadas aprobadas por API de la sección siguiente. Unitarias/Lint Android
  continúan como informes guardados, no como ejecuciones nuevas.

## Revalidación del APK local y recepción real Gmail aprobada — 25/11/2026

- Se verificó el APK que existía al retomar: `0.3.0-beta.1`, código 3, **18.736.774 bytes**.
  SHA-256: `a4e74835603ee118da5990871012d897ba5270194866e5fc555086a8ddb06d21`.
- **24 instrumentadas aprobadas en API 35 y 24 en API 26**, ninguna omisión ni fallo:
  24 casos distintos y 48 ejecuciones. Hash del APK y del APK de pruebas verificado
  antes y después de cada ejecución; ambos dispositivos usaron exactamente el mismo binario.
- Incluyen rechazo/aceptación OTP, login HTTPS, publicación con puntos de servidor,
  reapertura de sesión, borrado de cuenta y confirmación administrativa de que Auth ya no
  contiene la cuenta temporal. No se inyecta la clave de servidor al Android.
- Firma v2 verificada con un firmante; configuración HTTPS y rol público `anon` comprobados
  sin imprimir claves. Apertura adicional en API 26: `Status: ok`, **1.894 ms** de tiempo total;
  no acredita rendimiento físico de referencia.
- Informes actuales: `app/build/verification/cloud-api{26,35}/instrumentation.txt`
  y `artifact.json`. Los de `d197592d…` se conservaron en
  `app/build/verification/cloud-d197592dc528-api{26,35}/`.
- Se utilizó `scripts/verify-android.py`, sin nueva compilación ni ejecución de unitarias/Lint.
  Los últimos informes guardados siguen registrando **32 unitarias y Lint 0/17**;
  los metadatos distinguen expresamente esos informes de las instrumentadas recién ejecutadas.
  No se infiere qué proceso produjo el APK encontrado ni se le adjudica una compilación no ejecutada.
- Se autorizó el uso y cierre del emulador abierto por Android Studio; el segundo fue el AVD
  de pruebas dedicado API 26. Ambos se cerraron sin borrar los datos del AVD.
- **Primer intento de correo — no aprobado:** el formulario se cerró sin evidencia de éxito y el usuario
  informó «No llegó el correo». Auth registra una solicitud `/signup` aceptada (200), no una
  prueba de recepción. No se desactivó confirmación ni se aumentó el límite de dos envíos/hora.
  La prueba SMTP de diagnóstico terminó desconectada en la autenticación, sin enviar mensajes;
  no permite afirmar que Gmail aceptara las credenciales ni que el servidor no pueda enviar.
- Se corrigió el asistente de correo para aceptar respuestas directas y envueltas de GoTrue,
  manteniendo comprobación de alias/ejecución propia, ausencia de sesión antes de confirmar y
  limpieza solo de su cuenta. **13 pruebas offline aprobadas**, con dobles de prueba;
  controles enmascarados del formulario verificados sin portapapeles, red ni credenciales.
  Se añadió búsqueda en Gmail incluyendo Spam/Todos; cada nuevo envío exige consentimiento.
  Solo código recibido e introducido por el usuario más verificación real generan evidencia de éxito.
- **Segundo intento — APROBADO:** el usuario mostró el mensaje recibido en Gmail y completó
  la introducción privada del código; la interfaz mostró APROBADO y se verificó el JSON
  `app/build/verification/email-delivery/result-e737162e457c4854b909b07db477b03a.json`,
  registrado el **25/11/2026 a las 14:46:29 (-04)**. Confirma solicitud de correo,
  código recibido introducido por el usuario, OTP validado por Auth público, renovación/cierre
  de sesión y borrado verificado de la cuenta temporal. `admin_generated_otp: false`.
  El registro no contiene dirección, contraseña, código ni tokens; no se copia la captura sensible
  al repositorio ni se utiliza su código por el agente.
  Esta prueba real corresponde al asistente de escritorio: no acredita todavía el recorrido
  de correo desde la UI Android en teléfono físico.
- Gemini y la aceptación física siguen pendientes; guía: [ACEPTACION_FISICA.md](ACEPTACION_FISICA.md).
  Esta actualización incorpora los asistentes y la documentación posteriores a la publicación
  histórica, sin convertir esas comprobaciones pendientes en aprobadas.

## Histórica: recompilación tras la publicación — 25/11/2026

- Publicación funcional en `integrante-4-diaz`: `0d65710`; documentación de publicación: `805a42e`.
- Se revisaron los ajustes de toolchain JDK 21 (`settings.gradle.kts` y
  `gradle/gradle-daemon-jvm.properties`) y se ejecutó de nuevo:
  `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest`.
- Resultado: **BUILD SUCCESSFUL**, 32 unitarias aprobadas, sin fallos ni omisiones;
  Lint **0 errores y 17 advertencias**. APK instrumentado compilado.
- APK de esa recompilación: `app/build/outputs/apk/debug/app-debug.apk`, `0.3.0-beta.1`, código 3,
  **18.738.004 bytes**.
- SHA-256: `6dd4b09edc6eda299d4233a6cac4632bc8e2fc7058304c4f522a3a2947da1ac9`.
- Firma v2 verificada, un firmante; BuildConfig conserva la URL HTTPS del proyecto autorizado
  y su configuración pública.
- **No se ejecutaron de nuevo las pruebas instrumentadas sobre este nuevo binario.**
  Las 24 aprobadas en cada API que se detallan abajo corresponden al APK anterior `d197592d…`.
  Sus informes no se adjudican a este hash. No hubo cambios funcionales Kotlin en esta recompilación.
- El APK, las claves y la configuración privada no se publicaron en Git.

## Ampliación de confirmación por código — 25/11/2026

- Configuración remota consultada sin imprimir secretos: SMTP Gmail guardado, puerto TLS,
  remitente igual al usuario y confirmación obligatoria activa. No acredita entrega real.
- Plantilla de confirmación OTP aplicada al proyecto autorizado: el mensaje no contiene
  enlaces a `localhost` ni tokens de sesión en una URL.
- El proyecto usa **8 dígitos**. No se redujo esa configuración: el cliente admite códigos
  completos de 6 u 8 dígitos para compatibilidad, y el servidor decide su validez.
- Se añadió confirmación/reenvío en Cuenta, sin guardar contraseña/código en SavedState.
- APK y pruebas compilados correctamente: **32 unitarias aprobadas**, sin omisiones;
  Lint **0 errores y 17 advertencias**.
- **24 instrumentadas aprobadas en Android 15/API 35 y 24 en Android 8/API 26**:
  mismo APK, 24 casos distintos/48 ejecuciones, sin fallos ni omisiones.
  Se rechaza un OTP incorrecto sin crear sesión y se acepta el OTP real generado por Auth,
  seguido de login HTTPS, publicación, reapertura de sesión y borrado real de la cuenta temporal.
  El controlador verificó también que Auth ya no contenía esa cuenta.
- La prueba UI adicional comprueba códigos incompletos/completos y que el código introducido
  desaparece al recrear la actividad. No se guarda el código en SavedState ni se imprime.
- Los códigos de prueba se generaron por administración para usuarios desechables:
  **no se envió correo y no se acredita entrega Gmail**.
- Gemini todavía no está configurado según la última consulta; no se ejecutó inferencia.

Artefacto instrumentado de esta ampliación, anterior a la recompilación:

- `app/build/outputs/apk/debug/app-debug.apk`, `0.3.0-beta.1`, código 3, **19.168.774 bytes**.
- SHA-256: `d197592dc5282e4a03630a37b83b18555d0c16252d4eca151613ce47cf198405`.
- Firma v2 verificada con `apksigner`, un firmante.
- Evidencia archivada por dispositivo: `app/build/verification/cloud-d197592dc528-api26/`
  y `cloud-d197592dc528-api35/`,
  cada uno con `instrumentation.txt` y `artifact.json` del mismo SHA.
- Apertura adicional en API 26: `am start -W`, `Status: ok`, **1.553 ms** de tiempo total.
  No acredita rendimiento en un teléfono físico de referencia.
- Requiere todavía entrega de correo real, nueva clave Gemini e inferencia, fotografías reales,
  aceptación GPS en teléfono, reinicio/almacenamiento/accesibilidad y operación de backups.
  No se marca el alcance original como Done.

## Entrega anterior: Supabase cloud y APK conectado — 25/11/2026

Proyecto nuevo y exclusivo autorizado: **PaceFit AI**, `ymfypllkcrqwfwihqzpf`, São Paulo,
instancia `nano`, organización **Free** comprobada antes y después del despliegue.
Los otros dos proyectos del usuario se conservaron sin cambios; no se activó facturación.
Se aplicaron cuatro migraciones y se desplegaron cuatro Edge Functions en ese proyecto.

| Comprobación real | Resultado |
|---|---|
| Auditoría cloud | Cuatro migraciones, tres tablas públicas con RLS, bucket privado y cron activo |
| `python scripts/cloud-admin.py smoke` | 27 comprobaciones HTTPS cloud aprobadas |
| Android compilación/unitarias | APK y pruebas compilados; 32 unitarias aprobadas, sin omisiones |
| Lint | 0 errores y 17 advertencias |
| Cliente Android 15/API 35 → Supabase HTTPS | 23 pruebas instrumentadas aprobadas, incluida conexión real |
| Cliente Android 8/API 26 → Supabase HTTPS | 23 pruebas instrumentadas aprobadas, incluida conexión real |

Las comprobaciones HTTPS repiten aislamiento anónimo/entre usuarios, puntos recalculados,
EXIF/GPS eliminado, bucket privado, cuota concurrente 40/45, resolución propia, refresh/cierre,
cascadas de cuenta y recibo tras borrar Auth, incluida cuenta sin perfil aceptado.
Tres cuentas desechables se crearon ya confirmadas **solo para pruebas** y se limpiaron por UUID.
Esto **no prueba** entrega de correo ni permite desactivar su confirmación.

`CloudConnectionTest` comprueba desde el repositorio Android real: login HTTPS, nombre público,
perfil de salud local, JPEG local y publicación consentida, puntos del servidor, descarga de foto
firmada, reapertura de sesión cifrada y lectura remota, eliminación de cuenta y purga SQLite/fotos.
El controlador además verifica por administración que el usuario Auth realmente desapareció.
Solo se inyecta la contraseña de esa cuenta temporal por stdin a un archivo privado de prueba;
la clave `service_role` nunca entra en Android, argumentos ni artefactos.
Las otras 22 pruebas también se vuelven a ejecutar con el APK configurado. La prueba de Cuenta
ahora comprueba el estado real configurado/sin configurar, sin omitirla mediante `return`.
El caso cloud es optativo en ejecuciones ordinarias sin fixture y se registra como omitido;
no se cuenta como aprobado sin la ejecución explícita con cuenta desechable.

Artefacto conectado anterior:

- `app/build/outputs/apk/debug/app-debug.apk`, `0.3.0-beta.1`, código 3, **19.168.774 bytes**.
- SHA-256: `bde0635343aa725809c4cf53bb41c1c1ee32178abdbf8b4dbc0dba046a841a68`.
- BuildConfig verificado: URL HTTPS del proyecto autorizado y JWT de rol público `anon`, no `service_role`.
- Evidencia Android cloud anterior: `app/build/verification/cloud-before-otp-api{26,35}/instrumentation.txt`
  y `artifact.json` en cada directorio. Mismo APK comprobado en ambas API:
  23 casos por API, 46 ejecuciones aprobadas, ninguna omisión.
- Firma v2 del APK conectado verificada con `apksigner`; un firmante.
- Apertura adicional del APK conectado en API 26: `am start -W`, `Status: ok`,
  2.112 ms de tiempo total. No acredita el objetivo de rendimiento en un teléfono de referencia.
- Revisión visual de Cuenta en API 26: formulario configurado, correo/contraseña habilitados,
  sin aviso de servidor desconectado. No se crearon registros personales de producción.

La confirmación de correo sigue activa y la contraseña mínima es 10 caracteres.
En esta entrega anterior estaban pendientes SMTP, confirmación real y Gemini. Se mantiene como
evidencia histórica, sin adjudicarle los cambios OTP posteriores. La primera ventana de configuración
Gemini se cerró sin guardar `.env`; no se subió una clave ni se llamó al modelo.
Siguen pendientes campo GPS, teléfono físico, dos dispositivos con cuentas propias, cinco fotos
reales, reinicio/almacenamiento/accesibilidad y operación de backups/retención. No se marca Done.
Guía y administración segura: [`SERVIDOR.md`](SERVIDOR.md).

Asistentes privados posteriores: comprobación de controles de ambos formularios aprobada,
sin usar portapapeles ni credenciales. Ocho pruebas Python offline aprobadas para la seguridad
del asistente SMTP (dobles de prueba, no Gmail real). Se corrigió la aceptación de los nuevos
formatos de clave Google y la entrada con Ctrl+V enmascarada. Esto no convierte los pendientes
SMTP/Gemini en aprobados: deben completarse los formularios y comprobar los servicios reales.

## Evidencia anterior al despliegue: integración `0.3.0-beta.1` — 25/11/2026

Alcance autorizado: PF-001/007/011/015 originales y dependencias necesarias PF-003/010/PF-012
(`photo` solamente). Cuatro secciones y navegación secundaria. Esta sección no hereda la
aceptación de versiones anteriores.

### Backend local ejecutado

Docker Desktop 28.1.1, Supabase CLI 3.4.0, PostgreSQL 17, Auth, PostgREST, Storage y Edge Runtime
locales reales. Se aplicaron las cuatro migraciones SQL, sin reiniciar/borrar la base.

| Comprobación | Resultado |
|---|---|
| `npx --yes supabase test db` | 34 pruebas pgTAP aprobadas |
| `node scripts/test-backend.mjs` | 27 comprobaciones HTTP aprobadas |
| Cuota concurrente | 45 solicitudes simultáneas: 40 admitidas, 5 rechazadas; 40 filas de auditoría |
| Aislamiento | Anónimo y escrituras directas denegados; acceso cruzado no altera propietarios/puntos/reportes |
| Fotografías | Bucket privado; acceso autenticado y eliminación de EXIF/GPS inyectado comprobados |
| Puntos | El cliente intentó 99.999; PostgreSQL devolvió 20 |
| Borrado | Auth/filas/fotos propios eliminados; otra cuenta conservada; reintento con recibo sin JWT |
| Cuenta sin perfil aceptado | Borrado y recibo comprobados; no se puede recrear el perfil mientras se elimina |
| Gemini sin configurar | Error 503 real; no hay clasificación inventada |

El script usa tres cuentas desechables propias, no un servidor cloud. Las pruebas SQL hacen
`ROLLBACK`; el script elimina únicamente sus usuarios/objetos. Se detuvo el stack conservando
sus volúmenes. No se ejecutó inferencia real, correo cloud ni borrado de backups del proveedor.

### Android

JDK 21, SDK de compilación 36, APK `0.3.0-beta.1` (código 3). No se utilizan los resultados
de `0.2.0-local.1` como evidencia de esta versión.

| Comprobación | Resultado |
|---|---|
| APK debug y APK de pruebas | Compilación correcta |
| Unitarias | 32 aprobadas, sin fallos, errores ni omisiones |
| Instrumentadas, Pixel_4 / Android 15 / API 35 / x86_64 | 22 aprobadas, sin fallos ni omisiones |
| Instrumentadas, Android 8.0 / API 26 / x86_64 | 22 aprobadas, sin fallos ni omisiones |
| Lint | 0 errores, 17 advertencias |
| Instalación adicional del APK final en API 26 y 35 | `adb install -r`: Success |
| Apertura adicional en API 26 y 35 | `am start -W`: Status ok, MainActivity; API 35 confirma `LaunchState: COLD` |
| Firma del APK final | `apksigner verify --verbose`: firma v2 verificada, un firmante |
| Directorios de producción, API 26 y 35 | Confirmados `.db`, `-wal`, `-shm` y `files/pacefit/photos/{plogging,reports}` |

Unitarias: `LocalFeaturesTest` (13), `ProfileValidatorTest` (9) y `ProfileViewModelTest` (10).
Las advertencias de Lint son recomendaciones de versiones, target API y KSP; no se creó
un baseline ni se ocultaron los nuevos chequeos con supresiones.

El runner usa `pacefit-instrumentation.db`, directorios y sesión de prueba aislados.
**Ejecutar la instrumentación solo en emuladores de prueba sin datos personales:** Gradle
desinstala la aplicación al terminar y puede borrar sus archivos de producción, aunque el
runner aísle los casos. Los emuladores usados no contenían registros personales de producción.
El caso FGS inyecta GPS simulado: no acredita precisión, batería ni 20 minutos de recorrido real.

Cobertura instrumentada: `HealthDatabaseTest` (2), `LocalStorageTest` (9),
`ActivityStorageTest` (3), `ActivityServiceTest` (1), `SessionStoreTest` (2) y
`LocalNavigationTest` (5). Comprueba migraciones 1→2→3 preservando el perfil,
reapertura de SQLite/fotos/rutas, purga recuperable y cascadas locales, sesión cifrada y archivo
corrupto, GPS simulado con pantalla apagada, pausa duplicada sin sumar tiempo y finalización.
La interfaz prueba CRUD del perfil con confirmación, borrador tras navegación/recreación,
visor SQLite, alta guiada con foto real seleccionada/coordenadas con coma y estado de servidor
sin configurar. El proveedor de archivos de la foto de prueba existe solo en la variante debug.
Los casos no publican ni eliminan registros de producción del usuario; esta separación no
evita la desinstalación que realiza Gradle.

Además se revisaron capturas reales de las cuatro secciones en API 35: navegación semántica,
colores consistentes, formularios separados y estados vacíos sin contenido ficticio.
También se revisó Inicio en API 26. El arranque posterior a instalar el APK final en API 26
tardó **1.641 ms** (`TotalTime`; `WaitTime`: 1.685 ms). En API 35, el mismo APK final
tardó **4.531 ms** (`TotalTime`; `WaitTime`: 4.563 ms), con arranque en frío confirmado.
Estas mediciones no acreditan el objetivo de dos segundos en el equipo físico de referencia.

La batería API 26 se ejecutó en el AVD nuevo `PaceFit_API26_I4_20261125`; la última API 35,
en `Pixel_4` / `emulator-5556`. Ambos resultados archivados corresponden al mismo SHA-256
indicado abajo, sin cambios posteriores de código. Son 22 casos por API, no 44 casos distintos.

Permisos comprobados en el APK: Internet/estado de red, FGS/FGS de ubicación, notificaciones,
ubicación aproximada/precisa y actividad física; permiso de receptor AndroidX de firma.
Sin cámara, almacenamiento amplio ni ubicación en segundo plano. Se conservan las exclusiones
de backup y transferencia. Salud/rutas permanecen locales; la publicación urbana exige consentimiento.

### Artefacto y reproducción actual

- Archivo: `app/build/outputs/apk/debug/app-debug.apk`.
- Versión: **0.3.0-beta.1**, código 3, firma de desarrollo.
- Tamaño: **19.168.774 bytes**.
- SHA-256: `0ba40d06d2840a24d87642c67dc4f80069b37103af0b651e21739f88b9459f64`.

```powershell
# Solo en un emulador de pruebas sin datos personales.
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest :app:connectedDebugAndroidTest --continue --max-workers=2
adb install -r "app/build/outputs/apk/debug/app-debug.apk"
adb shell am start -W -n com.pacefit.ai/.MainActivity
```

Reportes locales no versionados:

- `app/build/reports/tests/testDebugUnitTest/index.html`
- `app/build/reports/lint-results-debug.html`
- `app/build/verification/api35-final/report/index.html`
- `app/build/verification/api35-final/results/`
- `app/build/verification/api35-final/artifact.json`
- `app/build/verification/api26-final/report/index.html`
- `app/build/verification/api26-final/results/`
- `app/build/verification/api26-final/artifact.json`
- `app/build/reports/androidTests/connected/debug/index.html` (última ejecución conectada)

### Aceptación externa pendiente

- Proyecto Supabase HTTPS del usuario, SMTP/confirmación real y recorrido Android→servidor en dos dispositivos.
- Gemini configurado solo en servidor y cinco fotografías propias; revisión humana de clasificación/privacidad.
- Caminata/carrera/minibús/Teleférico con pantalla apagada durante 20 minutos; errores de distancia e intervalos GPS.
- Permisos precisa/aproximada/denegada y sensores presentes/ausentes en teléfono físico.
- Reinicio real, falta de espacio, interrupción de borrado, texto grande/accesibilidad.
- Operación diaria de retención y procedimiento probado de backups/PITR ≤30 días.

Ningún resultado local acredita esos pendientes ni cierra por sí solo los tickets originales.
Configuración y despliegue: [`SERVIDOR.md`](SERVIDOR.md).

---

## Histórico: edición local `0.2.0-local.1`

Alcance: PF-001 y adaptaciones locales del Integrante 4 (PF-007/PF-011/PF-015).
Los resultados de la primera beta que aparecen más abajo son históricos y no validan esta edición.

### Verificación automática ejecutada

Fecha: **24 de noviembre de 2026**. Emulador **Pixel_4**, Android 15 (**API 35**),
`x86_64`, dispositivo ADB `emulator-5554`. JDK 21 y SDK de compilación 36.

| Comprobación | Resultado |
|---|---|
| APK debug y APK de pruebas | Compilan correctamente |
| Pruebas unitarias | 32, sin fallos, errores ni omisiones |
| Pruebas instrumentadas ejecutadas | 14, sin fallos, errores ni omisiones |
| Android Lint | 0 errores, 14 advertencias |
| Instalación adicional de la APK final | `adb install -r`: Success |
| Apertura adicional de la APK final | `am start -W`: Status ok, MainActivity, arranque en frío |
| Firma | `apksigner verify --verbose`: verifica firma v2 |
| Permisos de la APK | Ubicación aproximada/precisa y actividad; sin Internet, ubicación en segundo plano, cámara ni almacenamiento |
| Directorios de la instalación | Confirmados `.db`, `-wal`, `-shm` y `files/pacefit/photos/{plogging,reports}` |

Unitarias: 13 de `LocalFeaturesTest`, 9 de `ProfileValidatorTest` y 10 de
`ProfileViewModelTest`. Cubren validación, clasificación conservadora y limpieza de borradores.

Instrumentadas: 2 de `HealthDatabaseTest`, 9 de `LocalStorageTest` y 3 de
`LocalNavigationTest`. Se ejecutaron CRUD, migración 1→2 conservando el perfil,
reapertura de SQLite con datos de todos los módulos, fotos sin metadatos GPS/cámara,
resolución/borrado de reporte y foto, borrado de las cinco tablas/configuración/fotos,
recuperación del marcador de borrado, limpieza de huérfanos y rechazo de rutas/SQL arbitrarios.
También se comprobaron las columnas/rutas del visor, coordenadas manuales sin permiso
de ubicación y borrador de perfil al cambiar de pestaña y recrear la actividad.
Se corrigió el desplazamiento vertical/horizontal de la prueba del visor y se repitió
la batería completa, con las 14 pruebas instrumentadas pasando.

Las pruebas de almacenamiento usan bases y directorios exclusivos de prueba. Las de navegación
no guardan ni eliminan registros del usuario. La persistencia comprobada mediante reapertura
de SQLite **no equivale** a un reinicio del teléfono ni a toda la aceptación manual de la interfaz.

Las 14 advertencias de Lint corresponden a versiones disponibles, target API 35
y recomendación de KSP. No hay baseline ni nuevas supresiones para ocultarlas.
Se utiliza AndroidX ExifInterface para leer orientación y se codifica un JPEG nuevo
sin copiar los metadatos de origen.

### Artefacto y reproducción

- Archivo: `app/build/outputs/apk/debug/app-debug.apk`.
- Versión: `0.2.0-local.1`, código 2, firma de desarrollo.
- Tamaño: **12.303.409 bytes**.
- SHA-256: `39bd0f92c61834a18c770c9948beff5327671cb6e74d6df140ffd936acdb2276`.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest :app:connectedDebugAndroidTest --continue
adb install -r "app/build/outputs/apk/debug/app-debug.apk"
adb shell am start -W -n com.pacefit.ai/.MainActivity
```

Reportes locales no versionados:

- `app/build/reports/tests/testDebugUnitTest/index.html`
- `app/build/reports/lint-results-debug.html`
- `app/build/reports/androidTests/connected/debug/index.html`
- `app/build/outputs/androidTest-results/connected/debug/`

### Aceptación todavía pendiente

- [ ] Recorrido manual completo del CRUD del perfil, confirmaciones y reapertura del proceso.
- [ ] Recorrido real caminando/corriendo/minibús/Teleférico; etiquetas y error de distancia.
- [ ] Ubicación precisa, aproximada y denegada en teléfonos físicos; sensor de pasos presente/ausente.
- [ ] Cinco fotografías reales: formatos, orientaciones, selección cancelada, errores y revisión visual.
- [ ] Reinicio del teléfono con registros ya guardados; confirmar tablas y fotos.
- [ ] Instalación y accesibilidad en API 26 y texto grande.
- [ ] Borrado con falta de espacio/errores reales de almacenamiento y reinicio durante el borrado.

No se ejecutan ni se afirman pruebas de RLS, cuentas, Storage, IA, mapa compartido,
puntos de servidor, BLE, batería de registro en segundo plano o validación clínica.
La detección local se detiene al ocultar la app y no sustituye PF-003.

---

## Histórico: PF-001 `0.1.0-beta.1`

Versión: `0.1.0-beta.1`.

## Verificación automática

| Comprobación | Estado |
|---|---|
| Compilación APK debug | Pasa: APK generado |
| Pruebas unitarias de validación y ViewModel | Pasa: 18 pruebas, 0 fallas, 0 errores, 0 omitidas |
| Android Lint | Pasa: 0 errores, 14 advertencias |
| Compilación de pruebas instrumentadas | Pasa; no equivale a ejecutarlas |
| Pruebas instrumentadas en dispositivo | No ejecutadas: `adb devices` no muestra equipos |
| Instalación y smoke test | No ejecutados: falta dispositivo/emulador |
| Inspección de permisos del APK | Pasa: sin Internet ni permisos sensibles |
| Firma del APK | Pasa: `apksigner verify`, firma debug v2 |

Las advertencias de Lint corresponden a versiones más recientes disponibles,
target API 35 y recomendación de KSP en lugar de kapt. No se creó baseline ni
se desactivó el chequeo de compatibilidad: se corrigió un atributo de tema API 27
para conservar soporte API 26.

Se ejecutaron 9 casos de `ProfileValidatorTest` y 9 de `ProfileViewModelTest`.
Los tests de Room se compilaron pero no se ejecutaron, por falta de dispositivo.

El permiso `com.pacefit.ai.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` se genera
por AndroidX y es de firma; no es un permiso sensible ni habilita acceso a Internet.

## Artefacto local

- Archivo: `app/build/outputs/apk/debug/app-debug.apk`.
- Tamaño: 10.221.560 bytes.
- SHA-256: `1202e6cf7befcedd3ca0558e89e28a343b678083ca55da76730616463162e4d6`.
- `apksigner` verifica una firma debug. La instalación aún no está comprobada.

No se ha ejecutado ninguna prueba de campo, BLE, GPS, batería, usuario o backend.
Esos módulos aún no existen y pertenecen a tickets posteriores.

## Comandos reproducibles

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest
adb devices
.\gradlew.bat :app:connectedDebugAndroidTest
```

Reportes locales (no versionados):

- `app/build/reports/tests/testDebugUnitTest/index.html`
- `app/build/reports/lint-results-debug.html`
- `app/build/outputs/androidTest-results/connected/`

## Checklist manual para cerrar PF-001

- [ ] Instalar y abrir en API 26+; registrar modelo, API y versión.
- [ ] Crear perfil válido con coma decimal.
- [ ] Cerrar completamente, reabrir y verificar persistencia.
- [ ] Editar y reabrir; comprobar que existe un solo perfil.
- [ ] Probar campos vacíos, valores límite y teclado decimal.
- [ ] Rotar con formulario sin guardar y cambiar de pestaña.
- [ ] Cancelar borrado y comprobar que conserva el perfil.
- [ ] Confirmar borrado; reabrir y comprobar perfil vacío.
- [ ] Comprobar funcionamiento en modo avión y texto grande.
- [ ] Ejecutar las pruebas instrumentadas de Room.

La compilación correcta no sustituye este checklist. PF-001 permanece en Testing
hasta reunir evidencia de ejecución en dispositivo o emulador.
