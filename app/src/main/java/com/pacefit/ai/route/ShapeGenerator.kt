package com.pacefit.ai.route

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

interface ShapeGenerator {
    fun generate(prompt: String, points: Int, sketch: List<Pt>? = null): ShapeResult
}

class LocalShapeGenerator : ShapeGenerator {
    override fun generate(prompt: String, points: Int, sketch: List<Pt>?): ShapeResult {
        if (points < ShapeRules.MIN_POINTS || points > ShapeRules.MAX_POINTS) {
            return ShapeResult.Invalid("El número de puntos debe estar entre ${ShapeRules.MIN_POINTS} y ${ShapeRules.MAX_POINTS}.")
        }
        val normalizedPrompt = prompt.lowercase()
        val named = when {
            normalizedPrompt.contains("coraz") || normalizedPrompt.contains("heart") -> ShapeLibrary.heart(points)
            normalizedPrompt.contains("gato") || normalizedPrompt.contains("cat") -> ShapeLibrary.cat(points)
            normalizedPrompt.contains("casa") || normalizedPrompt.contains("house") -> ShapeLibrary.house(points)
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

object ShapeJsonParser {
    fun parse(json: String): ShapeResult {
        return try {
            val objectValue = JSONObject(json)
            val array = objectValue.optJSONArray("points")
                ?: return ShapeResult.Invalid("Respuesta de IA sin lista de puntos.")
            val closed = objectValue.optBoolean("closed", false)
            val points = ArrayList<Pt>(array.length())
            for (index in 0 until array.length()) {
                val item = array.get(index)
                when (item) {
                    is JSONArray -> {
                        if (item.length() != 2) return ShapeResult.Invalid("Punto ${index + 1} malformado.")
                        points.add(Pt(item.getDouble(0), item.getDouble(1)))
                    }
                    is JSONObject -> points.add(Pt(item.getDouble("x"), item.getDouble("y")))
                    else -> return ShapeResult.Invalid("Punto ${index + 1} malformado.")
                }
            }
            ShapeValidator.validate(points, closed)
        } catch (error: JSONException) {
            ShapeResult.Invalid("Respuesta de IA malformada.")
        }
    }
}
