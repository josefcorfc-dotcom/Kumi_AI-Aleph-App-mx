package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatMessage(val role: String, val text: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiAiScreen() {
    var promptInput by remember { mutableStateOf("") }
    var messages by remember {
        mutableStateOf(
            listOf(
                ChatMessage("system", "Sistema de Auditoría AI NeuroBIN ALEPH-Σ v28.4-DIRECT inicializado. Pregunte sobre la Recursión de Cantor, cifrado ML-KEM-1024 o telemetría del Nodo MX-SQ-3000.")
            )
        )
    }
    var isLoading by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Auditoría AI · Firebase AI Logic") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages) { msg ->
                    val isUser = msg.role == "user"
                    val isSystem = msg.role == "system"
                    val alignment = if (isUser) Alignment.End else Alignment.Start
                    val containerColor = when {
                        isUser -> MaterialTheme.colorScheme.primaryContainer
                        isSystem -> MaterialTheme.colorScheme.surfaceVariant
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    }

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
                    ) {
                        Card(
                            modifier = Modifier.widthIn(max = 320.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = containerColor)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = when {
                                        isUser -> "Operador (CALF8712186T5)"
                                        isSystem -> "Núcleo ALEPH-Σ"
                                        else -> "Gemini AI Audit"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }

            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = promptInput,
                    onValueChange = { promptInput = it },
                    label = { Text("Consultar estado o ecuación...") },
                    modifier = Modifier.weight(1f),
                    maxLines = 3
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (promptInput.isNotBlank() && !isLoading) {
                            val userQuery = promptInput
                            promptInput = ""
                            messages = messages + ChatMessage("user", userQuery)
                            isLoading = true

                            coroutineScope.launch {
                                val reply = withContext(Dispatchers.IO) {
                                    try {
                                        val generativeModel = Firebase.ai.generativeModel(modelName = "gemini-2.5-flash")
                                        val response = generativeModel.generateContent("Act as the NeuroBIN ALEPH-Σ AI Audit assistant for Node MX-SQ-3000 (Operator: José Francisco Cantoriano Leyva, RFC: CALF8712186T5). Answer this query regarding Cantor recursion, entropy, or post-quantum security: $userQuery")
                                        response.text ?: "Respuesta vacía del núcleo."
                                    } catch (e: Exception) {
                                        "Error en llamada Firebase AI Logic: ${e.localizedMessage}. Operando bajo protocolo de respaldo local aleph-sigma."
                                    }
                                }
                                messages = messages + ChatMessage("model", reply)
                                isLoading = false
                            }
                        }
                    },
                    modifier = Modifier.size(48.dp),
                    colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Enviar",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}
