package com.example.data.config

/**
 * Centralized AI model, provider, and authority configuration for Theophilux Study.
 */
object AiConfig {
    const val GEMINI_API_BASE_URL = "https://generativelanguage.googleapis.com/"
    const val OPENROUTER_API_BASE_URL = "https://openrouter.ai/api/v1/"

    /**
     * Verified currently supported Gemini model identifier (`gemini-2.5-flash`).
     */
    const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"

    /**
     * Model used for structured reasoning tasks such as CAT exam generation and syllabus parsing.
     */
    const val REASONING_GEMINI_MODEL = "gemini-2.5-flash"

    /**
     * Default OpenRouter model slug when OpenRouter is selected as the AI agent.
     */
    const val DEFAULT_OPENROUTER_MODEL = "google/gemini-2.5-flash"

    val POPULAR_OPENROUTER_MODELS = listOf(
        "openrouter/free",
        "openrouter/auto",
        "google/gemini-2.5-flash",
        "openai/gpt-4o-mini",
        "anthropic/claude-3.5-sonnet",
        "deepseek/deepseek-chat",
        "meta-llama/llama-3.3-70b-instruct:free"
    )

    const val CONNECT_TIMEOUT_SECONDS = 60L
    const val READ_TIMEOUT_SECONDS = 60L
    const val WRITE_TIMEOUT_SECONDS = 60L

    object Provider {
        const val AUTO = "AUTO"
        const val OPENROUTER = "OPENROUTER"
        const val GEMINI = "GEMINI"
    }

    /**
     * Clear source attribution tags to distinguish official lecturer material from AI commentary.
     */
    object SourceAuthority {
        const val LECTURER_OFFICIAL = "LECTURER_OFFICIAL"
        const val UNIVERSITY_OFFICIAL = "UNIVERSITY_OFFICIAL"
        const val STUDENT_PERSONAL = "STUDENT_PERSONAL"
        const val AI_SUPPLEMENTARY = "AI_SUPPLEMENTARY"
    }
}
