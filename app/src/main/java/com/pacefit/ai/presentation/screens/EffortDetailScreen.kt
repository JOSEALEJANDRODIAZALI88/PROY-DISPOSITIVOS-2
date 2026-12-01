package com.pacefit.ai.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.pacefit.ai.PaceFitApp
import com.pacefit.ai.data.local.SampleRoutes
import com.pacefit.ai.domain.model.EffortResult
import com.pacefit.ai.domain.usecase.EffortCalculator
import com.pacefit.ai.presentation.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EffortDetailScreen(routeId: String, navController: NavController) {
    val context = LocalContext.current
    val app = context.applicationContext as PaceFitApp
    var result by remember { mutableStateOf<EffortResult?>(null) }
    var loading by remember { mutableStateOf(true) }
    // mass from previous screen via default; for simplicity use 68
    val massKg = 68.0

    LaunchedEffect(routeId) {
        loading = true
        result = withContext(Dispatchers.Default) {
            val entity = app.database.sampleRouteDao().getById(routeId)
            val route = if (entity != null) {
                SampleRoutes.routes.find { it.id == routeId }
                    ?: SampleRoutes.routes.first()
            } else {
                SampleRoutes.routes.find { it.id == routeId } ?: SampleRoutes.routes.first()
            }
            EffortCalculator.calculate(
                routeId = route.id,
                routeName = route.name,
                points = route.points,
                massKg = massKg,
                movementType = route.movementType
            )
        }
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PaceBg)
    ) {
        TopAppBar(
            title = { Text(result?.routeName ?: "Detalle", color = PaceOnBg) },
            navigationIcon = {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = PaceOnBg)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = PaceBg)
        )

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                CircularProgressIndicator(color = PacePrimary)
            }
        } else {
            val r = result ?: return@Column
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                MetricCard("Distancia", "%.2f km".format(r.totalDistanceMeters / 1000))
                MetricCard("Desnivel +", "%.0f m".format(r.positiveElevationMeters))
                MetricCard("Desnivel −", "%.0f m".format(r.negativeElevationMeters))
                MetricCard("Pendiente media", "%.3f".format(r.averageSlope))
                MetricCard("Tiempo estimado (Tobler)", "%.0f min".format(r.estimatedTimeHours * 60))
                MetricCard("Energía estimada (Minetti)", "%.0f kcal".format(r.estimatedEnergyKcal))
                MetricCard("Tipo", r.movementType.name)

                Spacer(Modifier.height(8.dp))
                Text("Advertencias", color = PaceWarning, fontWeight = FontWeight.Bold)
                r.warnings.forEach { w ->
                    Text("• $w", color = PaceMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    "Estimación · no es medición clínica. Coeficientes de carrera no aplicados.",
                    color = PaceMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
fun MetricCard(label: String, value: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PaceSurface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = PaceMuted)
            Text(value, color = PaceOnBg, fontWeight = FontWeight.Bold)
        }
    }
}
