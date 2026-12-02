# PaceIA — Guía de configuración, arquitectura y pruebas

## 1. Configuración (local, NO versionada)
1. Copia `local.properties.example` a `local.properties` (Android Studio ya lo crea con `sdk.dir`) y añade:
   ```
   SUPABASE_URL=https://TU-PROYECTO.supabase.co
   SUPABASE_ANON_KEY=<clave anon/public>
   AI_ENDPOINT=            # opcional, HTTPS, proxy propio hacia tu modelo de IA
   ```
   También sirven variables de entorno con los mismos nombres. **Nunca uses `service_role`**: se compila dentro del APK.
2. En Supabase → SQL Editor ejecuta `supabase/schema.sql` (tablas `profiles` y `shared_routes`, RLS, trigger, bucket `avatars`).
3. Authentication → Providers → Email. Si activas "Confirm email", tras registrarte debes confirmar el correo.
4. Sin estas claves la app funciona igual en modo local; Perfil lo indicará.

Contrato del endpoint de IA (opcional): `POST {"prompt","points","format":"normalized_xy","sketch":[[x,y]..]}` →
`{"closed":bool,"points":[[x,y]..]}`. La respuesta se valida siempre (40–120 puntos, 0..1, finitos). No hay clave de IA en el APK;
si tu proxy requiere autenticación, resuélvela en el servidor.

## 2. Arquitectura (paquete `com.example.paceia`)
| Paquete | Contenido |
|---|---|
| `ui/` | Pantallas por pestaña (Actividad, Pulso, Rutas, Informe, Perfil), vistas `DrawingView` y `RouteMapView`, helpers de diseño `Ui.kt` (paleta oscura/lima). |
| `ble/` | `HeartRateParser` (puro), `BleHeartRateClient` (escaneo, GATT, notificaciones, reconexión), permisos. |
| `data/` | SQLite local (`PaceDb`, `Repository`), modelos, `Bg` (hilos). |
| `auth/` | Supabase Auth/PostgREST/Storage por REST (`AuthManager`), validadores, configuración. |
| `report/` | `ReportStats` (puro) y `PdfReportGenerator` (`PdfDocument`). |
| `route/` | Geometría pura, generadores de figuras (local/remoto), `ActivityTracker` (GPS + cronómetro + pulso). |

Sin dependencias nuevas de producción (solo APIs de Android y `org.json`). Para tests se añade `org.json:json`.

## 3. Privacidad
- Local (SQLite privada): pulso, mediciones manuales, actividades, GPS, recorridos, PDFs (`filesDir/reports`).
- `allowBackup=false` y reglas de extracción excluyen todo: nada va a copias en la nube.
- Supabase recibe solo: correo/contraseña (Auth), nombre visible, foto opcional y, si el usuario confirma, forma normalizada de un recorrido.
- El PDF se comparte con `FileProvider` solo tras un diálogo de consentimiento.
- Los tokens de sesión se guardan en `SharedPreferences` privadas (no cifradas). Mejora posible: `EncryptedSharedPreferences`/Keystore.

## 4. Escala de 2 km
Las figuras se guardan normalizadas (0..1, sin deformar). Escala: `metros_por_unidad = km_objetivo·1000 / longitud_normalizada`,
es decir, **el perímetro del recorrido mide `km_objetivo` (2 km por defecto, 0,5–10 km)**. La escala es isotrópica; mover, rotar (horario)
y cambiar el tamaño nunca deforman. Al iniciar la actividad, el recorrido se coloca alrededor del primer fix GPS fiable (≤50 m de precisión)
más el desplazamiento elegido. No se ajusta a calles. Distancia estimada = suma de segmentos en metros.

## 5. Limitaciones conocidas (reales)
- GPS y BLE solo funcionan con la app en primer plano / proceso vivo (no hay servicio en primer plano).
- El mapa es esquemático (sin teselas); no hay mapa de calles.
- Cancelar el diálogo de compartir no puede detectarse; el archivo permanece local.
- El PDF muestra las 40 actividades más recientes en la tabla.

## 6. Pruebas manuales (marca el resultado real en tu dispositivo)
### PF-006 BLE
1. Pulso → Buscar bandas → conceder permisos (probar también Denegar y "no volver a preguntar" → debe ofrecer ajustes).
2. Con banda real (póntela, actívala): aparece en la lista → Conectar → estado "Conectado" y BPM cambiando (notificaciones).
3. Desconectar → "Desconectado". Reconectar última → vuelve a conectar.
4. Apaga la banda a mitad: debe mostrar "Reconectando…" y tras 3 intentos un mensaje de error.
5. Banda incompatible: marca "Mostrar todos", conecta a otro dispositivo BLE → mensaje de incompatibilidad.
6. Sin banda: Medición manual → guardar (aparece como MANUAL).
7. Comparación: banda conectada, en reposo 1 min, cuenta pulso 15 s ×4, usa "Comparar": criterio ≤ 5 BPM.
**No ejecutado por el autor (sin banda física ni dispositivo).**

### PF-010 Supabase
Crear cuenta A y B → cerrar/abrir app (sesión persiste) → cerrar sesión → contraseña errónea (mensaje) → modo avión (mensaje de red y la app local funciona)
→ en Supabase revisar `profiles`: solo `id, display_name, avatar_url, created_at, updated_at`; intentar con la cuenta A modificar el perfil de B (REST) debe fallar por RLS.

### PF-016 PDF
Modo avión → Informe → Generar (con y sin historial) → comprobar fecha/versión → Compartir (marcar consentimiento) → verificar en Supabase que no hay archivos ni tablas con salud.

### PF-019 Dibujo GPS
Rutas: Corazón/Gato/Casa con 40 y 120 puntos; punto inválido (39/121) rechazado; dibujar y procesar; mover/rotar/tamaño; guardar; iniciar actividad al aire libre
(permiso, GPS apagado, perder señal en interior, cancelar); sumar repeticiones; ver historial; publicar (requiere cuenta).

## 7. Tests unitarios (ejecutar: `./gradlew test`)
`HeartRateParserTest`, `GeometryTest`, `ReportAndValidatorsTest`: parsing 8/16 bits, flags, RR, paquetes malformados, validación 40/120 puntos,
rangos, JSON de IA malformado, figuras, escala 2 km, mover/rotar/escalar sin deformación, estadísticas, validadores.

## 8. Diseño (kit PaceFit AI v2)
Tokens aplicados en `ui/Ui.kt` (`object Pace`), `res/values/colors.xml` y el tema: Background `#100C0D`, Surface `#1B1517`, Surface variant `#261B1E`
(campos/botones secundarios), Primary `#FF5C58` (acción principal, selección de la barra inferior, recorrido planeado), Accent `#FF9180` (datos grandes: BPM y cronómetro),
On background `#FFF7F5`, Muted `#B4A3A8`, Outline `#39292E`, Success `#91D4B3` (conectado, sobre el trazado), Info `#94C6FF` (posición actual), Warning `#FFC68B` (avisos).
Los errores usan el color de aviso con el icono ⚠ para no depender solo del color.
Medidas: margen 20 dp, tarjetas 22 dp (la destacada con degradado), campos 13 dp, botones 16 dp y ≥ 48 dp, barra inferior 68 dp, título 27 sp, dato principal 48 sp, etiquetas 12 sp.
El PDF usa la misma identidad (cabecera #100C0D con franja coral, barras y líneas coral).
Alcance: solo las pantallas de este módulo (Actividad, Pulso/BLE, Rutas GPS, Informe PDF, Perfil/Supabase). Pendiente: revisar con TalkBack y fontScale grande en dispositivo.
