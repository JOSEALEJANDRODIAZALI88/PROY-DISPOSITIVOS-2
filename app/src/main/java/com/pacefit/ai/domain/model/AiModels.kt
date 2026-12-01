package com.pacefit.ai.domain.model

/**
 * PF-012 — Contratos del gateway de IA y conversación local.
 */
data class AiRequest(
    val task: String,
    val payload: Map<String, Any?>
)

data class AiResponse(
    val ok: Boolean,
    val data: Map<String, Any?>? = null,
    val error: String? = null
)

enum class AiTask(val value: String) {
    ADVISOR("advisor"),
    EXPLAIN("explain"),
    PHOTO("photo"),
    MODERATE("moderate"),
    DRAW("draw"),
    ICEBREAKERS("icebreakers")
}

data class ChatMessage(
    val id: Long = 0,
    val role: MessageRole,
    val content: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val isLocalDemo: Boolean = false,
    val error: String? = null
)

enum class MessageRole {
    USER, ASSISTANT, SYSTEM
}

data class DailySummaryForAi(
    val dateLabel: String,
    val distanceKm: Double?,
    val elevationM: Double?,
    val energyKcal: Double?,
    val waterMl: Double?,
    val mealsCalories: Double?
)

data class AiGatewayConfig(
    val baseUrl: String,
    val anonKey: String,
    val useDemoMode: Boolean
)
