# Arquitectura — PaceFit AI (PF-004 / 008 / 012 / 020)

## Capas

| Capa | Paquete | Responsabilidad |
|------|---------|-----------------|
| Presentation | `presentation` | Compose screens, theme, navigation |
| Domain | `domain` | Modelos, `EffortCalculator`, contratos |
| Data | `data` | Repositorios, `FoodCatalog`, `SampleRoutes` |
| Database | `database` | Room entities, DAOs, `PaceFitDatabase` |
| Network | `network` | `AiGateway` (OkHttp) |
| Core | `core` | Utilidades / Application |

## Flujo de esfuerzo (PF-004)

```
SampleRoute / TrackPoints
    → EffortCalculator.smoothAltitudes (~30 m)
    → filter accuracy ≤ 20 m
    → slope = Δh / dist_horizontal, clamp [-0.45, 0.45]
    → Tobler → tiempo
    → Minetti caminar → Cw → energía (kcal)
    → EffortResult + warnings
```

## Flujo de nutrición (PF-008)

```
FoodCatalog (seed Room)
    → búsqueda / selección
    → scaleTo(grams)
    → Meal + MealItems persistidos
    → historial / eliminación
```

## Flujo de IA (PF-012)

```
UI Coach
    → AiGateway.invoke(task, payload)
    → si useDemoMode: respuesta local marcada
    → si real: POST /functions/v1/ai-gateway
         → JWT → rate limit 40/h → ai_usage
         → modelo (secreto solo en servidor)
    → ChatMessage en Room
```

## Persistencia

- Room: `pacefit_ai.db` (privado de la app).
- Sin datos de salud en Supabase.
- Solo `ai_usage` en servidor (sin contenido de conversación de salud).

## Decisiones

- Coeficientes de **carrera** no implementados (pendiente de validación).
- Factor de altura nutricional no pertenece a estos tickets.
- Internet opcional; funciones locales no lo requieren.
