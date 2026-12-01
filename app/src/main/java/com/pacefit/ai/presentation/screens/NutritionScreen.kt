package com.pacefit.ai.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.pacefit.ai.PaceFitApp
import com.pacefit.ai.data.repository.NutritionRepository
import com.pacefit.ai.domain.model.FoodItem
import com.pacefit.ai.presentation.theme.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun NutritionScreen(navController: NavController) {
    val context = LocalContext.current
    val app = context.applicationContext as PaceFitApp
    val repo = remember {
        NutritionRepository(app.database.foodDao(), app.database.mealDao(), app.database.mealItemDao())
    }
    var foods by remember { mutableStateOf<List<FoodItem>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(query) {
        if (query.isBlank()) {
            repo.observeFoods().collectLatest { foods = it }
        } else {
            repo.searchFoods(query).collectLatest { foods = it }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PaceBg)
            .padding(16.dp)
    ) {
        Text("Nutrición local", style = MaterialTheme.typography.headlineMedium, color = PaceOnBg)
        Text("Catálogo con fuentes · Room · sin internet", color = PaceMuted, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { navController.navigate("nutrition/add") },
                colors = ButtonDefaults.buttonColors(containerColor = PacePrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(4.dp))
                Text("Añadir comida", color = PaceBg, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { navController.navigate("nutrition/history") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.History, null, tint = PaceAccent)
                Spacer(Modifier.width(4.dp))
                Text("Historial", color = PaceAccent)
            }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Buscar alimento") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PacePrimary,
                unfocusedBorderColor = PaceOutline
            )
        )
        Spacer(Modifier.height(8.dp))
        Text("${foods.size} alimentos en catálogo", color = PaceMuted, fontSize = 11.sp)

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
            items(foods) { food ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = PaceSurface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(food.name, color = PaceOnBg, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${food.category} · ${food.portionSizeGrams.toInt()} ${food.unit}",
                            color = PaceMuted,
                            fontSize = 12.sp
                        )
                        val kcal = food.caloriesKcal?.let { "%.0f kcal".format(it) } ?: "kcal N/D"
                        val p = food.proteinG?.let { "P %.1fg".format(it) } ?: "P N/D"
                        val c = food.carbsG?.let { "C %.1fg".format(it) } ?: "C N/D"
                        val f = food.fatG?.let { "G %.1fg".format(it) } ?: "G N/D"
                        Text("$kcal · $p · $c · $f", color = PaceAccent, fontSize = 11.sp)
                        Text("Fuente: ${food.source}", color = PaceMuted, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}
