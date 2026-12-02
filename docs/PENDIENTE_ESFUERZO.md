# PF-004 — Pendiente y esfuerzo

Código: `domain/EffortModel.kt` (lógica pura) · `ui/EffortCard.kt` (tarjeta en el detalle de actividad) ·
pruebas: `EffortModelTest` (JVM). Todo resultado se presenta como **estimación**, no como medición ni
valoración clínica.

## Modelo

| Elemento | Definición | Fuente |
|---|---|---|
| Pendiente `s` | desnivel / distancia horizontal, suavizada en ventanas de **30 m** y limitada a **[−0,45; 0,45]** | Rango del ensayo de Minetti et al. 2002 |
| Tiempo (Tobler) | `v = 6·exp(−3,5·|s + 0,05|)` km/h (máx. 6 km/h en s = −0,05) | Tobler (1993), *Three presentations on geographical analysis and modeling* |
| Energía, **marcha** (Cw) | `280,5s⁵ − 58,7s⁴ − 76,8s³ + 51,9s² + 19,6s + 2,5` J/(kg·m) | Minetti et al. 2002, J Appl Physiol 93:1039–1046 |
| Energía, **carrera** (Cr) | `155,4s⁵ − 30,4s⁴ − 43,3s³ + 46,3s² + 19,5s + 3,6` J/(kg·m) | ídem |
| Conversión | 1 kcal = 4184 J; `E = C(s) · masa · distancia` | definición termoquímica |

Verificación de coeficientes: el PDF original no fue accesible (HTTP 403 del repositorio institucional). Se
contrastaron los seis coeficientes de cada polinomio con varias reproducciones independientes de la ecuación
(reimpresión del artículo alojada en mountainfitness.org, runscribe.com, documentación de `movecost`,
artículo MDPI *ISPRS Int. J. Geo-Inf.* 14(5):205 y calculadoras de GAP), todas coincidentes. **Pendiente de
cierre formal:** el equipo debe cotejarlos con el PDF del artículo y registrarlo en el catálogo (PF-002).
Las dos curvas no se intercambian: hay una prueba que lo comprueba (a pendientes de −0,3 a 0,3, Cr > Cw).

## Decisiones

- **Marcha o carrera:** predomina el tipo registrado por metros (`ActivityHint`); si no hay, velocidad media
  ≥ 7,2 km/h → carrera (umbral provisional, ≈ transición marcha-carrera de 2 m/s).
- **Tobler es un modelo de marcha:** el tiempo que muestra la tarjeta es el *tiempo orientativo a pie*;
  no se reescala para carrera. El tiempo real es el cronometrado.
- **Ventanas:** una cola menor de 15 m se fusiona con la ventana anterior. Ventanas sin altitud heredan la
  pendiente de la más cercana con datos. Con menos de dos ventanas con altitud no se inventa pendiente:
  se asume plano y se avisa.
- **Distancias:** no suman los saltos mayores de 15 s ni los tramos en vehículo o no determinados
  (`includedInMetrics = false`), igual que el resto de la app.
- **Gasto bruto:** Minetti da coste metabólico bruto (incluye el basal). No es gasto neto ni diario total.
- Sin peso en el perfil no se calcula energía (no se asume un peso).
- `PaceFitIntegrante3Engines` (rutas recomendadas y comparador) ahora usa estas mismas funciones; antes
  tenía una copia de los coeficientes.

## Limitaciones

- La altitud GPS tiene error vertical de varios metros; el suavizado de 30 m reduce el ruido pero no lo anula.
  Con barómetro disponible la altitud mejora, pero no se calibra.
- Minetti 2002 se ajustó con 10 corredores entrenados en cinta; estudios posteriores indican que sobrestima
  el coste en subidas empinadas. No incluye viento, terreno, calzado, fatiga ni altitud geográfica
  (el factor de altura sigue neutro, ver PF-002).
- Las pendientes fuera de ±0,45 se limitan; la tarjeta informa cuántas ventanas lo hicieron.

## Pruebas (JVM, `EffortModelTest`)

Referencias calculadas aparte con los polinomios publicados: Cw(0)=2,5; Cw(0,1)=4,8991; Cr(0)=3,6;
Cr(0,1)=5,9682; Cw(±0,45); Cr(±0,45); Tobler(−0,05)=6; Tobler(0)=5,0367; Tobler(0,1)=3,5493.
Casos: ruta plana frente a subida del 10 % (600 m, 70 kg: ≈ 25,1 vs ≈ 49,2 kcal; 429 s vs 609 s),
bajada, curva de carrera frente a marcha, ruido de ±3 m, acantilado (limitación a 0,45), sin altitud,
una sola muestra, sin peso, ruta vacía, huecos GPS y tramos en vehículo, elección de paso, cobertura de
ventanas y cola.
