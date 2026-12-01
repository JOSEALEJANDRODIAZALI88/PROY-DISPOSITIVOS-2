package com.pacefit.ai.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pacefit.ai.PaceFitApp
import com.pacefit.ai.data.repository.NutritionRepository
import com.pacefit.ai.domain.model.FoodItem
import com.pacefit.ai.domain.model.MealCategory
import com.pacefit.ai.presentation.theme.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMealScreen(navController: NavController) {
    val context = LocalContext.current
    val app = context.applicationContext as PaceFitApp
    val repo = remember {
        NutritionRepository(app.database.foodDao(), app.database.mealDao(), app.database.mealItemDao())
    }
    var foods by remember { mutableStateOf<List<FoodItem>>(emptyList()) }
    var selected by remember { mutableStateOf<FoodItem?>(null) }
    var grams by remember { mutableStateOf("100") }
    var category by remember { mutableStateOf(MealCategory.LUNCH) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        foods = repo.observeFoods().first()
    }

    Column(modifier = Modifier.fillMaxSize().background(PaceBg)) {
        TopAppBar(
            title = { Text("Añadir comida", color = PaceOnBg) },
            navigationIcon = {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.ArrowBack, null, tint = PaceOnBg)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = PaceBg)
        )
        Column(Modifier.padding(16.dp)) {
            Text("Categoría", color = PaceMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MealCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.name) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = grams,
                onValueChange = { grams = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("Cantidad (g)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Text("Selecciona un alimento", color = PaceOnBg, fontWeight = FontWeight.Bold)

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(foods.take(40)) { food ->
                    val isSel = selected?.id == food.id
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSel) PaceSurface2 else PaceSurface
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { selected = food }
                    ) {
                        Text(
                            food.name,
                            color = if (isSel) PacePrimary else PaceOnBg,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            message?.let {
                Text(it, color = PaceSuccess, modifier = Modifier.padding(vertical = 4.dp))
            }

            Button(
                onClick = {
                    val food = selected
                    val g = grams.toDoubleOrNull()
                    if (food == null || g == null || g <= 0) {
                        message = "Selecciona alimento y cantidad válida"
                        return@Button
                    }
                    scope.launch {
                        repo.saveMeal(
                            category = category,
                            dateEpochDay = NutritionRepository.todayEpochDay(),
                            notes = null,
                            items = listOf(food to g)
                        )
                        message = "Comida guardada localmente"
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PacePrimary),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Guardar", color = PaceBg, fontWeight = FontWeight.Bold)
            }
        }
    }
}
