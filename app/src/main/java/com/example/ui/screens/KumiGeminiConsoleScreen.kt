package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.security.AppCheckRegistry
import com.example.security.KumiConsoleMode
import com.example.security.KumiGeminiPolicy
import com.example.ui.theme.StatusBlock
import com.example.ui.theme.StatusPass
import com.example.ui.theme.StatusWarn
import com.example.ui.viewmodel.KumiConsoleRunState
import com.example.ui.viewmodel.KumiGeminiViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KumiGeminiConsoleScreen(
    viewModel: KumiGeminiViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preflight = uiState.livePreflight
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    var copiedBanner by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Kumi · Gemini",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Firebase AI Logic · App Check · Sin clave API en APK",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("kumi_gemini_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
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
                .padding(innerPadding)
                .testTag("kumi_gemini_console_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Security Posture Strip
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Controles de seguridad kumi_gemini",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "${uiState.localChecks.passed}/${uiState.localChecks.total} locales",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AssistChip(
                                onClick = {},
                                label = { Text("App Check: ${AppCheckRegistry.status.providerMode}") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                            AssistChip(
                                onClick = {},
                                label = { Text("0 API Keys en APK") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                            AssistChip(
                                onClick = {},
                                label = { Text("Failover: ${KumiGeminiPolicy.FALLBACK_MODEL}") }
                            )
                        }
                    }
                }
            }

            // Execution Mode Selector (--check, --demo, --live)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Modo de ejecución",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            KumiConsoleMode.entries.forEach { mode ->
                                val selected = uiState.mode == mode
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.onModeSelect(mode) },
                                    label = {
                                        Text(
                                            text = when (mode) {
                                                KumiConsoleMode.CHECK -> "--check (local)"
                                                KumiConsoleMode.DEMO -> "--demo (local)"
                                                KumiConsoleMode.LIVE -> "--live (red)"
                                            },
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mode_chip_${mode.firestoreValue}")
                                )
                            }
                        }

                        // Explicit --allow-send switch
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (uiState.allowSend) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                1.dp,
                                if (uiState.allowSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Interruptor explícito --allow-send",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (uiState.allowSend) {
                                            "Autorizado para tráfico real vía Firebase AI Logic (--live)."
                                        } else {
                                            "Bloqueado por defecto (fail-closed). Modos --check y --demo operan sin red."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = uiState.allowSend,
                                    onCheckedChange = viewModel::onAllowSendToggle,
                                    modifier = Modifier.testTag("allow_send_switch")
                                )
                            }
                        }
                    }
                }
            }

            // Model Allowlist & max_output_tokens Validation
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Modelo permitido & max_output_tokens",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            KumiGeminiPolicy.ALLOWED_MODELS.forEach { model ->
                                FilterChip(
                                    selected = uiState.selectedModel == model,
                                    onClick = { viewModel.onModelSelect(model) },
                                    label = { Text(model, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("model_chip_$model")
                                )
                            }
                        }

                        val tokensValid = KumiGeminiPolicy.parseAndValidateMaxOutputTokens(uiState.maxOutputTokensRaw) != null
                        OutlinedTextField(
                            value = uiState.maxOutputTokensRaw,
                            onValueChange = viewModel::onMaxOutputTokensChange,
                            label = { Text("max_output_tokens (${KumiGeminiPolicy.MIN_OUTPUT_TOKENS}..${KumiGeminiPolicy.MAX_OUTPUT_TOKENS})") },
                            isError = !tokensValid,
                            supportingText = {
                                Text(
                                    if (tokensValid) {
                                        "Streaming con conmutación automática a ${KumiGeminiPolicy.FALLBACK_MODEL}."
                                    } else {
                                        "Debe ser entero válido entre ${KumiGeminiPolicy.MIN_OUTPUT_TOKENS} y ${KumiGeminiPolicy.MAX_OUTPUT_TOKENS}."
                                    }
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("max_output_tokens_input")
                        )
                    }
                }
            }

            // Prompt Editor with Live 32,000-byte UTF-8 Counter & Credential Blocker Alert
            item {
                val byteRatio = (uiState.promptUtf8Bytes.toFloat() / KumiGeminiPolicy.MAX_PROMPT_UTF8_BYTES.toFloat()).coerceIn(0f, 1f)
                val overBytes = uiState.promptUtf8Bytes > KumiGeminiPolicy.MAX_PROMPT_UTF8_BYTES
                val hasCredentials = preflight.credentialFindings.isNotEmpty()

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Entrada de consola",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${uiState.promptUtf8Bytes} / 32 000 B UTF-8",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (overBytes) StatusBlock else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("utf8_byte_counter")
                            )
                        }

                        LinearProgressIndicator(
                            progress = { byteRatio },
                            modifier = Modifier.fillMaxWidth(),
                            color = when {
                                overBytes -> StatusBlock
                                byteRatio > 0.85f -> StatusWarn
                                else -> MaterialTheme.colorScheme.primary
                            }
                        )

                        OutlinedTextField(
                            value = uiState.prompt,
                            onValueChange = viewModel::onPromptChange,
                            label = { Text("Consulta técnica NeuroBIN / Cantor / auditoría") },
                            placeholder = { Text("Ej. Verificar límites enteros m=167 y m=5000 para H=0.9998 y ε=0.9940") },
                            isError = overBytes || hasCredentials,
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kumi_prompt_input")
                        )

                        if (hasCredentials) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("credential_block_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = "Credencial bloqueada",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Envío bloqueado: posible credencial detectada",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        preflight.credentialFindings.forEach { finding ->
                                            Text(
                                                text = "• ${finding.label}: ${finding.redactedPreview}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Action Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.executeConsoleCommand() },
                                enabled = uiState.runState !is KumiConsoleRunState.Running,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("kumi_execute_button")
                            ) {
                                Icon(
                                    imageVector = if (uiState.mode == KumiConsoleMode.LIVE) {
                                        Icons.AutoMirrored.Filled.Send
                                    } else {
                                        Icons.Filled.Terminal
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ejecutar ${uiState.mode.cliFlag}")
                            }

                            FilledTonalButton(
                                onClick = { viewModel.runLocalSelfChecks() },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("kumi_local_checks_button")
                            ) {
                                Text("6 Checks")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val json = viewModel.exportAuditJsonNow()
                                    clipboardManager.setText(AnnotatedString(json))
                                    copiedBanner = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("kumi_export_json_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Exportar JSON")
                            }

                            OutlinedButton(
                                onClick = { viewModel.persistCurrentRunToFirestore() },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("kumi_save_firestore_button")
                            ) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Guardar")
                            }
                        }

                        if (copiedBanner || uiState.firestoreNotice != null) {
                            Text(
                                text = uiState.firestoreNotice ?: "JSON de auditoría generado y copiado al portapapeles.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.testTag("kumi_status_notice")
                            )
                        }
                    }
                }
            }

            // Streaming / Output Terminal Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("kumi_output_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Salida de consola",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        when (val run = uiState.runState) {
                            is KumiConsoleRunState.Idle -> {
                                Text(
                                    text = "Listo. Seleccione --check o --demo para validación local sin red, o habilite --allow-send para streaming en vivo con Firebase AI Logic.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            is KumiConsoleRunState.Running -> {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(
                                    text = "Conectando vía Firebase AI Logic + App Check (${run.activeModel})...",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace
                                )
                            }

                            is KumiConsoleRunState.Streaming -> {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                if (run.failoverTriggered) {
                                    FailoverBadge(run.activeModel)
                                }
                                Text(
                                    text = run.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace
                                )
                            }

                            is KumiConsoleRunState.Completed -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "${run.statusCode} · ${run.activeModel}",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (run.failoverTriggered) {
                                        FailoverBadge(run.activeModel)
                                    }
                                }
                                Text(
                                    text = run.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace
                                )
                            }

                            is KumiConsoleRunState.Blocked -> {
                                Text(
                                    text = "EJECUCIÓN BLOQUEADA POR POLÍTICA KUMI_GEMINI:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                run.verdict.blockingReasons.forEach { reason ->
                                    Text(
                                        text = "• $reason",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }

                            is KumiConsoleRunState.Error -> {
                                if (run.failoverTriggered) {
                                    FailoverBadge(run.activeModel)
                                }
                                Text(
                                    text = "ERROR (${run.activeModel}): ${run.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }

            // Preflight Policy Checks + 6 Additional Local Checks
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Comprobaciones locales (${uiState.localChecks.passed}/${uiState.localChecks.total}) · Política activa (${preflight.passedCount}/${preflight.totalCount})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        uiState.localChecks.checks.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = if (item.passed) Icons.Filled.CheckCircle else Icons.Filled.Error,
                                    contentDescription = if (item.passed) "Aprobado" else "Fallido",
                                    tint = if (item.passed) StatusPass else StatusBlock,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = item.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // JSON Export Preview Card
            if (uiState.lastAuditJson.isNotBlank()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kumi_json_export_card"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Exportación JSON (redacted)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_SUBJECT, "Kumi Gemini Audit JSON")
                                            putExtra(Intent.EXTRA_TEXT, uiState.lastAuditJson)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Exportar JSON Kumi · Gemini"))
                                    },
                                    modifier = Modifier.testTag("kumi_share_json_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = "Compartir JSON"
                                    )
                                }
                            }
                            Text(
                                text = uiState.lastAuditJson,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FailoverBadge(activeModel: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier.testTag("kumi_failover_badge")
    ) {
        Text(
            text = "Conmutación automática → $activeModel",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onTertiaryContainer
        )
    }
}
