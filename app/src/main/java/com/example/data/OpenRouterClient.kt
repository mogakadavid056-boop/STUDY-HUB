package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.BuildConfig
import com.example.data.config.AiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Resilient OpenRouter API client using OkHttp + org.json so varying model payloads,
 * reasoning fields, JSON error shapes, and free-tier fallbacks work reliably on Android.
 */
object OpenRouterClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private const val CHAT_COMPLETIONS_URL = "${AiConfig.OPENROUTER_API_BASE_URL}chat/completions"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(AiConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(AiConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(AiConfig.WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    var customApiKey: String? = null
    var activeModelId: String = AiConfig.DEFAULT_OPENROUTER_MODEL

    internal fun normalizeKey(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var cleaned = raw.trim()
            .trim('"', '\'', '`')
            .trim()
        if (cleaned.startsWith("Bearer ", ignoreCase = true)) {
            cleaned = cleaned.substring(7).trim()
        }
        return cleaned
    }

    private fun isPlaceholder(key: String): Boolean {
        return key.isBlank() ||
            key == "MY_OPENROUTER_API_KEY" ||
            key == "MY_GEMINI_API_KEY"
    }

    fun getEffectiveApiKey(): String {
        val custom = normalizeKey(customApiKey)
        if (!isPlaceholder(custom)) return custom

        val buildOpenRouter = normalizeKey(BuildConfig.OPENROUTER_API_KEY)
        if (!isPlaceholder(buildOpenRouter)) return buildOpenRouter

        // Auto-recover if the user accidentally pasted an OpenRouter key (sk-or-...) into the Gemini slot
        val customGem = normalizeKey(GeminiClient.customApiKey)
        if (customGem.startsWith("sk-or-", ignoreCase = true)) return customGem

        val buildGem = normalizeKey(BuildConfig.GEMINI_API_KEY)
        if (buildGem.startsWith("sk-or-", ignoreCase = true)) return buildGem

        return ""
    }

    fun hasConfiguredApiKey(): Boolean = getEffectiveApiKey().isNotBlank()

    private class OpenRouterHttpException(
        val statusCode: Int,
        val errorMessage: String
    ) : Exception(errorMessage)

    suspend fun generateRaw(
        prompt: String,
        systemInstruction: String? = null,
        temperature: Float = 0.4f,
        responseMimeType: String? = null,
        modelId: String = activeModelId
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = getEffectiveApiKey()
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("OpenRouter API key is not configured.")
            )
        }

        val requestedModel = modelId.trim().ifBlank { activeModelId }.ifBlank { AiConfig.DEFAULT_OPENROUTER_MODEL }
        val expectsObject = responseMimeType == "application/json" && !prompt.contains("JSON array", ignoreCase = true)

        val primaryResult = executeWithModelResilience(
            apiKey = apiKey,
            model = requestedModel,
            prompt = prompt,
            systemInstruction = systemInstruction,
            temperature = temperature,
            useJsonObjectFormat = expectsObject
        )
        if (primaryResult.isSuccess) return@withContext primaryResult

        val primaryErr = primaryResult.exceptionOrNull()
        val statusCode = (primaryErr as? OpenRouterHttpException)?.statusCode ?: -1

        // 401 means the API key itself is invalid/unauthorized; do not mask it with model fallbacks
        if (statusCode == 401) {
            return@withContext primaryResult
        }

        // If the selected model needs paid credits (402), is unavailable (404), rate-limited (429),
        // or provider fails (500..504), automatically try OpenRouter's free models so AI works out-of-the-box.
        if (statusCode in listOf(400, 402, 403, 404, 429, 500, 502, 503, 504) || primaryErr !is OpenRouterHttpException) {
            val fallbackModels = listOf(
                "openrouter/free",
                "meta-llama/llama-3.3-70b-instruct:free",
                "google/gemma-3-27b-it:free"
            ).filter { !it.equals(requestedModel, ignoreCase = true) }

            for (fallback in fallbackModels) {
                val retry = executeWithModelResilience(
                    apiKey = apiKey,
                    model = fallback,
                    prompt = prompt,
                    systemInstruction = systemInstruction,
                    temperature = temperature,
                    useJsonObjectFormat = false
                )
                if (retry.isSuccess) return@withContext retry
            }
        }

        primaryResult
    }

    private fun executeWithModelResilience(
        apiKey: String,
        model: String,
        prompt: String,
        systemInstruction: String?,
        temperature: Float,
        useJsonObjectFormat: Boolean
    ): Result<String> {
        val attempt1 = sendTextCompletion(
            apiKey = apiKey,
            model = model,
            prompt = prompt,
            systemInstruction = systemInstruction,
            temperature = temperature,
            useJsonObjectFormat = useJsonObjectFormat,
            mergeSystemIntoUser = false
        )
        if (attempt1.isSuccess) return attempt1

        val err1 = attempt1.exceptionOrNull() as? OpenRouterHttpException ?: return attempt1
        if (err1.statusCode != 400) return attempt1

        if (useJsonObjectFormat) {
            val attemptNoFormat = sendTextCompletion(
                apiKey = apiKey,
                model = model,
                prompt = prompt,
                systemInstruction = systemInstruction,
                temperature = temperature,
                useJsonObjectFormat = false,
                mergeSystemIntoUser = false
            )
            if (attemptNoFormat.isSuccess) return attemptNoFormat
        }

        if (!systemInstruction.isNullOrBlank()) {
            return sendTextCompletion(
                apiKey = apiKey,
                model = model,
                prompt = prompt,
                systemInstruction = systemInstruction,
                temperature = temperature,
                useJsonObjectFormat = false,
                mergeSystemIntoUser = true
            )
        }

        return attempt1
    }

    private fun sendTextCompletion(
        apiKey: String,
        model: String,
        prompt: String,
        systemInstruction: String?,
        temperature: Float,
        useJsonObjectFormat: Boolean,
        mergeSystemIntoUser: Boolean
    ): Result<String> {
        val messagesArray = JSONArray()
        if (!systemInstruction.isNullOrBlank() && !mergeSystemIntoUser) {
            messagesArray.put(
                JSONObject()
                    .put("role", "system")
                    .put("content", systemInstruction)
            )
        }
        val userContent = if (!systemInstruction.isNullOrBlank() && mergeSystemIntoUser) {
            "Instructions:\n$systemInstruction\n\nRequest:\n$prompt"
        } else {
            prompt
        }
        messagesArray.put(
            JSONObject()
                .put("role", "user")
                .put("content", userContent)
        )

        val payload = JSONObject()
            .put("model", model)
            .put("messages", messagesArray)
            .put("temperature", temperature.toDouble())

        if (useJsonObjectFormat) {
            payload.put("response_format", JSONObject().put("type", "json_object"))
        }

        return executeChatHttp(apiKey, payload)
    }

    suspend fun performOcr(
        filePath: String,
        modelId: String = activeModelId
    ): String = withContext(Dispatchers.IO) {
        val apiKey = getEffectiveApiKey()
        if (apiKey.isBlank()) {
            return@withContext "[OpenRouter API Key missing. Configure OPENROUTER_API_KEY in AI Studio Secrets or Profile > API & Cloud.]"
        }

        val base64Image = encodeImageFileToBase64(filePath)
            ?: return@withContext "[Error: Failed to encode or locate page image.]"

        val prompt = "This is a page from a textbook or personal study notebook. Read and transcribe all written or typed text from this image as clearly as possible. Maintain original headings and layout where applicable. Provide only the text transcripts; do not explain or add commentary."

        val candidateModels = buildList {
            val chosen = modelId.trim().ifBlank { activeModelId }
            if (chosen.isNotBlank()) add(chosen)
            add("google/gemini-2.5-flash")
            add("google/gemini-2.0-flash-001")
            add("openai/gpt-4o-mini")
            add("qwen/qwen2.5-vl-72b-instruct:free")
            add("openrouter/free")
        }.distinct()

        var lastError = "Connection error"
        for (candidate in candidateModels) {
            val contentParts = JSONArray()
                .put(JSONObject().put("type", "text").put("text", prompt))
                .put(
                    JSONObject()
                        .put("type", "image_url")
                        .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$base64Image"))
                )

            val payload = JSONObject()
                .put("model", candidate)
                .put(
                    "messages",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", contentParts)
                    )
                )
                .put("temperature", 0.2)

            val result = executeChatHttp(apiKey, payload)
            if (result.isSuccess) {
                return@withContext result.getOrNull().orEmpty().ifBlank { "[No text detected on this page.]" }
            }
            val err = result.exceptionOrNull()
            lastError = err?.localizedMessage ?: "Connection error"
            if (err is OpenRouterHttpException && err.statusCode == 401) {
                break
            }
        }

        "[OCR failed: $lastError]"
    }

    suspend fun testConnection(modelId: String = activeModelId): Result<String> {
        val result = generateRaw(
            prompt = "Reply with exactly: OpenRouter connected",
            systemInstruction = "Keep response under 10 words.",
            temperature = 0.0f,
            modelId = modelId
        )
        return result.map { text ->
            "OpenRouter connected (${modelId.ifBlank { activeModelId }}): ${text.take(60)}"
        }
    }

    private fun executeChatHttp(apiKey: String, payload: JSONObject): Result<String> {
        val request = Request.Builder()
            .url(CHAT_COMPLETIONS_URL)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("HTTP-Referer", "https://theophilux.study.app")
            .addHeader("X-Title", "Theophilux Study")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        return try {
            okHttpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val parsedMsg = extractErrorMessage(rawBody)
                    val friendly = when (response.code) {
                        401 -> "OpenRouter 401 Unauthorized: Check your API key in Secrets or Profile > API & Cloud. $parsedMsg"
                        402 -> "OpenRouter 402 Insufficient credits for model '${payload.optString("model")}'. $parsedMsg"
                        429 -> "OpenRouter 429 Rate limited. Try again shortly or switch models. $parsedMsg"
                        else -> "OpenRouter HTTP ${response.code}: $parsedMsg"
                    }.trim()
                    return Result.failure(OpenRouterHttpException(response.code, friendly))
                }

                val json = JSONObject(rawBody)
                if (json.has("error") && !json.isNull("error")) {
                    val errMsg = extractErrorMessage(rawBody)
                    return Result.failure(OpenRouterHttpException(response.code, "OpenRouter error: $errMsg"))
                }

                val text = extractAssistantText(json)
                if (text.isNullOrBlank()) {
                    Result.failure(IllegalStateException("OpenRouter returned an empty response."))
                } else {
                    Result.success(text.trim())
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Network error contacting OpenRouter."))
        }
    }

    internal fun extractAssistantText(json: JSONObject): String? {
        val choices = json.optJSONArray("choices") ?: return null
        if (choices.length() == 0) return null
        val firstChoice = choices.optJSONObject(0) ?: return null
        val message = firstChoice.optJSONObject("message")

        if (message != null) {
            val contentAny = message.opt("content")
            when (contentAny) {
                is String -> if (contentAny.isNotBlank()) return contentAny
                is JSONArray -> {
                    val sb = StringBuilder()
                    for (i in 0 until contentAny.length()) {
                        val part = contentAny.optJSONObject(i)
                        val partText = part?.optString("text").orEmpty()
                        if (partText.isNotBlank()) {
                            if (sb.isNotEmpty()) sb.append('\n')
                            sb.append(partText)
                        }
                    }
                    if (sb.isNotEmpty()) return sb.toString()
                }
            }
            val reasoning = message.optString("reasoning")
            if (reasoning.isNotBlank()) return reasoning
        }

        val fallbackText = firstChoice.optString("text")
        return fallbackText.takeIf { it.isNotBlank() }
    }

    internal fun extractErrorMessage(rawBody: String): String {
        if (rawBody.isBlank()) return "Empty error response"
        return try {
            val obj = JSONObject(rawBody)
            val errObj = obj.optJSONObject("error")
            if (errObj != null) {
                val msg = errObj.optString("message").takeIf { it.isNotBlank() }
                val rawMeta = errObj.optJSONObject("metadata")?.optString("raw")?.takeIf { it.isNotBlank() }
                listOfNotNull(msg, rawMeta).joinToString(" — ").ifBlank { rawBody.take(200) }
            } else {
                obj.optString("message").takeIf { it.isNotBlank() } ?: rawBody.take(200)
            }
        } catch (_: Exception) {
            rawBody.take(200)
        }
    }

    private fun encodeImageFileToBase64(filePath: String): String? {
        return try {
            val file = File(filePath)
            if (!file.exists()) return null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(filePath, options)
            var sampleSize = 1
            while (options.outWidth / sampleSize > 1024 || options.outHeight / sampleSize > 1024) {
                sampleSize *= 2
            }
            val bitmap = BitmapFactory.decodeFile(
                filePath,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            ) ?: return null
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 75, outputStream)
            Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }
}
