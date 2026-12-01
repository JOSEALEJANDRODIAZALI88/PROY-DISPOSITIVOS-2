package com.pacefit.ai.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pacefit.ai.PaceFitApp
import com.pacefit.ai.domain.model.AiGatewayConfig
import com.pacefit.ai.presentation.theme.*

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as PaceFitApp
    var demoMode by remember { mutableStateOf(app.gatewayConfig.useDemoMode) }
    var baseUrl by remember { mutableStateOf(app.gatewayConfig.baseUrl) }
    var anonKey by remember { mutableStateOf(app.gatewayConfig.anonKey) }
    var saved by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PaceBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Ajustes y estado", style = MaterialTheme.typography.headlineMedium, color = PaceOnBg)
        Spacer(Modifier.height(12.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = PaceSurface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("Gateway de IA (PF-012)", color = PacePrimary, fontWeight = FontWeight.Bold)
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Text("Modo demostración local", color = PaceOnBg)
                    Switch(
                        checked = demoMode,
                        onCheckedChange = { demoMode = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = PacePrimary)
                    )
                }
                if (!demoMode) {
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("URL Supabase (https://xxx.supabase.co)") },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    )
                    OutlinedTextField(
                        value = anonKey,
                        onValueChange = { anonKey = it },
                        label = { Text("Anon key (pública)") },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    )
                    Text(
                        "La clave del modelo (Gemini u otro) NUNCA va en el APK. Solo vive en el Edge Function.",
                        color = PaceWarning,
                        fontSize = 11.sp
                    )
                }
                Button(
                    onClick = {
                        app.updateGatewayConfig(
                            AiGatewayConfig(
                                baseUrl = baseUrl.trim(),
                                anonKey = anonKey.trim(),
                                useDemoMode = demoMode
                            )
                        )
                        saved = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PacePrimary),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Guardar configuración", color = PaceBg, fontWeight = FontWeight.Bold)
                }
                if (saved) {
                    Text("Configuración aplicada en esta sesión.", color = PaceSuccess, fontSize = 12.sp)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = PaceSurface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("Tickets implementados", color = PaceOnBg, fontWeight = FontWeight.Bold)
                Text("• PF-004 Pendiente y esfuerzo (Tobler + Minetti caminar)", color = PaceMuted, fontSize = 12.sp)
                Text("• PF-008 Comidas y alimentos (Room + catálogo local)", color = PaceMuted, fontSize = 12.sp)
                Text("• PF-012 Gateway y asesor (demo + contrato real)", color = PaceMuted, fontSize = 12.sp)
                Text("• PF-020 Validación y entrega (pruebas + docs)", color = PaceMuted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Mínimo SDK 26 · Compose · Room · sin secretos en cliente",
                    color = PaceAccent,
                    fontSize = 11.sp
                )
            }
        }
    }
}
