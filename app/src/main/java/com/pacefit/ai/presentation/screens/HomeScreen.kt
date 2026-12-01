package com.pacefit.ai.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.pacefit.ai.Screen
import com.pacefit.ai.presentation.theme.*

@Composable
fun HomeScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PaceBg)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("PACEFIT", style = MaterialTheme.typography.labelLarge, color = PaceMuted)
        Text(
            "PaceFit AI",
            style = MaterialTheme.typography.headlineLarge,
            color = PaceOnBg
        )
        Text(
            "Orientación de esfuerzo y nutrición para La Paz",
            style = MaterialTheme.typography.bodyMedium,
            color = PaceMuted
        )
        Spacer(Modifier.height(20.dp))

        // Hero card
        Card(
            colors = CardDefaults.cardColors(containerColor = PaceSurface),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Módulos activos", color = PaceAccent, fontSize = 12.sp)
                Text(
                    "PF-004 · PF-008 · PF-012 · PF-020",
                    color = PaceOnBg,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    "Pendiente y esfuerzo · Comidas · Gateway IA · Validación",
                    color = PaceMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Accesos", color = PaceOnBg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))

        ModuleCard(
            icon = Icons.Default.Terrain,
            title = "Pendiente y esfuerzo",
            subtitle = "Tobler · Minetti · comparación de rutas",
            onClick = { navController.navigate(Screen.Effort.route) }
        )
        ModuleCard(
            icon = Icons.Default.Restaurant,
            title = "Nutrición local",
            subtitle = "Alimentos bolivianos · registro · historial",
            onClick = { navController.navigate(Screen.Nutrition.route) }
        )
        ModuleCard(
            icon = Icons.Default.AutoAwesome,
            title = "Asesor IA",
            subtitle = "Gateway seguro · memoria 7 días · modo demo",
            onClick = { navController.navigate(Screen.Coach.route) }
        )
        ModuleCard(
            icon = Icons.Default.Settings,
            title = "Ajustes y estado",
            subtitle = "Modo demo / real · información del sistema",
            onClick = { navController.navigate(Screen.Settings.route) }
        )

        Spacer(Modifier.height(16.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = PaceSurface2),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("Aviso importante", color = PaceWarning, fontWeight = FontWeight.Bold)
                Text(
                    "PaceFit AI es una herramienta de orientación. " +
                            "No es un dispositivo médico ni sustituye consejo profesional. " +
                            "Los resultados de esfuerzo y nutrición son estimaciones.",
                    color = PaceMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ModuleCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PaceSurface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = PacePrimary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = PaceOnBg, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = PaceMuted, fontSize = 12.sp)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = PaceMuted)
        }
    }
}
