package com.example.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.example.auth.signOut
import com.example.data.AuditRunRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CantorSimulatorScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.KumiGeminiConsoleScreen
import com.example.ui.screens.QrScannerScreen
import com.example.ui.screens.SumarioScreen
import com.example.ui.screens.TaxonomyScreen
import com.example.ui.viewmodel.KumiGeminiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Dashboard : Screen("dashboard", "Panel", Icons.Default.Dashboard)
    object Taxonomy : Screen("taxonomy", "Taxonomía", Icons.Default.GridOn)
    object Cantor : Screen("cantor", "Cantor", Icons.Default.Functions)
    object Evidencia : Screen("evidencia", "Evidencia", Icons.AutoMirrored.Filled.FactCheck)
    object KumiGemini : Screen("kumi_gemini", "Kumi · Gemini", Icons.Default.Terminal)
    object QrScanner : Screen("qr_scanner", "QR Scanner", Icons.Default.Dashboard)
}

@Composable
fun NeuroBinAppNavigation() {
    var currentUser by remember { mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull()) }

    DisposableEffect(Unit) {
        val auth = runCatching { Firebase.auth }.getOrNull()
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth?.addAuthStateListener(listener)
        onDispose {
            auth?.removeAuthStateListener(listener)
        }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = runCatching { Firebase.auth.currentUser }.getOrNull() })
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedNeuroBinApp(currentUserId = uid)
        }
    }
}

@Composable
private fun AuthenticatedNeuroBinApp(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()

    val kumiViewModel: KumiGeminiViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                KumiGeminiViewModel(
                    auditRunStore = AuditRunRepository(context.applicationContext)
                )
            }
        }
    )

    val bottomItems = listOf(
        Screen.Dashboard,
        Screen.Taxonomy,
        Screen.Cantor,
        Screen.Evidencia
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in bottomItems.map { it.route }

    val openKumiGemini: () -> Unit = {
        if (currentRoute != Screen.KumiGemini.route) {
            navController.navigate(Screen.KumiGemini.route) {
                launchSingleTop = true
            }
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    bottomItems.forEach { screen ->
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
                    onNavigateToKumiGemini = openKumiGemini,
                    onSignOut = { signOut(credentialManager, scope) }
                )
            }
            composable(Screen.Taxonomy.route) {
                TaxonomyScreen(onOpenKumiGemini = openKumiGemini)
            }
            composable(Screen.Cantor.route) {
                CantorSimulatorScreen(onOpenKumiGemini = openKumiGemini)
            }
            composable(Screen.Evidencia.route) {
                SumarioScreen(
                    onOpenKumiGemini = openKumiGemini,
                    kumiViewModel = kumiViewModel
                )
            }
            composable(Screen.KumiGemini.route) {
                KumiGeminiConsoleScreen(
                    viewModel = kumiViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.QrScanner.route) {
                QrScannerScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
