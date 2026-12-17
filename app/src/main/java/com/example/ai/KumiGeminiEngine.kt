package com.example.ai

import android.util.Log
import com.example.security.KumiGeminiPolicy
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "KumiGeminiEngine"
internal const val PRIMARY_TIMEOUT_MS = 25_000L
internal const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class KumiStreamEvent(
    val activeModel: String,
    val failoverTriggered: Boolean,
    val deltaText: String = "",
    val accumulatedText: String = "",
    val completed: Boolean = false
)

interface KumiAiGateway {
    fun streamPrompt(
        prompt: String,
        requestedModel: String,
        maxOutputTokens: Int
    ): Flow<KumiStreamEvent>
}

object KumiFailoverClassifier {
    fun thinkingLevelForModel(modelName: String): ThinkingLevel =
        when (modelName) {
            KumiGeminiPolicy.FALLBACK_MODEL -> ThinkingLevel.MINIMAL
            else -> ThinkingLevel.LOW
        }

    fun isTransientAiFailure(e: Throwable): Boolean {
        if (e is TimeoutCancellationException || e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        val msg = e.message.orEmpty().lowercase()
        if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
            return false
        }
        if (e is ServerException) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in msg }
        }
        return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
            TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in msg }
    }
}

class FirebaseKumiAiGateway(
    private val primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
    private val fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS
) : KumiAiGateway {

    private val systemPrompt = content {
        text(
            "Eres la consola Kumi · Gemini del proyecto NeuroBIN (Nodo MX-SQ-3000_G6, " +
                "autoría conceptual de José Francisco Cantoriano Leyva, ORCID 0009-0007-6963-1205). " +
                "Responde con rigor matemático y de seguridad, distinguiendo el postulado conceptual, " +
                "la formalización operativa (vectores binarios m, Hamming d, semejanza β=1−d/m, Cantor C_n) " +
                "y los controles pendientes. Nunca solicites ni repitas credenciales o secretos."
        )
    }

    private fun buildModel(modelName: String, maxTokens: Int): GenerativeModel {
        val level = KumiFailoverClassifier.thinkingLevelForModel(modelName)
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )
    }

    override fun streamPrompt(
        prompt: String,
        requestedModel: String,
        maxOutputTokens: Int
    ): Flow<KumiStreamEvent> = flow {
        val primaryName = if (KumiGeminiPolicy.isModelAllowed(requestedModel)) {
            requestedModel
        } else {
            KumiGeminiPolicy.DEFAULT_MODEL
        }
        val fallbackName = KumiGeminiPolicy.FALLBACK_MODEL

        val primaryAttempt: Boolean = try {
            val primaryModel = buildModel(primaryName, maxOutputTokens)
            val buffer = StringBuilder()
            withTimeout(primaryTimeoutMs) {
                primaryModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(
                            KumiStreamEvent(
                                activeModel = primaryName,
                                failoverTriggered = false,
                                deltaText = delta,
                                accumulatedText = buffer.toString(),
                                completed = false
                            )
                        )
                    }
                }
            }
            emit(
                KumiStreamEvent(
                    activeModel = primaryName,
                    failoverTriggered = false,
                    accumulatedText = buffer.toString(),
                    completed = true
                )
            )
            true
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (primaryName == fallbackName) throw e
            Log.w(TAG, "Primary model $primaryName timed out after ${primaryTimeoutMs}ms; failing over to $fallbackName", e)
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (primaryName == fallbackName || !KumiFailoverClassifier.isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model $primaryName transient error; failing over to $fallbackName", e)
            false
        }

        if (!primaryAttempt) {
            val fallbackModel = buildModel(fallbackName, maxOutputTokens)
            val buffer = StringBuilder()
            withTimeout(fallbackTimeoutMs) {
                fallbackModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(
                            KumiStreamEvent(
                                activeModel = fallbackName,
                                failoverTriggered = true,
                                deltaText = delta,
                                accumulatedText = buffer.toString(),
                                completed = false
                            )
                        )
                    }
                }
            }
            emit(
                KumiStreamEvent(
                    activeModel = fallbackName,
                    failoverTriggered = true,
                    accumulatedText = buffer.toString(),
                    completed = true
                )
            )
        }
    }
}
