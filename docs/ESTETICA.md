# Estética PaceFit

## Edición negra y roja

La especificación vigente es [`estetica nueva.md`](../recursos/estetica/estetica%20nueva.md).
La imagen de referencia de las pantallas mencionada allí no estaba en los recursos del proyecto;
se aplicaron las indicaciones escritas. Para el icono adaptativo y la marca de Cuenta se usó
[`Icono PaceFit AI en rojo y negro.png`](../recursos/icono/Icono%20PaceFit%20AI%20en%20rojo%20y%20negro.png).

- `PaceFitTheme.kt`, `PaceComponents.kt` y `components/PaceButtons.kt` concentran la paleta,
  Manrope (licencia SIL OFL 1.1 en `res/raw/manrope_ofl.txt`), el resplandor radial,
  tarjetas, métrica clara, estados y botones.
- `AppShell.kt` da estilo de cápsula a las cinco secciones y mantiene las rutas existentes.
  Inicio muestra el avatar cuando está disponible y el recuento real de recorridos de hoy.
- `MapPanel.kt` oscurece solo las teselas OSM. La Paz es el encuadre inicial de Ciudad
  sin señal; el indicador de posición sigue apareciendo únicamente con una ubicación real.
- Los historiales filtran fechas de registros existentes. `components/ElevationChart.kt`
  representa las muestras reales de altitud del recorrido y ofrece selección táctil y por deslizador.
- Inicio y Ciudad incluyen ilustraciones vectoriales decorativas de un trayecto
  y un paisaje urbano. Las tarjetas oscuras usan texto claro explícito, aunque
  su fondo se dibuje aparte del componente de Material.
- Salud conserva el corazón decorativo y los datos privados. No se introdujeron mediciones
  inventadas, nutrición, pulso sin fuente ni cambios de base de datos o servicios.

## Edición borgoña y coral `0.3.0-beta.2` (histórica)

## Referencias y alcance

La referencia principal es `recursos/estetica/PaceFit_Studio.html`, acompañada por
`LEEME_Guia_de_replicacion.md` y el enlace Dribbble de `sito_web.txt`.
El sitio externo no permitió inspeccionar su imagen en la consulta automática; no se afirma
una reproducción píxel a píxel del trabajo de Dribbble. Se adapta el kit local, cuya guía
describe sus SVG como originales, en componentes Android nativos.

El cambio se aplica a **todas las pantallas que existen en la aplicación**, incluidos
formularios, historial, detalles, ajustes, cuenta, confirmación por código y visor SQLite.
La galería de 36 vistas y su marco de navegador no se convierten en funcionalidades:
se mantienen Inicio, Actividad, Ciudad y Perfil. No se agregan módulos de BLE, comidas,
asesor, chat, zonas o PDF ni las cifras ficticias del prototipo.

## Sistema visual

| Uso | Color |
|---|---|
| Fondo oscuro | `#100C0D` |
| Superficie | `#1B1517` |
| Superficie secundaria | `#261B1E` |
| Coral principal | `#FF5C58` |
| Acento albaricoque | `#FF9180` |
| Texto principal | `#FFF7F5` |
| Texto secundario | `#B4A3A8` |
| Bordes decorativos | `#39292E` |
| Bordes de controles, reforzados para contraste | `#866571` |
| Éxito / información / aviso | `#91D4B3` / `#94C6FF` / `#FFC68B` |

- Tarjetas de 22 dp, campos de 13 dp, botones de 16 dp y márgenes de 20 dp.
- Botón principal con degradado coral y texto oscuro, no blanco de bajo contraste.
- Tipografía del sistema: titulares de 27 sp, métrica destacada de 48 sp y cuerpo de 14/16 sp.
- Controles propios de al menos 48 dp; chips y acciones se distribuyen en filas adaptables.
- Las métricas pasan a columna con poco espacio o fuente ampliada.
- Barras del sistema oscuras, iconos semánticos, estados de carga y avisos con texto e icono.
- No hay dependencias de fuentes remotas ni una WebView para representar la interfaz.

## Ilustración y datos reales

El corazón del kit se dibuja con `Canvas`, degradados y trazos nativos. Es decorativo:
la pantalla lo identifica como **«Ilustración decorativa · sin lectura cardíaca»**.
La cifra destacada cuenta actividades finalizadas reales; no representa pulsaciones.
Los demás contadores proceden de los registros existentes, con cero y estados vacíos honestos.

El mapa sigue siendo OpenStreetMap/osmdroid con atribución visible, no el SVG de demostración.
Un filtro visual nocturno adapta las teselas existentes sin cambiar proveedor ni coordenadas.
Las rutas conservan sus puntos y cortes temporales; coral identifica segmentos activos,
ámbar los de vehículo y gris los indeterminados. La clasificación no se expresa solo con color.

## Organización del código

- `ui/theme/PaceFitTheme.kt`: colores, tipografía y formas.
- `ui/components/PaceButtons.kt`: botones y chips comunes.
- `ui/components/HeartArtwork.kt`: ilustración nativa decorativa.
- `ui/PaceComponents.kt`: páginas, tarjetas, héroes, avisos y métricas adaptables.
- `ui/AppShell.kt` y pantallas existentes: distribución y contenido real.

No cambia el esquema Room 3, la persistencia de borradores, los archivos privados,
las migraciones, los servicios remotos ni los permisos. La salud sigue siendo local;
contraseñas y códigos no se guardan en el estado restaurable. La edición visual incrementa
`versionCode` a 4 para permitir actualizar sin desinstalar.

## Verificación

Las etiquetas inferiores mantienen su nombre semántico completo y una sola línea visual:
con fuente ampliada pueden usar puntos suspensivos en vez de partir una palabra por la mitad.
El contenido de las páginas continúa siendo desplazable y las métricas pasan a columna.

La edición aprobó 38 unitarias (seis de contraste), 24 instrumentadas en cada API 26/35
y Lint con cero errores y 17 advertencias. Se revisaron capturas reales de las cuatro
secciones y Cuenta, además de Inicio/Perfil con fuente al 200 %. Una prueba UI existente
comprueba que el corazón se identifica como decorativo. Esto no acredita TalkBack ni
aceptación física completa. Hash, informes y límites:
[`VERIFICACION.md`](VERIFICACION.md).

Los ensayos Android deben dirigirse por número de serie a un **emulador dedicado desechable**.
No ejecutar `connectedDebugAndroidTest` indiscriminadamente cuando haya un teléfono personal
conectado: Gradle puede desinstalar la aplicación y borrar sus datos. La creación de esta
edición no autoriza instalar, borrar o instrumentar el teléfono conectado.
