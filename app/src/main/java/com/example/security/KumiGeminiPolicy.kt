package com.example.security

import com.example.BuildConfig
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

enum class KumiConsoleMode(val cliFlag: String, val firestoreValue: String, val requiresNetwork: Boolean) {
    CHECK(cliFlag = "--check", firestoreValue = "check", requiresNetwork = false),
    DEMO(cliFlag = "--demo", firestoreValue = "demo", requiresNetwork = false),
    LIVE(cliFlag = "--live", firestoreValue = "live", requiresNetwork = true)
}

data class CredentialFinding(
    val ruleId: String,
    val label: String,
    val redactedPreview: String
)

data class SecurityCheckItem(
    val id: String,
    val label: String,
    val passed: Boolean,
    val detail: String
)

data class KumiPreflightVerdict(
    val allowed: Boolean,
    val mode: KumiConsoleMode,
    val requestedModel: String,
    val fallbackModel: String,
    val maxOutputTokens: Int?,
    val promptUtf8Bytes: Int,
    val allowSend: Boolean,
    val credentialFindings: List<CredentialFinding>,
    val checks: List<SecurityCheckItem>,
    val blockingReasons: List<String>
) {
    val passedCount: Int get() = checks.count { it.passed }
    val totalCount: Int get() = checks.size
}

object KumiGeminiPolicy {
    const val MAX_PROMPT_UTF8_BYTES: Int = 32_000
    const val MIN_OUTPUT_TOKENS: Int = 1
    const val MAX_OUTPUT_TOKENS: Int = 8_192
    const val DEFAULT_OUTPUT_TOKENS: Int = 1_024

    const val DEFAULT_MODEL: String = "gemini-4-hydrogen"
    const val FALLBACK_MODEL: String = "gemini-3.5-flash-lite"

    val ALLOWED_MODELS: List<String> = listOf(
        "gemini-4-hydrogen",
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash",
        "gemini-4-argon"
    )

    private val DEPRECATED_PREFIXES = listOf(
        "gemini-1.0",
        "gemini-1.5",
        "gemini-2.0",
        "gemini-2.5",
        "gemini-pro",
        "gemini-3.1-flash-image"
    )

    private data class CredentialRule(
        val id: String,
        val label: String,
        val regex: Regex
    )

    private val CREDENTIAL_RULES: List<CredentialRule> = listOf(
        CredentialRule(
            id = "google_api_key",
            label = "Clave API de Google / Firebase (AIza...)",
            regex = Regex("""AIza[0-9A-Za-z\-_]{30,45}""")
        ),
        CredentialRule(
            id = "pem_private_key",
            label = "Clave privada PEM",
            regex = Regex("""-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----""")
        ),
        CredentialRule(
            id = "jwt_token",
            label = "Token JWT",
            regex = Regex("""\beyJ[A-Za-z0-9_\-]{10,}\.eyJ[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{10,}\b""")
        ),
        CredentialRule(
            id = "bearer_token",
            label = "Encabezado Bearer / OAuth",
            regex = Regex("""(?i)\bBearer\s+[A-Za-z0-9._\-+/=]{16,}\b""")
        ),
        CredentialRule(
            id = "aws_access_key",
            label = "Clave de acceso AWS (AKIA/ASIA)",
            regex = Regex("""\b(?:AKIA|ASIA)[0-9A-Z]{16}\b""")
        ),
        CredentialRule(
            id = "github_token",
            label = "Token de GitHub",
            regex = Regex("""\b(?:ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|gho_[A-Za-z0-9]{20,})\b""")
        ),
        CredentialRule(
            id = "openai_or_sk_key",
            label = "Clave secreta prefijo sk-",
            regex = Regex("""\bsk-(?:proj-|live-|test-)?[A-Za-z0-9_\-]{20,}\b""")
        ),
        CredentialRule(
            id = "slack_token",
            label = "Token de Slack",
            regex = Regex("""\bxox[baprs]-[0-9A-Za-z\-]{10,}\b""")
        ),
        CredentialRule(
            id = "env_secret_assignment",
            label = "Asignación de secreto / credencial",
            regex = Regex("""(?i)\b(?:GEMINI_API_KEY|FIREBASE_APPCHECK_DEBUG_TOKEN|API_KEY|API_SECRET|CLIENT_SECRET|PRIVATE_KEY|ACCESS_TOKEN|REFRESH_TOKEN|PASSWORD|PASSWD|SECRET_KEY)\s*[:=]\s*["']?[A-Za-z0-9/+=._\-]{8,}["']?""")
        )
    )

    fun utf8ByteLength(text: String): Int = text.toByteArray(Charsets.UTF_8).size

    fun isModelAllowed(modelName: String): Boolean {
        val trimmed = modelName.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed != modelName) return false
        if (trimmed.contains("..") || trimmed.contains("/") || trimmed.contains("\\") || trimmed.contains(" ")) {
            return false
        }
        if (DEPRECATED_PREFIXES.any { trimmed.startsWith(it, ignoreCase = true) }) {
            return false
        }
        return trimmed in ALLOWED_MODELS
    }

    fun parseAndValidateMaxOutputTokens(raw: String): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val parsed = trimmed.toIntOrNull() ?: return null
        return if (parsed in MIN_OUTPUT_TOKENS..MAX_OUTPUT_TOKENS) parsed else null
    }

    fun isMaxOutputTokensValid(value: Int?): Boolean =
        value != null && value in MIN_OUTPUT_TOKENS..MAX_OUTPUT_TOKENS

    fun scanCredentials(text: String): List<CredentialFinding> {
        if (text.isEmpty()) return emptyList()
        val findings = mutableListOf<CredentialFinding>()
        for (rule in CREDENTIAL_RULES) {
            val match = rule.regex.find(text)
            if (match != null) {
                val raw = match.value
                val redacted = redactValue(raw)
                findings += CredentialFinding(
                    ruleId = rule.id,
                    label = rule.label,
                    redactedPreview = redacted
                )
            }
        }
        return findings
    }

    fun redactValue(secret: String): String {
        if (secret.length <= 6) return "[REDACTED]"
        val prefix = secret.take(4)
        return "$prefix...[REDACTED:${secret.length}c]"
    }

    fun redactPromptForLog(prompt: String): String {
        var sanitized = prompt
        for (rule in CREDENTIAL_RULES) {
            sanitized = rule.regex.replace(sanitized) { match -> redactValue(match.value) }
        }
        return sanitized
    }

    fun isNoApiKeyEmbeddedInBuildConfig(): Boolean {
        val hasGeminiKeyField = BuildConfig::class.java.declaredFields.any { field ->
            field.name.equals("GEMINI_API_KEY", ignoreCase = true) &&
                (runCatching { field.get(null) as? String }.getOrNull()?.isNotBlank() == true)
        }
        return !hasGeminiKeyField
    }

    fun evaluateRequest(
        prompt: String,
        modelName: String,
        maxOutputTokensRaw: String,
        mode: KumiConsoleMode,
        allowSend: Boolean
    ): KumiPreflightVerdict {
        val byteLen = utf8ByteLength(prompt)
        val hasContent = prompt.isNotBlank() || mode != KumiConsoleMode.LIVE
        val utf8Ok = byteLen <= MAX_PROMPT_UTF8_BYTES && (mode != KumiConsoleMode.LIVE || prompt.isNotBlank())
        val modelOk = isModelAllowed(modelName)
        val parsedTokens = parseAndValidateMaxOutputTokens(maxOutputTokensRaw)
        val tokensOk = isMaxOutputTokensValid(parsedTokens)
        val credentialFindings = scanCredentials(prompt)
        val credentialsOk = credentialFindings.isEmpty()
        val sendGateOk = !mode.requiresNetwork || allowSend
        val noEmbeddedKeyOk = isNoApiKeyEmbeddedInBuildConfig()

        val checks = listOf(
            SecurityCheckItem(
                id = "utf8_limit",
                label = "Límite UTF-8 (≤ 32 000 B)",
                passed = utf8Ok && hasContent,
                detail = if (byteLen > MAX_PROMPT_UTF8_BYTES) {
                    "Excede el límite: $byteLen / $MAX_PROMPT_UTF8_BYTES bytes UTF-8."
                } else if (mode == KumiConsoleMode.LIVE && prompt.isBlank()) {
                    "El prompt no puede estar vacío en modo --live."
                } else {
                    "$byteLen / $MAX_PROMPT_UTF8_BYTES bytes UTF-8."
                }
            ),
            SecurityCheckItem(
                id = "model_validation",
                label = "Validación de modelo",
                passed = modelOk,
                detail = if (modelOk) {
                    "Modelo permitido: $modelName (respaldo: $FALLBACK_MODEL)."
                } else {
                    "Modelo rechazado ('$modelName'). Permitidos: ${ALLOWED_MODELS.joinToString()}."
                }
            ),
            SecurityCheckItem(
                id = "max_output_tokens",
                label = "Validación max_output_tokens",
                passed = tokensOk,
                detail = if (tokensOk) {
                    "max_output_tokens = $parsedTokens dentro de [$MIN_OUTPUT_TOKENS, $MAX_OUTPUT_TOKENS]."
                } else {
                    "Valor inválido ('$maxOutputTokensRaw'). Debe ser entero entre $MIN_OUTPUT_TOKENS y $MAX_OUTPUT_TOKENS."
                }
            ),
            SecurityCheckItem(
                id = "credential_guard",
                label = "Bloqueo de credenciales",
                passed = credentialsOk,
                detail = if (credentialsOk) {
                    "Sin patrones de credenciales o secretos detectados."
                } else {
                    "Bloqueado: ${credentialFindings.joinToString("; ") { "${it.label} (${it.redactedPreview})" }}."
                }
            ),
            SecurityCheckItem(
                id = "allow_send_gate",
                label = "Interruptor explícito --allow-send",
                passed = sendGateOk,
                detail = when {
                    !mode.requiresNetwork -> "Modo local ${mode.cliFlag}: sin tráfico de red."
                    allowSend -> "--allow-send activo: envío habilitado vía Firebase AI Logic + App Check."
                    else -> "Bloqueado: active explícitamente --allow-send para enviar tráfico en modo --live."
                }
            ),
            SecurityCheckItem(
                id = "no_embedded_api_key",
                label = "Cero claves API en APK (App Check)",
                passed = noEmbeddedKeyOk,
                detail = if (noEmbeddedKeyOk) {
                    "Sin GEMINI_API_KEY incrustada en BuildConfig; atestación mediante Firebase App Check."
                } else {
                    "Advertencia: se detectó GEMINI_API_KEY en BuildConfig."
                }
            )
        )

        val blockingReasons = checks.filterNot { it.passed }.map { "${it.label}: ${it.detail}" }

        return KumiPreflightVerdict(
            allowed = blockingReasons.isEmpty(),
            mode = mode,
            requestedModel = modelName,
            fallbackModel = FALLBACK_MODEL,
            maxOutputTokens = parsedTokens,
            promptUtf8Bytes = byteLen,
            allowSend = allowSend,
            credentialFindings = credentialFindings,
            checks = checks,
            blockingReasons = blockingReasons
        )
    }

    fun buildLocalDemoResponse(verdict: KumiPreflightVerdict, prompt: String): String {
        val sanitizedPrompt = redactPromptForLog(prompt.trim()).take(240)
        return buildString {
            appendLine("[KUMI_GEMINI --demo · MODO LOCAL SIN RED]")
            appendLine("Nodo: MX-SQ-3000_G6 · NeuroBIN ALEPH-Σ v28.4")
            appendLine("Modelo validado: ${verdict.requestedModel} (failover: ${verdict.fallbackModel})")
            appendLine("max_output_tokens: ${verdict.maxOutputTokens ?: DEFAULT_OUTPUT_TOKENS}")
            appendLine("Tamaño UTF-8: ${verdict.promptUtf8Bytes} / $MAX_PROMPT_UTF8_BYTES bytes")
            appendLine("Firebase AI Logic + App Check: sin clave API en APK")
            appendLine("---")
            if (sanitizedPrompt.isNotBlank()) {
                appendLine("Entrada auditada (redacted): \"$sanitizedPrompt\"")
            } else {
                appendLine("Entrada auditada: [diagnóstico base de nodo MX-SQ-3000_G6]")
            }
            appendLine("Simulación determinista completada sin tráfico de red:")
            appendLine("• Umbrales Cantor: H = 0.9998 (⌊m/5000⌋), ε = 0.9940 (⌊3m/500⌋)")
            appendLine("• Longitud crítica diferencial: m = 167 (núcleo d=0, contorno d≤1)")
            appendLine("• Estado de puerta --allow-send: ${if (verdict.allowSend) "ON" else "OFF (fail-closed)"}")
        }
    }

    private fun jsonEscape(value: String): String {
        val sb = StringBuilder(value.length + 16)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format("\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    fun buildAuditJson(
        verdict: KumiPreflightVerdict,
        effectiveModel: String,
        failoverTriggered: Boolean,
        status: String,
        outputText: String,
        localChecksPassed: Int,
        localChecksTotal: Int,
        appCheckStatus: AppCheckStatus = AppCheckRegistry.status,
        timestampIso: String = DateTimeFormatter.ISO_INSTANT.format(Instant.now().atOffset(ZoneOffset.UTC))
    ): String {
        val checksJson = verdict.checks.joinToString(",\n") { check ->
            """    {
      "id": ${jsonEscape(check.id)},
      "label": ${jsonEscape(check.label)},
      "passed": ${check.passed},
      "detail": ${jsonEscape(check.detail)}
    }"""
        }
        val findingsJson = verdict.credentialFindings.joinToString(",\n") { finding ->
            """    {
      "rule_id": ${jsonEscape(finding.ruleId)},
      "label": ${jsonEscape(finding.label)},
      "redacted_preview": ${jsonEscape(finding.redactedPreview)}
    }"""
        }
        val maxTokensJson = verdict.maxOutputTokens?.toString() ?: "null"
        val excerpt = redactPromptForLog(outputText).take(600)
        return """{
  "schema_version": "kumi_gemini_audit/1.0",
  "console": "Kumi · Gemini",
  "node_id": "MX-SQ-3000_G6",
  "operator": "José Francisco Cantoriano Leyva",
  "orcid": "0009-0007-6963-1205",
  "timestamp_utc": ${jsonEscape(timestampIso)},
  "mode": ${jsonEscape(verdict.mode.cliFlag)},
  "network_used": ${verdict.mode.requiresNetwork && verdict.allowed},
  "requested_model": ${jsonEscape(verdict.requestedModel)},
  "effective_model": ${jsonEscape(effectiveModel)},
  "fallback_model": ${jsonEscape(verdict.fallbackModel)},
  "failover_triggered": $failoverTriggered,
  "max_output_tokens": $maxTokensJson,
  "prompt_utf8_bytes": ${verdict.promptUtf8Bytes},
  "max_prompt_utf8_bytes": $MAX_PROMPT_UTF8_BYTES,
  "allow_send": ${verdict.allowSend},
  "firebase_ai_logic": true,
  "api_key_embedded": ${!isNoApiKeyEmbeddedInBuildConfig()},
  "app_check": {
    "firebase_initialized": ${appCheckStatus.firebaseInitialized},
    "provider_mode": ${jsonEscape(appCheckStatus.providerMode)},
    "debug_token_provided": ${appCheckStatus.debugTokenProvided}
  },
  "verdict_allowed": ${verdict.allowed},
  "status": ${jsonEscape(status)},
  "checks_passed": ${verdict.passedCount},
  "checks_total": ${verdict.totalCount},
  "security_checks": [
$checksJson
  ],
  "credential_findings": [
$findingsJson
  ],
  "local_additional_checks": {
    "passed": $localChecksPassed,
    "total": $localChecksTotal
  },
  "output_excerpt": ${jsonEscape(excerpt)}
}"""
    }
}
