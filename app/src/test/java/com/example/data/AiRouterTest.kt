package com.example.data

import com.example.data.academic.DocumentPageEntity
import com.example.data.academic.StudyDocumentEntity
import com.example.data.academic.UnitTopicEntity
import com.example.data.ai.AcademicAiService
import com.example.data.ai.AiRouter
import com.example.data.config.AiConfig
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiRouterTest {

    private var originalProvider: String = AiConfig.Provider.AUTO
    private var originalGeminiCustomKey: String? = null
    private var originalOpenRouterCustomKey: String? = null
    private var originalOpenRouterModel: String = AiConfig.DEFAULT_OPENROUTER_MODEL
    private var originalResponseMode: AiConfig.ResponseMode = AiConfig.ResponseMode.BALANCED

    @Before
    fun setUp() {
        originalProvider = AiRouter.preferredProvider
        originalGeminiCustomKey = GeminiClient.customApiKey
        originalOpenRouterCustomKey = OpenRouterClient.customApiKey
        originalOpenRouterModel = OpenRouterClient.activeModelId
        originalResponseMode = AiRouter.activeResponseMode

        AiRouter.preferredProvider = AiConfig.Provider.AUTO
        AiRouter.activeResponseMode = AiConfig.ResponseMode.BALANCED
        AiRouter.clearCache()
        GeminiClient.customApiKey = null
        OpenRouterClient.customApiKey = null
        OpenRouterClient.activeModelId = AiConfig.DEFAULT_OPENROUTER_MODEL
    }

    @After
    fun tearDown() {
        AiRouter.preferredProvider = originalProvider
        AiRouter.activeResponseMode = originalResponseMode
        AiRouter.clearCache()
        GeminiClient.customApiKey = originalGeminiCustomKey
        OpenRouterClient.customApiKey = originalOpenRouterCustomKey
        OpenRouterClient.activeModelId = originalOpenRouterModel
    }

    @Test
    fun autoModePrefersOpenRouterWhenOpenRouterKeyConfigured() {
        OpenRouterClient.customApiKey = "sk-or-v1-test-key"
        GeminiClient.customApiKey = "AIzaTestGeminiKey"
        AiRouter.preferredProvider = AiConfig.Provider.AUTO

        assertEquals(AiConfig.Provider.OPENROUTER, AiRouter.resolveActiveProvider())
        assertTrue(AiRouter.shouldUseOpenRouter())
        assertTrue(AiRouter.hasConfiguredProvider())
        assertTrue(AiRouter.activeAgentSummary().startsWith("OpenRouter"))
    }

    @Test
    fun explicitGeminiUsesGeminiWhenBothKeysPresent() {
        OpenRouterClient.customApiKey = "sk-or-v1-test-key"
        GeminiClient.customApiKey = "AIzaTestGeminiKey"
        AiRouter.preferredProvider = AiConfig.Provider.GEMINI

        assertEquals(AiConfig.Provider.GEMINI, AiRouter.resolveActiveProvider())
        assertFalse(AiRouter.shouldUseOpenRouter())
        assertTrue(AiRouter.hasConfiguredProvider())
        assertTrue(AiRouter.activeAgentSummary().startsWith("Gemini"))
    }

    @Test
    fun explicitOpenRouterRequiresOpenRouterKey() {
        OpenRouterClient.customApiKey = "sk-or-v1-test-key"
        OpenRouterClient.activeModelId = "anthropic/claude-3.5-sonnet"
        AiRouter.preferredProvider = AiConfig.Provider.OPENROUTER
        AiRouter.activeResponseMode = AiConfig.ResponseMode.BALANCED

        assertEquals(AiConfig.Provider.OPENROUTER, AiRouter.resolveActiveProvider())
        assertEquals("OpenRouter · anthropic/claude-3.5-sonnet · Balanced", AiRouter.activeAgentSummary())
    }

    @Test
    fun normalizeKeyStripsBearerQuotesAndWhitespace() {
        assertEquals("sk-or-v1-abc123", OpenRouterClient.normalizeKey("  \"Bearer sk-or-v1-abc123\"  "))
        assertEquals("sk-or-v1-xyz", OpenRouterClient.normalizeKey("bearer sk-or-v1-xyz\n"))
    }

    @Test
    fun skOrKeyPastedIntoGeminiSlotAutoRoutesToOpenRouter() {
        OpenRouterClient.customApiKey = null
        GeminiClient.customApiKey = "sk-or-v1-misplaced-key"
        AiRouter.preferredProvider = AiConfig.Provider.AUTO

        assertTrue(OpenRouterClient.hasConfiguredApiKey())
        assertFalse(GeminiClient.hasConfiguredDirectKey())
        assertEquals(AiConfig.Provider.OPENROUTER, AiRouter.resolveActiveProvider())
    }

    @Test
    fun responseModeAndTaskTypeSelectExpectedModelsAndSingleFallbackOnly() {
        val fastModel = AiConfig.selectOpenRouterModel(
            configuredModel = "anthropic/claude-3.5-sonnet",
            taskType = AiConfig.TaskType.SUMMARY,
            responseMode = AiConfig.ResponseMode.FAST
        )
        assertEquals(AiConfig.FAST_OPENROUTER_MODEL, fastModel)

        val deepModel = AiConfig.selectOpenRouterModel(
            configuredModel = "anthropic/claude-3.5-sonnet",
            taskType = AiConfig.TaskType.COMPLEX_REASONING,
            responseMode = AiConfig.ResponseMode.DEEP_REASONING
        )
        assertEquals("anthropic/claude-3.5-sonnet", deepModel)

        assertEquals(
            AiConfig.FALLBACK_OPENROUTER_MODEL,
            AiConfig.selectSingleOpenRouterFallback("anthropic/claude-3.5-sonnet", AiConfig.TaskType.EXPLANATION)
        )
        assertNull(
            AiConfig.selectSingleOpenRouterFallback(AiConfig.FALLBACK_OPENROUTER_MODEL, AiConfig.TaskType.EXPLANATION)
        )
        assertEquals(
            AiConfig.FALLBACK_OCR_OPENROUTER_MODEL,
            AiConfig.selectSingleOpenRouterFallback("google/gemini-2.5-flash", AiConfig.TaskType.OCR)
        )
    }

    @Test
    fun authFailuresAbortImmediatelyWhileTransientFailuresAllowRetry() {
        assertTrue(OpenRouterClient.isAuthFailure(401))
        assertTrue(OpenRouterClient.isAuthFailure(403))
        assertFalse(OpenRouterClient.isAuthFailure(429))

        assertTrue(OpenRouterClient.isTransientFailure(429, null))
        assertTrue(OpenRouterClient.isTransientFailure(503, null))
        assertTrue(OpenRouterClient.isTransientFailure(null, IOException("timeout")))
        assertFalse(OpenRouterClient.isTransientFailure(401, null))
        assertFalse(OpenRouterClient.isTransientFailure(402, null))
    }

    @Test
    fun aiRouterServesBoundedCacheHitWithoutNetworkCall() = runBlocking {
        OpenRouterClient.customApiKey = "sk-or-v1-test-key"
        AiRouter.preferredProvider = AiConfig.Provider.OPENROUTER
        val resolvedModel = AiConfig.selectOpenRouterModel(
            OpenRouterClient.activeModelId,
            AiConfig.TaskType.EXPLANATION,
            AiConfig.ResponseMode.BALANCED
        )
        val prompt = "Explain coastal longshore drift"
        val key = AiRouter.buildCacheKey(
            provider = AiConfig.Provider.OPENROUTER,
            model = resolvedModel,
            responseMode = AiConfig.ResponseMode.BALANCED,
            taskType = AiConfig.TaskType.EXPLANATION,
            responseMimeType = null,
            systemInstruction = "Be concise",
            prompt = prompt
        )
        AiRouter.putCacheForTest(key, "Cached explanation for coastal longshore drift")

        val res = AiRouter.generateRaw(
            prompt = prompt,
            systemInstruction = "Be concise",
            taskType = AiConfig.TaskType.EXPLANATION,
            responseMode = AiConfig.ResponseMode.BALANCED
        )
        assertTrue(res.isSuccess)
        assertEquals("Cached explanation for coastal longshore drift", res.getOrNull())
        assertEquals(1, AiRouter.cacheHitCount)

        AiRouter.clearCache()
        assertEquals(0, AiRouter.cacheHitCount)
    }

    @Test
    fun ragRetrieverRanksLecturerMaterialAbovePersonalNotesAndCitesPageNumber() {
        val topics = listOf(
            UnitTopicEntity(
                id = 1L,
                unitId = 10L,
                title = "Coastal Geomorphology",
                officialOutlineNotes = "Waves, longshore drift, spits",
                sourceAuthority = AiConfig.SourceAuthority.UNIVERSITY_OFFICIAL
            )
        )
        val personalDoc = StudyDocumentEntity(
            id = 100L,
            unitId = 10L,
            title = "My Rough Notes",
            documentType = "PERSONAL_NOTE",
            sourceAuthority = AiConfig.SourceAuthority.STUDENT_PERSONAL
        )
        val lecturerDoc = StudyDocumentEntity(
            id = 200L,
            unitId = 10L,
            title = "AGEG 203 Lecturer Slides",
            documentType = "LECTURE_NOTES",
            sourceAuthority = AiConfig.SourceAuthority.LECTURER_OFFICIAL
        )
        val pages = mapOf(
            100L to listOf(
                DocumentPageEntity(documentId = 100L, pageNumber = 1, extractedText = "Longshore drift moves sand diagonally.")
            ),
            200L to listOf(
                DocumentPageEntity(documentId = 200L, pageNumber = 7, extractedText = "Longshore drift transports sediment along Swahili coast beaches due to oblique wave approach.")
            )
        )

        val chunks = AcademicAiService.retrieveRelevantChunks(
            query = "How does longshore drift transport sediment?",
            topics = topics,
            documents = listOf(personalDoc, lecturerDoc),
            pagesByDocId = pages
        )

        assertTrue(chunks.isNotEmpty())
        assertEquals(AiConfig.SourceAuthority.LECTURER_OFFICIAL, chunks.first().authority)
        assertEquals("AGEG 203 Lecturer Slides, p.7", chunks.first().sourceLabel)
        assertNotEquals(AiConfig.SourceAuthority.AI_SUPPLEMENTARY, chunks.first().authority)
    }

    @Test
    fun extractAssistantTextHandlesStringArrayAndReasoning() {
        val stringResp = JSONObject().put(
            "choices",
            JSONArray().put(
                JSONObject().put("message", JSONObject().put("content", "Hello Geography"))
            )
        )
        assertEquals("Hello Geography", OpenRouterClient.extractAssistantText(stringResp))

        val arrayResp = JSONObject().put(
            "choices",
            JSONArray().put(
                JSONObject().put(
                    "message",
                    JSONObject().put(
                        "content",
                        JSONArray().put(JSONObject().put("type", "text").put("text", "Part 1"))
                    )
                )
            )
        )
        assertEquals("Part 1", OpenRouterClient.extractAssistantText(arrayResp))

        val reasoningResp = JSONObject().put(
            "choices",
            JSONArray().put(
                JSONObject().put(
                    "message",
                    JSONObject().put("content", "").put("reasoning", "Fallback reasoning output")
                )
            )
        )
        assertEquals("Fallback reasoning output", OpenRouterClient.extractAssistantText(reasoningResp))
    }

    @Test
    fun extractErrorMessageHandlesStringCodeAndMetadata() {
        val errorJson = """
            {"error":{"message":"Insufficient credits","code":"402","metadata":{"raw":"Add credits or use free model"}}}
        """.trimIndent()
        val msg = OpenRouterClient.extractErrorMessage(errorJson)
        assertTrue(msg.contains("Insufficient credits"))
        assertTrue(msg.contains("Add credits or use free model"))
    }
}
