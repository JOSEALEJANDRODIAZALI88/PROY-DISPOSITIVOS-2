package com.pacefit.ai.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.pacefit.ai.BuildConfig
import com.pacefit.ai.domain.FallbackReason
import com.pacefit.ai.domain.DaySummary
import com.pacefit.ai.domain.AdvisorRemoteException
import com.pacefit.ai.domain.ReportKind
import com.pacefit.ai.domain.WasteQuantity
import java.io.File
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class AccountSession(val userId: String, val email: String, val accessToken: String,
    val refreshToken: String, val expiresAt: Long)
data class SharedCityEntry(val id: String, val ownerId: String, val kind: String, val label: String,
    val description: String, val latitude: Double, val longitude: Double, val points: Int,
    val resolved: Boolean, val photoPath: String)
data class PhotoSuggestion(val label: String, val reason: String, val unsafe: Boolean)
data class PublicProfileMatch(val userId: String, val displayName: String, val photoName: String?)
data class ZoneCell(val cellId: String, val week: String, val ownerId: String, val meters: Double, val disputed: Boolean)
data class ZoneRank(val userId: String, val week: String, val meters: Double, val cells: Int)
data class ZoneProgress(val cellId: String, val meters: Double)
data class NearbyRunner(val userId: String, val displayName: String, val distanceMeters: Double,
    val latitude: Double, val longitude: Double)
data class SocialRequest(val direction: String, val userId: String, val displayName: String,
    val status: String, val createdAt: String)
data class SocialMatch(val id: String, val userId: String, val displayName: String, val createdAt: String)
data class BlockedUser(val userId: String, val displayName: String)
data class FollowResult(val status: String, val matchId: String?)
data class ChatMessage(val id: String, val senderId: String, val body: String, val createdAt: String)
/** Server-calculated counters from public_profiles; no health, routes or coordinates are included. */
data class PublicProfileActivity(val userId: String, val displayName: String?, val photoName: String?,
    val photoUpdatedAt: String?, val totalPoints: Int, val entriesCount: Int)
class RemoteError(message: String, val status: Int = 0) : Exception(message)

/** Tokens are encrypted with a non-exportable Android Keystore key, never prefs/plaintext/backup. */
internal class SessionStore(context: Context, namespace: String = "") {
    private val file = File(context.noBackupFilesDir, "pacefit-session$namespace.enc")
    private val alias = "pacefit.account.session.v1$namespace"
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun read(): AccountSession? {
        if (!file.exists()) return null
        return try {
            val data = file.readBytes()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data.copyOfRange(0, 12)))
            decodeSession(JSONObject(String(cipher.doFinal(data.copyOfRange(12, data.size)), Charsets.UTF_8)))
        } catch (_: Exception) { clear(); null } // Key invalidated/restored ciphertext is unusable.
    }
    fun write(session: AccountSession) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val json = JSONObject().put("user_id", session.userId).put("email", session.email)
            .put("access_token", session.accessToken).put("refresh_token", session.refreshToken).put("expires_at", session.expiresAt)
        val temporary = File(file.parentFile, "${file.name}.tmp")
        java.io.FileOutputStream(temporary).use {
            it.write(cipher.iv); it.write(cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))); it.fd.sync()
        }
        check(temporary.renameTo(file))
    }
    fun clear() { check(!file.exists() || file.delete()) }
    private fun decodeSession(json: JSONObject) = AccountSession(json.getString("user_id"), json.getString("email"),
        json.getString("access_token"), json.getString("refresh_token"), json.getLong("expires_at"))
}

class RemoteRepository(context: Context, private val database: HealthDatabase, private val local: LocalRepository) {
    private val namespace = if (context is com.pacefit.ai.PaceFitApplication &&
        context.databaseName != com.pacefit.ai.PaceFitApplication.DATABASE_NAME) "-instrumentation" else ""
    private val deletionAck = File(context.noBackupFilesDir, "pacefit-account-delete$namespace.pending")
    private val deletionRequest = File(context.noBackupFilesDir, "pacefit-account-delete$namespace.request")
    private val base = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val anon = BuildConfig.SUPABASE_ANON_KEY
    val configured = base.startsWith("https://") && anon.isNotBlank()
    private val store = SessionStore(context, namespace)
    private val mutableSession = MutableStateFlow<AccountSession?>(null)
    val session = mutableSession.asStateFlow()
    private val mutex = Mutex()
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS).callTimeout(50, TimeUnit.SECONDS).build()
    private val photoClient = client.newBuilder().retryOnConnectionFailure(false)
        .followRedirects(false).followSslRedirects(false).build()
    private val jsonType = "application/json".toMediaType()
    suspend fun restore() = withContext(Dispatchers.IO) {
        var erased = false
        if (deletionAck.exists()) { finishLocalDeletion(); erased = true }
        else if (deletionRequest.exists() && configured) {
            // A prior explicit deletion may have succeeded with its response lost.
            val receipt = JSONObject(deletionRequest.readText()).getString("request_id")
            try {
                raw("/functions/v1/account-delete", "POST", json(JSONObject().put("confirmation", "ELIMINAR").put("requestId", receipt)))
                java.io.FileOutputStream(deletionAck).use { it.write(1); it.fd.sync() }
                finishLocalDeletion()
                erased = true
            } catch (_: RemoteError) { /* Offline/incomplete: preserve real local data and allow retry. */ }
        }
        mutableSession.value = store.read()
        erased
    }
    private fun requireConfig() {
        if (!configured) throw RemoteError("Falta conectar Supabase. Consulta Configuración del servidor; no hay un servidor simulado.")
    }
    private suspend fun raw(path: String, method: String = "GET", body: RequestBody? = null, token: String? = null,
        http: OkHttpClient = client): String =
        withContext(Dispatchers.IO) {
            requireConfig()
            val request = Request.Builder().url("$base$path").header("apikey", anon)
                .header("Authorization", "Bearer ${token ?: anon}").method(method, body).build()
            try {
                http.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val safeMessage = if (path == "/auth/v1/verify" && response.code in 400..403) {
                            "Código incorrecto o caducado. Comprueba el correo o solicita otro código."
                        } else if (path.startsWith("/functions/")) runCatching {
                            JSONObject(text).optString("error").takeIf { it.isNotBlank() && it.length <= 300 }
                        }.getOrNull() else null
                        throw RemoteError(safeMessage ?: when (response.code) {
                            400, 422 -> "Revisa el correo, la contraseña (mínimo 10 caracteres) y la confirmación del correo."
                            401, 403 -> "No autorizado. Revisa la sesión y los permisos de tu cuenta."
                            409 -> "El registro ya existe."
                            429 -> "Demasiados intentos. Espera y vuelve a intentar."
                            else -> "El servidor no pudo completar la operación (${response.code})."
                        }, response.code)
                    }
                    text
                }
            } catch (error: java.io.IOException) { throw RemoteError("No hay conexión con el servidor. Tus datos locales se conservan.") }
        }
    private fun json(value: JSONObject) = value.toString().toRequestBody(jsonType)
    private suspend fun token(force: Boolean = false, expectedUserId: String? = null): String = mutex.withLock {
        val old = session.value ?: throw RemoteError("Inicia sesión para compartir en Ciudad.")
        if (expectedUserId != null && old.userId != expectedUserId) throw RemoteError("La cuenta cambió. Clasifica manualmente.")
        if (!force && old.expiresAt > System.currentTimeMillis() + 60_000) return@withLock old.accessToken
        try {
            val data = JSONObject(raw("/auth/v1/token?grant_type=refresh_token", "POST",
                json(JSONObject().put("refresh_token", old.refreshToken))))
            val updated = parseSession(data)
            withContext(Dispatchers.IO) { store.write(updated) }
            mutableSession.value = updated
            updated.accessToken
        } catch (error: RemoteError) {
            if (error.status in setOf(400, 401, 403)) clearSession()
            throw error
        }
    }
    private suspend fun authorized(path: String, method: String = "GET", body: RequestBody? = null): String {
        val token = token()
        return try { raw(path, method, body, token) } catch (error: RemoteError) {
            if (error.status != 401) throw error
            raw(path, method, body, token(true))
        }
    }
    private fun parseSession(data: JSONObject): AccountSession {
        val user = data.getJSONObject("user")
        return AccountSession(user.getString("id"), user.optString("email"), data.getString("access_token"),
            data.getString("refresh_token"), System.currentTimeMillis() + data.getLong("expires_in") * 1000)
    }
    suspend fun signIn(email: String, password: String, create: Boolean): Boolean {
        require(email.contains('@') && password.length >= if (create) 10 else 1) { "Introduce correo y contraseña válidos (10 caracteres para crear una cuenta)." }
        val data = JSONObject(raw(if (create) "/auth/v1/signup" else "/auth/v1/token?grant_type=password", "POST",
            json(JSONObject().put("email", email.trim()).put("password", password))))
        if (!data.has("access_token")) return false // Real email verification, not a pretend session.
        val parsed = parseSession(data)
        withContext(Dispatchers.IO) { store.write(parsed) }
        mutableSession.value = parsed
        return true
    }
    suspend fun verifyEmail(email: String, code: String) {
        require(email.trim().contains('@') && code.matches(Regex("(?:[0-9]{6}|[0-9]{8})"))) {
            "Introduce el correo y el código completo recibido (6 u 8 dígitos)."
        }
        val data = JSONObject(raw("/auth/v1/verify", "POST",
            json(JSONObject().put("email", email.trim()).put("token", code).put("type", "email"))))
        val parsed = parseSession(data)
        withContext(Dispatchers.IO) { store.write(parsed) }
        mutableSession.value = parsed
    }
    suspend fun resendConfirmation(email: String) {
        require(email.trim().contains('@')) { "Introduce el correo de registro." }
        raw("/auth/v1/resend", "POST", json(JSONObject().put("email", email.trim()).put("type", "signup")))
    }
    suspend fun acceptProfile(name: String) {
        require(name.trim().length in 2..50) { "El nombre público debe tener de 2 a 50 caracteres." }
        authorized("/rest/v1/rpc/accept_social_profile", "POST", json(JSONObject().put("p_display_name", name.trim())))
    }
    suspend fun publicName(userId: String): String? {
        require(userId.matches(Regex("[0-9a-f-]{36}")))
        val data = JSONArray(authorized("/rest/v1/social_profiles?select=display_name&user_id=eq.$userId&limit=1"))
        return if (data.length() == 0) null else data.getJSONObject(0).getString("display_name")
    }
    suspend fun publishRunnerPosition(latitude: Double, longitude: Double): Pair<Double, Double> {
        require(latitude.isFinite() && latitude in -90.0..90.0 &&
            longitude.isFinite() && longitude in -180.0..180.0) { "Ubicacion no valida." }
        val data = JSONArray(authorized("/rest/v1/rpc/publish_runner_position", "POST",
            json(JSONObject().put("p_latitude", latitude).put("p_longitude", longitude))))
        val row = data.getJSONObject(0)
        return row.getDouble("latitude") to row.getDouble("longitude")
    }
    suspend fun clearRunnerPosition() {
        authorized("/rest/v1/rpc/clear_runner_position", "POST", json(JSONObject()))
    }
    suspend fun nearbyRunners(latitude: Double, longitude: Double): List<NearbyRunner> {
        require(latitude.isFinite() && latitude in -90.0..90.0 &&
            longitude.isFinite() && longitude in -180.0..180.0) { "Ubicacion no valida." }
        val data = JSONArray(authorized("/rest/v1/rpc/nearby_runners", "POST",
            json(JSONObject().put("p_latitude", latitude).put("p_longitude", longitude))))
        return (0 until data.length()).map { index ->
            val row = data.getJSONObject(index)
            NearbyRunner(row.getString("user_id"), row.getString("display_name"),
                row.getDouble("distance_m"), row.getDouble("latitude"), row.getDouble("longitude"))
        }
    }
    suspend fun socialRequests(): List<SocialRequest> {
        val data = JSONArray(authorized("/rest/v1/rpc/social_requests", "POST", json(JSONObject())))
        return (0 until data.length()).map { index ->
            val row = data.getJSONObject(index)
            SocialRequest(row.getString("direction"), row.getString("user_id"), row.getString("display_name"),
                row.getString("status"), row.getString("created_at"))
        }
    }
    suspend fun socialMatches(): List<SocialMatch> {
        val data = JSONArray(authorized("/rest/v1/rpc/my_matches", "POST", json(JSONObject())))
        return (0 until data.length()).map { index ->
            val row = data.getJSONObject(index)
            SocialMatch(row.getString("match_id"), row.getString("user_id"), row.getString("display_name"),
                row.getString("created_at"))
        }
    }
    suspend fun blockedUsers(): List<BlockedUser> {
        val data = JSONArray(authorized("/rest/v1/rpc/blocked_users", "POST", json(JSONObject())))
        return (0 until data.length()).map { index ->
            val row = data.getJSONObject(index)
            BlockedUser(row.getString("user_id"), row.optString("display_name", "Usuario bloqueado"))
        }
    }
    suspend fun follow(userId: String): FollowResult {
        require(userId.matches(Regex("[0-9a-f-]{36}")))
        val row = JSONArray(authorized("/rest/v1/rpc/follow_user", "POST",
            json(JSONObject().put("p_target", userId)))).getJSONObject(0)
        return FollowResult(row.getString("status"), if (row.isNull("match_id")) null else row.getString("match_id"))
    }
    suspend fun respondFollow(userId: String, accept: Boolean) {
        require(userId.matches(Regex("[0-9a-f-]{36}")))
        authorized("/rest/v1/rpc/respond_follow", "POST",
            json(JSONObject().put("p_from", userId).put("p_accept", accept)))
    }
    suspend fun blockUser(userId: String) {
        require(userId.matches(Regex("[0-9a-f-]{36}")))
        authorized("/rest/v1/rpc/block_user", "POST", json(JSONObject().put("p_target", userId)))
    }
    suspend fun unblockUser(userId: String) {
        require(userId.matches(Regex("[0-9a-f-]{36}")))
        authorized("/rest/v1/rpc/unblock_user", "POST", json(JSONObject().put("p_target", userId)))
    }
    suspend fun messages(matchId: String): List<ChatMessage> {
        require(matchId.matches(Regex("[0-9a-f-]{36}")))
        val data = JSONArray(authorized("/rest/v1/messages?match_id=eq.$matchId" +
            "&select=id,sender_id,body,created_at&order=created_at.asc,id.asc&limit=200"))
        return (0 until data.length()).map { index ->
            val row = data.getJSONObject(index)
            ChatMessage(row.getString("id"), row.getString("sender_id"), row.getString("body"),
                row.getString("created_at"))
        }
    }
    suspend fun sendMessage(matchId: String, body: String): ChatMessage {
        require(matchId.matches(Regex("[0-9a-f-]{36}")))
        require(body.trim().length in 1..500) { "El mensaje debe tener de 1 a 500 caracteres." }
        val text = body.trim()
        val row = JSONObject(authorized("/functions/v1/social-message", "POST",
            json(JSONObject().put("matchId", matchId).put("body", text)))).getJSONObject("data")
        return ChatMessage(row.getString("id"), session.value?.userId.orEmpty(), text,
            row.getString("created_at"))
    }
    suspend fun searchPublicProfiles(name: String): List<PublicProfileMatch> {
        val rows = JSONArray(authorized("/rest/v1/rpc/search_public_profiles", "POST",
            json(JSONObject().put("p_name", name))))
        return List(rows.length()) { index ->
            val row = rows.getJSONObject(index)
            PublicProfileMatch(row.getString("user_id"), row.getString("display_name"),
                row.optString("photo_name").takeUnless { row.isNull("photo_name") })
        }
    }

    suspend fun publicActivity(userId: String): PublicProfileActivity? {
        require(userId.matches(Regex("[0-9a-f-]{36}")))
        val data = JSONArray(authorized("/rest/v1/public_profiles?select=user_id,display_name,photo_name,photo_updated_at,total_points,entries_count&user_id=eq.$userId&limit=1"))
        if (data.length() == 0) return null
        val row = data.getJSONObject(0)
        return PublicProfileActivity(
            row.getString("user_id"),
            row.optString("display_name").takeIf { it.isNotBlank() },
            row.optString("photo_name").takeUnless { row.isNull("photo_name") || it.isBlank() },
            row.optString("photo_updated_at").takeUnless { row.isNull("photo_updated_at") || it.isBlank() },
            row.optLong("total_points", 0).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            row.optLong("entries_count", 0).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        )
    }
    /** Only the JPEG and an explicit consent flag leave the device; the file is already EXIF-free. */
    suspend fun uploadProfilePhoto(file: File, consent: Boolean): String = withContext(Dispatchers.IO) {
        require(consent) { "Autoriza publicar tu foto de perfil." }
        require(file.isFile && file.length() in 1..2 * 1024 * 1024) { "Foto de perfil no disponible." }
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("photo", file.name, file.readBytes().toRequestBody("image/jpeg".toMediaType()))
            .addFormDataPart("consent", "true").build()
        val response = JSONObject(authorized("/functions/v1/profile-photo", "POST", body))
        val result = response.optJSONObject("data") ?: response
        val name = listOf("photo_name", "photoName", "photo_path", "path").firstNotNullOfOrNull { key ->
            result.optString(key).takeIf { it.isNotBlank() }
        } ?: throw RemoteError("El servidor no devolvió la ruta de la foto de perfil.")
        requireProfilePath(name)
        name
    }
    suspend fun signedAvatar(path: String): String {
        requireProfilePath(path)
        val result = JSONObject(authorized("/storage/v1/object/sign/profile-photos/$path", "POST",
            json(JSONObject().put("expiresIn", 120))))
        return "$base/storage/v1${result.getString("signedURL")}"
    }
    suspend fun updateSocialVisibility(isPublic: Boolean, hasPhoto: Boolean) {
        authorized("/rest/v1/rpc/update_social_profile_visibility", "POST",
            json(JSONObject().put("p_is_public", isPublic).put("p_has_photo", hasPhoto)))
    }
    private fun requireProfilePath(path: String) {
        require(path.length in 1..200 && !path.startsWith("/") && !path.contains("..") &&
            path.matches(Regex("[0-9A-Za-z._/-]+\\.jpg"))) { "Ruta de avatar no válida." }
    }
    suspend fun logout() {
        // Require the real server logout to succeed; don't falsely claim refresh tokens were revoked offline.
        authorized("/auth/v1/logout?scope=global", "POST", "".toRequestBody())
        clearSession()
    }
    suspend fun clearSession() = withContext(Dispatchers.IO) { store.clear(); mutableSession.value = null }
    suspend fun feed(offset: Int): List<SharedCityEntry> {
        val array = JSONArray(authorized("/rest/v1/city_entries?select=*&order=created_at.desc,id.desc&limit=100&offset=$offset"))
        return (0 until array.length()).map { index ->
            val row = array.getJSONObject(index)
            SharedCityEntry(row.getString("id"), row.getString("owner_id"), row.getString("kind"), row.getString("label"),
                row.getString("description"), row.getDouble("latitude"), row.getDouble("longitude"), row.getInt("points"),
                row.getBoolean("resolved"), row.getString("photo_path"))
        }
    }
    suspend fun signedPhoto(path: String): String {
        require(path.matches(Regex("[0-9a-f-]{36}/[0-9a-f-]{36}\\.jpg")))
        val result = JSONObject(authorized("/storage/v1/object/sign/city-photos/$path", "POST",
            json(JSONObject().put("expiresIn", 120))))
        return "$base/storage/v1${result.getString("signedURL")}"
    }
    suspend fun classify(file: File, plogging: Boolean, userId: String): PhotoSuggestion = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("kind", if (plogging) "PLOGGING" else "REPORT")
            .put("jpegBase64", Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
        val data = JSONObject(raw("/functions/v1/ai-gateway", "POST",
            json(JSONObject().put("task", "photo").put("payload", payload)),
            token(expectedUserId = userId), photoClient)).getJSONObject("data")
        val label = data.getString("label")
        val valid = if (plogging) WasteQuantity.entries.any { it.name == label } else ReportKind.entries.any { it.name == label }
        if (!valid) throw RemoteError("La IA no devolvió una categoría válida. Puedes clasificar manualmente.")
        PhotoSuggestion(label, data.getString("reason"), data.getBoolean("unsafe"))
    }
    /**
     * PF-012: tarea "advisor" del gateway. Envía la pregunta y, solo si la persona lo autorizó en esta consulta,
     * hasta 7 resúmenes diarios (sin identidad, ubicación ni medidas del perfil de salud). Cualquier fallo se
     * traduce a un [AdvisorRemoteException] para que la app muestre un respaldo explícito, nunca una respuesta inventada.
     */
    suspend fun advise(question: String, summaries: List<DaySummary>): String = withContext(Dispatchers.IO) {
        if (!configured) throw AdvisorRemoteException(FallbackReason.NOT_CONFIGURED)
        val current = session.value ?: throw AdvisorRemoteException(FallbackReason.NO_SESSION)
        val payload = JSONObject().put("question", question).put("summaries", JSONArray().apply {
            summaries.forEach { item ->
                put(JSONObject().put("day", item.day).put("distanceMeters", item.distanceMeters)
                    .put("durationMinutes", item.durationMinutes).put("ascentMeters", item.ascentMeters)
                    .apply {
                        item.kcalEstimate?.let { put("kcalEstimate", it) }
                        item.waterMl?.let { put("waterMl", it) }
                    })
            }
        })
        try {
            val data = JSONObject(raw("/functions/v1/ai-gateway", "POST",
                json(JSONObject().put("task", "advisor").put("payload", payload)),
                token(expectedUserId = current.userId), photoClient)).getJSONObject("data")
            val tips = data.optJSONArray("tips")
            buildString {
                append(data.getString("answer"))
                if (tips != null) for (index in 0 until tips.length()) append("\n• ").append(tips.getString(index))
            }
        } catch (error: RemoteError) {
            throw AdvisorRemoteException(when {
                error.status == 429 -> FallbackReason.LIMIT
                error.status == 401 || error.status == 403 -> FallbackReason.NO_SESSION
                error.status in 400..499 -> FallbackReason.INVALID_RESPONSE
                error.status >= 500 -> FallbackReason.SERVER_DOWN
                else -> FallbackReason.OFFLINE
            })
        } catch (_: org.json.JSONException) {
            throw AdvisorRemoteException(FallbackReason.INVALID_RESPONSE)
        }
    }
    suspend fun publish(id: String, plogging: Boolean, consent: Boolean) {
        require(consent) { "Autoriza explícitamente publicar foto y ubicación." }
        val uid = session.value?.userId ?: throw RemoteError("Inicia sesión.")
        // The local mutation lock keeps delete/photo cleanup from racing with an upload.
        local.access {
            val dao = database.localDao()
            val p = if (plogging) dao.findPlogging(id) else null
            val r = if (!plogging) dao.findReport(id) else null
            require(p != null || r != null) { "El registro local ya no existe." }
            val old = database.publicationDao().find(id)
            require(old == null || old.ownerId == uid) { "Este registro pertenece a otra cuenta; no se vuelve a publicar." }
            val file = local.photos.file(if (plogging) PhotoDirectory.PLOGGING else PhotoDirectory.REPORTS, p?.photoName ?: r!!.photoName)
            val body = MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("id", id).addFormDataPart("kind", if (plogging) "PLOGGING" else "REPORT")
                .addFormDataPart("label", p?.quantity ?: r!!.kind)
                .addFormDataPart("description", r?.description ?: "")
                .addFormDataPart("latitude", (p?.latitude ?: r!!.latitude).toString())
                .addFormDataPart("longitude", (p?.longitude ?: r!!.longitude).toString()).addFormDataPart("consent", "true")
                .addFormDataPart("photo", "photo.jpg", file.readBytes().toRequestBody("image/jpeg".toMediaType())).build()
            authorized("/functions/v1/city-submit", "POST", body)
            database.publicationDao().save(PublicationEntity(id, uid, id, if (plogging) "PLOGGING" else "REPORT"))
        }
    }
    suspend fun resolve(id: String, resolved: Boolean) {
        authorized("/rest/v1/rpc/set_report_resolved", "POST", json(JSONObject().put("p_id", id).put("p_resolved", resolved)))
    }
    suspend fun deletePublication(id: String) {
        authorized("/functions/v1/city-delete", "POST", json(JSONObject().put("id", id)))
        local.access { database.publicationDao().delete(id) }
    }
    private suspend fun addZoneMeters(entry: PendingZoneMeterEntity): ZoneProgress {
        val owner = requireNotNull(entry.owner)
        val cell = com.pacefit.ai.domain.ZonePolicy.cellId(entry.latitude, entry.longitude)
        val data = JSONArray(raw("/rest/v1/rpc/submit_zone_leg", "POST", json(JSONObject()
            .put("p_cell", cell).put("p_delta_lat", entry.deltaLat).put("p_delta_lng", entry.deltaLng)
            .put("p_started", entry.createdAt).put("p_duration", entry.duration)
            .put("p_request_id", entry.requestId)), token(expectedUserId = owner)))
        val row = data.getJSONObject(0)
        return ZoneProgress(row.getString("cell_id"), row.getDouble("meters"))
    }
    suspend fun flushZones(owner: String): List<ZoneCell> {
        local.zoneQueue(owner).forEach { entry ->
            try {
                addZoneMeters(entry)
                local.zoneSent(entry.requestId)
            } catch (error: RemoteError) {
                if (error.status != 404) local.zoneFailed(entry.requestId)
                throw error
            }
        }
        return zoneOwners()
    }
    suspend fun zoneOwners(): List<ZoneCell> {
        val data = JSONArray(authorized("/rest/v1/zone_owners?select=cell_id,week,user_id,meters,disputed&limit=2000"))
        return (0 until data.length()).map { index ->
            val row = data.getJSONObject(index)
            ZoneCell(row.getString("cell_id"), row.getString("week"), row.getString("user_id"),
                row.getDouble("meters"), row.getBoolean("disputed"))
        }
    }
    suspend fun zoneRanking(): List<ZoneRank> {
        val data = JSONArray(authorized("/rest/v1/zone_weekly_ranking?select=user_id,week,meters,cells&order=meters.desc,user_id&limit=50"))
        return (0 until data.length()).map { index ->
            val row = data.getJSONObject(index)
            ZoneRank(row.getString("user_id"), row.getString("week"), row.getDouble("meters"), row.getInt("cells"))
        }
    }
    suspend fun deleteAccount(confirmation: String) {
        withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
            val user = requireNotNull(session.value) { "Inicia sesión." }
            val old = if (deletionRequest.exists()) JSONObject(deletionRequest.readText()) else null
            val receipt = if (old?.optString("user_id") == user.userId) old.getString("request_id") else {
                val bytes = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
                val nonce = bytes.joinToString("") { "%02x".format(it.toInt() and 255) }
                java.io.FileOutputStream(deletionRequest).use {
                    it.write(JSONObject().put("user_id", user.userId).put("request_id", nonce).toString().toByteArray()); it.fd.sync()
                }
                nonce
            }
            val body = json(JSONObject().put("confirmation", confirmation).put("requestId", receipt))
            try { raw("/functions/v1/account-delete", "POST", body, user.accessToken) }
            catch (error: RemoteError) {
                if (error.status != 401) throw error
                authorized("/functions/v1/account-delete", "POST", body)
            }
            java.io.FileOutputStream(deletionAck).use { it.write(1); it.fd.sync() }
            finishLocalDeletion()
        }
    }
    private suspend fun finishLocalDeletion() {
        clearSession()
        local.eraseAll()
        check(!deletionRequest.exists() || deletionRequest.delete())
        check(deletionAck.delete()) { "El borrado local se completará al reiniciar." }
    }
}
