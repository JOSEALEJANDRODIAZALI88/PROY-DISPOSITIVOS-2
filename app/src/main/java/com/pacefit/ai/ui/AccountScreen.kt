package com.pacefit.ai.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import com.pacefit.ai.ui.components.PaceButton as Button
import com.pacefit.ai.ui.components.PaceOutlinedButton as OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pacefit.ai.R

@Composable
fun AccountScreen(cloud: CloudViewModel, unfinishedActivity: Boolean, blocked: Boolean = false, onErased: () -> Unit) {
    val state by cloud.state.collectAsStateWithLifecycle()
    val session by cloud.session.collectAsStateWithLifecycle()
    var create by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    // Passwords deliberately do not enter saved instance state or disk.
    var password by remember { mutableStateOf("") }
    var consent by rememberSaveable { mutableStateOf(false) }
    var delete by rememberSaveable { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf("") }
    var verify by rememberSaveable { mutableStateOf(false) }
    // Confirmation codes are credentials too; never put them in saved instance state.
    var emailCode by remember { mutableStateOf("") }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(session?.userId) {
        password = ""; consent = false; emailCode = ""
        if (session != null) verify = false
    }
    LaunchedEffect(state.verificationEmail) {
        state.verificationEmail?.let { email = it; verify = true; password = "" }
    }
    Page("") {
        if (!cloud.configured) {
            Notice("Servidor sin conectar", true)
            Text("Puedes seguir usando las actividades y los registros privados sin cuenta.")
        }
        if (state.busy || !state.loaded) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.error?.let {
            Notice(it, true)
            if (state.recoveryNeeded) TextButton({ cloud.retryRecovery(onErased) }, enabled = !state.busy && !blocked) { Text("Reintentar recuperación") }
        }
        val enabled = cloud.configured && state.loaded && !state.busy && !blocked
        if (session == null) {
            Image(painterResource(R.drawable.pacefit_brand), "PaceFit AI",
                Modifier.align(Alignment.CenterHorizontally).size(104.dp).clip(RoundedCornerShape(24.dp)))
            SurfaceCard {
                OutlinedTextField(email, { email = it.take(254) }, Modifier.fillMaxWidth(), label = { Text("Correo electrónico") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true, enabled = enabled)
                if (verify) {
                    Notice("Revisa Recibidos o Spam e introduce el código de tu correo.")
                    OutlinedTextField(emailCode, { emailCode = it.filter { char -> char in '0'..'9' }.take(8) },
                        Modifier.fillMaxWidth(), label = { Text("Código de confirmación") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(), singleLine = true, enabled = enabled)
                    Button({ cloud.verifyEmail(email, emailCode) },
                        enabled = enabled && emailCode.length in setOf(6, 8) && email.contains('@'),
                        modifier = Modifier.fillMaxWidth()) { Text("Confirmar mi correo") }
                    OutlinedButton({ cloud.resendConfirmation(email) }, modifier = Modifier.fillMaxWidth(),
                        enabled = enabled && email.contains('@')) { Text("Solicitar otro código") }
                    TextButton({ verify = false; create = false; emailCode = "" }, enabled = enabled) { Text("Volver a iniciar sesión") }
                } else {
                    OutlinedTextField(password, { password = it.take(128) }, Modifier.fillMaxWidth(), label = { Text("Contraseña") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = PasswordVisualTransformation(), singleLine = true, enabled = enabled)
                    if (create) {
                        CheckLine(consent, { consent = it }, "Acepto crear una cuenta para participar en la comunidad. Mi perfil solo será público si lo activo.", enabled)
                        Text("Usa al menos 10 caracteres. Recibirás un código para confirmar tu correo.", style = MaterialTheme.typography.bodySmall)
                    }
                    Button({ cloud.signIn(email, password, create, consent) },
                        enabled = enabled && (!create || consent),
                        modifier = Modifier.fillMaxWidth()) { Text(if (create) "Crear mi cuenta" else "Iniciar sesión") }
                    TextButton({ create = !create; password = ""; consent = false }, enabled = enabled) {
                        Text(if (create) "Ya tengo cuenta" else "Crear cuenta")
                    }
                    TextButton({ verify = true; password = ""; emailCode = "" }, enabled = enabled) {
                        Text("Ya tengo un código de confirmación")
                    }
                }
            }
        } else {
            SurfaceCard {
                Text("Correo electrónico", style = MaterialTheme.typography.labelLarge)
                Text(session!!.email, style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton({ cloud.logout() }, enabled = enabled) { Text("Cerrar sesión en todos los dispositivos") }
            HorizontalDivider()
            TextButton({ showDelete = !showDelete }, enabled = enabled) { Text(if (showDelete) "Ocultar eliminación de cuenta" else "Quiero eliminar mi cuenta") }
            if (showDelete) {
                Notice("Se eliminarán cuenta, publicaciones, fotos remotas y los datos locales de esta instalación. Las fotos originales no se borran. La retención de respaldos del proveedor tiene una aceptación separada.")
                if (unfinishedActivity) Text("Finaliza la actividad antes de eliminar la cuenta.")
                OutlinedButton({ delete = true }, enabled = enabled && !unfinishedActivity) { Text("Eliminar mi cuenta") }
            }
        }
    }
    if (delete) AlertDialog(onDismissRequest = { if (!state.busy) delete = false },
        title = { Text("Eliminación definitiva") },
        text = {
            Column {
                Text("Escribe ELIMINAR. No se puede deshacer. Requiere conexión; si falla, no se mostrará como completado.")
                OutlinedTextField(confirmation, { confirmation = it.take(8) }, label = { Text("ELIMINAR") }, enabled = !state.busy)
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton({
            cloud.deleteAccount(confirmation) { delete = false; confirmation = ""; onErased() }
        }, enabled = confirmation == "ELIMINAR" && !state.busy) { Text(if (state.busy) "Eliminando…" else "Eliminar definitivamente") } },
        dismissButton = { TextButton({ delete = false }, enabled = !state.busy) { Text("Cancelar") } })
}
