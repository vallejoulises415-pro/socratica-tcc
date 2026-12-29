package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.ChatMessage
import com.example.model.ImpulseType
import com.example.model.MessageSender
import com.example.model.SessionMode
import com.example.model.SessionStage
import com.example.model.SessionStatus
import com.example.model.TherapistActor
import com.example.model.TherapySession
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class TherapyRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Debes iniciar sesión con Google para guardar tus sesiones.")
        }
        return uid
    }

    private fun sessionsCollection(uid: String) =
        db.collection("users").document(uid).collection("sessions")

    private fun messagesCollection(uid: String, sessionId: String) =
        sessionsCollection(uid).document(sessionId).collection("messages")

    fun observeSessions(): Flow<List<TherapySession>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sessions"
        emitAll(
            sessionsCollection(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TherapySession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSession(sessionId: String): Flow<TherapySession?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sessions/$sessionId"
        emitAll(
            sessionsCollection(uid).document(sessionId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        TherapySession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(sessionId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sessions/$sessionId/messages"
        emitAll(
            messagesCollection(uid, sessionId)
                .orderBy("seqOrder", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createSession(mode: SessionMode): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions"
        return try {
            val uid = requireUserId()
            val sessionId = "sess_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val docRef = sessionsCollection(uid).document(sessionId)
            path = docRef.path

            val initialStage = if (mode == SessionMode.SOCRATIC_CBT) {
                SessionStage.INTAKE_EVENT
            } else {
                SessionStage.FREUD_EXPLORE
            }
            val initialActor = if (mode == SessionMode.SOCRATIC_CBT) {
                TherapistActor.SOCRATIC_CBT
            } else {
                TherapistActor.FREUD
            }
            val initialTitle = if (mode == SessionMode.SOCRATIC_CBT) {
                "Sesión socrática TCC"
            } else {
                "Sesión en el diván"
            }

            val payload = mapOf(
                "userId" to uid,
                "mode" to mode.name,
                "title" to initialTitle,
                "status" to SessionStatus.IN_PROGRESS.name,
                "stage" to initialStage.name,
                "activeActor" to initialActor.name,
                "triggerEvent" to "",
                "automaticThought" to "",
                "primaryEmotion" to "",
                "initialIntensity" to 0L,
                "evidenceSummary" to "",
                "utilitySummary" to "",
                "worstCaseSummary" to "",
                "userConclusion" to "",
                "finalEmotion" to "",
                "finalIntensity" to 0L,
                "concreteAction" to "",
                "actionDone" to false,
                "detectedPatterns" to emptyList<String>(),
                "overanalysisCount" to 0L,
                "impulseType" to ImpulseType.NONE.name,
                "handoverTriggered" to false,
                "regulationTechnique" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val welcomeMsg = if (mode == SessionMode.SOCRATIC_CBT) {
                "Bienvenido a tu sesión de reestructuración cognitivo-conductual.\n\nNo vengo a decirte qué pensar, sino a hacerte preguntas precisas para que tú mismo descubras claridad y construyas una nueva perspectiva.\n\nPara empezar: ¿cuál fue el evento desencadenante concreto (qué pasó, dónde y con quién) que detonó tu malestar?"
            } else {
                "Tome asiento, por favor. Aquí examinaremos aquello que se filtra entre líneas: algún sueño reciente, un lapsus, una frase que insiste en repetirse o un patrón que vuelve una y otra vez.\n\nEso sí, le advierto desde el inicio: comprender sin actuar es una forma elegante de resistencia. ¿Qué sueño, desliz o patrón trae hoy a consulta?"
            }

            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val msgRef = messagesCollection(uid, sessionId).document(msgId)
            val msgPayload = mapOf(
                "userId" to uid,
                "sessionId" to sessionId,
                "sender" to MessageSender.ASSISTANT.name,
                "author" to initialActor.displayName,
                "content" to welcomeMsg,
                "stageTag" to initialStage.name,
                "seqOrder" to 1L,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(docRef, payload)
            batch.set(msgRef, msgPayload)
            batch.commit().await()

            Result.success(sessionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        sessionId: String,
        sender: MessageSender,
        author: String,
        content: String,
        stageTag: String,
        seqOrder: Long
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID vacío" }
            val trimmed = content.trim().take(6000)
            require(trimmed.isNotEmpty()) { "Mensaje vacío" }
            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val msgRef = messagesCollection(uid, sessionId).document(msgId)
            path = msgRef.path

            val payload = mapOf(
                "userId" to uid,
                "sessionId" to sessionId,
                "sender" to sender.name,
                "author" to author.take(80),
                "content" to trimmed,
                "stageTag" to stageTag.take(60),
                "seqOrder" to seqOrder.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(payload).await()
            Result.success(msgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSessionFields(
        sessionId: String,
        fields: Map<String, Any>
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID vacío" }
            val docRef = sessionsCollection(uid).document(sessionId)
            path = docRef.path

            val sanitized = fields.toMutableMap()
            sanitized["updatedAt"] = FieldValue.serverTimestamp()
            docRef.update(sanitized).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleActionDone(sessionId: String, done: Boolean): Result<Unit> {
        return updateSessionFields(sessionId, mapOf("actionDone" to done))
    }

    suspend fun deleteSession(sessionId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val sessRef = sessionsCollection(uid).document(sessionId)
            path = sessRef.path

            val msgs = messagesCollection(uid, sessionId).get().await()
            val batch = db.batch()
            for (doc in msgs.documents) {
                batch.delete(doc.reference)
            }
            batch.delete(sessRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
