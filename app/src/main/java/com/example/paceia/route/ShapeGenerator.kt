package com.example.paceia.route

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Abstracción de generación de figuras. Siempre se ejecuta fuera del hilo principal.
 * `sketch` es opcional: el boceto ya normalizado (0..1) que el usuario dibujó.
 */
interface ShapeGenerator {
    fun generate(prompt: String, points: Int, sketch: List<Pt>? = null): ShapeResult
}

/** Alternativa funcional sin red: reconoce corazón, gato y casa; si hay boceto lo remuestrea. */
class LocalShapeGenerator : ShapeGenerator {
    override fun generate(prompt: String, points: Int, sketch: List<Pt>?): ShapeResult {
        if (points < ShapeRules.MIN_POINTS || points > ShapeRules.MAX_POINTS) {
            return ShapeResult.Invalid("El número de puntos debe estar entre ${ShapeRules.MIN_POINTS} y ${ShapeRules.MAX_POINTS}.")
        }
        val p = prompt.lowercase()
        val named = when {
            p.contains("coraz") || p.contains("heart") -> ShapeLibrary.heart(points)
            p.contains("gato") || p.contains("cat") -> ShapeLibrary.cat(points)
            p.contains("casa") || p.contains("house") -> ShapeLibrary.house(points)
            else -> null
        }
        if (named != null) return named
        if (sketch != null && sketch.size >= 8) {
            val closed = ShapeNormalizer.looksClosed(sketch)
            return ShapeValidator.validate(ShapeNormalizer.normalize(Resampler.resample(sketch, closed, points)), closed)
        }
        return ShapeResult.Invalid("Sin IA configurada solo puedo crear corazón, gato o casa, o procesar un dibujo.")
    }
}

/**
 * Cliente de un endpoint HTTPS propio (proxy hacia el modelo de IA). No lleva claves en el APK.
 * Petición: {"prompt":"...","points":80,"format":"normalized_xy","sketch":[[x,y],...]}
 * Respuesta: {"closed":true,"points":[[x,y],...]}  (se valida SIEMPRE antes de usarla)
 */
class RemoteShapeGenerator(private val endpoint: String) : ShapeGenerator {
    override fun generate(prompt: String, points: Int, sketch: List<Pt>?): ShapeResult {
        if (!endpoint.startsWith("https://")) return ShapeResult.Invalid("El endpoint de IA debe usar HTTPS.")
        return try {
            val body = JSONObject().put("prompt", prompt).put("points", points).put("format", "normalized_xy")
            if (sketch != null) {
                val arr = JSONArray()
                sketch.forEach { arr.put(JSONArray().put(it.x).put(it.y)) }
                body.put("sketch", arr)
            }
            val conn = URL(endpoint).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 10000
            conn.readTimeout = 20000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            conn.disconnect()
            if (code !in 200..299) ShapeResult.Invalid("La IA respondió con error $code.") else ShapeJsonParser.parse(text)
        } catch (e: Exception) {
            ShapeResult.Invalid("No se pudo contactar con la IA: ${e.message ?: "error de red"}")
        }
    }
}

object ShapeJsonParser {
    /** Acepta {"closed":bool,"points":[[x,y],...]} o points como [{"x":..,"y":..}]. Cualquier otra cosa es inválida. */
    fun parse(json: String): ShapeResult {
        return try {
            val obj = JSONObject(json)
            val arr = obj.optJSONArray("points") ?: return ShapeResult.Invalid("Respuesta de IA sin lista de puntos.")
            val closed = obj.optBoolean("closed", false)
            val pts = ArrayList<Pt>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.get(i)
                when (item) {
                    is JSONArray -> {
                        if (item.length() != 2) return ShapeResult.Invalid("Punto ${i + 1} malformado.")
                        pts.add(Pt(item.getDouble(0), item.getDouble(1)))
                    }
                    is JSONObject -> pts.add(Pt(item.getDouble("x"), item.getDouble("y")))
                    else -> return ShapeResult.Invalid("Punto ${i + 1} malformado.")
                }
            }
            ShapeValidator.validate(pts, closed)
        } catch (e: JSONException) {
            ShapeResult.Invalid("Respuesta de IA malformada.")
        }
    }
}
