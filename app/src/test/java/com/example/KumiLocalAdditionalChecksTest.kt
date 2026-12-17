package com.example

import com.example.security.KumiLocalChecks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 6 additional deterministic local verification checks for the Kumi · Gemini console.
 */
class KumiLocalAdditionalChecksTest {

    @Test fun localCheck1_noEmbeddedGeminiApiKeyInApk() {
        val suite = KumiLocalChecks.runSixAdditionalLocalChecks()
        val check = suite.checks.first { it.id == "local_check_1_no_api_key" }
        assertTrue(check.detail, check.passed)
    }

    @Test fun localCheck2_utf8ByteBoundary32000() {
        val suite = KumiLocalChecks.runSixAdditionalLocalChecks()
        val check = suite.checks.first { it.id == "local_check_2_utf8_32000" }
        assertTrue(check.detail, check.passed)
    }

    @Test fun localCheck3_modelAllowlistAndFlashLiteFallback() {
        val suite = KumiLocalChecks.runSixAdditionalLocalChecks()
        val check = suite.checks.first { it.id == "local_check_3_model_allowlist" }
        assertTrue(check.detail, check.passed)
    }

    @Test fun localCheck4_maxOutputTokensStrictBounds() {
        val suite = KumiLocalChecks.runSixAdditionalLocalChecks()
        val check = suite.checks.first { it.id == "local_check_4_max_output_tokens" }
        assertTrue(check.detail, check.passed)
    }

    @Test fun localCheck5_credentialBlockerZeroRawLeak() {
        val suite = KumiLocalChecks.runSixAdditionalLocalChecks()
        val check = suite.checks.first { it.id == "local_check_5_credential_blocker" }
        assertTrue(check.detail, check.passed)
    }

    @Test fun localCheck6_offlineModesAndExplicitAllowSendGate() {
        val suite = KumiLocalChecks.runSixAdditionalLocalChecks()
        val check = suite.checks.first { it.id == "local_check_6_offline_and_gate" }
        assertEquals(6, suite.total)
        assertEquals(6, suite.passed)
        assertTrue(check.detail, check.passed)
    }
}
