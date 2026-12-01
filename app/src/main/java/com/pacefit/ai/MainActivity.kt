package com.pacefit.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pacefit.ai.presentation.screens.*
import com.pacefit.ai.presentation.theme.PaceFitTheme

sealed class Screen(val route: String, val label: String, val icon: ImageVector) {
    data object Home : Screen("home", "Inicio", Icons.Default.Home)
    data object Effort : Screen("effort", "Esfuerzo", Icons.Default.Terrain)
    data object Nutrition : Screen("nutrition", "Nutrición", Icons.Default.Restaurant)
    data object Coach : Screen("coach", "Asesor IA", Icons.Default.AutoAwesome)
    data object Settings : Screen("settings", "Ajustes", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PaceFitTheme {
                PaceFitNav()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaceFitNav() {
    val navController = rememberNavController()
    val items = listOf(Screen.Home, Screen.Effort, Screen.Nutrition, Screen.Coach, Screen.Settings)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = com.pacefit.ai.presentation.theme.PaceSurface
            ) {
                items.forEach { screen ->
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = screen.label) },
                        label = { Text(screen.label) },
                        selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                        onClick = {
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = com.pacefit.ai.presentation.theme.PacePrimary,
                            selectedTextColor = com.pacefit.ai.presentation.theme.PacePrimary,
                            indicatorColor = com.pacefit.ai.presentation.theme.PaceSurface2
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Home.route) { HomeScreen(navController) }
            composable(Screen.Effort.route) { EffortScreen(navController) }
            composable("effort/detail/{routeId}") { backStack ->
                val id = backStack.arguments?.getString("routeId") ?: return@composable
                EffortDetailScreen(routeId = id, navController = navController)
            }
            composable("effort/compare") { CompareRoutesScreen(navController) }
            composable(Screen.Nutrition.route) { NutritionScreen(navController) }
            composable("nutrition/add") { AddMealScreen(navController) }
            composable("nutrition/history") { MealHistoryScreen(navController) }
            composable(Screen.Coach.route) { CoachScreen() }
            composable(Screen.Settings.route) { SettingsScreen() }
        }
    }
}
