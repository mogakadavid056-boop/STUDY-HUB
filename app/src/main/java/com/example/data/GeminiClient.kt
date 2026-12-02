package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.squareup.moshi.Moshi
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit
import com.example.BuildConfig
import com.example.data.ai.AiRouter
import com.example.data.config.AiConfig
import retrofit2.http.Path

// --- Gemini Request/Response Models for Moshi ---

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiContent? = null,
    val generationConfig: GeminiGenerationConfig? = null
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String? = null,
    val inlineData: GeminiInlineData? = null
)

@JsonClass(generateAdapter = true)
data class GeminiInlineData(
    val mimeType: String,
    val data: String // Base64 encoded string
)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(
    val responseMimeType: String? = null,
    val temperature: Float? = null
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<GeminiCandidate>?
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent?
)

// --- Interface for Retrofit ---
interface GeminiApiService {
    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContent(
        @Path("model") model: String,
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

// --- Moshi parsed structures ---
@JsonClass(generateAdapter = true)
data class GeneratedQuestion(
    val questionText: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val correctOption: String, // "A", "B", "C", "D"
    val difficulty: String = "Medium"
)

object GeminiClient {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(AiConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(AiConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(AiConfig.WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    private val service: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(AiConfig.GEMINI_API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiApiService::class.java)
    }

    var customApiKey: String? = null
    var activeModelId: String = AiConfig.DEFAULT_GEMINI_MODEL

    fun hasConfiguredDirectKey(): Boolean {
        val key = getApiKey()
        return key.isNotBlank() &&
            key != "MY_GEMINI_API_KEY" &&
            !key.startsWith("sk-or-", ignoreCase = true)
    }

    fun hasConfiguredApiKey(): Boolean = AiRouter.hasConfiguredProvider()

    private fun getApiKey(): String {
        val custom = OpenRouterClient.normalizeKey(customApiKey)
        if (custom.isNotBlank()) {
            return custom
        }
        return OpenRouterClient.normalizeKey(BuildConfig.GEMINI_API_KEY)
    }

    suspend fun generateRaw(
        prompt: String,
        systemInstruction: String? = null,
        temperature: Float = 0.4f,
        responseMimeType: String? = null,
        modelId: String = activeModelId
    ): Result<String> {
        return if (AiRouter.shouldUseOpenRouter()) {
            OpenRouterClient.generateRaw(
                prompt = prompt,
                systemInstruction = systemInstruction,
                temperature = temperature,
                responseMimeType = responseMimeType
            )
        } else {
            generateDirectRaw(prompt, systemInstruction, temperature, responseMimeType, modelId)
        }
    }

    suspend fun generateDirectRaw(
        prompt: String,
        systemInstruction: String? = null,
        temperature: Float = 0.4f,
        responseMimeType: String? = null,
        modelId: String = activeModelId
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = getApiKey()
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY" || apiKey.startsWith("sk-or-", ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalStateException("Gemini API key is not configured.")
            )
        }
        val request = GeminiRequest(
            contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = prompt)))),
            systemInstruction = systemInstruction?.takeIf { it.isNotBlank() }?.let {
                GeminiContent(parts = listOf(GeminiPart(text = it)))
            },
            generationConfig = GeminiGenerationConfig(
                responseMimeType = responseMimeType,
                temperature = temperature
            )
        )
        try {
            val response = service.generateContent(modelId, apiKey, request)
            val text = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
            if (text.isNullOrBlank()) {
                Result.failure(IllegalStateException("Empty response from Gemini."))
            } else {
                Result.success(text)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: retrofit2.HttpException) {
            val raw = try {
                e.response()?.errorBody()?.string().orEmpty()
            } catch (_: Exception) {
                ""
            }
            val parsed = OpenRouterClient.extractErrorMessage(raw)
            val msg = when (e.code()) {
                401, 403 -> "Invalid or restricted Gemini API key (HTTP ${e.code()}). $parsed"
                429 -> "Gemini rate limit reached (429). Retry shortly or switch model/mode. $parsed"
                else -> "Gemini HTTP ${e.code()}: $parsed"
            }
            Result.failure(IllegalStateException(msg))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Helper to encode image file path to sample-resized Base64 JPEG string.
     */
    private fun encodeImageFileToBase64(filePath: String): String? {
        return try {
            val file = File(filePath)
            if (!file.exists()) return null
            
            // Just decode bounds to get original dimensions
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(filePath, options)
            val srcWidth = options.outWidth
            val srcHeight = options.outHeight
            
            // Limit to max 1024px to keep requests small, fast, and high quality enough for OCR
            val maxDim = 1024
            var sampleSize = 1
            while (srcWidth / sampleSize > maxDim || srcHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            
            val scaleOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            }
            val bitmap = BitmapFactory.decodeFile(filePath, scaleOptions) ?: return null
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 75, outputStream)
            val byteArray = outputStream.toByteArray()
            Base64.encodeToString(byteArray, Base64.NO_WRAP)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Performs optical character recognition on local image file using Gemini 3.5 Flash.
     */
    suspend fun performOcr(filePath: String): String {
        return AiRouter.performOcr(filePath)
    }

    suspend fun performDirectOcr(filePath: String): String = withContext(Dispatchers.IO) {
        val apiKey = getApiKey()
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "[API Key missing. Please set your GEMINI_API_KEY in the Secrets Panel to perform OCR.]"
        }

        val base64Image = encodeImageFileToBase64(filePath)
            ?: return@withContext "[Error: Failed to encode or locate page image.]"

        val prompt = "This is a page from a textbook or personal study notebook. Read and transcribe all written or typed English text from this image as clearly as possible. Maintain original headings and layout where applicable. Provide only the text transcripts; do not explain or add commentary."

        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(
                    parts = listOf(
                        GeminiPart(text = prompt),
                        GeminiPart(inlineData = GeminiInlineData(mimeType = "image/jpeg", data = base64Image))
                    )
                )
            ),
            generationConfig = GeminiGenerationConfig(temperature = 0.2f)
        )

        try {
            val response = service.generateContent(activeModelId, apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: "[No text detected on this page.]"
        } catch (e: Exception) {
            e.printStackTrace()
            "[OCR failed: ${e.localizedMessage ?: "Connection error"}]"
        }
    }

    /**
     * Explains the extracted text content in simple, structured terms.
     */
    suspend fun explainPage(ocrText: String): String {
        val prompt = "Explain the following study material in very simple, accessible language. Strictly structure your response under these headers using Markdown:\n\n" +
                "### 💡 What It Means\n[Provide a clear, simple breakdown in 1-2 paragraphs]\n\n" +
                "### 🔑 Core Concepts\n[Bullet point the critical terms and definitions]\n\n" +
                "### ✏️ Practical Example\n[Give an illustrative code block, math equation, or scenario showing the concept in action]\n\n" +
                "### 🌍 Real-World Application\n[Explain where and how this is used in modern industries or everyday life]\n\n" +
                "### 🧠 What to Remember\n[The absolute must-remember takeaways for an exam]\n\n" +
                "Study Content:\n$ocrText"

        return AiRouter.generateRaw(
            prompt = prompt,
            systemInstruction = "You are a world-class academic personal tutor.",
            temperature = 0.7f
        ).getOrElse { err ->
            "[Explanation failed: ${err.localizedMessage ?: "Connection error"}]"
        }
    }

    /**
     * Generates a text-based ASCII educational diagram explaining the core concepts.
     */
    suspend fun generateDiagram(ocrText: String): String {
        val prompt = "Based on the following textbook content, create an educational text-based flow-diagram or block diagram using clean Unicode characters (like ┌, ┐, └, ┘, ├, ┤, ─, │) and arrows (↓, →, ←, ↑). The diagram must be responsive and slim enough to fit on a vertical mobile phone screen (max 45 characters wide). Provide ONLY the diagram drawing; do not add markdown code blocks or explanations:\n\n$ocrText"

        return AiRouter.generateRaw(
            prompt = prompt,
            systemInstruction = "You are an expert educational illustrator producing clean text-art diagrams.",
            temperature = 0.4f
        ).getOrElse { err ->
            "Diagram drawing failed: ${err.localizedMessage}"
        }
    }

    /**
     * Generates multiple-choice questions in JSON format based on study content.
     */
    suspend fun generateQuestions(ocrText: String, difficulty: String = "Medium"): List<GeneratedQuestion> = withContext(Dispatchers.IO) {
        if (!AiRouter.hasConfiguredProvider()) {
            return@withContext emptyList()
        }

        val prompt = "Analyze the following study text and generate exactly 3 distinct multiple-choice questions at '$difficulty' difficulty. Each question must strictly use facts from the text. Return the output as a valid JSON array of objects conforming to this schema:\n" +
                "[\n" +
                "  {\n" +
                "    \"questionText\": \"What is...\",\n" +
                "    \"optionA\": \"...\",\n" +
                "    \"optionB\": \"...\",\n" +
                "    \"optionC\": \"...\",\n" +
                "    \"optionD\": \"...\",\n" +
                "    \"correctOption\": \"A\",\n" +
                "    \"difficulty\": \"$difficulty\"\n" +
                "  }\n" +
                "]\n\n" +
                "Do not include any wrapping like ```json or markdown tags, return raw JSON string only. Content:\n\n$ocrText"

        try {
            val rawText = AiRouter.generateRaw(
                prompt = prompt,
                systemInstruction = "You generate multiple-choice study questions as a raw JSON array.",
                temperature = 0.6f,
                responseMimeType = "application/json"
            ).getOrNull() ?: return@withContext emptyList()

            val stripped = rawText
                .replace(Regex("^```(?:json)?\\s*", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s*```$"), "")
                .trim()
            val startIdx = stripped.indexOf('[')
            val endIdx = stripped.lastIndexOf(']')
            val jsonString = if (startIdx >= 0 && endIdx > startIdx) {
                stripped.substring(startIdx, endIdx + 1)
            } else {
                stripped
            }

            val type = Types.newParameterizedType(List::class.java, GeneratedQuestion::class.java)
            val adapter = moshi.adapter<List<GeneratedQuestion>>(type)
            adapter.fromJson(jsonString) ?: emptyList()
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
}
