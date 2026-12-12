package com.example.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.example.ui.screens.CantorSimulatorScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GeminiAiScreen
import com.example.ui.screens.QrScannerScreen
import com.example.ui.screens.SumarioScreen
import com.example.ui.screens.TaxonomyScreen

sealed class Screen(val route: String, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    object Dashboard : Screen("dashboard", "Dashboard", Icons.Default.Dashboard)
    object Taxonomy : Screen("taxonomy", "Taxonomía", Icons.Default.GridOn)
    object Cantor : Screen("cantor", "Cantor", Icons.Default.Functions)
    object Sumario : Screen("sumario", "Sumario", Icons.Default.MenuBook)
    object AiAudit : Screen("ai_audit", "AI Auditor", Icons.Default.AutoAwesome)
    object QrScanner : Screen("qr_scanner", "QR Scanner", Icons.Default.Dashboard)
}

@Composable
fun NeuroBinAppNavigation() {
    val navController = rememberNavController()
    val items = listOf(
        Screen.Dashboard,
        Screen.Taxonomy,
        Screen.Cantor,
        Screen.Sumario,
        Screen.AiAudit
    )

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ) {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                items.forEach { screen ->
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = screen.title) },
                        label = { Text(screen.title) },
                        selected = currentRoute == screen.route,
                        onClick = {
                            if (currentRoute != screen.route) {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Dashboard.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Dashboard.route) {
                DashboardScreen(
                    onNavigateToQrScanner = { navController.navigate(Screen.QrScanner.route) },
                    onNavigateToAi = { navController.navigate(Screen.AiAudit.route) }
                )
            }
            composable(Screen.Taxonomy.route) {
                TaxonomyScreen()
            }
            composable(Screen.Cantor.route) {
                CantorSimulatorScreen()
            }
            composable(Screen.Sumario.route) {
                SumarioScreen()
            }
            composable(Screen.AiAudit.route) {
                GeminiAiScreen()
            }
            composable(Screen.QrScanner.route) {
                QrScannerScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
