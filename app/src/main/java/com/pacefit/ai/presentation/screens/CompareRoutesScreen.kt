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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.pacefit.ai.data.local.SampleRoutes
import com.pacefit.ai.domain.usecase.EffortCalculator
import com.pacefit.ai.presentation.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareRoutesScreen(navController: NavController) {
    val massKg = 68.0
    val flat = SampleRoutes.routes.find { it.id == "flat_demo" }!!
    val uphill = SampleRoutes.routes.find { it.id == "uphill_demo" }!!

    val resultFlat = remember {
        EffortCalculator.calculate(flat.id, flat.name, flat.points, massKg)
    }
    val resultUp = remember {
        EffortCalculator.calculate(uphill.id, uphill.name, uphill.points, massKg)
    }
    val comparison = remember {
        EffortCalculator.compare(resultFlat, resultUp)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PaceBg)
    ) {
        TopAppBar(
            title = { Text("Comparar rutas", color = PaceOnBg) },
            navigationIcon = {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.ArrowBack, null, tint = PaceOnBg)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = PaceBg)
        )
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("Ruta plana vs subida (mismo peso 68 kg)", color = PaceMuted, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))

            CompareRow("Distancia", "%.2f km".format(resultFlat.totalDistanceMeters / 1000),
                "%.2f km".format(resultUp.totalDistanceMeters / 1000))
            CompareRow("Desnivel +", "%.0f m".format(resultFlat.positiveElevationMeters),
                "%.0f m".format(resultUp.positiveElevationMeters))
            CompareRow("Energía", "%.0f kcal".format(resultFlat.estimatedEnergyKcal),
                "%.0f kcal".format(resultUp.estimatedEnergyKcal))
            CompareRow("Tiempo est.", "%.0f min".format(resultFlat.estimatedTimeHours * 60),
                "%.0f min".format(resultUp.estimatedTimeHours * 60))

            Spacer(Modifier.height(16.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = PaceSurface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("Diferencia de energía", color = PaceAccent, fontWeight = FontWeight.Bold)
                    Text(
                        "+%.0f kcal en la subida respecto a la ruta plana".format(comparison.energyDifferenceKcal),
                        color = PaceOnBg,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    Text(
                        "Una subida comparable debe reflejar mayor esfuerzo energético. " +
                                "Esto valida el modelo de Minetti para caminar.",
                        color = PaceMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompareRow(label: String, a: String, b: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PaceSurface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = PaceMuted, modifier = Modifier.weight(1f))
            Text(a, color = PaceOnBg, modifier = Modifier.weight(1f))
            Text(b, color = PacePrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }
    }
}
