package com.pacefit.ai.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.pacefit.ai.PaceFitApp
import com.pacefit.ai.data.local.SampleRoutes
import com.pacefit.ai.domain.model.SampleRoute
import com.pacefit.ai.presentation.theme.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun EffortScreen(navController: NavController) {
    val context = LocalContext.current
    val app = context.applicationContext as PaceFitApp
    var routes by remember { mutableStateOf<List<SampleRoute>>(emptyList()) }
    var massKg by remember { mutableStateOf("68") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        scope.launch {
            val entities = app.database.sampleRouteDao().observeAll().first()
            routes = if (entities.isEmpty()) {
                SampleRoutes.routes
            } else {
                entities.map {
                    SampleRoute(
                        id = it.id,
                        name = it.name,
                        description = it.description,
                        points = SampleRoutes.parsePoints(it.pointsJson),
                        movementType = try {
                            com.pacefit.ai.domain.model.MovementType.valueOf(it.movementType)
                        } catch (e: Exception) {
                            com.pacefit.ai.domain.model.MovementType.WALKING
                        }
                    )
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PaceBg)
            .padding(16.dp)
    ) {
        Text("Pendiente y esfuerzo", style = MaterialTheme.typography.headlineMedium, color = PaceOnBg)
        Text(
            "Tobler (tiempo) · Minetti caminar (energía) · estimaciones",
            color = PaceMuted,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = massKg,
            onValueChange = { massKg = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
            label = { Text("Peso corporal (kg)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PacePrimary,
                unfocusedBorderColor = PaceOutline,
                focusedLabelColor = PacePrimary,
                cursorColor = PacePrimary
            )
        )
        Spacer(Modifier.height(8.dp))

        Button(
            onClick = { navController.navigate("effort/compare") },
            colors = ButtonDefaults.buttonColors(containerColor = PacePrimary),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Default.CompareArrows, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Comparar rutas", color = PaceBg, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(12.dp))
        Text("Rutas de prueba", color = PaceOnBg, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(routes) { route ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = PaceSurface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            navController.navigate("effort/detail/${route.id}")
                        }
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(route.name, color = PaceOnBg, fontWeight = FontWeight.SemiBold)
                        Text(route.description, color = PaceMuted, fontSize = 12.sp)
                        Text(
                            "${route.points.size} puntos · ${route.movementType}",
                            color = PaceAccent,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
