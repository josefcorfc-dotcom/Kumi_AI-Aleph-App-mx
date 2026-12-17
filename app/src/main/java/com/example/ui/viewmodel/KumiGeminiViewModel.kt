package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.FirebaseKumiAiGateway
import com.example.ai.KumiAiGateway
import com.example.data.AuditRunStore
import com.example.data.KumiAuditRun
import com.example.security.AppCheckRegistry
import com.example.security.KumiConsoleMode
import com.example.security.KumiGeminiPolicy
import com.example.security.KumiLocalChecks
import com.example.security.KumiPreflightVerdict
import com.example.security.LocalSelfCheckSuiteResult
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "KumiGeminiVM"

sealed interface KumiConsoleRunState {
    data object Idle : KumiConsoleRunState
    data class Running(val activeModel: String, val failoverTriggered: Boolean) : KumiConsoleRunState
    data class Streaming(
        val text: String,
        val activeModel: String,
        val failoverTriggered: Boolean
    ) : KumiConsoleRunState

    data class Completed(
        val text: String,
        val activeModel: String,
        val failoverTriggered: Boolean,
        val verdict: KumiPreflightVerdict,
        val statusCode: String
    ) : KumiConsoleRunState

    data class Blocked(
        val verdict: KumiPreflightVerdict
    ) : KumiConsoleRunState

    data class Error(
        val message: String,
        val activeModel: String,
        val failoverTriggered: Boolean
    ) : KumiConsoleRunState
}

sealed interface AuditRunsUiState {
    data object Loading : AuditRunsUiState
    data class Success(val runs: List<KumiAuditRun>) : AuditRunsUiState
    data class Error(val message: String) : AuditRunsUiState
}

data class KumiGeminiUiState(
    val prompt: String = "",
    val selectedModel: String = KumiGeminiPolicy.DEFAULT_MODEL,
    val maxOutputTokensRaw: String = KumiGeminiPolicy.DEFAULT_OUTPUT_TOKENS.toString(),
    val mode: KumiConsoleMode = KumiConsoleMode.CHECK,
    val allowSend: Boolean = false,
    val runState: KumiConsoleRunState = KumiConsoleRunState.Idle,
    val lastAuditJson: String = "",
    val localChecks: LocalSelfCheckSuiteResult = KumiLocalChecks.runSixAdditionalLocalChecks(),
    val firestoreNotice: String? = null
) {
    val promptUtf8Bytes: Int get() = KumiGeminiPolicy.utf8ByteLength(prompt)
    val livePreflight: KumiPreflightVerdict
        get() = KumiGeminiPolicy.evaluateRequest(
            prompt = prompt,
            modelName = selectedModel,
            maxOutputTokensRaw = maxOutputTokensRaw,
            mode = mode,
            allowSend = allowSend
        )
}

class KumiGeminiViewModel(
    private val aiGateway: KumiAiGateway = FirebaseKumiAiGateway(),
    private val auditRunStore: AuditRunStore? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(KumiGeminiUiState())
    val uiState: StateFlow<KumiGeminiUiState> = _uiState.asStateFlow()

    val savedRunsState: StateFlow<AuditRunsUiState> = if (auditRunStore != null) {
        auditRunStore.observeRuns()
            .map<List<KumiAuditRun>, AuditRunsUiState> { AuditRunsUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(AuditRunsUiState.Error(rootError.message ?: "No se pudo observar el historial de auditoría."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = AuditRunsUiState.Loading
            )
    } else {
        MutableStateFlow<AuditRunsUiState>(AuditRunsUiState.Success(emptyList())).asStateFlow()
    }

    fun onPromptChange(value: String) {
        _uiState.update { it.copy(prompt = value, firestoreNotice = null) }
    }

    fun onModelSelect(modelName: String) {
        _uiState.update { it.copy(selectedModel = modelName, firestoreNotice = null) }
    }

    fun onMaxOutputTokensChange(raw: String) {
        _uiState.update { it.copy(maxOutputTokensRaw = raw, firestoreNotice = null) }
    }

    fun onModeSelect(mode: KumiConsoleMode) {
        _uiState.update { it.copy(mode = mode, firestoreNotice = null) }
    }

    fun onAllowSendToggle(enabled: Boolean) {
        _uiState.update { it.copy(allowSend = enabled, firestoreNotice = null) }
    }

    fun runLocalSelfChecks() {
        val suite = KumiLocalChecks.runSixAdditionalLocalChecks()
        val current = _uiState.value
        val verdict = current.livePreflight
        val json = KumiGeminiPolicy.buildAuditJson(
            verdict = verdict,
            effectiveModel = verdict.requestedModel,
            failoverTriggered = false,
            status = if (suite.allPassed) "LOCAL_CHECKS_OK" else "LOCAL_CHECKS_FAILED",
            outputText = suite.checks.joinToString("\n") { "[${if (it.passed) "OK" else "FAIL"}] ${it.label}: ${it.detail}" },
            localChecksPassed = suite.passed,
            localChecksTotal = suite.total
        )
        _uiState.update {
            it.copy(
                localChecks = suite,
                lastAuditJson = json,
                firestoreNotice = "Comprobaciones locales ejecutadas: ${suite.passed}/${suite.total} superadas."
            )
        }
    }

    fun executeConsoleCommand() {
        val state = _uiState.value
        val verdict = KumiGeminiPolicy.evaluateRequest(
            prompt = state.prompt,
            modelName = state.selectedModel,
            maxOutputTokensRaw = state.maxOutputTokensRaw,
            mode = state.mode,
            allowSend = state.allowSend
        )
        val localSuite = KumiLocalChecks.runSixAdditionalLocalChecks()

        if (!verdict.allowed) {
            val blockedSummary = verdict.blockingReasons.joinToString("\n")
            val json = KumiGeminiPolicy.buildAuditJson(
                verdict = verdict,
                effectiveModel = verdict.requestedModel,
                failoverTriggered = false,
                status = "BLOCKED",
                outputText = blockedSummary,
                localChecksPassed = localSuite.passed,
                localChecksTotal = localSuite.total
            )
            _uiState.update {
                it.copy(
                    runState = KumiConsoleRunState.Blocked(verdict),
                    lastAuditJson = json,
                    localChecks = localSuite
                )
            }
            return
        }

        when (state.mode) {
            KumiConsoleMode.CHECK -> {
                val report = buildString {
                    appendLine("[KUMI_GEMINI --check · VERIFICACIÓN LOCAL SIN RED]")
                    appendLine("Estado: APTO (${verdict.passedCount}/${verdict.totalCount} controles de política · ${localSuite.passed}/${localSuite.total} comprobaciones locales)")
                    verdict.checks.forEach { check ->
                        appendLine("• [${if (check.passed) "PASS" else "FAIL"}] ${check.label}: ${check.detail}")
                    }
                    appendLine("• App Check: ${AppCheckRegistry.status.providerMode} (Firebase init=${AppCheckRegistry.status.firebaseInitialized})")
                }
                val json = KumiGeminiPolicy.buildAuditJson(
                    verdict = verdict,
                    effectiveModel = verdict.requestedModel,
                    failoverTriggered = false,
                    status = "PASSED",
                    outputText = report,
                    localChecksPassed = localSuite.passed,
                    localChecksTotal = localSuite.total
                )
                _uiState.update {
                    it.copy(
                        runState = KumiConsoleRunState.Completed(
                            text = report,
                            activeModel = verdict.requestedModel,
                            failoverTriggered = false,
                            verdict = verdict,
                            statusCode = "PASSED"
                        ),
                        lastAuditJson = json,
                        localChecks = localSuite
                    )
                }
            }

            KumiConsoleMode.DEMO -> {
                val demoOutput = KumiGeminiPolicy.buildLocalDemoResponse(verdict, state.prompt)
                val json = KumiGeminiPolicy.buildAuditJson(
                    verdict = verdict,
                    effectiveModel = verdict.requestedModel,
                    failoverTriggered = false,
                    status = "DEMO_OK",
                    outputText = demoOutput,
                    localChecksPassed = localSuite.passed,
                    localChecksTotal = localSuite.total
                )
                _uiState.update {
                    it.copy(
                        runState = KumiConsoleRunState.Completed(
                            text = demoOutput,
                            activeModel = verdict.requestedModel,
                            failoverTriggered = false,
                            verdict = verdict,
                            statusCode = "DEMO_OK"
                        ),
                        lastAuditJson = json,
                        localChecks = localSuite
                    )
                }
            }

            KumiConsoleMode.LIVE -> {
                val tokens = verdict.maxOutputTokens ?: KumiGeminiPolicy.DEFAULT_OUTPUT_TOKENS
                viewModelScope.launch {
                    _uiState.update {
                        it.copy(
                            runState = KumiConsoleRunState.Running(
                                activeModel = verdict.requestedModel,
                                failoverTriggered = false
                            ),
                            localChecks = localSuite
                        )
                    }
                    var latestModel = verdict.requestedModel
                    var latestFailover = false
                    var finalOutput = ""
                    try {
                        aiGateway.streamPrompt(
                            prompt = state.prompt,
                            requestedModel = verdict.requestedModel,
                            maxOutputTokens = tokens
                        ).collect { event ->
                            latestModel = event.activeModel
                            latestFailover = event.failoverTriggered
                            finalOutput = event.accumulatedText
                            if (!event.completed) {
                                _uiState.update {
                                    it.copy(
                                        runState = KumiConsoleRunState.Streaming(
                                            text = event.accumulatedText,
                                            activeModel = event.activeModel,
                                            failoverTriggered = event.failoverTriggered
                                        )
                                    )
                                }
                            }
                        }

                        if (finalOutput.isBlank()) {
                            val errMsg = "El modelo devolvió una respuesta vacía."
                            val json = KumiGeminiPolicy.buildAuditJson(
                                verdict = verdict,
                                effectiveModel = latestModel,
                                failoverTriggered = latestFailover,
                                status = "ERROR",
                                outputText = errMsg,
                                localChecksPassed = localSuite.passed,
                                localChecksTotal = localSuite.total
                            )
                            _uiState.update {
                                it.copy(
                                    runState = KumiConsoleRunState.Error(errMsg, latestModel, latestFailover),
                                    lastAuditJson = json
                                )
                            }
                        } else {
                            val json = KumiGeminiPolicy.buildAuditJson(
                                verdict = verdict,
                                effectiveModel = latestModel,
                                failoverTriggered = latestFailover,
                                status = "LIVE_OK",
                                outputText = finalOutput,
                                localChecksPassed = localSuite.passed,
                                localChecksTotal = localSuite.total
                            )
                            _uiState.update {
                                it.copy(
                                    runState = KumiConsoleRunState.Completed(
                                        text = finalOutput,
                                        activeModel = latestModel,
                                        failoverTriggered = latestFailover,
                                        verdict = verdict,
                                        statusCode = "LIVE_OK"
                                    ),
                                    lastAuditJson = json
                                )
                            }
                        }
                    } catch (e: TimeoutCancellationException) {
                        Log.e(TAG, "Kumi Gemini streaming timed out after failover", e)
                        val msg = "Tiempo de espera agotado tras conmutar a ${KumiGeminiPolicy.FALLBACK_MODEL}. Intente de nuevo."
                        val json = KumiGeminiPolicy.buildAuditJson(
                            verdict = verdict,
                            effectiveModel = KumiGeminiPolicy.FALLBACK_MODEL,
                            failoverTriggered = true,
                            status = "ERROR",
                            outputText = msg,
                            localChecksPassed = localSuite.passed,
                            localChecksTotal = localSuite.total
                        )
                        _uiState.update {
                            it.copy(
                                runState = KumiConsoleRunState.Error(msg, KumiGeminiPolicy.FALLBACK_MODEL, true),
                                lastAuditJson = json
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Kumi Gemini live streaming failed", e)
                        val msg = e.localizedMessage ?: "Fallo en Firebase AI Logic / App Check."
                        val json = KumiGeminiPolicy.buildAuditJson(
                            verdict = verdict,
                            effectiveModel = latestModel,
                            failoverTriggered = latestFailover,
                            status = "ERROR",
                            outputText = msg,
                            localChecksPassed = localSuite.passed,
                            localChecksTotal = localSuite.total
                        )
                        _uiState.update {
                            it.copy(
                                runState = KumiConsoleRunState.Error(msg, latestModel, latestFailover),
                                lastAuditJson = json
                            )
                        }
                    }
                }
            }
        }
    }

    fun exportAuditJsonNow(): String {
        val state = _uiState.value
        if (state.lastAuditJson.isNotBlank()) return state.lastAuditJson
        val verdict = state.livePreflight
        val json = KumiGeminiPolicy.buildAuditJson(
            verdict = verdict,
            effectiveModel = verdict.requestedModel,
            failoverTriggered = false,
            status = if (verdict.allowed) "READY" else "BLOCKED",
            outputText = "",
            localChecksPassed = state.localChecks.passed,
            localChecksTotal = state.localChecks.total
        )
        _uiState.update { it.copy(lastAuditJson = json) }
        return json
    }

    fun persistCurrentRunToFirestore() {
        val store = auditRunStore ?: run {
            _uiState.update { it.copy(firestoreNotice = "Almacenamiento Firestore no conectado en esta instancia.") }
            return
        }
        val state = _uiState.value
        val verdict = state.livePreflight
        val (effectiveModel, failoverUsed, statusCode, summaryText) = when (val run = state.runState) {
            is KumiConsoleRunState.Completed -> Quadruple(run.activeModel, run.failoverTriggered, run.statusCode, run.text.take(400))
            is KumiConsoleRunState.Blocked -> Quadruple(verdict.requestedModel, false, "BLOCKED", run.verdict.blockingReasons.joinToString("; ").take(400))
            is KumiConsoleRunState.Error -> Quadruple(run.activeModel, run.failoverTriggered, "ERROR", run.message.take(400))
            else -> Quadruple(verdict.requestedModel, false, "PASSED", "Registro Kumi · Gemini (${state.mode.cliFlag}) ${state.localChecks.passed}/${state.localChecks.total} checks.")
        }

        viewModelScope.launch {
            val result = store.saveRun(
                KumiAuditRun(
                    mode = state.mode.firestoreValue,
                    requestedModel = verdict.requestedModel,
                    effectiveModel = effectiveModel,
                    failoverUsed = failoverUsed,
                    allowSend = verdict.allowSend,
                    maxOutputTokens = (verdict.maxOutputTokens ?: KumiGeminiPolicy.DEFAULT_OUTPUT_TOKENS).toLong(),
                    promptBytes = verdict.promptUtf8Bytes.toLong(),
                    checksPassed = verdict.passedCount.toLong(),
                    checksTotal = verdict.totalCount.toLong(),
                    verdict = statusCode,
                    summary = summaryText
                )
            )
            _uiState.update {
                it.copy(
                    firestoreNotice = result.fold(
                        onSuccess = { "Evidencia guardada en Firestore (redacted, sin credenciales)." },
                        onFailure = { err -> "Error Firestore: ${err.localizedMessage ?: "No se pudo guardar."}" }
                    )
                )
            }
        }
    }

    fun deleteAuditRun(runId: String) {
        val store = auditRunStore ?: return
        viewModelScope.launch {
            val result = store.deleteRun(runId)
            _uiState.update {
                it.copy(
                    firestoreNotice = result.fold(
                        onSuccess = { "Registro eliminado de Firestore." },
                        onFailure = { err -> "Error al eliminar: ${err.localizedMessage ?: "Fallo de permisos."}" }
                    )
                )
            }
        }
    }

    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
