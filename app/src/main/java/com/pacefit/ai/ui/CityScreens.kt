package com.pacefit.ai.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.outlined.LocationCity
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import com.pacefit.ai.ui.components.PaceFilterChip as FilterChip
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.pacefit.ai.data.PhotoDirectory
import com.pacefit.ai.data.SharedCityEntry
import com.pacefit.ai.domain.*
import com.pacefit.ai.ui.theme.PaceColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CityHub(local: LocalViewModel, cloud: CloudViewModel, create: (Boolean) -> Unit,
    history: () -> Unit, account: () -> Unit, detail: (String) -> Unit,
    location: MapLocationViewModel, locate: () -> Unit) {
    val state by local.state.collectAsStateWithLifecycle()
    val remote by cloud.state.collectAsStateWithLifecycle()
    val session by cloud.session.collectAsStateWithLifecycle()
    var map by rememberSaveable { mutableStateOf(true) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val position by location.state.collectAsStateWithLifecycle()
    if (map) ObserveMapLocation(location)
    LaunchedEffect(session?.userId) { if (session != null) cloud.feed() }
    val large = LocalDensity.current.fontScale > 1.4f
    val owned = state.plogging.size + state.reports.size
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (map) {
            Text("Dónde estás y qué pasa cerca", style = MaterialTheme.typography.bodyMedium, color = PaceColors.Muted)
            MapPanel(pins = remote.entries.map { MapPin(it.id, it.latitude, it.longitude, entryTitle(it)) },
                onPin = { selected = it }, location = position, onLocate = locate,
                mapHeight = if (large) 360.dp else 240.dp)
            remote.entries.firstOrNull { it.id == selected }?.let { entry ->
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
            if (!remote.loadingFeed && remote.feedError != null) Notice(remote.feedError!!, true)
        }
        SectionTitle("¿Qué quieres hacer?")
        MenuCard(Icons.Default.Eco, "Recoger residuos", "Guarda una foto y marca el lugar") { create(true) }
        MenuCard(Icons.Default.ReportProblem, "Reportar un problema", "Avisa de basura, baches o iluminación") { create(false) }
        if (remote.loadingFeed) LinearProgressIndicator(Modifier.fillMaxWidth())
        GroupCard {
            GroupRow(Icons.AutoMirrored.Filled.List, "Mis registros · $owned",
                "Tus fotos y avisos, aunque no tengas cuenta", history)
            HorizontalDivider(color = PaceColors.Outline)
            GroupRow(Icons.Default.AccountCircle, if (session == null) "Entrar para publicar" else "Sesión iniciada",
                if (session == null) "Sin cuenta igual puedes guardar registros privados" else session!!.email,
                account)
        }
        SectionTitle("Publicaciones de la comunidad")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(map, { map = true }, label = { Text("Mapa") })
            FilterChip(!map, { map = false }, label = { Text("Lista") })
            Spacer(Modifier.weight(1f))
            if (session != null) TextButton({ cloud.feed() }, enabled = !remote.loadingFeed) { Text("Actualizar") }
        }
        if (!map) {
            Notice(if (session == null) "Inicia sesión para ver las publicaciones. Puedes guardar tus propios registros sin cuenta."
                else if (remote.entries.isEmpty()) "Todavía no hay publicaciones cargadas. Tus registros privados están en Mis registros."
                else "${remote.entries.size} publicaciones cargadas.")
            remote.entries.forEach { entry ->
                OutlinedCard(onClick = { detail(entry.id) }, Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(entryTitle(entry), style = MaterialTheme.typography.titleMedium)
                        Text(if (entry.kind == "PLOGGING") "${entry.points} puntos" else if (entry.resolved) "Resuelto" else "Pendiente",
                            style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                    }
                }
            }
            if (remote.more && remote.entries.isNotEmpty()) OutlinedButton({ cloud.feed(true) }, enabled = !remote.loadingFeed) {
                Text("Cargar más publicaciones")
            }
        } else {
            Text(if (session == null) "Inicia sesión para ver las publicaciones de otras personas."
                else "Toca una publicación del mapa para ver su detalle.",
                style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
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
    val enabled = state.loaded && !state.busy && !remote.busy && !state.storageError
    var step by rememberSaveable(plogging) { mutableIntStateOf(0) }
    var aiConsent by rememberSaveable(plogging) { mutableStateOf(false) }
    var manual by rememberSaveable(plogging) { mutableStateOf(false) }
    val position by location.state.collectAsStateWithLifecycle()
    if (step == 2) ObserveMapLocation(location)
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            // Durable provider permission; no broad storage permission, no raw file-path assumptions.
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            local.editDraft(draft.copy(photoUri = uri.toString(), consent = false, publishConsent = false))
            cloud.resetSuggestion()
        }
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
                OutlinedButton({ picker.launch(arrayOf("image/*")) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(if (draft.photoUri == null) "Seleccionar foto" else "Cambiar foto")
                }
            }
            1 -> {
                Text("Tú tienes la última palabra", style = MaterialTheme.typography.titleLarge)
                if (plogging) Choices(WasteQuantity.entries, draft.quantity, { it.label },
                    { local.editDraft(draft.copy(quantity = it, consent = false)) }, enabled)
                else {
                    Choices(ReportKind.entries, draft.kind, { it.label },
                        { local.editDraft(draft.copy(kind = it, consent = false)) }, enabled)
                    OutlinedTextField(draft.description, { if (it.length <= 500) local.editDraft(draft.copy(description = it, consent = false)) },
                        Modifier.fillMaxWidth(), enabled = enabled, label = { Text("Descripción opcional (${draft.description.length}/500)") })
                }
                Notice("Puedes clasificar manualmente, también sin conexión. Los puntos publicados se calculan en el servidor: poco 5, medio 10, mucho 20; nunca los decide la IA.")
                if (session != null && cloud.configured) {
                    CheckLine(aiConsent, { aiConsent = it }, "Autorizo enviar esta foto a Gemini para una sugerencia. No se envía mi ubicación, mi perfil de salud ni mi recorrido.", enabled)
                    OutlinedButton({ draft.photoUri?.let { cloud.classify(it, plogging, aiConsent) } },
                        enabled = enabled && aiConsent && draft.photoUri != null) { Text("Pedir sugerencia de IA") }
                } else Text("Para usar la IA necesitas una cuenta y un servidor configurado. La clasificación manual sigue disponible.")
                remote.error?.let { Notice(it, true) }
                remote.suggestion?.let { suggestion ->
                    Notice(if (suggestion.unsafe) "La foto puede contener datos identificables. Cámbiala antes de publicar." else suggestion.reason, suggestion.unsafe)
                    if (!suggestion.unsafe) OutlinedButton({
                        local.editDraft(if (plogging) draft.copy(quantity = WasteQuantity.valueOf(suggestion.label), consent = false)
                            else draft.copy(kind = ReportKind.valueOf(suggestion.label), consent = false))
                    }, enabled = enabled) { Text("Usar sugerencia: ${if (plogging) WasteQuantity.valueOf(suggestion.label).label else ReportKind.valueOf(suggestion.label).label}") }
                }
            }
            2 -> {
                Text("Marca el lugar", style = MaterialTheme.typography.titleLarge)
                Text("Toca el mapa para colocar el marcador o usa tu ubicación. Revisa el lugar antes de continuar.")
                val coordinates = LocalInput.coordinates(draft.latitude, draft.longitude)
                MapPanel(pins = coordinates?.let { listOf(MapPin("draft", it.latitude, it.longitude, "Lugar del registro")) } ?: emptyList(),
                    location = position, onLocate = gps, onSelect = { point ->
                        if (enabled) local.editDraft(draft.copy(latitude = point.latitude.toString(),
                            longitude = point.longitude.toString(), consent = false))
                    })
                OutlinedButton({
                    position.position?.let { point -> local.editDraft(draft.copy(latitude = point.latitude.toString(),
                        longitude = point.longitude.toString(), consent = false)) }
                }, enabled = enabled && position.position != null, modifier = Modifier.fillMaxWidth()) {
                    Text("Usar mi ubicación para este registro")
                }
                Text(if (coordinates == null) "Todavía no has marcado un lugar." else "Lugar seleccionado. Puedes ajustarlo tocando el mapa.")
                TextButton({ manual = !manual }) { Text(if (manual) "Ocultar coordenadas" else "Introducir coordenadas manualmente") }
                if (manual) {
                    OutlinedTextField(draft.latitude, { if (it.length <= 24) local.editDraft(draft.copy(latitude = it, consent = false)) },
                        Modifier.fillMaxWidth(), label = { Text("Latitud (-90 a 90)") }, enabled = enabled, singleLine = true)
                    OutlinedTextField(draft.longitude, { if (it.length <= 24) local.editDraft(draft.copy(longitude = it, consent = false)) },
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
                    Text("Se guardará una copia privada sin EXIF.")
                }
                CheckLine(draft.consent, { local.editDraft(draft.copy(consent = it)) },
                    "Confirmo la clasificación y tengo permiso para guardar esta foto y ubicación.", enabled)
                if (session != null && cloud.configured && remote.suggestion?.unsafe != true) {
                    CheckLine(draft.publishConsent, { local.editDraft(draft.copy(publishConsent = it)) },
                        "Además, autorizo publicar foto y ubicación para otras cuentas autenticadas.", enabled)
                } else Notice("Este registro se guardará solo en el teléfono. Podrás publicarlo más tarde desde Mis registros.")
                Button({ local.saveCityEntry(plogging, done) },
                    enabled = enabled && draft.consent && !state.capturingLocation, modifier = Modifier.fillMaxWidth()) {
                    Text(if (draft.publishConsent) "Guardar y publicar" else if (plogging) "Guardar recogida" else "Guardar aviso")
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

@Composable
fun CityHistory(local: LocalViewModel, cloud: CloudViewModel) {
    val state by local.state.collectAsStateWithLifecycle()
    val remote by cloud.state.collectAsStateWithLifecycle()
    val session by cloud.session.collectAsStateWithLifecycle()
    var plogging by rememberSaveable { mutableStateOf(true) }
    var shown by rememberSaveable { mutableIntStateOf(20) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var publishId by rememberSaveable { mutableStateOf<String?>(null) }
    Page("Lo que has aportado", "Todas tus copias locales. No se ocultan registros antiguos ni se suman puntos parciales.") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(plogging, { plogging = true; shown = 20 }, label = { Text("Recogidas (${state.plogging.size})") })
            FilterChip(!plogging, { plogging = false; shown = 20 }, label = { Text("Avisos (${state.reports.size})") })
        }
        remote.error?.let { Notice(it, true) }
        if (remote.busy || state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (plogging) {
            if (state.plogging.isEmpty()) Notice("Todavía no hay recogidas. Crea una desde Ciudad.")
            state.plogging.take(shown).forEach { entry ->
                SurfaceCard {
                    Text("Recogida · ${WasteQuantity.valueOf(entry.quantity).label}", style = MaterialTheme.typography.titleLarge)
                    Text(formatDate(entry.createdAt))
                    Photo(local.photoFile(PhotoDirectory.PLOGGING, entry.photoName), "Foto de la recogida")
                    Text("${entry.latitude}, ${entry.longitude}")
                    if (session != null) OutlinedButton({ publishId = entry.id }, enabled = !remote.busy && !state.busy) { Text("Publicar / reintentar publicación") }
                    TextButton({ deleteId = entry.id }, enabled = !remote.busy && !state.busy) { Text("Eliminar copia local") }
                }
            }
        } else {
            if (state.reports.isEmpty()) Notice("Todavía no hay avisos. Crea uno desde Ciudad.")
            state.reports.take(shown).forEach { entry ->
                SurfaceCard {
                    Text("${ReportKind.valueOf(entry.kind).label} · ${if (entry.resolved) "Resuelto" else "Pendiente"}", style = MaterialTheme.typography.titleLarge)
                    Text(formatDate(entry.createdAt))
                    Photo(local.photoFile(PhotoDirectory.REPORTS, entry.photoName), "Foto del aviso")
                    if (entry.description.isNotBlank()) Text(entry.description)
                    Text("${entry.latitude}, ${entry.longitude}")
                    OutlinedButton({ local.resolveReport(entry) }, enabled = !state.busy && !remote.busy) { Text(if (entry.resolved) "Marcar pendiente local" else "Marcar resuelto local") }
                    if (session != null) OutlinedButton({ publishId = entry.id }, enabled = !remote.busy && !state.busy) { Text("Publicar / reintentar publicación") }
                    TextButton({ deleteId = entry.id }, enabled = !state.busy && !remote.busy) { Text("Eliminar copia local") }
                }
            }
        }
        if ((if (plogging) state.plogging.size else state.reports.size) > shown)
            OutlinedButton({ shown += 20 }) { Text("Mostrar más registros") }
        Notice("Cambiar o borrar una copia local no altera la publicación compartida. Gestiona esa publicación desde Ciudad; los puntos allí mostrados son los del servidor.")
    }
    if (deleteId != null) ConfirmDialog("¿Eliminar copia local?", "Se borrarán el registro y su foto del teléfono, no una publicación del servidor.",
        { deleteId = null }, { deleteId?.let { if (plogging) local.deletePlogging(it) else local.deleteReport(it) }; deleteId = null })
    if (publishId != null) AlertDialog(onDismissRequest = { publishId = null },
        title = { Text("¿Compartir con la comunidad?") },
        text = { Text("Autorizas publicar esta foto y su ubicación para otras cuentas autenticadas. No incluyas personas ni información privada. No se envían salud ni recorridos.") },
        confirmButton = { TextButton({ publishId?.let { cloud.publish(it, plogging) }; publishId = null }) { Text("Autorizar y publicar") } },
        dismissButton = { TextButton({ publishId = null }) { Text("Cancelar") } })
}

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
            MapPanel(pins = listOf(MapPin(entry.id, entry.latitude, entry.longitude, entryTitle(entry))))
            state.error?.let { Notice(it, true) }
            if (entry.ownerId == session?.userId) {
                if (entry.kind == "REPORT") OutlinedButton({ cloud.resolve(entry) }, enabled = !state.busy) { Text(if (entry.resolved) "Reabrir aviso" else "Marcar resuelto") }
                OutlinedButton({ confirm = true }, enabled = !state.busy) { Text("Eliminar publicación y foto") }
            }
        } else Notice("Actualiza Ciudad para consultar las publicaciones disponibles.")
    }
    LaunchedEffect(state.entries, state.busy) { if (deletionRequested && !state.busy && entry == null) done() }
    if (confirm) ConfirmDialog("¿Eliminar publicación?", "Se eliminarán del servidor la publicación y su foto. La copia local se conserva.",
        { confirm = false }, { if (entry != null) { deletionRequested = true; cloud.delete(entry) }; confirm = false })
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
