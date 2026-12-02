package com.example.paceia.auth

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Session(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    val userId: String,
    val email: String
)

data class Profile(val id: String, val displayName: String, val avatarUrl: String?)

sealed class AuthResult {
    data class Success(val message: String? = null) : AuthResult()
    data class Failure(val message: String, val offline: Boolean = false) : AuthResult()
}

/**
 * Supabase Auth + perfil social mínimo vía REST (GoTrue y PostgREST). Solo se envían: correo, contraseña,
 * nombre visible, foto opcional y, si el usuario lo decide, la GEOMETRÍA normalizada de un recorrido.
 * Jamás frecuencia cardíaca, GPS, actividades ni PDF. Todos los métodos son BLOQUEANTES (usar Bg.run).
 * Sin configuración o sin red, la app local sigue funcionando.
 */
class AuthManager(ctx: Context) {
    private val prefs = ctx.applicationContext.getSharedPreferences("session", Context.MODE_PRIVATE)

    val configured: Boolean get() = SupabaseConfig.isConfigured

    /** true si la sesión guardada caducó y no se pudo renovar. */
    val sessionExpired: Boolean get() = prefs.getBoolean("expired", false)

    fun session(): Session? {
        val token = prefs.getString("access", null) ?: return null
        return Session(
            token, prefs.getString("refresh", "") ?: "", prefs.getLong("exp", 0L),
            prefs.getString("uid", "") ?: "", prefs.getString("email", "") ?: ""
        )
    }

    val isSignedIn: Boolean get() = session() != null

    private fun save(s: Session) {
        prefs.edit().putString("access", s.accessToken).putString("refresh", s.refreshToken)
            .putLong("exp", s.expiresAtMs).putString("uid", s.userId).putString("email", s.email)
            .putBoolean("expired", false).apply()
    }

    private fun clear(expired: Boolean) {
        prefs.edit().clear().putBoolean("expired", expired).apply()
    }

    private fun baseHeaders(token: String? = null): Map<String, String> {
        val h = HashMap<String, String>()
        h["apikey"] = SupabaseConfig.anonKey
        h["Authorization"] = "Bearer ${token ?: SupabaseConfig.anonKey}"
        return h
    }

    // ---------------------------------------------------------------- cuenta
    fun signUp(email: String, password: String, displayName: String): AuthResult {
        if (!configured) return notConfigured()
        val body = JSONObject().put("email", email.trim()).put("password", password)
            .put("data", JSONObject().put("display_name", displayName.trim()))
        val r = Http.request("POST", "${SupabaseConfig.url}/auth/v1/signup", baseHeaders(), body.toString().toByteArray())
        if (r.isNetworkFailure) return offline()
        if (!r.ok) return AuthResult.Failure(mapError(r))
        val session = parseSession(r.body)
        return if (session != null) {
            save(session)
            ensureProfile(displayName.trim())
            AuthResult.Success("Cuenta creada. Sesión iniciada.")
        } else {
            AuthResult.Success("Cuenta creada. Revisa tu correo para confirmarla y luego inicia sesión.")
        }
    }

    fun signIn(email: String, password: String): AuthResult {
        if (!configured) return notConfigured()
        val body = JSONObject().put("email", email.trim()).put("password", password)
        val r = Http.request(
            "POST", "${SupabaseConfig.url}/auth/v1/token?grant_type=password", baseHeaders(), body.toString().toByteArray()
        )
        if (r.isNetworkFailure) return offline()
        if (!r.ok) return AuthResult.Failure(mapError(r))
        val s = parseSession(r.body) ?: return AuthResult.Failure("Respuesta inesperada del servidor.")
        save(s)
        return AuthResult.Success("Sesión iniciada.")
    }

    fun signOut() {
        val s = session()
        if (s != null && configured) {
            // Mejor esfuerzo: si no hay red igualmente se cierra la sesión local.
            Http.request("POST", "${SupabaseConfig.url}/auth/v1/logout", baseHeaders(s.accessToken), "{}".toByteArray())
        }
        clear(false)
    }

    fun recoverPassword(email: String): AuthResult {
        if (!configured) return notConfigured()
        val body = JSONObject().put("email", email.trim())
        val r = Http.request("POST", "${SupabaseConfig.url}/auth/v1/recover", baseHeaders(), body.toString().toByteArray())
        if (r.isNetworkFailure) return offline()
        return if (r.ok) AuthResult.Success("Si el correo existe, recibirás un enlace para restablecer la contraseña.")
        else AuthResult.Failure(mapError(r))
    }

    /** Renueva el token si va a caducar. Devuelve false si la sesión ya no es válida (marca "expirada"). */
    fun ensureFreshSession(): Boolean {
        val s = session() ?: return false
        if (System.currentTimeMillis() < s.expiresAtMs - 60_000) return true
        if (!configured) return false
        val body = JSONObject().put("refresh_token", s.refreshToken)
        val r = Http.request(
            "POST", "${SupabaseConfig.url}/auth/v1/token?grant_type=refresh_token", baseHeaders(), body.toString().toByteArray()
        )
        if (r.isNetworkFailure) return false // sin red: se conserva la sesión, se reintentará
        if (!r.ok) { clear(true); return false }
        val ns = parseSession(r.body) ?: return false
        save(ns)
        return true
    }

    // ----------------------------------------------------------------- perfil
    fun loadProfile(): Pair<Profile?, AuthResult?> {
        val s = session() ?: return Pair(null, AuthResult.Failure("No has iniciado sesión."))
        if (!ensureFreshSession()) return Pair(null, expiredOrOffline())
        val fresh = session() ?: return Pair(null, expiredOrOffline())
        val r = Http.request(
            "GET", "${SupabaseConfig.url}/rest/v1/profiles?id=eq.${s.userId}&select=id,display_name,avatar_url",
            baseHeaders(fresh.accessToken)
        )
        if (r.isNetworkFailure) return Pair(null, offline())
        if (r.code == 401) { clear(true); return Pair(null, AuthResult.Failure("Tu sesión caducó. Inicia sesión de nuevo.")) }
        if (!r.ok) return Pair(null, AuthResult.Failure(mapError(r)))
        val arr = try { JSONArray(r.body) } catch (e: Exception) { return Pair(null, AuthResult.Failure("Respuesta inesperada.")) }
        if (arr.length() == 0) return Pair(null, null) // aún sin perfil
        val o = arr.getJSONObject(0)
        return Pair(Profile(o.getString("id"), o.optString("display_name"), o.optString("avatar_url").ifBlank { null }), null)
    }

    fun saveProfile(displayName: String, avatarUrl: String?): AuthResult {
        if (!ensureFreshSession()) return expiredOrOffline()
        val s = session() ?: return expiredOrOffline()
        val body = JSONObject().put("id", s.userId).put("display_name", displayName.trim())
            .put("avatar_url", avatarUrl ?: JSONObject.NULL).put("updated_at", isoNow())
        val headers = baseHeaders(s.accessToken) + mapOf("Prefer" to "resolution=merge-duplicates,return=minimal")
        val r = Http.request("POST", "${SupabaseConfig.url}/rest/v1/profiles?on_conflict=id", headers, body.toString().toByteArray())
        if (r.isNetworkFailure) return offline()
        return if (r.ok) AuthResult.Success("Perfil guardado.") else AuthResult.Failure(mapError(r))
    }

    private fun ensureProfile(displayName: String) {
        saveProfile(displayName, null)
    }

    /** Sube la foto (JPEG ya reducido) al bucket público "avatars/<uid>/avatar.jpg" y devuelve su URL. */
    fun uploadAvatar(jpeg: ByteArray): Pair<String?, AuthResult?> {
        if (!ensureFreshSession()) return Pair(null, expiredOrOffline())
        val s = session() ?: return Pair(null, expiredOrOffline())
        val headers = baseHeaders(s.accessToken) + mapOf("x-upsert" to "true")
        val path = "${s.userId}/avatar.jpg"
        val r = Http.request("POST", "${SupabaseConfig.url}/storage/v1/object/avatars/$path", headers, jpeg, "image/jpeg")
        if (r.isNetworkFailure) return Pair(null, offline())
        if (!r.ok) return Pair(null, AuthResult.Failure(mapError(r)))
        return Pair("${SupabaseConfig.url}/storage/v1/object/public/avatars/$path?v=${System.currentTimeMillis()}", null)
    }

    /** Publica SOLO la geometría normalizada (0..1) y el nombre. Sin GPS, sin salud, sin actividades. */
    fun publishRoute(name: String, points: List<com.example.paceia.route.Pt>, closed: Boolean): AuthResult {
        if (!ensureFreshSession()) return expiredOrOffline()
        val s = session() ?: return expiredOrOffline()
        val arr = JSONArray()
        points.forEach { arr.put(JSONArray().put(it.x).put(it.y)) }
        val body = JSONObject().put("owner_id", s.userId).put("name", name).put("closed", closed).put("points", arr)
        val headers = baseHeaders(s.accessToken) + mapOf("Prefer" to "return=minimal")
        val r = Http.request("POST", "${SupabaseConfig.url}/rest/v1/shared_routes", headers, body.toString().toByteArray())
        if (r.isNetworkFailure) return offline()
        return if (r.ok) AuthResult.Success("Recorrido publicado.") else AuthResult.Failure(mapError(r))
    }

    // ---------------------------------------------------------------- helpers
    private fun isoNow(): String {
        val f = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
        f.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return f.format(java.util.Date())
    }

    private fun parseSession(body: String): Session? = try {
        val o = JSONObject(body)
        val access = o.optString("access_token")
        if (access.isBlank()) null else {
            val user = o.getJSONObject("user")
            Session(
                access, o.optString("refresh_token"),
                System.currentTimeMillis() + o.optLong("expires_in", 3600L) * 1000L,
                user.getString("id"), user.optString("email")
            )
        }
    } catch (e: Exception) {
        null
    }

    private fun notConfigured() = AuthResult.Failure(
        "Supabase no está configurado. Añade SUPABASE_URL y SUPABASE_ANON_KEY en local.properties y recompila. Las funciones locales siguen disponibles."
    )

    private fun offline() = AuthResult.Failure("Sin conexión con el servidor. Las funciones locales siguen disponibles.", offline = true)

    private fun expiredOrOffline(): AuthResult =
        if (sessionExpired) AuthResult.Failure("Tu sesión caducó. Inicia sesión de nuevo.")
        else if (session() == null) AuthResult.Failure("No has iniciado sesión.")
        else AuthResult.Failure("No se pudo renovar la sesión (¿sin conexión?).", offline = true)

    private fun mapError(r: HttpResp): String {
        val code: String
        val msg: String
        try {
            val o = JSONObject(r.body)
            code = o.optString("error_code", o.optString("code", ""))
            msg = o.optString("msg", o.optString("message", o.optString("error_description", "")))
        } catch (e: Exception) {
            return "Error del servidor (${r.code})."
        }
        return when {
            code == "invalid_credentials" || msg.contains("Invalid login", true) -> "Correo o contraseña incorrectos."
            code == "user_already_exists" || msg.contains("already registered", true) -> "Ya existe una cuenta con ese correo."
            code == "email_not_confirmed" -> "Confirma tu correo antes de iniciar sesión."
            code == "weak_password" -> "La contraseña es demasiado débil."
            code == "over_request_rate_limit" || code == "over_email_send_rate_limit" || r.code == 429 -> "Demasiados intentos. Espera un momento."
            r.code == 401 || r.code == 403 -> "No tienes permiso para esta operación o la sesión caducó."
            msg.isNotBlank() -> msg
            else -> "Error del servidor (${r.code})."
        }
    }
}
