package com.example.data

import com.example.data.ai.AiRouter
import com.example.data.config.AiConfig
import org.json.JSONArray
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiRouterTest {

    private var originalProvider: String = AiConfig.Provider.AUTO
    private var originalGeminiCustomKey: String? = null
    private var originalOpenRouterCustomKey: String? = null
    private var originalOpenRouterModel: String = AiConfig.DEFAULT_OPENROUTER_MODEL

    @Before
    fun setUp() {
        originalProvider = AiRouter.preferredProvider
        originalGeminiCustomKey = GeminiClient.customApiKey
        originalOpenRouterCustomKey = OpenRouterClient.customApiKey
        originalOpenRouterModel = OpenRouterClient.activeModelId

        AiRouter.preferredProvider = AiConfig.Provider.AUTO
        GeminiClient.customApiKey = null
        OpenRouterClient.customApiKey = null
        OpenRouterClient.activeModelId = AiConfig.DEFAULT_OPENROUTER_MODEL
    }

    @After
    fun tearDown() {
        AiRouter.preferredProvider = originalProvider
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

        assertEquals(AiConfig.Provider.OPENROUTER, AiRouter.resolveActiveProvider())
        assertEquals("OpenRouter · anthropic/claude-3.5-sonnet", AiRouter.activeAgentSummary())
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
