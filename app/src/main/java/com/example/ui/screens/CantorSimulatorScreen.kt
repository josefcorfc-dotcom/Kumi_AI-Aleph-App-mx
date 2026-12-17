package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CantorMath

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CantorSimulatorScreen(
    onOpenKumiGemini: () -> Unit = {}
) {
    var mLength by remember { mutableStateOf("1000") }
    var cantorFactorN by remember { mutableStateOf("4") }

    val m = (mLength.toIntOrNull() ?: 1000).coerceAtLeast(1)
    val n = (cantorFactorN.toIntOrNull() ?: 4).coerceIn(0, CantorMath.MAX_SAFE_CANTOR_N)

    val maxCoreHamming = CantorMath.exactCoreLimitH(m)
    val maxContourHamming = CantorMath.exactContourLimitEpsilon(m)
    val subintervals = CantorMath.cantorSegmentCount(n)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Simulador Cantor & Recursión") },
                actions = {
                    IconButton(
                        onClick = onOpenKumiGemini,
                        modifier = Modifier.testTag("top_bar_kumi_gemini_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = "Abrir consola Kumi · Gemini"
                        )
                    }
                },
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
                            label = { Text("Longitud de Vector m (≥ 1)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cantor_m_input"),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = cantorFactorN,
                            onValueChange = { cantorFactorN = it },
                            label = { Text("Factor de Cantor n (0..${CantorMath.MAX_SAFE_CANTOR_N})") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cantor_n_input"),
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
                            text = "Resultados Formales y Umbrales (Aritmética Entera)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("• Longitud Vector m: $m")
                        Text("• Segmentos Cantor (2^$n): $subintervals (longitud 3^-$n)")
                        Text("• Núcleo (H = 0.9998): d ≤ ⌊m/5000⌋ = $maxCoreHamming")
                        Text("• Contorno (ε = 0.9940): d ≤ ⌊3m/500⌋ = $maxContourHamming")
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Resolución mínima diferencial: m = 167 (núcleo d=0, contorno d≤1). Primer d≥1 en núcleo: m ≥ 5000.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}
