# REDISEÑO VISUAL INTEGRAL — PACEFIT AI

## 1. Objetivo principal

Realiza un rediseño integral de la interfaz gráfica de la aplicación Android PaceFit AI, utilizando la imagen adjunta como referencia visual principal y obligatoria.

Quiero alcanzar la máxima fidelidad estética posible respecto a la referencia. No quiero una interpretación genérica, una interfaz simplemente inspirada en ella ni una plantilla convencional de fitness.

Replica su lenguaje visual, distribución, profundidad, iluminación, colores, proporciones, tipografía, componentes, transiciones y jerarquía gráfica, adaptándolos a las funcionalidades reales de PaceFit AI.

El resultado debe parecer una aplicación comercial premium, completamente terminada y lista para utilizarse.

## 2. Reglas fundamentales

- Analiza primero la imagen adjunta.
- Examina AGENTS.md y los archivos de diseño existentes.
- Conserva toda la lógica funcional del proyecto.
- No elimines funcionalidades existentes.
- No sustituyas funcionalidades reales por simulaciones.
- No modifiques innecesariamente la arquitectura, base de datos, servicios, permisos ni conexiones.
- No implementes funcionalidades pendientes sin autorización.
- Utiliza Kotlin, Jetpack Compose y los componentes nativos existentes.
- Evita cualquier diseño genérico de Material Design.
- No utilices plantillas predeterminadas.
- No agregues decoraciones innecesarias.
- No generes interfaces que visualmente parezcan plantillas creadas por inteligencia artificial.
- La referencia visual tiene prioridad sobre cualquier propuesta estética anterior.

## 3. Identidad visual obligatoria

Utiliza una estética deportiva, tecnológica, minimalista, sofisticada e inmersiva.

La aplicación debe transmitir precisión, movimiento, salud, tecnología y exclusividad.

### Paleta cromática

Utiliza los siguientes colores como aproximación inicial a la referencia:

| Elemento | Color |
|---|---|
| Negro principal | #000000 |
| Fondo secundario | #080808 |
| Superficie de tarjetas | #171717 |
| Superficie elevada | #202020 |
| Rojo principal | #FF0808 |
| Rojo intenso | #E60000 |
| Rojo profundo | #800D05 |
| Borgoña oscuro | #310703 |
| Texto principal | #FFFFFF |
| Texto secundario | #A7A7A7 |
| Texto desactivado | #666666 |
| Bordes sutiles | #292929 |
| Tarjetas claras | #FAFAFA |

No utilizar colores pastel, violetas, azules eléctricos ni tonalidades rosadas como colores predominantes.

Reservar otros colores únicamente para estados semánticos, accesibilidad y visualizaciones que los necesiten.

## 4. Fondo e iluminación

Reproduce el fondo característico de la referencia:

- Negro profundo como base.
- Iluminación radial roja en la esquina superior izquierda.
- Degradado progresivo desde rojo intenso hacia borgoña oscuro y negro absoluto.
- La mayor parte de la pantalla debe permanecer negra.
- La iluminación debe parecer ambiental, no una mancha de color.
- Evitar degradados lineales evidentes.
- Evitar efectos neón exagerados.
- Evitar fondos completamente rojos.
- Evitar texturas artificiales y partículas decorativas innecesarias.

Utilizar Brush.radialGradient y Canvas de Jetpack Compose cuando corresponda.

El efecto debe mantenerse coherente al navegar entre pantallas.

## 5. Tipografía

Reproducir la apariencia tipográfica de la referencia mediante una fuente sans-serif moderna, geométrica, limpia y ligera.

Utilizar preferentemente Manrope, Plus Jakarta Sans o una alternativa equivalente con licencia adecuada.

Características:

- Títulos con peso medio.
- Números grandes con peso ligero.
- Texto secundario discreto.
- Espaciado equilibrado.
- Jerarquía visual basada en tamaño y contraste.
- Evitar abusar de la negrita.
- Evitar textos innecesariamente grandes.
- Evitar utilizar mayúsculas en todos los encabezados.

Escala tipográfica orientativa:

- Títulos principales: 26–30 sp.
- Métricas principales: 48–64 sp.
- Métricas secundarias: 24–32 sp.
- Subtítulos: 14–16 sp.
- Etiquetas: 12–14 sp.
- Información complementaria: 11–12 sp.

Adaptar correctamente a fontScale y accesibilidad.

## 6. Geometría y distribución

Reproducir la distribución compacta y elegante de la imagen.

- Margen horizontal: 18–22 dp.
- Separación entre tarjetas: 8–12 dp.
- Espaciado entre secciones: 16–24 dp.
- Bordes redondeados de tarjetas: 22–28 dp.
- Bordes de botones: 14–20 dp.
- Controles circulares para acciones rápidas.
- Áreas táctiles mínimas de 48 dp.
- Distribución adaptable a diferentes tamaños de pantalla.
- Respetar las barras del sistema y sus insets.

Evitar tarjetas excesivamente grandes, espacios vacíos injustificados y componentes que desperdicien superficie útil.

## 7. Sistema de tarjetas

Crear un sistema de tarjetas reutilizables con tres variantes.

### Tarjetas oscuras

- Fondo negro elevado o gris carbón.
- Bordes redondeados.
- Degradado muy sutil.
- Iluminación roja ambiental cuando corresponda.
- Sin bordes gruesos.
- Sin sombras exageradas.
- Contenido organizado y compacto.

### Tarjetas claras

Utilizarlas estratégicamente para destacar información importante, tal como sucede en la referencia.

- Fondo blanco cálido o gris extremadamente claro.
- Texto negro.
- Gráficos rojos.
- Botones rojos.
- Esquinas amplias y redondeadas.
- Contraste alto respecto al fondo general.

No convertir toda la aplicación en una interfaz blanca.

### Tarjetas de métricas

- Números protagonistas.
- Unidades pequeñas.
- Gráficos minimalistas.
- Información complementaria discreta.
- Indicadores visuales sin saturación.

## 8. Navegación inferior

Reemplazar la apariencia convencional de la navegación inferior por una barra flotante de estilo cápsula.

Características:

- Fondo gris carbón.
- Forma completamente redondeada.
- Posición inferior centrada.
- Iconos monocromáticos a trazos.
- Distribución equilibrada.
- Indicador activo circular blanco.
- Icono activo negro.
- Iconos inactivos blancos o gris claro.
- Transición fluida al cambiar de sección.
- Sin bordes gruesos ni etiquetas invasivas.

Mantener las cinco secciones reales de PaceFit AI:

1. Inicio.
2. Actividad.
3. Ciudad.
4. Comunidad.
5. Perfil.

No cambiar la arquitectura de navegación únicamente por motivos estéticos.

## 9. Iconografía

Todos los iconos deben pertenecer al mismo sistema visual.

- Estilo outline o line art.
- Trazos finos y consistentes.
- Extremos redondeados.
- Geometría limpia.
- Iconos reconocibles.
- Sin emojis.
- Sin ilustraciones infantiles.
- Sin iconos de diferentes estilos mezclados.

Utilizar vectores SVG adaptados a Android VectorDrawable o ImageVector cuando sea necesario.

## 10. Rediseño de las pantallas

### Inicio

Crear un dashboard premium de bienestar.

Incluir, según las funcionalidades disponibles:

- Saludo personalizado.
- Avatar circular.
- Resumen diario.
- Actividad física.
- Distancia recorrida.
- Hidratación.
- Frecuencia cardíaca.
- Energía estimada.
- Accesos a nutrición y servicios de salud.

Utilizar tarjetas blancas estratégicas para las métricas principales y tarjetas oscuras para información complementaria.

Mantener una jerarquía visual similar a la primera pantalla de referencia.

### Actividad

Priorizar el mapa y la actividad física.

- Mapa real integrado con la estética oscura.
- Ruta GPS en rojo intenso.
- Distancia como métrica principal.
- Cronómetro.
- Ritmo.
- Desnivel.
- Altitud.
- Pulso cuando exista una fuente válida.
- Controles de comenzar, pausar, reanudar y finalizar.

Los controles deben integrarse visualmente con el mapa mediante paneles redondeados.

No reemplazar mapas reales por imágenes decorativas.

### Salud

Adaptar el lenguaje visual de la pantalla central de referencia.

- Representación visual del corazón.
- Métricas de frecuencia cardíaca.
- Gráficos dinámicos.
- Tarjetas superpuestas.
- Iluminación roja controlada.
- Fondo negro profundo.

Cuando se utilicen modelos anatómicos, deben ser recursos de alta calidad, correctamente proporcionados y optimizados.

El corazón será un elemento decorativo, no una representación clínica en tiempo real.

No presentar un electrocardiograma real si el dispositivo solamente mide frecuencia cardíaca.

### Nutrición

- Fotografías de alimentos cuando estén disponibles.
- Tarjetas oscuras y claras equilibradas.
- Distribución limpia de nutrientes.
- Gráficos circulares minimalistas.
- Diario de alimentos.
- Reconocimiento fotográfico mediante IA cuando esté implementado.
- Confirmación manual de resultados.

No inventar resultados nutricionales ni inferencias.

### Inteligencia artificial

Diseñar las interfaces disponibles de IA con una apariencia integrada en el sistema.

- Fondo negro.
- Indicadores rojos discretos.
- Animaciones de procesamiento.
- Tarjetas de resultados.
- Estados de carga y error elegantes.
- Alternativas manuales cuando corresponda.

No utilizar ilustraciones genéricas de robots ni cerebros digitales.

### Ciudad

Mantener un diseño centrado en el mapa.

- Mapa real de La Paz.
- Marcadores minimalistas.
- Reportes urbanos.
- Registro de plogging.
- Paneles inferiores flotantes.
- Filtros compactos.
- Tarjetas de incidencias.

Las categorías pueden tener colores semánticos cuando sea necesario, manteniendo la identidad general.

### Comunidad

- Avatares circulares.
- Publicaciones organizadas.
- Tarjetas minimalistas.
- Actividad compartida.
- Interacciones mediante iconos a trazos.
- Detalles de publicaciones.
- Transiciones fluidas.

Conservar las restricciones de privacidad existentes.

### Historial

Reproducir la organización visual de la tercera pantalla de referencia.

- Selector horizontal de fechas.
- Fecha activa dentro de un círculo blanco.
- Fechas inactivas sobre superficies oscuras.
- Tarjetas ordenadas cronológicamente.
- Gráficos rojos minimalistas.
- Valores destacados en blanco.
- Estados vacíos elegantes.
- Información secundaria discreta.

### Perfil y configuración

- Avatar circular.
- Información personal.
- Tarjetas agrupadas por categorías.
- Configuración de cuenta.
- Privacidad.
- Permisos.
- Ajustes avanzados.

Evitar interfaces que parezcan menús predeterminados de Android.

### Inicio de sesión y registro

- Fondo negro con iluminación roja superior.
- Identidad PaceFit AI.
- Campos oscuros redondeados.
- Botones rojos sólidos.
- Validaciones integradas.
- Transiciones suaves.
- Sin imágenes decorativas innecesarias.

Conservar el flujo real de autenticación y verificación.

## 11. Gráficos y visualizaciones

Crear gráficos personalizados mediante Canvas de Jetpack Compose cuando sea necesario.

Características:

- Líneas rojas finas.
- Curvas suaves.
- Marcadores circulares.
- Cuadrículas discretas.
- Etiquetas pequeñas.
- Animaciones progresivas.
- Rellenos degradados únicamente cuando aporten información.
- Valores interactivos mediante selección táctil.

Los gráficos deben representar datos reales disponibles.

No generar datos ficticios para aparentar que una funcionalidad está implementada.

## 12. Animaciones y microinteracciones

La aplicación debe sentirse fluida, reactiva y premium.

Implementar animaciones coherentes en:

- Navegación entre pantallas.
- Cambio de pestañas.
- Aparición de tarjetas.
- Selección de botones.
- Actualización de métricas.
- Expansión de paneles.
- Apertura de menús.
- Aparición de gráficos.
- Selección de fechas.
- Estados de carga.
- Confirmaciones.
- Transiciones de actividad.
- Aparición y desaparición de diálogos.

Utilizar según corresponda:

- AnimatedVisibility.
- AnimatedContent.
- animateFloatAsState.
- animateColorAsState.
- animateDpAsState.
- updateTransition.
- Animatable.
- spring.
- tween.
- graphicsLayer.

Parámetros orientativos:

- Microinteracciones: 100–180 ms.
- Transiciones normales: 220–350 ms.
- Entrada de pantallas: 300–450 ms.
- Gráficos: 500–900 ms.
- Rebotes suaves y controlados.

Añadir una ligera reducción de escala al pulsar botones, sin comprometer las áreas táctiles.

Respetar las preferencias del sistema relacionadas con animaciones y accesibilidad.

No utilizar animaciones innecesarias que consuman batería o reduzcan el rendimiento.

## 13. Identidad de PaceFit AI

El icono debe mantener coherencia con la estética de referencia.

- Fondo negro profundo.
- Iluminación roja ambiental.
- Símbolo abstracto que represente movimiento y bienestar.
- Trazos limpios.
- Máximo dos elementos visuales principales.
- Sin conjuntos de edificios, alimentos, corazones y personas dentro del mismo icono.
- Reconocible en tamaños pequeños.
- Sin bordes blancos externos.
- Sin efectos exagerados.

Crear recursos adaptativos de Android y una variante de marca completa para las pantallas de acceso.

## 14. Sistema de diseño centralizado

Centralizar los colores, tipografía, dimensiones, formas, animaciones y componentes reutilizables.

Adaptar los componentes existentes o crear únicamente los necesarios:

- PaceTheme.
- PaceBackground.
- PaceCard.
- PaceLightCard.
- PaceMetricCard.
- PacePrimaryButton.
- PaceSecondaryButton.
- PaceFloatingNavigation.
- PaceIconButton.
- PaceTextField.
- PaceChart.
- PaceMapCard.
- PaceDateSelector.
- PaceBottomSheet.
- PaceLoadingIndicator.
- PaceEmptyState.
- PaceErrorState.

Evitar duplicación de componentes y estilos definidos de manera independiente en cada pantalla.

## 15. Rendimiento

La estética no debe perjudicar el funcionamiento.

- Objetivo de fluidez de 60 FPS en dispositivos compatibles.
- Minimizar recomposiciones innecesarias.
- Evitar animaciones simultáneas costosas.
- Optimizar imágenes.
- Utilizar recursos vectoriales.
- Mantener un consumo razonable de memoria.
- Evitar bloquear el hilo principal.
- Mantener compatibilidad con la versión mínima de Android establecida en el proyecto.

## 16. Preservación funcional

Conservar estrictamente:

- Room y SQLite.
- Migraciones existentes.
- Supabase.
- Autenticación y verificación de correo.
- Servicios GPS.
- Registro de actividades.
- Mapas OSM.
- Gestión de fotografías.
- Integración de IA autorizada.
- Publicaciones urbanas.
- Privacidad y consentimiento.
- Permisos de Android.
- Manejo de errores.
- Funcionamiento sin conexión disponible.

No introducir claves privadas en el APK.

No modificar servicios externos, planes de facturación ni infraestructura sin autorización.

## 17. Verificación visual

Comparar el resultado directamente con la imagen adjunta.

Verificar:

- Fidelidad de colores.
- Distribución.
- Iluminación.
- Tamaño de textos.
- Redondeado.
- Proporciones.
- Iconografía.
- Contraste.
- Espaciado.
- Navegación.
- Gráficos.
- Tarjetas.
- Coherencia entre pantallas.

Generar capturas reales desde un emulador autorizado y utilizarlas para corregir las diferencias visuales.

Probar diferentes resoluciones y tamaños de fuente.

No declarar que una pantalla fue verificada si únicamente se modificó su código.

## 18. Criterios de rechazo

El resultado será considerado incorrecto si presenta:

- Estética genérica de Material Design.
- Colores morados o rosados predominantes.
- Fondos excesivamente rojos.
- Sombras exageradas.
- Efectos neón innecesarios.
- Tarjetas saturadas.
- Iconos inconsistentes.
- Márgenes desordenados.
- Textos recortados.
- Animaciones bruscas.
- Componentes sin funcionamiento.
- Pantallas incompletas.
- Funcionalidades reales reemplazadas por simulaciones.
- Diferencias visuales importantes respecto a la referencia.

## 19. Entrega final

No quiero únicamente una explicación, un boceto, una maqueta HTML ni una propuesta conceptual.

Implementa el rediseño directamente sobre el proyecto Android existente.

Entrega:

- Código funcional modificado.
- Sistema de diseño reutilizable.
- Interfaces completas correspondientes al alcance autorizado.
- Recursos gráficos optimizados.
- Animaciones implementadas.
- APK compilado.
- Capturas reales de las pantallas verificadas.
- Resultados de las pruebas ejecutadas.
- Resumen de archivos modificados.
- Registro de limitaciones y funcionalidades pendientes.

Realiza las comprobaciones de compilación, pruebas unitarias y lint utilizando las instrucciones del repositorio.

No avances automáticamente a otros tickets.

No declares el trabajo terminado si todavía existen errores de compilación, componentes recortados o problemas visuales conocidos.

## 20. Instrucción final prioritaria

La imagen adjunta es la referencia estética definitiva.

No quiero una aplicación que simplemente tenga colores negros y rojos. Quiero que PaceFit AI reproduzca el mismo lenguaje de diseño, la misma sofisticación visual, el mismo equilibrio de iluminación, la misma geometría, la misma organización de métricas y la misma sensación de producto premium.

Adapta el contenido a PaceFit AI sin perder la esencia visual de la referencia.

Prioriza calidad, precisión, coherencia, fluidez y funcionalidad sobre la cantidad de elementos decorativos.

No entregues una interfaz genérica. Construye una experiencia visual completa y profesional.