package com.pacefit.ai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pacefit.ai.domain.ProfileSex
import com.pacefit.ai.ui.components.PaceButton
import com.pacefit.ai.ui.components.PaceFilterChip
import com.pacefit.ai.ui.components.PaceOutlinedButton
import com.pacefit.ai.ui.theme.PaceColors
import com.pacefit.ai.ui.theme.PaceFitTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val PageBgBrush = Brush.verticalGradient(
    listOf(Color(0xFF211116), PaceColors.Background),
    endY = 650f,
)
private val CardBgBrush = Brush.linearGradient(listOf(Color(0xFF261A1E), Color(0xFF1A1417)))
private val HeroBgBrush = Brush.linearGradient(
    listOf(Color(0xFF8D2D35), Color(0xFF4C202A), Color(0xFF28161C)),
)

@Composable
fun PaceFitRoot(viewModel: ProfileViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.dismissMessage()
        }
    }
    PaceFitTheme {
        Scaffold(
            containerColor = PaceColors.Background,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                NavigationBar(containerColor = PaceColors.Surface, tonalElevation = 0.dp) {
                    listOf("Inicio", "Mi perfil", "Tickets", "Integrante 3").forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = { Text(listOf("01", "02", "03", "04")[index], fontWeight = FontWeight.Bold) },
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = PaceColors.Apricot,
                                selectedTextColor = PaceColors.Apricot,
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                unselectedIconColor = PaceColors.Muted,
                                unselectedTextColor = PaceColors.Muted,
                            ),
                        )
                    }
                }
            },
        ) { padding ->
            when (tab) {
                0 -> Home(state, padding) { tab = 1 }
                1 -> ProfileEditor(state, viewModel, padding)
                2 -> Roadmap(padding)
                else -> Integrante3Screen(requireNotNull(viewModel.modulesDao), state.profile, padding)
            }
        }
    }
}

@Composable
private fun Home(state: ProfileUiState, padding: PaddingValues, openProfile: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(PageBgBrush)
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Header("PACEFIT AI", "Tu ritmo. Tu altura.")
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .background(HeroBgBrush, MaterialTheme.shapes.large),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, Color(0xFF8D4145)),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("HECHO PARA LA PAZ Y EL ALTO", color = PaceColors.Apricot, style = MaterialTheme.typography.labelLarge)
                Text("Tu salud.\nEn tu teléfono.", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Perfil privado, editable y disponible sin internet.",
                    color = Color(0xFFF1BDB8),
                    style = MaterialTheme.typography.bodyMedium,
                )
                PaceButton(onClick = openProfile, enabled = state.loaded, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.profile == null) "Crear mi perfil" else "Editar mi perfil")
                }
            }
        }
        if (!state.loaded && !state.storageError) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.profile?.let { profile ->
            InfoCard("Tu perfil local", "${profile.weightKg} kg  ·  ${profile.heightCm} cm  ·  ${profile.age} años\n${profile.sex.label}")
        }
        if (state.storageError) InfoCard("Almacenamiento no disponible", "Cierra y vuelve a abrir la aplicación. No sobrescribiremos tu perfil.")
        InfoCard("Privado desde el primer ticket", "Tus medidas y registros de salud permanecen únicamente en este teléfono.")
        InfoCard("Módulo Integrante 3 activo", "Hidratación, UV y altitud en vivo, rutas con mapa OpenStreetMap, lugares guardados, comunidad y catálogo de parámetros.")
        Text("Herramienta de orientación, no un dispositivo médico.", color = PaceColors.Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ProfileEditor(state: ProfileUiState, viewModel: ProfileViewModel, padding: PaddingValues) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val enabled = state.loaded && !state.saving && !state.storageError
    Column(
        Modifier
            .fillMaxSize()
            .background(PageBgBrush)
            .padding(padding)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Header("MI PERFIL", "Solo tú tienes acceso.")
        Text("El perfil se guarda en este teléfono. Puedes modificarlo o eliminarlo cuando quieras.", color = PaceColors.Muted)
        if (!state.loaded && !state.storageError) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.storageError) InfoCard("No se pudo abrir el perfil", "Cierra y vuelve a abrir la app antes de editar.")
        ProfileField(
            label = "Peso (kg)", value = state.draft.weight, enabled = enabled,
            error = state.errors["weight"],
        ) { viewModel.edit(state.draft.copy(weight = it)) }
        ProfileField(
            label = "Estatura (cm)", value = state.draft.height, enabled = enabled,
            error = state.errors["height"],
        ) { viewModel.edit(state.draft.copy(height = it)) }
        ProfileField(
            label = "Edad (años)", value = state.draft.age, enabled = enabled,
            error = state.errors["age"], keyboard = KeyboardType.Number,
        ) { viewModel.edit(state.draft.copy(age = it)) }
        Text("Sexo · opcional", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ProfileSex.entries.forEach { sex ->
                PaceFilterChip(
                    selected = state.draft.sex == sex,
                    onClick = { viewModel.edit(state.draft.copy(sex = sex)) },
                    enabled = enabled,
                    label = { Text(sex.label) },
                )
            }
        }
        Text("Los rangos del formulario evitan errores de escritura; no son rangos clínicos ni una evaluación de salud.", color = PaceColors.Muted, style = MaterialTheme.typography.bodySmall)
        PaceButton(onClick = viewModel::save, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.saving) "Guardando…" else "Guardar perfil")
        }
        state.profile?.let { profile ->
            val updated = remember(profile.updatedAt) {
                DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault())
                    .format(Instant.ofEpochMilli(profile.updatedAt))
            }
            Text("Último guardado: $updated", color = PaceColors.Muted, style = MaterialTheme.typography.bodySmall)
            PaceOutlinedButton(onClick = { confirmDelete = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text("Eliminar mi perfil", color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar el perfil?") },
            text = { Text("Se eliminará el perfil guardado en esta aplicación. No podrás recuperarlo desde la app.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; viewModel.delete() }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun ProfileField(
    label: String,
    value: String,
    enabled: Boolean,
    error: String?,
    keyboard: KeyboardType = KeyboardType.Decimal,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 16) onChange(it) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        isError = error != null,
        supportingText = if (error != null) { { Text(error) } } else null,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = RoundedCornerShape(13.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PaceColors.Apricot,
            unfocusedBorderColor = PaceColors.InteractiveOutline,
            focusedContainerColor = Color(0xFF171115),
            unfocusedContainerColor = Color(0xFF171115),
            focusedLabelColor = PaceColors.Apricot,
            unfocusedLabelColor = PaceColors.Muted,
            cursorColor = PaceColors.Coral,
        ),
    )
}

@Composable
private fun Roadmap(padding: PaddingValues) {
    Column(
        Modifier
            .fillMaxSize()
            .background(PageBgBrush)
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Header("PASO A PASO", "Tickets verificables.")
        InfoCard("Integrante 3 · Implementado", "PF-002 (Parámetros), PF-005 (Altitud, hidratación y UV), PF-013 (Comunidad) y PF-018 (Rutas de menor esfuerzo con mapa OSM).")
        Text("Resumen del backlog completo:", color = PaceColors.Muted)
        listOf(
            "PF-001 · Base y perfil" to "Base Android, tema PaceFit y perfil local con Room.",
            "PF-002 · Parámetros y fuentes" to "Catálogo trazable; supuestos y límites explícitos.",
            "PF-003 · GPS y actividad" to "Rutas, servicio en primer plano, barómetro y pasos.",
            "PF-004 / 005 · Esfuerzo y altitud" to "Tobler, Minetti, agua, electrolitos, calorías y UV.",
            "PF-006 / 007 · Banda y transporte" to "Pulso BLE y tramos de vehículo.",
            "PF-008 / 009 · Alimentación" to "Alimentos locales y comidas; confirmación de fotos.",
            "PF-010 / 011 · Cuenta y seguridad" to "Supabase, RLS, consentimiento y borrado.",
            "PF-012 · Asesor de IA" to "Gateway, límite por usuario y memoria de siete días.",
            "PF-013 / 014 · Comunidad" to "Corredores, solicitudes, chat, bloqueo y zonas.",
            "PF-015 · Ciudad" to "Plogging, fotos y reportes en el mapa.",
            "PF-016 / 017 · Reportes y aclimatación" to "PDF sin internet y semáforo orientativo.",
            "PF-018 / 019 · Rutas creativas" to "Menor esfuerzo con mapa y dibujo GPS.",
            "PF-020 · Verificación" to "Pruebas en dispositivos y entrega beta integrada.",
        ).forEach { (title, body) -> InfoCard(title, body) }
    }
}

@Composable
private fun Header(kicker: String, title: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(kicker, color = PaceColors.Apricot, style = MaterialTheme.typography.labelLarge)
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardBgBrush, MaterialTheme.shapes.large),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, PaceColors.Outline),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
            Text(body, color = PaceColors.Muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}