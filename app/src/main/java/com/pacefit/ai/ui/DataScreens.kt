package com.pacefit.ai.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.*
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pacefit.ai.BuildConfig
import com.pacefit.ai.data.PhotoAiPreference

internal const val AutoPhotoAiDescription = "Si lo autorizas, las nuevas fotos que elijas para recogidas y avisos se envían a Gemini para sugerir una categoría. Se envía solo la imagen, sin metadatos, ubicación, salud ni recorridos."

@Composable
fun SettingsScreen(local: LocalViewModel, privacy: () -> Unit, unfinished: Boolean) {
    val state by local.state.collectAsStateWithLifecycle()
    val canEdit = state.loaded && !state.busy && !unfinished && !state.storageError
    Page("") {
        MenuCard(Icons.Outlined.Lock, "Privacidad y datos", "Permisos, datos privados y eliminación", privacy)
        SurfaceCard {
            Text("Detección de transporte", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(state.windowDraft, { if (it.length <= 3) local.editWindow(it) },
                Modifier.fillMaxWidth(), label = { Text("Ventana de detección (15–120 segundos)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                enabled = canEdit, singleLine = true)
            OutlinedButton(local::saveWindow, modifier = Modifier.fillMaxWidth(), enabled = canEdit) {
                Text("Guardar ventana")
            }
            Text(if (unfinished) "Finaliza la actividad para cambiar esta opción."
                else "Los cambios se aplican a la siguiente actividad.")
        }
        Text("PaceFit ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall)
        Text("Herramienta de orientación; no es un dispositivo médico.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun PrivacyScreen(local: LocalViewModel, cloud: CloudViewModel, erase: () -> Unit) {
    val state by local.state.collectAsStateWithLifecycle()
    val session by cloud.session.collectAsStateWithLifecycle()
    val accountId = session?.userId
    Page("") {
        SurfaceCard {
            Text("Solo en tu teléfono", style = MaterialTheme.typography.titleLarge)
            Text("Tu salud y tus recorridos se quedan en tu teléfono.")
            Text("El GPS solo se usa para las funciones que eliges. Mirar tu ubicación no inicia una grabación.")
        }
        SurfaceCard {
            Text("Compartir es opcional", style = MaterialTheme.typography.titleLarge)
            Text("Las fotos y ubicaciones solo se publican cuando lo confirmas.")
            Text("El mapa consulta OpenStreetMap: el proveedor recibe tu IP y el área visible.")
        }
        if (cloud.configured) SurfaceCard {
            Text("Sugerencias automáticas con IA", style = MaterialTheme.typography.titleLarge)
            Text(AutoPhotoAiDescription)
            if (accountId == null) Text("Inicia sesión para cambiar esta preferencia.")
            else CheckLine(state.cityPreferences.photoAi[accountId] == true, {
                local.saveCityPreferences(false, PhotoAiPreference(accountId, it))
            }, "Autorizar sugerencias automáticas", enabled = state.loaded && !state.busy && !state.storageError)
        }
        MenuCard(Icons.Outlined.Storage, "Borrar datos del teléfono", "No elimina tu cuenta ni publicaciones", erase)
    }
}

@Composable
fun LocalEraseScreen(state: LocalUiState, local: LocalViewModel, blocked: Boolean, onErased: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    Page("") {
        Notice("Esta acción elimina salud, recorridos, recogidas, avisos, fotos privadas y ajustes de esta instalación.", true)
        Text("Tu cuenta y las publicaciones compartidas se conservan. Tampoco se borran las fotos originales que seleccionaste.")
        if (blocked) Text("Finaliza la actividad y espera a que termine la operación actual.")
        OutlinedButton({ confirm = true }, enabled = state.loaded && !state.busy && !state.storageError && !blocked) {
            Text("Borrar datos de este teléfono")
        }
    }
    if (confirm) ConfirmDialog("¿Borrar los datos de este teléfono?", "Esta acción no se puede deshacer. La cuenta remota se conserva.",
        { confirm = false }, { confirm = false; local.eraseAll(onErased) })
}
