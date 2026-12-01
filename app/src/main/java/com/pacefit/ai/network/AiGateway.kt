package com.pacefit.ai.network

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.pacefit.ai.domain.model.AiGatewayConfig
import com.pacefit.ai.domain.model.AiRequest
import com.pacefit.ai.domain.model.AiResponse
import com.pacefit.ai.domain.model.AiTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * PF-012 — Cliente del gateway de IA.
 * Modo demo local cuando no hay credenciales o se fuerza useDemoMode.
 * Nunca incluye secretos del modelo en el cliente.
 */
class AiGateway(
    private val config: AiGatewayConfig,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
) {
    private val gson = Gson()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun invoke(task: AiTask, payload: Map<String, Any?>): AiResponse =
        withContext(Dispatchers.IO) {
            if (config.useDemoMode || config.baseUrl.isBlank()) {
                return@withContext demoResponse(task, payload)
            }
            try {
                val body = gson.toJson(AiRequest(task.value, payload))
                    .toRequestBody(jsonMedia)
                val request = Request.Builder()
                    .url("${config.baseUrl.trimEnd('/')}/functions/v1/ai-gateway")
                    .addHeader("Authorization", "Bearer ${config.anonKey}")
                    .addHeader("Content-Type", "application/json")
                    .post(body)
                    .build()
                client.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext AiResponse(
                            ok = false,
                            error = "HTTP ${response.code}: ${text.take(200)}"
                        )
                    }
                    parseResponse(text)
                }
            } catch (e: Exception) {
                AiResponse(ok = false, error = "Error de red: ${e.message}")
            }
        }

    private fun parseResponse(text: String): AiResponse {
        return try {
            val type = object : TypeToken<Map<String, Any?>>() {}.type
            val map: Map<String, Any?> = gson.fromJson(text, type)
            val ok = map["ok"] as? Boolean ?: false
            if (ok) {
                @Suppress("UNCHECKED_CAST")
                val data = map["data"] as? Map<String, Any?>
                AiResponse(ok = true, data = data)
            } else {
                AiResponse(ok = false, error = map["error"]?.toString() ?: "Error desconocido")
            }
        } catch (e: Exception) {
            AiResponse(ok = false, error = "Respuesta inválida del servidor")
        }
    }

    /**
     * Respuestas de demostración claramente identificadas.
     * No se presentan como respuestas reales de un modelo de IA.
     */
    private fun demoResponse(task: AiTask, payload: Map<String, Any?>): AiResponse {
        val text = when (task) {
            AiTask.ADVISOR -> {
                val question = payload["message"]?.toString().orEmpty()
                " [DEMO LOCAL] Soy el asesor de demostración de PaceFit AI. " +
                        "Has preguntado: «${question.take(120)}». " +
                        "En modo real, el gateway usaría resúmenes de los últimos 7 días " +
                        "(sin nombre, correo ni GPS exacto). " +
                        "Los cálculos de esfuerzo y nutrición son matemáticos, no IA. " +
                        "No ofrezco diagnósticos ni dosis médicas."
            }
            AiTask.EXPLAIN ->
                " [DEMO LOCAL] Explicación de muestra: el esfuerzo en subida aumenta " +
                        "según el modelo de Minetti porque el costo energético crece con la pendiente. " +
                        "Tobler solo estima el tiempo de marcha."
            AiTask.PHOTO ->
                " [DEMO LOCAL] Clasificación de foto no disponible en modo demo. " +
                        "Confirma manualmente el alimento o la categoría del reporte."
            AiTask.MODERATE ->
                mapOf("allowed" to true, "reason" to "demo: mensaje permitido")
            AiTask.DRAW ->
                mapOf(
                    "points" to listOf(
                        mapOf("x" to 0.5, "y" to 0.1),
                        mapOf("x" to 0.7, "y" to 0.4),
                        mapOf("x" to 0.5, "y" to 0.9),
                        mapOf("x" to 0.3, "y" to 0.4)
                    ),
                    "note" to "Figura de demostración; no ajustada a calles."
                )
            AiTask.ICEBREAKERS ->
                listOf(
                    "¿Te anima una caminata por Sopocachi?",
                    "¿Prefieres ruta corta o más suave?",
                    "¡Hola! ¿Salimos a correr esta semana?"
                )
        }
        val data: Map<String, Any?> = when (text) {
            is String -> mapOf("reply" to text, "demo" to true)
            is Map<*, *> -> @Suppress("UNCHECKED_CAST") (text as Map<String, Any?>) + ("demo" to true)
            is List<*> -> mapOf("items" to text, "demo" to true)
            else -> mapOf("raw" to text.toString(), "demo" to true)
        }
        return AiResponse(ok = true, data = data)
    }
}
