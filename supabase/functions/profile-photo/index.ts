import { endpoint, authenticate, json, ApiError } from "../_shared/http.ts";
import { stripJpeg } from "../_shared/jpeg.ts";

// Stores the consented JPEG under the verified user's id. Visibility is a separate,
// explicit RPC: uploading a photo never publishes the profile by itself.
// Points, health values and coordinates are never read from this request.
Deno.serve(endpoint(async req => {
  const { admin, user } = await authenticate(req);
  if (Number(req.headers.get("content-length") ?? 0) > 2200000)
    throw new ApiError(413, "Foto demasiado grande");
  const form = await req.formData();
  // Identity comes only from the validated JWT, never from a client field.
  if (form.has("user_id")) throw new ApiError(400, "La identidad se toma de la sesión");
  const file = form.get("photo");
  if (form.get("consent") !== "true" || !(file instanceof File) || file.size > 2097152)
    throw new ApiError(400, "Confirma el consentimiento y envía una foto JPEG de hasta 2 MiB");
  if (file.type && file.type.toLowerCase() !== "image/jpeg")
    throw new ApiError(400, "Se requiere una foto JPEG");

  const profile = await admin.from("social_profiles")
    .select("user_id").eq("user_id", user.id).is("deletion_requested_at", null).maybeSingle();
  if (profile.error) throw new ApiError(503, "No se pudo consultar el perfil");
  if (!profile.data) throw new ApiError(403, "Acepta el perfil público antes de subir la foto");

  let jpeg: Uint8Array;
  try { jpeg = stripJpeg(new Uint8Array(await file.arrayBuffer())); }
  catch { throw new ApiError(400, "Se requiere una foto JPEG válida de hasta 1600 píxeles"); }

  const photo_name = `${user.id}.jpg`;
  const upload = await admin.storage.from("profile-photos")
    .upload(photo_name, jpeg, { contentType: "image/jpeg", upsert: true });
  if (upload.error) throw new ApiError(503, "No se pudo guardar la foto de perfil");
  return json({ ok: true, data: { photo_name } });
}));
