package ua.kinoteka.app.data.remote

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import ua.kinoteka.app.data.model.AiProviderSettings
import ua.kinoteka.app.data.model.AiProviderType
import ua.kinoteka.app.data.model.AiRoutingConfig
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.GeminiRateLimitBackoff
import ua.kinoteka.app.util.LogSource
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

data class AiCompletionResponse(
    val provider: AiProviderType,
    val model: String,
    val httpCode: Int,
    val text: String,
    val durationMs: Long
)

class AiProviderException(
    val provider: AiProviderType,
    val httpCode: Int?,
    val isAuthOrRequestError: Boolean,
    val isRetryableAcrossModels: Boolean,
    val localizedReasonUk: String,
    cause: Throwable? = null
) : IllegalStateException(localizedReasonUk, cause)

object AiErrorClassifier {

    fun extractServerMessage(body: String): String? = runCatching {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return@runCatching null
        val root = JSONObject(trimmed)
        val errObj = root.optJSONObject("error")
        val msg = errObj?.optString("message", "")?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: root.optString("message", "").trim().takeIf { it.isNotBlank() }
            ?: root.optString("detail", "").trim().takeIf { it.isNotBlank() }
        msg?.take(160)
    }.getOrNull()

    fun classifyHttp(
        provider: AiProviderType,
        model: String,
        code: Int,
        body: String
    ): AiProviderException {
        val serverMsg = extractServerMessage(body)
        val lowerBody = body.lowercase()
        val isKeyErrorIn400 = code == 400 && (
            lowerBody.contains("api_key_invalid") ||
                lowerBody.contains("api key") ||
                lowerBody.contains("invalid key") ||
                lowerBody.contains("unauthorized")
            )
        val isAuth = code == 401 || code == 403 || isKeyErrorIn400
        val isModelOrRequest = (code == 400 && !isKeyErrorIn400) || code == 404
        val isRateLimit = code == 429
        val isOverload = code == 502 || code == 503 || code == 504 || code == 529

        val reasonUk = when {
            isAuth -> "${provider.labelUk}: невірний API-ключ або недостатньо прав (HTTP $code)"
            code == 404 -> "${provider.labelUk}: модель «$model» не знайдена або недоступна для цього провайдера (HTTP 404)"
            code == 400 -> serverMsg?.let { "${provider.labelUk}: некоректний запит або модель «$model» (HTTP 400: $it)" }
                ?: "${provider.labelUk}: некоректний запит або модель «$model» (HTTP 400)"
            isRateLimit -> "${provider.labelUk}: ключ дійсний, але перевищено ліміт запитів або квоту (HTTP 429)"
            isOverload -> "${provider.labelUk}: сервер тимчасово перевантажений (HTTP $code)"
            else -> serverMsg?.let { "${provider.labelUk}: помилка сервера (HTTP $code: $it)" }
                ?: "${provider.labelUk}: помилка сервера (HTTP $code)"
        }

        // Short-circuit immediately on auth/key errors; allow model cascade on 404/429/502/503
        val retryAcrossModels = (code == 404 || isRateLimit || isOverload) && !isAuth
        return AiProviderException(
            provider = provider,
            httpCode = code,
            isAuthOrRequestError = isAuth || (code == 400),
            isRetryableAcrossModels = retryAcrossModels,
            localizedReasonUk = reasonUk
        )
    }

    fun classifyThrowable(provider: AiProviderType, e: Throwable): AiProviderException {
        if (e is AiProviderException) return e
        val msg = e.message.orEmpty().lowercase()
        return when {
            e is SocketTimeoutException || e is InterruptedIOException ||
                msg.contains("timeout") || msg.contains("timed out") -> {
                AiProviderException(
                    provider = provider,
                    httpCode = null,
                    isAuthOrRequestError = false,
                    isRetryableAcrossModels = true,
                    localizedReasonUk = "${provider.labelUk}: час очікування відповіді вичерпано (таймаут)",
                    cause = e
                )
            }
            e is UnknownHostException || e is ConnectException || e is IOException -> {
                AiProviderException(
                    provider = provider,
                    httpCode = null,
                    isAuthOrRequestError = false,
                    isRetryableAcrossModels = false,
                    localizedReasonUk = "${provider.labelUk}: помилка мережі або недоступний хост",
                    cause = e
                )
            }
            else -> {
                AiProviderException(
                    provider = provider,
                    httpCode = null,
                    isAuthOrRequestError = false,
                    isRetryableAcrossModels = false,
                    localizedReasonUk = "${provider.labelUk}: ${e.message?.take(140) ?: "некоректна відповідь сервера"}",
                    cause = e
                )
            }
        }
    }
}

/**
 * Multi-provider AI routing engine:
 * 1. Always exhausts the Gemini model cascade first (short-circuiting on identical key/request errors).
 * 2. Automatically falls back to configured backup providers (Groq, OpenRouter, Mistral, OpenAI,
 *    Anthropic, or Custom OpenAI-compatible endpoint).
 * 3. Logs full truncated server error bodies and returns clear localized Ukrainian reasons.
 */
class AiRouterService(
    private val client: OkHttpClient,
    private val rateLimitDelayMillis: (Int) -> Long = { GeminiRateLimitBackoff.delayMillis(it) }
) {
    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    suspend fun testProvider(settings: AiProviderSettings): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = settings.apiKey.trim()
            if (cleanKey.isBlank()) {
                throw AiProviderException(
                    provider = settings.type,
                    httpCode = null,
                    isAuthOrRequestError = true,
                    isRetryableAcrossModels = false,
                    localizedReasonUk = "${settings.type.labelUk}: API-ключ не задано"
                )
            }
            if (cleanKey.any { it.isWhitespace() || it.isISOControl() }) {
                throw AiProviderException(
                    provider = settings.type,
                    httpCode = null,
                    isAuthOrRequestError = true,
                    isRetryableAcrossModels = false,
                    localizedReasonUk = "${settings.type.labelUk}: API-ключ не може містити пробілів або переносів рядків"
                )
            }
            if (settings.type == AiProviderType.CUSTOM && settings.effectiveBaseUrl.isBlank()) {
                throw AiProviderException(
                    provider = settings.type,
                    httpCode = null,
                    isAuthOrRequestError = true,
                    isRetryableAcrossModels = false,
                    localizedReasonUk = "Вкажіть Base URL для власного провайдера"
                )
            }
            // Test the exact model slug entered in «Основна модель» directly without silently falling back
            val enteredModel = AiRoutingConfig.sanitizeModelSlug(settings.type, settings.model)
            if (enteredModel.isBlank()) {
                throw AiProviderException(
                    provider = settings.type,
                    httpCode = null,
                    isAuthOrRequestError = true,
                    isRetryableAcrossModels = false,
                    localizedReasonUk = "${settings.type.labelUk}: вкажіть назву моделі у полі «Основна модель»"
                )
            }
            val response = executeOnSingleProvider(
                settings = settings.copy(
                    apiKey = cleanKey,
                    model = enteredModel,
                    fallbackModels = emptyList()
                ),
                systemPrompt = null,
                userText = "Reply with OK",
                imageBase64Jpeg = null,
                expectJson = false,
                temperature = 0.2
            )
            "${response.model} • ${response.durationMs} мс (HTTP ${response.httpCode})"
        }
    }

    suspend fun complete(
        config: AiRoutingConfig,
        defaultGeminiKey: String,
        systemPrompt: String?,
        userText: String,
        imageBase64Jpeg: String? = null,
        expectJson: Boolean = true,
        temperature: Double = 0.5,
        responseValidator: ((String) -> String?)? = null
    ): AiCompletionResponse = withContext(Dispatchers.IO) {
        val requireVision = !imageBase64Jpeg.isNullOrBlank()
        val providers = config.orderedExecutionProviders(
            defaultGeminiKey = defaultGeminiKey,
            requireVision = requireVision
        )
        if (providers.isEmpty()) {
            throw AiProviderException(
                provider = AiProviderType.GEMINI,
                httpCode = null,
                isAuthOrRequestError = true,
                isRetryableAcrossModels = false,
                localizedReasonUk = if (requireVision) {
                    "Немає налаштованого ШІ-провайдера з підтримкою зображень. Адміністратор може додати ключ у Налаштуваннях → Джерела."
                } else {
                    "API-ключ ШІ не налаштовано. Адміністратор може додати його в Налаштування → Джерела."
                }
            )
        }

        val errors = mutableListOf<AiProviderException>()
        for ((index, providerSettings) in providers.withIndex()) {
            try {
                return@withContext executeOnSingleProvider(
                    settings = providerSettings,
                    systemPrompt = systemPrompt,
                    userText = userText,
                    imageBase64Jpeg = imageBase64Jpeg,
                    expectJson = expectJson,
                    temperature = temperature,
                    responseValidator = responseValidator
                )
            } catch (e: Throwable) {
                val classified = AiErrorClassifier.classifyThrowable(providerSettings.type, e)
                errors.add(classified)
                val next = providers.getOrNull(index + 1)
                if (next != null) {
                    AppLogger.warn(
                        LogSource.GEMINI,
                        "Provider ${providerSettings.type.id} failed (${classified.localizedReasonUk}); falling back to ${next.type.id}"
                    )
                }
            }
        }

        // Surface the primary / most informative error reason cleanly
        val primaryErr = errors.firstOrNull { !it.isAuthOrRequestError } ?: errors.first()
        if (errors.size > 1) {
            val combined = errors.joinToString(" -> ") { it.localizedReasonUk }
            AppLogger.error(LogSource.GEMINI, "All AI providers failed: $combined")
        }
        throw primaryErr
    }

    private suspend fun executeOnSingleProvider(
        settings: AiProviderSettings,
        systemPrompt: String?,
        userText: String,
        imageBase64Jpeg: String?,
        expectJson: Boolean,
        temperature: Double,
        responseValidator: ((String) -> String?)? = null
    ): AiCompletionResponse {
        val models = settings.orderedModels
        if (models.isEmpty()) {
            throw AiProviderException(
                provider = settings.type,
                httpCode = null,
                isAuthOrRequestError = true,
                isRetryableAcrossModels = false,
                localizedReasonUk = "${settings.type.labelUk}: не задано модель"
            )
        }

        var lastErr: AiProviderException? = null
        var previousErrorSignature: String? = null
        var rateLimitStreak = 0

        for ((idx, model) in models.withIndex()) {
            val hasNext = idx < models.lastIndex
            try {
                val res = dispatchHttp(
                    settings = settings,
                    model = model,
                    systemPrompt = systemPrompt,
                    userText = userText,
                    imageBase64Jpeg = imageBase64Jpeg,
                    expectJson = expectJson,
                    temperature = temperature
                )
                val validationError = responseValidator?.invoke(res.text)
                if (!validationError.isNullOrBlank()) {
                    AppLogger.warn(
                        LogSource.GEMINI,
                        "Invalid payload from ${settings.type.id}/$model (HTTP ${res.httpCode}): $validationError"
                    )
                    throw AiProviderException(
                        provider = settings.type,
                        httpCode = res.httpCode,
                        isAuthOrRequestError = false,
                        isRetryableAcrossModels = true,
                        localizedReasonUk = "Некоректна або порожня відповідь моделі ($validationError)"
                    )
                }
                return res
            } catch (e: Throwable) {
                val classified = AiErrorClassifier.classifyThrowable(settings.type, e)
                lastErr = classified

                if (classified.isAuthOrRequestError || !classified.isRetryableAcrossModels) {
                    AppLogger.warn(
                        LogSource.GEMINI,
                        "Short-circuit ${settings.type.id}/$model: ${classified.localizedReasonUk}"
                    )
                    throw classified
                }

                val sig = "${classified.httpCode}:${classified.localizedReasonUk}"
                if (classified.httpCode != 404 && previousErrorSignature == sig && idx >= 1) {
                    AppLogger.warn(
                        LogSource.GEMINI,
                        "Short-circuit ${settings.type.id}: повторна ідентична помилка ($sig)"
                    )
                    throw classified
                }
                previousErrorSignature = sig

                if (classified.httpCode == 429) {
                    rateLimitStreak++
                    if (rateLimitStreak > GeminiRateLimitBackoff.MAX_CONSECUTIVE_RATE_LIMITS) {
                        AppLogger.warn(
                            LogSource.GEMINI,
                            "Short-circuit ${settings.type.id}: перевищено послідовних лімітів запитів ($rateLimitStreak)"
                        )
                        throw classified
                    }
                    if (hasNext) {
                        val delayMs = rateLimitDelayMillis(rateLimitStreak)
                        AppLogger.warn(
                            LogSource.GEMINI,
                            "${settings.type.id}/$model -> ${classified.localizedReasonUk}; пауза ${delayMs} мс перед ${nextModelName(models, idx)}"
                        )
                        delay(delayMs)
                    }
                } else {
                    rateLimitStreak = 0
                    if (hasNext) {
                        AppLogger.warn(
                            LogSource.GEMINI,
                            "${settings.type.id}/$model -> ${classified.localizedReasonUk}; перехід на ${models[idx + 1]}"
                        )
                    }
                }
            }
        }

        throw lastErr ?: AiProviderException(
            provider = settings.type,
            httpCode = null,
            isAuthOrRequestError = false,
            isRetryableAcrossModels = false,
            localizedReasonUk = "${settings.type.labelUk}: сервіс тимчасово недоступний"
        )
    }

    private fun nextModelName(models: List<String>, idx: Int): String = models.getOrNull(idx + 1).orEmpty()

    private fun dispatchHttp(
        settings: AiProviderSettings,
        model: String,
        systemPrompt: String?,
        userText: String,
        imageBase64Jpeg: String?,
        expectJson: Boolean,
        temperature: Double
    ): AiCompletionResponse {
        val reqStart = SystemClock.elapsedRealtime()
        val request = when (settings.type) {
            AiProviderType.GEMINI -> buildGeminiRequest(settings, model, systemPrompt, userText, imageBase64Jpeg, expectJson, temperature)
            AiProviderType.ANTHROPIC -> buildAnthropicRequest(settings, model, systemPrompt, userText, imageBase64Jpeg, temperature)
            AiProviderType.GROQ,
            AiProviderType.OPENROUTER,
            AiProviderType.MISTRAL,
            AiProviderType.OPENAI,
            AiProviderType.CUSTOM -> buildOpenAiCompatibleRequest(settings, model, systemPrompt, userText, imageBase64Jpeg, expectJson, temperature)
        }

        return client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            val durationMs = SystemClock.elapsedRealtime() - reqStart
            val compactBody = rawBody.replace(Regex("\\s+"), " ").trim()

            if (!response.isSuccessful) {
                // Always log actual server error body (up to 400 chars) for diagnostics
                AppLogger.error(
                    LogSource.GEMINI,
                    "provider=${settings.type.id} model=$model | HTTP ${response.code} | ${durationMs} мс | serverBody=\"${compactBody.take(400)}\""
                )
                throw AiErrorClassifier.classifyHttp(settings.type, model, response.code, rawBody)
            }

            val parsedText = extractResponseText(settings.type, rawBody)
            if (parsedText.isBlank()) {
                AppLogger.error(
                    LogSource.GEMINI,
                    "provider=${settings.type.id} model=$model | HTTP ${response.code} | порожня або некоректна відповідь: \"${compactBody.take(300)}\""
                )
                throw AiProviderException(
                    provider = settings.type,
                    httpCode = response.code,
                    isAuthOrRequestError = false,
                    isRetryableAcrossModels = true,
                    localizedReasonUk = "${settings.type.labelUk}: некоректний формат відповіді сервера"
                )
            }

            AppLogger.info(
                LogSource.GEMINI,
                "provider=${settings.type.id} model=$model | HTTP ${response.code} | ${durationMs} мс | OK (${parsedText.length} симв.)"
            )
            AiCompletionResponse(
                provider = settings.type,
                model = model,
                httpCode = response.code,
                text = parsedText,
                durationMs = durationMs
            )
        }
    }

    private fun buildGeminiRequest(
        settings: AiProviderSettings,
        model: String,
        systemPrompt: String?,
        userText: String,
        imageBase64Jpeg: String?,
        expectJson: Boolean,
        temperature: Double
    ): Request {
        val base = settings.effectiveBaseUrl.trimEnd('/')
        val url = "$base/$model:generateContent"
        val parts = JSONArray().put(JSONObject().put("text", userText))
        if (!imageBase64Jpeg.isNullOrBlank()) {
            parts.put(
                JSONObject().put(
                    "inlineData",
                    JSONObject()
                        .put("mimeType", "image/jpeg")
                        .put("data", imageBase64Jpeg)
                )
            )
        }
        val payload = JSONObject().apply {
            if (!systemPrompt.isNullOrBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                )
            }
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", parts)
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    if (expectJson) put("responseMimeType", "application/json")
                    put("temperature", temperature)
                }
            )
        }
        return Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .header("X-goog-api-key", settings.apiKey.trim())
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
    }

    private fun buildOpenAiCompatibleRequest(
        settings: AiProviderSettings,
        model: String,
        systemPrompt: String?,
        userText: String,
        imageBase64Jpeg: String?,
        expectJson: Boolean,
        temperature: Double
    ): Request {
        val base = settings.effectiveBaseUrl.trimEnd('/')
        val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"

        val messages = JSONArray()
        if (!systemPrompt.isNullOrBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        if (!imageBase64Jpeg.isNullOrBlank()) {
            val contentParts = JSONArray()
                .put(JSONObject().put("type", "text").put("text", userText))
                .put(
                    JSONObject()
                        .put("type", "image_url")
                        .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$imageBase64Jpeg"))
                )
            messages.put(JSONObject().put("role", "user").put("content", contentParts))
        } else {
            messages.put(JSONObject().put("role", "user").put("content", userText))
        }

        val payload = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", temperature)
            if (expectJson && settings.type in setOf(AiProviderType.OPENAI, AiProviderType.GROQ, AiProviderType.MISTRAL)) {
                put("response_format", JSONObject().put("type", "json_object"))
            }
        }

        val builder = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer ${settings.apiKey.trim()}")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))

        if (settings.type == AiProviderType.OPENROUTER) {
            builder.header("HTTP-Referer", "https://github.com/chuuuk/kinoteka")
            builder.header("X-Title", "Kinoteka Android")
        }
        return builder.build()
    }

    private fun buildAnthropicRequest(
        settings: AiProviderSettings,
        model: String,
        systemPrompt: String?,
        userText: String,
        imageBase64Jpeg: String?,
        temperature: Double
    ): Request {
        val base = settings.effectiveBaseUrl.trimEnd('/')
        val url = if (base.endsWith("/messages")) base else "$base/messages"

        val content = JSONArray()
        if (!imageBase64Jpeg.isNullOrBlank()) {
            content.put(
                JSONObject()
                    .put("type", "image")
                    .put(
                        "source",
                        JSONObject()
                            .put("type", "base64")
                            .put("media_type", "image/jpeg")
                            .put("data", imageBase64Jpeg)
                    )
            )
        }
        content.put(JSONObject().put("type", "text").put("text", userText))

        val payload = JSONObject().apply {
            put("model", model)
            put("max_tokens", 2048)
            put("temperature", temperature)
            if (!systemPrompt.isNullOrBlank()) {
                put("system", systemPrompt)
            }
            put(
                "messages",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", content)
                )
            )
        }

        return Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .header("x-api-key", settings.apiKey.trim())
            .header("anthropic-version", "2023-06-01")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
    }

    private fun extractResponseText(provider: AiProviderType, body: String): String = runCatching {
        val root = JSONObject(body)
        when (provider) {
            AiProviderType.GEMINI -> {
                root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text", "")
                    ?.trim()
                    .orEmpty()
            }
            AiProviderType.ANTHROPIC -> {
                val arr = root.optJSONArray("content") ?: return@runCatching ""
                buildString {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        if (obj.optString("type") == "text") {
                            append(obj.optString("text", ""))
                        }
                    }
                }.trim()
            }
            AiProviderType.GROQ,
            AiProviderType.OPENROUTER,
            AiProviderType.MISTRAL,
            AiProviderType.OPENAI,
            AiProviderType.CUSTOM -> {
                val msg = root.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                val content = msg?.opt("content")
                when (content) {
                    is String -> content.trim()
                    is JSONArray -> buildString {
                        for (i in 0 until content.length()) {
                            append(content.optJSONObject(i)?.optString("text", "").orEmpty())
                        }
                    }.trim()
                    else -> ""
                }
            }
        }
    }.getOrDefault("")
}
