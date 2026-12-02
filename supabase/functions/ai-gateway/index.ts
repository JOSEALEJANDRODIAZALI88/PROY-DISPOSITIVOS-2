import { endpoint, authenticate, json, ApiError } from "../_shared/http.ts";
import { stripJpeg } from "../_shared/jpeg.ts";
import { classifyPhoto, moderateText, failureMessages, GeminiFailure } from "../_shared/gemini.ts";
import { TASKS, TaskInputError, URGENT_TEXT, isUrgent, validateTask, runAdvisor, runExplain, runDraw,
  runIcebreakers } from "../_shared/ai_tasks.ts";

// Contrato: { task, payload } -> { ok: true, data } | { ok: false, error, code? }. Seis tareas:
// advisor, explain, photo, moderate, draw, icebreakers. Orden: JWT -> validación estricta por tarea ->
// reglas de seguridad sin IA -> clave del modelo -> reserva atómica de cuota (40/h) -> una sola llamada al modelo.
Deno.serve(endpoint(async req => {
  const { admin, user } = await authenticate(req);
  if (Number(req.headers.get("content-length") ?? 0) > 2900000) throw new ApiError(413, "Contenido demasiado grande");
  const body = await req.json().catch(() => null) as { task?: unknown; payload?: unknown } | null;
  if (!body || typeof body !== "object" || Object.keys(body).some(k => !["task", "payload"].includes(k)))
    throw new ApiError(400, "Contrato no válido: { task, payload }", "INVALID_CONTRACT");
  const { task, payload } = body;
  if (typeof task !== "string" || !(TASKS as readonly string[]).includes(task))
    throw new ApiError(400, "Tarea de IA no permitida", "TASK_NOT_ALLOWED");

  let run: (key: string, model: string) => Promise<unknown>;
  if (task === "photo") {
    const p = payload as { kind?: string; jpegBase64?: unknown } | null;
    if (!p || !["PLOGGING", "REPORT"].includes(String(p.kind)) ||
        typeof p.jpegBase64 !== "string" || p.jpegBase64.length > 2800000 ||
        Object.keys(p).some(k => !["kind", "jpegBase64"].includes(k)))
      throw new ApiError(400, "Solo clasificación de fotos; no envíes identidad, ubicación ni salud");
    let bytes: Uint8Array;
    try { bytes = stripJpeg(Uint8Array.from(atob(p.jpegBase64), c => c.charCodeAt(0))); }
    catch { throw new ApiError(400, "JPEG no válido"); }
    let base64 = "";
    for (let i = 0; i < bytes.length; i += 8192) base64 += String.fromCharCode(...bytes.subarray(i, i + 8192));
    const kind = String(p.kind);
    run = (key, model) => classifyPhoto(key, model, kind, btoa(base64));
  } else if (task === "moderate") {
    const p = payload as { text?: unknown } | null;
    if (!p || typeof p.text !== "string" || p.text.trim().length < 1 ||
        p.text.length > 500 || Object.keys(p).some(k => k !== "text"))
      throw new ApiError(400, "Solo se modera texto de chat de 1 a 500 caracteres");
    const text = p.text;
    run = (key, model) => moderateText(key, model, text);
  } else {
    let value;
    try { value = validateTask(task, payload); }
    catch (error) {
      if (error instanceof TaskInputError) throw new ApiError(400, error.message, error.code);
      throw error;
    }
    if (task === "advisor") {
      const advisor = value as Parameters<typeof runAdvisor>[2];
      // Síntomas graves: recomendación inmediata, sin IA, sin clave y sin gastar cuota.
      if (isUrgent(advisor.question))
        return json({ ok: true, data: { answer: URGENT_TEXT, tips: [], urgent: true, source: "RULES" } });
      run = (key, model) => runAdvisor(key, model, advisor);
    } else if (task === "explain") {
      const explain = value as Parameters<typeof runExplain>[2];
      run = (key, model) => runExplain(key, model, explain);
    } else if (task === "draw") {
      const draw = value as Parameters<typeof runDraw>[2];
      run = (key, model) => runDraw(key, model, draw);
    } else {
      const ice = value as Parameters<typeof runIcebreakers>[2];
      run = (key, model) => runIcebreakers(key, model, ice);
    }
  }

  const key = Deno.env.get("GEMINI_API_KEY"), model = Deno.env.get("GEMINI_MODEL");
  if (!key || !model) throw new ApiError(503, failureMessages.GEMINI_NOT_CONFIGURED, "GEMINI_NOT_CONFIGURED");
  const quota = await admin.rpc("reserve_ai_call", { p_user: user.id, p_task: task });
  if (quota.error) throw new ApiError(503, failureMessages.AI_QUOTA_UNAVAILABLE, "AI_QUOTA_UNAVAILABLE");
  if (!quota.data) throw new ApiError(429, failureMessages.AI_USER_QUOTA_EXHAUSTED, "AI_USER_QUOTA_EXHAUSTED");
  try {
    return json({ ok: true, data: await run(key, model) });
  } catch (error) {
    if (!(error instanceof GeminiFailure)) throw error;
    console.warn(JSON.stringify(error.diagnostic)); // Fixed identifiers only; never image/text/key/JWT.
    throw new ApiError(error.status, error.message, error.code);
  }
}));
