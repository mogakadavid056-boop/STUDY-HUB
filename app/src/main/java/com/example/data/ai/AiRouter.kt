package com.example.data.ai

import com.example.data.GeminiClient
import com.example.data.OpenRouterClient
import com.example.data.config.AiConfig
import com.example.data.diagnostics.CrashDiagnostics
import kotlinx.coroutines.CancellationException

/**
 * Central AI agent router supporting OpenRouter and direct Gemini API,
 * task-based model selection, Fast/Balanced/Deep response modes,
 * bounded LRU+TTL response caching, and single-fallback discipline.
 */
object AiRouter {

    private const val MAX_CACHE_ENTRIES = 48
    private const val CACHE_TTL_MS = 15 * 60 * 1000L

    private data class CacheEntry(
        val value: String,
        val storedAtMs: Long
    )

    private val cacheLock = Any()
    private val responseCache = object : LinkedHashMap<String, CacheEntry>(MAX_CACHE_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>?): Boolean {
            return size > MAX_CACHE_ENTRIES
        }
    }

    @Volatile
    var cacheHitCount: Int = 0
        private set

    var preferredProvider: String = AiConfig.Provider.AUTO
    var activeResponseMode: AiConfig.ResponseMode = AiConfig.ResponseMode.BALANCED

    fun clearCache() = synchronized(cacheLock) {
        responseCache.clear()
        cacheHitCount = 0
    }

    internal fun putCacheForTest(key: String, value: String) = synchronized(cacheLock) {
        responseCache[key] = CacheEntry(value, System.currentTimeMillis())
    }

    internal fun buildCacheKey(
        provider: String,
        model: String,
        responseMode: AiConfig.ResponseMode,
        taskType: AiConfig.TaskType,
        responseMimeType: String?,
        systemInstruction: String?,
        prompt: String
    ): String {
        return listOf(
            provider,
            model,
            responseMode.name,
            taskType.name,
            responseMimeType.orEmpty(),
            systemInstruction.orEmpty().hashCode().toString(),
            prompt.hashCode().toString(),
            prompt.length.toString()
        ).joinToString("|")
    }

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
        AiConfig.Provider.OPENROUTER -> "OpenRouter · ${OpenRouterClient.activeModelId} · ${activeResponseMode.label}"
        AiConfig.Provider.GEMINI -> "Gemini · ${GeminiClient.activeModelId} · ${activeResponseMode.label}"
        else -> "No AI key active"
    }

    suspend fun generateRaw(
        prompt: String,
        systemInstruction: String? = null,
        temperature: Float = 0.4f,
        responseMimeType: String? = null,
        taskType: AiConfig.TaskType = AiConfig.TaskType.EXPLANATION,
        responseMode: AiConfig.ResponseMode = activeResponseMode,
        skipCache: Boolean = false
    ): Result<String> {
        val active = resolveActiveProvider()
        if (active == "NONE") {
            return Result.failure(
                IllegalStateException(
                    "No AI key configured. Add OPENROUTER_API_KEY or GEMINI_API_KEY in AI Studio Secrets or Profile > API & Cloud."
                )
            )
        }

        val resolvedModel = if (active == AiConfig.Provider.OPENROUTER) {
            AiConfig.selectOpenRouterModel(OpenRouterClient.activeModelId, taskType, responseMode)
        } else {
            AiConfig.selectGeminiModel(GeminiClient.activeModelId, taskType, responseMode)
        }

        val cacheKey = buildCacheKey(
            provider = active,
            model = resolvedModel,
            responseMode = responseMode,
            taskType = taskType,
            responseMimeType = responseMimeType,
            systemInstruction = systemInstruction,
            prompt = prompt
        )

        if (!skipCache) {
            val cached = synchronized(cacheLock) {
                val entry = responseCache[cacheKey]
                if (entry != null && System.currentTimeMillis() - entry.storedAtMs <= CACHE_TTL_MS) {
                    cacheHitCount++
                    entry.value
                } else {
                    if (entry != null) responseCache.remove(cacheKey)
                    null
                }
            }
            if (cached != null) {
                return Result.success(cached)
            }
        }

        val result = when (active) {
            AiConfig.Provider.OPENROUTER -> {
                val primary = OpenRouterClient.generateRaw(
                    prompt = prompt,
                    systemInstruction = systemInstruction,
                    temperature = temperature,
                    responseMimeType = responseMimeType,
                    modelId = resolvedModel,
                    taskType = taskType,
                    responseMode = responseMode
                )
                val err = primary.exceptionOrNull()
                if (err is CancellationException) throw err
                val isAuth = err?.localizedMessage?.contains("401") == true ||
                    err?.localizedMessage?.contains("403") == true

                if (primary.isFailure &&
                    !isAuth &&
                    preferredProvider.equals(AiConfig.Provider.AUTO, ignoreCase = true) &&
                    GeminiClient.hasConfiguredDirectKey()
                ) {
                    CrashDiagnostics.record("AI_ROUTER", "OpenRouter failed; falling back to Gemini in AUTO mode", severity = "WARN")
                    val fallback = GeminiClient.generateDirectRaw(
                        prompt = prompt,
                        systemInstruction = systemInstruction,
                        temperature = temperature,
                        responseMimeType = responseMimeType,
                        modelId = AiConfig.selectGeminiModel(GeminiClient.activeModelId, taskType, responseMode)
                    )
                    if (fallback.isSuccess) fallback else primary
                } else {
                    primary
                }
            }
            else -> {
                val primary = GeminiClient.generateDirectRaw(
                    prompt = prompt,
                    systemInstruction = systemInstruction,
                    temperature = temperature,
                    responseMimeType = responseMimeType,
                    modelId = resolvedModel
                )
                val err = primary.exceptionOrNull()
                if (err is CancellationException) throw err
                val isAuth = err?.localizedMessage?.contains("401") == true ||
                    err?.localizedMessage?.contains("403") == true

                if (primary.isFailure &&
                    !isAuth &&
                    preferredProvider.equals(AiConfig.Provider.AUTO, ignoreCase = true) &&
                    OpenRouterClient.hasConfiguredApiKey()
                ) {
                    CrashDiagnostics.record("AI_ROUTER", "Gemini failed; falling back to OpenRouter in AUTO mode", severity = "WARN")
                    val fallback = OpenRouterClient.generateRaw(
                        prompt = prompt,
                        systemInstruction = systemInstruction,
                        temperature = temperature,
                        responseMimeType = responseMimeType,
                        modelId = AiConfig.selectOpenRouterModel(OpenRouterClient.activeModelId, taskType, responseMode),
                        taskType = taskType,
                        responseMode = responseMode
                    )
                    if (fallback.isSuccess) fallback else primary
                } else {
                    primary
                }
            }
        }

        if (result.isSuccess && !skipCache) {
            val text = result.getOrNull()
            if (!text.isNullOrBlank()) {
                synchronized(cacheLock) {
                    responseCache[cacheKey] = CacheEntry(text, System.currentTimeMillis())
                }
            }
        } else if (result.isFailure) {
            val err = result.exceptionOrNull()
            if (err !is CancellationException) {
                CrashDiagnostics.record("AI_ROUTER", "AI generation error", severity = "WARN", throwable = err)
            }
        }

        return result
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
            temperature = 0.0f,
            taskType = AiConfig.TaskType.EXPLANATION,
            responseMode = AiConfig.ResponseMode.FAST,
            skipCache = true
        ).map { reply ->
            "Connected (${activeAgentSummary()}): ${reply.take(60)}"
        }
    }
}
