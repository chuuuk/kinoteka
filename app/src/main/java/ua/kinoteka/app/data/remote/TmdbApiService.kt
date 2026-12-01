package ua.kinoteka.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
import ua.kinoteka.app.data.model.TmdbSearchResult
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.Formatters
import ua.kinoteka.app.util.LogSource
import java.util.Locale
import kotlin.math.ln

class TmdbApiService(private val client: OkHttpClient) {

    companion object {
        private const val BASE_URL = "https://api.themoviedb.org/3"
        private const val IMAGE_BASE = "https://image.tmdb.org/t/p/w500"
    }

    private fun executeGet(path: String, params: Map<String, String>, apiKey: String): JSONObject {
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
                AppLogger.error(LogSource.TMDB, "HTTP ${response.code} на $path")
                throw IllegalStateException(
                    when (response.code) {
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
                        merged[key] = existing.copy(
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
                        // Prefer Ukrainian localized display fields when uk-UA pass arrives after en-US
                        val preferUkTitle = item.title.takeIf { it.isNotBlank() } ?: existing.title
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
        return score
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

        val params = mutableMapOf(
            "query" to trimmed,
            "language" to "uk-UA",
            "include_adult" to "false"
        )
        if (year != null) {
            val yearKey = if (normalizedType == "tv") "first_air_date_year" else "year"
            params[yearKey] = year.toString()
        }

        AppLogger.info(LogSource.TMDB, "Пошук $normalizedType: \"$trimmed\" (${year ?: "будь-який рік"})")
        var json = executeGet(endpoint, params, apiKey)
        var results = parseSearchResults(json.optJSONArray("results"), forcedMediaType = normalizedType)

        // Fallback without year constraint if strict year returned empty
        if (results.isEmpty() && year != null) {
            params.remove("year")
            params.remove("first_air_date_year")
            json = executeGet(endpoint, params, apiKey)
            results = parseSearchResults(json.optJSONArray("results"), forcedMediaType = normalizedType)
        }

        results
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
            "external_ids,videos,release_dates"
        } else {
            "external_ids,videos"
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

        // Fallback to en-US for missing title, poster, trailer, or to fetch English overview for Gemini translation (NEVER displayed as English)
        if (titleUk.isBlank() || overviewUk.isBlank() || trailerKey == null || posterPath == null) {
            runCatching {
                AppLogger.info(LogSource.TMDB, "Fallback en-US для $normalizedType/$tmdbId")
                val enJson = executeGet(
                    path = path,
                    params = mapOf(
                        "language" to "en-US",
                        "append_to_response" to "videos"
                    ),
                    apiKey = apiKey
                )
                if (titleUk.isBlank()) titleUk = extractTitle(enJson, normalizedType)
                if (overviewUk.isBlank()) {
                    overviewEn = enJson.optString("overview", "").trim().takeIf { it.isNotBlank() }
                }
                if (posterPath == null) {
                    posterPath = enJson.optString("poster_path", "").takeIf { it.isNotBlank() && it != "null" }
                }
                if (trailerKey == null) {
                    trailerKey = pickBestTrailerKey(enJson.optJSONObject("videos")?.optJSONArray("results"))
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

        val belongsToCol = ukJson.optJSONObject("belongs_to_collection")
        val collectionId = belongsToCol?.optInt("id", -1)?.takeIf { it > 0 }
        val collectionName = belongsToCol?.optString("name", "")?.trim()?.takeIf { it.isNotBlank() }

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
            digitalReleaseDate = digitalDate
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
                val cname = col.optString("name", "").trim()
                cid to cname
            }.getOrNull()
        }

    suspend fun searchCollections(query: String, apiKey: String): List<TmdbCollectionSearchResult> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@withContext emptyList()
            runCatching {
                val json = executeGet(
                    path = "/search/collection",
                    params = mapOf(
                        "query" to trimmed,
                        "language" to "uk-UA",
                        "include_adult" to "false"
                    ),
                    apiKey = apiKey
                )
                val arr = json.optJSONArray("results") ?: return@runCatching emptyList()
                val out = mutableListOf<TmdbCollectionSearchResult>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optInt("id", -1)
                    val name = obj.optString("name", "").trim()
                    if (id <= 0 || name.isBlank()) continue
                    val poster = obj.optString("poster_path", "").takeIf { it.isNotBlank() && it != "null" }
                    out.add(
                        TmdbCollectionSearchResult(
                            collectionId = id,
                            name = name,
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
            val json = executeGet(
                path = "/collection/$collectionId",
                params = mapOf("language" to "uk-UA"),
                apiKey = apiKey
            )
            val name = json.optString("name", "").trim().ifBlank { "Колекція #$collectionId" }
            val overview = json.optString("overview", "").trim()
            val posterPath = json.optString("poster_path", "").takeIf { it.isNotBlank() && it != "null" }
            val parts = parseSearchResults(json.optJSONArray("parts"), forcedMediaType = "movie")
                .sortedWith(compareBy<TmdbSearchResult> { it.year ?: Int.MAX_VALUE }.thenBy { it.tmdbId })

            TmdbCollectionDetails(
                collectionId = collectionId,
                name = name,
                overview = overview,
                posterUrl = posterPath?.let { "$IMAGE_BASE$it" },
                parts = parts
            )
        }

    suspend fun discoverMedia(query: TmdbDiscoverQuery, apiKey: String): List<TmdbSearchResult> =
        withContext(Dispatchers.IO) {
            val wantMovies = query.categories.isEmpty() ||
                query.categories.contains(MediaCategory.MOVIE) ||
                query.categories.contains(MediaCategory.CARTOON)
            val wantTv = query.categories.isEmpty() ||
                query.categories.contains(MediaCategory.TV) ||
                query.categories.contains(MediaCategory.CARTOON)
            val onlyCartoon = query.categories == setOf(MediaCategory.CARTOON)

            val combined = mutableListOf<TmdbSearchResult>()

            if (wantMovies) {
                val params = buildDiscoverParams(
                    mediaType = "movie",
                    query = query,
                    forceCartoonGenre = onlyCartoon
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

            val deduped = combined.distinctBy { it.compositeId }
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
                    voteAverage = vote,
                    genreIds = gIds,
                    popularity = popularity,
                    voteCount = voteCount,
                    originCountries = origins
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
}
