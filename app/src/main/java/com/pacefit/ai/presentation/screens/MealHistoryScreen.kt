package com.pacefit.ai.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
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
import com.pacefit.ai.data.repository.asDomain
import com.pacefit.ai.domain.model.Meal
import com.pacefit.ai.presentation.theme.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealHistoryScreen(navController: NavController) {
    val context = LocalContext.current
    val app = context.applicationContext as PaceFitApp
    val repo = remember {
        NutritionRepository(app.database.foodDao(), app.database.mealDao(), app.database.mealItemDao())
    }
    var meals by remember { mutableStateOf<List<Meal>>(emptyList()) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        repo.observeMealEntities().collectLatest { entities ->
            val loaded = entities.map { entity ->
                val items = repo.itemsForMeal(entity.id)
                entity.asDomain(items)
            }
            meals = loaded
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(PaceBg)) {
        TopAppBar(
            title = { Text("Historial de comidas", color = PaceOnBg) },
            navigationIcon = {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.ArrowBack, null, tint = PaceOnBg)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = PaceBg)
        )

        if (meals.isEmpty()) {
            Text(
                "Sin comidas registradas aún.",
                color = PaceMuted,
                modifier = Modifier.padding(16.dp)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(meals, key = { it.id }) { meal ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PaceSurface),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(meal.category.name, color = PacePrimary, fontWeight = FontWeight.Bold)
                                IconButton(onClick = {
                                    scope.launch { repo.deleteMeal(meal.id) }
                                }) {
                                    Icon(Icons.Default.Delete, "Eliminar", tint = PaceAccent)
                                }
                            }
                            meal.items.forEach { item ->
                                val kcal = item.caloriesKcal?.let { "%.0f kcal".format(it) } ?: "N/D"
                                Text(
                                    "${item.foodName} · ${item.quantityGrams.toInt()} g · $kcal",
                                    color = PaceOnBg,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
