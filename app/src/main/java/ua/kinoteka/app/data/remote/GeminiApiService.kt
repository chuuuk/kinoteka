package ua.kinoteka.app.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.BuiltInTabs
import ua.kinoteka.app.data.model.GeminiExtractionResult
import ua.kinoteka.app.data.model.GeminiRecommendationItem
import ua.kinoteka.app.data.model.RecommendationSourceMode
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.LogSource
import java.io.ByteArrayOutputStream
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max

class GeminiApiService(
    private val context: Context,
    private val client: OkHttpClient
) {

    companion object {
        private const val PRIMARY_MODEL = "gemini-flash-lite-latest"
        private const val FALLBACK_MODEL = "gemini-3.8-flash"
        private const val BASE_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val HEADER_API_KEY = "X-goog-api-key"
        private const val MAX_IMAGE_DIM = 800
        private const val JPEG_QUALITY = 70
        private const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

        private fun endpointFor(model: String): String = "$BASE_ENDPOINT/$model:generateContent"
    }

    private data class EncodedImage(
        val base64: String,
        val jpegBytes: Int,
        val width: Int,
        val height: Int
    )

    private data class HttpCallResult(
        val model: String,
        val code: Int,
        val isSuccessful: Boolean,
        val body: String,
        val durationMs: Long
    )

    data class ScrapedUrlMetadata(
        val url: String,
        val title: String,
        val description: String,
        val blockedByLoginWall: Boolean
    ) {
        val combinedText: String
            get() = buildString {
                if (title.isNotBlank()) append("Title: ").append(title)
                if (description.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append("Description: ").append(description)
                }
            }
    }

    /**
     * Minimal text-only ping ("Reply with OK") for the Engineering Menu «Тест Gemini» diagnostic button.
     */
    suspend fun testConnection(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        val totalStartMs = SystemClock.elapsedRealtime()
        val startClock = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) {
                "Gemini API-ключ не задано. Додайте його в Налаштуваннях -> API-ключі."
            }

            AppLogger.info(LogSource.GEMINI, "Тест Gemini [$startClock]: відправка «Reply with OK» -> $PRIMARY_MODEL")

            val result = executeWithFallback(
                apiKey = cleanKey,
                payloadBuilder = { includeThinkingConfig ->
                    JSONObject().apply {
                        put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(JSONObject().put("text", "Reply with OK"))
                                )
                            )
                        )
                        val genConfig = JSONObject()
                            .put("temperature", 0.1)
                            .put("maxOutputTokens", 150)
                        if (includeThinkingConfig) {
                            genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                        }
                        put("generationConfig", genConfig)
                    }
                }
            )

            val responseText = extractCandidateText(result.body).ifBlank { "(порожня відповідь)" }
            AppLogger.info(
                LogSource.GEMINI,
                "Тест OK | model=${result.model} | HTTP ${result.code} | ${result.durationMs} мс | text=\"${responseText.take(200)}\""
            )
            "${result.model} • HTTP ${result.code} • ${result.durationMs} мс: $responseText"
        }.onFailure { err ->
            val totalMs = SystemClock.elapsedRealtime() - totalStartMs
            AppLogger.error(
                LogSource.GEMINI,
                "Тест FAILED [${err::class.java.simpleName}] за $totalMs мс: ${err.message}",
                err
            )
        }
    }

    suspend fun extractMovieFromImage(
        rawBytes: ByteArray?,
        imageUri: Uri?,
        apiKey: String,
        readFailureReason: String? = null
    ): Result<GeminiExtractionResult> = withContext(Dispatchers.IO) {
        val totalStartMs = SystemClock.elapsedRealtime()
        val startClock = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) {
                "Gemini API-ключ не задано. Додайте його в Налаштуваннях -> API-ключі."
            }

            val encoded = encodeImageBytesToBase64Jpeg(rawBytes, imageUri, readFailureReason)
            val jpegKb = String.format(Locale.US, "%.1f", encoded.jpegBytes / 1024.0)
            val b64Kb = String.format(Locale.US, "%.1f", encoded.base64.length / 1024.0)
            AppLogger.info(
                LogSource.GEMINI,
                "Старт [$startClock] ($PRIMARY_MODEL, HTTP/1.1, IPv4): ${encoded.width}x${encoded.height}, JPEG $jpegKb КБ, Base64 $b64Kb КБ"
            )

            val prompt = """
                Analyze this screenshot and identify the movie, TV series, or animated film shown or mentioned in it (check text overlays, captions, TikTok/Instagram descriptions, subtitles, posters, or scenes).
                Return ONLY a valid raw JSON object without markdown formatting or extra text:
                {"title": "Original or widely known title for search", "year": 2020, "type": "movie"}
                Rules:
                - "title": exact title string (prefer English/original title if recognizable, otherwise Ukrainian/displayed title).
                - "year": integer release year if known/visible, or null.
                - "type": "movie" or "tv" (or null if uncertain).
            """.trimIndent()

            val callResult = executeWithFallback(
                apiKey = cleanKey,
                payloadBuilder = { includeThinkingConfig ->
                    JSONObject().apply {
                        put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "parts",
                                    JSONArray()
                                        .put(JSONObject().put("text", prompt))
                                        .put(
                                            JSONObject().put(
                                                "inline_data",
                                                JSONObject()
                                                    .put("mime_type", "image/jpeg")
                                                    .put("data", encoded.base64)
                                            )
                                        )
                                )
                            )
                        )
                        val genConfig = JSONObject()
                            .put("temperature", 0.1)
                            .put("maxOutputTokens", 150)
                            .put("responseMimeType", "application/json")
                        if (includeThinkingConfig) {
                            genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                        }
                        put("generationConfig", genConfig)
                    }
                }
            )

            val text = extractCandidateText(callResult.body)
            val parsed = parseGeminiJsonObject(text)
            val totalMs = SystemClock.elapsedRealtime() - totalStartMs
            AppLogger.info(
                LogSource.GEMINI,
                "Розпізнано (${callResult.model}, HTTP ${callResult.code}, ${callResult.durationMs} мс, всього $totalMs мс): \"${parsed.title}\" (${parsed.year ?: "—"}, ${parsed.type ?: "auto"})"
            )
            parsed
        }.onFailure { err ->
            val totalMs = SystemClock.elapsedRealtime() - totalStartMs
            AppLogger.error(
                LogSource.GEMINI,
                "Помилка розпізнавання [${err::class.java.simpleName}] за $totalMs мс: ${err.message}",
                err
            )
        }
    }

    suspend fun extractMoviesFromText(
        sourceText: String,
        apiKey: String
    ): Result<List<GeminiExtractionResult>> = withContext(Dispatchers.IO) {
        val totalStartMs = SystemClock.elapsedRealtime()
        val startClock = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) {
                "Gemini API-ключ не задано. Додайте його в Налаштуваннях -> API-ключі."
            }
            val trimmed = sourceText.trim().take(6000)
            require(trimmed.isNotBlank()) { "Порожній текст для аналізу" }

            AppLogger.info(
                LogSource.GEMINI,
                "Старт витягу з тексту [$startClock] ($PRIMARY_MODEL, ${trimmed.length} симв.)"
            )

            val prompt = """
                Extract all movie, TV series, cartoon, or anime titles mentioned in the text below.
                Return ONLY a valid raw JSON array without markdown formatting or extra text:
                [{"title": "Original or widely known title for search", "year": 2020, "type": "movie"}]
                Rules:
                - "title": exact title string (prefer English/original title if recognizable, otherwise Ukrainian/displayed title).
                - "year": integer release year if explicitly mentioned or unambiguous, or null.
                - "type": "movie" or "tv" (or null if uncertain).
                - Preserve order of appearance and deduplicate repeated titles.
                - If no movie, TV series, cartoon, or anime titles are present, return [].

                Text:
                $trimmed
            """.trimIndent()

            val callResult = executeWithFallback(
                apiKey = cleanKey,
                payloadBuilder = { includeThinkingConfig ->
                    JSONObject().apply {
                        put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(JSONObject().put("text", prompt))
                                )
                            )
                        )
                        val genConfig = JSONObject()
                            .put("temperature", 0.1)
                            .put("maxOutputTokens", 1024)
                            .put("responseMimeType", "application/json")
                        if (includeThinkingConfig) {
                            genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                        }
                        put("generationConfig", genConfig)
                    }
                }
            )

            val text = extractCandidateText(callResult.body)
            val parsedList = parseGeminiJsonArray(text)
            val totalMs = SystemClock.elapsedRealtime() - totalStartMs
            AppLogger.info(
                LogSource.GEMINI,
                "Витяг з тексту (${callResult.model}, HTTP ${callResult.code}, ${callResult.durationMs} мс, всього $totalMs мс): знайдено ${parsedList.size} назв"
            )
            parsedList
        }.onFailure { err ->
            val totalMs = SystemClock.elapsedRealtime() - totalStartMs
            AppLogger.error(
                LogSource.GEMINI,
                "Помилка витягу з тексту [${err::class.java.simpleName}] за $totalMs мс: ${err.message}",
                err
            )
        }
    }

    /**
     * Fast HTTP GET (8s timeout, mobile UA) to scrape <title>, og:title, og:description from a shared URL.
     */
    suspend fun fetchUrlMetadata(url: String): ScrapedUrlMetadata = withContext(Dispatchers.IO) {
        val startMs = SystemClock.elapsedRealtime()
        try {
            val scrapeClient = client.newBuilder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .callTimeout(8, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", MOBILE_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "uk-UA,uk;q=0.9,en-US;q=0.8,en;q=0.7")
                .get()
                .build()

            scrapeClient.newCall(request).execute().use { response ->
                val elapsed = SystemClock.elapsedRealtime() - startMs
                if (!response.isSuccessful) {
                    AppLogger.warn(LogSource.GEMINI, "URL GET $url -> HTTP ${response.code} за $elapsed мс")
                    return@withContext ScrapedUrlMetadata(url, "", "", blockedByLoginWall = true)
                }

                val html = response.body?.source()?.let { source ->
                    source.request(131072L)
                    source.buffer.clone().readUtf8(minOf(source.buffer.size, 131072L))
                }.orEmpty()

                val ogTitle = extractMetaContent(html, "og:title")
                    .ifBlank { extractMetaContent(html, "twitter:title") }
                val htmlTitle = extractHtmlTitle(html)
                val title = ogTitle.ifBlank { htmlTitle }
                val description = extractMetaContent(html, "og:description")
                    .ifBlank { extractMetaContent(html, "twitter:description") }
                    .ifBlank { extractMetaContent(html, "description") }

                val blocked = isGenericLoginWall(title, description)
                AppLogger.info(
                    LogSource.GEMINI,
                    "URL метадані за $elapsed мс: title=\"${title.take(80)}\", desc=${description.length} симв., blocked=$blocked"
                )
                ScrapedUrlMetadata(
                    url = url,
                    title = title,
                    description = description,
                    blockedByLoginWall = blocked
                )
            }
        } catch (e: Exception) {
            val elapsed = SystemClock.elapsedRealtime() - startMs
            AppLogger.warn(
                LogSource.GEMINI,
                "Не вдалося завантажити URL [$url] (${e::class.java.simpleName}, $elapsed мс): ${e.message}"
            )
            ScrapedUrlMetadata(url, "", "", blockedByLoginWall = true)
        }
    }

    suspend fun translateOverviewToUkrainian(
        title: String,
        englishOverview: String,
        apiKey: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val totalStartMs = SystemClock.elapsedRealtime()
        val startClock = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) {
                "Gemini API-ключ не задано. Додайте його в Налаштуваннях -> API-ключі."
            }
            require(englishOverview.isNotBlank()) { "Оригінальний опис для перекладу відсутній" }

            AppLogger.info(LogSource.GEMINI, "Старт перекладу [$startClock] ($PRIMARY_MODEL) для «$title»")

            val prompt = """
                Translate the following movie/TV synopsis for "$title" into natural, literary Ukrainian.
                Return ONLY the translated Ukrainian synopsis text, with no quotes, explanations, or markdown.

                Synopsis:
                $englishOverview
            """.trimIndent()

            val callResult = executeWithFallback(
                apiKey = cleanKey,
                payloadBuilder = { includeThinkingConfig ->
                    JSONObject().apply {
                        put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(JSONObject().put("text", prompt))
                                )
                            )
                        )
                        val genConfig = JSONObject().put("temperature", 0.2)
                        if (includeThinkingConfig) {
                            genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                        }
                        put("generationConfig", genConfig)
                    }
                }
            )

            val translated = extractCandidateText(callResult.body)
            require(translated.isNotBlank()) { "Порожня відповідь перекладу від Gemini" }
            AppLogger.info(
                LogSource.GEMINI,
                "Опис перекладено українською (${callResult.model}, HTTP ${callResult.code}, ${callResult.durationMs} мс)"
            )
            translated
        }.onFailure { err ->
            val totalMs = SystemClock.elapsedRealtime() - totalStartMs
            AppLogger.error(
                LogSource.GEMINI,
                "Помилка перекладу [${err::class.java.simpleName}] за $totalMs мс: ${err.message}",
                err
            )
        }
    }

    /**
     * Mode 1 (Наповнити список): turns a natural-language Ukrainian/multilingual request
     * (explicit titles + requested recommendations) into structured JSON movie/series candidates.
     */
    suspend fun generateListSuggestions(
        userPrompt: String,
        targetListName: String?,
        apiKey: String
    ): Result<List<GeminiExtractionResult>> = withContext(Dispatchers.IO) {
        val totalStartMs = SystemClock.elapsedRealtime()
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) {
                "Gemini API-ключ не задано. Додайте його в Налаштуваннях -> API-ключі."
            }
            val trimmedPrompt = userPrompt.trim().take(2000)
            require(trimmedPrompt.isNotBlank()) { "Введіть запит для помічника Gemini" }

            val listContext = targetListName?.takeIf { it.isNotBlank() }?.let { "Target list name: \"$it\"." } ?: ""
            AppLogger.info(LogSource.GEMINI, "Помічник (Наповнити список): \"${trimmedPrompt.take(120)}\"")

            val prompt = """
                You are a cinema assistant helping a user populate their movie/TV library list.
                $listContext
                Fulfill the user's request below: include every movie, TV series, or cartoon they explicitly mentioned AND add any extra recommendations they asked for (matching the requested mood, genre, or theme).
                Return ONLY a valid raw JSON array without markdown formatting or extra text:
                [{"title": "Exact English or original title for TMDB search", "year": 1990, "type": "movie"}]
                Rules:
                - "title": exact widely recognized original/English title (so TMDB finds the exact match cleanly).
                - "year": exact integer release year of that specific movie or first air year of that series (do NOT guess wildly; use accurate years).
                - "type": "movie" or "tv".
                - Deduplicate items and keep total count reasonable (max 25 items).

                User request:
                $trimmedPrompt
            """.trimIndent()

            val callResult = executeWithFallback(
                apiKey = cleanKey,
                payloadBuilder = { includeThinkingConfig ->
                    JSONObject().apply {
                        put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(JSONObject().put("text", prompt))
                                )
                            )
                        )
                        val genConfig = JSONObject()
                            .put("temperature", 0.35)
                            .put("maxOutputTokens", 1200)
                            .put("responseMimeType", "application/json")
                        if (includeThinkingConfig) {
                            genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                        }
                        put("generationConfig", genConfig)
                    }
                }
            )

            val text = extractCandidateText(callResult.body)
            val parsed = parseGeminiJsonArray(text)
            val totalMs = SystemClock.elapsedRealtime() - totalStartMs
            AppLogger.info(
                LogSource.GEMINI,
                "Помічник (Наповнити список) за $totalMs мс (${callResult.model}): ${parsed.size} позицій"
            )
            parsed
        }.onFailure { err ->
            val totalMs = SystemClock.elapsedRealtime() - totalStartMs
            AppLogger.error(
                LogSource.GEMINI,
                "Помилка помічника (Наповнити список) за $totalMs мс: ${err.message}",
                err
            )
        }
    }

    /**
     * Mode 2 (Автосортування по вкладках): sends custom/shared tab names + compact library movie list
     * and returns a validated mapping of `filmId -> List<tabName>` (only NEW tab assignments).
     */
    suspend fun suggestAutoSortMapping(
        tabNames: List<String>,
        films: List<FilmEntity>,
        apiKey: String
    ): Result<Map<String, List<String>>> = withContext(Dispatchers.IO) {
        val totalStartMs = SystemClock.elapsedRealtime()
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) {
                "Gemini API-ключ не задано. Додайте його в Налаштуваннях -> API-ключі."
            }
            require(tabNames.isNotEmpty()) {
                "Спочатку створіть хоча б один власний або спільний список для сортування."
            }
            require(films.isNotEmpty()) {
                "У бібліотеці немає фільмів для сортування."
            }

            val cappedFilms = films.take(150)
            val filmsById = cappedFilms.associateBy { it.id }
            val tabsArr = JSONArray().apply { tabNames.forEach { put(it) } }
            val filmsArr = JSONArray().apply {
                cappedFilms.forEach { f ->
                    put(
                        JSONObject().apply {
                            put("id", f.id)
                            put("title", f.titleUk)
                            if (f.originalTitle.isNotBlank() && !f.originalTitle.equals(f.titleUk, ignoreCase = true)) {
                                put("orig", f.originalTitle)
                            }
                            if (f.year != null) put("year", f.year)
                            if (f.genres.isNotEmpty()) {
                                put("genres", JSONArray(f.genres.take(4)))
                            }
                        }
                    )
                }
            }

            AppLogger.info(
                LogSource.GEMINI,
                "Помічник (Автосортування): ${cappedFilms.size} фільмів -> ${tabNames.size} вкладок"
            )

            val prompt = """
                You are organizing a user's movie/TV library into their custom tabs.
                Available tabs: $tabsArr

                Movies in library:
                $filmsArr

                Task:
                Assign each movie that clearly fits one or more of the available tabs based on its title, theme, mood, year, and genres.
                Return ONLY a valid raw JSON object mapping movie "id" to an array of exact tab names from the Available tabs list:
                {"movie_123": ["Tab Name A"], "tv_456": ["Tab Name A", "Tab Name B"]}
                Rules:
                - Use ONLY exact movie "id" values from the list above.
                - Use ONLY exact tab names from Available tabs (do not invent new tab names).
                - Omit movies that do not clearly match any available tab.
                - If no movies match any tab, return {}.
            """.trimIndent()

            val callResult = executeWithFallback(
                apiKey = cleanKey,
                payloadBuilder = { includeThinkingConfig ->
                    JSONObject().apply {
                        put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(JSONObject().put("text", prompt))
                                )
                            )
                        )
                        val genConfig = JSONObject()
                            .put("temperature", 0.2)
                            .put("maxOutputTokens", 2048)
                            .put("responseMimeType", "application/json")
                        if (includeThinkingConfig) {
                            genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                        }
                        put("generationConfig", genConfig)
                    }
                }
            )

            val rawText = extractCandidateText(callResult.body)
            val cleaned = stripMarkdownCodeFence(rawText)
            val objStart = cleaned.indexOf('{')
            val objEnd = cleaned.lastIndexOf('}')
            val jsonObj = if (objStart >= 0 && objEnd > objStart) {
                JSONObject(cleaned.substring(objStart, objEnd + 1))
            } else {
                JSONObject("{}")
            }

            val canonicalTabs = tabNames.associateBy { it.trim().lowercase() }
            val result = linkedMapOf<String, List<String>>()
            val keysIter = jsonObj.keys()
            while (keysIter.hasNext()) {
                val movieId = keysIter.next()
                val film = filmsById[movieId] ?: continue
                val arr = jsonObj.optJSONArray(movieId) ?: continue
                val validNewTabs = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val candidateTab = arr.optString(i, "").trim()
                    val exactTab = canonicalTabs[candidateTab.lowercase()] ?: continue
                    if (!film.customLists.contains(exactTab) && !validNewTabs.contains(exactTab)) {
                        validNewTabs.add(exactTab)
                    }
                }
                if (validNewTabs.isNotEmpty()) {
                    result[movieId] = validNewTabs
                }
            }

            val totalMs = SystemClock.elapsedRealtime() - totalStartMs
            AppLogger.info(
                LogSource.GEMINI,
                "Помічник (Автосортування) за $totalMs мс (${callResult.model}): пропозицій для ${result.size} фільмів"
            )
            result
        }.onFailure { err ->
            val totalMs = SystemClock.elapsedRealtime() - totalStartMs
            AppLogger.error(
                LogSource.GEMINI,
                "Помилка помічника (Автосортування) за $totalMs мс: ${err.message}",
                err
            )
        }
    }

    /**
     * Mode 3 (Рекомендації): recommends 5–8 titles from the user's library (LIBRARY_ONLY)
     * or hybrid library + Google Search grounding (LIBRARY_AND_WEB) using a compact
     * pipe-delimited library index and live temporal context.
     */
    suspend fun generateRecommendations(
        userPrompt: String,
        films: List<FilmEntity>,
        sourceMode: RecommendationSourceMode,
        temporalContext: String,
        apiKey: String
    ): Result<List<GeminiRecommendationItem>> = withContext(Dispatchers.IO) {
        val totalStartMs = SystemClock.elapsedRealtime()
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) {
                "Gemini API-ключ не задано. Додайте його в Налаштуваннях -> API-ключі."
            }
            val trimmedPrompt = userPrompt.trim().take(1500)
            require(trimmedPrompt.isNotBlank()) { "Опишіть, що хочете подивитись" }

            if (sourceMode == RecommendationSourceMode.LIBRARY_ONLY) {
                require(films.isNotEmpty()) {
                    "Ваша бібліотека поки порожня. Додайте фільми або перемкніться на «Бібліотека + Інтернет»."
                }
            }

            // Narrow to TV series when the prompt specifically asks about TV episodes/specials to save tokens
            val lowerPrompt = trimmedPrompt.lowercase()
            val episodeKeywords = listOf("серії", "серія", "серій", "епізод", "спешл", "шоу", "серіал")
            val isEpisodeSpecific = episodeKeywords.any { lowerPrompt.contains(it) }
            val tvFilms = films.filter { it.mediaType.equals("tv", ignoreCase = true) }
            val sourcePool = if (isEpisodeSpecific && tvFilms.isNotEmpty()) tvFilms else films

            // Prioritize wishlisted («Бажане») and unwatched titles, capped to stay comfortably under ~4.5k input tokens
            val orderedFilms = sourcePool
                .sortedWith(
                    compareByDescending<FilmEntity> { it.isFavorite }
                        .thenBy { it.isWatched }
                        .thenByDescending { it.displayRating ?: 0.0 }
                )
                .take(380)

            val libraryIndex = buildString {
                appendLine("id|title (year)|mediaType|genres|rating|tabName|isFavorite")
                orderedFilms.forEach { f ->
                    val yearPart = f.year?.let { " ($it)" }.orEmpty()
                    val cleanTitle = f.titleUk.replace("|", " ").replace("\n", " ").trim()
                    val cleanGenres = f.genres.take(3).joinToString(",").replace("|", " ")
                    val ratingStr = f.displayRating?.let { String.format(Locale.US, "%.1f", it) } ?: "-"
                    val tabName = when {
                        f.customLists.isNotEmpty() -> f.customLists.take(2).joinToString(",")
                        !f.isWatched -> BuiltInTabs.labelFor(BuiltInTabs.WATCHLIST_ID)
                        f.isRewatch -> BuiltInTabs.labelFor(BuiltInTabs.REWATCH_ID)
                        else -> BuiltInTabs.labelFor(BuiltInTabs.WATCHED_ID)
                    }.replace("|", " ")
                    val favFlag = if (f.isFavorite) "1" else "0"
                    append(f.id).append('|')
                        .append(cleanTitle).append(yearPart).append('|')
                        .append(f.mediaType).append('|')
                        .append(cleanGenres).append('|')
                        .append(ratingStr).append('|')
                        .append(tabName).append('|')
                        .append(favFlag).append('\n')
                }
            }

            val useWebGrounding = sourceMode == RecommendationSourceMode.LIBRARY_AND_WEB
            AppLogger.info(
                LogSource.GEMINI,
                "Помічник (Рекомендації, mode=$sourceMode, items=${orderedFilms.size}, web=$useWebGrounding): \"${trimmedPrompt.take(100)}\""
            )

            val modeRules = if (useWebGrounding) {
                """
                MODE: LIBRARY + INTERNET (Google Search grounding enabled).
                - Analyze BOTH the user's library index AND search the web when helpful (for example: exact Christmas/Halloween/holiday or special episode numbers & titles for TV shows in the user's library, OR strong external movie/series recommendations not yet in the library).
                - When recommending a title that exists in the library index, set "libraryId" to its exact id from the index.
                - When recommending an external title NOT in the library index, set "libraryId" to null and provide an accurate "originalTitle" (English/original) and "year" so the app can find it on TMDB.
                - When specific episodes are relevant (e.g. holiday/themed episodes of a show), fill "episodes" with a concise Ukrainian list like "Сезон 2 Серія 11, Сезон 5 Серія 9"; otherwise set "episodes" to null.
                """.trimIndent()
            } else {
                """
                MODE: MY LIBRARY ONLY.
                - Recommend 5 to 8 titles STRICTLY from the user's library index below (never invent titles outside the index).
                - Every object MUST have "libraryId" set to the EXACT "id" column value from the index.
                - Prioritize unwatched tabs (like "Подивитись") and wishlisted items (isFavorite=1) unless the user asks about watched shows, rewatches, or specific episodes of their shows.
                - When recommending specific episodes of a show from the index, fill "episodes" concisely in Ukrainian; otherwise set "episodes" to null.
                """.trimIndent()
            }

            val systemInstructionText = """
                You are Кінотека's personal Ukrainian cinema & TV recommendation assistant.
                $temporalContext
                Use the current date, day of week, time of day, and season/holiday context naturally whenever the user's request is open-ended or seasonal.
                Always write "reason" (and "episodes" if present) in natural, concise Ukrainian (1-2 short sentences max for "reason", using "застосунок" if needed, zero Russianisms).
                $modeRules

                OUTPUT FORMAT (STRICT):
                Return ONLY a raw JSON array of 5 to 8 objects (no markdown fences, no commentary before or after):
                [
                  {
                    "libraryId": "movie_123",
                    "title": "Українська назва",
                    "originalTitle": "Original Title",
                    "year": 2022,
                    "mediaType": "movie",
                    "reason": "Коротке пояснення українською, чому саме це підійде зараз.",
                    "episodes": null
                  }
                ]
            """.trimIndent()

            val userMessageText = buildString {
                appendLine("Запит користувача: $trimmedPrompt")
                appendLine()
                appendLine("Бібліотека користувача (pipe-delimited):")
                append(libraryIndex)
            }

            fun buildRecommendationPayload(
                includeThinkingConfig: Boolean,
                includeSearchTool: Boolean
            ): JSONObject = JSONObject().apply {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemInstructionText))
                    )
                )
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", userMessageText))
                        )
                    )
                )
                if (includeSearchTool) {
                    put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
                }
                val genConfig = JSONObject()
                    .put("temperature", 0.45)
                    .put("maxOutputTokens", 1800)
                // Gemini REST API can reject responseMimeType=application/json combined with google_search tool
                if (!includeSearchTool) {
                    genConfig.put("responseMimeType", "application/json")
                }
                if (includeThinkingConfig) {
                    genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                }
                put("generationConfig", genConfig)
            }

            val callResult = try {
                executeWithFallback(
                    apiKey = cleanKey,
                    payloadBuilder = { includeThinking ->
                        buildRecommendationPayload(
                            includeThinkingConfig = includeThinking,
                            includeSearchTool = useWebGrounding
                        )
                    }
                )
            } catch (err: Exception) {
                if (useWebGrounding && err.message?.contains("400") == true) {
                    AppLogger.warn(
                        LogSource.GEMINI,
                        "google_search grounding відхилено (HTTP 400) — повторний запит у стандартному режимі"
                    )
                    executeWithFallback(
                        apiKey = cleanKey,
                        payloadBuilder = { includeThinking ->
                            buildRecommendationPayload(
                                includeThinkingConfig = includeThinking,
                                includeSearchTool = false
                            )
                        }
                    )
                } else {
                    throw err
                }
            }

            val rawText = extractCandidateText(callResult.body)
            val parsed = parseRecommendationArray(rawText, films, strictLibraryOnly = !useWebGrounding)
            val totalMs = SystemClock.elapsedRealtime() - totalStartMs
            AppLogger.info(
                LogSource.GEMINI,
                "Помічник (Рекомендації) за $totalMs мс (${callResult.model}): ${parsed.size} рекомендацій"
            )
            require(parsed.isNotEmpty()) {
                "Gemini не повернув жодної рекомендації за цим запитом. Спробуйте переформулювати."
            }
            parsed
        }.onFailure { err ->
            val totalMs = SystemClock.elapsedRealtime() - totalStartMs
            AppLogger.error(
                LogSource.GEMINI,
                "Помилка помічника (Рекомендації) за $totalMs мс: ${err.message}",
                err
            )
        }
    }

    private fun parseRecommendationArray(
        rawText: String,
        libraryFilms: List<FilmEntity>,
        strictLibraryOnly: Boolean
    ): List<GeminiRecommendationItem> {
        val cleaned = stripMarkdownCodeFence(rawText)
        val arrStart = cleaned.indexOf('[')
        val arrEnd = cleaned.lastIndexOf(']')

        val jsonArr: JSONArray? = when {
            arrStart >= 0 && arrEnd > arrStart ->
                runCatching { JSONArray(cleaned.substring(arrStart, arrEnd + 1)) }.getOrNull()
            else -> {
                val objStart = cleaned.indexOf('{')
                val objEnd = cleaned.lastIndexOf('}')
                if (objStart >= 0 && objEnd > objStart) {
                    runCatching {
                        val root = JSONObject(cleaned.substring(objStart, objEnd + 1))
                        root.optJSONArray("recommendations")
                            ?: root.optJSONArray("items")
                            ?: root.optJSONArray("results")
                    }.getOrNull()
                } else null
            }
        }
        if (jsonArr == null) return emptyList()

        val filmsById = libraryFilms.associateBy { it.id }
        val filmsByNormTitle = libraryFilms.associateBy { it.titleUk.trim().lowercase() }
        val filmsByNormOrig = libraryFilms
            .filter { it.originalTitle.isNotBlank() }
            .associateBy { it.originalTitle.trim().lowercase() }

        val out = mutableListOf<GeminiRecommendationItem>()
        val seenKeys = mutableSetOf<String>()

        for (i in 0 until jsonArr.length()) {
            val obj = jsonArr.optJSONObject(i) ?: continue
            val rawLibId = obj.optString("libraryId", "").trim()
                .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            val rawTitle = obj.optString("title", "").trim()
            val rawOrig = obj.optString("originalTitle", "").trim()
                .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            val rawYear = if (obj.has("year") && !obj.isNull("year")) {
                when (val y = obj.opt("year")) {
                    is Number -> y.toInt().takeIf { it in 1880..2100 }
                    is String -> y.trim().toIntOrNull()?.takeIf { it in 1880..2100 }
                    else -> null
                }
            } else null
            val rawMediaType = obj.optString("mediaType", "").trim().lowercase()
                .takeIf { it == "movie" || it == "tv" }
            val reason = obj.optString("reason", "").trim()
            val episodes = obj.optString("episodes", "").trim()
                .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }

            // Resolve library film match by exact libraryId or normalized title/originalTitle fallback
            val matchedFilm = rawLibId?.let { filmsById[it] }
                ?: rawTitle.takeIf { it.isNotBlank() }?.let { filmsByNormTitle[it.lowercase()] }
                ?: rawOrig?.let { filmsByNormOrig[it.lowercase()] }

            if (strictLibraryOnly && matchedFilm == null) continue

            val finalTitle = matchedFilm?.titleUk ?: rawTitle.ifBlank { rawOrig.orEmpty() }
            if (finalTitle.isBlank()) continue

            val item = GeminiRecommendationItem(
                libraryId = matchedFilm?.id,
                title = finalTitle,
                originalTitle = matchedFilm?.originalTitle?.takeIf { it.isNotBlank() } ?: rawOrig,
                year = matchedFilm?.year ?: rawYear,
                mediaType = matchedFilm?.mediaType ?: rawMediaType ?: "movie",
                reason = reason,
                episodes = episodes
            )
            if (seenKeys.add(item.stableKey)) {
                out.add(item)
            }
        }
        return out.take(8)
    }

    /**
     * Executes against primary [PRIMARY_MODEL] (without thinkingConfig).
     * Automatically falls back once to [FALLBACK_MODEL] (with thinkingConfig: { thinkingBudget: 0 })
     * on HTTP 404 / 429 / 503 or timeout.
     */
    private fun executeWithFallback(
        apiKey: String,
        payloadBuilder: (includeThinkingConfig: Boolean) -> JSONObject
    ): HttpCallResult {
        var primaryResult: HttpCallResult? = null
        var primaryTimeoutErr: Exception? = null

        val primaryStart = SystemClock.elapsedRealtime()
        try {
            primaryResult = executeSingleModelRequest(
                model = PRIMARY_MODEL,
                apiKey = apiKey,
                payload = payloadBuilder(false)
            )
        } catch (e: Exception) {
            val elapsed = SystemClock.elapsedRealtime() - primaryStart
            if (isTimeoutException(e)) {
                primaryTimeoutErr = e
                AppLogger.warn(
                    LogSource.GEMINI,
                    "model=$PRIMARY_MODEL | TIMEOUT [${e::class.java.simpleName}] за $elapsed мс — перехід на fallback $FALLBACK_MODEL"
                )
            } else {
                throw e
            }
        }

        if (primaryResult != null && primaryResult.isSuccessful) {
            return primaryResult
        }

        val shouldFallback = primaryTimeoutErr != null ||
            primaryResult?.code in setOf(404, 429, 503)

        if (!shouldFallback && primaryResult != null) {
            throw buildHttpError(primaryResult)
        }

        if (primaryResult != null) {
            AppLogger.warn(
                LogSource.GEMINI,
                "model=$PRIMARY_MODEL повернув HTTP ${primaryResult.code} (${primaryResult.durationMs} мс) — перехід на fallback $FALLBACK_MODEL"
            )
        }

        // Fallback attempt on gemini-3.8-flash with thinkingBudget = 0
        var fallbackResult = executeSingleModelRequest(
            model = FALLBACK_MODEL,
            apiKey = apiKey,
            payload = payloadBuilder(true)
        )
        if (fallbackResult.code == 400 && fallbackResult.body.contains("thinkingConfig", ignoreCase = true)) {
            AppLogger.warn(
                LogSource.GEMINI,
                "model=$FALLBACK_MODEL HTTP 400 відхилив thinkingConfig — повторний запит без thinkingConfig"
            )
            fallbackResult = executeSingleModelRequest(
                model = FALLBACK_MODEL,
                apiKey = apiKey,
                payload = payloadBuilder(false)
            )
        }

        if (!fallbackResult.isSuccessful) {
            throw buildHttpError(fallbackResult)
        }
        return fallbackResult
    }

    private fun executeSingleModelRequest(
        model: String,
        apiKey: String,
        payload: JSONObject
    ): HttpCallResult {
        val reqStart = SystemClock.elapsedRealtime()
        val request = Request.Builder()
            .url(endpointFor(model))
            .header("Content-Type", "application/json")
            .header(HEADER_API_KEY, apiKey)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        return client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            val durationMs = SystemClock.elapsedRealtime() - reqStart
            val snippet = body.replace(Regex("\\s+"), " ").trim().take(200)
            val logLine = "model=$model | HTTP ${response.code} | ${durationMs} мс | body=\"$snippet\""
            if (response.isSuccessful) {
                AppLogger.info(LogSource.GEMINI, logLine)
            } else {
                AppLogger.error(LogSource.GEMINI, logLine)
            }
            HttpCallResult(
                model = model,
                code = response.code,
                isSuccessful = response.isSuccessful,
                body = body,
                durationMs = durationMs
            )
        }
    }

    private fun isTimeoutException(e: Exception): Boolean {
        if (e is SocketTimeoutException || e is InterruptedIOException) return true
        val msg = e.message.orEmpty().lowercase()
        return msg.contains("timeout") || msg.contains("timed out") || msg.contains("canceled")
    }

    private fun buildHttpError(result: HttpCallResult): IllegalStateException {
        return IllegalStateException(
            when (result.code) {
                400, 403 -> "Невірний або обмежений Gemini API-ключ (${result.code})"
                404 -> "Модель Gemini не знайдено (${result.model}, HTTP 404)"
                429 -> "Перевищено ліміт запитів Gemini (HTTP 429)"
                503 -> "Сервіс Gemini тимчасово перевантажений (HTTP 503)"
                else -> "Помилка Gemini API (${result.model}, HTTP ${result.code})"
            }
        )
    }

    private fun extractCandidateText(body: String): String {
        val root = JSONObject(body)
        return root.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?.optJSONObject(0)
            ?.optString("text", "")
            ?.trim()
            .orEmpty()
    }

    private fun stripMarkdownCodeFence(rawText: String): String {
        var cleaned = rawText.trim()
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst(Regex("^```[a-zA-Z]*\\s*\\n?"), "")
            if (cleaned.endsWith("```")) cleaned = cleaned.dropLast(3)
            cleaned = cleaned.trim()
        }
        return cleaned
    }

    private fun parseExtractionObject(obj: JSONObject): GeminiExtractionResult? {
        val title = obj.optString("title", "").trim()
        if (title.isBlank()) return null

        val year = if (obj.has("year") && !obj.isNull("year")) {
            when (val y = obj.opt("year")) {
                is Number -> y.toInt().takeIf { it in 1880..2100 }
                is String -> y.trim().toIntOrNull()?.takeIf { it in 1880..2100 }
                else -> null
            }
        } else null

        val type = obj.optString("type", "").trim().lowercase().takeIf { it == "movie" || it == "tv" }
        return GeminiExtractionResult(title = title, year = year, type = type)
    }

    private fun parseGeminiJsonObject(rawText: String): GeminiExtractionResult {
        var cleaned = stripMarkdownCodeFence(rawText)
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start >= 0 && end > start) {
            cleaned = cleaned.substring(start, end + 1)
        }
        val obj = JSONObject(cleaned)
        return parseExtractionObject(obj)
            ?: throw IllegalStateException("Gemini не зміг визначити назву фільму на зображенні")
    }

    private fun parseGeminiJsonArray(rawText: String): List<GeminiExtractionResult> {
        val cleaned = stripMarkdownCodeFence(rawText)
        val arrStart = cleaned.indexOf('[')
        val arrEnd = cleaned.lastIndexOf(']')

        val items = mutableListOf<GeminiExtractionResult>()
        if (arrStart >= 0 && arrEnd > arrStart) {
            val arr = JSONArray(cleaned.substring(arrStart, arrEnd + 1))
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                parseExtractionObject(obj)?.let { items.add(it) }
            }
        } else {
            val objStart = cleaned.indexOf('{')
            val objEnd = cleaned.lastIndexOf('}')
            if (objStart >= 0 && objEnd > objStart) {
                val root = JSONObject(cleaned.substring(objStart, objEnd + 1))
                val nested = root.optJSONArray("movies") ?: root.optJSONArray("items")
                if (nested != null) {
                    for (i in 0 until nested.length()) {
                        val obj = nested.optJSONObject(i) ?: continue
                        parseExtractionObject(obj)?.let { items.add(it) }
                    }
                } else {
                    parseExtractionObject(root)?.let { items.add(it) }
                }
            }
        }

        val seen = mutableSetOf<String>()
        return items.filter { seen.add(it.title.lowercase()) }
    }

    /**
     * Decodes strictly from pre-read [rawBytes] (never re-opening transient share InputStreams),
     * with ImageDecoder fallback (API 28+) for HEIF/10-bit screenshots, scaled to <=800px JPEG 70%.
     */
    private fun encodeImageBytesToBase64Jpeg(
        rawBytes: ByteArray?,
        fallbackUri: Uri?,
        readFailureReason: String?
    ): EncodedImage {
        val scheme = fallbackUri?.scheme ?: "null"
        val byteCount = rawBytes?.size ?: 0
        var decodedBitmap: Bitmap? = null
        var decodeError: String? = null

        if (rawBytes != null && rawBytes.isNotEmpty()) {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)

            val rawMaxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            if (rawMaxSide > MAX_IMAGE_DIM) {
                while ((rawMaxSide / (sampleSize * 2)) >= MAX_IMAGE_DIM) {
                    sampleSize *= 2
                }
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            decodedBitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)

            if (decodedBitmap == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                decodedBitmap = runCatching {
                    val source = ImageDecoder.createSource(ByteBuffer.wrap(rawBytes))
                    ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                }.onFailure { e ->
                    decodeError = "ImageDecoder(ByteBuffer): ${e::class.java.simpleName}: ${e.message}"
                }.getOrNull()
            }
        }

        if (decodedBitmap == null && fallbackUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decodedBitmap = runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, fallbackUri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.onFailure { e ->
                decodeError = "ImageDecoder(Uri): ${e::class.java.simpleName}: ${e.message}"
            }.getOrNull()
        }

        if (decodedBitmap == null) {
            val diag = "Не вдалося декодувати зображення (scheme=$scheme, bytes=$byteCount, readErr=${readFailureReason ?: "none"}, decodeErr=${decodeError ?: "null"})"
            AppLogger.error(LogSource.GEMINI, diag)
            throw IllegalStateException("Не вдалося прочитати зображення")
        }

        val maxSide = max(decodedBitmap.width, decodedBitmap.height)
        val scaled = if (maxSide > MAX_IMAGE_DIM) {
            val ratio = MAX_IMAGE_DIM.toFloat() / maxSide.toFloat()
            Bitmap.createScaledBitmap(
                decodedBitmap,
                (decodedBitmap.width * ratio).toInt().coerceAtLeast(1),
                (decodedBitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            decodedBitmap
        }

        val finalW = scaled.width
        val finalH = scaled.height
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos)
        if (scaled !== decodedBitmap) scaled.recycle()
        decodedBitmap.recycle()

        val jpegBytes = baos.toByteArray()
        val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        return EncodedImage(
            base64 = base64,
            jpegBytes = jpegBytes.size,
            width = finalW,
            height = finalH
        )
    }

    private fun extractHtmlTitle(html: String): String {
        val regex = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val raw = regex.find(html)?.groupValues?.getOrNull(1).orEmpty()
        return cleanHtmlText(raw)
    }

    private fun extractMetaContent(html: String, metaKey: String): String {
        val escaped = Regex.escape(metaKey)
        val pattern1 = Regex(
            "<meta[^>]+(?:property|name)\\s*=\\s*[\"']$escaped[\"'][^>]+content\\s*=\\s*[\"']([^\"']*)[\"']",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val pattern2 = Regex(
            "<meta[^>]+content\\s*=\\s*[\"']([^\"']*)[\"'][^>]+(?:property|name)\\s*=\\s*[\"']$escaped[\"']",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val raw = pattern1.find(html)?.groupValues?.getOrNull(1)
            ?: pattern2.find(html)?.groupValues?.getOrNull(1)
            ?: ""
        return cleanHtmlText(raw)
    }

    private fun cleanHtmlText(raw: String): String {
        if (raw.isBlank()) return ""
        var text = raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
        text = Regex("&#(\\d+);").replace(text) { m ->
            val code = m.groupValues[1].toIntOrNull()
            if (code != null) code.toChar().toString() else m.value
        }
        text = Regex("&#x([0-9a-fA-F]+);").replace(text) { m ->
            val code = m.groupValues[1].toIntOrNull(16)
            if (code != null) code.toChar().toString() else m.value
        }
        return text.replace(Regex("\\s+"), " ").trim()
    }

    private fun isGenericLoginWall(title: String, description: String): Boolean {
        val t = title.trim().lowercase()
        val d = description.trim().lowercase()
        if (t.isBlank() && d.isBlank()) return true

        val genericTitles = setOf(
            "instagram",
            "login • instagram",
            "log in • instagram",
            "tiktok",
            "tiktok - make your day",
            "threads",
            "threads • log in",
            "x",
            "facebook",
            "log in",
            "login",
            "sign in",
            "вхід",
            "увійти",
            "just a moment...",
            "access denied",
            "attention required!",
            "403 forbidden",
            "page not found"
        )
        if (t in genericTitles && d.length < 40) return true

        val loginPhrases = listOf(
            "create an account or log in to instagram",
            "log in to see photos and videos",
            "join instagram",
            "log in to continue",
            "sign in to continue",
            "please log in",
            "enable javascript and cookies to continue"
        )
        if (loginPhrases.any { d.contains(it) || t.contains(it) }) return true

        return false
    }
}
