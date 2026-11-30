# PaceFit — Organización por tareas

## Integración PF-013 — quinta entrada Social

La comunidad añade una pestaña **Social** entre Actividad y Ciudad. La revisión
`0.3.0-beta.3` describe cuatro apartados porque es histórica; la barra actual tiene cinco.
La pantalla conserva la tarea dominante: elegir visibilidad, buscar corredores cercanos,
gestionar solicitudes/matches y conversar.

- La presencia es opt-in y solo se publica durante una actividad. La interfaz explica que no
  se comparten salud, rutas, fotos ni coordenadas exactas.
- Los bloqueos se confirman en un diálogo y eliminan match, mensajes y visibilidad de ambos.
- El chat muestra solo a los participantes, limita el texto a 500 caracteres y advierte que la
  moderación determinista del servidor bloquea enlaces, correos y teléfonos.
- La pantalla no se ha validado en dispositivo ni con dos cuentas; no se acredita aceptación
  física. Los detalles de verificación están en [VERIFICACION.md](VERIFICACION.md).

## Edición `0.3.0-beta.3` — revisión de distribución

La primera versión de esta edición todavía se veía confusa: el mapa compartía espacio con
etiquetas superpuestas, algunas tarjetas quedaban cortadas por la barra inferior y el mapa
con peso flexible dejaba los botones fuera del área visible en pantallas de 411×731 dp.
Esta revisión corrige esa distribución: cada pantalla tiene una sola tarea dominante y el
contenido largo se desplaza en lugar de recortarse. Conserva la paleta burdeos/coral, los
cuatro apartados y la versión `0.3.0-beta.3` (código 5), publicada en la rama
`integrante-4-diaz` (commit `b3ba594`).
La verificación se registra en [VERIFICACION.md](VERIFICACION.md).

### Qué cambia en la distribución

| Sección | Antes | Ahora |
|---|---|---|
| Inicio | Título grande y tarjetas que se cortaban | Tarjeta de acción, resumen real y accesos, con desplazamiento |
| Actividad | «Mis actividades» y la píldora de ubicación encima del mapa | Estado de ubicación fuera del mapa, mapa limpio y acciones bajo él |
| Ciudad | Chips Mapa/Lista y «Mis registros» flotando sobre el mapa | Mapa primero, luego las dos tareas, el acceso a registros y la lista aparte |
| Perfil | Tarjeta de salud y tarjetas sueltas difíciles de recorrer | Cuenta, datos de salud agrupados y un solo grupo de Ajustes/Privacidad |

El estado de ubicación («Estás aquí · precisión ±N m») y su botón viven ahora en una fila
propia encima del mapa; dentro del mapa solo quedan «Mi ubicación», «Ver todo el recorrido»
y la atribución de OpenStreetMap. Así el mapa es el mapa y no una mezcla de etiquetas.

El mapa tiene una altura reservada y el resto de la pantalla se desplaza. Esto corrige el
recorte que aparecía en pantallas de 411×731 dp, donde el mapa con peso flexible dejaba
los botones fuera del área visible. El botón «Mi ubicación» se centra en el usuario aunque
haya publicaciones en el mapa; solo un arrastre real desactiva el seguimiento.

### Cuatro entradas claras

| Sección | Tarea principal | Acciones secundarias |
|---|---|---|
| Inicio | Iniciar o volver a una actividad | Recoger residuos, reportar un problema y últimas actividades |
| Actividad | Ver el mapa y controlar la grabación | Mis actividades y detalle de un recorrido |
| Ciudad | Explorar el mapa o la lista | Recoger residuos, reportar un problema y Mis registros |
| Perfil | Consultar/editar medidas privadas | Mi cuenta, Ajustes y Privacidad y datos |

El historial ya no ocupa la pantalla de grabación. SQLite sigue disponible en
**Perfil → Ajustes → Avanzado → Ver tablas SQLite y directorios**.
Las preferencias técnicas de transporte quedan en Avanzado, no antes del mapa.
Las medidas se agrupan separadas de la información personal. La eliminación de cuenta
se despliega explícitamente dentro de Mi cuenta; no es la acción principal del perfil.

### El mapa no es una ubicación inventada

- Sin posición confirmada se muestra una vista general, no La Paz como si fuera el GPS.
- **Mi ubicación** solicita solo ubicación para consultar el mapa. No inicia una actividad
  ni pide pasos/notificaciones. Ver el mapa y grabar un recorrido son acciones diferentes.
- El punto azul y su círculo representan una posición reciente y su precisión.
  La posición aproximada se identifica expresamente; no se presenta como precisa.
- Una posición de más de 30 segundos deja de dibujarse como ubicación actual.
  Se rechazan coordenadas no finitas/fuera de rango y lecturas inválidas.
  Una lectura de red mucho menos precisa no desplaza inmediatamente un GPS reciente mejor.
- Al mover el mapa se deja de seguir la posición; Mi ubicación permite volver a centrarla.
  Solo un gesto real detiene ese seguimiento: los cambios internos de tamaño o cámara
  no se interpretan como un arrastre del usuario.
  **Ver todo** encuadra los puntos/marcadores del recorrido o las publicaciones.
- Un recorrido histórico y los marcadores de publicaciones no se etiquetan como tu posición.
- Hay mensajes para falta de permiso, ubicación desactivada, búsqueda sin señal y ausencia
  de conexión. Sin red pueden faltar calles: no se promete descargar mapas offline.
- OpenStreetMap mantiene su atribución y proveedor. Se utiliza el mapa base legible,
  sin el filtro de inversión cromática de beta2.
  Su vista nativa se recorta a su espacio para no dibujarse encima de los controles,
  también al aumentar el tamaño del texto.

La consulta de posición usa GPS/red de Android mientras una pantalla de mapa está visible.
Se detiene al ocultarla. No guarda una ruta, no sube ubicaciones ni necesita permiso de
ubicación en segundo plano. El servicio de grabación sigue siendo independiente y conserva
sus filtros más estrictos de precisión/antigüedad. Apagar la pantalla durante una grabación
no depende del ciclo de vida del mapa.

### Registrar un lugar sin escribir números

En el paso Ubicación de una recogida/aviso puedes:

1. Tocar el mapa para colocar o mover el marcador.
2. Centrar tu posición y elegir **Usar mi ubicación para este registro**.
3. Desplegar **Introducir coordenadas manualmente**, con coma decimal y sin permiso GPS.

Colocar el marcador no publica nada. Se mantienen la confirmación de clasificación,
el consentimiento local y la autorización separada para publicar.
La cuenta sigue siendo opcional para guardar registros privados.

### Cargas y operaciones críticas

Actualizar publicaciones no bloquea la navegación ni la consulta de datos privados.
La carga del mapa tiene su propio progreso/error: no ocupa el estado de una operación
de cuenta ni impide abrir un formulario privado. Un cambio de usuario cancela esa
carga y descarta resultados de la identidad anterior.
Los errores de cuenta y cargas se muestran en su contexto.
Eliminar una cuenta, recuperar una eliminación pendiente y cerrar la sesión global
conservan el bloqueo crítico para evitar operaciones solapadas. Una eliminación no se
presenta como terminada si falla la red.

Las contraseñas y OTP no entran en SavedState. La renovación de un token del mismo usuario
ya no vacía el mapa; el nombre público se consulta para esa cuenta y no sustituye un texto
que se esté editando. Salud, rutas, borradores, migraciones y archivos privados se preservan.

## Límites de aceptación

La captura de un emulador y una posición simulada prueban comportamiento técnico, no
usabilidad con personas ni exactitud GPS en la calle. Aprobaron 44 unitarias y 28 pruebas
instrumentadas en cada API 26/35, con el APK `6826c97f…`. Las capturas reales del emulador API 26
comprueban las cuatro secciones y Cuenta, el punto azul con una posición simulada/precisión,
el aviso de permiso denegado y el reflujo de las cuatro secciones al 200 %.
El mapa queda dentro de su espacio: el contenido ampliado se desplaza sin cubrir las acciones.
También se revisaron los avisos con ubicación desactivada y sin conexión en el emulador;
la vista general no conserva un punto azul como si siguiera siendo una posición válida.

No se acredita TalkBack completo: Lint conserva dos advertencias sobre el listener táctil de
la vista nativa del mapa, además de las recomendaciones de dependencias/herramientas.
Las pruebas físicas, cinco fotografías reales Gemini y recuperación integral del proveedor
permanecen separadas. Permisos aproximados, señal, red y persistencia deben contrastarse
también en un teléfono; esta revisión no los da por aprobados en campo.
