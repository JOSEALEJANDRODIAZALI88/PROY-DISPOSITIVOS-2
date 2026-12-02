# PaceFit AI — Kit de interfaces v2

Referencia visual: Heart Health Monitoring App, NexUX Lab (Dribbble). Adaptación original de estilo; no incluye recursos del autor. Basado en las secciones 5.3, 5.4, 6.10, 6.11 y 7.1 del informe PaceFit AI.

## Cómo usar

1. Extraer el ZIP. Abrir PaceFit_Studio.html en Chrome o Edge. No requiere servidor, instalación ni conexión a internet.
2. Usar el índice lateral o la galería para visualizar las 36 vistas. Desplazar verticalmente el teléfono cuando sea necesario.
3. Importar las PNG en Figma como referencia, usando un frame de 390 × 844. Las capturas de desplazamiento muestran el contenido por debajo del primer viewport. Las imágenes son referencias raster, no capas nativas de Figma.
4. Replicar las tarjetas, campos y gráficos mediante Jetpack Compose. El archivo HTML contiene el CSS y los SVG originales para inspección.

## Tokens de diseño

| Token | Valor | Uso |
|---|---|---|
| Background | #100C0D | Fondo |
| Surface | #1B1517 | Tarjetas |
| Surface variant | #261B1E | Controles |
| Primary | #FF5C58 | Acción principal |
| Accent | #FF9180 | Énfasis |
| On background | #FFF7F5 | Texto principal |
| Muted | #B4A3A8 | Texto secundario |
| Outline | #39292E | Bordes |
| Success | #91D4B3 | Estado favorable |
| Info | #94C6FF | Información |
| Warning | #FFC68B | Avisos |

Medidas de referencia: 390 × 844; margen 20 dp; espaciado 8/12/16/24 dp; tarjetas 22 dp; campos 13 dp; botones 16 dp y mínimo 48 dp de alto; barra inferior 68 dp más insets del sistema según dispositivo. Tipografía Roboto / sistema; títulos 27 sp, datos principales 48 sp, datos secundarios 25 sp, cuerpo 14 sp, etiquetas 12 sp. Adaptar a fontScale e insets reales; probar TalkBack y contraste.

## Inventario y trazabilidad

| N.º | Módulo | Pantalla | Requisito | Función de referencia |
|---:|---|---|---|---|
| 01 | Acceso | Bienvenida | RF16 | Presentación, registro e inicio de sesión. |
| 02 | Acceso | Iniciar sesión | RF16 | Correo, contraseña, validación y sesión. |
| 03 | Acceso | Crear cuenta | RF16 | Registro y aceptación explícita. |
| 04 | Acceso | Perfil de salud | RF01 | Peso, estatura, edad y sexo; datos locales. |
| 05 | Acceso | Permisos y consentimiento | RNF01/02/10 | Permisos separados; opción de continuar sin compartir ubicación social. |
| 06 | Salud | Inicio / resumen | RF02–04 | Dashboard del día y accesos a módulos. |
| 07 | Salud | Frecuencia cardíaca | RF05 | Pulso, tendencia y origen de lectura. No ECG. |
| 08 | Salud | Conectar smartband | RF05 | Escaneo BLE y alternativa manual. |
| 09 | Salud | Hidratación | RF04 | Consumo registrado y estimaciones identificadas. |
| 10 | Salud | Radiación UV | RF04 | Índice estimado y protección solar. |
| 11 | Salud | Nutrición | RF07 | Diario de comidas y alimentos locales. |
| 12 | Salud | Añadir alimento | RF07 | Selección, porción y confirmación. |
| 13 | Salud | Reconocer plato | RF07 | Foto, sugerencia de IA y corrección manual. |
| 14 | Salud | Aclimatación | RF09 · opcional | Seguimiento orientativo y estado diario. |
| 15 | Salud | Cuestionario | RF09 · opcional | Síntomas y aviso de urgencia; no diagnóstico. |
| 16 | Actividad | Preparar actividad | RF02 | Modo, estado GPS y banda. |
| 17 | Actividad | Actividad en curso | RF02/03/05/06 | Mapa, tiempo, ritmo, pulso, altitud y control. |
| 18 | Actividad | Resultado de actividad | RF03/04 | Desnivel, estimaciones y explicación de esfuerzo. |
| 19 | Actividad | Historial | RF02/11 | Actividades, tendencias y acceso a reporte. |
| 20 | Actividad | Comparar rutas | RF10 · opcional | Distancia, tiempo, desnivel y energía estimada. |
| 21 | IA | Asistente IA | RF08 | Contexto de 7 días, consentimiento y conversación. |
| 22 | IA | Dibujo GPS | RF15 · opcional | Generar figura, ajustar escala y visualizar. |
| 23 | Comunidad | Corredores cercanos | RF13 | Ubicación aproximada, visibilidad opt-in. |
| 24 | Comunidad | Solicitudes y match | RF13 | Aceptar, ignorar y matches. |
| 25 | Comunidad | Chat de match | RF13 | Mensajes y bloqueo. |
| 26 | Comunidad | Conquista de zonas | RF12 | Cuadrícula, dueño semanal y leyenda. |
| 27 | Comunidad | Clasificación | RF12 | Clasificación semanal por zonas. |
| 28 | Ciudad | Ciudad mejor | RF14 | Mapa de incidencias y plogging. |
| 29 | Ciudad | Crear reporte | RF14 | Foto, categoría y confirmación. |
| 30 | Ciudad | Detalle de reporte | RF14 | Estado y acción de resolver propio reporte. |
| 31 | Ciudad | Registrar plogging | RF14 | Foto, categoría, cantidad y puntos estimados. |
| 32 | Cuenta | Perfil y ajustes | RF01/16 | Separación entre datos privados y públicos. |
| 33 | Cuenta | Privacidad y cuenta | RF16/RNF10 | Consentimientos, bloqueo y borrado. |
| 34 | Cuenta | Exportar reporte | RF11 | Previsualización, intervalo y exportación local. |
| 35 | Estados | Sin conexión | RNF02/08 | Funciones locales disponibles; servicios remotos desactivados. |
| 36 | Estados | Permiso / IA no disponible | RNF08 | Errores recuperables, respaldo y ruta alternativa. |

## Componentes reutilizables en Compose

- PaceTopBar: título, contexto, botón de regreso y acción opcional.
- PaceMetricCard: icono, valor, unidad, etiqueta de origen/estimación.
- PaceHeroCard: superficie con degradado y gráfico SVG convertido a Canvas o VectorDrawable.
- PacePrimaryButton / PaceSecondaryButton: estado activo, deshabilitado y carga.
- PaceMapCard: AndroidView con mapa OSM real, atribución y manejo de permisos.
- PaceLineChart / PaceBarChart: Canvas con descripción accesible.
- PaceStatusNotice: texto + icono + color semántico; no depender solo del color.
- PaceBottomNavigation: Inicio, Actividad, IA, Comunidad, Perfil; Ciudad y Zonas bajo Comunidad.
- PaceTextField / PaceSwitch / PaceChip: controles Material 3.

## Flujos de navegación

Acceso → Registro → Perfil de salud → Permisos → Inicio.
Inicio → Actividad → En curso → Confirmación → Resultado → Historial / Asesor.
Inicio → Nutrición → Registro manual o Foto → Confirmación → Diario.
Comunidad → Solicitudes → Match → Chat → Bloqueo.
Comunidad → Zonas → Ranking; Comunidad → Ciudad → Reporte o Plogging.
Perfil → Privacidad / Dispositivos / Exportación.

## Alcance y verificación

Las 36 vistas fueron renderizadas en Chromium. Se comprobaron cambios de hidratación, pausa/finalización de actividad, conversación simulada, aceptación de solicitud y navegación de galería. El entorno bloqueó navegación file://, por lo que las pruebas cargaron el HTML directamente en Chromium. No se validaron sensores, servicios, fórmulas clínicas, accesibilidad completa ni compilación Android. La foto se previsualiza localmente; no se implementa reconocimiento real ni persistencia. Las cifras, rutas, clasificaciones, ubicaciones y usuarios son ficticios. La escala de aclimatación requiere validación antes de implementarse. Las vistas RF09, RF10 y RF15 son opcionales según el informe. El estilo y la distribución de 36 vistas son decisiones de diseño propuestas, no una exigencia textual del informe.