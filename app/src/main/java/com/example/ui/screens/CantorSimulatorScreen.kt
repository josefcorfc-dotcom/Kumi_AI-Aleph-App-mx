package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.floor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CantorSimulatorScreen() {
    var mLength by remember { mutableStateOf("1000") }
    var cantorFactorN by remember { mutableStateOf("4") }

    val m = mLength.toIntOrNull() ?: 1000
    val n = cantorFactorN.toIntOrNull() ?: 4

    // Thresholds
    val hThreshold = 0.9998
    val epsilonThreshold = 0.9940

    val maxCoreHamming = floor(m * (1.0 - hThreshold)).toInt()
    val maxContourHamming = floor(m * (1.0 - epsilonThreshold)).toInt()
    val subintervals = 1 shl n // 2^n

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Simulador Cantor & Recursión") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Recursión de Cantor: ∞ - n = NeuroBIN",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = mLength,
                            onValueChange = { mLength = it },
                            label = { Text("Longitud de Vector m") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = cantorFactorN,
                            onValueChange = { cantorFactorN = it },
                            label = { Text("Factor de Cantor n (Profundidad)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Resultados Formales y Umbrales",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("• Longitud Vector m: $m")
                        Text("• Segmentos Cantor (2^n): $subintervals (con longitud 3^-n)")
                        Text("• Núcleo (H = $hThreshold): Discrepancias máximas d ≤ $maxCoreHamming")
                        Text("• Contorno (ε = $epsilonThreshold): Discrepancias máximas d ≤ $maxContourHamming")
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Postulado: H − ε = 0.0058 (Banda de vecindad estructural).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}
