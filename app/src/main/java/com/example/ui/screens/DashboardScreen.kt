package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.components.EntropyAnalogMeter
import com.example.components.NodeHeaderCard
import com.example.data.TelemetryData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onNavigateToQrScanner: () -> Unit,
    onNavigateToKumiGemini: () -> Unit,
    onSignOut: () -> Unit = {}
) {
    val telemetry = TelemetryData()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kumi Aleph · MX-SQ-3000") },
                actions = {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("top_bar_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Cerrar sesión"
                        )
                    }
                    IconButton(
                        onClick = onNavigateToKumiGemini,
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
            contentPadding = PaddingBottomWindowInsets()
        ) {
            item {
                NodeHeaderCard(telemetry = telemetry)
            }
            item {
                EntropyAnalogMeter(entropyValue = telemetry.entropy, xParam = 1337)
            }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Enlace GCP, Evidencia & Kumi · Gemini",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Bucket GCS: ${telemetry.gcsBucket}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Proyecto Referencia: ${telemetry.gcpProject}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Dispositivo: ${telemetry.terminalDevice}",
                            style = MaterialTheme.typography.bodyMedium
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onNavigateToQrScanner,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("dashboard_qr_button")
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("QR Provision")
                            }
                            FilledTonalButton(
                                onClick = onNavigateToKumiGemini,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("dashboard_kumi_gemini_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ShowChart, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kumi · Gemini")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PaddingBottomWindowInsets(): PaddingValues = PaddingValues(bottom = 80.dp)
