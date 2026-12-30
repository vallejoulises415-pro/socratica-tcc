package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiBackendMode
import com.example.ai.AiErrorFormatter
import com.example.ai.ClinicalAiEngine
import com.example.ai.DirectGeminiClient
import com.example.ai.GeminiApiException
import com.example.ai.GeminiApiKeyManager
import com.example.ai.GeminiApiKeySaveResult
import com.example.ai.GeminiHttpResponse
import com.example.ai.GeminiKeyTestResult
import com.example.auth.LocalAuthManager
import com.example.data.LocalTherapyStore
import com.example.firebase.AppCheckApplyResult
import com.example.firebase.AppCheckManager
import com.example.model.ChatMessage
import com.example.model.ManipulationDetector
import com.example.model.MessageSender
import com.example.model.PracticalToolsCatalog
import com.example.model.SessionMode
import com.example.model.SessionStage
import com.example.model.SessionStatus
import com.example.model.TherapistActor
import com.example.model.TherapySession
import com.example.model.ToolCategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.json.JSONException
import org.json.JSONObject
import java.net.SocketTimeoutException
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
        context.getSharedPreferences("socratica_appcheck_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("socratica_ai_connection_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        AppCheckManager.resetForTesting()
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

    @Test
    fun `app check manager sanitizes validates and generates UUID debug tokens`() {
        assertEquals(
            "123a4567-b89c-12d3-e456-789012345678",
            AppCheckManager.sanitizeTokenInput("  \"123a4567-b89c-12d3-e456-789012345678\"\n ")
        )
        assertEquals(
            "123a4567-b89c-12d3-e456-789012345678",
            AppCheckManager.sanitizeTokenInput("'123a4567-b89c-12d3-e456-789012345678'")
        )
        assertTrue(AppCheckManager.isValidDebugTokenUuid("123a4567-b89c-12d3-e456-789012345678"))
        assertFalse(AppCheckManager.isValidDebugTokenUuid("not-a-valid-uuid"))
        assertFalse(AppCheckManager.isValidDebugTokenUuid(""))

        val generated = AppCheckManager.generateDebugTokenUuid()
        assertTrue(AppCheckManager.isValidDebugTokenUuid(generated))
    }

    @Test
    fun `app check manager persists token rejects invalid updates without clobbering and clears`() {
        val validToken = "123a4567-b89c-12d3-e456-789012345678"
        assertNull(AppCheckManager.getSavedDebugToken(context))

        AppCheckManager.persistCustomDebugToken(context, validToken)
        assertEquals(validToken, AppCheckManager.getSavedDebugToken(context))

        val invalidResult = AppCheckManager.saveAndApplyDebugToken(context, "bad-token")
        assertTrue(invalidResult is AppCheckApplyResult.InvalidInput)
        assertEquals(validToken, AppCheckManager.getSavedDebugToken(context))

        AppCheckManager.removePersistedCustomDebugToken(context)
        assertNull(AppCheckManager.getSavedDebugToken(context))
    }

    @Test
    fun `app check manager detects nested app check errors and exposes console url`() {
        assertTrue(
            AppCheckManager.isAppCheckException(
                IllegalStateException("Firebase App Check token is invalid.")
            )
        )
        assertTrue(
            AppCheckManager.isAppCheckException(
                RuntimeException("Wrapper", Exception("Missing X-Firebase-AppCheck header"))
            )
        )
        assertTrue(
            AppCheckManager.isAppCheckException(
                RuntimeException("app attestation failed")
            )
        )
        assertFalse(
            AppCheckManager.isAppCheckException(
                RuntimeException("Network timeout")
            )
        )
        assertFalse(AppCheckManager.isAppCheckException(null))

        val status = AppCheckManager.getStatus(context)
        assertEquals("gen-lang-client-0856548220", status.projectId)
        assertEquals("1:94113548801:android:6c75a376c1968ced994e00", status.appId)
        assertEquals(
            "https://console.firebase.google.com/project/gen-lang-client-0856548220/appcheck/apps?selectedAppId=1:94113548801:android:6c75a376c1968ced994e00",
            status.consoleUrl
        )
    }

    @Test
    fun `manipulation detector catalogs ten tactics and detects accent insensitive cues`() {
        assertEquals(10, ManipulationDetector.tacticsCatalog.size)
        ManipulationDetector.tacticsCatalog.forEach { tactic ->
            assertTrue(tactic.id.isNotBlank())
            assertTrue(tactic.name.isNotBlank())
            assertTrue(tactic.howItSounds.isNotBlank())
            assertTrue(tactic.psychoanalyticKey.isNotBlank())
            assertTrue(tactic.cbtCounterMove.isNotBlank())
        }

        val hits = ManipulationDetector.analyzeSignals(
            listOf(
                "Me dijo que estoy exagerando y que eso nunca pasó.",
                "Al final le da la vuelta y termino pidiendo perdón yo.",
                "Después de todo lo que hice por ti, me aplica la ley del hielo.",
                "Dice que era sólo una broma y alterna cariño y frialdad.",
                "Me presiona con que si no decides ya se acaba."
            )
        )
        val hitIds = hits.map { it.tacticId }.toSet()
        assertTrue("gaslighting" in hitIds)
        assertTrue("darvo" in hitIds)
        assertTrue("guilt_fog" in hitIds)
        assertTrue("silent_treatment" in hitIds)
        assertTrue("minimization" in hitIds)
        assertTrue("love_bombing" in hitIds)
        assertTrue("false_urgency" in hitIds)

        val neutralHits = ManipulationDetector.analyzeSignals("Hoy dormí bien, salí a caminar y estudié tranquilo.")
        assertTrue(neutralHits.isEmpty())

        val formattedHints = ManipulationDetector.formatHintsForPrompt(hits)
        assertTrue(formattedHints.contains("Gaslighting"))
        assertTrue(ManipulationDetector.formatHintsForPrompt(emptyList()).contains("Ninguna señal"))
    }

    @Test
    fun `practical tools catalog includes five psychoanalysis and cbt anti manipulation tools`() {
        assertEquals(ToolCategory.MANIPULATION, ToolCategory.fromRaw("MANIPULATION"))
        assertEquals("Manipulación", ToolCategory.MANIPULATION.shortLabelEs)

        val manipulationTools = PracticalToolsCatalog.forCategory(ToolCategory.MANIPULATION)
        assertTrue(manipulationTools.size >= 5)
        manipulationTools.forEach { tool ->
            assertTrue(tool.title.isNotBlank())
            assertTrue(tool.whenToUse.isNotBlank())
            assertTrue(tool.steps.isNotEmpty())
            assertTrue(tool.scriptExample.isNotBlank())
            assertTrue(tool.chatPracticePrompt.isNotBlank())
        }
    }

    @Test
    fun `packFreudObservations packs manipulations separately within limits and exports cleanly`() {
        val rawManipulations = (1..7).map { "Manipulación: Gaslighting $it: " + "z".repeat(130) } +
            listOf("manipulacion: gaslighting 1: " + "z".repeat(130))
        val rawDefenses = (1..7).map { "Defensa: Racionalización $it" }
        val rawResistances = (1..7).map { "Resistencia: Evitación $it" }
        val rawPatterns = (1..7).map { "Patrón: Repetición $it" }

        val packed = TherapySession.packFreudObservations(
            patterns = rawPatterns,
            defenses = rawDefenses,
            resistances = rawResistances,
            manipulations = rawManipulations
        )
        assertTrue(packed.size <= 20)
        assertTrue(packed.all { it.length <= 120 })

        val freudRadarSession = TherapySession(
            mode = SessionMode.FREUD_DIVAN.name,
            title = "Radar de manipulación · Psicoanálisis y TCC",
            activeActor = TherapistActor.FREUD.name,
            detectedPatterns = packed
        )
        assertEquals(5, freudRadarSession.detectedManipulations.size)
        assertEquals(5, freudRadarSession.defenseMechanisms.size)
        assertEquals(5, freudRadarSession.detectedResistances.size)
        assertEquals(5, freudRadarSession.unconsciousPatterns.size)
        assertTrue(freudRadarSession.isManipulationFocusSession)
        assertFalse(freudRadarSession.detectedManipulations.first().startsWith("Manipulación:", ignoreCase = true))

        val exportedRadar = freudRadarSession.formatForExport()
        assertTrue(exportedRadar.contains("RADAR DE MANIPULACIÓN"))
        assertTrue(exportedRadar.contains("Tácticas de manipulación detectadas:"))

        val socraticSession = TherapySession(
            mode = SessionMode.SOCRATIC_CBT.name,
            title = "Debate de límite",
            activeActor = TherapistActor.SOCRATIC_CBT.name,
            detectedPatterns = TherapySession.packSocraticManipulations(listOf("DARVO: te invierte la culpa"))
        )
        assertTrue(socraticSession.isManipulationFocusSession)
        assertTrue(socraticSession.formatForExport().contains("Tácticas de manipulación detectadas:"))

        val directElenaWithManipulation = TherapySession(
            mode = SessionMode.FREUD_DIVAN.name,
            title = "Límites e impulsos · Dra. Elena",
            activeActor = TherapistActor.ELENA_TCC.name,
            handoverTriggered = true,
            overanalysisCount = 0L,
            detectedPatterns = TherapySession.packSocraticManipulations(listOf("FOG: chantaje emocional"))
        )
        assertTrue(directElenaWithManipulation.isDirectElenaSession)
        assertTrue(directElenaWithManipulation.isManipulationFocusSession)
    }

    @Test
    fun `gemini api key manager validates sanitizes masks persists and switches backend mode`() {
        val fakeKey = "AIzaSyFAKE_TEST_KEY_1234567890abcd"
        assertEquals(fakeKey, GeminiApiKeyManager.sanitizeApiKey("  \"$fakeKey\"\n "))
        assertEquals(fakeKey, GeminiApiKeyManager.sanitizeApiKey("'$fakeKey'"))
        assertTrue(GeminiApiKeyManager.isLikelyValidApiKey(fakeKey))
        assertFalse(GeminiApiKeyManager.isLikelyValidApiKey("short"))
        assertFalse(GeminiApiKeyManager.isLikelyValidApiKey("has spaces inside key 123456"))
        assertEquals("AIzaSy…abcd", GeminiApiKeyManager.maskApiKey(fakeKey))
        assertNull(GeminiApiKeyManager.maskApiKey("  "))

        assertEquals(AiBackendMode.FIREBASE_AI, GeminiApiKeyManager.getBackendMode(context))
        assertFalse(GeminiApiKeyManager.isDirectModeActive(context))
        assertNull(GeminiApiKeyManager.getActiveApiKey(context))

        val savedRes = GeminiApiKeyManager.saveApiKey(context, "  \"$fakeKey\" ")
        assertTrue(savedRes is GeminiApiKeySaveResult.Saved)
        assertEquals(AiBackendMode.DIRECT_GEMINI, GeminiApiKeyManager.getBackendMode(context))
        assertEquals(fakeKey, GeminiApiKeyManager.getActiveApiKey(context))
        assertTrue(GeminiApiKeyManager.isDirectModeActive(context))

        val invalidRes = GeminiApiKeyManager.saveApiKey(context, "too-short")
        assertTrue(invalidRes is GeminiApiKeySaveResult.InvalidInput)
        assertEquals(fakeKey, GeminiApiKeyManager.getSavedApiKey(context))

        GeminiApiKeyManager.setBackendMode(context, AiBackendMode.FIREBASE_AI)
        assertEquals(AiBackendMode.FIREBASE_AI, GeminiApiKeyManager.getBackendMode(context))
        assertNull(GeminiApiKeyManager.getActiveApiKey(context))

        GeminiApiKeyManager.setBackendMode(context, AiBackendMode.DIRECT_GEMINI)
        assertEquals(fakeKey, GeminiApiKeyManager.getActiveApiKey(context))

        GeminiApiKeyManager.clearApiKey(context)
        assertNull(GeminiApiKeyManager.getSavedApiKey(context))
        assertEquals(AiBackendMode.FIREBASE_AI, GeminiApiKeyManager.getBackendMode(context))
        assertFalse(GeminiApiKeyManager.isDirectModeActive(context))
    }

    @Test
    fun `direct gemini client builds valid schema request extracts non thought json and falls back on 429 or 404`() = runBlocking {
        val fakeKey = "AIzaSyFAKE_TEST_KEY_1234567890abcd"
        val defaultClient = DirectGeminiClient()

        val reqBody = defaultClient.buildGenerateContentRequestBody(
            systemInstruction = "Sistema de prueba",
            userPrompt = "Mensaje de prueba",
            responseSchema = DirectGeminiClient.buildSocraticResponseSchema(),
            thinkingLevel = DirectGeminiClient.PRIMARY_THINKING_LEVEL
        )
        val reqJson = JSONObject(reqBody)
        assertEquals(
            "Sistema de prueba",
            reqJson.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text")
        )
        assertEquals(
            "Mensaje de prueba",
            reqJson.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text")
        )
        val genCfg = reqJson.getJSONObject("generationConfig")
        assertEquals("application/json", genCfg.getString("responseMimeType"))
        assertEquals(8192, genCfg.getInt("maxOutputTokens"))
        assertEquals("LOW", genCfg.getJSONObject("thinkingConfig").getString("thinkingLevel"))
        val props = genCfg.getJSONObject("responseSchema").getJSONObject("properties")
        assertTrue(props.has("nextStage"))
        assertTrue(props.has("assistantMessage"))
        assertTrue(props.has("detectedManipulations"))
        assertEquals(18, props.length())
        assertEquals(17, DirectGeminiClient.buildFreudResponseSchema().getJSONObject("properties").length())

        val rawResponse = JSONObject()
            .put(
                "candidates",
                org.json.JSONArray().put(
                    JSONObject().put(
                        "content",
                        JSONObject().put(
                            "parts",
                            org.json.JSONArray()
                                .put(JSONObject().put("thought", true).put("text", "razonamiento interno"))
                                .put(JSONObject().put("text", "```json\n{\"ok\":true}\n```"))
                        )
                    )
                )
            ).toString()
        assertEquals("{\"ok\":true}", defaultClient.extractTextFromResponse(rawResponse))

        // Fallback on HTTP 429 and verify thinking level switches from LOW -> MINIMAL
        val calls429 = mutableListOf<Pair<String, String>>()
        val fallback429Client = DirectGeminiClient { url, apiKey, body, _ ->
            assertEquals(fakeKey, apiKey)
            calls429.add(url to body)
            if (calls429.size == 1) {
                GeminiHttpResponse(429, """{"error":{"status":"RESOURCE_EXHAUSTED","message":"Quota exceeded"}}""")
            } else {
                GeminiHttpResponse(
                    200,
                    """{"candidates":[{"content":{"parts":[{"text":"{\"assistantMessage\":\"ok429\"}"}]}}]}"""
                )
            }
        }
        val out429 = fallback429Client.generateStructuredJson(
            apiKey = fakeKey,
            systemInstruction = "sys",
            userPrompt = "usr",
            responseSchema = DirectGeminiClient.buildSocraticResponseSchema()
        )
        assertEquals("""{"assistantMessage":"ok429"}""", out429)
        assertEquals(2, calls429.size)
        assertTrue(calls429[0].first.contains("gemini-3.8-flash"))
        assertEquals(
            "LOW",
            JSONObject(calls429[0].second).getJSONObject("generationConfig").getJSONObject("thinkingConfig").getString("thinkingLevel")
        )
        assertTrue(calls429[1].first.contains("gemini-3.5-flash-lite"))
        assertEquals(
            "MINIMAL",
            JSONObject(calls429[1].second).getJSONObject("generationConfig").getJSONObject("thinkingConfig").getString("thinkingLevel")
        )

        // Fallback on HTTP 404
        val calls404 = mutableListOf<String>()
        val fallback404Client = DirectGeminiClient { url, _, _, _ ->
            calls404.add(url)
            if (calls404.size == 1) {
                GeminiHttpResponse(404, """{"error":{"status":"NOT_FOUND","message":"model not found"}}""")
            } else {
                GeminiHttpResponse(
                    200,
                    """{"candidates":[{"content":{"parts":[{"text":"{\"assistantMessage\":\"ok404\"}"}]}}]}"""
                )
            }
        }
        val out404 = fallback404Client.generateStructuredJson(
            apiKey = fakeKey,
            systemInstruction = "sys",
            userPrompt = "usr",
            responseSchema = DirectGeminiClient.buildSocraticResponseSchema()
        )
        assertEquals("""{"assistantMessage":"ok404"}""", out404)
        assertEquals(2, calls404.size)

        // No fallback on HTTP 400 API_KEY_INVALID
        var invalidKeyCalls = 0
        val badKeyClient = DirectGeminiClient { _, _, _, _ ->
            invalidKeyCalls++
            GeminiHttpResponse(400, """{"error":{"status":"INVALID_ARGUMENT","message":"API_KEY_INVALID: API key not valid."}}""")
        }
        var caughtAuthError: GeminiApiException? = null
        try {
            badKeyClient.generateStructuredJson(
                apiKey = fakeKey,
                systemInstruction = "sys",
                userPrompt = "usr",
                responseSchema = DirectGeminiClient.buildSocraticResponseSchema()
            )
        } catch (e: GeminiApiException) {
            caughtAuthError = e
        }
        assertNotNull(caughtAuthError)
        assertTrue(caughtAuthError!!.isAuthOrKeyError)
        assertEquals(1, invalidKeyCalls)

        // verifyApiKeyLive Success and Failure
        val okVerifyClient = DirectGeminiClient { _, _, _, _ ->
            GeminiHttpResponse(200, """{"candidates":[{"content":{"parts":[{"text":"OK"}]}}]}""")
        }
        val okVerify = okVerifyClient.verifyApiKeyLive(fakeKey)
        assertTrue(okVerify is GeminiKeyTestResult.Success)
        assertEquals(DirectGeminiClient.PRIMARY_MODEL, (okVerify as GeminiKeyTestResult.Success).modelUsed)

        val failVerify = badKeyClient.verifyApiKeyLive(fakeKey)
        assertTrue(failVerify is GeminiKeyTestResult.Failure)
    }

    @Test
    fun `clinical ai engine uses direct gemini client when local api key is configured`() = runBlocking {
        val fakeKey = "AIzaSyFAKE_TEST_KEY_1234567890abcd"
        GeminiApiKeyManager.saveApiKey(context, fakeKey)

        var callCount = 0
        val fakeClient = DirectGeminiClient { url, apiKey, _, _ ->
            callCount++
            assertEquals(fakeKey, apiKey)
            assertTrue(url.contains("gemini-3.8-flash"))
            val jsonPayload = if (callCount == 1) {
                JSONObject()
                    .put("nextStage", "INTAKE_THOUGHT")
                    .put("isCompleted", false)
                    .put("sessionTitle", "Límite en el trabajo")
                    .put("assistantMessage", "¿Qué pensamiento cruzó por tu mente cuando te pidió eso?")
                    .put("triggerEvent", "")
                    .put("automaticThought", "Si digo no se va a enojar")
                    .put("primaryEmotion", "Culpa")
                    .put("initialIntensity", 75)
                    .put("evidenceSummary", "")
                    .put("utilitySummary", "")
                    .put("worstCaseSummary", "")
                    .put("userConclusion", "")
                    .put("finalEmotion", "")
                    .put("finalIntensity", 0)
                    .put("concreteAction", "")
                    .put("detectedManipulations", org.json.JSONArray().put("Culpa/FOG: insiste en favor previo"))
                    .put("recommendedToolCategory", "MANIPULATION")
                    .put("practicalToolTip", "Usa No-JADE")
                    .toString()
            } else {
                JSONObject()
                    .put("nextStage", "FREUD_EXPLORE")
                    .put("isCompleted", false)
                    .put("sessionTitle", "Resistencia al límite")
                    .put("activeActor", "FREUD")
                    .put("handoverNow", false)
                    .put("freudFarewellMessage", "")
                    .put("assistantMessage", "Observo cómo intelectualiza para evitar decir que no.")
                    .put("detectedPatterns", org.json.JSONArray().put("Repetición: cede para evitar conflicto"))
                    .put("defenseMechanisms", org.json.JSONArray().put("Intelectualización: analiza sin actuar"))
                    .put("resistances", org.json.JSONArray().put("Postergar el límite"))
                    .put("detectedManipulations", org.json.JSONArray().put("DARVO: te invierte la culpa"))
                    .put("overanalysisCount", 1)
                    .put("impulseType", "NONE")
                    .put("regulationTechnique", "Pausa de 24 h")
                    .put("practicalTools", org.json.JSONArray().put("Disco rayado"))
                    .put("recommendedToolCategory", "MANIPULATION")
                    .put("concreteAction", "")
                    .toString()
            }
            GeminiHttpResponse(
                200,
                JSONObject()
                    .put(
                        "candidates",
                        org.json.JSONArray().put(
                            JSONObject().put(
                                "content",
                                JSONObject().put(
                                    "parts",
                                    org.json.JSONArray().put(JSONObject().put("text", "```json\n$jsonPayload\n```"))
                                )
                            )
                        )
                    ).toString()
            )
        }

        val engine = ClinicalAiEngine(appContext = context, directClient = fakeClient)

        val socraticSession = TherapySession(
            mode = SessionMode.SOCRATIC_CBT.name,
            title = "Sesión socrática",
            stage = SessionStage.INTAKE_EVENT.name,
            activeActor = TherapistActor.SOCRATIC_CBT.name,
            triggerEvent = "Me pidió cubrir otro turno sin aviso",
            detectedPatterns = TherapySession.packSocraticManipulations(listOf("Falsa urgencia: exigió respuesta inmediata"))
        )
        val socraticRes = engine.generateSocraticTurn(
            session = socraticSession,
            history = emptyList(),
            userInput = "Me sentí culpable y dije que sí"
        )
        assertEquals("INTAKE_THOUGHT", socraticRes.nextStage)
        assertEquals("Límite en el trabajo", socraticRes.sessionTitle)
        assertEquals("Me pidió cubrir otro turno sin aviso", socraticRes.triggerEvent)
        assertEquals("MANIPULATION", socraticRes.recommendedToolCategory)
        assertEquals(2, socraticRes.detectedManipulations.size)
        assertTrue(socraticRes.detectedManipulations.any { it.contains("Falsa urgencia") })
        assertTrue(socraticRes.detectedManipulations.any { it.contains("Culpa/FOG") })

        val freudSession = TherapySession(
            mode = SessionMode.FREUD_DIVAN.name,
            title = "Diván de Freud",
            stage = SessionStage.FREUD_EXPLORE.name,
            activeActor = TherapistActor.FREUD.name,
            detectedPatterns = TherapySession.packFreudObservations(
                patterns = listOf("Sueño recurrente"),
                defenses = listOf("Racionalización: minimiza el enojo"),
                resistances = listOf("Cambiar de tema"),
                manipulations = emptyList()
            )
        )
        val freudRes = engine.generateFreudTurn(
            session = freudSession,
            history = emptyList(),
            userInput = "Siempre lo justifico cuando se enoja"
        )
        assertEquals("FREUD", freudRes.activeActor)
        assertEquals(2, freudRes.defenseMechanisms.size)
        assertEquals(2, freudRes.resistances.size)
        assertEquals(listOf("DARVO: te invierte la culpa"), freudRes.detectedManipulations)
        assertEquals(1, freudRes.overanalysisCount)
        assertEquals(2, callCount)
    }

    @Test
    fun `direct gemini client falls back on IOException and malformed json from primary model`() = runBlocking {
        val fakeKey = "AIzaSyFAKE_TEST_KEY_1234567890abcd"

        // Case 1: SocketTimeoutException on primary -> falls back to secondary
        val ioCalls = mutableListOf<String>()
        val ioFallbackClient = DirectGeminiClient { url, _, _, _ ->
            ioCalls.add(url)
            if (ioCalls.size == 1) {
                throw SocketTimeoutException("Read timed out")
            }
            GeminiHttpResponse(
                200,
                """{"candidates":[{"content":{"parts":[{"text":"{\"assistantMessage\":\"recuperado-io\"}"}]}}]}"""
            )
        }
        val ioOut = ioFallbackClient.generateStructuredJson(
            apiKey = fakeKey,
            systemInstruction = "sys",
            userPrompt = "usr",
            responseSchema = DirectGeminiClient.buildSocraticResponseSchema()
        )
        assertEquals("""{"assistantMessage":"recuperado-io"}""", ioOut)
        assertEquals(2, ioCalls.size)
        assertTrue(ioCalls[0].contains("gemini-3.8-flash"))
        assertTrue(ioCalls[1].contains("gemini-3.5-flash-lite"))

        // Case 2: Truncated/malformed JSON on primary -> falls back to secondary
        val jsonCalls = mutableListOf<String>()
        val jsonFallbackClient = DirectGeminiClient { url, _, _, _ ->
            jsonCalls.add(url)
            if (jsonCalls.size == 1) {
                GeminiHttpResponse(
                    200,
                    """{"candidates":[{"content":{"parts":[{"text":"{\"assistantMessage\":"}]}}]}"""
                )
            } else {
                GeminiHttpResponse(
                    200,
                    """{"candidates":[{"content":{"parts":[{"text":"{\"assistantMessage\":\"recuperado-json\"}"}]}}]}"""
                )
            }
        }
        val jsonOut = jsonFallbackClient.generateStructuredJson(
            apiKey = fakeKey,
            systemInstruction = "sys",
            userPrompt = "usr",
            responseSchema = DirectGeminiClient.buildSocraticResponseSchema()
        )
        assertEquals("""{"assistantMessage":"recuperado-json"}""", jsonOut)
        assertEquals(2, jsonCalls.size)
        assertTrue(jsonCalls[0].contains("gemini-3.8-flash"))
        assertTrue(jsonCalls[1].contains("gemini-3.5-flash-lite"))
    }

    @Test
    fun `ai error formatter unwraps firebase unknown exception and timeout into actionable spanish guidance`() {
        val timeoutWrapped = RuntimeException("Something unexpected happened.", SocketTimeoutException("timeout"))
        val timeoutFormatted = AiErrorFormatter.format(timeoutWrapped, isDirectGeminiMode = false)
        assertFalse(timeoutFormatted.message.contains("Something unexpected happened."))
        assertTrue(timeoutFormatted.needsAiConfig)
        assertFalse(timeoutFormatted.isAppCheckError)

        val streamClosedWrapped = RuntimeException("Something unexpected happened.", IllegalStateException("stream closed"))
        val streamClosedFormatted = AiErrorFormatter.format(streamClosedWrapped, isDirectGeminiMode = false)
        assertTrue(streamClosedFormatted.message.contains("stream closed"))
        assertTrue(streamClosedFormatted.needsAiConfig)
        assertFalse(streamClosedFormatted.isAppCheckError)

        val plainUnexpected = RuntimeException("Something unexpected happened.")
        val plainFormatted = AiErrorFormatter.format(plainUnexpected, isDirectGeminiMode = false)
        assertFalse(plainFormatted.message.contains("Something unexpected happened."))
        assertTrue(plainFormatted.needsAiConfig)
        assertFalse(plainFormatted.isAppCheckError)

        val invalidKeyEx = GeminiApiException(
            httpCode = 400,
            apiStatus = "INVALID_ARGUMENT",
            userMessage = "Tu API key fue rechazada.",
            isAuthOrKeyError = true,
            isRetryableOrFallback = false
        )
        val keyFormatted = AiErrorFormatter.format(invalidKeyEx, isDirectGeminiMode = true)
        assertTrue(keyFormatted.needsAiConfig)
        assertFalse(keyFormatted.isAppCheckError)

        assertTrue(ClinicalAiEngine.shouldFallbackToSecondaryModel(SocketTimeoutException("Read timed out")))
        assertTrue(ClinicalAiEngine.shouldFallbackToSecondaryModel(JSONException("End of input")))
        assertTrue(ClinicalAiEngine.shouldFallbackToSecondaryModel(IllegalStateException("Something unexpected happened.")))
        assertFalse(ClinicalAiEngine.shouldFallbackToSecondaryModel(IllegalStateException("Firebase App Check token is invalid.")))
    }
}
