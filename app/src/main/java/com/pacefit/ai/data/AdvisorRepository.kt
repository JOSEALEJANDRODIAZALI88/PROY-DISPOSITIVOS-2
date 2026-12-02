package com.pacefit.ai.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import com.pacefit.ai.domain.AdvisorContext
import com.pacefit.ai.domain.AdvisorRemoteException
import com.pacefit.ai.domain.AdvisorReply
import com.pacefit.ai.domain.AdvisorSafety
import com.pacefit.ai.domain.AdvisorService
import com.pacefit.ai.domain.DaySummary
import com.pacefit.ai.domain.FallbackReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/** PF-012: conversación del asesor, solo en este teléfono (Room). Nunca se sube. */
@Entity(tableName = "advisor_messages", indices = [Index("createdAt")])
data class AdvisorMessageEntity(
    @PrimaryKey val id: String,
    val role: String, // USER | ASSISTANT
    val text: String,
    val source: String?, // AI | RULES | FALLBACK, solo para ASSISTANT
    val reason: String?, // motivo del respaldo, si lo hubo
    val urgent: Boolean,
    val createdAt: Long,
)

@Dao
interface AdvisorDao {
    @Query("SELECT * FROM advisor_messages ORDER BY createdAt, id")
    fun observe(): Flow<List<AdvisorMessageEntity>>

    @Upsert
    suspend fun save(message: AdvisorMessageEntity)

    @Query("DELETE FROM advisor_messages")
    suspend fun deleteAll()

    /** La conversación está acotada: se conservan los 200 mensajes más recientes. */
    @Query("DELETE FROM advisor_messages WHERE id NOT IN (SELECT id FROM advisor_messages ORDER BY createdAt DESC, id DESC LIMIT 200)")
    suspend fun trim()
}

class AdvisorRepository(
    private val database: HealthDatabase,
    private val local: LocalRepository,
    private val remote: suspend (String, List<DaySummary>) -> String,
    private val clock: () -> Long = System::currentTimeMillis,
    private val idFactory: () -> String = { UUID.randomUUID().toString() },
) {
    private val dao get() = database.advisorDao()
    val messages: Flow<List<AdvisorMessageEntity>> get() = dao.observe()

    /**
     * Guarda la pregunta, responde con reglas de seguridad / IA / respaldo explícito y guarda la respuesta.
     * La llamada de red no mantiene el bloqueo de escritura local.
     */
    suspend fun ask(question: String, summaries: List<DaySummary>): AdvisorReply {
        val text = question.trim()
        AdvisorSafety.questionProblem(text)?.let { throw IllegalArgumentException(it) }
        val askedAt = maxOf(clock(), 1L)
        local.access {
            dao.save(AdvisorMessageEntity(idFactory(), "USER", text, null, null, false, askedAt))
        }
        val service = AdvisorService { q, context ->
            try {
                remote(q, context)
            } catch (error: AdvisorRemoteException) {
                throw error
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                throw AdvisorRemoteException(FallbackReason.SERVER_DOWN)
            }
        }
        val reply = service.reply(text, summaries)
        local.access {
            dao.save(AdvisorMessageEntity(idFactory(), "ASSISTANT", reply.text, reply.source.name,
                reply.reason?.label, reply.urgent, maxOf(clock(), askedAt + 1)))
            dao.trim()
        }
        return reply
    }

    suspend fun clear() = local.access { dao.deleteAll() }
}

/**
 * Resúmenes diarios de los últimos 7 días para el asesor, solo si la persona lo autoriza en esa consulta.
 * Sin ubicación, sin identidad y sin medidas del perfil de salud (el peso solo se usa localmente para estimar kcal).
 */
suspend fun buildAdvisorSummaries(
    database: HealthDatabase,
    weightKg: Double?,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): List<DaySummary> {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val since = today.minusDays(AdvisorContext.MAX_SUMMARIES - 1L).atStartOfDay(zone).toInstant().toEpochMilli()
    val activity = database.activityDao()
    val sessions = activity.finishedSince(since).map { session ->
        val segments = activity.segmentsOnce(session.id)
        val effort = effortFor(activity.pointsOnce(session.id), segments, weightKg)
        DaySummary(
            day = Instant.ofEpochMilli(session.startedAt).atZone(zone).toLocalDate().toString(),
            distanceMeters = segments.filter { it.includedInMetrics }.sumOf { it.distanceMeters },
            durationMinutes = session.durationMillis / 60_000.0,
            ascentMeters = effort?.ascentMeters ?: 0.0,
            kcalEstimate = effort?.kcal,
            waterMl = null,
        )
    }
    val water = (0 until AdvisorContext.MAX_SUMMARIES).mapNotNull { offset ->
        val day = today.minusDays(offset.toLong())
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        database.modulesDao().waterBetween(start, end).takeIf { it > 0 }
            ?.let { DaySummary(day.toString(), 0.0, 0.0, 0.0, null, it.toDouble()) }
    }
    return AdvisorContext.build(sessions + water)
}
