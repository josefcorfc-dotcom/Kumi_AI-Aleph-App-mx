package com.example

import com.example.ai.KumiAiGateway
import com.example.ai.KumiFailoverClassifier
import com.example.ai.KumiStreamEvent
import com.example.data.AuditRunStore
import com.example.data.KumiAuditRun
import com.example.security.KumiConsoleMode
import com.example.security.KumiGeminiPolicy
import com.example.ui.viewmodel.KumiConsoleRunState
import com.example.ui.viewmodel.KumiGeminiViewModel
import com.google.firebase.ai.type.ThinkingLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KumiGeminiEngineAndViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeGateway(
        private val onStream: (String, String, Int) -> Flow<KumiStreamEvent>
    ) : KumiAiGateway {
        var callCount: Int = 0
            private set

        override fun streamPrompt(
            prompt: String,
            requestedModel: String,
            maxOutputTokens: Int
        ): Flow<KumiStreamEvent> {
            callCount++
            return onStream(prompt, requestedModel, maxOutputTokens)
        }
    }

    private class FakeAuditRunStore : AuditRunStore {
        val runs = MutableStateFlow<List<KumiAuditRun>>(emptyList())
        override fun observeRuns(): Flow<List<KumiAuditRun>> = runs
        override suspend fun saveRun(run: KumiAuditRun): Result<Unit> {
            runs.value = runs.value + run.copy(id = "run_${runs.value.size + 1}")
            return Result.success(Unit)
        }

        override suspend fun updateSummary(runId: String, summary: String): Result<Unit> = Result.success(Unit)
        override suspend fun deleteRun(runId: String): Result<Unit> {
            runs.value = runs.value.filterNot { it.id == runId }
            return Result.success(Unit)
        }
    }

    @Test fun thinkingLevel_primaryUsesLow() {
        assertEquals(ThinkingLevel.LOW, KumiFailoverClassifier.thinkingLevelForModel("gemini-4-hydrogen"))
        assertEquals(ThinkingLevel.LOW, KumiFailoverClassifier.thinkingLevelForModel("gemini-3.8-flash"))
        assertEquals(ThinkingLevel.LOW, KumiFailoverClassifier.thinkingLevelForModel("gemini-4-argon"))
    }

    @Test fun thinkingLevel_flashLiteUsesMinimal() {
        assertEquals(ThinkingLevel.MINIMAL, KumiFailoverClassifier.thinkingLevelForModel("gemini-3.5-flash-lite"))
    }

    @Test fun failoverClassifier_recognizes429And503AsTransient() {
        assertTrue(KumiFailoverClassifier.isTransientAiFailure(RuntimeException("HTTP 429 quota exceeded")))
        assertTrue(KumiFailoverClassifier.isTransientAiFailure(RuntimeException("503 Service Unavailable")))
        assertTrue(KumiFailoverClassifier.isTransientAiFailure(RuntimeException("504 Deadline exceeded")))
    }

    @Test fun failoverClassifier_neverFallsBackOn400Or403OrAppCheck() {
        assertFalse(KumiFailoverClassifier.isTransientAiFailure(RuntimeException("HTTP 400 Invalid argument")))
        assertFalse(KumiFailoverClassifier.isTransientAiFailure(RuntimeException("HTTP 401 Unauthorized")))
        assertFalse(KumiFailoverClassifier.isTransientAiFailure(RuntimeException("HTTP 403 App Check token rejected")))
    }

    @Test fun viewModel_checkModeExecutesOfflineWithZeroNetworkCalls() = runTest {
        val gateway = FakeGateway { _, _, _ -> flow {} }
        val vm = KumiGeminiViewModel(aiGateway = gateway)
        vm.onModeSelect(KumiConsoleMode.CHECK)
        vm.onPromptChange("Revisar Cantor C_4")
        vm.executeConsoleCommand()
        advanceUntilIdle()
        assertEquals(0, gateway.callCount)
        assertTrue(vm.uiState.value.runState is KumiConsoleRunState.Completed)
    }

    @Test fun viewModel_demoModeExecutesOfflineWithZeroNetworkCalls() = runTest {
        val gateway = FakeGateway { _, _, _ -> flow {} }
        val vm = KumiGeminiViewModel(aiGateway = gateway)
        vm.onModeSelect(KumiConsoleMode.DEMO)
        vm.onPromptChange("Simulación local")
        vm.executeConsoleCommand()
        advanceUntilIdle()
        assertEquals(0, gateway.callCount)
        val completed = vm.uiState.value.runState as KumiConsoleRunState.Completed
        assertEquals("DEMO_OK", completed.statusCode)
    }

    @Test fun viewModel_liveModeBlockedWhenAllowSendIsFalse() = runTest {
        val gateway = FakeGateway { _, _, _ -> flow {} }
        val vm = KumiGeminiViewModel(aiGateway = gateway)
        vm.onModeSelect(KumiConsoleMode.LIVE)
        vm.onAllowSendToggle(false)
        vm.onPromptChange("Consultar telemetría")
        vm.executeConsoleCommand()
        advanceUntilIdle()
        assertEquals(0, gateway.callCount)
        assertTrue(vm.uiState.value.runState is KumiConsoleRunState.Blocked)
    }

    @Test fun viewModel_liveModeStreamsPrimaryModelSuccessfully() = runTest {
        val gateway = FakeGateway { _, model, _ ->
            flow {
                emit(KumiStreamEvent(model, false, "Hola ", "Hola ", false))
                emit(KumiStreamEvent(model, false, "NeuroBIN", "Hola NeuroBIN", false))
                emit(KumiStreamEvent(model, false, "", "Hola NeuroBIN", true))
            }
        }
        val vm = KumiGeminiViewModel(aiGateway = gateway)
        vm.onModeSelect(KumiConsoleMode.LIVE)
        vm.onAllowSendToggle(true)
        vm.onPromptChange("Auditar nodo")
        vm.executeConsoleCommand()
        advanceUntilIdle()
        assertEquals(1, gateway.callCount)
        val completed = vm.uiState.value.runState as KumiConsoleRunState.Completed
        assertEquals("Hola NeuroBIN", completed.text)
        assertEquals("gemini-4-hydrogen", completed.activeModel)
        assertFalse(completed.failoverTriggered)
    }

    @Test fun viewModel_liveModeRecordsAutomaticFailoverToFlashLiteInStateAndJson() = runTest {
        val gateway = FakeGateway { _, _, _ ->
            flow {
                emit(KumiStreamEvent(KumiGeminiPolicy.FALLBACK_MODEL, true, "Respuesta ", "Respuesta ", false))
                emit(KumiStreamEvent(KumiGeminiPolicy.FALLBACK_MODEL, true, "failover", "Respuesta failover", false))
                emit(KumiStreamEvent(KumiGeminiPolicy.FALLBACK_MODEL, true, "", "Respuesta failover", true))
            }
        }
        val vm = KumiGeminiViewModel(aiGateway = gateway)
        vm.onModeSelect(KumiConsoleMode.LIVE)
        vm.onAllowSendToggle(true)
        vm.onPromptChange("Prueba conmutación")
        vm.executeConsoleCommand()
        advanceUntilIdle()
        val completed = vm.uiState.value.runState as KumiConsoleRunState.Completed
        assertEquals("gemini-3.5-flash-lite", completed.activeModel)
        assertTrue(completed.failoverTriggered)
        val json = JSONObject(vm.uiState.value.lastAuditJson)
        assertEquals("gemini-3.5-flash-lite", json.getString("effective_model"))
        assertTrue(json.getBoolean("failover_triggered"))
    }

    @Test fun viewModel_liveModeSurfacesAuthenticErrorOnFailure() = runTest {
        val gateway = FakeGateway { _, _, _ ->
            flow { throw IllegalStateException("HTTP 403 App Check attestation failed") }
        }
        val vm = KumiGeminiViewModel(aiGateway = gateway)
        vm.onModeSelect(KumiConsoleMode.LIVE)
        vm.onAllowSendToggle(true)
        vm.onPromptChange("Probar error real")
        vm.executeConsoleCommand()
        advanceUntilIdle()
        val err = vm.uiState.value.runState as KumiConsoleRunState.Error
        assertTrue(err.message.contains("403"))
    }

    @Test fun viewModel_liveModeRejectsCredentialBeforeCallingGateway() = runTest {
        val gateway = FakeGateway { _, _, _ -> flow {} }
        val vm = KumiGeminiViewModel(aiGateway = gateway)
        val key = "AIza" + "SyBlockedBeforeNetwork1234567890abcd"
        vm.onModeSelect(KumiConsoleMode.LIVE)
        vm.onAllowSendToggle(true)
        vm.onPromptChange("key=$key")
        vm.executeConsoleCommand()
        advanceUntilIdle()
        assertEquals(0, gateway.callCount)
        assertTrue(vm.uiState.value.runState is KumiConsoleRunState.Blocked)
    }

    @Test fun viewModel_exportAuditJsonNowProducesValidJson() {
        val vm = KumiGeminiViewModel()
        val json = vm.exportAuditJsonNow()
        val parsed = JSONObject(json)
        assertEquals("MX-SQ-3000_G6", parsed.getString("node_id"))
        assertEquals(false, parsed.getBoolean("api_key_embedded"))
    }

    @Test fun viewModel_persistsRedactedRunToAuditStore() = runTest {
        val store = FakeAuditRunStore()
        val vm = KumiGeminiViewModel(auditRunStore = store)
        vm.onModeSelect(KumiConsoleMode.CHECK)
        vm.onPromptChange("Evidencia piloto Frankfurt")
        vm.executeConsoleCommand()
        vm.persistCurrentRunToFirestore()
        advanceUntilIdle()
        assertEquals(1, store.runs.value.size)
        assertEquals("check", store.runs.value.first().mode)
    }

    @Test fun viewModel_deletesAuditRunFromStore() = runTest {
        val store = FakeAuditRunStore()
        val vm = KumiGeminiViewModel(auditRunStore = store)
        vm.executeConsoleCommand()
        vm.persistCurrentRunToFirestore()
        advanceUntilIdle()
        val id = store.runs.value.first().id
        vm.deleteAuditRun(id)
        advanceUntilIdle()
        assertTrue(store.runs.value.isEmpty())
    }
}
