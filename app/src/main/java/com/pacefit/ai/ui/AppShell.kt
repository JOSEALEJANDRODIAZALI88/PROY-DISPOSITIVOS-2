package com.pacefit.ai.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.pacefit.ai.R
import com.pacefit.ai.data.ActivitySessionEntity
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import com.pacefit.ai.ui.theme.PaceColors
import com.pacefit.ai.ui.theme.PaceFitTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class MainTab(val route: String, val label: String, val icon: ImageVector)
private val tabs = listOf(MainTab("home", "Inicio", Icons.Outlined.Home),
    MainTab("activity", "Actividad", Icons.AutoMirrored.Outlined.DirectionsRun),
    MainTab("social", "Social", Icons.Outlined.Groups),
    MainTab("city", "Ciudad", Icons.Outlined.LocationCity),
    MainTab("community", "Comunidad", Icons.Outlined.Public),
    MainTab("profile", "Perfil", Icons.Outlined.Person))

@Composable
private fun PaceFloatingNavigation(route: String, enabled: Boolean, navigate: (String) -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center) {
        Row(Modifier.widthIn(max = 460.dp).fillMaxWidth().clip(CircleShape)
            .background(PaceColors.SurfaceVariant).selectableGroup().padding(horizontal = 6.dp, vertical = 4.dp)) {
            tabs.forEach { tab ->
                val selected = route == tab.route
                val indicator by animateColorAsState(
                    if (selected) PaceColors.LightSurface else Color.Transparent, tween(160), label = "Tab")
                val iconColor by animateColorAsState(
                    if (selected) PaceColors.Background else PaceColors.OnBackground, tween(160), label = "Tab icon")
                Column(Modifier.weight(1f).heightIn(min = 56.dp).clip(CircleShape)
                    .selectable(selected, enabled = enabled, role = Role.Tab, onClick = { navigate(tab.route) })
                    .padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(32.dp).background(indicator, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(tab.icon, null, Modifier.size(20.dp), tint = iconColor)
                    }
                    Text(tab.label, color = if (selected) PaceColors.OnBackground else PaceColors.Muted,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaceFitRoot(profile: ProfileViewModel, local: LocalViewModel, activity: ActivityViewModel, cloud: CloudViewModel,
    location: MapLocationViewModel, zones: ZoneViewModel, social: SocialViewModel, heart: HeartRateViewModel,
    report: ReportViewModel, routeModel: RouteViewModel) {
    val health by profile.state.collectAsStateWithLifecycle()
    val storage by local.state.collectAsStateWithLifecycle()
    val remote by cloud.state.collectAsStateWithLifecycle()
    val account by cloud.session.collectAsStateWithLifecycle()
    val sessions by activity.sessions.collectAsStateWithLifecycle()
    val recording by activity.recording.collectAsStateWithLifecycle()
    val ready = remote.loaded && (storage.loaded || storage.storageError)
    // Saved navigation from older builds may refer to the removed storage and advanced screens.
    val nav = key("navigation-without-storage-viewer") { rememberNavController() }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "home"
    val main = tabs.any { it.route == route }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var pendingAction by rememberSaveable { mutableStateOf("START") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (remote.critical || local.state.value.busy || health.saving) {
            local.showMessage("Espera a que termine la operación actual antes de iniciar el GPS.")
        } else if (pendingAction == "MAP") {
            location.refresh()
        } else if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            if (pendingAction == "CITY") local.captureLocation() else activity.command(pendingAction)
        } else local.showMessage("El GPS requiere ubicación precisa. Puedes seguir usando el perfil y las coordenadas manuales.")
    }
    val requestGps: (String) -> Unit = { action ->
        if (remote.critical || local.state.value.busy || health.saving) {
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
    LaunchedEffect(remote.message) {
        remote.message?.let {
            snackbar.showSnackbar(it, actionLabel = "Cerrar", duration = SnackbarDuration.Short)
            cloud.dismiss()
        }
    }
    LaunchedEffect(recording.error) { recording.error?.let { snackbar.showSnackbar(it) } }
    fun newCity(plogging: Boolean) {
        local.openDraft(plogging)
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
            modifier = Modifier.paceBackground(),
            containerColor = Color.Transparent,
            contentColor = PaceColors.OnBackground,
            topBar = {
                TopAppBar(title = { Text(if (main) tabs.first { it.route == route }.label else when {
                    route == "health" -> "Perfil de salud"
                    route == "profile/edit" -> "Editar perfil"
                    route == "account" -> "Cuenta"
                    route == "settings" -> "Ajustes"
                    route == "privacy" -> "Privacidad y datos"
                    route == "erase" -> "Borrar datos del teléfono"
                    route == "zones" -> "Zonas y ranking"
                    route == "heart" -> "Pulso y banda"
                    route == "report" -> "Informe PDF"
                    route == "routes" -> "Dibujo GPS"
                    route == "nutrition" -> "Comidas y bebidas"
                    route == "advisor" -> "Asesor IA"
                    route == "activity/history" -> "Mis actividades"
                    route == "city/local" -> "Mis registros"
                    route == "integrante3" -> "Integrante 3"
                    route.startsWith("city/new") -> "Nuevo registro"
                    route.startsWith("city/shared") -> "Publicación"
                    else -> "Detalle de actividad"
                }, style = MaterialTheme.typography.headlineSmall, color = PaceColors.OnBackground,
                    maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = { if (!main) IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                    actions = { if (route == "profile") IconButton({ nav.navigate("settings") }, enabled = ready) { Icon(Icons.Outlined.Settings, "Ajustes") } },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        navigationIconContentColor = PaceColors.OnBackground,
                        actionIconContentColor = PaceColors.OnBackground))
            },
            bottomBar = {
                if (main) PaceFloatingNavigation(route, ready) { destination ->
                    nav.navigate(destination) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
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
            NavHost(nav, "home", Modifier.padding(padding),
                enterTransition = { fadeIn(tween(240)) },
                exitTransition = { fadeOut(tween(160)) }) {
                composable("home") {
                    val own = remote.takeIf { account != null && it.profileOwnerId == account?.userId }
                    val photo = own?.socialProfile?.photoName?.let(cloud::profilePhotoFile) ?: own?.avatarUrl
                    Dashboard(storage, sessions, own?.publicName, photo, { nav.navigate("activity") },
                        { nav.navigate("zones") }, { nav.navigate("heart") }, { nav.navigate("report") },
                        { nav.navigate("routes") }, { nav.navigate("integrante3") }, { nav.navigate("nutrition") },
                        { nav.navigate("advisor") })
                }
                composable("activity") { ActivityScreen(activity, local, location, routeModel, requestGps,
                    { nav.navigate("activity/$it") }, { nav.navigate("activity/history") }) }
                composable("activity/history") { ActivityHistory(activity) { nav.navigate("activity/$it") } }
                composable("activity/{id}") { entry -> ActivityDetail(entry.arguments?.getString("id").orEmpty(), activity) }
                composable("zones") { ZonesScreen(zones, location, { requestGps("MAP") }, { nav.navigate("account") }) }
                composable("heart") { HeartRateScreen(heart) }
                composable("report") {
                    val own = remote.takeIf { account != null && it.profileOwnerId == account?.userId }
                    ReportScreen(report, own?.publicName)
                }
                composable("nutrition") { NutritionScreen() }
                composable("advisor") { AdvisorScreen() }
                composable("routes") {
                    RouteScreen(routeModel, location, { requestGps("MAP") }) { nav.navigate("activity") }
                }
                composable("social") { SocialScreen(social, location, { requestGps("MAP") }, { nav.navigate("account") }) }
                composable("city") {
                    CityHub(local, cloud, { newCity(it) }, { nav.navigate("city/local") }, location, { requestGps("MAP") })
                }
                composable("city/new/plogging") { CityWizard(true, local, cloud, location, { requestGps("MAP") }) { nav.popBackStack() } }
                composable("city/new/report") { CityWizard(false, local, cloud, location, { requestGps("MAP") }) { nav.popBackStack() } }
                composable("city/local") { CityHistory(local, cloud) { nav.navigate("profile/edit") } }
                composable("community") {
                    CommunityScreen(cloud, { nav.navigate("account") }, { nav.navigate("profile/edit") },
                        { nav.navigate("city/shared/$it") }, location, { requestGps("MAP") })
                }
                composable("city/shared/{id}") { entry -> SharedEntryDetail(entry.arguments?.getString("id").orEmpty(), cloud) { nav.popBackStack() } }
                composable("profile") {
                    ProfileOverview(cloud, { nav.navigate("profile/edit") }, { nav.navigate("health") },
                        { nav.navigate("heart") }, { nav.navigate("report") }, { nav.navigate("account") })
                }
                composable("profile/edit") { SocialProfileEditor(cloud) }
                composable("health") { ProfileEditor(health, profile, PaddingValues(), storage.busy || remote.critical || storage.storageError) }
                composable("account") { AccountScreen(cloud, sessions.any { it.endedAt == null }, storage.busy || health.saving) {
                    profile.resetAfterLocalErase(); local.clearDrafts()
                } }
                composable("settings") { SettingsScreen(local, { nav.navigate("privacy") }, sessions.any { it.endedAt == null }) }
                composable("privacy") { PrivacyScreen(local, cloud) { nav.navigate("erase") } }
                composable("erase") { LocalEraseScreen(storage, local, health.saving || remote.busy || sessions.any { it.endedAt == null },
                    profile::resetAfterLocalErase) }
                composable("integrante3") {
                    profile.modulesDao?.let { dao ->
                        Integrante3Screen(dao, health.profile, PaddingValues()) { nav.navigate("social") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Dashboard(
    local: LocalUiState,
    sessions: List<ActivitySessionEntity>,
    name: String?,
    photo: Any?,
    activity: () -> Unit,
    zones: () -> Unit,
    heart: () -> Unit,
    report: () -> Unit,
    routes: () -> Unit,
    openIntegrante3: () -> Unit,
    openMeals: () -> Unit,
    openAdvisor: () -> Unit,
) {
    Page("Tu resumen") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SocialAvatar(photo, name?.firstOrNull()?.toString().orEmpty(), 48.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name?.takeIf { it.isNotBlank() }?.let { "Hola, $it" } ?: "Bienvenido a PaceFit AI",
                    style = MaterialTheme.typography.titleMedium)
                Text("Tu actividad en este teléfono", style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
            }
        }
        if (sessions.any { it.endedAt == null }) {
            SurfaceCard {
                Text("Tienes una actividad sin finalizar", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(activity, Modifier.fillMaxWidth()) { Text("Volver a la actividad") }
            }
        }
        if (local.storageError) {
            Notice("No se pudo cargar el resumen de este teléfono.", true)
        } else {
            val today = java.time.LocalDate.now()
            val finishedToday = sessions.count { it.endedAt?.let(::historyDay) == today }
            MetricGrid(listOf(finishedToday.toString() to "Recorridos finalizados hoy",
                (local.plogging.size + local.reports.size).toString() to "Registros de ciudad guardados"),
                highlightFirst = true)
        }
        SurfaceCard {
            Text("Hidratación, UV y rutas", style = MaterialTheme.typography.titleMedium)
            Text(
                "Altitud en vivo, agua sugerida, rutas de menor esfuerzo y parámetros.",
                style = MaterialTheme.typography.bodySmall,
                color = PaceColors.Muted,
            )
            OutlinedButton(openIntegrante3, Modifier.fillMaxWidth()) { Text("Abrir módulo Integrante 3") }
        }
        SectionTitle("Tu pulso")
        MenuCard(Icons.Default.Favorite, "Pulso y banda", "Conecta una banda BLE o registra una medición manual", heart)
        MenuCard(Icons.Default.Description, "Informe PDF", "Resumen local de actividades y pulso para compartir", report)
        MenuCard(Icons.Default.Route, "Dibujo GPS", "Crea recorridos con forma de corazón, gato o casa", routes)
        MenuCard(Icons.Default.Restaurant, "Comidas y bebidas",
            "Busca alimentos, registra porciones y consulta tus totales sin internet", openMeals)
        MenuCard(Icons.Default.AutoAwesome, "Asesor IA",
            "Orientación general con tus últimos 7 días si lo autorizas; con respaldo sin IA", openAdvisor)
        SectionTitle("Compite esta semana")
        MenuCard(Icons.Default.EmojiEvents, "Zonas y ranking", "Acumula metros por celda caminando o corriendo", zones)
        Image(painterResource(R.drawable.pacefit_route_art), contentDescription = null,
            modifier = Modifier.fillMaxWidth().aspectRatio(320f / 96f).clip(MaterialTheme.shapes.large))
    }
}

fun formatDate(time: Long): String = DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm", Locale.forLanguageTag("es"))
    .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(time))
fun decimal(value: Double): String = String.format(Locale.forLanguageTag("es"), "%.1f", value)
