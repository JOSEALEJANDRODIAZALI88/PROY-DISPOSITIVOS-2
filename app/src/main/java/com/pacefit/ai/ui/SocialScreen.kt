package com.pacefit.ai.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pacefit.ai.data.NearbyRunner
import com.pacefit.ai.data.PublicProfileMatch
import com.pacefit.ai.data.SocialMatch
import com.pacefit.ai.data.SocialRequest
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import com.pacefit.ai.ui.theme.PaceColors
import java.util.Locale
import kotlinx.coroutines.CancellationException

@Composable
fun SocialScreen(social: SocialViewModel, location: MapLocationViewModel, locate: () -> Unit, account: () -> Unit) {
    val state by social.state.collectAsStateWithLifecycle()
    val session by social.session.collectAsStateWithLifecycle()
    val position by location.state.collectAsStateWithLifecycle()
    var wantNearby by rememberSaveable { mutableStateOf(false) }
    var blockTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var chatBody by rememberSaveable { mutableStateOf("") }
    ObserveMapLocation(location)
    LaunchedEffect(session?.userId) { if (session != null) social.refresh() }
    LaunchedEffect(position.position?.latitude, position.position?.longitude, wantNearby) {
        val point = position.position
        if (wantNearby && point != null) {
            social.refresh(point.latitude, point.longitude)
            wantNearby = false
        }
    }
    Page("Comunidad", "Corredores cercanos, solicitudes y conversaciones. La salud y las rutas nunca se comparten.") {
        when {
            !social.configured -> Notice("Falta conectar el servidor. La comunidad no se simula sin Supabase.", true)
            session == null -> SurfaceCard {
                Text("Entra para ver la comunidad", style = MaterialTheme.typography.titleMedium)
                Text("Solo compartes una ubicacion aproximada si tu la activas durante una actividad. Sin cuenta puedes seguir usando salud, rutas y Ciudad.",
                    style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                Button(account, Modifier.fillMaxWidth()) { Text("Ir a Cuenta") }
            }
            else -> {
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                state.error?.let { Notice(it, true) }
                state.message?.let { Notice(it) }
                SurfaceCard {
                    Text("Visibilidad mientras corres", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Compartir ubicacion aproximada", style = MaterialTheme.typography.bodyLarge)
                            Text(if (state.activityRunning) "La actividad esta en curso. Se envia solo si activas esta opcion."
                                else "Se aplicara cuando inicies una actividad. Nunca se comparte fuera de ella.",
                                style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                        }
                        Switch(state.presence, { social.setPresence(it) }, enabled = !state.busy)
                    }
                    Text("El servidor redondea a tres decimales y la posicion vence en 60 segundos. Los bloqueos ocultan ambas ubicaciones.",
                        style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                }

                key(session?.userId) { ProfileSearch(social, state) }
                SectionTitle("Cerca de ti")
                OutlinedButton({
                    if (position.position == null) locate()
                    wantNearby = true
                }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Buscar corredores en 1500 m")
                }
                if (state.nearby.isEmpty()) {
                    Text(if (position.position == null) "Activa tu ubicacion y pulsa buscar. La busqueda no te hace visible."
                        else "No hay corredores visibles dentro de 1500 m.",
                        style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                } else {
                    state.nearby.forEach { runner -> NearbyRow(runner, state.busy,
                        followed = state.matches.any { it.userId == runner.userId },
                        onFollow = { social.follow(runner.userId) },
                        onBlock = { blockTarget = runner.userId }) }
                }

                val incoming = state.incoming
                if (incoming.isNotEmpty()) {
                    SectionTitle("Solicitudes recibidas")
                    incoming.forEach { request -> RequestRow(request, state.busy,
                        onAccept = { social.respond(request.userId, true) },
                        onIgnore = { social.respond(request.userId, false) },
                        onBlock = { blockTarget = request.userId }) }
                }
                val outgoing = state.outgoing
                if (outgoing.isNotEmpty()) {
                    SectionTitle("Solicitudes enviadas")
                    outgoing.forEach { request ->
                        SurfaceCard {
                            Text(request.displayName, style = MaterialTheme.typography.titleMedium)
                            Text("Pendiente. La otra persona puede aceptar o ignorar; ignorar no te avisa.",
                                style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                        }
                    }
                }

                SectionTitle("Matches")
                if (state.matches.isEmpty()) {
                    Text("Un match se crea cuando dos personas se siguen mutuamente.", style = MaterialTheme.typography.bodySmall,
                        color = PaceColors.Muted)
                } else {
                    state.matches.forEach { match -> MatchRow(match, state.busy,
                        onChat = { social.openChat(match) },
                        onBlock = { blockTarget = match.userId }) }
                }

                if (state.blocked.isNotEmpty()) {
                    SectionTitle("Bloqueados")
                    state.blocked.forEach { blocked ->
                        SurfaceCard {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(blocked.displayName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                TextButton({ social.unblock(blocked.userId) }, enabled = !state.busy) { Text("Desbloquear") }
                            }
                        }
                    }
                }
                Notice("Solo se comparten nombre publico y ubicacion aproximada. No se envian salud, rutas, fotos ni coordenadas exactas.")
            }
        }
    }
    blockTarget?.let { target ->
        AlertDialog(onDismissRequest = { blockTarget = null },
            title = { Text("Bloquear a esta persona?") },
            text = { Text("Se eliminan el match y los mensajes, se oculta la ubicacion de ambos y no podran volver a seguirse hasta desbloquear.") },
            confirmButton = { TextButton({ blockTarget = null; social.block(target) }) { Text("Bloquear") } },
            dismissButton = { TextButton({ blockTarget = null }) { Text("Cancelar") } })
    }
    state.activeMatch?.let { match ->
        val mine = session?.userId
        Dialog(onDismissRequest = { if (!state.messagesBusy) social.closeChat() }) {
            Surface(shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(match.displayName, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        TextButton({ social.messages(match.id) }, enabled = !state.messagesBusy) { Text("Actualizar") }
                    }
                    if (state.messagesBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    state.error?.let { Notice(it, true) }
                    LazyColumn(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.messages.isEmpty()) item { Text("Todavía no hay mensajes.",
                            style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted) }
                        items(state.messages, key = { it.id }) { message ->
                            Surface(color = if (message.senderId == mine) PaceColors.Apricot.copy(alpha = .22f)
                                else PaceColors.Surface, shape = MaterialTheme.shapes.medium) {
                                Column(Modifier.padding(10.dp)) {
                                    Text(if (message.senderId == mine) "Tu" else match.displayName,
                                        style = MaterialTheme.typography.labelSmall, color = PaceColors.Muted)
                                    Text(message.body)
                                }
                            }
                        }
                    }
                    OutlinedTextField(chatBody, { if (it.length <= 500) chatBody = it }, Modifier.fillMaxWidth(),
                        label = { Text("Mensaje (1-500)") }, enabled = !state.messagesBusy, maxLines = 3)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({ social.closeChat() }, enabled = !state.messagesBusy, modifier = Modifier.weight(1f)) {
                            Text("Cerrar")
                        }
                        Button({ social.send(match.id, chatBody) { chatBody = "" } },
                            enabled = !state.messagesBusy && chatBody.trim().isNotEmpty(), modifier = Modifier.weight(1f)) {
                            Text("Enviar")
                        }
                    }
                    Text("Al enviar, el texto se comparte con Google Gemini para moderación. No incluyas datos personales.",
                        style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                }
            }
        }
    }
}

@Composable
private fun ProfileSearch(social: SocialViewModel, state: SocialUiState) {
    var name by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var attempt by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<List<PublicProfileMatch>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(query, attempt, state.blocked) {
        if (query.isBlank()) return@LaunchedEffect
        results = null
        failed = false
        try {
            results = social.searchProfiles(query)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        }
    }
    SectionTitle("Buscar perfiles")
    OutlinedTextField(name, {
        name = it.take(60)
        query = ""
        results = null
        failed = false
    }, modifier = Modifier.fillMaxWidth(), label = { Text("Nombre público") }, singleLine = true)
    OutlinedButton({
        query = name.trim()
        attempt++
    }, enabled = name.trim().length >= 2, modifier = Modifier.fillMaxWidth()) {
        Text("Buscar por nombre")
    }
    if (query.isNotBlank()) {
        val profiles = results
        when {
            failed -> Notice("No se pudo buscar perfiles. Intenta de nuevo.", true)
            profiles == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            profiles.isEmpty() -> Text("No encontramos perfiles públicos.")
            else -> profiles.forEach { profile ->
                key(profile.userId) {
                    val avatar by produceState<String?>(null, profile.photoName) {
                        val path = profile.photoName ?: return@produceState
                        try {
                            value = social.profileAvatar(path)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            value = null
                        }
                    }
                    SurfaceCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            SocialAvatar(avatar, profile.displayName.take(1), 44.dp)
                            Text(profile.displayName, Modifier.weight(1f))
                        }
                        if (state.matches.none { it.userId == profile.userId } &&
                            state.outgoing.none { it.userId == profile.userId && it.status == "PENDING" } &&
                            state.blocked.none { it.userId == profile.userId }) {
                            OutlinedButton({ social.follow(profile.userId) }, enabled = !state.busy) {
                                Text("Enviar solicitud")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NearbyRow(runner: NearbyRunner, busy: Boolean, followed: Boolean, onFollow: () -> Unit, onBlock: () -> Unit) {
    SurfaceCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.Groups, null, tint = PaceColors.Apricot)
            Column(Modifier.weight(1f)) {
                Text(runner.displayName, style = MaterialTheme.typography.titleMedium)
                Text(String.format(Locale.forLanguageTag("es"), "%.0f m de distancia", runner.distanceMeters),
                    style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
            }
            if (followed) Text("Match", color = PaceColors.Success)
            else TextButton(onFollow, enabled = !busy) {
                Icon(Icons.Default.PersonAdd, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Seguir")
            }
            IconButton(onBlock, enabled = !busy) { Icon(Icons.Default.Block, "Bloquear") }
        }
    }
}

@Composable
private fun RequestRow(request: SocialRequest, busy: Boolean, onAccept: () -> Unit, onIgnore: () -> Unit, onBlock: () -> Unit) {
    SurfaceCard {
        Text(request.displayName, style = MaterialTheme.typography.titleMedium)
        Text("Quiere seguirte. Si aceptas, podrian crear un match cuando ambos se sigan.",
            style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onAccept, enabled = !busy) { Text("Aceptar") }
            OutlinedButton(onIgnore, enabled = !busy) { Text("Ignorar") }
            TextButton(onBlock, enabled = !busy) { Text("Bloquear") }
        }
    }
}

@Composable
private fun MatchRow(match: SocialMatch, busy: Boolean, onChat: () -> Unit, onBlock: () -> Unit) {
    SurfaceCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(match.displayName, style = MaterialTheme.typography.titleMedium)
                Text("Pueden conversar; solo ambos leen el chat.", style = MaterialTheme.typography.bodySmall,
                    color = PaceColors.Muted)
            }
            TextButton(onChat, enabled = !busy) { Text("Conversar") }
            IconButton(onBlock, enabled = !busy) { Icon(Icons.Default.Block, "Bloquear") }
        }
    }
}
