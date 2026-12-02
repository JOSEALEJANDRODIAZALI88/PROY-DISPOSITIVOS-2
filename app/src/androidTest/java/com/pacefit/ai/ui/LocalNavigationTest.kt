package com.pacefit.ai.ui

import android.Manifest
import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pacefit.ai.MainActivity
import com.pacefit.ai.PaceFitApplication
import com.pacefit.ai.data.RoutePointEntity
import com.pacefit.ai.domain.ActivityHint
import com.pacefit.ai.domain.DetectedSegment
import com.pacefit.ai.domain.TransportClass
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.runner.RunWith

/** Runner substitutes a test-only SQLite/root/session namespace; never touches production records. */
@RunWith(AndroidJUnit4::class)
class LocalNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val app get() = compose.activity.application as PaceFitApplication
    private var image: File? = null
    @Before fun cleanTestStorage() = runBlocking { app.initialization.join(); app.localRepository.eraseAll() }
    @After fun release() { image?.delete() }
    private fun openProfile() {
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasText("Perfil") and isEnabled(), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Perfil", useUnmergedTree = true).performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Perfil de salud").fetchSemanticsNodes().isNotEmpty() }
    }
    private fun openHealth() {
        openProfile()
        compose.onNodeWithText("Perfil de salud").performScrollTo().performClick()
        compose.waitUntil(20_000) { compose.onAllNodes(hasText("Peso (kg)") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
    }
    private fun back() { compose.onNodeWithContentDescription("Volver").performClick() }
    private fun dismissSavedNotice() {
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Cerrar").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Cerrar").performClick()
    }
    private fun choosePhoto() {
        image = File(app.cacheDir, "pacefit-ui-test/ui-${UUID.randomUUID()}.jpg").also { it.parentFile!!.mkdirs() }
        val bitmap = Bitmap.createBitmap(32, 16, Bitmap.Config.ARGB_8888)
        image!!.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }; bitmap.recycle()
        val uri = FileProvider.getUriForFile(app, "com.pacefit.ai.debug.files", image!!)
        val picker = ActivityResultContracts.PickVisualMedia()
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        val pickerAction = checkNotNull(picker.createIntent(app, request).action)
        Intents.init()
        try {
            intending(hasAction(pickerAction)).respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK,
                Intent().setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)))
            compose.onNodeWithText("Seleccionar foto de la galería").performScrollTo().performClick()
            intended(hasAction(pickerAction))
            compose.onNodeWithContentDescription("Vista previa de la foto seleccionada").assertExists()
        } finally { Intents.release() }
    }
    @Test fun settingsKeepPrivacyAndTransportButDoNotExposeTables() {
        compose.onNodeWithText("Tu resumen").assertExists()
        compose.onNodeWithText("Recoger residuos").assertDoesNotExist()
        compose.onNodeWithText("Iniciar actividad").assertDoesNotExist()
        openProfile()
        compose.onAllNodesWithText("Mi cuenta").assertCountEquals(1)
        compose.onNodeWithText("Privacidad y datos").assertDoesNotExist()
        compose.onNodeWithText("SQLite", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithText("Detección de transporte").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("SQLite", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Privacidad y datos").performScrollTo().performClick()
        compose.onNodeWithText("Borrar datos del teléfono").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Gestionar mi cuenta").assertDoesNotExist()
        compose.onNodeWithTag("sqlite-table").assertDoesNotExist()
    }
    @Test fun cityWizardPersistsPhotoAndManualCommaCoordinatesWithoutGpsCall() {
        compose.onNodeWithText("Ciudad", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Recoger residuos").performClick()
        compose.onNodeWithText("Configura tus registros en Ciudad").assertIsDisplayed()
        val hasLocation = listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            .any { app.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        val locationOption = compose.onNodeWithText("Activar ubicación en Android")
        if (hasLocation) locationOption.assertDoesNotExist() else locationOption.assertIsOff()
        compose.onNodeWithText("Autorizar sugerencias automáticas").assertDoesNotExist()
        compose.onNodeWithText("Guardar y empezar").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithText("Guardar y empezar").fetchSemanticsNodes().isEmpty() }
        choosePhoto()
        compose.onNodeWithText("Continuar").performScrollTo().performClick()
        compose.onNodeWithText("Medio").performScrollTo().performClick()
        compose.onNodeWithText("Continuar").performScrollTo().performClick()
        compose.onNodeWithText("Introducir coordenadas manualmente").performScrollTo().performClick()
        compose.onNodeWithText("Latitud (-90 a 90)").performScrollTo().performTextReplacement("-16,5")
        compose.onNodeWithText("Longitud (-180 a 180)").performScrollTo().performTextReplacement("-68,1")
        compose.onNodeWithText("Continuar").performScrollTo().performClick()
        compose.onNodeWithText("-16,5, -68,1").assertExists()
        compose.onNodeWithText("Guardar recogida").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(30_000) { compose.onAllNodesWithText("Cerrar").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Registro guardado en este teléfono.").assertExists()
        val entry = runBlocking { app.localRepository.plogging.first().single() }
        Assert.assertEquals(-16.5, entry.latitude, 0.0001)
        Assert.assertEquals("MEDIUM", entry.quantity)
        Assert.assertTrue(app.localRepository.photos.file(com.pacefit.ai.data.PhotoDirectory.PLOGGING, entry.photoName).exists())
        dismissSavedNotice()
        compose.onNodeWithText("Mis registros").performScrollTo().performClick()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText("Recogida · Medio").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Recogida · Medio").assertExists()
        back()
        compose.onNodeWithText("Reportar un problema").performScrollTo().performClick()
        compose.onNodeWithText("Configura tus registros en Ciudad").assertDoesNotExist()
    }
    @Test fun profileDraftSurvivesNavigationAndRecreation() {
        openHealth()
        compose.onNodeWithText("Peso (kg)").performTextReplacement("72,5")
        back()
        compose.onNodeWithText("Inicio", useUnmergedTree = true).performClick()
        openHealth()
        compose.onNodeWithText("Peso (kg)").assertTextContains("72,5")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Peso (kg)").assertTextContains("72,5")
    }
    @Test fun profileCreateEditAndConfirmedDeleteAreRealUiActions() {
        openHealth()
        compose.onNodeWithText("Peso (kg)").performTextReplacement("72,5")
        compose.onNodeWithText("Estatura (cm)").performTextReplacement("175")
        compose.onNodeWithText("Edad (años)").performTextReplacement("25")
        compose.onNodeWithText("Guardar perfil").performScrollTo().performClick()
        compose.waitUntil(20_000) { runBlocking { app.healthRepository.observe().first()?.weightKg == 72.5 } }
        dismissSavedNotice()
        compose.onNodeWithText("Peso (kg)").performScrollTo().performTextReplacement("73,5")
        compose.onNodeWithText("Peso (kg)").assertTextContains("73,5")
        compose.onNodeWithText("Guardar perfil").performScrollTo().performClick()
        compose.waitUntil(20_000) { runBlocking { app.healthRepository.observe().first()?.weightKg == 73.5 } }
        dismissSavedNotice()
        compose.onNodeWithText("Eliminar mi perfil").performScrollTo().performClick()
        compose.onNodeWithText("Cancelar").performClick()
        Assert.assertNotNull(runBlocking { app.healthRepository.observe().first() })
        compose.onNodeWithText("Eliminar mi perfil").performScrollTo().performClick()
        compose.onNodeWithText("Eliminar", useUnmergedTree = true).performClick()
        compose.waitUntil(20_000) { runBlocking { app.healthRepository.observe().first() == null } }
        compose.onNodeWithText("Peso (kg)").performScrollTo().assertTextContains("")
    }
    @Test fun accountReflectsActualServerConfiguration() {
        openProfile()
        compose.onNodeWithText("Mi cuenta").performScrollTo().performClick()
        if (com.pacefit.ai.BuildConfig.SUPABASE_URL.startsWith("https://") &&
            com.pacefit.ai.BuildConfig.SUPABASE_ANON_KEY.isNotBlank()) {
            compose.onNodeWithText("Servidor sin conectar").assertDoesNotExist()
            compose.onNodeWithText("Correo electrónico").performScrollTo().assertIsEnabled()
            compose.onNodeWithText("Contraseña").performScrollTo().assertIsEnabled()
        } else {
            compose.onNodeWithText("Servidor sin conectar").assertExists()
            compose.onNodeWithText("Correo electrónico").performScrollTo().assertIsNotEnabled()
        }
    }
    @Test fun emailConfirmationScreenRequiresCompleteCodeAndSurvivesRecreationWithoutCode() {
        openProfile()
        compose.onNodeWithText("Mi cuenta").performScrollTo().performClick()
        compose.onNodeWithText("Ya tengo un código de confirmación").performScrollTo().performClick()
        compose.onNodeWithText("Correo electrónico").performScrollTo().performTextReplacement("owned@example.test")
        compose.onNodeWithText("Confirmar mi correo").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Código de confirmación").performScrollTo().performTextReplacement("123")
        compose.onNodeWithText("Confirmar mi correo").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Código de confirmación").performScrollTo().performTextReplacement("123456")
        if (com.pacefit.ai.BuildConfig.SUPABASE_URL.startsWith("https://") &&
            com.pacefit.ai.BuildConfig.SUPABASE_ANON_KEY.isNotBlank()) {
            compose.onNodeWithText("Confirmar mi correo").performScrollTo().assertIsEnabled()
            compose.onNodeWithText("Código de confirmación").performScrollTo().performTextReplacement("12345678")
            compose.onNodeWithText("Confirmar mi correo").performScrollTo().assertIsEnabled()
        }
        // Deliberately never submit fake codes or send mail. These are UI-only synthetic inputs.
        compose.activityRule.scenario.recreate()
        Assert.assertEquals("", compose.onNodeWithText("Código de confirmación").performScrollTo()
            .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text)
        compose.onNodeWithText("Confirmar mi correo").performScrollTo().assertIsNotEnabled()
    }
    @Test fun cityKeepsLocalActionsAndCommunityOwnsPublicationAccess() {
        compose.onNodeWithText("Ciudad", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Mi ubicación").assertIsDisplayed()
        compose.onNodeWithText("Recoger residuos").assertIsDisplayed()
        compose.onNodeWithText("Lista").assertDoesNotExist()
        compose.onNodeWithText("Iniciar sesión").assertDoesNotExist()
        compose.onNodeWithText("Inicia sesión para ver las publicaciones.").assertDoesNotExist()
        compose.onNodeWithText("Comunidad", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Recoger residuos").assertDoesNotExist()
        compose.onNodeWithText("Mis registros").assertDoesNotExist()
        compose.onNodeWithTag("map-panel").assertDoesNotExist()
        compose.onNodeWithText("Sesión iniciada").assertDoesNotExist()
        if (com.pacefit.ai.BuildConfig.SUPABASE_URL.startsWith("https://") &&
            com.pacefit.ai.BuildConfig.SUPABASE_ANON_KEY.isNotBlank()) {
            compose.onAllNodesWithText("Inicia sesión para ver las publicaciones.").assertCountEquals(1)
            compose.onNodeWithText("Iniciar sesión").performScrollTo().performClick()
            compose.onNodeWithText("Correo electrónico").assertExists()
            back()
            compose.onNodeWithText("Iniciar sesión").assertIsDisplayed()
        } else {
            compose.onNodeWithText("Las publicaciones de la comunidad no están disponibles en esta instalación.").assertIsDisplayed()
        }
        Assert.assertNull(runBlocking { app.activityRepository.unfinished() })
    }
    @Test fun activitiesHistoryIsSeparateFromLiveControls() {
        compose.onNodeWithText("Actividad", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Mi ubicación").assertIsDisplayed()
        compose.onNodeWithText("Iniciar actividad").assertIsDisplayed()
        compose.onNodeWithText("Mis actividades", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("Aún no has registrado actividades.", substring = true).assertExists()
        Assert.assertNull(runBlocking { app.activityRepository.unfinished() })
    }

    @Test fun historyShowsOnlyWalkingMeters() {
        runBlocking {
            val session = app.activityRepository.start()
            val start = session.startedAt
            app.activityRepository.segment(session.id, DetectedSegment(
                start, start + 5_000, 3.5, 2.52, 5, ActivityHint.UNKNOWN, TransportClass.ACTIVE))
            app.activityRepository.segment(session.id, DetectedSegment(
                start + 5_000, start + 10_000, 50.0, 36.0, 0, ActivityHint.UNKNOWN, TransportClass.VEHICLE))
            app.activityRepository.change(session.id, "FINISHED")
        }
        compose.onNodeWithText("Actividad", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Mis actividades").performScrollTo().performClick()
        compose.onNodeWithText("3,5 m a pie").assertExists()
    }

    @Test fun recordingDistanceUpdatesBeforeAnyTransportSegmentCloses() {
        val session = runBlocking { app.activityRepository.start() }
        compose.onNodeWithText("Actividad", useUnmergedTree = true).performClick()
        fun addFix(seconds: Long, longitude: Double) = runBlocking {
            app.activityRepository.point(RoutePointEntity(
                sessionId = session.id, timeMillis = session.startedAt + seconds * 1_000,
                latitude = 0.0, longitude = longitude, accuracy = 5.0, speedKmh = 16.0,
                altitudeMeters = null, pressureHpa = null), 0)
        }
        fun waitForDistance(text: String) {
            compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        }
        addFix(0, 0.0)
        addFix(10, 0.001)
        waitForDistance("111,3 m")
        addFix(20, 0.002)
        waitForDistance("222,6 m")
        addFix(40, 0.02)
        addFix(50, 0.021)
        waitForDistance("334,0 m")
        compose.onNodeWithText("0,0 m a pie").assertExists()
    }

    @Test fun enlargedMapKeepsPrimaryActionsReachableWithoutRecording() {
        compose.onNodeWithText("Actividad", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("map-panel").assertHeightIsEqualTo(320.dp)
        compose.onNodeWithText("Mi ubicación").assertIsDisplayed()
        compose.onNodeWithText("Iniciar actividad").assertIsDisplayed()
        compose.onNodeWithText("Ampliar mapa").performClick()
        compose.onNodeWithText("Mapa de actividad").assertIsDisplayed()
        compose.onNodeWithContentDescription("Acercar").performClick()
        compose.onNodeWithContentDescription("Alejar").performClick()
        compose.onNodeWithContentDescription("Cerrar mapa ampliado").performClick()
        compose.onNodeWithText("Iniciar actividad").assertIsDisplayed()
        compose.onNodeWithText("Mis actividades", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ciudad", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("map-panel").assertHeightIsEqualTo(320.dp)
        compose.onNodeWithText("Mi ubicación").assertIsDisplayed()
        compose.onNodeWithText("Recoger residuos").assertIsDisplayed()
        compose.onNodeWithText("Ampliar mapa").performClick()
        compose.onNodeWithText("Mapa de la ciudad").assertIsDisplayed()
        compose.onNodeWithContentDescription("Cerrar mapa ampliado").performClick()
        compose.onNodeWithText("Reportar un problema").performScrollTo().assertIsDisplayed()
        Assert.assertNull(runBlocking { app.activityRepository.unfinished() })
    }
    @Test fun largeTextAllowsTheWholeMapAndActionsToBeReachedWithoutRecording() {
        compose.runOnUiThread {
            val models = ViewModelProvider(compose.activity)
            val profile = models[ProfileViewModel::class.java]
            val local = models[LocalViewModel::class.java]
            val activity = models[ActivityViewModel::class.java]
            val cloud = models[CloudViewModel::class.java]
            val location = models[MapLocationViewModel::class.java]
            val zones = models[ZoneViewModel::class.java]
            val social = models[SocialViewModel::class.java]
            val heart = models[HeartRateViewModel::class.java]
            val report = models[ReportViewModel::class.java]
            val route = models[RouteViewModel::class.java]
            compose.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                    PaceFitRoot(profile, local, activity, cloud, location, zones, social, heart, report, route)
                }
            }
        }
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasText("Actividad") and isEnabled(), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Actividad", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("map-panel").performScrollTo().assertHeightIsEqualTo(360.dp)
        // The locate control lives inside the map; the map is what gets scrolled here.
        compose.onNodeWithText("Mi ubicación").assertExists()
        compose.onNodeWithText("Iniciar actividad").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ciudad", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("map-panel").performScrollTo().assertHeightIsEqualTo(360.dp)
        compose.onNodeWithText("Mi ubicación").assertExists()
        compose.onNodeWithText("Recoger residuos").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Reportar un problema").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Comunidad", useUnmergedTree = true).assertIsDisplayed().performClick()
        compose.onNodeWithText("Mis registros").assertDoesNotExist()
        Assert.assertNull(runBlocking { app.activityRepository.unfinished() })
    }
}
