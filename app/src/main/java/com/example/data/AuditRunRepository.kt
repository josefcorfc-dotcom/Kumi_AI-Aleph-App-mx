package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.security.KumiGeminiPolicy
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class KumiAuditRun(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = "check",
    val requestedModel: String = KumiGeminiPolicy.DEFAULT_MODEL,
    val effectiveModel: String = KumiGeminiPolicy.DEFAULT_MODEL,
    val failoverUsed: Boolean = false,
    val allowSend: Boolean = false,
    val maxOutputTokens: Long = KumiGeminiPolicy.DEFAULT_OUTPUT_TOKENS.toLong(),
    val promptBytes: Long = 0L,
    val checksPassed: Long = 0L,
    val checksTotal: Long = 6L,
    val verdict: String = "PASSED",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

interface AuditRunStore {
    fun observeRuns(): Flow<List<KumiAuditRun>>
    suspend fun saveRun(run: KumiAuditRun): Result<Unit>
    suspend fun updateSummary(runId: String, summary: String): Result<Unit>
    suspend fun deleteRun(runId: String): Result<Unit>
}

class AuditRunRepository(private val db: FirebaseFirestore) : AuditRunStore {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Debe iniciar sesión con Google antes de acceder a Firestore.")

    override fun observeRuns(): Flow<List<KumiAuditRun>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/audit_runs"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("audit_runs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        KumiAuditRun::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun saveRun(run: KumiAuditRun): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/audit_runs"
        return try {
            val uid = requireUserId()
            val sanitizedSummary = KumiGeminiPolicy.redactPromptForLog(run.summary)
                .trim()
                .ifBlank { "Ejecución Kumi · Gemini (${run.mode})" }
                .take(1000)
            val safeReqModel = if (KumiGeminiPolicy.isModelAllowed(run.requestedModel)) {
                run.requestedModel
            } else {
                KumiGeminiPolicy.DEFAULT_MODEL
            }
            val safeEffModel = if (KumiGeminiPolicy.isModelAllowed(run.effectiveModel)) {
                run.effectiveModel
            } else {
                KumiGeminiPolicy.FALLBACK_MODEL
            }
            val safeTokens = run.maxOutputTokens.coerceIn(
                KumiGeminiPolicy.MIN_OUTPUT_TOKENS.toLong(),
                KumiGeminiPolicy.MAX_OUTPUT_TOKENS.toLong()
            )
            val safeBytes = run.promptBytes.coerceIn(0L, KumiGeminiPolicy.MAX_PROMPT_UTF8_BYTES.toLong())
            val safeTotal = run.checksTotal.coerceIn(1L, 100L)
            val safePassed = run.checksPassed.coerceIn(0L, safeTotal)
            val safeMode = if (run.mode in listOf("check", "demo", "live")) run.mode else "check"
            val safeVerdict = if (run.verdict in listOf("PASSED", "BLOCKED", "DEMO_OK", "LIVE_OK", "ERROR")) {
                run.verdict
            } else {
                "PASSED"
            }

            val docRef = db.collection("users").document(uid).collection("audit_runs").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "mode" to safeMode,
                "requestedModel" to safeReqModel,
                "effectiveModel" to safeEffModel,
                "failoverUsed" to run.failoverUsed,
                "allowSend" to run.allowSend,
                "maxOutputTokens" to safeTokens,
                "promptBytes" to safeBytes,
                "checksPassed" to safePassed,
                "checksTotal" to safeTotal,
                "verdict" to safeVerdict,
                "summary" to sanitizedSummary,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateSummary(runId: String, summary: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/audit_runs/$runId"
        return try {
            val uid = requireUserId()
            require(runId.isNotBlank()) { "runId no puede estar vacío" }
            val sanitizedSummary = KumiGeminiPolicy.redactPromptForLog(summary).trim().take(1000)
            require(sanitizedSummary.isNotEmpty()) { "El resumen no puede estar vacío" }
            val docRef = db.collection("users").document(uid).collection("audit_runs").document(runId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "summary" to sanitizedSummary,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteRun(runId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/audit_runs/$runId"
        return try {
            val uid = requireUserId()
            require(runId.isNotBlank()) { "runId no puede estar vacío" }
            val docRef = db.collection("users").document(uid).collection("audit_runs").document(runId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
