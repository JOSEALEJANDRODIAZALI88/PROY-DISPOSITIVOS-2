package com.pacefit.ai.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import com.pacefit.ai.ui.components.PaceFilterChip as FilterChip
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pacefit.ai.domain.ProfileSex
import com.pacefit.ai.ui.theme.PaceColors

@Composable
fun ProfileOverview(state: ProfileUiState, email: String?, health: () -> Unit, account: () -> Unit,
    settings: () -> Unit, privacy: () -> Unit) {
    Page("Mi perfil", "Tu cuenta, tus medidas privadas y tus ajustes.") {
        MenuCard(Icons.Default.AccountCircle, "Mi cuenta",
            email ?: "Inicia sesión para publicar en tu ciudad", account)
        SectionTitle("Tus datos de salud")
        SurfaceCard {
            val profile = state.profile
            if (profile == null) {
                Text("Aún no has guardado medidas.", style = MaterialTheme.typography.titleMedium)
                Text("Son privadas y se quedan en este teléfono. No necesitas una cuenta.",
                    style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                Button(health, Modifier.fillMaxWidth()) { Text("Crear mi perfil") }
            } else {
                MetricGrid(listOf(
                    "${decimal(profile.weightKg)} kg" to "Peso",
                    "${decimal(profile.heightCm)} cm" to "Estatura",
                    "${profile.age} años" to "Edad"))
                Text("Solo en este teléfono · actualizado ${formatDate(profile.updatedAt)}",
                    style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
                OutlinedButton(health, Modifier.fillMaxWidth()) { Text("Editar mis datos") }
            }
        }
        SectionTitle("Ajustes y privacidad")
        GroupCard {
            GroupRow(Icons.Default.Shield, "Privacidad y datos",
                "Qué compartes, qué puedes borrar y qué no sale del teléfono", privacy)
            HorizontalDivider(color = PaceColors.Outline)
            GroupRow(Icons.Default.Settings, "Ajustes", "Idioma, datos avanzados y visor SQLite", settings)
        }
        Text("PaceFit orienta tu actividad; no diagnostica ni sustituye a un profesional sanitario.",
            style = MaterialTheme.typography.bodySmall, color = PaceColors.Muted)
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
