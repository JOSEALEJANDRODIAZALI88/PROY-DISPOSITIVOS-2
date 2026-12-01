# Configuración Supabase — PF-012

## 1. Proyecto

Crear proyecto en https://supabase.com y anotar:

- Project URL (`https://xxxx.supabase.co`)
- `anon` public key
- `service_role` key (solo servidor; nunca en la app)

## 2. Migración

En SQL Editor ejecutar el contenido de:

`supabase/migrations/001_ai_usage.sql`

## 3. Edge Function

```bash
supabase functions deploy ai-gateway
supabase secrets set GEMINI_API_KEY=tu_clave_de_modelo
```

## 4. App

En **Ajustes**:

1. Desactivar “Modo demostración local”.
2. Pegar URL y anon key.
3. Guardar.

## 5. Contrato

**Request**

```json
{ "task": "advisor", "payload": { "message": "..." } }
```

**Success**

```json
{ "ok": true, "data": { "reply": "..." } }
```

**Error**

```json
{ "ok": false, "error": "Rate limit exceeded (40/hour)" }
```

Tareas: `advisor`, `explain`, `photo`, `moderate`, `draw`, `icebreakers`.

## 6. Seguridad

- JWT verificado en el Edge Function.
- Límite 40 llamadas/usuario/hora registrado en `ai_usage`.
- RLS: usuarios no leen ni escriben `ai_usage`.
- Secreto del modelo solo en el entorno Deno.
