package com.pacefit.ai.domain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** PF-012 (cliente): contexto sin identidad/GPS, seguridad sin IA y respaldos explícitos. */
class AdvisorTest {
    private fun day(day: String, meters: Double = 1000.0, kcal: Double? = 80.0) =
        DaySummary(day, meters, 20.0, 15.0, kcal, 500.0)

    // ---- Contexto: hasta 7 resúmenes, sin identidad ni GPS ---------------------------------------

    @Test
    fun contextKeepsAtMostSevenNewestDaysInOrder() {
        val raw = (1..12).map { day("2026-11-%02d".format(it)) }.shuffled()
        val context = AdvisorContext.build(raw)
        assertEquals(7, context.size)
        assertEquals("2026-11-06", context.first().day)
        assertEquals("2026-11-12", context.last().day)
        assertEquals(context.map { it.day }.sorted(), context.map { it.day })
    }

    @Test
    fun sessionsOfTheSameDayAreMergedAndValuesSanitized() {
        val context = AdvisorContext.build(listOf(
            day("2026-11-30", 1000.0, 50.0), day("2026-11-30", 2500.0, null),
            DaySummary("2026-11-29", Double.NaN, -5.0, Double.POSITIVE_INFINITY, Double.NaN, -1.0),
            DaySummary("2026-11-28", 9e9, 9e9, 9e9, 9e9, 9e9),
            DaySummary("not-a-date", 1.0, 1.0, 1.0, null, null),
            DaySummary("2026-11-27 13:45", 1.0, 1.0, 1.0, null, null), // con hora: se descarta
        ))
        assertEquals(listOf("2026-11-28", "2026-11-29", "2026-11-30"), context.map { it.day })
        val merged = context.last()
        assertEquals(3500.0, merged.distanceMeters, 0.0)
        assertEquals(50.0, merged.kcalEstimate!!, 0.0)
        val bad = context[1]
        assertEquals(0.0, bad.distanceMeters, 0.0)
        assertEquals(0.0, bad.durationMinutes, 0.0)
        assertEquals(0.0, bad.ascentMeters, 0.0)
        assertEquals(0.0, bad.kcalEstimate!!, 0.0)
        assertEquals(0.0, bad.waterMl!!, 0.0)
        val huge = context.first()
        assertEquals(100_000.0, huge.distanceMeters, 0.0)
        assertEquals(1_440.0, huge.durationMinutes, 0.0)
        assertEquals(20_000.0, huge.kcalEstimate!!, 0.0)
    }

    @Test
    fun summaryTypeCannotCarryIdentityOrLocation() {
        val fields = DaySummary::class.java.declaredFields.map { it.name.lowercase() }
        listOf("lat", "lon", "gps", "name", "email", "user", "phone", "address", "photo").forEach { forbidden ->
            assertTrue("campo prohibido: $forbidden", fields.none { it.contains(forbidden) })
        }
        assertTrue(AdvisorContext.build(emptyList()).isEmpty())
    }

    // ---- Seguridad sin IA -----------------------------------------------------------------------

    @Test
    fun severeSymptomsAreUrgentWithoutAnyAi() {
        listOf(
            "Tengo dolor de pecho al correr", "me falta el aire", "Siento FALTA DE AIRE en reposo", "Casi me desmayo",
            "me desmayé en la subida", "estoy confundido y desorientado", "tuve una convulsión",
            "vomité con sangre", "tengo los labios azules", "dolor de cabeza intenso en altura",
            "no puedo respirar bien", "¿Es normal sentir opresión en el pecho?", "quiero morir",
            "me cuesta respirar", "pérdida de conocimiento",
        ).forEach { assertTrue("Debía ser urgente: $it", AdvisorSafety.isUrgent(it)) }
    }

    @Test
    fun ordinaryQuestionsAreNotUrgent() {
        listOf(
            "¿Cuánta agua debo beber hoy?", "¿Cómo mejoro mi ritmo en subida?", "Explícame mi pendiente de 8 %",
            "¿Qué comer después de correr?", "Me duelen un poco las piernas hoy",
        ).forEach { assertFalse("No debía ser urgente: $it", AdvisorSafety.isUrgent(it)) }
        assertFalse(AdvisorSafety.isUrgent(""))
    }

    @Test
    fun answersWithDosesMedicationsOrDiagnosesAreRejected() {
        listOf(
            "Toma 500 mg de ibuprofeno cada 8 horas", "La dosis de acetazolamida es de 125", "Tómate dos pastillas",
            "Usa paracetamol si te duele", "Tienes mal de altura", "Tienes soroche, es normal", "Padeces hipertensión",
            "Tu diagnóstico es deshidratación", "Necesitas un antibiótico", "Una inyección te ayudará",
            "Toma 2 comprimidos", "Aplica 5 gotas",
        ).forEach { assertTrue("Debía rechazarse: $it", AdvisorSafety.isUnsafeAnswer(it)) }
    }

    @Test
    fun safeAnswersPass() {
        listOf(
            "Bebe 500 ml de agua en la próxima hora y sube de forma gradual.",
            "Esta semana acumulaste 12 km; aumenta como máximo un 10 % por semana.",
            "No puedo dar diagnósticos. Si empeoras, busca atención médica.",
            "La pendiente del 8 % encarece cada metro de subida.",
        ).forEach { assertFalse("No debía rechazarse: $it", AdvisorSafety.isUnsafeAnswer(it)) }
    }

    @Test
    fun questionsWithExactLocationOrContactDataAreNotSent() {
        assertNull(AdvisorSafety.questionProblem("¿Cómo está mi semana?"))
        assertNotNull(AdvisorSafety.questionProblem(""))
        assertNotNull(AdvisorSafety.questionProblem("   "))
        assertNotNull(AdvisorSafety.questionProblem("x".repeat(501)))
        assertNull(AdvisorSafety.questionProblem("x".repeat(500)))
        assertNotNull(AdvisorSafety.questionProblem("Estoy en -16.500412, -68.150321 y quiero subir"))
        assertNotNull(AdvisorSafety.questionProblem("escríbeme a persona@correo.com"))
        assertNotNull(AdvisorSafety.questionProblem("mi número es 7 123 4567 89"))
        assertNull(AdvisorSafety.questionProblem("Corrí 12,5 km en 70 minutos")) // decimales normales no son coordenadas
    }

    // ---- Servicio: IA, reglas y respaldos --------------------------------------------------------

    private val summaries = listOf(day("2026-11-29"), day("2026-11-30", 4000.0))

    @Test
    fun urgentQuestionNeverCallsRemote() = runBlocking {
        var calls = 0
        val reply = AdvisorService { _, _ -> calls++; "respuesta" }.reply("Tengo dolor de pecho", summaries)
        assertEquals(0, calls)
        assertTrue(reply.urgent)
        assertEquals(AdviceSource.RULES, reply.source)
        assertTrue(reply.text.contains("atención médica inmediata"))
        assertFalse(AdvisorSafety.isUnsafeAnswer(reply.text) && reply.text.contains("dosis"))
    }

    @Test
    fun validAiAnswerIsReturnedAsAi() = runBlocking {
        var received: List<DaySummary> = emptyList()
        val reply = AdvisorService { _, context -> received = context; "Aumenta la carga de forma gradual." }
            .reply("¿Cómo voy?", (1..10).map { day("2026-11-%02d".format(it)) })
        assertEquals(AdviceSource.AI, reply.source)
        assertFalse(reply.urgent)
        assertNull(reply.reason)
        assertEquals(7, received.size) // el servicio recorta el contexto aunque la app envíe más
    }

    @Test
    fun everyRemoteFailureProducesAnExplicitFallback() = runBlocking {
        for (reason in FallbackReason.entries) {
            val reply = AdvisorService { _, _ -> throw AdvisorRemoteException(reason) }.reply("¿Cómo voy?", summaries)
            assertEquals(AdviceSource.FALLBACK, reply.source)
            assertEquals(reason, reply.reason)
            assertTrue(reply.text.startsWith("Respuesta automática sin IA"))
            assertTrue(reply.text.contains(reason.label))
            assertFalse(reply.urgent)
        }
    }

    @Test
    fun unsafeOrEmptyAiOutputFallsBackAsInvalidResponse() = runBlocking {
        for (bad in listOf("", "   ", "Toma 400 mg de ibuprofeno", "Tienes mal de altura", "x".repeat(1501))) {
            val reply = AdvisorService { _, _ -> bad }.reply("¿Cómo voy?", summaries)
            assertEquals(AdviceSource.FALLBACK, reply.source)
            assertEquals(FallbackReason.INVALID_RESPONSE, reply.reason)
            assertFalse(reply.text.contains("ibuprofeno"))
        }
    }

    @Test
    fun invalidQuestionIsRejectedBeforeAnyNetworkCall() = runBlocking {
        var calls = 0
        val service = AdvisorService { _, _ -> calls++; "ok" }
        for (bad in listOf("", "x".repeat(501), "ubicación -16.500412, -68.150321")) {
            try {
                service.reply(bad, summaries)
                throw AssertionError("Debía rechazar: $bad")
            } catch (_: IllegalArgumentException) {
            }
        }
        assertEquals(0, calls)
    }

    @Test
    fun fallbackSummarisesLocalDataWithoutMedicalAdvice() {
        val reply = OfflineAdvisor.reply("¿Cómo voy?", summaries, FallbackReason.OFFLINE)
        assertTrue(reply.text.contains("km"))
        assertTrue(reply.text.contains("No puedo diagnosticar"))
        assertFalse(AdvisorSafety.isUnsafeAnswer(reply.text.replace("No puedo diagnosticar ni indicar medicamentos.", "")))
        val empty = OfflineAdvisor.reply("¿Cómo voy?", emptyList(), FallbackReason.LIMIT)
        assertTrue(empty.text.contains("No hay resúmenes"))
        assertTrue(OfflineAdvisor.reply("me desmayé", summaries, FallbackReason.LIMIT).urgent)
    }
}
