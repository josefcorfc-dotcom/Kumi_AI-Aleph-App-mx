package com.example

import com.example.security.AppCheckStatus
import com.example.security.KumiConsoleMode
import com.example.security.KumiGeminiPolicy
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KumiGeminiPolicyTest {
    @Test fun utf8ByteLength_asciiMatchesCharCount() {
        assertEquals(8, KumiGeminiPolicy.utf8ByteLength("NeuroBIN"))
    }

    @Test fun utf8ByteLength_accentedCharactersCountTwoBytesEach() {
        assertEquals(4, KumiGeminiPolicy.utf8ByteLength("áé"))
    }

    @Test fun utf8ByteLength_fourByteEmojiCountsAccurately() {
        assertEquals(4, KumiGeminiPolicy.utf8ByteLength("\uD83D\uDE80"))
    }

    @Test fun utf8Limit_exact32000BytesAllowedInCheck() {
        val p = "x".repeat(32_000)
        val verdict = KumiGeminiPolicy.evaluateRequest(p, "gemini-4-hydrogen", "1024", KumiConsoleMode.CHECK, false)
        assertTrue(verdict.allowed)
        assertEquals(32_000, verdict.promptUtf8Bytes)
    }

    @Test fun utf8Limit_32001BytesBlocked() {
        val p = "x".repeat(32_001)
        val verdict = KumiGeminiPolicy.evaluateRequest(p, "gemini-4-hydrogen", "1024", KumiConsoleMode.CHECK, false)
        assertFalse(verdict.allowed)
    }

    @Test fun utf8Limit_multibyteExceeding32000BytesBlockedEvenUnder32000Chars() {
        val p = "ñ".repeat(16_001) // 16,001 chars -> 32,002 UTF-8 bytes
        val verdict = KumiGeminiPolicy.evaluateRequest(p, "gemini-4-hydrogen", "1024", KumiConsoleMode.DEMO, false)
        assertFalse(verdict.allowed)
        assertEquals(32_002, verdict.promptUtf8Bytes)
    }

    @Test fun utf8Limit_emojiExceeding32000BytesBlocked() {
        val p = "\uD83D\uDD12".repeat(8_001) // 32,004 bytes
        val verdict = KumiGeminiPolicy.evaluateRequest(p, "gemini-4-hydrogen", "1024", KumiConsoleMode.LIVE, true)
        assertFalse(verdict.allowed)
    }

    @Test fun modelAllowlist_acceptsGemini4Hydrogen() {
        assertTrue(KumiGeminiPolicy.isModelAllowed("gemini-4-hydrogen"))
    }

    @Test fun modelAllowlist_acceptsGemini35FlashLite() {
        assertTrue(KumiGeminiPolicy.isModelAllowed("gemini-3.5-flash-lite"))
    }

    @Test fun modelAllowlist_acceptsGemini38Flash() {
        assertTrue(KumiGeminiPolicy.isModelAllowed("gemini-3.8-flash"))
    }

    @Test fun modelAllowlist_acceptsGemini4Argon() {
        assertTrue(KumiGeminiPolicy.isModelAllowed("gemini-4-argon"))
    }

    @Test fun modelAllowlist_rejectsDeprecatedGemini25Flash() {
        assertFalse(KumiGeminiPolicy.isModelAllowed("gemini-2.5-flash"))
    }

    @Test fun modelAllowlist_rejectsDeprecatedGemini20Flash() {
        assertFalse(KumiGeminiPolicy.isModelAllowed("gemini-2.0-flash"))
    }

    @Test fun modelAllowlist_rejectsDeprecatedGemini15Pro() {
        assertFalse(KumiGeminiPolicy.isModelAllowed("gemini-1.5-pro"))
    }

    @Test fun modelAllowlist_rejectsBlankAndWhitespace() {
        assertFalse(KumiGeminiPolicy.isModelAllowed(""))
        assertFalse(KumiGeminiPolicy.isModelAllowed(" gemini-4-hydrogen "))
    }

    @Test fun modelAllowlist_rejectsPathTraversalAndSlashes() {
        assertFalse(KumiGeminiPolicy.isModelAllowed("../gemini-4-hydrogen"))
        assertFalse(KumiGeminiPolicy.isModelAllowed("models/gemini-4-hydrogen"))
    }

    @Test fun maxOutputTokens_acceptsMin1() {
        assertEquals(1, KumiGeminiPolicy.parseAndValidateMaxOutputTokens("1"))
    }

    @Test fun maxOutputTokens_acceptsDefault1024() {
        assertEquals(1024, KumiGeminiPolicy.parseAndValidateMaxOutputTokens("1024"))
    }

    @Test fun maxOutputTokens_acceptsMax8192() {
        assertEquals(8192, KumiGeminiPolicy.parseAndValidateMaxOutputTokens("8192"))
    }

    @Test fun maxOutputTokens_rejectsZero() {
        assertNull(KumiGeminiPolicy.parseAndValidateMaxOutputTokens("0"))
    }

    @Test fun maxOutputTokens_rejectsNegative() {
        assertNull(KumiGeminiPolicy.parseAndValidateMaxOutputTokens("-100"))
    }

    @Test fun maxOutputTokens_rejectsAbove8192() {
        assertNull(KumiGeminiPolicy.parseAndValidateMaxOutputTokens("8193"))
    }

    @Test fun maxOutputTokens_rejectsNonNumericAndDecimals() {
        assertNull(KumiGeminiPolicy.parseAndValidateMaxOutputTokens("abc"))
        assertNull(KumiGeminiPolicy.parseAndValidateMaxOutputTokens("1024.5"))
    }

    @Test fun credentialGuard_blocksGoogleApiKey() {
        val key = "AIza" + "SyTestFakeKey0123456789abcdefghijklm"
        val findings = KumiGeminiPolicy.scanCredentials("Usa esta clave $key")
        assertTrue(findings.any { it.ruleId == "google_api_key" })
    }

    @Test fun credentialGuard_blocksPemPrivateKey() {
        val pem = "-----BEGIN RSA PRIVATE KEY-----\nMIIE..."
        val findings = KumiGeminiPolicy.scanCredentials(pem)
        assertTrue(findings.any { it.ruleId == "pem_private_key" })
    }

    @Test fun credentialGuard_blocksJwtToken() {
        val jwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U"
        val findings = KumiGeminiPolicy.scanCredentials("auth=$jwt")
        assertTrue(findings.any { it.ruleId == "jwt_token" })
    }

    @Test fun credentialGuard_blocksBearerHeader() {
        val findings = KumiGeminiPolicy.scanCredentials("Authorization: Bearer AbCdEf1234567890GhIjKl")
        assertTrue(findings.any { it.ruleId == "bearer_token" })
    }

    @Test fun credentialGuard_blocksAwsAccessKey() {
        val findings = KumiGeminiPolicy.scanCredentials("aws=AKIAIOSFODNN7EXAMPLE")
        assertTrue(findings.any { it.ruleId == "aws_access_key" })
    }

    @Test fun credentialGuard_blocksGithubToken() {
        val findings = KumiGeminiPolicy.scanCredentials("ghp_1234567890abcdefghijklmnopQRSTUV")
        assertTrue(findings.any { it.ruleId == "github_token" })
    }

    @Test fun credentialGuard_blocksSkSecretKey() {
        val findings = KumiGeminiPolicy.scanCredentials("sk-proj-1234567890abcdefghijklmnopqrst")
        assertTrue(findings.any { it.ruleId == "openai_or_sk_key" })
    }

    @Test fun credentialGuard_blocksEnvSecretAssignment() {
        val findings = KumiGeminiPolicy.scanCredentials("GEMINI_API_KEY=my_super_secret_value_123")
        assertTrue(findings.any { it.ruleId == "env_secret_assignment" })
    }

    @Test fun credentialGuard_allowsCleanScientificPrompt() {
        val prompt = "Evalúa la distancia de Hamming d y el conjunto ternario de Cantor C_4 para m=167 y m=5000 en MX-SQ-3000_G6."
        assertTrue(KumiGeminiPolicy.scanCredentials(prompt).isEmpty())
    }

    @Test fun liveMode_blockedWithoutExplicitAllowSend() {
        val verdict = KumiGeminiPolicy.evaluateRequest("Consulta válida", "gemini-4-hydrogen", "1024", KumiConsoleMode.LIVE, false)
        assertFalse(verdict.allowed)
        assertTrue(verdict.blockingReasons.any { it.contains("--allow-send") })
    }

    @Test fun liveMode_blockedOnBlankPromptEvenWithAllowSend() {
        val verdict = KumiGeminiPolicy.evaluateRequest("   ", "gemini-4-hydrogen", "1024", KumiConsoleMode.LIVE, true)
        assertFalse(verdict.allowed)
    }

    @Test fun demoMode_generatesOfflineSimulationWithoutNetwork() {
        val verdict = KumiGeminiPolicy.evaluateRequest("Simular m=167", "gemini-4-hydrogen", "1024", KumiConsoleMode.DEMO, false)
        assertTrue(verdict.allowed)
        val out = KumiGeminiPolicy.buildLocalDemoResponse(verdict, "Simular m=167")
        assertTrue(out.contains("--demo"))
        assertTrue(out.contains("SIN RED"))
    }

    @Test fun auditJsonExport_isValidRedactedJsonWithNoApiKeyEmbedded() {
        val fakeKey = "AIza" + "SyNeverLeakThisKey1234567890abcdefgh"
        val verdict = KumiGeminiPolicy.evaluateRequest("Prompt $fakeKey", "gemini-4-hydrogen", "1024", KumiConsoleMode.CHECK, false)
        val jsonStr = KumiGeminiPolicy.buildAuditJson(
            verdict = verdict,
            effectiveModel = "gemini-4-hydrogen",
            failoverTriggered = false,
            status = "BLOCKED",
            outputText = "Blocked prompt containing $fakeKey",
            localChecksPassed = 6,
            localChecksTotal = 6,
            appCheckStatus = AppCheckStatus(true, "DEBUG_APP_CHECK", true),
            timestampIso = "2026-12-17T06:00:00Z"
        )
        assertFalse(jsonStr.contains(fakeKey))
        val parsed = JSONObject(jsonStr)
        assertEquals("kumi_gemini_audit/1.0", parsed.getString("schema_version"))
        assertEquals(false, parsed.getBoolean("api_key_embedded"))
        assertEquals(true, parsed.getBoolean("firebase_ai_logic"))
        assertEquals(6, parsed.getJSONObject("local_additional_checks").getInt("passed"))
    }
}
