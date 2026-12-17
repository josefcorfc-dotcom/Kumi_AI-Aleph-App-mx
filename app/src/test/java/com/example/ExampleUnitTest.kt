package com.example

import com.example.security.KumiGeminiPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun defaultModelAndFallbackArePinned() {
        assertEquals("gemini-4-hydrogen", KumiGeminiPolicy.DEFAULT_MODEL)
        assertEquals("gemini-3.5-flash-lite", KumiGeminiPolicy.FALLBACK_MODEL)
    }
}
