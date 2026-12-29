package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.LocalAuthManager
import com.example.data.LocalTherapyStore
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.PracticalToolsCatalog
import com.example.model.SessionMode
import com.example.model.SessionStage
import com.example.model.SessionStatus
import com.example.model.TherapistActor
import com.example.model.TherapySession
import com.example.model.ToolCategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SocraticaUpdateTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("socratica_local_auth", Context.MODE_PRIVATE).edit().clear().commit()
        context.filesDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("socratica_local_")) file.delete()
        }
    }

    @Test
    fun `local auth validates normalizes and persists nickname profile`() {
        val auth = LocalAuthManager(context)

        assertTrue(auth.signInWithNickname("").isFailure)
        assertTrue(auth.signInWithNickname("A").isFailure)
        assertTrue(auth.signInWithNickname("x".repeat(31)).isFailure)

        val firstSignIn = auth.signInWithNickname("  Ulises   Vallejo  ")
        assertTrue(firstSignIn.isSuccess)
        val profile = firstSignIn.getOrThrow()
        assertEquals("Ulises Vallejo", profile.nickname)
        assertTrue(profile.uid.startsWith("local_"))

        val sameUidLower = auth.buildLocalUid("ulises vallejo")
        assertEquals(profile.uid, sameUidLower)

        val reloadedAuth = LocalAuthManager(context)
        assertEquals(profile, reloadedAuth.activeProfile.value)

        reloadedAuth.signOut()
        assertNull(reloadedAuth.activeProfile.value)
        assertEquals("Ulises Vallejo", reloadedAuth.lastNickname())
    }

    @Test
    fun `local therapy store persists sessions messages updates and deletes across instances`() = runTest {
        val uid = "local_testuser1234"
        val store = LocalTherapyStore(context, uid)

        val socraticSession = TherapySession(
            id = "sess_socratic_1",
            userId = uid,
            mode = SessionMode.SOCRATIC_CBT.name,
            title = "Socrática prueba",
            status = SessionStatus.IN_PROGRESS.name,
            stage = SessionStage.INTAKE_EVENT.name,
            activeActor = TherapistActor.SOCRATIC_CBT.name
        )
        val socraticWelcome = ChatMessage(
            id = "msg_1",
            userId = uid,
            sessionId = socraticSession.id,
            sender = MessageSender.ASSISTANT.name,
            author = TherapistActor.SOCRATIC_CBT.displayName,
            content = "Hola",
            stageTag = SessionStage.INTAKE_EVENT.name,
            seqOrder = 1L
        )

        val freudSession = TherapySession(
            id = "sess_freud_1",
            userId = uid,
            mode = SessionMode.FREUD_DIVAN.name,
            title = "Diván prueba",
            status = SessionStatus.IN_PROGRESS.name,
            stage = SessionStage.FREUD_EXPLORE.name,
            activeActor = TherapistActor.FREUD.name
        )
        val freudWelcome = socraticWelcome.copy(
            id = "msg_f1",
            sessionId = freudSession.id,
            author = TherapistActor.FREUD.displayName,
            stageTag = SessionStage.FREUD_EXPLORE.name
        )

        val elenaSession = TherapySession(
            id = "sess_elena_1",
            userId = uid,
            mode = SessionMode.FREUD_DIVAN.name,
            title = "Límites e impulsos · Dra. Elena",
            status = SessionStatus.IN_PROGRESS.name,
            stage = SessionStage.TCC_IMPULSE_ASSESS.name,
            activeActor = TherapistActor.ELENA_TCC.name,
            handoverTriggered = true
        )
        val elenaWelcome = socraticWelcome.copy(
            id = "msg_e1",
            sessionId = elenaSession.id,
            author = TherapistActor.ELENA_TCC.displayName,
            stageTag = SessionStage.TCC_IMPULSE_ASSESS.name
        )

        assertTrue(store.createSession(socraticSession, socraticWelcome).isSuccess)
        assertTrue(store.createSession(freudSession, freudWelcome).isSuccess)
        assertTrue(store.createSession(elenaSession, elenaWelcome).isSuccess)

        val userMsg = ChatMessage(
            id = "msg_f2",
            userId = uid,
            sessionId = freudSession.id,
            sender = MessageSender.USER.name,
            author = "Tú",
            content = "Siempre justifico por qué pospongo.",
            stageTag = SessionStage.FREUD_EXPLORE.name,
            seqOrder = 2L
        )
        assertTrue(store.appendMessage(userMsg).isSuccess)

        val packed = TherapySession.packFreudObservations(
            patterns = listOf("Repite postergar decisiones"),
            defenses = listOf("Racionalización: justifica la espera"),
            resistances = listOf("Intelectualizar el por qué para no actuar")
        )
        assertTrue(
            store.updateSessionFields(
                freudSession.id,
                mapOf(
                    "detectedPatterns" to packed,
                    "overanalysisCount" to 1L,
                    "actionDone" to true
                )
            ).isSuccess
        )

        val reloaded = LocalTherapyStore(context, uid)
        val sessions = reloaded.observeSessions().first()
        assertEquals(3, sessions.size)

        val savedFreud = reloaded.observeSession(freudSession.id).first()
        assertNotNull(savedFreud)
        assertEquals(listOf("Racionalización: justifica la espera"), savedFreud!!.defenseMechanisms)
        assertEquals(listOf("Intelectualizar el por qué para no actuar"), savedFreud.detectedResistances)
        assertEquals(listOf("Repite postergar decisiones"), savedFreud.unconsciousPatterns)
        assertTrue(savedFreud.actionDone)
        assertFalse(savedFreud.isDirectElenaSession)

        val savedElena = reloaded.observeSession(elenaSession.id).first()
        assertNotNull(savedElena)
        assertTrue(savedElena!!.isDirectElenaSession)

        val freudMessages = reloaded.observeMessages(freudSession.id).first()
        assertEquals(2, freudMessages.size)
        assertEquals(1L, freudMessages[0].seqOrder)
        assertEquals(2L, freudMessages[1].seqOrder)

        assertTrue(reloaded.deleteSession(socraticSession.id).isSuccess)
        assertNull(reloaded.observeSession(socraticSession.id).first())
        assertEquals(2, reloaded.observeSessions().first().size)
    }

    @Test
    fun `packFreudObservations strips prefixes deduplicates caps limits and exports defenses and resistances`() {
        val rawDefenses = (1..10).map { "Defensa: Racionalización $it: " + "a".repeat(130) } +
            listOf("defensa: racionalización 1: " + "a".repeat(130))
        val rawResistances = (1..10).map { "Resistencia: Evitación $it" }
        val rawPatterns = (1..10).map { "Patrón: Sueño recurrente $it" }

        val packed = TherapySession.packFreudObservations(
            patterns = rawPatterns,
            defenses = rawDefenses,
            resistances = rawResistances
        )

        assertTrue(packed.size <= 20)
        assertTrue(packed.all { it.length <= 120 })

        val session = TherapySession(
            mode = SessionMode.FREUD_DIVAN.name,
            title = "Exploración clínica",
            activeActor = TherapistActor.FREUD.name,
            detectedPatterns = packed
        )

        assertEquals(7, session.defenseMechanisms.size)
        assertEquals(7, session.detectedResistances.size)
        assertEquals(6, session.unconsciousPatterns.size)
        assertFalse(session.defenseMechanisms.first().startsWith("Defensa:", ignoreCase = true))

        val exported = session.formatForExport()
        assertTrue(exported.contains("Mecanismos de defensa del yo:"))
        assertTrue(exported.contains("Resistencias señaladas:"))
        assertTrue(exported.contains("Sueños / Lapsus / Patrones:"))
    }

    @Test
    fun `practical tools catalog provides populated boundary and impulse tools`() {
        val boundaries = PracticalToolsCatalog.forCategory(ToolCategory.BOUNDARIES)
        val impulse = PracticalToolsCatalog.forCategory(ToolCategory.IMPULSE)

        assertTrue(boundaries.size >= 4)
        assertTrue(impulse.size >= 4)

        (boundaries + impulse).forEach { tool ->
            assertTrue(tool.title.isNotBlank())
            assertTrue(tool.whenToUse.isNotBlank())
            assertTrue(tool.steps.isNotEmpty())
            assertTrue(tool.scriptExample.isNotBlank())
            assertTrue(tool.chatPracticePrompt.isNotBlank())
        }
    }
}
