package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.ai.DirectGeminiClient
import com.example.ai.GeminiApiKeyManager
import com.example.ai.GeminiHttpResponse
import com.example.impulse.ai.ImpulseAiAdvisor
import com.example.impulse.data.ImpulsePrivacyManager
import com.example.impulse.data.LocalImpulseStore
import com.example.impulse.model.AdaptivePathway
import com.example.impulse.model.AutomaticThoughtCycleLog
import com.example.impulse.model.ImpulseCbtCatalog
import com.example.impulse.model.ImpulseDateUtils
import com.example.impulse.model.ImpulseRestructuringEntry
import com.example.impulse.model.SobrietyDayStatus
import com.example.impulse.model.TokenEconomyStats
import com.example.impulse.model.UnderlyingDriver
import com.example.impulse.ui.ImpulseModuleScreen
import com.example.impulse.viewmodel.ImpulseViewModel
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.SocraticaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImpulseModuleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(ImpulsePrivacyManager.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences("socratica_ai_connection_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.filesDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("socratica_impulse_private_")) file.delete()
        }
    }

    @Test
    fun `date utils handle month rollovers leap years and streaks accurately`() {
        assertEquals("2024-02-29", ImpulseDateUtils.nextDateKey("2024-02-28"))
        assertEquals("2024-03-01", ImpulseDateUtils.nextDateKey("2024-02-29"))
        assertEquals("2024-02-29", ImpulseDateUtils.previousDateKey("2024-03-01"))
        assertEquals("2025-12-31", ImpulseDateUtils.previousDateKey("2026-01-01"))
        assertEquals("2026-01-01", ImpulseDateUtils.nextDateKey("2025-12-31"))
        assertEquals(29, ImpulseDateUtils.daysInMonth(2024, 2))
        assertEquals(28, ImpulseDateUtils.daysInMonth(2026, 2))
        assertEquals("Diciembre 2026", ImpulseDateUtils.monthTitleEs(2026, 12))

        // Historical best streak of 4, current streak inherited from yesterday (2 days) before today check-in
        val statuses = mapOf(
            "2026-12-01" to SobrietyDayStatus.SOBER,
            "2026-12-02" to SobrietyDayStatus.SOBER,
            "2026-12-03" to SobrietyDayStatus.SOBER,
            "2026-12-04" to SobrietyDayStatus.SOBER,
            "2026-12-05" to SobrietyDayStatus.RELAPSE,
            "2026-12-29" to SobrietyDayStatus.SOBER,
            "2026-12-30" to SobrietyDayStatus.SOBER
        )
        val (currentInherited, bestInherited) = ImpulseDateUtils.calculateStreaks(statuses, "2026-12-31")
        assertEquals(2, currentInherited)
        assertEquals(4, bestInherited)

        // Marking today sober extends current streak to 3
        val withTodaySober = statuses + ("2026-12-31" to SobrietyDayStatus.SOBER)
        val (currentActive, bestActive) = ImpulseDateUtils.calculateStreaks(withTodaySober, "2026-12-31")
        assertEquals(3, currentActive)
        assertEquals(4, bestActive)

        // Marking today relapse resets current streak to 0 while preserving best streak
        val withTodayRelapse = statuses + ("2026-12-31" to SobrietyDayStatus.RELAPSE)
        val (currentRelapse, bestRelapse) = ImpulseDateUtils.calculateStreaks(withTodayRelapse, "2026-12-31")
        assertEquals(0, currentRelapse)
        assertEquals(4, bestRelapse)
    }

    @Test
    fun `local impulse store persists full data milestones bonus tokens and non punitive rewards`() = runTest {
        val uid = "local_impulse_user_1"
        val store = LocalImpulseStore(context, uid)

        assertTrue(store.updateTargetBehavior("Pornografía nocturna por estrés").isSuccess)
        assertTrue(store.updateDesiredSublimation("Intimidad consciente con pareja").isSuccess)
        assertTrue(store.addCustomSubstitution("Salir a caminar 10 min sin móvil").isSuccess)

        val entry = ImpulseRestructuringEntry(
            id = "rst_1",
            impulsiveBehavior = "Pornografía nocturna por estrés",
            drivers = listOf(UnderlyingDriver.TENSION, UnderlyingDriver.PRESSURE),
            releaseMethods = listOf("Scrolling nocturno buscando estímulo"),
            contextNote = "Después del trabajo",
            initialIntensity = 80,
            permissionThought = "Solo 5 minutos",
            cbtReflectionAnswer = "No resuelve el cansancio real",
            alternativeThought = "Puedo descansar sin anestesiarme",
            chosenPathway = AdaptivePathway.POSTPONEMENT,
            chosenActionDetail = "Suspiro fisiológico + grounding",
            finalIntensity = 30
        )
        assertEquals(true, store.saveRestructuringEntry(entry, awardBonusDateKey = "2026-12-31").getOrThrow())
        // Saving a second entry the same day does not award duplicate bonus token
        assertEquals(false, store.saveRestructuringEntry(entry.copy(id = "rst_2"), awardBonusDateKey = "2026-12-31").getOrThrow())

        // 3 consecutive sober days unlock milestone 3 (+1 extra token)
        assertTrue(store.setDayStatus("2026-12-29", SobrietyDayStatus.SOBER, "2026-12-31").getOrThrow().isEmpty())
        assertTrue(store.setDayStatus("2026-12-30", SobrietyDayStatus.SOBER, "2026-12-31").getOrThrow().isEmpty())
        val unlocked = store.setDayStatus("2026-12-31", SobrietyDayStatus.SOBER, "2026-12-31").getOrThrow()
        assertEquals(listOf(3), unlocked)

        // Relapse on another day does NOT remove earned tokens
        store.setDayStatus("2026-12-28", SobrietyDayStatus.RELAPSE, "2026-12-31").getOrThrow()

        // 3 sober + 1 bonus + 1 milestone(3d) = 5 available tokens
        val preRedeemData = store.observeData().first()
        val preStats = TokenEconomyStats.compute(preRedeemData, "2026-12-31")
        assertEquals(5, preStats.earnedTokens)
        assertEquals(5, preStats.availableTokens)

        // Reward costing 7 fails when only 5 available
        assertTrue(store.redeemReward("default_7", "2026-12-31").isFailure)
        // Reward costing 3 succeeds
        assertTrue(store.redeemReward("default_3", "2026-12-31").isSuccess)

        // Custom reward add/delete
        assertTrue(store.addReward("Libro nuevo", "Recompensa sana", 4).isSuccess)

        // Save 10-field automatic thought cycle log
        val log = AutomaticThoughtCycleLog(
            id = "log_1",
            impulsiveBehavior = "Pornografía nocturna por estrés",
            momentLabel = "31 dic · 22:15",
            place = "Cama / dormitorio",
            triggerSituation = "Me quedé solo tras una discusión",
            phrasesDuringBehavior = "Solo un rato para desconectar",
            emotions = listOf("Ansiedad", "Soledad"),
            otherEmotion = "Agotamiento",
            emotionIntensity = 75,
            bodySensations = listOf("Inquietud en el pecho", "Respiración corta"),
            otherSensation = "Tensión lumbar",
            interruptionTools = listOf("Grounding 5–4–3–2–1"),
            otherTool = "Agua fría",
            whatHappenedAfter = "Me calmé en 8 minutos y dormí mejor",
            closingSelfTalk = "Puedo cuidarme sin juzgarme",
            stoppedImpulse = true
        )
        assertTrue(store.saveThoughtLog(log).isSuccess)

        // Reload from disk into a fresh instance to verify persistence
        val reloaded = LocalImpulseStore(context, uid)
        val data = reloaded.observeData().first()
        assertEquals("Pornografía nocturna por estrés", data.targetBehavior)
        assertEquals("Intimidad consciente con pareja", data.desiredSublimationActivity)
        assertEquals(listOf("Salir a caminar 10 min sin móvil"), data.customSubstitutions)
        assertEquals(2, data.restructuringEntries.size)
        assertEquals(1, data.redemptions.size)
        assertEquals(1, data.thoughtLogs.size)
        assertEquals("Cama / dormitorio", data.thoughtLogs.first().place)
        assertEquals("Solo un rato para desconectar", data.thoughtLogs.first().phrasesDuringBehavior)
        assertEquals("Puedo cuidarme sin juzgarme", data.thoughtLogs.first().closingSelfTalk)
        assertTrue(data.thoughtLogs.first().stoppedImpulse)

        val postStats = TokenEconomyStats.compute(data, "2026-12-31")
        assertEquals(5, postStats.earnedTokens)
        assertEquals(3, postStats.spentTokens)
        assertEquals(2, postStats.availableTokens)
        assertEquals(1, postStats.totalRelapseDays)

        // Re-evaluating milestone 3 does not duplicate bonus
        val repeatUnlock = reloaded.setDayStatus("2026-12-31", SobrietyDayStatus.SOBER, "2026-12-31").getOrThrow()
        assertTrue(repeatUnlock.isEmpty())
    }

    @Test
    fun `privacy manager hashes pin with salt isolates users and persists discreet mode`() {
        val alice = ImpulsePrivacyManager(context, "user_alice")
        val bob = ImpulsePrivacyManager(context, "user_bob")

        assertFalse(alice.isPinEnabled())
        assertTrue(alice.setPin("12").isFailure)
        assertTrue(alice.setPin("abcd").isFailure)
        assertTrue(alice.setPin("4829").isSuccess)

        assertTrue(alice.isPinEnabled())
        assertTrue(alice.verifyPin("4829"))
        assertFalse(alice.verifyPin("0000"))
        assertFalse(bob.isPinEnabled())

        // Plaintext PIN must never appear in SharedPreferences
        val rawPrefs = context.getSharedPreferences(ImpulsePrivacyManager.PREFS_NAME, Context.MODE_PRIVATE).all
        assertTrue(rawPrefs.values.none { it.toString().contains("4829") })

        alice.setDiscreetMode(true)
        assertTrue(ImpulsePrivacyManager(context, "user_alice").isDiscreetModeEnabled())
        assertFalse(bob.isDiscreetModeEnabled())

        alice.clearPin()
        assertFalse(alice.isPinEnabled())
        assertFalse(alice.verifyPin("4829"))
    }

    @Test
    fun `cbt catalog generates guidance for all drivers substitutions sublimation patterns and export`() {
        val guidance = ImpulseCbtCatalog.buildOfflineRestructuringGuidance(
            behavior = "Sexting impulsivo",
            drivers = UnderlyingDriver.entries,
            releaseMethods = listOf("Aislarme en la habitación con el teléfono"),
            permissionThought = "Solo 5 minutos"
        )
        assertTrue(guidance.loopSummary.contains("Sexting impulsivo"))
        assertEquals(3, guidance.socraticQuestions.size)
        assertEquals(3, guidance.alternativeThoughts.size)

        val subs = ImpulseCbtCatalog.substitutionSuggestionsFor(
            drivers = listOf(UnderlyingDriver.UNEXPRESSED_NEED, UnderlyingDriver.WORRY),
            intensity = 85
        )
        assertTrue(subs.isNotEmpty())
        assertTrue(subs.any { it.title.contains("Fricción inmediata") })
        assertTrue(ImpulseCbtCatalog.sublimationOptions.size >= 4)

        val log1 = AutomaticThoughtCycleLog(
            id = "l1",
            impulsiveBehavior = "Consumo nocturno",
            momentLabel = "31 dic · 23:00",
            place = "Cama / dormitorio",
            triggerSituation = "Estrés laboral",
            phrasesDuringBehavior = "Solo un momento",
            emotions = listOf("Ansiedad"),
            bodySensations = listOf("Inquietud en el pecho"),
            interruptionTools = listOf("Grounding 5–4–3–2–1"),
            whatHappenedAfter = "Bajó la ansiedad",
            closingSelfTalk = "Puedo regularme",
            stoppedImpulse = true
        )
        val summary = ImpulseCbtCatalog.analyzeThoughtPatterns(listOf(log1))
        assertNotNull(summary)
        assertEquals(1, summary!!.totalLogs)
        assertEquals(1, summary.stoppedCount)
        assertEquals("Cama / dormitorio", summary.topPlace)
        assertEquals("Ansiedad", summary.topEmotion)

        val exported = ImpulseCbtCatalog.formatThoughtLogForExport(log1)
        assertTrue(exported.contains("Conducta sexual impulsiva: Consumo nocturno"))
        assertTrue(exported.contains("Cierre") || exported.contains("final del ciclo"))
    }

    @Test
    fun `impulse ai advisor gracefully handles missing key and parses structured gemini json`() = runBlocking {
        // Without API key -> friendly failure, no crash
        val noKeyAdvisor = ImpulseAiAdvisor(context)
        assertFalse(noKeyAdvisor.isDirectGeminiConfigured())
        val noKeyRes = noKeyAdvisor.generatePersonalizedRestructuring(
            behavior = "Conducta prueba",
            drivers = listOf(UnderlyingDriver.TENSION),
            releaseMethods = emptyList(),
            contextNote = "",
            permissionThought = "",
            desiredSublimation = ""
        )
        assertTrue(noKeyRes.isFailure)
        assertTrue(noKeyRes.exceptionOrNull()?.message.orEmpty().contains("local", ignoreCase = true))

        // Configure API key and inject fake DirectGeminiClient
        GeminiApiKeyManager.saveApiKey(context, "AIzaSyFAKE_TEST_KEY_1234567890abcd")
        var step = 0
        val fakeClient = DirectGeminiClient { _, _, _, _ ->
            step++
            val payload = if (step == 1) {
                JSONObject()
                    .put("loopInsight", "Buscas aliviar tensión mental con un estímulo rápido.")
                    .put("cbtChallengeQuestions", JSONArray().put("¿Qué emoción aparece justo antes?"))
                    .put("alternativeThought", "La ola baja en 10 minutos sin ceder.")
                    .put("substitutionIdeas", JSONArray().put("Camina 5 minutos"))
                    .put("postponementCue", "Haz 3 suspiros fisiológicos.")
                    .put("sublimationIdea", "Escribe 10 minutos o haz ejercicio.")
                    .toString()
            } else {
                JSONObject()
                    .put("patternInsight", "Aparece de noche en el dormitorio.")
                    .put("cognitiveDistortionHint", "Pensamiento todo o nada.")
                    .put("compassionateClosingPhrase", "Estoy aprendiendo a observarme.")
                    .put("nextTimePlan", "Si estoy en la cama con estrés, dejo el móvil fuera.")
                    .toString()
            }
            GeminiHttpResponse(
                200,
                JSONObject().put(
                    "candidates",
                    JSONArray().put(
                        JSONObject().put(
                            "content",
                            JSONObject().put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", payload))
                            )
                        )
                    )
                ).toString()
            )
        }

        val advisor = ImpulseAiAdvisor(context, fakeClient)
        assertTrue(advisor.isDirectGeminiConfigured())

        val restructuring = advisor.generatePersonalizedRestructuring(
            behavior = "Conducta prueba",
            drivers = listOf(UnderlyingDriver.TENSION),
            releaseMethods = listOf("Scrolling"),
            contextNote = "Noche",
            permissionThought = "Solo 5 min",
            desiredSublimation = "Ejercicio"
        ).getOrThrow()
        assertEquals("La ola baja en 10 minutos sin ceder.", restructuring.alternativeThought)
        assertEquals(listOf("Camina 5 minutos"), restructuring.substitutionIdeas)

        val log = AutomaticThoughtCycleLog(
            impulsiveBehavior = "Conducta prueba",
            momentLabel = "Noche",
            place = "Cama / dormitorio",
            triggerSituation = "Estrés",
            phrasesDuringBehavior = "Solo hoy",
            emotions = listOf("Ansiedad"),
            bodySensations = listOf("Pecho apretado"),
            interruptionTools = emptyList(),
            whatHappenedAfter = "Cansancio",
            closingSelfTalk = "Mañana lo intento"
        )
        val reflection = advisor.generateThoughtCycleReflection(log).getOrThrow()
        assertEquals("Aparece de noche en el dormitorio.", reflection.patternInsight)
        assertEquals("Estoy aprendiendo a observarme.", reflection.compassionateClosingPhrase)
        assertNull(reflection.nextTimePlan.takeIf { it.isBlank() })
    }

    @Test
    fun `impulse module screen unlocks with pin and navigates across all three tabs`() {
        val uid = "ui_test_user"
        val privacy = ImpulsePrivacyManager(context, uid)
        privacy.setPin("1234")
        val store = LocalImpulseStore(context, uid)
        val vm = ImpulseViewModel(
            store = store,
            privacyManager = privacy,
            aiAdvisor = ImpulseAiAdvisor(context),
            todayProvider = { "2026-12-31" }
        )

        composeRule.setContent {
            SocraticaTheme {
                ImpulseModuleScreen(
                    vm = vm,
                    isDirectGeminiActive = false,
                    onOpenAiSettings = {}
                )
            }
        }

        // Starts locked on PIN screen
        composeRule.onNodeWithTag("impulse_pin_screen").assertIsDisplayed()

        // Enter correct PIN 1-2-3-4
        composeRule.onNodeWithTag("impulse_pin_digit_1").performClick()
        composeRule.onNodeWithTag("impulse_pin_digit_2").performClick()
        composeRule.onNodeWithTag("impulse_pin_digit_3").performClick()
        composeRule.onNodeWithTag("impulse_pin_digit_4").performClick()

        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithText("Conducta sexual impulsiva").fetchSemanticsNodes().isNotEmpty()
        }

        // Switch to Fichas tab
        composeRule.onNodeWithTag("impulse_tab_tokens").performClick()
        composeRule.onNodeWithTag("tokens_available_metric").assertIsDisplayed()
        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("tokens_mark_sober_today"))
        composeRule.onNodeWithTag("tokens_mark_sober_today").assertIsDisplayed()

        // Switch to Pensamientos tab
        composeRule.onNodeWithTag("impulse_tab_thoughts").performClick()
        composeRule.onNodeWithTag("thoughts_toggle_form_button").assertIsDisplayed()
        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("thoughts_behavior_input"))
        composeRule.onNodeWithTag("thoughts_behavior_input").assertIsDisplayed()
        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("thoughts_save_button"))
        composeRule.onNodeWithTag("thoughts_save_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `home screen hides explicit wording when discreet mode is enabled`() {
        composeRule.setContent {
            SocraticaTheme {
                HomeScreen(
                    userDisplayName = "Ulises",
                    sessions = emptyList(),
                    isCreating = false,
                    errorMessage = null,
                    onStartPreset = {},
                    onResumeSession = {},
                    onToggleActionDone = { _, _ -> },
                    onOpenActionsTab = {},
                    onSignOut = {},
                    isAiReadyLocally = true,
                    isUsingDirectGemini = true,
                    impulseStreakDays = 5,
                    impulseDiscreetMode = true,
                    onOpenImpulseModule = {}
                )
            }
        }

        composeRule.onNodeWithTag("start_impulse_module_button").assertIsDisplayed()
        composeRule.onNodeWithText("Espacio de regulación y hábitos").assertIsDisplayed()
        composeRule.onNodeWithText("5 días").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("Salir de impulsos sexuales").fetchSemanticsNodes().isEmpty()
        )
    }
}
