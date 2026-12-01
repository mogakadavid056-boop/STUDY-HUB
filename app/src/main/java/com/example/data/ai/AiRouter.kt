package com.example.data.ai

import com.example.data.GeminiClient
import com.example.data.OpenRouterClient
import com.example.data.config.AiConfig

/**
 * Central AI agent router supporting OpenRouter (preferred when configured or selected)
 * and direct Gemini API with automatic fallback when in AUTO mode.
 */
object AiRouter {

    var preferredProvider: String = AiConfig.Provider.AUTO

    fun resolveActiveProvider(): String = when (preferredProvider.uppercase()) {
        AiConfig.Provider.OPENROUTER -> {
            if (OpenRouterClient.hasConfiguredApiKey()) AiConfig.Provider.OPENROUTER else "NONE"
        }
        AiConfig.Provider.GEMINI -> {
            if (GeminiClient.hasConfiguredDirectKey()) AiConfig.Provider.GEMINI else "NONE"
        }
        else -> when {
            OpenRouterClient.hasConfiguredApiKey() -> AiConfig.Provider.OPENROUTER
            GeminiClient.hasConfiguredDirectKey() -> AiConfig.Provider.GEMINI
            else -> "NONE"
        }
    }

    fun hasConfiguredProvider(): Boolean = resolveActiveProvider() != "NONE"

    fun shouldUseOpenRouter(): Boolean = resolveActiveProvider() == AiConfig.Provider.OPENROUTER

    fun activeAgentSummary(): String = when (resolveActiveProvider()) {
        AiConfig.Provider.OPENROUTER -> "OpenRouter · ${OpenRouterClient.activeModelId}"
        AiConfig.Provider.GEMINI -> "Gemini · ${GeminiClient.activeModelId}"
        else -> "No AI key active"
    }

    suspend fun generateRaw(
        prompt: String,
        systemInstruction: String? = null,
        temperature: Float = 0.4f,
        responseMimeType: String? = null
    ): Result<String> {
        val active = resolveActiveProvider()
        return when (active) {
            AiConfig.Provider.OPENROUTER -> {
                val primary = OpenRouterClient.generateRaw(
                    prompt = prompt,
                    systemInstruction = systemInstruction,
                    temperature = temperature,
                    responseMimeType = responseMimeType,
                    modelId = OpenRouterClient.activeModelId
                )
                if (primary.isFailure &&
                    preferredProvider.equals(AiConfig.Provider.AUTO, ignoreCase = true) &&
                    GeminiClient.hasConfiguredDirectKey()
                ) {
                    val fallback = GeminiClient.generateDirectRaw(
                        prompt = prompt,
                        systemInstruction = systemInstruction,
                        temperature = temperature,
                        responseMimeType = responseMimeType,
                        modelId = GeminiClient.activeModelId
                    )
                    if (fallback.isSuccess) return fallback
                }
                primary
            }
            AiConfig.Provider.GEMINI -> {
                val primary = GeminiClient.generateDirectRaw(
                    prompt = prompt,
                    systemInstruction = systemInstruction,
                    temperature = temperature,
                    responseMimeType = responseMimeType,
                    modelId = GeminiClient.activeModelId
                )
                if (primary.isFailure &&
                    preferredProvider.equals(AiConfig.Provider.AUTO, ignoreCase = true) &&
                    OpenRouterClient.hasConfiguredApiKey()
                ) {
                    val fallback = OpenRouterClient.generateRaw(
                        prompt = prompt,
                        systemInstruction = systemInstruction,
                        temperature = temperature,
                        responseMimeType = responseMimeType,
                        modelId = OpenRouterClient.activeModelId
                    )
                    if (fallback.isSuccess) return fallback
                }
                primary
            }
            else -> Result.failure(
                IllegalStateException(
                    "No AI key configured. Add OPENROUTER_API_KEY or GEMINI_API_KEY in AI Studio Secrets or Profile > API & Cloud."
                )
            )
        }
    }

    suspend fun performOcr(filePath: String): String {
        return when (resolveActiveProvider()) {
            AiConfig.Provider.OPENROUTER -> OpenRouterClient.performOcr(filePath)
            AiConfig.Provider.GEMINI -> GeminiClient.performDirectOcr(filePath)
            else -> "[AI Key missing. Configure OPENROUTER_API_KEY or GEMINI_API_KEY in AI Studio Secrets or Profile > API & Cloud.]"
        }
    }

    suspend fun testActiveAgent(): Result<String> {
        val provider = resolveActiveProvider()
        if (provider == "NONE") {
            return Result.failure(
                IllegalStateException("No AI key detected. Add OPENROUTER_API_KEY in AI Studio Secrets or Profile > API & Cloud.")
            )
        }
        return generateRaw(
            prompt = "Reply with exactly: Agent OK",
            systemInstruction = "Keep response under 10 words.",
            temperature = 0.0f
        ).map { reply ->
            "Connected (${activeAgentSummary()}): ${reply.take(60)}"
        }
    }
}
