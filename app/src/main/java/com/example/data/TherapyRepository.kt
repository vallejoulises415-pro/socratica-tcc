package com.example.data

import android.content.Context
import com.example.R
import com.example.auth.AuthProviderMode
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.ChatMessage
import com.example.model.ImpulseType
import com.example.model.MessageSender
import com.example.model.SessionMode
import com.example.model.SessionStage
import com.example.model.SessionStartPreset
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

class TherapyRepository private constructor(
    private val db: FirebaseFirestore?,
    private val localStore: LocalTherapyStore?,
    private val localUserId: String?
) {

    constructor(db: FirebaseFirestore) : this(
        db = db,
        localStore = null,
        localUserId = null
    )

    constructor(
        context: Context,
        authMode: AuthProviderMode,
        userId: String
    ) : this(
        db = if (authMode == AuthProviderMode.GOOGLE) {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        } else {
            null
        },
        localStore = if (authMode == AuthProviderMode.NICKNAME) {
            LocalTherapyStore(context.applicationContext, userId)
        } else {
            null
        },
        localUserId = if (authMode == AuthProviderMode.NICKNAME) userId else null
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        val local = localUserId
        if (!local.isNullOrBlank()) return local
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Debes iniciar sesión con tu nickname o con Google para guardar tus sesiones.")
        }
        return uid
    }

    private fun sessionsCollection(uid: String) =
        requireNotNull(db).collection("users").document(uid).collection("sessions")

    private fun messagesCollection(uid: String, sessionId: String) =
        sessionsCollection(uid).document(sessionId).collection("messages")

    fun observeSessions(): Flow<List<TherapySession>> {
        val store = localStore
        if (store != null) return store.observeSessions()

        return flow {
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
    }

    fun observeSession(sessionId: String): Flow<TherapySession?> {
        val store = localStore
        if (store != null) return store.observeSession(sessionId)

        return flow {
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
    }

    fun observeMessages(sessionId: String): Flow<List<ChatMessage>> {
        val store = localStore
        if (store != null) return store.observeMessages(sessionId)

        return flow {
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
    }

    suspend fun createSession(mode: SessionMode): Result<String> {
        val preset = if (mode == SessionMode.SOCRATIC_CBT) {
            SessionStartPreset.SOCRATIC_CBT
        } else {
            SessionStartPreset.FREUD_DIVAN
        }
        return createSession(preset)
    }

    suspend fun createSession(preset: SessionStartPreset): Result<String> {
        val uidPreview = localUserId ?: auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidPreview/sessions"
        return try {
            val uid = requireUserId()
            val sessionId = "sess_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"

            val mode = when (preset) {
                SessionStartPreset.SOCRATIC_CBT -> SessionMode.SOCRATIC_CBT
                SessionStartPreset.FREUD_DIVAN,
                SessionStartPreset.ELENA_LIMITS_IMPULSES,
                SessionStartPreset.MANIPULATION_RADAR -> SessionMode.FREUD_DIVAN
            }
            val initialStage = when (preset) {
                SessionStartPreset.SOCRATIC_CBT -> SessionStage.INTAKE_EVENT
                SessionStartPreset.FREUD_DIVAN,
                SessionStartPreset.MANIPULATION_RADAR -> SessionStage.FREUD_EXPLORE
                SessionStartPreset.ELENA_LIMITS_IMPULSES -> SessionStage.TCC_IMPULSE_ASSESS
            }
            val initialActor = when (preset) {
                SessionStartPreset.SOCRATIC_CBT -> TherapistActor.SOCRATIC_CBT
                SessionStartPreset.FREUD_DIVAN,
                SessionStartPreset.MANIPULATION_RADAR -> TherapistActor.FREUD
                SessionStartPreset.ELENA_LIMITS_IMPULSES -> TherapistActor.ELENA_TCC
            }
            val initialTitle = when (preset) {
                SessionStartPreset.SOCRATIC_CBT -> "Sesión socrática TCC"
                SessionStartPreset.FREUD_DIVAN -> "Sesión en el diván"
                SessionStartPreset.ELENA_LIMITS_IMPULSES -> "Límites e impulsos · Dra. Elena"
                SessionStartPreset.MANIPULATION_RADAR -> "Radar de manipulación · Psicoanálisis y TCC"
            }
            val handoverTriggered = preset == SessionStartPreset.ELENA_LIMITS_IMPULSES

            val welcomeMsg = when (preset) {
                SessionStartPreset.SOCRATIC_CBT ->
                    "Bienvenido a tu sesión de reestructuración cognitivo-conductual.\n\nNo vengo a darte sermones ni respuestas hechas: iremos paso a paso y con profundidad en cada pregunta para que tú descubras lo que hay debajo de la creencia y construyas una salida realista hasta sellar una acción concreta.\n\nPara empezar: ¿cuál fue el evento desencadenante concreto (qué pasó, dónde, con quién y en qué momento) que detonó tu malestar?"
                SessionStartPreset.FREUD_DIVAN ->
                    "Tome asiento, por favor. Aquí examinaremos aquello que se filtra entre líneas: algún sueño reciente, un lapsus, una frase que insiste en repetirse o un patrón que vuelve una y otra vez.\n\nEn cada turno expondré con franqueza los mecanismos de defensa del yo que observe en su relato y le haré saber las resistencias que aparezcan para frenar el cambio. Comprender sin actuar es solo otra forma de defensa. ¿Qué sueño, desliz o patrón trae hoy a consulta?"
                SessionStartPreset.ELENA_LIMITS_IMPULSES ->
                    "Hola, soy la Dra. Elena. Este espacio es práctico y directo para cuando cuesta poner un límite sin culpa o frenar un impulso a tiempo.\n\nEn el ícono de herramientas prácticas de arriba tienes guiones copiables (DEAR MAN, Disco rayado, Compra de tiempo) y protocolos de autocontrol (STOP 90s, Surfear el impulso, Plan Si–Entonces, TIPP).\n\nCuéntame: ¿hoy te está costando establecer un límite con alguien o resistir algún impulso concreto?"
                SessionStartPreset.MANIPULATION_RADAR ->
                    "Bienvenido al Radar de Manipulación. Cuanto más escribas y más frases exactas compartas, con mayor precisión podré detectar tácticas ocultas de manipulación y darte herramientas de Psicoanálisis y TCC para protegerte.\n\nCuéntame un episodio reciente con calma: ¿qué te dijeron literalmente, cómo reaccionó esa persona cuando pusiste un límite o expresaste incomodidad, y qué emoción o duda te quedó después?"
            }

            val store = localStore
            if (store != null) {
                val session = TherapySession(
                    id = sessionId,
                    userId = uid,
                    mode = mode.name,
                    title = initialTitle,
                    status = SessionStatus.IN_PROGRESS.name,
                    stage = initialStage.name,
                    activeActor = initialActor.name,
                    handoverTriggered = handoverTriggered
                )
                val msg = ChatMessage(
                    id = msgId,
                    userId = uid,
                    sessionId = sessionId,
                    sender = MessageSender.ASSISTANT.name,
                    author = initialActor.displayName,
                    content = welcomeMsg,
                    stageTag = initialStage.name,
                    seqOrder = 1L
                )
                return store.createSession(session, msg)
            }

            val docRef = sessionsCollection(uid).document(sessionId)
            path = docRef.path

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
                "handoverTriggered" to handoverTriggered,
                "regulationTechnique" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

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

            val batch = requireNotNull(db).batch()
            batch.set(docRef, payload)
            batch.set(msgRef, msgPayload)
            batch.commit().await()

            Result.success(sessionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (localStore == null) {
                handleFirestoreError(e, OperationType.CREATE, path)
            }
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
        val uidPreview = localUserId ?: auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidPreview/sessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID vacío" }
            val trimmed = content.trim().take(6000)
            require(trimmed.isNotEmpty()) { "Mensaje vacío" }
            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"

            val store = localStore
            if (store != null) {
                return store.appendMessage(
                    ChatMessage(
                        id = msgId,
                        userId = uid,
                        sessionId = sessionId,
                        sender = sender.name,
                        author = author.take(80),
                        content = trimmed,
                        stageTag = stageTag.take(60),
                        seqOrder = seqOrder.coerceAtLeast(0L)
                    )
                )
            }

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
            if (localStore == null) {
                handleFirestoreError(e, OperationType.CREATE, path)
            }
            Result.failure(e)
        }
    }

    suspend fun updateSessionFields(
        sessionId: String,
        fields: Map<String, Any>
    ): Result<Unit> {
        val uidPreview = localUserId ?: auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidPreview/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID vacío" }

            val store = localStore
            if (store != null) {
                return store.updateSessionFields(sessionId, fields)
            }

            val docRef = sessionsCollection(uid).document(sessionId)
            path = docRef.path

            val sanitized = fields.toMutableMap()
            sanitized["updatedAt"] = FieldValue.serverTimestamp()
            docRef.update(sanitized).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (localStore == null) {
                handleFirestoreError(e, OperationType.UPDATE, path)
            }
            Result.failure(e)
        }
    }

    suspend fun toggleActionDone(sessionId: String, done: Boolean): Result<Unit> {
        return updateSessionFields(sessionId, mapOf("actionDone" to done))
    }

    suspend fun deleteSession(sessionId: String): Result<Unit> {
        val uidPreview = localUserId ?: auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidPreview/sessions/$sessionId"
        return try {
            val uid = requireUserId()

            val store = localStore
            if (store != null) {
                return store.deleteSession(sessionId)
            }

            val sessRef = sessionsCollection(uid).document(sessionId)
            path = sessRef.path

            val msgs = messagesCollection(uid, sessionId).get().await()
            val batch = requireNotNull(db).batch()
            for (doc in msgs.documents) {
                batch.delete(doc.reference)
            }
            batch.delete(sessRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (localStore == null) {
                handleFirestoreError(e, OperationType.DELETE, path)
            }
            Result.failure(e)
        }
    }
}
