package com.pacefit.ai.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.pacefit.ai.domain.ProfileSex
import com.pacefit.ai.ui.theme.PaceColors

@Composable
fun ProfileOverview(cloud: CloudViewModel, edit: () -> Unit, health: () -> Unit, heart: () -> Unit,
    report: () -> Unit, account: () -> Unit) {
    val remote by cloud.state.collectAsStateWithLifecycle()
    val session by cloud.session.collectAsStateWithLifecycle()
    val userId = session?.userId
    val own = remote.takeIf { userId != null && it.profileOwnerId == userId }
    val name = own?.publicName.orEmpty()
    val public = own?.isProfilePublic
    val activity = own?.publicActivity
    val localPhoto = own?.socialProfile?.photoName?.let(cloud::profilePhotoFile)
    LaunchedEffect(userId) { cloud.refreshSocial() }

    Page("") {
        HeroCard {
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SocialAvatar((if (public == true) own?.avatarUrl else null) ?: localPhoto, name)
                Text(name.ifBlank { if (session == null) "Tu espacio en PaceFit" else "Tu perfil PaceFit" },
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center)
                if (session != null) Surface(shape = CircleShape, color = PaceColors.Surface.copy(alpha = .7f)) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(if (public == true) Icons.Default.Public else Icons.Default.Lock, null,
                            Modifier.size(16.dp), tint = PaceColors.Accent)
                        Text(when {
                            public == true -> "Perfil público"
                            public == false -> "Perfil privado"
                            else -> "Visibilidad sin confirmar"
                        }, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (session == null) {
                Text("Inicia sesión para añadir tu nombre y foto.", style = MaterialTheme.typography.bodySmall)
                Button(account, Modifier.fillMaxWidth()) { Text("Mi cuenta") }
            } else {
                OutlinedButton(edit, Modifier.fillMaxWidth(), enabled = remote.loaded && !remote.critical) {
                    Icon(Icons.Default.Edit, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Editar perfil")
                }
            }
        }
        if (public == true) {
            SectionTitle("En la comunidad")
            if (activity != null) MetricGrid(listOf(
                activity.totalPoints.toString() to "Puntos de ciudad",
                activity.entriesCount.toString() to "Publicaciones"))
            else LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        GroupCard {
            GroupRow(Icons.Default.FavoriteBorder, "Perfil de salud", "Medidas privadas de este teléfono", health)
            HorizontalDivider(color = PaceColors.Outline)
            GroupRow(Icons.Default.Favorite, "Pulso y banda", "Frecuencia cardíaca BLE y medición manual", heart)
            HorizontalDivider(color = PaceColors.Outline)
            GroupRow(Icons.Default.Description, "Informe PDF", "Resumen local de actividades y pulso", report)
            if (session != null) {
                HorizontalDivider(color = PaceColors.Outline)
                GroupRow(Icons.Default.AccountCircle, "Mi cuenta", "Correo electrónico y seguridad", account)
            }
        }
    }
}

@Composable
fun SocialProfileEditor(cloud: CloudViewModel) {
    val remote by cloud.state.collectAsStateWithLifecycle()
    val session by cloud.session.collectAsStateWithLifecycle()
    val userId = session?.userId
    val own = remote.takeIf { userId != null && it.profileOwnerId == userId }
    val currentName = own?.publicName.orEmpty()
    val public = own?.isProfilePublic
    val localPhoto = own?.socialProfile?.photoName?.let(cloud::profilePhotoFile)
    val canEdit = own?.loaded == true && !remote.busy && cloud.configured
    var nameDraft by rememberSaveable(userId) { mutableStateOf<String?>(null) }
    var publishWithPicker by rememberSaveable(userId) { mutableStateOf(false) }
    var confirmPublication by rememberSaveable(userId) { mutableStateOf(false) }
    val name = nameDraft ?: currentName
    LaunchedEffect(userId) { cloud.refreshSocial() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && canEdit) cloud.saveProfilePhoto(uri.toString(), publishWithPicker && public == true)
        publishWithPicker = false
    }
    Page("Tu nombre y foto", "Personaliza cómo apareces en PaceFit.") {
        if (remote.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        remote.error?.let { Notice(it, true) }
        SurfaceCard {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                SocialAvatar(localPhoto ?: own?.avatarUrl, name)
            }
            OutlinedButton({
                publishWithPicker = public == true
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }, enabled = canEdit, modifier = Modifier.fillMaxWidth()) {
                Text(if (public == true) "Cambiar foto pública" else "Elegir foto de perfil")
            }
            Text(if (public == true) "La nueva foto se verá en tu perfil público." else "La foto se guarda solo en este teléfono.",
                style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
        }
        SurfaceCard {
            OutlinedTextField(name, { if (it.length <= 50) nameDraft = it },
                Modifier.fillMaxWidth(), enabled = canEdit, singleLine = true,
                label = { Text("Nombre público") })
            Button({ cloud.savePublicName(name) }, modifier = Modifier.fillMaxWidth(),
                enabled = canEdit && name.trim().length in 2..50 && name.trim() != currentName) {
                Text("Guardar nombre público")
            }
        }
        SectionTitle("Visibilidad")
        SurfaceCard {
            if (public == null) {
                Text("Aún no podemos confirmar si tu perfil es público.")
                TextButton(cloud::refreshSocial, enabled = canEdit) { Text("Comprobar visibilidad") }
            } else {
                CheckLine(public, { if (it) confirmPublication = true else cloud.setSocialVisibility(false) },
                    "Mostrar mi perfil a la comunidad", canEdit && (public || currentName.isNotBlank()))
                if (!public && currentName.isBlank()) Text("Guarda tu nombre antes de hacer público el perfil.",
                    style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
            }
            Text("Se muestran tu nombre, foto, puntos y número de publicaciones. Tu correo, salud y recorridos nunca aparecen en tu perfil público.",
                style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
        }
    }
    if (confirmPublication && canEdit && public == false) ConfirmDialog("¿Mostrar tu perfil a la comunidad?",
        "Se harán visibles tu nombre, tu foto si has elegido una, tus puntos y tu número de publicaciones.",
        { confirmPublication = false }, { confirmPublication = false; cloud.setSocialVisibility(true) })
}

@Composable
internal fun SocialAvatar(model: Any?, initial: String, size: Dp = 104.dp) {
    val context = LocalContext.current
    Box(Modifier.size(size).border(2.dp, PaceColors.Accent, CircleShape)
        .padding(5.dp).clip(CircleShape).background(PaceColors.SurfaceVariant),
        contentAlignment = Alignment.Center) {
        if (initial.isBlank()) Icon(Icons.Default.Person, null, Modifier.size(size * .4f), tint = PaceColors.Accent)
        else Text(initial.take(1).uppercase(), style = MaterialTheme.typography.headlineLarge, color = PaceColors.Accent)
        if (model != null) {
            // Signed URLs and private files must not linger in a separate image cache.
            val request = remember(model, context) {
                ImageRequest.Builder(context).data(model)
                    .diskCachePolicy(CachePolicy.DISABLED)
                    .memoryCachePolicy(CachePolicy.DISABLED).build()
            }
            AsyncImage(request, "Foto de perfil", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
fun ProfileEditor(state: ProfileUiState, viewModel: ProfileViewModel, padding: PaddingValues, blocked: Boolean) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val enabled = state.loaded && !state.saving && !state.storageError && !blocked
    Page("Mis datos de salud", "Tus medidas son privadas y se quedan en este teléfono.", padding) {
        if (!state.loaded || state.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.storageError) Notice("No se pudo abrir el perfil. Vuelve a abrir la app antes de editar.", true)
        SurfaceCard {
            Text("Mis medidas", style = MaterialTheme.typography.titleLarge)
            ProfileField("Peso (kg)", state.draft.weight, enabled, state.errors["weight"]) { viewModel.edit(state.draft.copy(weight = it)) }
            ProfileField("Estatura (cm)", state.draft.height, enabled, state.errors["height"]) { viewModel.edit(state.draft.copy(height = it)) }
        }
        SurfaceCard {
            Text("Información personal", style = MaterialTheme.typography.titleLarge)
            ProfileField("Edad (años)", state.draft.age, enabled, state.errors["age"], KeyboardType.Number) { viewModel.edit(state.draft.copy(age = it)) }
            Text("Sexo · opcional", style = MaterialTheme.typography.labelLarge)
            Choices(ProfileSex.entries, state.draft.sex, { it.label },
                { viewModel.edit(state.draft.copy(sex = it)) }, enabled)
        }
        Text("Aceptamos coma decimal. Los límites evitan errores de escritura; no son una evaluación médica.",
            style = MaterialTheme.typography.bodySmall)
        Button(onClick = viewModel::save, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.saving) "Guardando…" else "Guardar perfil")
        }
        state.profile?.let {
            Text("Último guardado: ${formatDate(it.updatedAt)}", style = MaterialTheme.typography.bodySmall)
            OutlinedButton({ confirmDelete = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text("Eliminar mi perfil") }
        }
    }
    if (confirmDelete) ConfirmDialog("¿Eliminar el perfil?", "Se elimina solo el perfil de salud de este teléfono.",
        { confirmDelete = false }, { confirmDelete = false; viewModel.delete() })
}

@Composable
private fun ProfileField(label: String, value: String, enabled: Boolean, error: String?,
    keyboard: KeyboardType = KeyboardType.Decimal, onChange: (String) -> Unit) {
    OutlinedTextField(value, { if (it.length <= 16) onChange(it) }, Modifier.fillMaxWidth(), label = { Text(label) },
        enabled = enabled, singleLine = true, isError = error != null,
        supportingText = if (error == null) null else ({ Text(error) }),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard))
}
