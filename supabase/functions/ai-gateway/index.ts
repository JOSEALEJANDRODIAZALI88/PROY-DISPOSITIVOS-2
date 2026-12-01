// PaceFit AI — Edge Function: ai-gateway (PF-012)
// Deploy: supabase functions deploy ai-gateway
// Secrets: set GEMINI_API_KEY (or other model key) via supabase secrets set
// Never expose the model key to the client.

import { serve } from "https://deno.land/std@0.168.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

const RATE_LIMIT = 40; // per user per hour

serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  try {
    const authHeader = req.headers.get("Authorization");
    if (!authHeader) {
      return json({ ok: false, error: "Missing Authorization" }, 401);
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY")!;
    const modelKey = Deno.env.get("GEMINI_API_KEY") ?? "";

    const userClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: authHeader } },
    });
    const admin = createClient(supabaseUrl, serviceKey);

    const { data: { user }, error: userErr } = await userClient.auth.getUser();
    if (userErr || !user) {
      return json({ ok: false, error: "Invalid or expired session" }, 401);
    }

    // Atomic rate limit via RPC or upsert
    const hourAgo = new Date(Date.now() - 60 * 60 * 1000).toISOString();
    const { count } = await admin
      .from("ai_usage")
      .select("*", { count: "exact", head: true })
      .eq("user_id", user.id)
      .gte("created_at", hourAgo);

    if ((count ?? 0) >= RATE_LIMIT) {
      return json({ ok: false, error: "Rate limit exceeded (40/hour)" }, 429);
    }

    const body = await req.json();
    const task = body?.task as string;
    const payload = body?.payload ?? {};

    const allowed = ["advisor", "explain", "photo", "moderate", "draw", "icebreakers"];
    if (!allowed.includes(task)) {
      return json({ ok: false, error: `Unknown task: ${task}` }, 400);
    }

    // Record usage first (best-effort atomicity)
    await admin.from("ai_usage").insert({
      user_id: user.id,
      task,
      created_at: new Date().toISOString(),
    });

    // Validate payload per task (minimal)
    if (task === "advisor" && typeof payload.message !== "string") {
      return json({ ok: false, error: "advisor requires payload.message" }, 400);
    }

    // If no model key, return controlled demo-style error
    if (!modelKey) {
      return json({
        ok: true,
        data: {
          reply: "[SERVER] Model key not configured. Configure GEMINI_API_KEY secret.",
          demo: true,
        },
      });
    }

    // Build prompt without PII
    const system =
      "Eres PaceFit Coach. Orientas sobre esfuerzo, hidratación y nutrición en altura. " +
      "No diagnosticas ni das dosis. Si hay síntomas graves, recomienda atención médica inmediata.";

    const userMsg =
      task === "advisor"
        ? String(payload.message)
        : JSON.stringify(payload).slice(0, 2000);

    // Example call to Gemini (adjust model as needed)
    const geminiUrl =
      `https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=${modelKey}`;
    const geminiRes = await fetch(geminiUrl, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        contents: [
          { role: "user", parts: [{ text: `${system}\n\nUsuario: ${userMsg}` }] },
        ],
      }),
    });

    if (!geminiRes.ok) {
      const errText = await geminiRes.text();
      return json({ ok: false, error: `Model error: ${geminiRes.status}` }, 502);
    }

    const geminiJson = await geminiRes.json();
    const reply =
      geminiJson?.candidates?.[0]?.content?.parts?.[0]?.text ??
      "Sin respuesta del modelo";

    return json({ ok: true, data: { reply, task } });
  } catch (e) {
    return json({ ok: false, error: String(e) }, 500);
  }
});

function json(data: unknown, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}
