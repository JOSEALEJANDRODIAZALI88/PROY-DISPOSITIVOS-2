-- PF-012 — Tabla de uso de IA y RLS
-- Ejecutar en el SQL Editor de Supabase o vía CLI.

CREATE TABLE IF NOT EXISTS public.ai_usage (
  id BIGSERIAL PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  task TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS ai_usage_user_hour_idx
  ON public.ai_usage (user_id, created_at DESC);

ALTER TABLE public.ai_usage ENABLE ROW LEVEL SECURITY;

-- Solo el servidor (service role) escribe; los usuarios no leen ni escriben directamente.
CREATE POLICY "No direct user access to ai_usage"
  ON public.ai_usage
  FOR ALL
  USING (false)
  WITH CHECK (false);

-- Retención sugerida: purgar registros > 30 días (job externo o cron).
-- COMMENT ON TABLE public.ai_usage IS 'PF-012 rate limit ledger; retention 30 days';
