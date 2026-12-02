package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.BuildConfig
import com.example.data.config.AiConfig
import com.example.data.diagnostics.CrashDiagnostics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Resilient, cancellation-aware OpenRouter API client using OkHttp + org.json.
 * Enforces single primary model + max 1 fallback, strict 401/403 short-circuiting,
 * and limited exponential-backoff retries on transient 429/5xx/network errors.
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

    internal class OpenRouterHttpException(
        val statusCode: Int,
        val errorMessage: String,
        val retryAfterSeconds: Long? = null
    ) : Exception(errorMessage)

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

    internal fun isAuthFailure(statusCode: Int): Boolean = statusCode == 401 || statusCode == 403

    internal fun isTransientFailure(statusCode: Int?, error: Throwable?): Boolean {
        if (statusCode != null && statusCode in listOf(429, 500, 502, 503, 504)) return true
        return error is IOException
    }

    suspend fun generateRaw(
        prompt: String,
        systemInstruction: String? = null,
        temperature: Float = 0.4f,
        responseMimeType: String? = null,
        modelId: String = activeModelId,
        taskType: AiConfig.TaskType = AiConfig.TaskType.EXPLANATION,
        responseMode: AiConfig.ResponseMode = AiConfig.ResponseMode.BALANCED
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = getEffectiveApiKey()
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("OpenRouter API key is not configured.")
            )
        }

        val baseModel = modelId.trim().ifBlank { activeModelId }.ifBlank { AiConfig.DEFAULT_OPENROUTER_MODEL }
        val primaryModel = AiConfig.selectOpenRouterModel(baseModel, taskType, responseMode)
        val expectsObject = responseMimeType == "application/json" && !prompt.contains("JSON array", ignoreCase = true)

        val primaryResult = executeWithTransientBackoff(
            apiKey = apiKey,
            model = primaryModel,
            prompt = prompt,
            systemInstruction = systemInstruction,
            temperature = temperature,
            maxTokens = responseMode.maxTokensHint,
            useJsonObjectFormat = expectsObject
        )
        if (primaryResult.isSuccess) return@withContext primaryResult

        val primaryErr = primaryResult.exceptionOrNull()
        if (primaryErr is CancellationException) throw primaryErr

        val statusCode = (primaryErr as? OpenRouterHttpException)?.statusCode
        if (statusCode != null && isAuthFailure(statusCode)) {
            CrashDiagnostics.record("AI_ROUTER", "OpenRouter auth failure HTTP $statusCode", severity = "ERROR")
            return@withContext primaryResult
        }

        // Maximum of ONE sensible fallback model when primary fails (402 credits, 404 unavailable, 429, 5xx)
        val singleFallback = AiConfig.selectSingleOpenRouterFallback(primaryModel, taskType)
        if (singleFallback != null) {
            CrashDiagnostics.record(
                "AI_ROUTER",
                "Primary OpenRouter model '$primaryModel' failed (${primaryErr?.localizedMessage}); trying single fallback '$singleFallback'",
                severity = "WARN"
            )
            val fallbackResult = executeWithTransientBackoff(
                apiKey = apiKey,
                model = singleFallback,
                prompt = prompt,
                systemInstruction = systemInstruction,
                temperature = temperature,
                maxTokens = responseMode.maxTokensHint,
                useJsonObjectFormat = false
            )
            if (fallbackResult.isSuccess) return@withContext fallbackResult
            if (fallbackResult.exceptionOrNull() is CancellationException) {
                throw fallbackResult.exceptionOrNull() as CancellationException
            }
        }

        primaryResult
    }

    private suspend fun executeWithTransientBackoff(
        apiKey: String,
        model: String,
        prompt: String,
        systemInstruction: String?,
        temperature: Float,
        maxTokens: Int,
        useJsonObjectFormat: Boolean
    ): Result<String> {
        val backoffDelaysMs = listOf(350L, 900L)
        var lastResult = executeFormatCompatibleRequest(
            apiKey = apiKey,
            model = model,
            prompt = prompt,
            systemInstruction = systemInstruction,
            temperature = temperature,
            maxTokens = maxTokens,
            useJsonObjectFormat = useJsonObjectFormat
        )
        if (lastResult.isSuccess) return lastResult

        for (delayMs in backoffDelaysMs) {
            val err = lastResult.exceptionOrNull()
            if (err is CancellationException) throw err
            val httpErr = err as? OpenRouterHttpException
            val statusCode = httpErr?.statusCode
            if (statusCode != null && isAuthFailure(statusCode)) return lastResult
            if (!isTransientFailure(statusCode, err)) return lastResult

            val waitMs = ((httpErr?.retryAfterSeconds ?: 0L) * 1000L)
                .coerceIn(delayMs, 2500L)
            delay(waitMs)

            lastResult = executeFormatCompatibleRequest(
                apiKey = apiKey,
                model = model,
                prompt = prompt,
                systemInstruction = systemInstruction,
                temperature = temperature,
                maxTokens = maxTokens,
                useJsonObjectFormat = useJsonObjectFormat
            )
            if (lastResult.isSuccess) return lastResult
        }
        return lastResult
    }

    private suspend fun executeFormatCompatibleRequest(
        apiKey: String,
        model: String,
        prompt: String,
        systemInstruction: String?,
        temperature: Float,
        maxTokens: Int,
        useJsonObjectFormat: Boolean
    ): Result<String> {
        val attempt1 = sendTextCompletion(
            apiKey = apiKey,
            model = model,
            prompt = prompt,
            systemInstruction = systemInstruction,
            temperature = temperature,
            maxTokens = maxTokens,
            useJsonObjectFormat = useJsonObjectFormat,
            mergeSystemIntoUser = false
        )
        if (attempt1.isSuccess) return attempt1

        val err1 = attempt1.exceptionOrNull()
        if (err1 is CancellationException) throw err1
        val http1 = err1 as? OpenRouterHttpException ?: return attempt1
        if (http1.statusCode != 400) return attempt1

        if (useJsonObjectFormat) {
            val noJsonFormat = sendTextCompletion(
                apiKey = apiKey,
                model = model,
                prompt = prompt,
                systemInstruction = systemInstruction,
                temperature = temperature,
                maxTokens = maxTokens,
                useJsonObjectFormat = false,
                mergeSystemIntoUser = false
            )
            if (noJsonFormat.isSuccess) return noJsonFormat
        }

        if (!systemInstruction.isNullOrBlank()) {
            return sendTextCompletion(
                apiKey = apiKey,
                model = model,
                prompt = prompt,
                systemInstruction = systemInstruction,
                temperature = temperature,
                maxTokens = maxTokens,
                useJsonObjectFormat = false,
                mergeSystemIntoUser = true
            )
        }

        return attempt1
    }

    private suspend fun sendTextCompletion(
        apiKey: String,
        model: String,
        prompt: String,
        systemInstruction: String?,
        temperature: Float,
        maxTokens: Int,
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
            .put("max_tokens", maxTokens)

        if (useJsonObjectFormat) {
            payload.put("response_format", JSONObject().put("type", "json_object"))
        }

        return executeChatHttpCancellable(apiKey, payload)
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

        val primary = AiConfig.selectOpenRouterModel(
            configuredModel = modelId.trim().ifBlank { activeModelId },
            taskType = AiConfig.TaskType.OCR,
            responseMode = AiConfig.ResponseMode.BALANCED
        )
        val candidateModels = listOfNotNull(
            primary,
            AiConfig.selectSingleOpenRouterFallback(primary, AiConfig.TaskType.OCR)
        ).distinct()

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

            val result = executeChatHttpCancellable(apiKey, payload)
            if (result.isSuccess) {
                return@withContext result.getOrNull().orEmpty().ifBlank { "[No text detected on this page.]" }
            }
            val err = result.exceptionOrNull()
            if (err is CancellationException) throw err
            lastError = err?.localizedMessage ?: "Connection error"
            if (err is OpenRouterHttpException && isAuthFailure(err.statusCode)) {
                break
            }
        }

        CrashDiagnostics.record("AI_ROUTER", "OpenRouter OCR failed: $lastError", severity = "WARN")
        "[OCR failed: $lastError]"
    }

    suspend fun testConnection(modelId: String = activeModelId): Result<String> {
        val result = generateRaw(
            prompt = "Reply with exactly: OpenRouter connected",
            systemInstruction = "Keep response under 10 words.",
            temperature = 0.0f,
            modelId = modelId,
            taskType = AiConfig.TaskType.EXPLANATION,
            responseMode = AiConfig.ResponseMode.FAST
        )
        return result.map { text ->
            "OpenRouter connected (${modelId.ifBlank { activeModelId }}): ${text.take(60)}"
        }
    }

    private suspend fun executeChatHttpCancellable(
        apiKey: String,
        payload: JSONObject
    ): Result<String> = suspendCancellableCoroutine { continuation ->
        val request = Request.Builder()
            .url(CHAT_COMPLETIONS_URL)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("HTTP-Referer", "https://theophilux.study.app")
            .addHeader("X-Title", "Theophilux Study")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val call = okHttpClient.newCall(request)
        continuation.invokeOnCancellation {
            call.cancel()
        }

        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!continuation.isActive) return
                if (call.isCanceled()) {
                    continuation.cancel()
                } else {
                    continuation.resume(Result.failure(e))
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    if (!continuation.isActive) return
                    val parsedResult = try {
                        val rawBody = res.body?.string().orEmpty()
                        if (!res.isSuccessful) {
                            val retryAfter = res.header("Retry-After")?.toLongOrNull()
                            val parsedMsg = extractErrorMessage(rawBody)
                            val friendly = when (res.code) {
                                401 -> "Invalid or expired OpenRouter API key (401). Update OPENROUTER_API_KEY in Secrets or Profile > API & Cloud. $parsedMsg"
                                403 -> "OpenRouter access forbidden (403). Check key permissions. $parsedMsg"
                                402 -> "OpenRouter credits insufficient for '${payload.optString("model")}' (402). Select a ':free' model or add credits. $parsedMsg"
                                429 -> "Rate limit reached (429). Wait a few seconds and retry or switch to Fast mode. $parsedMsg"
                                else -> "OpenRouter HTTP ${res.code}: $parsedMsg"
                            }.trim()
                            Result.failure(OpenRouterHttpException(res.code, friendly, retryAfter))
                        } else {
                            val json = JSONObject(rawBody)
                            if (json.has("error") && !json.isNull("error")) {
                                val errMsg = extractErrorMessage(rawBody)
                                Result.failure(OpenRouterHttpException(res.code, "OpenRouter error: $errMsg"))
                            } else {
                                val text = extractAssistantText(json)
                                if (text.isNullOrBlank()) {
                                    Result.failure(IllegalStateException("OpenRouter returned an empty response."))
                                } else {
                                    Result.success(text.trim())
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Result.failure(IllegalStateException(e.localizedMessage ?: "Failed parsing OpenRouter response."))
                    }
                    if (continuation.isActive) {
                        continuation.resume(parsedResult)
                    }
                }
            }
        })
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
            try {
                val outputStream = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 75, outputStream)
                Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
            } finally {
                bitmap.recycle()
            }
        } catch (_: Exception) {
            null
        }
    }
}
