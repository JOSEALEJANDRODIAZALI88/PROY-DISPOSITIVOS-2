package com.pacefit.ai.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.ReportProblem
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import com.pacefit.ai.ui.components.PaceFilterChip as FilterChip
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.pacefit.ai.R
import com.pacefit.ai.data.PhotoAiPreference
import com.pacefit.ai.data.PhotoDirectory
import com.pacefit.ai.data.PublicProfileActivity
import com.pacefit.ai.data.SharedCityEntry
import com.pacefit.ai.domain.*
import com.pacefit.ai.ui.theme.PaceColors
import org.osmdroid.util.GeoPoint

@Composable
fun CityHub(local: LocalViewModel, cloud: CloudViewModel, create: (Boolean) -> Unit,
    history: () -> Unit, location: MapLocationViewModel, locate: () -> Unit) {
    val position by location.state.collectAsStateWithLifecycle()
    val state by local.state.collectAsStateWithLifecycle()
    val session by cloud.session.collectAsStateWithLifecycle()
    val remote by cloud.state.collectAsStateWithLifecycle()
    val accountId = session?.userId?.takeIf { remote.hasCommunityName(it) }
    ObserveMapLocation(location)
    val mapHeight = if (LocalDensity.current.fontScale > 1.4f) 360.dp else 320.dp
    Page("") {
        MapPanel(location = position, onLocate = locate, mapHeight = mapHeight, title = "Mapa de la ciudad",
            initialCenter = GeoPoint(-16.4897, -68.1193))
        MenuCard(Icons.Outlined.Eco, "Recoger residuos", "Guarda una foto y marca el lugar") { create(true) }
        MenuCard(Icons.Outlined.ReportProblem, "Reportar un problema", "Avisa de basura, baches o iluminación") { create(false) }
        if (cloud.configured) SurfaceCard {
            val checked = accountId != null && state.cityPreferences.photoAi[accountId] == true
            Row(Modifier.fillMaxWidth().toggleable(
                value = checked,
                enabled = accountId != null && state.loaded && !state.busy && !state.storageError,
                role = Role.Switch,
                onValueChange = { enabled ->
                    accountId?.let { local.saveCityPreferences(false, PhotoAiPreference(it, enabled)) }
                }
            ), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Clasificar fotos con IA", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(checked = checked, onCheckedChange = null, enabled = accountId != null)
            }
            Text(when {
                session == null -> "Inicia sesión para activar las sugerencias."
                accountId == null -> "Configura tu nombre en Perfil para activar las sugerencias."
                else -> AutoPhotoAiDescription
            }, style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
        }
        GroupCard {
            GroupRow(Icons.AutoMirrored.Outlined.List, "Mis registros", "Tus recogidas y avisos", history)
        }
        Image(painterResource(R.drawable.pacefit_city_art), contentDescription = null,
            modifier = Modifier.fillMaxWidth().aspectRatio(4f).clip(MaterialTheme.shapes.large))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityScreen(cloud: CloudViewModel, account: () -> Unit, editProfile: () -> Unit,
    detail: (String) -> Unit, location: MapLocationViewModel, locate: () -> Unit) {
    val remote by cloud.state.collectAsStateWithLifecycle()
    val session by cloud.session.collectAsStateWithLifecycle()
    val accountId = session?.userId
    val canBrowse = cloud.configured && remote.hasCommunityName(accountId)
    var map by rememberSaveable(accountId) { mutableStateOf(true) }
    var selected by rememberSaveable(accountId) { mutableStateOf<String?>(null) }
    LaunchedEffect(accountId, canBrowse) { if (canBrowse) cloud.feed() }
    Page("") {
        when {
            !cloud.configured -> Notice("Las publicaciones de la comunidad no están disponibles en esta instalación.")
            session == null -> {
                SurfaceCard {
                    Text("Inicia sesión para ver las publicaciones.")
                    TextButton(account) { Text("Iniciar sesión") }
                }
            }
            !canBrowse -> {
                SurfaceCard {
                    Text("Guarda tu nombre de perfil para acceder a las publicaciones.")
                    TextButton(editProfile) { Text("Editar perfil") }
                }
            }
            else -> {
                val entries = remote.entries
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(map, { map = true }, label = { Text("Mapa") })
                    FilterChip(!map, { map = false }, label = { Text("Lista") })
                    TextButton({ cloud.feed() }, enabled = !remote.loadingFeed) { Text("Actualizar") }
                }
                if (remote.loadingFeed) LinearProgressIndicator(Modifier.fillMaxWidth())
                else if (remote.feedError != null) Notice(remote.feedError!!, true)
                else if (entries.isEmpty()) Text("Aún no hay publicaciones.")
                if (map) {
                    val position by location.state.collectAsStateWithLifecycle()
                    ObserveMapLocation(location)
                    val mapHeight = if (LocalDensity.current.fontScale > 1.4f) 360.dp else 320.dp
                    MapPanel(pins = entries.map { MapPin(it.id, it.latitude, it.longitude, entryTitle(it)) },
                        onPin = { selected = it }, location = position, onLocate = locate,
                        mapHeight = mapHeight, title = "Mapa de la comunidad")
                    entries.firstOrNull { it.id == selected }?.let { entry ->
                        SurfaceCard {
                            Text(entryTitle(entry), style = MaterialTheme.typography.titleMedium)
                            Text(if (entry.kind == "PLOGGING") "${entry.points} puntos" else if (entry.resolved) "Resuelto" else "Pendiente",
                                style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton({ detail(entry.id) }) { Text("Ver detalle") }
                                TextButton({ selected = null }) { Text("Cerrar") }
                            }
                        }
                    }
                } else {
                    entries.forEach { entry ->
                        OutlinedCard(onClick = { detail(entry.id) }, Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(entryTitle(entry), style = MaterialTheme.typography.titleMedium)
                                Text(if (entry.kind == "PLOGGING") "${entry.points} puntos" else if (entry.resolved) "Resuelto" else "Pendiente",
                                    style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                            }
                        }
                    }
                    if (remote.more && entries.isNotEmpty()) OutlinedButton({ cloud.feed(true) }, enabled = !remote.loadingFeed) {
                        Text("Cargar más publicaciones")
                    }
                }
            }
        }
    }
}

@Composable
fun CityWizard(plogging: Boolean, local: LocalViewModel, cloud: CloudViewModel, location: MapLocationViewModel,
    gps: () -> Unit, done: () -> Unit) {
    val state by local.state.collectAsStateWithLifecycle()
    val remote by cloud.state.collectAsStateWithLifecycle()
    val session by cloud.session.collectAsStateWithLifecycle()
    val draft = state.draft
    val classification = draft.classification
    val enabled = state.loaded && !state.busy && !remote.busy && !state.storageError
    val accountId = session?.userId?.takeIf { cloud.configured && remote.hasCommunityName(it) }
    val canShare = accountId != null
    var step by rememberSaveable(plogging) { mutableIntStateOf(0) }
    var manual by rememberSaveable(plogging) { mutableStateOf(false) }
    var requestLocationAfterSetup by rememberSaveable { mutableStateOf(false) }
    val position by location.state.collectAsStateWithLifecycle()
    val firstSetup = state.loaded && !state.cityPreferences.setupSeen
    val askAi = accountId?.takeIf { step == 0 && state.cityPreferences.photoAi[it] == null }
    LaunchedEffect(requestLocationAfterSetup, state.cityPreferences.setupSeen, enabled) {
        if (requestLocationAfterSetup && state.cityPreferences.setupSeen && enabled) {
            requestLocationAfterSetup = false
            gps()
        }
    }
    if (!state.storageError && (firstSetup || askAi != null)) {
        key(askAi) {
            CitySetupDialog(firstSetup, firstSetup && !position.permitted, askAi != null, enabled, done) { useLocation, useAi ->
                requestLocationAfterSetup = useLocation
                local.saveCityPreferences(firstSetup, askAi?.let { PhotoAiPreference(it, useAi) })
            }
        }
    }
    if (classification?.showDialog == true) {
        val label = if (plogging) draft.quantity.label else draft.kind.label
        PhotoSuggestionDialog(classification, label, local::closePhotoClassification)
    }
    if (step == 2) ObserveMapLocation(location)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && local.selectCityPhoto(uri.toString(), accountId)) step = 1
    }
    Page(if (plogging) "Nueva recogida" else "Nuevo aviso", "Paso ${step + 1} de 4 · ${listOf("Foto", "Clasificación", "Ubicación", "Confirmación")[step]}") {
        LinearProgressIndicator(progress = { (step + 1) / 4f }, modifier = Modifier.fillMaxWidth())
        if (state.busy || remote.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.storageError) Notice("Almacenamiento no disponible. No se guardarán cambios.", true)
        when (step) {
            0 -> {
                Text("Muéstranos qué has encontrado", style = MaterialTheme.typography.titleLarge)
                Text("Elige una foto propia sin personas ni información privada.")
                draft.photoUri?.let { Photo(it, "Vista previa de la foto seleccionada") }
                OutlinedButton({ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(if (draft.photoUri == null) "Seleccionar foto de la galería" else "Cambiar foto")
                }
            }
            1 -> {
                Text("Tú tienes la última palabra", style = MaterialTheme.typography.titleLarge)
                if (plogging) Choices(WasteQuantity.entries, draft.quantity, { it.label },
                    { local.editDraft(draft.copy(quantity = it)) }, enabled)
                else {
                    Choices(ReportKind.entries, draft.kind, { it.label },
                        { local.editDraft(draft.copy(kind = it)) }, enabled)
                    OutlinedTextField(draft.description, { if (it.length <= 500) local.editDraft(draft.copy(description = it)) },
                        Modifier.fillMaxWidth(), enabled = enabled, label = { Text("Descripción opcional (${draft.description.length}/500)") })
                }
                Notice(if (plogging)
                    "Puedes clasificar manualmente, también sin conexión. Las recogidas publicadas dan 5, 10 o 20 puntos según la cantidad confirmada."
                    else "Puedes elegir el tipo de aviso manualmente, también sin conexión.")
                classification?.error?.let { Notice(it, true) }
                if (classification?.suggestion?.unsafe == true) Notice(UnsafeCityPhoto, true)
            }
            2 -> {
                Text("Marca el lugar", style = MaterialTheme.typography.titleLarge)
                Text("Toca el mapa para marcar el lugar o usa tu ubicación. Espera a que aparezca y confirma el lugar antes de continuar.")
                val coordinates = LocalInput.coordinates(draft.latitude, draft.longitude)
                MapPanel(pins = coordinates?.let { listOf(MapPin("draft", it.latitude, it.longitude, "Lugar del registro")) } ?: emptyList(),
                    location = position, onLocate = gps, onSelect = { point ->
                        if (enabled) local.editDraft(draft.copy(latitude = point.latitude.toString(),
                            longitude = point.longitude.toString()))
                    })
                OutlinedButton({
                    val point = position.position
                    if (point == null) gps()
                    else local.editDraft(draft.copy(latitude = point.latitude.toString(),
                        longitude = point.longitude.toString()))
                }, enabled = enabled && (!position.permitted || position.position != null), modifier = Modifier.fillMaxWidth()) {
                    Text("Usar mi ubicación para este registro")
                }
                Text(if (coordinates == null) "Todavía no has marcado un lugar." else "Lugar seleccionado. Puedes ajustarlo tocando el mapa.")
                TextButton({ manual = !manual }) { Text(if (manual) "Ocultar coordenadas" else "Introducir coordenadas manualmente") }
                if (manual) {
                    OutlinedTextField(draft.latitude, { if (it.length <= 24) local.editDraft(draft.copy(latitude = it)) },
                        Modifier.fillMaxWidth(), label = { Text("Latitud (-90 a 90)") }, enabled = enabled, singleLine = true)
                    OutlinedTextField(draft.longitude, { if (it.length <= 24) local.editDraft(draft.copy(longitude = it)) },
                        Modifier.fillMaxWidth(), label = { Text("Longitud (-180 a 180)") }, enabled = enabled, singleLine = true)
                    Text("Se acepta coma decimal. No necesitas permiso de ubicación para esta opción.")
                }
            }
            3 -> {
                draft.photoUri?.let { Photo(it, "Foto que se guardará") }
                SurfaceCard {
                    Text(if (plogging) "Recogida · ${draft.quantity.label}" else "Aviso · ${draft.kind.label}", style = MaterialTheme.typography.titleLarge)
                    if (draft.description.isNotBlank() && !plogging) Text(draft.description)
                    Text("${draft.latitude}, ${draft.longitude}")
                    Text("Al guardar, confirmas la categoría y que puedes usar la foto y la ubicación en este registro. La copia no incluye metadatos de la foto.")
                }
                val unsafePhoto = classification?.suggestion?.unsafe == true
                val canPublish = canShare && !unsafePhoto
                val publish = canPublish && draft.publishConsent
                if (canPublish) {
                    CheckLine(draft.publishConsent, { local.editDraft(draft.copy(publishConsent = it)) },
                        "Autorizo publicar esta foto y ubicación en Comunidad.", enabled)
                } else if (unsafePhoto) {
                    Notice("Esta foto puede mostrar datos privados. Puedes guardar el registro solo en el teléfono o elegir otra foto.", true)
                } else Notice("Este registro se guardará solo en el teléfono. Podrás publicarlo más tarde desde Mis registros.")
                Button({ local.saveCityEntry(plogging, publish, done) },
                    enabled = enabled && !state.capturingLocation, modifier = Modifier.fillMaxWidth()) {
                    Text(if (publish) "Guardar y publicar" else if (plogging) "Guardar recogida" else "Guardar aviso")
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (step > 0) OutlinedButton({ step-- }, enabled = enabled) { Text("Anterior") }
            if (step < 3) Button({
                when {
                    step == 0 && draft.photoUri == null -> local.showMessage("Selecciona una foto.")
                    step == 2 && LocalInput.coordinates(draft.latitude, draft.longitude) == null -> local.showMessage("Escribe coordenadas válidas.")
                    else -> step++
                }
            }, enabled = enabled && !state.capturingLocation, modifier = Modifier.weight(1f)) { Text("Continuar") }
        }
    }
}

private const val UnsafeCityPhoto = "La foto puede mostrar datos privados. Cámbiala antes de publicar."

@Composable
private fun CitySetupDialog(firstSetup: Boolean, askLocation: Boolean, askAi: Boolean, enabled: Boolean, back: () -> Unit,
    save: (useLocation: Boolean, useAi: Boolean) -> Unit) {
    var useLocation by rememberSaveable { mutableStateOf(false) }
    var useAi by rememberSaveable { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { if (enabled) back() },
        title = { Text(if (firstSetup) "Configura tus registros en Ciudad" else "Sugerencias automáticas con IA") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (firstSetup) Text("La galería da acceso solo a la foto que eliges. Siempre puedes marcar el lugar manualmente.")
                if (askLocation) CheckLine(useLocation, { useLocation = it }, "Activar ubicación en Android", enabled)
                if (askAi) {
                    Text(AutoPhotoAiDescription)
                    CheckLine(useAi, { useAi = it }, "Autorizar sugerencias automáticas", enabled)
                    Text("Puedes cambiarlo en Ajustes → Privacidad y datos.")
                }
            }
        },
        confirmButton = { TextButton({ save(askLocation && useLocation, askAi && useAi) }, enabled = enabled) { Text("Guardar y empezar") } },
        dismissButton = { TextButton(back, enabled = enabled) { Text("Volver a Ciudad") } })
}

@Composable
private fun PhotoSuggestionDialog(result: PhotoClassification, label: String, close: () -> Unit) {
    val suggestion = result.suggestion
    AlertDialog(onDismissRequest = close,
        title = { Text(if (result.pending) "Analizando foto…" else if (suggestion != null) "Sugerencia de IA" else "No se pudo clasificar la foto") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    result.pending -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    result.error != null -> Text(result.error)
                    suggestion?.unsafe == true -> Text(UnsafeCityPhoto)
                    suggestion != null -> {
                        SurfaceCard {
                            Text(label, style = MaterialTheme.typography.titleLarge)
                            Text(suggestion.reason)
                            Text("Puedes cambiar la selección.", color = PaceColors.Muted)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(close) { Text(if (suggestion == null) "Clasificar manualmente" else "Entendido") } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CityHistory(local: LocalViewModel, cloud: CloudViewModel, editProfile: () -> Unit) {
    val state by local.state.collectAsStateWithLifecycle()
    val remote by cloud.state.collectAsStateWithLifecycle()
    val session by cloud.session.collectAsStateWithLifecycle()
    var plogging by rememberSaveable { mutableStateOf(true) }
    var shown by rememberSaveable { mutableIntStateOf(20) }
    var dayKey by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var publishId by rememberSaveable { mutableStateOf<String?>(null) }
    val canShare = remote.hasCommunityName(session?.userId)
    val days = remember(plogging, state.plogging, state.reports) {
        val dates = if (plogging) state.plogging.map { it.createdAt } else state.reports.map { it.createdAt }
        dates.map(::historyDay).distinct().sortedDescending()
    }
    val day = days.firstOrNull { it.toEpochDay() == dayKey }
    val pickups = remember(day, state.plogging) {
        state.plogging.filter { day == null || historyDay(it.createdAt) == day }.sortedByDescending { it.createdAt }
    }
    val reports = remember(day, state.reports) {
        state.reports.filter { day == null || historyDay(it.createdAt) == day }.sortedByDescending { it.createdAt }
    }
    Page("", "Copias guardadas en este teléfono.") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(plogging, { plogging = true; dayKey = null; shown = 20 }, label = { Text("Recogidas (${state.plogging.size})") })
            FilterChip(!plogging, { plogging = false; dayKey = null; shown = 20 }, label = { Text("Avisos (${state.reports.size})") })
        }
        HistoryDates(days, day) { dayKey = it?.toEpochDay(); shown = 20 }
        remote.error?.let { Notice(it, true) }
        if (remote.busy || state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (session != null && !canShare && (if (plogging) state.plogging.isNotEmpty() else state.reports.isNotEmpty())) {
            TextButton(editProfile) { Text("Completar perfil para publicar") }
        }
        if (plogging) {
            if (state.plogging.isEmpty()) Notice("Todavía no hay recogidas. Crea una desde Ciudad.")
            pickups.take(shown).forEach { entry ->
                SurfaceCard {
                    Text("Recogida · ${WasteQuantity.valueOf(entry.quantity).label}", style = MaterialTheme.typography.titleLarge)
                    Text(formatDate(entry.createdAt))
                    Photo(local.photoFile(PhotoDirectory.PLOGGING, entry.photoName), "Foto de la recogida")
                    Text("${entry.latitude}, ${entry.longitude}")
                    if (canShare) OutlinedButton({ publishId = entry.id }, enabled = !remote.busy && !state.busy) { Text("Publicar") }
                    TextButton({ deleteId = entry.id }, enabled = !remote.busy && !state.busy) { Text("Eliminar copia local") }
                }
            }
        } else {
            if (state.reports.isEmpty()) Notice("Todavía no hay avisos. Crea uno desde Ciudad.")
            reports.take(shown).forEach { entry ->
                SurfaceCard {
                    Text("${ReportKind.valueOf(entry.kind).label} · ${if (entry.resolved) "Resuelto" else "Pendiente"}", style = MaterialTheme.typography.titleLarge)
                    Text(formatDate(entry.createdAt))
                    Photo(local.photoFile(PhotoDirectory.REPORTS, entry.photoName), "Foto del aviso")
                    if (entry.description.isNotBlank()) Text(entry.description)
                    Text("${entry.latitude}, ${entry.longitude}")
                    OutlinedButton({ local.resolveReport(entry) }, enabled = !state.busy && !remote.busy) { Text(if (entry.resolved) "Marcar pendiente local" else "Marcar resuelto local") }
                    if (canShare) OutlinedButton({ publishId = entry.id }, enabled = !remote.busy && !state.busy) { Text("Publicar") }
                    TextButton({ deleteId = entry.id }, enabled = !state.busy && !remote.busy) { Text("Eliminar copia local") }
                }
            }
        }
        if ((if (plogging) pickups.size else reports.size) > shown)
            OutlinedButton({ shown += 20 }) { Text("Mostrar más registros") }
        Notice("Cambiar o borrar una copia local no altera lo que compartiste. Puedes gestionar esa publicación en Comunidad.")
    }
    if (deleteId != null) ConfirmDialog("¿Eliminar copia local?", "Se borrarán el registro y su foto del teléfono, no una publicación del servidor.",
        { deleteId = null }, { deleteId?.let { if (plogging) local.deletePlogging(it) else local.deleteReport(it) }; deleteId = null })
    if (publishId != null && canShare) AlertDialog(onDismissRequest = { publishId = null },
        title = { Text("¿Compartir con la comunidad?") },
        text = { Text("Autorizas publicar esta foto y su ubicación para otras cuentas autenticadas. No incluyas personas ni información privada. No se envían salud ni recorridos.") },
        confirmButton = { TextButton({ publishId?.let { cloud.publish(it, plogging) }; publishId = null }) { Text("Autorizar y publicar") } },
        dismissButton = { TextButton({ publishId = null }) { Text("Cancelar") } })
}

private fun CloudUiState.hasCommunityName(userId: String?): Boolean =
    userId != null && profileOwnerId == userId && !publicName.isNullOrBlank()

@Composable
fun SharedEntryDetail(id: String, cloud: CloudViewModel, done: () -> Unit) {
    val state by cloud.state.collectAsStateWithLifecycle()
    val session by cloud.session.collectAsStateWithLifecycle()
    val entry = state.entries.firstOrNull { it.id == id }
    var url by remember(id) { mutableStateOf<String?>(null) }
    var photoError by remember(id) { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var deletionRequested by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(entry?.photoPath, session?.userId) {
        if (entry != null) try { url = cloud.photoUrl(entry.photoPath) } catch (_: Exception) { photoError = true }
    }
    Page(entry?.let(::entryTitle) ?: "Publicación no disponible") {
        if (entry != null) {
            url?.let { Photo(it, "Foto compartida") }
            if (photoError) Notice("No se pudo cargar la foto. Vuelve a abrir el detalle con conexión.", true)
            Text(if (entry.kind == "PLOGGING") "${entry.points} puntos · calculados en servidor" else if (entry.resolved) "Resuelto" else "Pendiente")
            if (entry.description.isNotBlank()) Text(entry.description)
            session?.userId?.let { viewer ->
                key(viewer, entry.ownerId) { CommunityProfileCard(entry.ownerId, cloud) }
            }
            MapPanel(pins = listOf(MapPin(entry.id, entry.latitude, entry.longitude, entryTitle(entry))))
            state.error?.let { Notice(it, true) }
            if (entry.ownerId == session?.userId) {
                if (entry.kind == "REPORT") OutlinedButton({ cloud.resolve(entry) }, enabled = !state.busy) { Text(if (entry.resolved) "Reabrir aviso" else "Marcar resuelto") }
                OutlinedButton({ confirm = true }, enabled = !state.busy) { Text("Eliminar publicación y foto") }
            }
        } else Notice("Vuelve a Comunidad y pulsa Actualizar para consultar las publicaciones disponibles.")
    }
    LaunchedEffect(state.entries, state.busy) { if (deletionRequested && !state.busy && entry == null) done() }
    if (confirm) ConfirmDialog("¿Eliminar publicación?", "Se eliminarán del servidor la publicación y su foto. La copia local se conserva.",
        { confirm = false }, { if (entry != null) { deletionRequested = true; cloud.delete(entry) }; confirm = false })
}

@Composable
private fun CommunityProfileCard(ownerId: String, cloud: CloudViewModel) {
    var profile by remember { mutableStateOf<PublicProfileActivity?>(null) }
    var avatar by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(ownerId) {
        try {
            profile = cloud.communityProfile(ownerId)
            profile?.photoName?.let { avatar = cloud.avatarUrl(it) }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) { /* The publication remains readable if the optional profile cannot load. */ }
    }
    val visible = profile ?: return
    SurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val name = visible.displayName.orEmpty()
            SocialAvatar(avatar, name, 64.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("De la comunidad", style = MaterialTheme.typography.labelSmall, color = PaceColors.Accent)
                Text(name, style = MaterialTheme.typography.titleMedium)
                val points = pluralStringResource(R.plurals.community_points, visible.totalPoints, visible.totalPoints)
                val publications = pluralStringResource(R.plurals.community_publications, visible.entriesCount, visible.entriesCount)
                Text("$points · $publications",
                    style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
            }
        }
    }
}

fun entryTitle(entry: SharedCityEntry) = if (entry.kind == "PLOGGING")
    "Recogida · ${WasteQuantity.entries.firstOrNull { it.name == entry.label }?.label ?: entry.label}"
else ReportKind.entries.firstOrNull { it.name == entry.label }?.label ?: entry.label

@Composable
fun Photo(model: Any, description: String) {
    var failed by remember(model) { mutableStateOf(false) }
    // Private/signed photos must not survive deletion in a separate image-loader cache.
    val context = LocalContext.current
    val request = remember(model, context) {
        ImageRequest.Builder(context).data(model).diskCachePolicy(CachePolicy.DISABLED)
            .memoryCachePolicy(CachePolicy.DISABLED).build()
    }
    AsyncImage(request, description, Modifier.fillMaxWidth().height(220.dp), contentScale = ContentScale.Fit,
        onError = { failed = true })
    if (failed) Notice("No se pudo abrir esta foto. Si aún no se guardó, vuelve a seleccionarla.", true)
}

@Composable
fun CheckLine(checked: Boolean, change: (Boolean) -> Unit, text: String, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = change)) {
        Checkbox(checked, null, enabled = enabled)
        Text(text, Modifier.weight(1f).padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium)
    }
}
