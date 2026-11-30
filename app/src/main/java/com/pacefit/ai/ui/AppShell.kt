package com.pacefit.ai.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.pacefit.ai.data.ActivitySessionEntity
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import com.pacefit.ai.ui.theme.PaceColors
import com.pacefit.ai.ui.theme.PaceFitTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class MainTab(val route: String, val label: String, val icon: ImageVector)
private val tabs = listOf(MainTab("home", "Inicio", Icons.Default.Home),
    MainTab("activity", "Actividad", Icons.AutoMirrored.Filled.DirectionsRun),
    MainTab("social", "Social", Icons.Default.Groups), MainTab("city", "Ciudad", Icons.Default.LocationCity),
    MainTab("profile", "Perfil", Icons.Default.Person))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaceFitRoot(profile: ProfileViewModel, local: LocalViewModel, activity: ActivityViewModel, cloud: CloudViewModel,
    location: MapLocationViewModel, zones: ZoneViewModel, social: SocialViewModel) {
    val health by profile.state.collectAsStateWithLifecycle()
    val storage by local.state.collectAsStateWithLifecycle()
    val remote by cloud.state.collectAsStateWithLifecycle()
    val account by cloud.session.collectAsStateWithLifecycle()
    val sessions by activity.sessions.collectAsStateWithLifecycle()
    val recording by activity.recording.collectAsStateWithLifecycle()
    val ready = remote.loaded && (storage.loaded || storage.storageError)
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "home"
    val main = tabs.any { it.route == route }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var pendingAction by rememberSaveable { mutableStateOf("START") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (remote.critical || storage.busy || health.saving) {
            local.showMessage("Espera a que termine la operación actual antes de iniciar el GPS.")
        } else if (pendingAction == "MAP") {
            location.refresh()
        } else if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            if (pendingAction == "CITY") local.captureLocation() else activity.command(pendingAction)
        } else local.showMessage("El GPS requiere ubicación precisa. Puedes seguir usando el perfil y las coordenadas manuales.")
    }
    val requestGps: (String) -> Unit = { action ->
        if (remote.critical || storage.busy || health.saving) {
            local.showMessage("Espera a que termine la operación actual antes de iniciar el GPS.")
        } else {
            pendingAction = action
            val permissions = buildList {
                add(Manifest.permission.ACCESS_FINE_LOCATION); add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (action !in listOf("CITY", "MAP") && Build.VERSION.SDK_INT >= 29) add(Manifest.permission.ACTIVITY_RECOGNITION)
                if (action !in listOf("CITY", "MAP") && Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (action == "MAP" && (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)) {
                location.refresh()
            } else if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED &&
                permissions.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
                if (action == "CITY") local.captureLocation() else activity.command(action)
            } else permission.launch(permissions.toTypedArray())
        }
    }
    LaunchedEffect(health.message) { health.message?.let { snackbar.showSnackbar(it, actionLabel = "Cerrar"); profile.dismissMessage() } }
    LaunchedEffect(storage.message) { storage.message?.let { snackbar.showSnackbar(it, actionLabel = "Cerrar"); local.dismissMessage() } }
    LaunchedEffect(remote.message) { remote.message?.let { snackbar.showSnackbar(it, actionLabel = "Cerrar"); cloud.dismiss() } }
    LaunchedEffect(recording.error) { recording.error?.let { snackbar.showSnackbar(it) } }
    fun newCity(plogging: Boolean) {
        local.openDraft(plogging); cloud.resetSuggestion()
        nav.navigate(if (plogging) "city/new/plogging" else "city/new/report")
    }
    PaceFitTheme {
        // In particular, an account deletion must not overlap new activity/profile/city actions.
        if (remote.critical) Dialog(onDismissRequest = {}) {
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Procesando tu solicitud…", style = MaterialTheme.typography.titleMedium)
                    Text("Espera antes de realizar otra operación.")
                }
            }
        }
        Scaffold(
            topBar = {
                TopAppBar(title = { Text(if (main) tabs.first { it.route == route }.label else when {
                    route == "health" -> "Perfil de salud"
                    route == "account" -> "Tu cuenta"
                    route == "data" -> "Datos SQLite"
                    route == "settings" -> "Ajustes"
                    route == "privacy" -> "Privacidad y datos"
                    route == "advanced" -> "Avanzado"
                    route == "erase" -> "Borrar datos del teléfono"
                    route == "zones" -> "Zonas"
                    route == "activity/history" -> "Mis actividades"
                    route == "city/local" -> "Mis registros"
                    route.startsWith("city/new") -> "Nuevo registro"
                    route.startsWith("city/shared") -> "Publicación"
                    else -> "Detalle de actividad"
                }, fontWeight = FontWeight.Bold, color = PaceColors.OnBackground) },
                    navigationIcon = { if (!main) IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                    actions = { if (route == "profile") IconButton({ nav.navigate("settings") }, enabled = ready) { Icon(Icons.Default.Settings, "Ajustes", tint = PaceColors.Apricot) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = PaceColors.Background))
            },
            bottomBar = {
                if (main) NavigationBar(containerColor = PaceColors.Surface, tonalElevation = 0.dp) {
                    tabs.forEach { tab ->
                        NavigationBarItem(route == tab.route, {
                            nav.navigate(tab.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true; restoreState = true
                            }
                        }, icon = { Icon(tab.icon, null) },
                            label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            enabled = ready,
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = PaceColors.Apricot,
                                selectedTextColor = PaceColors.Apricot, indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                unselectedIconColor = PaceColors.Muted, unselectedTextColor = PaceColors.Muted))
                    }
                }
            }, snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            if (!ready) {
                Column(Modifier.padding(padding).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Preparando tu espacio privado…")
                }
                return@Scaffold
            }
            NavHost(nav, "home", Modifier.padding(padding)) {
                composable("home") {
                    Dashboard(health, storage, sessions, { nav.navigate("health") }, { nav.navigate("activity") },
                        { newCity(true) }, { newCity(false) }, { id -> nav.navigate("activity/$id") },
                        { nav.navigate("zones") })
                }
                composable("activity") { ActivityScreen(activity, local, location, requestGps,
                    { nav.navigate("activity/$it") }, { nav.navigate("activity/history") }) }
                composable("activity/history") { ActivityHistory(activity) { nav.navigate("activity/$it") } }
                composable("activity/{id}") { entry -> ActivityDetail(entry.arguments?.getString("id").orEmpty(), activity) }
                composable("zones") { ZonesScreen(zones, location, { requestGps("MAP") }, { nav.navigate("account") }) }
                composable("social") { SocialScreen(social, location, { requestGps("MAP") }, { nav.navigate("account") }) }
                composable("city") { CityHub(local, cloud, { newCity(it) }, { nav.navigate("city/local") },
                    { nav.navigate("account") }, { nav.navigate("city/shared/$it") }, location, { requestGps("MAP") }) }
                composable("city/new/plogging") { CityWizard(true, local, cloud, location, { requestGps("MAP") }) { nav.popBackStack() } }
                composable("city/new/report") { CityWizard(false, local, cloud, location, { requestGps("MAP") }) { nav.popBackStack() } }
                composable("city/local") { CityHistory(local, cloud) }
                composable("city/shared/{id}") { entry -> SharedEntryDetail(entry.arguments?.getString("id").orEmpty(), cloud) { nav.popBackStack() } }
                composable("profile") {
                    ProfileOverview(health, account?.email, { nav.navigate("health") },
                        { nav.navigate("account") }, { nav.navigate("settings") }, { nav.navigate("privacy") })
                }
                composable("health") { ProfileEditor(health, profile, PaddingValues(), storage.busy || remote.critical || storage.storageError) }
                composable("account") { AccountScreen(cloud, sessions.any { it.endedAt == null }, storage.busy || health.saving) {
                    profile.resetAfterLocalErase(); local.clearDrafts()
                } }
                composable("settings") {
                    SettingsScreen({ nav.navigate("privacy") }, { nav.navigate("advanced") })
                }
                composable("privacy") { PrivacyScreen({ nav.navigate("health") }, { nav.navigate("erase") }, { nav.navigate("account") }) }
                composable("advanced") { AdvancedSettings(local, { nav.navigate("data") }, sessions.any { it.endedAt == null }) }
                composable("erase") { LocalEraseScreen(storage, local, health.saving || remote.busy || sessions.any { it.endedAt == null },
                    profile::resetAfterLocalErase) }
                composable("data") {
                    DataScreen(storage, local, PaddingValues(), health.saving || remote.busy || sessions.any { it.endedAt == null },
                        profile::resetAfterLocalErase)
                }
            }
        }
    }
}

@Composable
private fun Dashboard(health: ProfileUiState, local: LocalUiState, sessions: List<ActivitySessionEntity>,
    profile: () -> Unit, activity: () -> Unit, plogging: () -> Unit, report: () -> Unit, detail: (String) -> Unit,
    zones: () -> Unit) {
    val pending = sessions.any { it.endedAt == null }
    Page("¿Qué quieres hacer hoy?", "Tu resumen real y las acciones principales.") {
        SurfaceCard {
            Text(if (pending) "Tienes una actividad sin finalizar" else "Caminar o correr",
                style = MaterialTheme.typography.titleLarge)
            Text(if (pending) "Termínala o consúltala antes de empezar otra."
                else "Muévete y guarda el recorrido en tu teléfono. El mapa muestra tu posición real.",
                style = MaterialTheme.typography.bodyMedium, color = PaceColors.Muted)
            Button(activity, Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.DirectionsRun, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (pending) "Ver actividad en curso" else "Iniciar actividad")
            }
        }
        SectionTitle("Tu resumen", { TextButton(activity) { Text("Ver historial") } })
        MetricGrid(listOf("${sessions.size}" to "Recorridos guardados",
            "${local.plogging.size + local.reports.size}" to "Registros de ciudad"))
        sessions.firstOrNull()?.let { session -> SessionCard(session) { detail(session.id) } }
        SectionTitle("Cuida tu ciudad")
        MenuCard(Icons.Default.Eco, "Recoger residuos", "Guarda una foto y marca el lugar", plogging)
        MenuCard(Icons.Default.ReportProblem, "Reportar un problema", "Avisa de basura, baches o iluminación", report)
        SectionTitle("Compite esta semana")
        MenuCard(Icons.Default.EmojiEvents, "Zonas y ranking", "Acumula metros por celda caminando o corriendo", zones)
        if (health.profile == null) {
            SectionTitle("Tus datos de salud")
            MenuCard(Icons.Default.FavoriteBorder, "Completa tus medidas", "Son privadas y solo se guardan en este teléfono", profile)
        }
    }
}

fun formatDate(time: Long): String = DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm", Locale.forLanguageTag("es"))
    .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(time))
fun decimal(value: Double): String = String.format(Locale.forLanguageTag("es"), "%.1f", value)
