package com.pacefit.ai.modules

import com.pacefit.ai.domain.HealthProfile
import com.pacefit.ai.domain.ProfileSex
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Integrante3EnginesTest {

    private val sampleProfile = HealthProfile(
        70.0,
        172.0,
        25,
        ProfileSex.UNSPECIFIED,
        1_700_000_000_000L,
    )

    // ========================================================================
    // PF-002 · Catálogo de parámetros y fuentes
    // ========================================================================

    @Test
    fun catalogDefaultsContainAllCoreParametersWithSourcesAndStatuses() {
        val defaults = ParameterCatalogDefaults.buildDefaults(1_700_000_000_000L)

        assertEquals(11, defaults.size)
        assertTrue(defaults.all { it.label.isNotBlank() && it.unit.isNotBlank() && it.source.isNotBlank() && it.status.isNotBlank() })
        assertEquals(35.0, defaults.first { it.key == "water_base" }.value, 0.001)
        assertEquals(8.0, defaults.first { it.key == "uv_high" }.value, 0.001)
        assertEquals(60.0, defaults.first { it.key == "social_visible_sec" }.value, 0.001)
        assertEquals(ParameterCategory.HYDRATION, ParameterCatalogDefaults.categoryFor("water_base"))
        assertEquals(ParameterCategory.UV, ParameterCatalogDefaults.categoryFor("uv_high"))
        assertEquals(ParameterCategory.CALORIES, ParameterCatalogDefaults.categoryFor("calories_f_alt"))
        assertEquals(ParameterCategory.SOCIAL, ParameterCatalogDefaults.categoryFor("social_radius_m"))
    }

    // ========================================================================
    // PF-005 · Altitud, hidratación, UV y resumen diario
    // ========================================================================

    @Test
    fun uvAndHydrationIncreaseAtMiddayAndAtHigherAltitudeInElAlto() {
        val defaults = ParameterCatalogDefaults.buildDefaults(1L)

        val morningLaPaz = DailyHealthEngine.calculate(
            profile = sampleProfile,
            parameters = defaults,
            altitudeMeters = 3600,
            activityMinutes = 30,
            uvHourDecimal = 8.0,
            uvOverrideValue = null,
        )
        val middayLaPaz = DailyHealthEngine.calculate(
            profile = sampleProfile,
            parameters = defaults,
            altitudeMeters = 3600,
            activityMinutes = 30,
            uvHourDecimal = 12.5,
            uvOverrideValue = null,
        )
        val midMorningLaPaz = DailyHealthEngine.calculate(
            profile = sampleProfile,
            parameters = defaults,
            altitudeMeters = 3600,
            activityMinutes = 30,
            uvHourDecimal = 10.0,
            uvOverrideValue = null,
        )
        val midMorningElAlto = DailyHealthEngine.calculate(
            profile = sampleProfile,
            parameters = defaults,
            altitudeMeters = 4050,
            activityMinutes = 30,
            uvHourDecimal = 10.0,
            uvOverrideValue = null,
        )

        // Caso de prueba 4: UV y agua suben a mediodía
        assertTrue(middayLaPaz.uvIndex > morningLaPaz.uvIndex)
        assertTrue(middayLaPaz.totalTargetMl > morningLaPaz.totalTargetMl)

        // Efecto altura: El Alto (~4050 m) requiere más agua por altitud y tiene mayor UV que La Paz (~3600 m)
        assertTrue(midMorningElAlto.altitudeExtraMl > midMorningLaPaz.altitudeExtraMl)
        assertTrue(midMorningElAlto.uvIndex > midMorningLaPaz.uvIndex)
        assertTrue(midMorningElAlto.totalTargetMl > midMorningLaPaz.totalTargetMl)
    }

    @Test
    fun editingWaterParameterRecalculatesTargetWithoutCodeChanges() {
        val defaults = ParameterCatalogDefaults.buildDefaults(1L)
        val edited = defaults.map {
            if (it.key == "water_base") it.copy(value = 45.0) else it
        }

        val before = DailyHealthEngine.calculate(
            profile = sampleProfile,
            parameters = defaults,
            altitudeMeters = 3600,
            activityMinutes = 0,
            uvHourDecimal = 22.0,
            uvOverrideValue = 0.0,
        )
        val after = DailyHealthEngine.calculate(
            profile = sampleProfile,
            parameters = edited,
            altitudeMeters = 3600,
            activityMinutes = 0,
            uvHourDecimal = 22.0,
            uvOverrideValue = 0.0,
        )

        // Caso de prueba 20: 70 kg * (+10 ml/kg) = +700 ml exactos
        assertEquals(700, after.baseWaterMl - before.baseWaterMl)
        assertEquals(700, after.totalTargetMl - before.totalTargetMl)
    }

    @Test
    fun electrolytesAreRecommendedWhenActivityReachesSixtyMinutes() {
        val defaults = ParameterCatalogDefaults.buildDefaults(1L)

        val shortWalk = DailyHealthEngine.calculate(
            profile = sampleProfile,
            parameters = defaults,
            altitudeMeters = 3600,
            activityMinutes = 30,
            uvHourDecimal = 10.0,
            uvOverrideValue = 5.0,
        )
        val longSession = DailyHealthEngine.calculate(
            profile = sampleProfile,
            parameters = defaults,
            altitudeMeters = 3600,
            activityMinutes = 65,
            uvHourDecimal = 10.0,
            uvOverrideValue = 5.0,
        )

        assertFalse(shortWalk.electrolytesRecommended)
        assertTrue(longSession.electrolytesRecommended)
    }

    @Test
    fun uvEstimatorReturnsZeroAtNightAndClassifiesRiskCorrectly() {
        val nightUv = LaPazUvEstimator.estimateForHour(hourDecimal = 23.0, dayOfYear = 334, altitudeMeters = 3600.0)
        assertEquals(0.0, nightUv, 0.001)
        assertEquals(UvRiskLevel.NIGHT, LaPazUvEstimator.classify(nightUv))
        assertEquals(UvRiskLevel.VERY_HIGH, LaPazUvEstimator.classify(9.0))
        assertEquals(UvRiskLevel.EXTREME, LaPazUvEstimator.classify(12.5))
    }

    // ========================================================================
    // PF-018 · Ruta de menor esfuerzo (Tobler, Minetti, Dijkstra y puntos propios)
    // ========================================================================

    @Test
    fun minettiAndToblerRespectSlopePhysicsAndClampOutOfRangeSlopes() {
        // Caso de prueba 1: subir cuesta más energía que caminar en plano
        val flatCost = LaPazStreetGraphProvider.minettiWalkingCost(0.0)
        val uphillCost = LaPazStreetGraphProvider.minettiWalkingCost(0.15)
        assertTrue(uphillCost > flatCost)

        // RN3: fuera de [-0.45, 0.45] la pendiente se recorta
        assertEquals(
            LaPazStreetGraphProvider.minettiWalkingCost(0.45),
            LaPazStreetGraphProvider.minettiWalkingCost(0.90),
            0.0001,
        )
        assertEquals(
            LaPazStreetGraphProvider.minettiWalkingCost(-0.45),
            LaPazStreetGraphProvider.minettiWalkingCost(-0.90),
            0.0001,
        )

        // Tobler alcanza 6 km/h en pendiente -0.05 y disminuye en subida
        assertEquals(6.0, LaPazStreetGraphProvider.toblerSpeedKmh(-0.05), 0.001)
        assertTrue(LaPazStreetGraphProvider.toblerSpeedKmh(0.15) < LaPazStreetGraphProvider.toblerSpeedKmh(0.0))
    }

    @Test
    fun routeComparisonSeparatesShortestFromGentlestRouteInLaPaz() {
        val provider = LaPazStreetGraphProvider()
        val comparison = provider.comparePlaces(
            originId = "el_prado",
            destinationId = "plaza_murillo",
            weightKg = 70.0,
        )

        // Caso de prueba 29: compara ruta corta y ruta suave con metros, desnivel, tiempo y kcal
        assertNotNull(comparison)
        requireNotNull(comparison)
        assertFalse(comparison.sameRoute)
        assertTrue(comparison.shortest.distanceMeters < comparison.gentlest.distanceMeters)
        assertTrue(comparison.gentlest.elevationGainMeters < comparison.shortest.elevationGainMeters)
        assertTrue(comparison.gentlest.estimatedKcal < comparison.shortest.estimatedKcal)
        assertTrue(comparison.gentlest.estimatedMinutes > 0)
        assertTrue(comparison.gentlest.coordinates.size >= 2)
    }

    @Test
    fun routeComparisonUsesExactSavedPlaceCoordinatesAsOriginAndDestination() {
        val provider = LaPazStreetGraphProvider()
        val myHome = LaPazPlace(
            id = "saved_home",
            name = "Mi casa",
            zone = "Lugar guardado",
            latitude = -16.5080,
            longitude = -68.1110,
            elevationMeters = 3701,
        )
        val auntHouse = LaPazPlace(
            id = "saved_tia",
            name = "Casa tía",
            zone = "Lugar guardado",
            latitude = -16.4985,
            longitude = -68.1215,
            elevationMeters = 3650,
        )

        val toMurillo = provider.comparePlaces(
            originId = "saved_home",
            destinationId = "plaza_murillo",
            weightKg = 60.0,
            extraPlaces = listOf(myHome, auntHouse),
        )
        assertNotNull(toMurillo)
        requireNotNull(toMurillo)
        assertEquals("saved_home", toMurillo.origin.id)
        assertEquals(-16.5080, toMurillo.gentlest.coordinates.first().first, 0.00001)
        assertEquals(-68.1110, toMurillo.gentlest.coordinates.first().second, 0.00001)

        val betweenSaved = provider.comparePlaces(
            originId = "saved_home",
            destinationId = "saved_tia",
            weightKg = 60.0,
            extraPlaces = listOf(myHome, auntHouse),
        )
        assertNotNull(betweenSaved)
        requireNotNull(betweenSaved)
        assertEquals("saved_home", betweenSaved.origin.id)
        assertEquals("saved_tia", betweenSaved.destination.id)

        // Si dos puntos están a menos de 40 m no se genera una comparación inválida
        val duplicateSpot = myHome.copy(id = LaPazStreetGraphProvider.GPS_NODE_ID, name = "Mi ubicación actual")
        val tooClose = provider.comparePlaces(
            originId = "saved_home",
            destinationId = LaPazStreetGraphProvider.GPS_NODE_ID,
            weightKg = 60.0,
            extraPlaces = listOf(myHome, duplicateSpot),
        )
        assertNull(tooClose)
    }

    @Test
    fun recommendedRoutesIncludeParqueUrbanoAndGenerateHomeCircuits() {
        val parqueUrbano = LaPazRecommendedRoutes.featured.firstOrNull { it.id == "rec_parque_urbano" }
        assertNotNull(parqueUrbano)
        requireNotNull(parqueUrbano)

        val stats = LaPazRecommendedRoutes.estimateStats(parqueUrbano, 70.0, ActivityGoal.JOG)
        assertTrue(stats.minutes >= 5)
        assertTrue(stats.kcal >= 25)
        assertTrue(stats.waterExtraMl >= 150)

        val homeCircuits = LaPazRecommendedRoutes.buildLocalCircuitsAround("Mi casa", -16.5080, -68.1110, 3701)
        assertEquals(3, homeCircuits.size)
        assertTrue(homeCircuits.all { it.isFromHome && it.waypoints.size >= 4 })
    }

    // ========================================================================
    // PF-013 · Comunidad (visibilidad opt-in, solicitudes, chat, moderación y bloqueo)
    // ========================================================================

    @Test
    fun socialVisibilityExpiresAutomaticallyAfterConfiguredSeconds() {
        val repo = LocalPreviewSocialRepository()
        assertFalse(repo.state.value.visibleWhileRunning)

        repo.setVisible(true, 10)
        assertTrue(repo.state.value.visibleWhileRunning)
        assertEquals(10, repo.state.value.visibilitySecondsRemaining)

        repeat(10) { repo.tickVisibility() }
        assertFalse(repo.state.value.visibleWhileRunning)
        assertEquals(0, repo.state.value.visibilitySecondsRemaining)
    }

    @Test
    fun socialAcceptCreatesMatchAndIgnoreExcludesUserSilently() = runTest {
        // Caso aceptar -> crea match
        val repoAccept = LocalPreviewSocialRepository()
        repoAccept.respondToRequest("req_valeria", accept = true)
        assertTrue(repoAccept.state.value.incomingRequests.isEmpty())
        assertTrue(repoAccept.state.value.conversations.any { it.peerUserId == "u_valeria" })

        // Caso ignorar -> no crea match y excluye de cercanos (RN10 y R18)
        val repoIgnore = LocalPreviewSocialRepository()
        repoIgnore.respondToRequest("req_valeria", accept = false)
        assertTrue(repoIgnore.state.value.incomingRequests.isEmpty())
        assertTrue("u_valeria" in repoIgnore.state.value.ignoredUserIds)
        assertTrue(repoIgnore.state.value.conversations.none { it.peerUserId == "u_valeria" })
        assertTrue(repoIgnore.findNearbyRunners("cell").none { it.userId == "u_valeria" })
    }

    @Test
    fun socialChatModerationAndBlockWorkAsSpecified() = runTest {
        val repo = LocalPreviewSocialRepository()

        // Caso de prueba 14: mensajes normales pasan, insultos se bloquean
        assertFalse(repo.isMessageBlockedByModeration("¿Trotamos en el Parque Urbano?"))
        assertTrue(repo.isMessageBlockedByModeration("Eres un idiota"))

        // Enviar mensaje válido lo agrega a la conversación
        val initialSize = repo.state.value.conversations.first { it.conversationId == "match_sofia" }.messages.size
        repo.sendMessage("match_sofia", "¡Nos vemos a las 7!")
        val updatedSize = repo.state.value.conversations.first { it.conversationId == "match_sofia" }.messages.size
        assertEquals(initialSize + 1, updatedSize)

        // Caso de prueba 9: bloquear elimina match, mensajes y visibilidad
        repo.blockUser("u_sofia")
        assertTrue("u_sofia" in repo.state.value.blockedUserIds)
        assertTrue(repo.state.value.conversations.none { it.peerUserId == "u_sofia" })
    }
}