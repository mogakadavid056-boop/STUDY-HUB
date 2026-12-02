package com.example.data.config

/**
 * Centralized AI model, provider, task routing, and source authority configuration for Theophilux Study.
 */
object AiConfig {
    const val GEMINI_API_BASE_URL = "https://generativelanguage.googleapis.com/"
    const val OPENROUTER_API_BASE_URL = "https://openrouter.ai/api/v1/"

    const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
    const val REASONING_GEMINI_MODEL = "gemini-2.5-flash"

    const val DEFAULT_OPENROUTER_MODEL = "google/gemini-2.5-flash"
    const val FAST_OPENROUTER_MODEL = "google/gemini-2.5-flash"
    const val FALLBACK_OPENROUTER_MODEL = "openrouter/free"
    const val FALLBACK_OCR_OPENROUTER_MODEL = "qwen/qwen2.5-vl-72b-instruct:free"

    val POPULAR_OPENROUTER_MODELS = listOf(
        "openrouter/free",
        "openrouter/auto",
        "google/gemini-2.5-flash",
        "openai/gpt-4o-mini",
        "anthropic/claude-3.5-sonnet",
        "deepseek/deepseek-chat",
        "meta-llama/llama-3.3-70b-instruct:free"
    )

    const val CONNECT_TIMEOUT_SECONDS = 30L
    const val READ_TIMEOUT_SECONDS = 45L
    const val WRITE_TIMEOUT_SECONDS = 30L

    enum class ResponseMode(val label: String, val maxTokensHint: Int) {
        FAST("Fast", 700),
        BALANCED("Balanced", 1400),
        DEEP_REASONING("Deep Reasoning", 2400);

        companion object {
            fun fromName(raw: String?): ResponseMode =
                entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
        }
    }

    enum class TaskType {
        EXPLANATION,
        SUMMARY,
        QUIZ_GENERATION,
        COMPLEX_REASONING,
        OCR
    }

    fun selectOpenRouterModel(
        configuredModel: String,
        taskType: TaskType,
        responseMode: ResponseMode
    ): String {
        val clean = configuredModel.trim().ifBlank { DEFAULT_OPENROUTER_MODEL }
        if (clean == "openrouter/free") return clean
        return when (responseMode) {
            ResponseMode.FAST -> when (taskType) {
                TaskType.OCR -> FAST_OPENROUTER_MODEL
                TaskType.EXPLANATION, TaskType.SUMMARY ->
                    if (clean.contains("claude", ignoreCase = true) || clean.contains("deepseek", ignoreCase = true)) {
                        FAST_OPENROUTER_MODEL
                    } else {
                        clean
                    }
                TaskType.QUIZ_GENERATION, TaskType.COMPLEX_REASONING -> clean
            }
            ResponseMode.BALANCED -> clean
            ResponseMode.DEEP_REASONING -> when (taskType) {
                TaskType.COMPLEX_REASONING, TaskType.QUIZ_GENERATION -> clean
                else -> clean
            }
        }
    }

    fun selectSingleOpenRouterFallback(primaryModel: String, taskType: TaskType): String? {
        val fallback = if (taskType == TaskType.OCR) FALLBACK_OCR_OPENROUTER_MODEL else FALLBACK_OPENROUTER_MODEL
        return fallback.takeIf { !it.equals(primaryModel, ignoreCase = true) }
    }

    fun selectGeminiModel(
        configuredModel: String,
        taskType: TaskType,
        responseMode: ResponseMode
    ): String {
        val clean = configuredModel.trim().ifBlank { DEFAULT_GEMINI_MODEL }
        return when {
            responseMode == ResponseMode.DEEP_REASONING && taskType == TaskType.COMPLEX_REASONING ->
                REASONING_GEMINI_MODEL
            else -> clean
        }
    }

    object Provider {
        const val AUTO = "AUTO"
        const val OPENROUTER = "OPENROUTER"
        const val GEMINI = "GEMINI"
    }

    object SourceAuthority {
        const val LECTURER_OFFICIAL = "LECTURER_OFFICIAL"
        const val UNIVERSITY_OFFICIAL = "UNIVERSITY_OFFICIAL"
        const val STUDENT_PERSONAL = "STUDENT_PERSONAL"
        const val AI_SUPPLEMENTARY = "AI_SUPPLEMENTARY"
    }
}
