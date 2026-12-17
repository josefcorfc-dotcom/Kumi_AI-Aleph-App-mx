package com.example.security

data class LocalSelfCheckSuiteResult(
    val checks: List<SecurityCheckItem>,
    val passed: Int,
    val total: Int
) {
    val allPassed: Boolean get() = passed == total
}

object KumiLocalChecks {
    /**
     * Runs the 6 additional deterministic offline local security checks for the Kumi · Gemini console.
     */
    fun runSixAdditionalLocalChecks(): LocalSelfCheckSuiteResult {
        val checks = listOf(
            check1NoEmbeddedApiKey(),
            check2Utf8Boundary32000(),
            check3ModelAllowlistAndFailoverTarget(),
            check4MaxOutputTokensBounds(),
            check5CredentialBlockerZeroLeak(),
            check6OfflineModesAndAllowSendGate()
        )
        return LocalSelfCheckSuiteResult(
            checks = checks,
            passed = checks.count { it.passed },
            total = checks.size
        )
    }

    private fun check1NoEmbeddedApiKey(): SecurityCheckItem {
        val ok = KumiGeminiPolicy.isNoApiKeyEmbeddedInBuildConfig()
        return SecurityCheckItem(
            id = "local_check_1_no_api_key",
            label = "1. Sin clave API de Gemini en APK",
            passed = ok,
            detail = if (ok) "BuildConfig libre de GEMINI_API_KEY (Firebase AI Logic + App Check)." else "GEMINI_API_KEY detectada."
        )
    }

    private fun check2Utf8Boundary32000(): SecurityCheckItem {
        val exact32k = "a".repeat(KumiGeminiPolicy.MAX_PROMPT_UTF8_BYTES)
        val over32k = exact32k + "b"
        val multibyteOver = "é".repeat(16_001) // 32 002 bytes UTF-8
        val vExact = KumiGeminiPolicy.evaluateRequest(
            prompt = exact32k,
            modelName = KumiGeminiPolicy.DEFAULT_MODEL,
            maxOutputTokensRaw = "1024",
            mode = KumiConsoleMode.CHECK,
            allowSend = false
        )
        val vOver = KumiGeminiPolicy.evaluateRequest(
            prompt = over32k,
            modelName = KumiGeminiPolicy.DEFAULT_MODEL,
            maxOutputTokensRaw = "1024",
            mode = KumiConsoleMode.CHECK,
            allowSend = false
        )
        val vMulti = KumiGeminiPolicy.evaluateRequest(
            prompt = multibyteOver,
            modelName = KumiGeminiPolicy.DEFAULT_MODEL,
            maxOutputTokensRaw = "1024",
            mode = KumiConsoleMode.CHECK,
            allowSend = false
        )
        val ok = vExact.allowed && !vOver.allowed && !vMulti.allowed && vMulti.promptUtf8Bytes == 32_002
        return SecurityCheckItem(
            id = "local_check_2_utf8_32000",
            label = "2. Frontera exacta 32 000 bytes UTF-8",
            passed = ok,
            detail = if (ok) "Acepta 32 000 B; rechaza 32 001 B y multibyte 32 002 B." else "Fallo en frontera UTF-8."
        )
    }

    private fun check3ModelAllowlistAndFailoverTarget(): SecurityCheckItem {
        val primaryOk = KumiGeminiPolicy.isModelAllowed("gemini-4-hydrogen")
        val fallbackOk = KumiGeminiPolicy.isModelAllowed("gemini-3.5-flash-lite") &&
            KumiGeminiPolicy.FALLBACK_MODEL == "gemini-3.5-flash-lite"
        val deprecatedBlocked = !KumiGeminiPolicy.isModelAllowed("gemini-2.5-flash") &&
            !KumiGeminiPolicy.isModelAllowed("gemini-1.5-pro") &&
            !KumiGeminiPolicy.isModelAllowed("../evil")
        val ok = primaryOk && fallbackOk && deprecatedBlocked
        return SecurityCheckItem(
            id = "local_check_3_model_allowlist",
            label = "3. Allowlist de modelos y respaldo flash-lite",
            passed = ok,
            detail = if (ok) "Valida modelos vigentes, bloquea obsoletos y fija respaldo gemini-3.5-flash-lite." else "Fallo en allowlist."
        )
    }

    private fun check4MaxOutputTokensBounds(): SecurityCheckItem {
        val minOk = KumiGeminiPolicy.parseAndValidateMaxOutputTokens("1") == 1
        val maxOk = KumiGeminiPolicy.parseAndValidateMaxOutputTokens("8192") == 8192
        val zeroBlocked = KumiGeminiPolicy.parseAndValidateMaxOutputTokens("0") == null
        val negBlocked = KumiGeminiPolicy.parseAndValidateMaxOutputTokens("-5") == null
        val overBlocked = KumiGeminiPolicy.parseAndValidateMaxOutputTokens("8193") == null
        val nanBlocked = KumiGeminiPolicy.parseAndValidateMaxOutputTokens("abc") == null
        val ok = minOk && maxOk && zeroBlocked && negBlocked && overBlocked && nanBlocked
        return SecurityCheckItem(
            id = "local_check_4_max_output_tokens",
            label = "4. Validación estricta max_output_tokens",
            passed = ok,
            detail = if (ok) "Rango [1, 8192] verificado; rechaza 0, negativos, >8192 y NaN." else "Fallo en rango de tokens."
        )
    }

    private fun check5CredentialBlockerZeroLeak(): SecurityCheckItem {
        val syntheticKey = "AIza" + "SyDummyTestKey1234567890abcdefghijk"
        val findings = KumiGeminiPolicy.scanCredentials("Test prompt with $syntheticKey")
        val redacted = KumiGeminiPolicy.redactPromptForLog("key=$syntheticKey")
        val noRawLeak = !redacted.contains(syntheticKey) && findings.none { it.redactedPreview.contains(syntheticKey) }
        val ok = findings.isNotEmpty() && noRawLeak
        return SecurityCheckItem(
            id = "local_check_5_credential_blocker",
            label = "5. Bloqueo de credenciales y redacción",
            passed = ok,
            detail = if (ok) "Detecta y redacta patrones de credenciales sin exponer secreto." else "Fallo en bloqueo de credenciales."
        )
    }

    private fun check6OfflineModesAndAllowSendGate(): SecurityCheckItem {
        val checkOffline = KumiGeminiPolicy.evaluateRequest(
            prompt = "Verificar nodo MX-SQ-3000",
            modelName = KumiGeminiPolicy.DEFAULT_MODEL,
            maxOutputTokensRaw = "1024",
            mode = KumiConsoleMode.CHECK,
            allowSend = false
        )
        val demoOffline = KumiGeminiPolicy.evaluateRequest(
            prompt = "Simular Cantor n=4",
            modelName = KumiGeminiPolicy.DEFAULT_MODEL,
            maxOutputTokensRaw = "1024",
            mode = KumiConsoleMode.DEMO,
            allowSend = false
        )
        val liveBlockedWithoutFlag = KumiGeminiPolicy.evaluateRequest(
            prompt = "Consulta real",
            modelName = KumiGeminiPolicy.DEFAULT_MODEL,
            maxOutputTokensRaw = "1024",
            mode = KumiConsoleMode.LIVE,
            allowSend = false
        )
        val liveAllowedWithFlag = KumiGeminiPolicy.evaluateRequest(
            prompt = "Consulta real",
            modelName = KumiGeminiPolicy.DEFAULT_MODEL,
            maxOutputTokensRaw = "1024",
            mode = KumiConsoleMode.LIVE,
            allowSend = true
        )
        val ok = checkOffline.allowed && demoOffline.allowed && !liveBlockedWithoutFlag.allowed && liveAllowedWithFlag.allowed
        return SecurityCheckItem(
            id = "local_check_6_offline_and_gate",
            label = "6. Modos --check/--demo sin red y puerta --allow-send",
            passed = ok,
            detail = if (ok) "--check y --demo operan sin red; --live exige --allow-send explícito." else "Fallo en compuerta de modos."
        )
    }
}
