# Fuentes nutricionales — PF-008

El catálogo local prioriza alimentos y platos habituales en Bolivia. Los valores son **orientativos** y deben contrastarse con tablas oficiales antes de uso clínico.

## Fuentes de referencia

1. **FAO/INFOODS** — bases de composición de alimentos.
2. Tablas regionales andinas y referencias de composición de tubérculos (papa, chuño, oca).
3. Etiquetado comercial típico para productos empaquetados (avena, yogures, etc.).
4. Recetas tradicionales paceñas/cochabambinas: los platos compuestos (sopa de maní, silpancho, sajta, fricasé, plato paceño) usan valores **orientativos de receta**; no sustituyen un análisis de laboratorio.

## Política del proyecto

- Cada `FoodItem` incluye campo `source` y `referenceVersion`.
- Si un nutriente no tiene respaldo fiable → `null` (mostrado como N/D).
- No se inventan valores nutricionales mediante IA.
- El reconocimiento por foto (fuera de este ticket) solo propone; los nutrientes salen del catálogo local tras confirmación del usuario.

## Actualización

Para ampliar el catálogo, añadir entradas en `FoodCatalog.kt` con fuente explícita y volver a sembrar la base (o incrementar versión de Room con migración).
