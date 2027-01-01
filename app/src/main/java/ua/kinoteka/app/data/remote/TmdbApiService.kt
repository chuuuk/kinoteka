package ua.kinoteka.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import ua.kinoteka.app.data.model.MediaCategory
import ua.kinoteka.app.data.model.SearchQueryParser
import ua.kinoteka.app.data.model.SortDirection
import ua.kinoteka.app.data.model.SortField
import ua.kinoteka.app.data.model.TmdbCollectionDetails
import ua.kinoteka.app.data.model.TmdbCollectionSearchResult
import ua.kinoteka.app.data.model.TmdbDetailedItem
import ua.kinoteka.app.data.model.TmdbDiscoverQuery
import ua.kinoteka.app.data.model.TmdbEpisodeInfo
import ua.kinoteka.app.data.model.TmdbSearchResult
import ua.kinoteka.app.data.model.TitleInfoCompany
import ua.kinoteka.app.data.model.TitleInfoConstants
import ua.kinoteka.app.data.model.TitleInfoDetails
import ua.kinoteka.app.data.model.TitleInfoPerson
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.Formatters
import ua.kinoteka.app.util.ImdbKeyNormalizer
import ua.kinoteka.app.util.LogSource
import ua.kinoteka.app.util.TitleLocalizationHelper
import java.util.Locale
import kotlin.math.ln

class TmdbApiService(private val client: OkHttpClient) {

    companion object {
        private const val BASE_URL = "https://api.themoviedb.org/3"
        private const val IMAGE_BASE = "https://image.tmdb.org/t/p/w500"
    }

    private class TmdbHttpException(val statusCode: Int, message: String) : IllegalStateException(message)

    private fun executeGet(
        path: String,
        params: Map<String, String>,
        apiKey: String,
        suppress404ErrorLog: Boolean = false
    ): JSONObject {
        require(apiKey.isNotBlank()) {
            "TMDB API-ключ не задано. Вкажіть його у Налаштуваннях -> API-ключі."
        }
        val isBearer = apiKey.length > 60 && apiKey.contains(".")
        val urlBuilder = "$BASE_URL$path".toHttpUrl().newBuilder()
        if (!isBearer) {
            urlBuilder.addQueryParameter("api_key", apiKey)
        }
        params.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }

        val reqBuilder = Request.Builder()
            .url(urlBuilder.build())
            .header("Accept", "application/json")
        if (isBearer) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }

        val request = reqBuilder.build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                if (!(suppress404ErrorLog && response.code == 404)) {
                    AppLogger.error(LogSource.TMDB, "HTTP ${response.code} на $path")
                }
                throw TmdbHttpException(
                    statusCode = response.code,
                    message = when (response.code) {
                        401 -> "Невірний TMDB API-ключ (401)"
                        429 -> "Перевищено ліміт запитів TMDB (429)"
                        else -> "Помилка TMDB (HTTP ${response.code})"
                    }
                )
            }
            return JSONObject(body)
        }
    }

    /**
     * Bilingual (`uk-UA` + `en-US`) parallel search with inline year parsing (e.g. "it 1990", "воно 1990").
     * Deduplicates by `(mediaType, id)` preferring Ukrainian display fields while preserving English/original
     * titles for ranking so queries like "the empress" rank Імператриця / Die Kaiserin (2022) #1.
     */
    suspend fun searchMulti(
        query: String,
        apiKey: String,
        yearHint: Int? = null
    ): List<TmdbSearchResult> =
        withContext(Dispatchers.IO) {
            val parsed = SearchQueryParser.parse(query)
            val cleanQuery = parsed.cleanQuery
            if (cleanQuery.isEmpty()) return@withContext emptyList()
            val effectiveYear = parsed.extractedYear ?: yearHint

            AppLogger.info(
                LogSource.TMDB,
                "Двомовний пошук multi: \"$cleanQuery\" (рік=${effectiveYear ?: "будь-який"})"
            )

            val merged = linkedMapOf<String, TmdbSearchResult>()

            fun mergeInto(
                items: List<TmdbSearchResult>,
                isEnglishPass: Boolean
            ) {
                items.forEach { item ->
                    val key = item.compositeId
                    val existing = merged[key]
                    if (existing == null) {
                        merged[key] = if (isEnglishPass) {
                            item.copy(englishTitle = item.title)
                        } else {
                            item
                        }
                    } else if (isEnglishPass) {
                        val fixedTitle = if (TitleLocalizationHelper.isValidDisplayTitle(existing.title)) {
                            existing.title
                        } else {
                            TitleLocalizationHelper.pickValidDisplayTitle(
                                ukTitle = existing.title,
                                enTitle = item.title,
                                originalTitle = existing.originalTitle.ifBlank { item.originalTitle }
                            )
                        }
                        merged[key] = existing.copy(
                            title = fixedTitle,
                            englishTitle = existing.englishTitle.ifBlank { item.title },
                            originalTitle = existing.originalTitle.ifBlank { item.originalTitle },
                            posterPath = existing.posterPath ?: item.posterPath,
                            year = existing.year ?: item.year,
                            voteAverage = existing.voteAverage ?: item.voteAverage,
                            genreIds = existing.genreIds.ifEmpty { item.genreIds },
                            popularity = maxOf(existing.popularity, item.popularity),
                            voteCount = maxOf(existing.voteCount, item.voteCount),
                            originCountries = (existing.originCountries + item.originCountries).distinct()
                        )
                    } else {
                        // Prefer Ukrainian localized display fields ONLY when valid Ukrainian/Latin (no CJK / Russian chars)
                        val preferUkTitle = TitleLocalizationHelper.pickValidDisplayTitle(
                            ukTitle = item.title,
                            enTitle = existing.englishTitle.ifBlank { existing.title },
                            originalTitle = item.originalTitle.ifBlank { existing.originalTitle }
                        )
                        val preferUkOverview = if (Formatters.hasUkrainianOverview(item.overview)) {
                            item.overview
                        } else {
                            existing.overview.ifBlank { item.overview }
                        }
                        merged[key] = existing.copy(
                            title = preferUkTitle,
                            originalTitle = item.originalTitle.ifBlank { existing.originalTitle },
                            overview = preferUkOverview,
                            posterPath = item.posterPath ?: existing.posterPath,
                            year = item.year ?: existing.year,
                            voteAverage = item.voteAverage ?: existing.voteAverage,
                            genreIds = item.genreIds.ifEmpty { existing.genreIds },
                            popularity = maxOf(existing.popularity, item.popularity),
                            voteCount = maxOf(existing.voteCount, item.voteCount),
                            originCountries = (existing.originCountries + item.originCountries).distinct()
                        )
                    }
                }
            }

            coroutineScope {
                val ukMultiDef = async {
                    runCatching {
                        val json = executeGet(
                            path = "/search/multi",
                            params = mapOf(
                                "query" to cleanQuery,
                                "language" to "uk-UA",
                                "include_adult" to "false"
                            ),
                            apiKey = apiKey
                        )
                        parseSearchResults(json.optJSONArray("results"), forcedMediaType = null)
                    }
                }
                val enMultiDef = async {
                    runCatching {
                        val json = executeGet(
                            path = "/search/multi",
                            params = mapOf(
                                "query" to cleanQuery,
                                "language" to "en-US",
                                "include_adult" to "false"
                            ),
                            apiKey = apiKey
                        )
                        parseSearchResults(json.optJSONArray("results"), forcedMediaType = null)
                    }
                }

                // When a year is present (inline or filter), also run year-targeted movie & TV queries so classics like "it 1990" are never buried
                val ukYearMovieDef = effectiveYear?.let { y ->
                    async {
                        runCatching {
                            val json = executeGet(
                                path = "/search/movie",
                                params = mapOf(
                                    "query" to cleanQuery,
                                    "language" to "uk-UA",
                                    "year" to y.toString(),
                                    "include_adult" to "false"
                                ),
                                apiKey = apiKey
                            )
                            parseSearchResults(json.optJSONArray("results"), forcedMediaType = "movie")
                        }.getOrDefault(emptyList())
                    }
                }
                val enYearMovieDef = effectiveYear?.let { y ->
                    async {
                        runCatching {
                            val json = executeGet(
                                path = "/search/movie",
                                params = mapOf(
                                    "query" to cleanQuery,
                                    "language" to "en-US",
                                    "year" to y.toString(),
                                    "include_adult" to "false"
                                ),
                                apiKey = apiKey
                            )
                            parseSearchResults(json.optJSONArray("results"), forcedMediaType = "movie")
                        }.getOrDefault(emptyList())
                    }
                }
                val ukYearTvDef = effectiveYear?.let { y ->
                    async {
                        runCatching {
                            val json = executeGet(
                                path = "/search/tv",
                                params = mapOf(
                                    "query" to cleanQuery,
                                    "language" to "uk-UA",
                                    "first_air_date_year" to y.toString(),
                                    "include_adult" to "false"
                                ),
                                apiKey = apiKey
                            )
                            parseSearchResults(json.optJSONArray("results"), forcedMediaType = "tv")
                        }.getOrDefault(emptyList())
                    }
                }
                val enYearTvDef = effectiveYear?.let { y ->
                    async {
                        runCatching {
                            val json = executeGet(
                                path = "/search/tv",
                                params = mapOf(
                                    "query" to cleanQuery,
                                    "language" to "en-US",
                                    "first_air_date_year" to y.toString(),
                                    "include_adult" to "false"
                                ),
                                apiKey = apiKey
                            )
                            parseSearchResults(json.optJSONArray("results"), forcedMediaType = "tv")
                        }.getOrDefault(emptyList())
                    }
                }

                val personDirectorDef = async {
                    runCatching {
                        searchPersonDirector(cleanQuery, apiKey)
                    }.getOrDefault(emptyList())
                }

                val ukMultiRes = ukMultiDef.await()
                val enMultiRes = enMultiDef.await()
                if (ukMultiRes.isFailure && enMultiRes.isFailure) {
                    throw ukMultiRes.exceptionOrNull()
                        ?: enMultiRes.exceptionOrNull()
                        ?: IllegalStateException("Помилка пошуку TMDB")
                }

                // Merge uk-UA first so Ukrainian titles/overviews take precedence
                ukYearMovieDef?.await()?.let { mergeInto(it, isEnglishPass = false) }
                ukYearTvDef?.await()?.let { mergeInto(it, isEnglishPass = false) }
                mergeInto(ukMultiRes.getOrDefault(emptyList()), isEnglishPass = false)

                enYearMovieDef?.await()?.let { mergeInto(it, isEnglishPass = true) }
                enYearTvDef?.await()?.let { mergeInto(it, isEnglishPass = true) }
                mergeInto(enMultiRes.getOrDefault(emptyList()), isEnglishPass = true)

                // Merge TMDB person director credits search results
                val personDirectorRes = personDirectorDef.await()
                mergeInto(personDirectorRes, isEnglishPass = false)
            }

            // Rank results: exact year boost + exact/prefix title match across uk/en/original + popularity/voteCount
            val normQuery = SearchQueryParser.normalize(cleanQuery)
            val ranked = merged.values.sortedByDescending { item ->
                scoreSearchCandidate(item, normQuery, effectiveYear)
            }
            AppLogger.info(LogSource.TMDB, "Двомовний пошук знайшов ${ranked.size} результатів для \"$cleanQuery\"")
            ranked
        }

    private fun scoreSearchCandidate(
        item: TmdbSearchResult,
        normQuery: String,
        targetYear: Int?
    ): Double {
        var score = 0.0
        if (targetYear != null && item.year == targetYear) {
            score += 10_000.0
        }
        val candidates = listOf(item.title, item.englishTitle, item.originalTitle)
            .map { SearchQueryParser.normalize(it) }
            .filter { it.isNotBlank() }

        val titleScore = when {
            candidates.any { it == normQuery } -> 2_500.0
            candidates.any { it.startsWith("$normQuery ") || it.startsWith(normQuery) } -> 1_100.0
            candidates.any { it.contains(" $normQuery ") || it.endsWith(" $normQuery") } -> 650.0
            candidates.any { it.contains(normQuery) } -> 350.0
            else -> 0.0
        }
        score += titleScore

        // Popularity + vote count boost (breaks ties so mainstream titles like "The Empress" (2022) rank #1)
        val popBoost = ln(1.0 + item.popularity.coerceAtLeast(0.0)) * 85.0
        val votesBoost = ln(1.0 + item.voteCount.coerceAtLeast(0).toDouble()) * 45.0
        score += popBoost + votesBoost

        if (item.posterPath != null) score += 25.0

        // Base boost for items with non-zero popularity/vote count so director credits rank prominently when title matching is 0
        if (titleScore == 0.0 && (item.popularity > 5.0 || item.voteCount > 50)) {
            score += 800.0
        }
        return score
    }

    /**
     * Searches TMDB person database (`/search/person`), then fetches `/person/{id}/combined_credits`
     * filtering for crew items where `job == "Director"`, `department == "Directing"`, or TV `created_by` / `Creator`.
     */
    suspend fun searchPersonDirector(
        query: String,
        apiKey: String
    ): List<TmdbSearchResult> = withContext(Dispatchers.IO) {
        val parsed = SearchQueryParser.parse(query)
        val cleanQuery = parsed.cleanQuery
        if (cleanQuery.isBlank() || apiKey.isBlank()) return@withContext emptyList()

        runCatching {
            var personJson = executeGet(
                path = "/search/person",
                params = mapOf(
                    "query" to cleanQuery,
                    "language" to "uk-UA",
                    "include_adult" to "false"
                ),
                apiKey = apiKey
            )
            var personArr = personJson.optJSONArray("results")
            if (personArr == null || personArr.length() == 0) {
                personJson = executeGet(
                    path = "/search/person",
                    params = mapOf(
                        "query" to cleanQuery,
                        "language" to "en-US",
                        "include_adult" to "false"
                    ),
                    apiKey = apiKey
                )
                personArr = personJson.optJSONArray("results")
            }
            if (personArr == null || personArr.length() == 0) return@runCatching emptyList()

            val normQ = SearchQueryParser.normalize(cleanQuery)
            val phoneticQ = SearchQueryParser.toPhoneticLatin(cleanQuery)
            val targetPersonIds = mutableListOf<Int>()

            for (i in 0 until minOf(personArr.length(), 4)) {
                val pObj = personArr.optJSONObject(i) ?: continue
                val pId = pObj.optInt("id", -1)
                if (pId <= 0) continue

                val pName = pObj.optString("name", "").trim()
                val pDept = pObj.optString("known_for_department", "").trim()
                val normPName = SearchQueryParser.normalize(pName)
                val phoneticPName = SearchQueryParser.toPhoneticLatin(pName)

                val isNameMatch = normPName.contains(normQ) ||
                    (phoneticQ.isNotBlank() && (phoneticPName.contains(phoneticQ) || phoneticQ.contains(phoneticPName)))
                val isDirectorDept = pDept.equals("Directing", ignoreCase = true) || pDept.equals("Writing", ignoreCase = true)

                if (isNameMatch || isDirectorDept || i == 0) {
                    targetPersonIds.add(pId)
                }
            }

            if (targetPersonIds.isEmpty()) return@runCatching emptyList()

            val resultsMap = linkedMapOf<String, TmdbSearchResult>()

            for (pId in targetPersonIds.take(2)) {
                val ukCreditsJson = runCatching {
                    executeGet(
                        path = "/person/$pId/combined_credits",
                        params = mapOf("language" to "uk-UA"),
                        apiKey = apiKey
                    )
                }.getOrNull()

                val enCreditsJson = runCatching {
                    executeGet(
                        path = "/person/$pId/combined_credits",
                        params = mapOf("language" to "en-US"),
                        apiKey = apiKey
                    )
                }.getOrNull()

                fun processCrewArray(crewArr: JSONArray?, isEn: Boolean) {
                    if (crewArr == null) return
                    for (k in 0 until crewArr.length()) {
                        val itemObj = crewArr.optJSONObject(k) ?: continue
                        val mediaType = itemObj.optString("media_type", "")
                        if (mediaType != "movie" && mediaType != "tv") continue

                        val job = itemObj.optString("job", "").trim()
                        val dept = itemObj.optString("department", "").trim()
                        val isDirector = job.equals("Director", ignoreCase = true) ||
                            (mediaType == "movie" && dept.equals("Directing", ignoreCase = true)) ||
                            (mediaType == "tv" && (job.equals("Creator", ignoreCase = true) || job.equals("Created by", ignoreCase = true)))

                        if (!isDirector) continue

                        val parsedList = parseSearchResults(JSONArray().put(itemObj), forcedMediaType = mediaType)
                        val item = parsedList.firstOrNull() ?: continue
                        val key = item.compositeId
                        val existing = resultsMap[key]

                        if (existing == null) {
                            resultsMap[key] = if (isEn) item.copy(englishTitle = item.title) else item
                        } else if (isEn) {
                            resultsMap[key] = existing.copy(
                                englishTitle = item.title,
                                originalTitle = existing.originalTitle.ifBlank { item.originalTitle },
                                overview = existing.overview.ifBlank { item.overview },
                                posterPath = existing.posterPath ?: item.posterPath,
                                year = existing.year ?: item.year,
                                voteAverage = existing.voteAverage ?: item.voteAverage,
                                popularity = maxOf(existing.popularity, item.popularity),
                                voteCount = maxOf(existing.voteCount, item.voteCount)
                            )
                        } else {
                            resultsMap[key] = existing.copy(
                                title = item.title.ifBlank { existing.title },
                                overview = item.overview.ifBlank { existing.overview },
                                posterPath = item.posterPath ?: existing.posterPath
                            )
                        }
                    }
                }

                processCrewArray(ukCreditsJson?.optJSONArray("crew"), isEn = false)
                processCrewArray(enCreditsJson?.optJSONArray("crew"), isEn = true)
            }

            resultsMap.values.toList()
        }.getOrDefault(emptyList())
    }

    suspend fun searchTyped(
        query: String,
        mediaType: String,
        year: Int?,
        apiKey: String
    ): List<TmdbSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val normalizedType = if (mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"
        val endpoint = "/search/$normalizedType"

        fun buildParams(lang: String, withYear: Boolean): Map<String, String> {
            val map = mutableMapOf(
                "query" to trimmed,
                "language" to lang,
                "include_adult" to "false"
            )
            if (withYear && year != null) {
                val yearKey = if (normalizedType == "tv") "first_air_date_year" else "year"
                map[yearKey] = year.toString()
            }
            return map
        }

        AppLogger.info(LogSource.TMDB, "Пошук $normalizedType: \"$trimmed\" (${year ?: "будь-який рік"})")
        val (ukRes, enRes) = coroutineScope {
            val ukDef = async {
                runCatching {
                    var json = executeGet(endpoint, buildParams("uk-UA", withYear = true), apiKey)
                    var list = parseSearchResults(json.optJSONArray("results"), forcedMediaType = normalizedType)
                    if (list.isEmpty() && year != null) {
                        json = executeGet(endpoint, buildParams("uk-UA", withYear = false), apiKey)
                        list = parseSearchResults(json.optJSONArray("results"), forcedMediaType = normalizedType)
                    }
                    list
                }.getOrDefault(emptyList())
            }
            val enDef = async {
                runCatching {
                    var json = executeGet(endpoint, buildParams("en-US", withYear = true), apiKey)
                    var list = parseSearchResults(json.optJSONArray("results"), forcedMediaType = normalizedType)
                    if (list.isEmpty() && year != null) {
                        json = executeGet(endpoint, buildParams("en-US", withYear = false), apiKey)
                        list = parseSearchResults(json.optJSONArray("results"), forcedMediaType = normalizedType)
                    }
                    list
                }.getOrDefault(emptyList())
            }
            ukDef.await() to enDef.await()
        }

        val enById = enRes.associateBy { it.compositeId }
        val merged = linkedMapOf<String, TmdbSearchResult>()
        ukRes.forEach { uk ->
            val en = enById[uk.compositeId]
            val cleanTitle = TitleLocalizationHelper.pickValidDisplayTitle(
                ukTitle = uk.title,
                enTitle = en?.title,
                originalTitle = uk.originalTitle.ifBlank { en?.originalTitle }
            )
            merged[uk.compositeId] = uk.copy(
                title = cleanTitle,
                englishTitle = en?.title ?: uk.englishTitle,
                originalTitle = uk.originalTitle.ifBlank { en?.originalTitle.orEmpty() },
                posterPath = uk.posterPath ?: en?.posterPath
            )
        }
        enRes.forEach { en ->
            if (!merged.containsKey(en.compositeId)) {
                merged[en.compositeId] = en.copy(
                    title = TitleLocalizationHelper.pickValidDisplayTitle(
                        ukTitle = null,
                        enTitle = en.title,
                        originalTitle = en.originalTitle
                    ),
                    englishTitle = en.title
                )
            }
        }
        merged.values.toList()
    }

    /**
     * Resolves an exact IMDb ID (`tt1234567`) directly via TMDB `/find/{imdbId}` (bilingual uk-UA + en-US).
     */
    suspend fun findByImdbId(
        imdbId: String,
        apiKey: String
    ): TmdbSearchResult? = withContext(Dispatchers.IO) {
        val cleanId = ImdbKeyNormalizer.normalize(imdbId) ?: return@withContext null
        runCatching {
            val (ukJson, enJson) = coroutineScope {
                val ukDef = async {
                    executeGet(
                        path = "/find/$cleanId",
                        params = mapOf("external_source" to "imdb_id", "language" to "uk-UA"),
                        apiKey = apiKey
                    )
                }
                val enDef = async {
                    runCatching {
                        executeGet(
                            path = "/find/$cleanId",
                            params = mapOf("external_source" to "imdb_id", "language" to "en-US"),
                            apiKey = apiKey
                        )
                    }.getOrNull()
                }
                ukDef.await() to enDef.await()
            }
            val ukMovie = parseSearchResults(ukJson.optJSONArray("movie_results"), "movie").firstOrNull()
            val ukTv = parseSearchResults(ukJson.optJSONArray("tv_results"), "tv").firstOrNull()
            val ukBest = ukMovie ?: ukTv
            val enMovie = parseSearchResults(enJson?.optJSONArray("movie_results"), "movie").firstOrNull()
            val enTv = parseSearchResults(enJson?.optJSONArray("tv_results"), "tv").firstOrNull()
            val enBest = enMovie ?: enTv
            when {
                ukBest != null -> ukBest.copy(
                    title = TitleLocalizationHelper.pickValidDisplayTitle(
                        ukTitle = ukBest.title,
                        enTitle = enBest?.title,
                        originalTitle = ukBest.originalTitle.ifBlank { enBest?.originalTitle }
                    ),
                    englishTitle = enBest?.title.orEmpty()
                )
                enBest != null -> enBest.copy(
                    title = TitleLocalizationHelper.pickValidDisplayTitle(
                        ukTitle = null,
                        enTitle = enBest.title,
                        originalTitle = enBest.originalTitle
                    ),
                    englishTitle = enBest.title
                )
                else -> null
            }
        }.getOrNull()
    }

    suspend fun fetchDetails(
        tmdbId: Int,
        mediaType: String,
        apiKey: String
    ): TmdbDetailedItem = withContext(Dispatchers.IO) {
        val normalizedType = if (mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"
        val path = "/$normalizedType/$tmdbId"

        AppLogger.info(LogSource.TMDB, "Деталі $normalizedType/$tmdbId (uk-UA)")
        val appendFields = if (normalizedType == "movie") {
            "external_ids,videos,release_dates,credits"
        } else {
            "external_ids,videos,credits"
        }
        val ukJson = executeGet(
            path = path,
            params = mapOf(
                "language" to "uk-UA",
                "append_to_response" to appendFields
            ),
            apiKey = apiKey
        )

        var titleUk = extractTitle(ukJson, normalizedType)
        val originalTitle = extractOriginalTitle(ukJson, normalizedType)
        val rawUkOverview = ukJson.optString("overview", "").trim()
        val overviewUk = if (Formatters.hasUkrainianOverview(rawUkOverview)) rawUkOverview else ""
        var overviewEn: String? = null
        var posterPath = ukJson.optString("poster_path", "").takeIf { it.isNotBlank() && it != "null" }
        var trailerKey = pickBestTrailerKey(ukJson.optJSONObject("videos")?.optJSONArray("results"))
        val belongsToCol = ukJson.optJSONObject("belongs_to_collection")
        val collectionId = belongsToCol?.optInt("id", -1)?.takeIf { it > 0 }
        var collectionName = belongsToCol?.optString("name", "")?.trim()?.takeIf { it.isNotBlank() }
        var director = extractDirectorName(ukJson, normalizedType)

        val needsEnTitle = !TitleLocalizationHelper.isValidDisplayTitle(titleUk)
        val needsEnCollectionName = collectionName != null && !TitleLocalizationHelper.isValidDisplayTitle(collectionName)

        // Fallback to en-US for missing/non-UA/Latin title, invalid collection name, poster, trailer, or English overview for Gemini translation
        if (needsEnTitle || needsEnCollectionName || overviewUk.isBlank() || trailerKey == null || posterPath == null) {
            runCatching {
                AppLogger.info(LogSource.TMDB, "Fallback en-US для $normalizedType/$tmdbId")
                val enJson = executeGet(
                    path = path,
                    params = mapOf(
                        "language" to "en-US",
                        "append_to_response" to "videos,credits"
                    ),
                    apiKey = apiKey
                )
                val enTitle = extractTitle(enJson, normalizedType)
                if (needsEnTitle) {
                    titleUk = TitleLocalizationHelper.pickValidDisplayTitle(
                        ukTitle = titleUk,
                        enTitle = enTitle,
                        originalTitle = originalTitle
                    )
                }
                if (needsEnCollectionName) {
                    val enColName = enJson.optJSONObject("belongs_to_collection")
                        ?.optString("name", "")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                    collectionName = TitleLocalizationHelper.pickValidDisplayTitle(
                        ukTitle = collectionName,
                        enTitle = enColName,
                        originalTitle = enColName
                    )
                }
                if (overviewUk.isBlank()) {
                    overviewEn = enJson.optString("overview", "").trim().takeIf { it.isNotBlank() }
                }
                if (posterPath == null) {
                    posterPath = enJson.optString("poster_path", "").takeIf { it.isNotBlank() && it != "null" }
                }
                if (trailerKey == null) {
                    trailerKey = pickBestTrailerKey(enJson.optJSONObject("videos")?.optJSONArray("results"))
                }
                if (director == null) {
                    director = extractDirectorName(enJson, normalizedType)
                }
            }
        }

        if (titleUk.isBlank()) titleUk = originalTitle.ifBlank { "Без назви" }

        val dateStr = if (normalizedType == "tv") {
            ukJson.optString("first_air_date", "")
        } else {
            ukJson.optString("release_date", "")
        }
        val year = dateStr.take(4).toIntOrNull()

        val externalIds = ukJson.optJSONObject("external_ids")
        val imdbId = (ukJson.optString("imdb_id", "").takeIf { it.startsWith("tt") }
            ?: externalIds?.optString("imdb_id", "")?.takeIf { it.startsWith("tt") })

        val genresArr = ukJson.optJSONArray("genres")
        val genres = mutableListOf<String>()
        val genreIds = mutableListOf<Int>()
        if (genresArr != null) {
            for (i in 0 until genresArr.length()) {
                val g = genresArr.optJSONObject(i) ?: continue
                val id = g.optInt("id", -1)
                val name = g.optString("name", "").trim()
                if (id > 0) genreIds.add(id)
                if (name.isNotBlank()) genres.add(name.replaceFirstChar { it.uppercaseChar() })
            }
        }

        val countries = mutableListOf<String>()
        val prodCountries = ukJson.optJSONArray("production_countries")
        if (prodCountries != null) {
            for (i in 0 until prodCountries.length()) {
                val c = prodCountries.optJSONObject(i) ?: continue
                val iso = c.optString("iso_3166_1", "").trim()
                val name = c.optString("name", "").trim()
                val localized = Formatters.localizeCountry(iso.ifBlank { name })
                if (localized.isNotBlank() && !countries.contains(localized)) {
                    countries.add(localized)
                }
            }
        }
        if (countries.isEmpty()) {
            val originArr = ukJson.optJSONArray("origin_country")
            if (originArr != null) {
                for (i in 0 until originArr.length()) {
                    val code = originArr.optString(i, "").trim()
                    val localized = Formatters.localizeCountry(code)
                    if (localized.isNotBlank() && !countries.contains(localized)) {
                        countries.add(localized)
                    }
                }
            }
        }

        val runtimeMinutes = if (normalizedType == "movie") {
            ukJson.optInt("runtime", 0).takeIf { it > 0 }
        } else {
            val runtimes = ukJson.optJSONArray("episode_run_time")
            if (runtimes != null && runtimes.length() > 0) {
                runtimes.optInt(0, 0).takeIf { it > 0 }
            } else null
        }

        val seasonsCount = if (normalizedType == "tv") {
            ukJson.optInt("number_of_seasons", 0).takeIf { it > 0 }
        } else null

        val voteAvg = ukJson.optDouble("vote_average", 0.0).takeIf { !it.isNaN() && it > 0.0 }

        val (theatricalDate, digitalDate) = if (normalizedType == "movie") {
            extractMovieReleaseDates(
                releaseDatesObj = ukJson.optJSONObject("release_dates"),
                fallbackReleaseDate = dateStr
            )
        } else {
            normalizeIsoDate(dateStr) to null
        }

        TmdbDetailedItem(
            tmdbId = tmdbId,
            mediaType = normalizedType,
            titleUk = titleUk,
            originalTitle = originalTitle.ifBlank { titleUk },
            overviewUk = overviewUk,
            overviewEn = overviewEn,
            posterUrl = posterPath?.let { "$IMAGE_BASE$it" },
            year = year,
            imdbId = imdbId,
            tmdbRating = voteAvg,
            genres = genres,
            genreIds = genreIds,
            countries = countries,
            runtimeMinutes = runtimeMinutes,
            seasonsCount = seasonsCount,
            trailerKey = trailerKey,
            collectionId = collectionId,
            collectionName = collectionName,
            theatricalReleaseDate = theatricalDate,
            digitalReleaseDate = digitalDate,
            director = director
        )
    }

    /**
     * Loads a single TV episode from `/tv/{series}/season/{season}/episode/{episode}`.
     * Returns null when the episode does not exist or TMDB answers 404.
     */
    suspend fun fetchEpisode(
        seriesTmdbId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
        apiKey: String
    ): TmdbEpisodeInfo? = withContext(Dispatchers.IO) {
        if (seriesTmdbId <= 0 || seasonNumber <= 0 || episodeNumber <= 0 || apiKey.isBlank()) {
            return@withContext null
        }
        runCatching {
            val json = executeGet(
                path = "/tv/$seriesTmdbId/episode/$seasonNumber/$episodeNumber",
                params = mapOf("language" to "uk-UA"),
                apiKey = apiKey,
                suppress404ErrorLog = true
            )
            parseEpisodeJson(json, seriesTmdbId, seasonNumber, episodeNumber)
        }.getOrNull()
    }

    /**
     * Loads all episodes of one TV season from `/tv/{series}/season/{season}`.
     */
    suspend fun fetchSeasonEpisodeList(
        seriesTmdbId: Int,
        seasonNumber: Int,
        apiKey: String
    ): List<TmdbEpisodeInfo> = withContext(Dispatchers.IO) {
        if (seriesTmdbId <= 0 || seasonNumber < 0 || apiKey.isBlank()) return@withContext emptyList()
        val json = runCatching {
            executeGet(
                path = "/tv/$seriesTmdbId/season/$seasonNumber",
                params = mapOf("language" to "uk-UA"),
                apiKey = apiKey,
                suppress404ErrorLog = true
            )
        }.getOrNull() ?: return@withContext emptyList()
        val episodeArray = json.optJSONArray("episodes") ?: return@withContext emptyList()
        (0 until episodeArray.length()).mapNotNull { index ->
            val obj = episodeArray.optJSONObject(index) ?: return@mapNotNull null
            val episodeNumber = obj.optInt("episode_number", -1)
            if (episodeNumber <= 0) return@mapNotNull null
            parseEpisodeJson(obj, seriesTmdbId, seasonNumber, episodeNumber)
        }.distinctBy { it.episodeNumber }
    }

    private fun parseEpisodeJson(
        obj: JSONObject,
        seriesTmdbId: Int,
        seasonNumber: Int,
        episodeNumber: Int
    ): TmdbEpisodeInfo {
        val name = obj.optString("name", "").trim()
        val originalName = obj.optString("original_name", "").trim().ifBlank { name }
        val airDate = obj.optString("air_date", "").trim().takeIf { it.isNotBlank() && it != "null" }
        val runtime = obj.optInt("runtime", 0).takeIf { it > 0 }
        return TmdbEpisodeInfo(
            tmdbId = obj.optInt("id", -1),
            seriesTmdbId = seriesTmdbId,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            name = name.ifBlank { "Серія $episodeNumber" },
            originalName = originalName,
            overview = obj.optString("overview", "").trim(),
            airDate = airDate,
            voteAverage = obj.optDouble("vote_average", 0.0).takeIf { !it.isNaN() && it > 0.0 },
            voteCount = obj.optInt("vote_count", 0).coerceAtLeast(0),
            runtimeMinutes = runtime
        )
    }

    /**
     * Lightweight release-date lookup for periodic background checks (release postponements & new digital dates).
     * Returns Pair(theatricalReleaseDate, digitalReleaseDate) in ISO YYYY-MM-DD format.
     */
    suspend fun fetchReleaseDates(
        tmdbId: Int,
        mediaType: String,
        apiKey: String
    ): Pair<String?, String?> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext null to null
        val normalizedType = if (mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"
        runCatching {
            if (normalizedType == "movie") {
                val json = executeGet(
                    path = "/movie/$tmdbId",
                    params = mapOf(
                        "language" to "uk-UA",
                        "append_to_response" to "release_dates"
                    ),
                    apiKey = apiKey
                )
                extractMovieReleaseDates(
                    releaseDatesObj = json.optJSONObject("release_dates"),
                    fallbackReleaseDate = json.optString("release_date", "")
                )
            } else {
                val json = executeGet(
                    path = "/tv/$tmdbId",
                    params = mapOf("language" to "uk-UA"),
                    apiKey = apiKey
                )
                normalizeIsoDate(json.optString("first_air_date", "")) to null
            }
        }.getOrDefault(null to null)
    }

    data class TvEpisodeReleaseInfo(
        val seasonNumber: Int,
        val episodeNumber: Int,
        val episodeName: String?,
        val airDate: String,
        val isStaggeredSeason: Boolean,
        val nextEpisodeAirDate: String?
    )

    /**
     * Inspects TMDB `/tv/{id}` (`last_episode_to_air`, `next_episode_to_air`) and
     * `/tv/{id}/season/{season_number}` to distinguish staggered weekly/multi-day releases
     * from simultaneous full-season drops and return the latest aired episode.
     */
    suspend fun fetchTvEpisodeReleaseInfo(
        tvId: Int,
        apiKey: String
    ): TvEpisodeReleaseInfo? = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext null
        runCatching {
            val tvJson = executeGet(
                path = "/tv/$tvId",
                params = mapOf("language" to "uk-UA"),
                apiKey = apiKey
            )
            val status = tvJson.optString("status", "")
            val lastEp = tvJson.optJSONObject("last_episode_to_air")
            val nextEp = tvJson.optJSONObject("next_episode_to_air")
            val nextEpAirDate = normalizeIsoDate(nextEp?.optString("air_date", ""))

            val lastSeason = lastEp?.optInt("season_number", -1) ?: -1
            val nextSeason = nextEp?.optInt("season_number", -1) ?: -1
            val targetSeason = when {
                lastSeason > 0 -> lastSeason
                nextSeason > 0 -> nextSeason
                else -> return@runCatching null
            }

            // Skip long-ended shows with no upcoming episode unless last_episode_to_air exists
            if (lastEp == null && nextEpAirDate == null && status.equals("Ended", ignoreCase = true)) {
                return@runCatching null
            }

            val seasonJson = runCatching {
                executeGet(
                    path = "/tv/$tvId/season/$targetSeason",
                    params = mapOf("language" to "uk-UA"),
                    apiKey = apiKey
                )
            }.getOrNull()

            val episodesArr = seasonJson?.optJSONArray("episodes")
            val distinctDates = linkedSetOf<String>()
            var epCount = 0
            if (episodesArr != null) {
                for (i in 0 until episodesArr.length()) {
                    val epObj = episodesArr.optJSONObject(i) ?: continue
                    val d = normalizeIsoDate(epObj.optString("air_date", ""))
                    if (d != null) {
                        distinctDates.add(d)
                        epCount++
                    }
                }
            }
            // Staggered release: at least 2 episodes airing across 2+ distinct calendar dates
            val isStaggered = epCount >= 2 && distinctDates.size >= 2

            val epSeason = lastEp?.optInt("season_number", -1)?.takeIf { it > 0 } ?: targetSeason
            val epNumber = lastEp?.optInt("episode_number", -1)?.takeIf { it > 0 } ?: return@runCatching null
            val epAirDate = normalizeIsoDate(lastEp.optString("air_date", "")) ?: return@runCatching null
            val epName = lastEp.optString("name", "")
                .trim()
                .takeIf { it.isNotBlank() && !it.equals("Episode $epNumber", ignoreCase = true) }

            TvEpisodeReleaseInfo(
                seasonNumber = epSeason,
                episodeNumber = epNumber,
                episodeName = epName,
                airDate = epAirDate,
                isStaggeredSeason = isStaggered,
                nextEpisodeAirDate = nextEpAirDate
            )
        }.getOrNull()
    }

    private fun normalizeIsoDate(raw: String?): String? {
        val candidate = raw?.trim()?.take(10) ?: return null
        return if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(candidate)) candidate else null
    }

    private fun extractMovieReleaseDates(
        releaseDatesObj: JSONObject?,
        fallbackReleaseDate: String?
    ): Pair<String?, String?> {
        val results = releaseDatesObj?.optJSONArray("results")
        val theatricalByRegion = mutableMapOf<String, MutableList<String>>()
        val digitalByRegion = mutableMapOf<String, MutableList<String>>()

        if (results != null) {
            for (i in 0 until results.length()) {
                val countryObj = results.optJSONObject(i) ?: continue
                val iso = countryObj.optString("iso_3166_1", "").uppercase(Locale.US)
                val datesArr = countryObj.optJSONArray("release_dates") ?: continue
                for (j in 0 until datesArr.length()) {
                    val entry = datesArr.optJSONObject(j) ?: continue
                    val type = entry.optInt("type", -1)
                    val isoDate = normalizeIsoDate(entry.optString("release_date", "")) ?: continue
                    when (type) {
                        2, 3 -> theatricalByRegion.getOrPut(iso) { mutableListOf() }.add(isoDate)
                        4 -> digitalByRegion.getOrPut(iso) { mutableListOf() }.add(isoDate)
                    }
                }
            }
        }

        fun pickPreferredDate(byRegion: Map<String, List<String>>): String? {
            val ua = byRegion["UA"]?.minOrNull()
            if (ua != null) return ua
            val us = byRegion["US"]?.minOrNull()
            if (us != null) return us
            return byRegion.values.flatten().minOrNull()
        }

        val theatrical = pickPreferredDate(theatricalByRegion) ?: normalizeIsoDate(fallbackReleaseDate)
        val rawDigital = pickPreferredDate(digitalByRegion)
        // Only track digital date if strictly distinct from theatrical premiere date
        val digital = rawDigital?.takeIf { it != theatrical }
        return theatrical to digital
    }

    /** Lightweight lookup of belongs_to_collection for background backfill of existing movie items. */
    suspend fun fetchMovieCollectionMeta(tmdbId: Int, apiKey: String): Pair<Int, String>? =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) return@withContext null
            runCatching {
                val json = executeGet(
                    path = "/movie/$tmdbId",
                    params = mapOf("language" to "uk-UA"),
                    apiKey = apiKey
                )
                val col = json.optJSONObject("belongs_to_collection") ?: return@runCatching null
                val cid = col.optInt("id", -1).takeIf { it > 0 } ?: return@runCatching null
                var cname = col.optString("name", "").trim()
                if (!TitleLocalizationHelper.isValidDisplayTitle(cname)) {
                    val enName = runCatching {
                        executeGet(
                            path = "/movie/$tmdbId",
                            params = mapOf("language" to "en-US"),
                            apiKey = apiKey
                        ).optJSONObject("belongs_to_collection")?.optString("name", "")?.trim()
                    }.getOrNull()
                    cname = TitleLocalizationHelper.pickValidDisplayTitle(ukTitle = cname, enTitle = enName)
                }
                cid to cname
            }.getOrNull()
        }

    suspend fun searchCollections(query: String, apiKey: String): List<TmdbCollectionSearchResult> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@withContext emptyList()
            runCatching {
                val (ukJson, enJson) = coroutineScope {
                    val ukDef = async {
                        executeGet(
                            path = "/search/collection",
                            params = mapOf(
                                "query" to trimmed,
                                "language" to "uk-UA",
                                "include_adult" to "false"
                            ),
                            apiKey = apiKey
                        )
                    }
                    val enDef = async {
                        runCatching {
                            executeGet(
                                path = "/search/collection",
                                params = mapOf(
                                    "query" to trimmed,
                                    "language" to "en-US",
                                    "include_adult" to "false"
                                ),
                                apiKey = apiKey
                            )
                        }.getOrNull()
                    }
                    ukDef.await() to enDef.await()
                }
                val enNameById = mutableMapOf<Int, String>()
                val enArr = enJson?.optJSONArray("results")
                if (enArr != null) {
                    for (i in 0 until enArr.length()) {
                        val obj = enArr.optJSONObject(i) ?: continue
                        val id = obj.optInt("id", -1)
                        val name = obj.optString("name", "").trim()
                        if (id > 0 && name.isNotBlank()) enNameById[id] = name
                    }
                }
                val arr = ukJson.optJSONArray("results") ?: return@runCatching emptyList()
                val out = mutableListOf<TmdbCollectionSearchResult>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optInt("id", -1)
                    val ukName = obj.optString("name", "").trim()
                    if (id <= 0 || ukName.isBlank()) continue
                    val cleanName = TitleLocalizationHelper.pickValidDisplayTitle(
                        ukTitle = ukName,
                        enTitle = enNameById[id]
                    )
                    val poster = obj.optString("poster_path", "").takeIf { it.isNotBlank() && it != "null" }
                    out.add(
                        TmdbCollectionSearchResult(
                            collectionId = id,
                            name = cleanName,
                            overview = obj.optString("overview", "").trim(),
                            posterPath = poster
                        )
                    )
                }
                out.take(4)
            }.getOrDefault(emptyList())
        }

    suspend fun fetchCollectionDetails(collectionId: Int, apiKey: String): TmdbCollectionDetails =
        withContext(Dispatchers.IO) {
            val ukJson = executeGet(
                path = "/collection/$collectionId",
                params = mapOf("language" to "uk-UA"),
                apiKey = apiKey
            )
            var name = ukJson.optString("name", "").trim().ifBlank { "Колекція #$collectionId" }
            val overview = ukJson.optString("overview", "").trim()
            val posterPath = ukJson.optString("poster_path", "").takeIf { it.isNotBlank() && it != "null" }
            var parts = parseSearchResults(ukJson.optJSONArray("parts"), forcedMediaType = "movie")

            val needsEnFallback = !TitleLocalizationHelper.isValidDisplayTitle(name) ||
                parts.any { !TitleLocalizationHelper.isValidDisplayTitle(it.title) }
            if (needsEnFallback) {
                runCatching {
                    val enJson = executeGet(
                        path = "/collection/$collectionId",
                        params = mapOf("language" to "en-US"),
                        apiKey = apiKey
                    )
                    val enName = enJson.optString("name", "").trim()
                    if (!TitleLocalizationHelper.isValidDisplayTitle(name)) {
                        name = TitleLocalizationHelper.pickValidDisplayTitle(ukTitle = name, enTitle = enName)
                    }
                    val enPartsById = parseSearchResults(enJson.optJSONArray("parts"), forcedMediaType = "movie")
                        .associateBy { it.compositeId }
                    parts = parts.map { part ->
                        val enPart = enPartsById[part.compositeId]
                        part.copy(
                            title = TitleLocalizationHelper.pickValidDisplayTitle(
                                ukTitle = part.title,
                                enTitle = enPart?.title,
                                originalTitle = part.originalTitle.ifBlank { enPart?.originalTitle }
                            ),
                            englishTitle = enPart?.title ?: part.englishTitle
                        )
                    }
                }
            }

            TmdbCollectionDetails(
                collectionId = collectionId,
                name = name,
                overview = overview,
                posterUrl = posterPath?.let { "$IMAGE_BASE$it" },
                parts = parts.sortedWith(compareBy<TmdbSearchResult> { it.year ?: Int.MAX_VALUE }.thenBy { it.tmdbId })
            )
        }

    suspend fun discoverMedia(query: TmdbDiscoverQuery, apiKey: String): List<TmdbSearchResult> =
        withContext(Dispatchers.IO) {
            val wantMovies = query.categories.isEmpty() ||
                query.categories.contains(MediaCategory.MOVIE) ||
                query.categories.contains(MediaCategory.CARTOON)
            val wantTv = query.categories.isEmpty() ||
                query.categories.contains(MediaCategory.TV) ||
                query.categories.contains(MediaCategory.CARTOON) ||
                query.categories.contains(MediaCategory.CARTOON_SERIES)
            val onlyCartoon = query.categories == setOf(MediaCategory.CARTOON)
            val onlyCartoonSeries = query.categories == setOf(MediaCategory.CARTOON_SERIES)
            val forceCartoonGenre = onlyCartoon || onlyCartoonSeries

            val combined = mutableListOf<TmdbSearchResult>()

            if (wantMovies) {
                val params = buildDiscoverParams(
                    mediaType = "movie",
                    query = query,
                    forceCartoonGenre = forceCartoonGenre
                )
                runCatching {
                    val json = executeGet("/discover/movie", params, apiKey)
                    combined.addAll(parseSearchResults(json.optJSONArray("results"), forcedMediaType = "movie"))
                }
            }

            if (wantTv) {
                val params = buildDiscoverParams(
                    mediaType = "tv",
                    query = query,
                    forceCartoonGenre = onlyCartoon
                )
                runCatching {
                    val json = executeGet("/discover/tv", params, apiKey)
                    combined.addAll(parseSearchResults(json.optJSONArray("results"), forcedMediaType = "tv"))
                }
            }

            // If any uk-UA discover item has a CJK/foreign or Russian-char title, fetch en-US equivalents to substitute cleanly
            var deduped = combined.distinctBy { it.compositeId }
            if (deduped.any { !TitleLocalizationHelper.isValidDisplayTitle(it.title) }) {
                val enTitlesById = mutableMapOf<String, String>()
                if (wantMovies) {
                    val enParams = buildDiscoverParams("movie", query, forceCartoonGenre).toMutableMap()
                    enParams["language"] = "en-US"
                    runCatching {
                        val json = executeGet("/discover/movie", enParams, apiKey)
                        parseSearchResults(json.optJSONArray("results"), "movie").forEach {
                            enTitlesById[it.compositeId] = it.title
                        }
                    }
                }
                if (wantTv) {
                    val enParams = buildDiscoverParams("tv", query, forceCartoonGenre).toMutableMap()
                    enParams["language"] = "en-US"
                    runCatching {
                        val json = executeGet("/discover/tv", enParams, apiKey)
                        parseSearchResults(json.optJSONArray("results"), "tv").forEach {
                            enTitlesById[it.compositeId] = it.title
                        }
                    }
                }
                deduped = deduped.map { item ->
                    val enTitle = enTitlesById[item.compositeId]
                    item.copy(
                        title = TitleLocalizationHelper.pickValidDisplayTitle(
                            ukTitle = item.title,
                            enTitle = enTitle,
                            originalTitle = item.originalTitle
                        ),
                        englishTitle = enTitle ?: item.englishTitle
                    )
                }
            }
            val sorted = when (query.sortField) {
                SortField.IMDB -> if (query.sortDirection == SortDirection.DESC) {
                    deduped.sortedByDescending { it.voteAverage ?: -1.0 }
                } else {
                    deduped.sortedBy { it.voteAverage ?: 99.0 }
                }
                SortField.YEAR -> if (query.sortDirection == SortDirection.DESC) {
                    deduped.sortedByDescending { it.year ?: 0 }
                } else {
                    deduped.sortedBy { it.year ?: Int.MAX_VALUE }
                }
                SortField.TITLE -> if (query.sortDirection == SortDirection.DESC) {
                    deduped.sortedByDescending { it.title.lowercase() }
                } else {
                    deduped.sortedBy { it.title.lowercase() }
                }
                SortField.DATE_ADDED -> deduped
            }
            AppLogger.info(LogSource.TMDB, "Discover повернув ${sorted.size} результатів")
            sorted.take(30)
        }

    private fun buildDiscoverParams(
        mediaType: String,
        query: TmdbDiscoverQuery,
        forceCartoonGenre: Boolean
    ): Map<String, String> {
        val dir = if (query.sortDirection == SortDirection.ASC) "asc" else "desc"
        val sortBy = when (query.sortField) {
            SortField.IMDB -> "vote_average.$dir"
            SortField.YEAR -> if (mediaType == "tv") "first_air_date.$dir" else "primary_release_date.$dir"
            SortField.TITLE -> if (mediaType == "tv") "name.$dir" else "title.$dir"
            SortField.DATE_ADDED -> "popularity.desc"
        }

        val params = mutableMapOf(
            "language" to "uk-UA",
            "include_adult" to "false",
            "sort_by" to sortBy,
            "vote_count.gte" to if (query.sortField == SortField.IMDB || query.minRating != null) "100" else "25"
        )

        val genreIds = mutableListOf<Int>()
        if (forceCartoonGenre) genreIds.add(16)
        query.genreId?.let { if (!genreIds.contains(it)) genreIds.add(it) }
        if (genreIds.isNotEmpty()) {
            params["with_genres"] = genreIds.joinToString(",")
        }

        query.year?.let { y ->
            if (mediaType == "tv") {
                params["first_air_date_year"] = y.toString()
            } else {
                params["primary_release_year"] = y.toString()
            }
        }

        query.minRating?.let { minR ->
            params["vote_average.gte"] = String.format(Locale.US, "%.1f", minR)
        }

        query.originCountryIso?.trim()?.takeIf { it.isNotBlank() }?.let { iso ->
            params["with_origin_country"] = iso.uppercase(Locale.US)
        }

        return params
    }

    suspend fun fetchEnglishOverview(
        tmdbId: Int,
        mediaType: String,
        apiKey: String
    ): String? = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext null
        val normalizedType = if (mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"
        runCatching {
            val enJson = executeGet(
                path = "/$normalizedType/$tmdbId",
                params = mapOf("language" to "en-US"),
                apiKey = apiKey
            )
            enJson.optString("overview", "").trim().takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    suspend fun fetchTrailerKey(tmdbId: Int, mediaType: String, apiKey: String): String? =
        withContext(Dispatchers.IO) {
            val normalizedType = if (mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"
            val path = "/$normalizedType/$tmdbId/videos"
            val ukKey = runCatching {
                val ukJson = executeGet(path, mapOf("language" to "uk-UA"), apiKey)
                pickBestTrailerKey(ukJson.optJSONArray("results"))
            }.getOrNull()
            if (ukKey != null) return@withContext ukKey

            runCatching {
                val enJson = executeGet(path, mapOf("language" to "en-US"), apiKey)
                pickBestTrailerKey(enJson.optJSONArray("results"))
            }.getOrNull()
        }

    /**
     * Loads TMDB special & holiday episodes for a TV series (`uk-UA` + `en-US` fallback)
     */
    suspend fun fetchTvSpecialEpisodes(
        tmdbId: Int,
        apiKey: String,
        seasonsCount: Int? = null,
        typicalRuntimeMinutes: Int? = null
    ): List<ua.kinoteka.app.data.model.SpecialEpisodeItem> = withContext(Dispatchers.IO) {
        if (tmdbId <= 0 || apiKey.isBlank()) return@withContext emptyList()

        val numSeasons = seasonsCount ?: runCatching {
            val detailsJson = executeGet("/tv/$tmdbId", mapOf("language" to "uk-UA"), apiKey, suppress404ErrorLog = true)
            detailsJson.optInt("number_of_seasons", 0)
        }.getOrDefault(0)

        val results = java.util.Collections.synchronizedList(mutableListOf<ua.kinoteka.app.data.model.SpecialEpisodeItem>())

        coroutineScope {
            // Fetch Season 0
            launch {
                val s0Episodes = fetchSeasonEpisodes(tmdbId, 0, apiKey, typicalRuntimeMinutes)
                results.addAll(s0Episodes)
            }

            // Fetch Regular Seasons 1..numSeasons (capped at 20)
            val maxSeason = minOf(numSeasons, 20)
            for (s in 1..maxSeason) {
                launch {
                    val sEpisodes = fetchSeasonEpisodes(tmdbId, s, apiKey, typicalRuntimeMinutes)
                    val themedOrSpecial = sEpisodes.filter { ep ->
                        ep.category != ua.kinoteka.app.data.model.SpecialEpisodeCategory.SPECIALS ||
                            isExplicitSpecialKeyword(ep.title, ep.originalTitle, ep.overview)
                    }
                    results.addAll(themedOrSpecial)
                }
            }
        }

        results.sortedWith(
            compareBy<ua.kinoteka.app.data.model.SpecialEpisodeItem> { it.seasonNumber }
                .thenBy { it.episodeNumber }
        )
    }

    /**
     * Loads standard TMDB seasons 1..N for a TV series.
     */
    suspend fun fetchTvRegularSeasons(
        tmdbId: Int,
        apiKey: String,
        numSeasons: Int
    ): List<ua.kinoteka.app.data.model.SpecialEpisodeItem> = withContext(Dispatchers.IO) {
        val results = java.util.Collections.synchronizedList(mutableListOf<ua.kinoteka.app.data.model.SpecialEpisodeItem>())
        coroutineScope {
            val maxSeason = minOf(numSeasons, 20)
            for (s in 1..maxSeason) {
                launch {
                    val sEpisodes = fetchSeasonEpisodes(tmdbId, s, apiKey, null)
                    results.addAll(sEpisodes)
                }
            }
        }
        results.sortedWith(compareBy<ua.kinoteka.app.data.model.SpecialEpisodeItem> { it.seasonNumber }.thenBy { it.episodeNumber })
    }

    private suspend fun fetchSeasonEpisodes(
        tmdbId: Int,
        seasonNumber: Int,
        apiKey: String,
        typicalRuntimeMinutes: Int?
    ): List<ua.kinoteka.app.data.model.SpecialEpisodeItem> {
        val path = "/tv/$tmdbId/season/$seasonNumber"
        val ukJson = try {
            executeGet(path, mapOf("language" to "uk-UA"), apiKey, suppress404ErrorLog = true)
        } catch (_: Throwable) {
            return emptyList()
        }

        val ukArr = ukJson.optJSONArray("episodes") ?: return emptyList()
        if (ukArr.length() == 0) return emptyList()

        var needsEnglishFallback = false
        for (i in 0 until ukArr.length()) {
            val obj = ukArr.optJSONObject(i) ?: continue
            val t = obj.optString("name", "").trim()
            val ov = obj.optString("overview", "").trim()
            if (t.isBlank() || isGenericEpisodeTitle(t) || !TitleLocalizationHelper.isValidDisplayTitle(t) || !Formatters.hasUkrainianOverview(ov)) {
                needsEnglishFallback = true
                break
            }
        }

        val enJson = if (needsEnglishFallback) {
            runCatching {
                executeGet(path, mapOf("language" to "en-US"), apiKey, suppress404ErrorLog = true)
            }.getOrNull()
        } else {
            null
        }

        val enArr = enJson?.optJSONArray("episodes")
        val enByEp = linkedMapOf<Int, JSONObject>()
        if (enArr != null) {
            for (i in 0 until enArr.length()) {
                val obj = enArr.optJSONObject(i) ?: continue
                val epNum = obj.optInt("episode_number", -1)
                if (epNum > 0) enByEp[epNum] = obj
            }
        }
        val ukByEp = linkedMapOf<Int, JSONObject>()
        for (i in 0 until ukArr.length()) {
            val obj = ukArr.optJSONObject(i) ?: continue
            val epNum = obj.optInt("episode_number", -1)
            if (epNum > 0) ukByEp[epNum] = obj
        }

        val allEpNumbers = (ukByEp.keys + enByEp.keys).distinct().sorted()
        return allEpNumbers.mapNotNull { epNum ->
            val ukObj = ukByEp[epNum]
            val enObj = enByEp[epNum]
            val ukTitle = ukObj?.optString("name", "")?.trim().orEmpty()
            val enTitle = enObj?.optString("name", "")?.trim().orEmpty()

            val usableUkTitle = ukTitle.takeIf {
                it.isNotBlank() && !isGenericEpisodeTitle(it) && TitleLocalizationHelper.isValidDisplayTitle(it)
            }
            val usableEnTitle = enTitle.takeIf {
                it.isNotBlank() && !isGenericEpisodeTitle(it) && TitleLocalizationHelper.isValidDisplayTitle(it)
            }
            val resolvedTitle = usableUkTitle
                ?: usableEnTitle
                ?: TitleLocalizationHelper.pickValidDisplayTitle(
                    ukTitle = ukTitle.takeIf { it.isNotBlank() && !isGenericEpisodeTitle(it) },
                    enTitle = enTitle.takeIf { it.isNotBlank() && !isGenericEpisodeTitle(it) },
                    originalTitle = enTitle.ifBlank { ukTitle }
                ).takeIf { it.isNotBlank() && !isGenericEpisodeTitle(it) }
                ?: if (seasonNumber == 0) "Спецвипуск #$epNum" else "Серія #$epNum"

            val rawUkOverview = ukObj?.optString("overview", "")?.trim().orEmpty()
            val rawEnOverview = enObj?.optString("overview", "")?.trim().orEmpty()
            val overview = when {
                Formatters.hasUkrainianOverview(rawUkOverview) -> rawUkOverview
                rawEnOverview.isNotBlank() -> rawEnOverview
                else -> rawUkOverview
            }

            val airDate = (ukObj?.optString("air_date", "")?.takeIf { it.isNotBlank() && it != "null" }
                ?: enObj?.optString("air_date", "")?.takeIf { it.isNotBlank() && it != "null" })
            val runtime = (ukObj?.optInt("runtime", 0)?.takeIf { it > 0 }
                ?: enObj?.optInt("runtime", 0)?.takeIf { it > 0 })

            val category = classifyEpisodeCategory(
                ukTitle = ukTitle,
                enTitle = enTitle,
                ukOverview = rawUkOverview,
                enOverview = rawEnOverview,
                airDate = airDate,
                seasonNumber = seasonNumber
            )

            val isShort = if (seasonNumber == 0) {
                isNoiseOrShortClip(ukTitle, enTitle, rawUkOverview, rawEnOverview, runtime, typicalRuntimeMinutes)
            } else {
                false
            }

            ua.kinoteka.app.data.model.SpecialEpisodeItem(
                tvTmdbId = tmdbId,
                seasonNumber = seasonNumber,
                episodeNumber = epNum,
                title = resolvedTitle,
                originalTitle = enTitle,
                overview = overview,
                airDate = airDate,
                runtimeMinutes = runtime,
                category = category,
                isShortClip = isShort,
                isAiEnriched = false
            )
        }
    }

    private fun isExplicitSpecialKeyword(ukTitle: String, enTitle: String, overview: String): Boolean {
        val text = "$ukTitle $enTitle $overview".lowercase()
        val keywords = listOf(
            "special", "extended", "movie", "finale", "speacial", "спецвипуск", "фільм", "фінал", "спешл"
        )
        return keywords.any { text.contains(it) }
    }

    private fun isGenericEpisodeTitle(title: String): Boolean {
        val clean = title.trim()
        if (clean.isEmpty()) return true
        return Regex(
            """^(?:серія|серия|епізод|эпизод|випуск|выпуск|спецвипуск|спецвыпуск|episode|ep\.?|special|part|частина)\s*#?\s*\d+$|^\d+$""",
            RegexOption.IGNORE_CASE
        ).matches(clean)
    }

    private fun classifyEpisodeCategory(
        ukTitle: String,
        enTitle: String,
        ukOverview: String,
        enOverview: String,
        airDate: String?,
        seasonNumber: Int
    ): ua.kinoteka.app.data.model.SpecialEpisodeCategory {
        val text = "$ukTitle $enTitle $ukOverview $enOverview".lowercase()

        val christmasKeywords = listOf(
            "christmas", "xmas", "x-mas", "santa", "new year", "holiday special", "winter special", "yule", "festive",
            "різдв", "новоріч", "новий рік", "санта", "миколай", "зимов", "святков"
        )
        if (christmasKeywords.any { text.contains(it) }) {
            return ua.kinoteka.app.data.model.SpecialEpisodeCategory.CHRISTMAS_NEW_YEAR
        }

        val halloweenKeywords = listOf(
            "halloween", "spooky", "treehouse of horror", "all hallows", "haunted", "pumpkin", "trick or treat",
            "геловін", "хелловін", "хеловін", "гарбуз", "страшн"
        )
        if (halloweenKeywords.any { text.contains(it) }) {
            return ua.kinoteka.app.data.model.SpecialEpisodeCategory.HALLOWEEN
        }

        val otherHolidayKeywords = listOf(
            "valentine", "thanksgiving", "easter", "april fool", "st. patrick", "birthday",
            "дні валентина", "подяк", "великод", "перше квітня", "день народження"
        )
        if (otherHolidayKeywords.any { text.contains(it) }) {
            return ua.kinoteka.app.data.model.SpecialEpisodeCategory.OTHER_HOLIDAYS
        }

        if (!airDate.isNullOrBlank() && (text.contains("holiday") || text.contains("свят"))) {
            val month = airDate.substringAfter("-", "").substringBefore("-").toIntOrNull()
            if (month == 12 || month == 1) return ua.kinoteka.app.data.model.SpecialEpisodeCategory.CHRISTMAS_NEW_YEAR
            if (month == 10) return ua.kinoteka.app.data.model.SpecialEpisodeCategory.HALLOWEEN
            if (month == 11 || month == 2 || month == 4) return ua.kinoteka.app.data.model.SpecialEpisodeCategory.OTHER_HOLIDAYS
        }

        return ua.kinoteka.app.data.model.SpecialEpisodeCategory.SPECIALS
    }

    private fun isNoiseOrShortClip(
        ukTitle: String,
        enTitle: String,
        ukOverview: String,
        enOverview: String,
        runtimeMinutes: Int?,
        typicalRuntimeMinutes: Int?
    ): Boolean {
        if (runtimeMinutes != null && runtimeMinutes > 0) {
            if (runtimeMinutes < 15) return true
            if (typicalRuntimeMinutes != null && typicalRuntimeMinutes >= 20 && runtimeMinutes < (typicalRuntimeMinutes / 2)) {
                return true
            }
        }
        val text = "$ukTitle $enTitle $ukOverview $enOverview".lowercase()
        val noiseKeywords = listOf(
            "promo", "making of", "behind the scenes", "trailer", "teaser", "bloopers",
            "interview", "featurette", "clip", "тизер", "трейлер", "як знімали", "промо",
            "інтерв'ю", "уривок", "відео про", "recap", "preview", "backstage", "deleted scene",
            "озвучка", "анонс", "сцена за кадром"
        )
        return noiseKeywords.any { text.contains(it) }
    }

    /**
     * Fetches similar / recommended titles from TMDB (`/recommendations` + `/similar`, `uk-UA` + `en-US` fallback).
     */
    suspend fun fetchSimilarItems(
        tmdbId: Int,
        mediaType: String,
        apiKey: String,
        limit: Int = 8
    ): List<TmdbSearchResult> = withContext(Dispatchers.IO) {
        if (tmdbId <= 0 || apiKey.isBlank()) return@withContext emptyList()
        val normalizedType = if (mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"

        val (ukRec, enRec, ukSim, enSim) = coroutineScope {
            val ukRecDef = async {
                runCatching {
                    val json = executeGet("/$normalizedType/$tmdbId/recommendations", mapOf("language" to "uk-UA", "page" to "1"), apiKey)
                    parseSearchResults(json.optJSONArray("results"), forcedMediaType = normalizedType)
                }.getOrDefault(emptyList())
            }
            val enRecDef = async {
                runCatching {
                    val json = executeGet("/$normalizedType/$tmdbId/recommendations", mapOf("language" to "en-US", "page" to "1"), apiKey)
                    parseSearchResults(json.optJSONArray("results"), forcedMediaType = normalizedType)
                }.getOrDefault(emptyList())
            }
            val ukSimDef = async {
                runCatching {
                    val json = executeGet("/$normalizedType/$tmdbId/similar", mapOf("language" to "uk-UA", "page" to "1"), apiKey)
                    parseSearchResults(json.optJSONArray("results"), forcedMediaType = normalizedType)
                }.getOrDefault(emptyList())
            }
            val enSimDef = async {
                runCatching {
                    val json = executeGet("/$normalizedType/$tmdbId/similar", mapOf("language" to "en-US", "page" to "1"), apiKey)
                    parseSearchResults(json.optJSONArray("results"), forcedMediaType = normalizedType)
                }.getOrDefault(emptyList())
            }
            listOf(ukRecDef.await(), enRecDef.await(), ukSimDef.await(), enSimDef.await())
        }

        val enById = (enRec + enSim).associateBy { it.compositeId }
        val merged = linkedMapOf<String, TmdbSearchResult>()

        fun addAll(items: List<TmdbSearchResult>, isEn: Boolean) {
            items.forEach { item ->
                if (item.tmdbId == tmdbId) return@forEach
                if (merged.containsKey(item.compositeId)) return@forEach
                val en = enById[item.compositeId]
                val cleanTitle = TitleLocalizationHelper.pickValidDisplayTitle(
                    ukTitle = if (isEn) null else item.title,
                    enTitle = en?.title ?: if (isEn) item.title else null,
                    originalTitle = item.originalTitle.ifBlank { en?.originalTitle }
                )
                merged[item.compositeId] = item.copy(
                    title = cleanTitle,
                    englishTitle = en?.title ?: item.englishTitle,
                    originalTitle = item.originalTitle.ifBlank { en?.originalTitle.orEmpty() },
                    posterPath = item.posterPath ?: en?.posterPath
                )
            }
        }

        addAll(ukRec, isEn = false)
        addAll(enRec, isEn = true)
        addAll(ukSim, isEn = false)
        addAll(enSim, isEn = true)

        merged.values.take(limit)
    }

    private fun parseSearchResults(arr: JSONArray?, forcedMediaType: String?): List<TmdbSearchResult> {
        if (arr == null) return emptyList()
        val list = mutableListOf<TmdbSearchResult>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val type = forcedMediaType ?: obj.optString("media_type", "")
            if (type != "movie" && type != "tv") continue

            val id = obj.optInt("id", -1)
            if (id <= 0) continue

            val title = extractTitle(obj, type)
            val orig = extractOriginalTitle(obj, type)
            val dateStr = if (type == "tv") obj.optString("first_air_date", "") else obj.optString("release_date", "")
            val year = dateStr.take(4).toIntOrNull()
            val poster = obj.optString("poster_path", "").takeIf { it.isNotBlank() && it != "null" }
            val vote = obj.optDouble("vote_average", 0.0).takeIf { !it.isNaN() && it > 0.0 }
            val popularity = obj.optDouble("popularity", 0.0).takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
            val voteCount = obj.optInt("vote_count", 0).coerceAtLeast(0)
            val gIdsArr = obj.optJSONArray("genre_ids")
            val gIds = mutableListOf<Int>()
            if (gIdsArr != null) {
                for (j in 0 until gIdsArr.length()) {
                    val gid = gIdsArr.optInt(j, -1)
                    if (gid > 0) gIds.add(gid)
                }
            }
            val originArr = obj.optJSONArray("origin_country")
            val origins = mutableListOf<String>()
            if (originArr != null) {
                for (j in 0 until originArr.length()) {
                    val code = originArr.optString(j, "").trim()
                    if (code.isNotBlank()) origins.add(code)
                }
            }

            list.add(
                TmdbSearchResult(
                    tmdbId = id,
                    mediaType = type,
                    title = title.ifBlank { orig.ifBlank { "Без назви" } },
                    originalTitle = orig.ifBlank { title },
                    overview = obj.optString("overview", "").trim(),
                    posterPath = poster,
                    year = year,
                    firstAirDate = dateStr.takeIf { it.isNotBlank() },
                    voteAverage = vote,
                    genreIds = gIds,
                    popularity = popularity,
                    voteCount = voteCount,
                    originCountries = origins,
                    originalLanguage = obj.optString("original_language", "").trim().lowercase(Locale.US)
                )
            )
        }
        return list
    }

    private fun extractTitle(obj: JSONObject, type: String): String =
        if (type == "tv") obj.optString("name", "").trim() else obj.optString("title", "").trim()

    private fun extractOriginalTitle(obj: JSONObject, type: String): String =
        if (type == "tv") obj.optString("original_name", "").trim() else obj.optString("original_title", "").trim()

    private fun pickBestTrailerKey(videos: JSONArray?): String? {
        if (videos == null || videos.length() == 0) return null
        val candidates = mutableListOf<Triple<Int, Boolean, String>>()
        for (i in 0 until videos.length()) {
            val v = videos.optJSONObject(i) ?: continue
            val site = v.optString("site", "")
            if (!site.equals("YouTube", ignoreCase = true)) continue
            val key = v.optString("key", "").trim()
            if (key.isEmpty()) continue
            val type = v.optString("type", "")
            val official = v.optBoolean("official", false)
            val priority = when {
                type.equals("Trailer", ignoreCase = true) && official -> 1
                type.equals("Trailer", ignoreCase = true) -> 2
                type.equals("Teaser", ignoreCase = true) && official -> 3
                type.equals("Teaser", ignoreCase = true) -> 4
                else -> 5
            }
            candidates.add(Triple(priority, official, key))
        }
        return candidates.minByOrNull { it.first }?.third
    }

    private fun extractDirectorName(obj: JSONObject, type: String): String? {
        if (type == "tv") {
            val createdByArr = obj.optJSONArray("created_by")
            if (createdByArr != null && createdByArr.length() > 0) {
                val creators = mutableListOf<String>()
                for (i in 0 until createdByArr.length()) {
                    val creator = createdByArr.optJSONObject(i) ?: continue
                    val name = creator.optString("name", "").trim()
                    if (name.isNotBlank() && !creators.contains(name)) {
                        creators.add(name)
                    }
                }
                if (creators.isNotEmpty()) {
                    return creators.joinToString(", ")
                }
            }
        }
        val creditsObj = obj.optJSONObject("credits")
        val crewArr = creditsObj?.optJSONArray("crew")
        if (crewArr != null && crewArr.length() > 0) {
            val directors = mutableListOf<String>()
            for (i in 0 until crewArr.length()) {
                val member = crewArr.optJSONObject(i) ?: continue
                val job = member.optString("job", "").trim()
                if (job.equals("Director", ignoreCase = true)) {
                    val name = member.optString("name", "").trim()
                    if (name.isNotBlank() && !directors.contains(name)) {
                        directors.add(name)
                    }
                }
            }
            if (directors.isNotEmpty()) {
                return directors.joinToString(", ")
            }
        }
        return null
    }

    private suspend fun executeGetWithBackoff(
        path: String,
        params: Map<String, String>,
        apiKey: String
    ): JSONObject {
        var lastError: Throwable? = null
        val delaysMs = listOf(800L, 1800L)
        for (attempt in 0..delaysMs.size) {
            try {
                return executeGet(path, params, apiKey)
            } catch (e: TmdbHttpException) {
                lastError = e
                if (e.statusCode == 429 && attempt < delaysMs.size) {
                    kotlinx.coroutines.delay(delaysMs[attempt])
                    continue
                }
                throw e
            }
        }
        throw lastError ?: IllegalStateException("Помилка TMDB")
    }

    /**
     * Fetches collapsible "Про фільм / серіал" details using a single `append_to_response` request.
     */
    suspend fun fetchTitleInfoDetails(
        tmdbId: Int,
        mediaType: String,
        apiKey: String
    ): TitleInfoDetails = withContext(Dispatchers.IO) {
        val isTv = mediaType.equals("tv", ignoreCase = true)
        val path = if (isTv) "/tv/$tmdbId" else "/movie/$tmdbId"
        val append = if (isTv) {
            "aggregate_credits,content_ratings,external_ids,watch/providers"
        } else {
            "credits,release_dates,external_ids,watch/providers"
        }
        val obj = executeGetWithBackoff(
            path = path,
            params = mapOf(
                "language" to "uk-UA",
                "append_to_response" to append
            ),
            apiKey = apiKey
        )

        val genreIds = mutableListOf<Int>()
        obj.optJSONArray("genres")?.let { arr ->
            for (i in 0 until arr.length()) {
                val gid = arr.optJSONObject(i)?.optInt("id", 0) ?: 0
                if (gid > 0) genreIds += gid
            }
        }
        val originalLanguage = obj.optString("original_language", "").trim()
        val status = obj.optString("status").trim().takeIf { it.isNotEmpty() }
        val firstAirDate = obj.optString("first_air_date").trim().takeIf { it.isNotEmpty() }
        val releaseDate = obj.optString("release_date").trim().takeIf { it.isNotEmpty() }
        val runtimeMinutes = if (!isTv) obj.optInt("runtime", 0).takeIf { it > 0 } else null

        val episodeRunTimeMinutes = if (isTv) {
            val runArr = obj.optJSONArray("episode_run_time")
            var mins = if (runArr != null && runArr.length() > 0) runArr.optInt(0, 0) else 0
            if (mins <= 0) {
                mins = obj.optJSONObject("last_episode_to_air")?.optInt("runtime", 0) ?: 0
            }
            if (mins <= 0) {
                mins = obj.optJSONObject("next_episode_to_air")?.optInt("runtime", 0) ?: 0
            }
            mins.takeIf { it > 0 }
        } else null

        val airedSeasonsCount = if (isTv) {
            val seasonsArr = obj.optJSONArray("seasons")
            val todayIso = java.time.LocalDate.now().toString()
            if (seasonsArr != null) {
                var count = 0
                for (i in 0 until seasonsArr.length()) {
                    val s = seasonsArr.optJSONObject(i) ?: continue
                    val num = s.optInt("season_number", 0)
                    val epCount = s.optInt("episode_count", 0)
                    val air = s.optString("air_date").trim()
                    if (num > 0 && epCount > 0 && (air.isEmpty() || air <= todayIso)) {
                        count++
                    }
                }
                count.takeIf { it > 0 } ?: obj.optInt("number_of_seasons", 0).takeIf { it > 0 }
            } else {
                obj.optInt("number_of_seasons", 0).takeIf { it > 0 }
            }
        } else null

        val creators = mutableListOf<TitleInfoPerson>()
        if (isTv) {
            obj.optJSONArray("created_by")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val p = arr.optJSONObject(i) ?: continue
                    val id = p.optInt("id", 0)
                    val name = p.optString("name").trim()
                    if (id > 0 && name.isNotEmpty() && creators.none { it.id == id }) {
                        creators += TitleInfoPerson(
                            id = id,
                            name = name,
                            profilePath = p.optString("profile_path").takeIf { it.isNotBlank() && it != "null" },
                            order = i
                        )
                    }
                }
            }
        }

        val directors = mutableListOf<TitleInfoPerson>()
        val creditsObj = if (isTv) obj.optJSONObject("aggregate_credits") else obj.optJSONObject("credits")
        creditsObj?.optJSONArray("crew")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                val id = p.optInt("id", 0)
                val name = p.optString("name").trim()
                if (id <= 0 || name.isEmpty()) continue
                val isDirector = if (isTv) {
                    val jobs = p.optJSONArray("jobs")
                    var found = false
                    if (jobs != null) {
                        for (j in 0 until jobs.length()) {
                            val job = jobs.optJSONObject(j)?.optString("job").orEmpty()
                            if (job.equals("Director", ignoreCase = true) || job.equals("Series Director", ignoreCase = true)) {
                                found = true
                                break
                            }
                        }
                    }
                    found
                } else {
                    p.optString("job").equals("Director", ignoreCase = true)
                }
                if (isDirector && directors.none { it.id == id }) {
                    directors += TitleInfoPerson(
                        id = id,
                        name = name,
                        profilePath = p.optString("profile_path").takeIf { it.isNotBlank() && it != "null" },
                        order = directors.size
                    )
                }
            }
        }

        val cast = mutableListOf<TitleInfoPerson>()
        creditsObj?.optJSONArray("cast")?.let { arr ->
            for (i in 0 until minOf(arr.length(), 25)) {
                val p = arr.optJSONObject(i) ?: continue
                val id = p.optInt("id", 0)
                val name = p.optString("name").trim()
                if (id <= 0 || name.isEmpty()) continue
                val role = if (isTv) {
                    p.optJSONArray("roles")?.optJSONObject(0)?.optString("character").orEmpty()
                } else {
                    p.optString("character").orEmpty()
                }
                val epCount = if (isTv) p.optInt("total_episode_count", 0) else 0
                if (cast.none { it.id == id }) {
                    cast += TitleInfoPerson(
                        id = id,
                        name = name,
                        role = role,
                        profilePath = p.optString("profile_path").takeIf { it.isNotBlank() && it != "null" },
                        order = p.optInt("order", i),
                        episodeCount = epCount
                    )
                }
            }
        }

        val networks = mutableListOf<TitleInfoCompany>()
        if (isTv) {
            obj.optJSONArray("networks")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val c = arr.optJSONObject(i) ?: continue
                    val id = c.optInt("id", 0)
                    val name = c.optString("name").trim()
                    if (id > 0 && name.isNotEmpty() && networks.none { it.id == id }) {
                        networks += TitleInfoCompany(
                            id = id,
                            name = name,
                            logoPath = c.optString("logo_path").takeIf { it.isNotBlank() && it != "null" },
                            isNetwork = true
                        )
                    }
                }
            }
        }

        val studios = mutableListOf<TitleInfoCompany>()
        obj.optJSONArray("production_companies")?.let { arr ->
            for (i in 0 until arr.length()) {
                val c = arr.optJSONObject(i) ?: continue
                val id = c.optInt("id", 0)
                val name = c.optString("name").trim()
                if (id > 0 && name.isNotEmpty() && studios.none { it.id == id }) {
                    studios += TitleInfoCompany(
                        id = id,
                        name = name,
                        logoPath = c.optString("logo_path").takeIf { it.isNotBlank() && it != "null" },
                        isNetwork = false
                    )
                }
            }
        }

        val ageRating = if (isTv) {
            TitleInfoDetails.resolveTvAgeRating(obj.optJSONObject("content_ratings")?.optJSONArray("results"))
        } else {
            TitleInfoDetails.resolveMovieAgeRating(obj.optJSONObject("release_dates")?.optJSONArray("results"))
        }

        val imdbId = obj.optJSONObject("external_ids")?.optString("imdb_id")
            ?.takeIf { it.isNotBlank() && it != "null" }
            ?: obj.optString("imdb_id").takeIf { it.isNotBlank() && it != "null" }

        val watchProvidersFlatrate = mutableListOf<String>()
        val wpResults = obj.optJSONObject("watch/providers")?.optJSONObject("results")
        val wpRegion = wpResults?.optJSONObject("UA") ?: wpResults?.optJSONObject("US")
        wpRegion?.optJSONArray("flatrate")?.let { arr ->
            for (i in 0 until arr.length()) {
                val pName = arr.optJSONObject(i)?.optString("provider_name")?.trim().orEmpty()
                if (pName.isNotEmpty() && !watchProvidersFlatrate.contains(pName)) {
                    watchProvidersFlatrate += pName
                }
            }
        }

        val isEnded = if (isTv) {
            val st = status?.lowercase().orEmpty()
            st == "ended" || st == "canceled" || st == "cancelled"
        } else {
            true
        }
        val ttlMs = if (isEnded && watchProvidersFlatrate.isEmpty()) {
            TitleInfoConstants.TTL_ENDED_OR_MOVIE_MS
        } else {
            TitleInfoConstants.TTL_ONGOING_MS
        }

        TitleInfoDetails(
            tmdbId = tmdbId,
            mediaType = if (isTv) "tv" else "movie",
            originalLanguage = originalLanguage,
            genreIds = genreIds,
            status = status,
            firstAirDate = firstAirDate,
            releaseDate = releaseDate,
            runtimeMinutes = runtimeMinutes,
            episodeRunTimeMinutes = episodeRunTimeMinutes,
            airedSeasonsCount = airedSeasonsCount,
            directors = directors,
            creators = creators,
            cast = cast,
            networks = networks,
            studios = studios,
            ageRating = ageRating,
            imdbId = imdbId,
            watchProvidersFlatrate = watchProvidersFlatrate,
            fetchedAtMs = System.currentTimeMillis(),
            ttlMs = ttlMs,
            isEnded = isEnded
        )
    }

    /**
     * Fetches a person's filmography via `/person/{id}/combined_credits`, deduplicating,
     * filtering out self/talk-show appearances, and prioritizing major roles over one-off episodes.
     */
    suspend fun fetchPersonCredits(
        personId: Int,
        apiKey: String
    ): List<TmdbSearchResult> = withContext(Dispatchers.IO) {
        val obj = executeGetWithBackoff(
            path = "/person/$personId/combined_credits",
            params = mapOf("language" to "uk-UA"),
            apiKey = apiKey
        )
        data class RankedCredit(val item: TmdbSearchResult, val score: Double)
        val byId = linkedMapOf<String, RankedCredit>()
        val talkShowGenres = setOf(10767, 10763, 10764) // Talk, News, Reality
        val selfRegex = Regex("""\b(self|himself|herself|themselves|host|narrator|guest)\b""", RegexOption.IGNORE_CASE)

        fun consider(entry: JSONObject, isCast: Boolean) {
            val id = entry.optInt("id", 0)
            if (id <= 0) return
            val mType = entry.optString("media_type").lowercase()
            if (mType != "movie" && mType != "tv") return
            val character = entry.optString("character").trim()
            val gIds = mutableListOf<Int>()
            entry.optJSONArray("genre_ids")?.let { g ->
                for (k in 0 until g.length()) gIds += g.optInt(k)
            }
            if (isCast && (selfRegex.containsMatchIn(character) || (gIds.any { it in talkShowGenres } && entry.optInt("episode_count", 1) <= 2))) {
                return
            }
            val title = extractTitle(entry, mType)
            if (title.isBlank()) return
            val origTitle = extractOriginalTitle(entry, mType)
            val epCount = if (mType == "tv") entry.optInt("episode_count", 0) else 0
            val order = entry.optInt("order", 99)
            val popularity = entry.optDouble("popularity", 0.0)
            val voteCount = entry.optInt("vote_count", 0)
            val isMajorCrew = !isCast && entry.optString("job").let {
                it.equals("Director", ignoreCase = true) ||
                    it.equals("Creator", ignoreCase = true) ||
                    it.equals("Screenplay", ignoreCase = true) ||
                    it.equals("Writer", ignoreCase = true)
            }
            val score = (if (isMajorCrew) 500.0 else 0.0) +
                (if (isCast && order < 5) 200.0 else if (isCast && order < 12) 80.0 else 0.0) +
                minOf(epCount, 30) * 6.0 +
                ln((voteCount + 1).toDouble()) * 25.0 +
                popularity * 0.5

            val dateStr = if (mType == "tv") entry.optString("first_air_date") else entry.optString("release_date")
            val parsedItem = TmdbSearchResult(
                tmdbId = id,
                mediaType = mType,
                title = title,
                originalTitle = origTitle,
                overview = entry.optString("overview").trim(),
                posterPath = entry.optString("poster_path").takeIf { it.isNotBlank() && it != "null" },
                year = dateStr.take(4).toIntOrNull(),
                firstAirDate = dateStr.takeIf { it.isNotBlank() },
                voteAverage = entry.optDouble("vote_average", 0.0).takeIf { it > 0.0 },
                genreIds = gIds,
                popularity = popularity,
                voteCount = voteCount,
                originalLanguage = entry.optString("original_language", "")
            )
            val key = parsedItem.compositeId
            val existing = byId[key]
            if (existing == null || score > existing.score) {
                byId[key] = RankedCredit(parsedItem, score)
            }
        }

        obj.optJSONArray("cast")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { consider(it, isCast = true) }
        }
        obj.optJSONArray("crew")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { consider(it, isCast = false) }
        }

        byId.values.sortedByDescending { it.score }.map { it.item }.take(40)
    }

    suspend fun discoverByNetwork(
        networkId: Int,
        apiKey: String
    ): List<TmdbSearchResult> = withContext(Dispatchers.IO) {
        val obj = executeGetWithBackoff(
            path = "/discover/tv",
            params = mapOf(
                "language" to "uk-UA",
                "with_networks" to networkId.toString(),
                "sort_by" to "popularity.desc"
            ),
            apiKey = apiKey
        )
        parseSearchResults(obj.optJSONArray("results"), forcedMediaType = "tv")
    }

    suspend fun discoverByStudio(
        companyId: Int,
        apiKey: String
    ): List<TmdbSearchResult> = withContext(Dispatchers.IO) {
        val obj = executeGetWithBackoff(
            path = "/discover/movie",
            params = mapOf(
                "language" to "uk-UA",
                "with_companies" to companyId.toString(),
                "sort_by" to "popularity.desc"
            ),
            apiKey = apiKey
        )
        parseSearchResults(obj.optJSONArray("results"), forcedMediaType = "movie")
    }
}
