# PaceFit AI — Entrega de fase del Integrante 4

**Versión para entrega:** `0.3.0-beta.4` (código 6) · **Fecha de corte:** 01/12/2026

**Alcance:** PF-001, PF-007, PF-011 y PF-015 · **Rama de trabajo:** `integrante-4-diaz`

El paquete de evaluación incluye el APK, el código fuente y la evidencia ejecutada.
**PF-001 queda cerrado** según sus criterios. PF-007, PF-011 y PF-015 están
implementados para la demostración, con los criterios pendientes indicados abajo.

## Instalar y demostrar

1. Instalar `PaceFit-AI-0.3.0-beta.4.apk` del ZIP en Android 8 o posterior. Ese paquete
   conserva el APK de la fecha de corte y sus pruebas. El APK de compilación
   (`app/build/outputs/apk/debug/app-debug.apk`) puede contener revisiones posteriores,
   documentadas en [VERIFICACION.md](docs/VERIFICACION.md).
   Ambos se pueden instalar sobre un APK anterior con el mismo certificado, sin
   desinstalar ni borrar datos. Son APK de evaluación, no publicaciones de Play Store.
2. **Perfil → Perfil de salud:** crear y editar un perfil de prueba sin conexión.
   Volver a abrir la app y comprobar que sigue guardado.
3. **Actividad:** iniciar, pausar, continuar y finalizar un recorrido; abrir su mapa
   e historial. La ventana de detección se configura en **Perfil → Ajustes**.
4. **Ciudad:** crear una recogida o aviso con foto propia y clasificación manual.
   Guardarlo en **Mis registros**. Para demostrar la publicación, usar una cuenta de
   prueba, guardar el nombre en **Editar perfil** y confirmar qué se comparte.
   Ver el resultado en **Comunidad**, en el mapa o la lista.
5. **Perfil → Cuenta:** revisar las opciones de seguridad y borrado. Si se demuestra
   el borrado remoto, hacerlo únicamente con una cuenta desechable.

El perfil de salud y las rutas se guardan en SQLite/Room del teléfono. Cuenta y las
publicaciones consentidas usan Supabase Free. La inspección técnica de SQLite se
hace en Android Studio. [Arquitectura y almacenamiento](docs/SQLITE.md).

## Criterios para cerrar los tickets

| Ticket | Evidencia disponible | Pendiente de aceptación |
|---|---|---|
| **PF-001 · Perfil local** (RF01) | Creación, edición de un único perfil, migraciones y borrado confirmado. En API 26 se probó el flujo sin conexión tras cerrar y reabrir, y se conservó el borrador al rotar. Supabase no contiene columnas para estas medidas. | Ninguno para el ticket. La comprobación en un teléfono físico queda como prueba adicional de la fase. |
| **PF-007 · Transporte** (RF06) | Grabación, historial, detector y exclusión de segmentos no deportivos verificados con pruebas y GPS simulado. | Recorrido de campo con caminata, carrera y vehículo (minibús/Teleférico), distancias de referencia y continuidad de GPS. |
| **PF-011 · Seguridad y borrado** (RF16) | Acceso restringido, borrado real, purga de uso de IA ejecutada y restauración aislada de datos de aplicación desde una copia cifrada. | Acreditar recuperación integral de Auth/proveedor y la purga de copias cuando el equipo de respaldo no está disponible. En este proyecto Free no hay copias del proveedor ni PITR. |
| **PF-015 · Recogidas y reportes** (RF14) | Foto privada sin EXIF, clasificación manual, publicación consentida y puntos calculados por el servidor. Una respuesta real de Gemini con imagen sintética. | Cinco fotos propias autorizadas con revisión de resultados; aceptación con dos teléfonos, cuentas de prueba y permisos denegados. |

**APK SHA-256:** `601ef6e098e1d6b7d02a2d7dbeaf217737cc2db36d868a127f573e24ab6e8167`.

**Verificación:** 44 unitarias, 29 instrumentadas en cada API 26 y 35 y Lint con 0
errores (19 avisos). El flujo remoto usó cuentas desechables. [Registro de pruebas](docs/VERIFICACION.md) ·
[Guía de aceptación física](docs/ACEPTACION_FISICA.md) ·
[Restauración y retención](docs/RESPALDOS.md) · [Requisitos](TICKETS.md)

## Histórico de la fase anterior

**Fecha de corte histórica:** 29/11/2026 · **Versión publicada:** `0.3.0-beta.3` (código 5).

La revisión UX beta3 reorganiza mapa, actividad, historial y perfil; incorpora ubicación
real con precisión y recenterado, selección del lugar tocando el mapa y SQLite en
Ajustes → Avanzado. **Comprobada en emuladores y publicada en GitHub en la rama
`integrante-4-diaz` (commit `b3ba594`).**
Las pruebas automatizadas ya corresponden a beta3; la evidencia beta2 se conserva aparte.
Detalles: [docs/UX.md](docs/UX.md).

La aplicación Android, la base SQLite y el servidor Supabase están implementados.
La edición visual aplica el kit local oscuro burdeos/coral, ilustración nativa decorativa,
tarjetas, formularios y controles coherentes, sin inventar datos ni añadir módulos del prototipo.
La compilación UX beta3 aprobó 44 unitarias, Lint con 0 errores/19 advertencias y
28 instrumentadas en cada Android 8/API 26 y Android 15/API 35, con el mismo APK de
aplicación y de pruebas (`6826c97f…`), incluido el borrado real de la cuenta de prueba.
Se revisaron las cuatro secciones/Cuenta, el punto de posición simulado con precisión,
reflujo al 200 % y avisos de permiso, GPS desactivado y falta de red.
La evidencia de la edición anterior permanece separada; no verifica automáticamente este APK.
**La entrega original todavía no está cerrada al 100 %:** faltan probar Gemini con
cinco fotos y completar la aceptación en teléfonos físicos, incluido el flujo de correo desde el APK.
La clave/modelo Gemini ya se conectaron privadamente al servidor; se confirmó su presencia,
sin leer o publicar sus valores. La prueba controlada posterior recibió de Google
**HTTP 503 / `UNAVAILABLE`** con 3.8. Una alternativa manual **3.6 Flash** respondió
correctamente a una imagen sintética; quedó configurada sin activar pagos.
Eso no acredita las cinco fotos del usuario.
La recepción real Gmail y la confirmación pública ya aprobaron mediante el asistente de escritorio.
También aprobaron el respaldo cifrado de datos de aplicación y su ensayo de restauración
aislada. Se instaló y ejecutó la tarea local diaria/de inicio de sesión para copiar y purgar.
Esto no equivale a recuperar Auth/PITR ni a garantizar retención con el equipo apagado.
Repositorio e historial: [GitHub, rama `integrante-4-diaz`](https://github.com/JOSEALEJANDRODIAZALI88/PROY-DISPOSITIVOS-2/tree/integrante-4-diaz).
La publicación autorizada de esta actualización incorpora también la edición visual
`0.3.0-beta.2` en `integrante-4-diaz`, junto con su kit de referencia y documentación.
No incluye claves privadas, configuración local ni los APK de compilación.
Esta actualización incorpora los asistentes, la guía física, la revalidación del APK,
la recepción real de correo y el ensayo de respaldo, sin cerrar los pendientes externos.

### 1. Lo que ya estaba implementado en la fase anterior

### Interfaz y almacenamiento

- [x] Navegación por tareas en **Inicio, Actividad, Ciudad y Perfil**, sin una portada decorativa que oculte las acciones.
- [x] Mapa visible antes de iniciar una grabación, ubicación actual con precisión, recenterado y estados de permisos/señal.
- [x] Historial de actividades separado de los controles de grabación.
- [x] Perfil con resumen privado, edición, Mi cuenta, Ajustes y Privacidad; SQLite queda en Ajustes → Avanzado.
- [x] Estética burdeos/coral nativa conservada, contraste comprobado y controles de al menos 48 dp.
  La ilustración de corazón sigue siendo un componente decorativo, no una medición ni la tarea principal de Inicio.
- [x] Cuenta, ajustes, privacidad y visor SQLite como pantallas secundarias.
- [x] Crear, consultar, editar y eliminar el perfil de salud local.
- [x] SQLite persistente mediante Room, con diez tablas y migraciones 1 → 2 → 3 → 4.
- [x] Visor dentro de la app para consultar tablas, columnas, recuentos y filas.
- [x] Directorios privados para fotografías, con nombres UUID y JPEG sin EXIF de origen.
- [x] Borrado local con recuperación de operaciones interrumpidas.
- [x] Salud y rutas permanecen en el teléfono; no se suben a Supabase ni a Gemini.

### Actividad y transporte

- [x] Iniciar, pausar, continuar y finalizar una actividad.
- [x] Servicio en primer plano con notificación y grabación con pantalla apagada.
- [x] Guardar sesiones, puntos GPS y segmentos; mostrar mapa, historial y detalle.
- [x] Pasos y barómetro opcionales, según permisos y sensores disponibles.
- [x] Detector conservador que combina velocidad, pasos disponibles y actividad indicada por el usuario.
- [x] Conservar vehículos y segmentos desconocidos, excluyéndolos de los metros deportivos.

**Límite:** la actividad indicada por el usuario no equivale a reconocimiento automático
validado en campo. Las pruebas GPS ejecutadas utilizaron posiciones simuladas.

### Cuenta y servidor

- [x] Proyecto Supabase exclusivo desplegado en **Free**, sin modificar los otros proyectos.
- [x] Cuatro migraciones SQL y cuatro Edge Functions desplegadas.
- [x] Autenticación real, sesión cifrada con Android Keystore, renovación y cierre de sesión.
- [x] Pantalla para confirmar el correo mediante código y solicitar otro código.
- [x] Plantilla de correo OTP desplegada; el servidor utiliza **8 dígitos**.
- [x] Gmail SMTP configurado, manteniendo obligatoria la confirmación del correo.
- [x] Correo real recibido por el usuario, OTP público confirmado, sesión renovada/cerrada
  y cuenta temporal eliminada, comprobados con el asistente de escritorio.
- [x] Seguridad RLS, permisos restringidos y almacenamiento privado de fotografías.
- [x] Borrado de cuenta, registros y fotografías, con recuperación mediante recibo y purga local.
- [x] Secretos del servidor separados del APK; Android solo utiliza la configuración pública.

**Límite:** la recepción real se probó desde el asistente de escritorio, no desde un teléfono
físico. Los OTP administrativos de las instrumentadas no son la evidencia de esa recepción.

### Ciudad, plogging e incidencias

- [x] Formularios separados con fotografía, vista previa, clasificación, ubicación y consentimiento.
- [x] Selección del lugar tocando el mapa, uso explícito de la posición actual y coordenadas manuales desplegables.
- [x] Consulta aproximada del mapa sin rebajar los filtros GPS de una grabación; registros privados persistentes.
- [x] Clasificación manual disponible aunque Gemini no esté configurado.
- [x] Publicación explícita al servidor y mapa compartido para usuarios autenticados.
- [x] Puntos calculados por el servidor, sin confiar en los puntos enviados por el cliente.
- [x] Resolución y eliminación de registros propios.
- [x] Gateway de fotografía preparado para Gemini y cuota atómica de 40 llamadas por usuario/hora.
- [x] Clave/modelo Gemini desplegados en el proyecto autorizado, confirmados el 27/11/2026.
- [x] Gateway actualizado para el modelo configurado, esquema de respuesta y errores públicos seguros.
- [x] Diferenciar cuota, permisos, indisponibilidad, tiempo agotado y respuesta incompleta, sin reintentos automáticos.

**Límite:** 3.8 respondió 503; 3.6 aprobó una inferencia real sintética. Se conserva la
clasificación manual y las cinco fotografías del usuario siguen sin aprobarse.

### Herramientas de aceptación y respaldo

- [x] Analizador de tiempos GPS sobre copia SQLite privada, sin imprimir coordenadas ni salud.
- [x] Copia cifrada DPAPI de datos cloud de aplicación, excluyendo salud/rutas/contraseñas/sesiones.
- [x] Ensayo real de restauración en PostgreSQL aislado y fotos temporales verificadas.
- [x] Exclusión de cuenta eliminada, puntos recalculados y recuperación de uso/cuota no vacíos.
- [x] Rechazo de copias caducadas y purga acotada de prueba, con límite de 29 días.
- [x] Tarea Windows del usuario actual, sin contraseña guardada ni elevación, a las 03:00 y al iniciar sesión.
- [x] Ejecución real de la tarea: copia completa cifrada/descifrada y purga previa, resultado Windows 0.
- [x] No reutilizar copias parciales de ensayo: verificar procedencia completa, SHA-256 y descifrado.
- [x] Diario durable para recuperar solo cuentas temporales propias tras una interrupción.
- [x] Asistente privado de cinco fotos para Gemini, con recomprensión sin EXIF y revisión manual.

El asistente de IA registra fallos sin generar una aceptación falsa. No hay cinco inferencias
aprobadas. La copia DPAPI es
de aplicación, no Auth/PITR. La tarea ya está instalada/probada, pero necesita el equipo
encendido y el usuario conectado; la recuperación integral no está aceptada.

### 2. Pruebas aprobadas en la fase anterior

| Comprobación | Resultado registrado |
|---|---|
| Unitarias Android de la revisión UX | 44 aprobadas, incluidas seis de contraste y seis de posición |
| Pruebas instrumentadas en Android 8 / API 26 | 28 aprobadas en el APK beta.3 `6826c97f…` |
| Pruebas instrumentadas en Android 15 / API 35 | 28 aprobadas en el APK beta.3 `6826c97f…` |
| Lint de la revisión UX | 0 errores y 19 advertencias; no acredita TalkBack completo |
| Pruebas SQL del backend local | 34 aprobadas |
| Comprobaciones HTTP del backend local | 27 aprobadas |
| Comprobaciones HTTPS contra Supabase cloud | 27 aprobadas |
| Firma del APK actual | V2 verificada, un firmante |
| Correo real → OTP público → renovación/cierre → limpieza de prueba | Aprobado en el asistente de escritorio |
| Herramientas Python de aceptación/mantenimiento | 83 aprobadas; IA/SMTP/HTTP/ADB con dobles, no campo real |
| Política del gateway Gemini, Node/TypeScript | 12 aprobadas con Google simulado; tipos Deno aprobados en las cuatro funciones |
| Publicación Ciudad con foto preexistente y repetición del identificador | Regresión HTTPS aprobada: foto intacta, una fila, puntos sin duplicar y limpieza propia |
| Gemini con imagen sintética pública | Inferencia real aprobada en 3.6; 3.8 había respondido 503. No son cinco fotos reales del usuario |
| Copia cifrada → cuenta borrada excluida → datos/foto restaurados aisladamente | Aprobado; no recuperación del proveedor/Auth |
| Tarea diaria/logon → purga → captura completa cifrada | Aprobado; ejecución real y resultado Windows 0 |
| Inventario del proveedor en Free | 0 respaldos disponibles; PITR desactivado, sin activar pagos |

Son **28 casos instrumentados ejecutados en dos versiones: 56 ejecuciones**, no 56 casos distintos.
Las comprobaciones del backend se registraron en sus etapas correspondientes; el detalle y los
límites de cada ejecución están en [docs/VERIFICACION.md](docs/VERIFICACION.md).

Las pruebas Android contra cloud comprobaron rechazo de OTP incorrecto, aceptación de OTP válido,
login, publicación de foto, puntos del servidor, reapertura de sesión y borrado real de cuenta.
Los OTP de prueba se generaron por administración para cuentas desechables: **no se envió correo**.

### 3. Aceptación y publicación de la fase anterior

### A. Conectar y comprobar Gemini

- [ ] Revocar cualquier clave que se haya compartido en el chat y generar una **nueva**.
- [x] Introducir la clave únicamente en el formulario privado `scripts/configure-gemini.ps1`.
- [x] Confirmar uso gratuito, validar el modelo y pulsar **Guardar y conectar**.
- [x] Comprobar que los secretos quedaron desplegados en el proyecto autorizado.
- [ ] Ejecutar una inferencia real y validar cinco fotografías consentidas, incluyendo corrección manual.

**Pendiente actual:** ejecutar y revisar cinco inferencias con fotos consentidas.
Tras el 503 de 3.8 se comprobó la disponibilidad/cuota gratuita de 3.6 y se seleccionó
manualmente, sin cambiar la clave. Su única prueba sintética aprobó y la cuenta temporal
se eliminó. No se reenviaron las fotos del usuario, activaron pagos ni programaron
cambios de modelo o reintentos automáticos.
La revocación de claves
anteriores debe comprobarla el propietario en AI Studio; no se da por probada por esta conexión.
No enviar claves por chat ni guardarlas en este documento, Git o el APK. No activar facturación.
Asistente preparado: `python scripts/check-gemini.py`. Exige exactamente cinco fotos
autorizadas y revisión antes de registrar éxito; no publica fotos ni fabrica respuestas.

### B. Correo real — servicio aprobado; aceptación Android pendiente

- [x] Solicitar un correo por registro público normal, sin OTP administrativo.
- [x] Recibir el mensaje real en Gmail y pegar el código privadamente.
- [x] Verificar el código mediante Auth público, renovar/cerrar sesión y borrar la cuenta de prueba.
- [ ] Crear una cuenta propia desde el APK con un correo al que se tenga acceso.
- [ ] Completar también ese recorrido desde **Perfil → Cuenta** en un Android físico.
- [ ] Comprobar acceso, reenvío cuando corresponda, cierre y reapertura desde el APK.

El primer intento se reportó como no recibido y se corrigió el asistente para reconocer la respuesta
directa de GoTrue. En el siguiente envío autorizado, el usuario mostró el correo recibido y
completó la verificación: resultado **APROBADO**, registrado el 25/11/2026 a las 14:46:29 (-04).
La evidencia JSON sin correo, código ni tokens está en `app/build/verification/email-delivery/`.
Es una prueba real independiente de las 13 offline del asistente; no implica acceso al buzón
por el agente ni sustituye la aceptación Android.

### C. Validar GPS y transporte en un teléfono

- [ ] Instalar el APK en un Android físico y revisar permisos.
- [ ] Registrar al menos 20 minutos de actividad continua con pantalla apagada.
- [ ] Revisar continuidad del trazado y ausencia de huecos superiores a 30 segundos durante esa prueba.
- [ ] Probar caminar, correr, minibús y Teleférico; contrastar los segmentos y distancias.
- [ ] Comprobar pausa, continuación, finalización y persistencia tras reabrir.
- [ ] Revisar funcionamiento con sensores ausentes y permisos denegados o aproximados.

Estas pruebas requieren participación con un teléfono real; el emulador no las sustituye.
Se detectó un teléfono personal durante la edición visual, pero no se autorizó instalar,
borrar o instrumentar sus datos. Está disponible
`scripts/check-field-recording.py` para medir los tiempos de una copia privada cuando exista
la grabación; datos sintéticos no cierran este pendiente.

### D. Aceptación y operación

- [ ] Validar el uso con dos teléfonos y cuentas propias: mapa compartido y acciones de autor.
- [ ] Completar pruebas físicas de reinicio, uso sin conexión y recuperación al volver la red.
- [ ] Revisar texto grande, accesibilidad y errores de almacenamiento/espacio insuficiente.
- [x] Implementar copia cifrada de aplicación y comprobar restauración aislada sin la cuenta borrada.
- [x] Instalar mantenimiento diario/al iniciar sesión y comprobar una captura completa mediante la tarea real.
- [ ] Completar recuperación integral/proveedor y garantizar la operación/retención fuera de este equipo.
- [ ] Revisar periódicamente fallos y ejecuciones perdidas; la tarea no funciona con el usuario desconectado o el PC apagado.
- [ ] Mantener el límite Free: no habilitar servicios de pago para completar esas comprobaciones.
- [ ] Registrar evidencias antes de marcar los tickets como Done.

### E. Publicación funcional anterior — completada

- [x] Obtener autorización para publicar esta actualización.
- [x] Revisar cambios y secretos; excluir claves, configuración privada y archivos de compilación.
- [x] Preparar el commit y verificar su subida a `integrante-4-diaz`.
- [x] No sobrescribir `main` ni `primera-version`.

La publicación base del rediseño, integración cloud/OTP y pruebas corresponde
al commit `0d657107cc8db0cde9cf86a89dad4f242166cb42`. Se verificó el mismo hash
en la rama remota; `primera-version` conserva su commit anterior y no se creó ni modificó `main`.
La actualización posterior añade las herramientas y evidencias descritas en este documento.
Publicar código no cierra por sí solo la inferencia Gemini, la recuperación integral
ni la aceptación física.

### F. Verificación de la revisión UX — aprobada en emuladores dedicados

- [x] Compilar y ejecutar 44 unitarias y Lint para esta edición.
- [x] Verificar firma y configuración HTTPS pública.
- [x] Ejecutar las 28 instrumentadas en API 35 con el APK actual y comprobar hashes.
- [x] Ejecutar las 28 instrumentadas en API 26 con este mismo APK.
- [x] Verificar en el servidor el borrado de las cuentas temporales de ambas APIs.
- [x] Revisar las cuatro secciones y Cuenta con capturas reales del APK beta3.
- [x] Comprobar punto azul/precisión simulados y avisos de permisos, GPS desactivado y falta de Internet.
- [x] Revisar reflujo y mapa dentro de su espacio con fuente al 200 %.

Los informes API 26/35 actuales corresponden al hash `6826c97f…`; los anteriores se archivan
sin sobrescribir evidencia histórica. Usar únicamente emuladores desechables seleccionados
por serie. El teléfono personal conectado no se instala, desinstala ni instrumenta.
El resumen verificable está en `app/build/verification/ux/result.json`.
No se considera aprobada la usabilidad con personas ni TalkBack completo.

### 4. Estado histórico de los tickets incluidos

| Ticket | Ya implementado | Pendiente principal |
|---|---|---|
| PF-001 | Perfil local, SQLite, edición y borrado | Aceptación física completa; continúa en Testing |
| PF-007 | Detector integrado con sesiones y rutas | Validación de transporte y distancias en campo |
| PF-011 | RLS, Storage, borrado y ensayo de respaldo cifrado de aplicación probados | Recuperación integral/proveedor y purga operativa |
| PF-015 | Registros, fotos, publicación, mapa y puntos de servidor | Gemini real y fotografías reales |
| PF-003, dependencia necesaria | Grabación FGS, pausa, rutas y sensores opcionales | Prueba física prolongada |
| PF-010, dependencia necesaria | Auth/OTP Android; correo recibido y sesión probados en escritorio | Completar correo y sesión en teléfono físico |
| PF-012, dependencia necesaria | Tarea de fotografía, cuota y configuración privada conectada | Inferencia real; las otras tareas siguen en backlog |

No se consideran completados BLE, comidas, cálculos de salud, asesor semanal, chat,
zonas competitivas, PDF ni módulos opcionales. No forman parte de esta entrega autorizada.

### 5. APK y documentación de la fase anterior

- **APK:** `app/build/outputs/apk/debug/app-debug.apk`.
- **Tipo:** compilación debug para desarrollo, no publicación Play Store.
- **Tamaño del APK beta.3:** 19.137.595 bytes.
- **SHA-256 del APK beta.3:** `6826c97f146fd75d65cce2b2c7e3022186fb0a0183b6192c0d76b0173791bc07`.
- [Edición visual y referencias](docs/ESTETICA.md).
- [Organización UX y funcionamiento del mapa](docs/UX.md).
- [Evidencias y limitaciones](docs/VERIFICACION.md).
- [Configuración del servidor y asistentes privados](docs/SERVIDOR.md).
- [Tablas SQLite y directorios](docs/SQLITE.md).
- [Tickets y requisitos originales](TICKETS.md).
- [Guía de aceptación con un teléfono físico](docs/ACEPTACION_FISICA.md).
- [Respaldo cifrado, ensayo de restauración y límites](docs/RESPALDOS.md).

Este resumen describe el APK y las evidencias indicados. Una modificación posterior requiere
su propia verificación; no convierte automáticamente los pendientes en aprobados.
