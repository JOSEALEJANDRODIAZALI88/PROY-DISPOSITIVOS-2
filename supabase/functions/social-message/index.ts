import { endpoint, authenticate, json, ApiError, uuid } from "../_shared/http.ts";
import { moderateText, failureMessages, GeminiFailure } from "../_shared/gemini.ts";

const blocked = "Mensaje bloqueado por moderacion";

Deno.serve(endpoint(async req => {
  const { admin, user } = await authenticate(req);
  const key = Deno.env.get("GEMINI_API_KEY"), model = Deno.env.get("GEMINI_MODEL");
  if (!key || !model)
    throw new ApiError(503, "La moderacion de IA no esta configurada; el mensaje no se envio.",
      "MODERATION_UNAVAILABLE");
  if (Number(req.headers.get("content-length") ?? 0) > 10000)
    throw new ApiError(413, "Mensaje demasiado grande", "MESSAGE_TOO_LARGE");
  const value = await req.json().catch(() => null) as { matchId?: unknown; body?: unknown } | null;
  if (!value || !uuid(String(value.matchId)) || typeof value.body !== "string" ||
      value.body.trim().length < 1 || value.body.length > 500 ||
      Object.keys(value).some(key => !["matchId", "body"].includes(key)))
    throw new ApiError(400, "Mensaje no valido", "INVALID_MESSAGE");
  const matchId = String(value.matchId), text = value.body.trim();
  const quota = await admin.rpc("reserve_ai_call", { p_user: user.id, p_task: "moderate" });
  if (quota.error) throw new ApiError(503, failureMessages.AI_QUOTA_UNAVAILABLE, "AI_QUOTA_UNAVAILABLE");
  if (!quota.data) throw new ApiError(429, failureMessages.AI_USER_QUOTA_EXHAUSTED, "AI_USER_QUOTA_EXHAUSTED");
  try {
    const verdict = await moderateText(key, model, text);
    if (!verdict.allowed) throw new ApiError(422, blocked, "MESSAGE_BLOCKED");
  } catch (error) {
    if (error instanceof ApiError) throw error;
    if (error instanceof GeminiFailure) {
      if (error.code === "GEMINI_SAFETY_BLOCKED") throw new ApiError(422, blocked, "MESSAGE_BLOCKED");
      console.warn(JSON.stringify(error.diagnostic));
      throw new ApiError(503, "No se pudo moderar el mensaje; no se envio.", "MODERATION_UNAVAILABLE");
    }
    throw error;
  }
  const inserted = await admin.rpc("send_moderated_message", {
    p_user: user.id, p_match_id: matchId, p_body: text,
  });
  if (inserted.error) {
    const message = inserted.error.message ?? "";
    if (message.includes("Match not found")) throw new ApiError(404, "Match no encontrado", "MATCH_NOT_FOUND");
    if (message.includes("Mensaje bloqueado")) throw new ApiError(422, blocked, "MESSAGE_BLOCKED");
    if (message.includes("Account unavailable"))
      throw new ApiError(403, "Cuenta no disponible", "ACCOUNT_UNAVAILABLE");
    console.warn(JSON.stringify({ event: "pacefit_message_insert_failure",
      code: typeof inserted.error.code === "string" ? inserted.error.code : "" }));
    throw new ApiError(503, "No se pudo enviar el mensaje", "MESSAGE_NOT_SENT");
  }
  const row = Array.isArray(inserted.data) ? inserted.data[0] : inserted.data;
  if (!row || typeof row.id !== "string" || typeof row.created_at !== "string")
    throw new ApiError(503, "No se pudo confirmar el mensaje", "MESSAGE_NOT_CONFIRMED");
  return json({ ok: true, data: { id: row.id, created_at: row.created_at } });
}));
