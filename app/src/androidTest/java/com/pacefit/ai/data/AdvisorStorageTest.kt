package com.pacefit.ai.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pacefit.ai.domain.AdviceSource
import com.pacefit.ai.domain.AdvisorRemoteException
import com.pacefit.ai.domain.DaySummary
import com.pacefit.ai.domain.FallbackReason
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** PF-012: la conversación se guarda en Room, sobrevive al reinicio y cada fallo deja un respaldo explícito. */
@RunWith(AndroidJUnit4::class)
class AdvisorStorageTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "advisor-test-${UUID.randomUUID()}.db"
    private val root = File(context.filesDir, "advisor-test-${UUID.randomUUID()}")
    private lateinit var database: HealthDatabase
    private lateinit var local: LocalRepository
    private var clockValue = 1_700_000_000_000L
    private var remoteCalls = 0
    private var remote: suspend (String, List<DaySummary>) -> String = { _, _ -> "Aumenta la carga de forma gradual." }
    private val summaries = listOf(DaySummary("2026-11-30", 4000.0, 40.0, 60.0, 250.0, 500.0))

    private fun advisor() = AdvisorRepository(database, local, { q, s -> remoteCalls++; remote(q, s) }, { clockValue++ })

    private fun open() {
        database = Room.databaseBuilder(context, HealthDatabase::class.java, name).build()
        local = LocalRepository(database, PrivatePhotoStore(context, root), context.getDatabasePath(name))
    }

    @Before fun prepare() = open()

    @After fun clean() {
        database.close()
        context.deleteDatabase(name)
        root.deleteRecursively()
    }

    @Test fun savesQuestionAndAiAnswerInOrderAndSurvivesReopen() = runBlocking {
        val reply = advisor().ask("¿Cómo voy?", summaries)
        assertEquals(AdviceSource.AI, reply.source)
        database.close()
        open()
        val saved = advisor().messages.first()
        assertEquals(listOf("USER", "ASSISTANT"), saved.map { it.role })
        assertEquals("AI", saved.last().source)
        assertEquals("¿Cómo voy?", saved.first().text)
    }

    @Test fun urgentQuestionIsAnsweredByRulesWithoutCallingTheRemote() = runBlocking {
        val reply = advisor().ask("Tengo dolor de pecho", summaries)
        assertEquals(0, remoteCalls)
        assertTrue(reply.urgent)
        val saved = advisor().messages.first()
        assertEquals("RULES", saved.last().source)
        assertTrue(saved.last().urgent)
    }

    @Test fun everyRemoteFailureStoresAnExplicitFallback() = runBlocking {
        for (reason in FallbackReason.entries) {
            remote = { _, _ -> throw AdvisorRemoteException(reason) }
            val reply = advisor().ask("¿Cómo voy?", summaries)
            assertEquals(AdviceSource.FALLBACK, reply.source)
            assertEquals(reason, reply.reason)
        }
        val fallbacks = advisor().messages.first().filter { it.role == "ASSISTANT" }
        assertEquals(FallbackReason.entries.size, fallbacks.size)
        assertTrue(fallbacks.all { it.source == "FALLBACK" && it.reason != null && it.text.startsWith("Respuesta automática sin IA") })
    }

    @Test fun unexpectedExceptionsAndUnsafeAnswersBecomeFallbacks() = runBlocking {
        remote = { _, _ -> throw IllegalStateException("fallo inesperado privado") }
        val crashed = advisor().ask("¿Cómo voy?", summaries)
        assertEquals(FallbackReason.SERVER_DOWN, crashed.reason)
        assertFalse(crashed.text.contains("privado"))
        remote = { _, _ -> "Toma 500 mg de ibuprofeno" }
        val unsafe = advisor().ask("¿Cómo voy?", summaries)
        assertEquals(FallbackReason.INVALID_RESPONSE, unsafe.reason)
        assertFalse(unsafe.text.contains("ibuprofeno"))
    }

    @Test fun invalidQuestionsAreRejectedAndNotStored() = runBlocking {
        for (bad in listOf("", "x".repeat(501), "estoy en -16.500412, -68.150321")) {
            assertThrows(IllegalArgumentException::class.java) { runBlocking { advisor().ask(bad, summaries) } }
        }
        assertEquals(0, remoteCalls)
        assertTrue(advisor().messages.first().isEmpty())
    }

    @Test fun conversationIsBoundedAndCanBeClearedAndErased() = runBlocking {
        val repo = advisor()
        repeat(105) { repo.ask("pregunta $it", emptyList()) }
        assertEquals(200, repo.messages.first().size)
        repo.clear()
        assertTrue(repo.messages.first().isEmpty())
        repo.ask("otra", emptyList())
        local.eraseAll()
        assertTrue(repo.messages.first().isEmpty())
        assertEquals(0L, local.inspect("advisor_messages").count)
    }

    @Test fun summariesBuilderOnlyUsesFinishedSessionsAndWaterOfLastSevenDays() = runBlocking {
        val now = 1_700_000_000_000L
        database.modulesDao().addWaterLog(WaterLogEntity(milliliters = 300, loggedAt = now - 1_000))
        database.modulesDao().addWaterLog(WaterLogEntity(milliliters = 200, loggedAt = now - 2_000))
        database.modulesDao().addWaterLog(WaterLogEntity(milliliters = 900, loggedAt = now - 20L * 86_400_000))
        val result = buildAdvisorSummaries(database, 70.0, now)
        assertTrue(result.size <= 7)
        assertEquals(500.0, result.sumOf { it.waterMl ?: 0.0 }, 0.0)
        assertTrue(result.all { it.distanceMeters == 0.0 && it.kcalEstimate == null })
    }
}
