package ua.kinoteka.app.util

import ua.kinoteka.app.data.model.BulkImportItem
import ua.kinoteka.app.data.model.TmdbDetailedItem
import ua.kinoteka.app.data.model.TmdbEpisodeInfo
import ua.kinoteka.app.data.model.TmdbSearchResult

interface BulkImportLookup {
    suspend fun search(query: String, mediaType: String, year: Int?, apiKey: String): List<TmdbSearchResult>
    suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult?
    suspend fun fetchDetails(tmdbId: Int, mediaType: String, apiKey: String): TmdbDetailedItem
    suspend fun fetchEpisode(
        seriesTmdbId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
        apiKey: String
    ): TmdbEpisodeInfo?

    suspend fun fetchSeasonEpisodes(
        seriesTmdbId: Int,
        seasonNumber: Int,
        apiKey: String
    ): List<TmdbEpisodeInfo>
}

data class ResolvedBulkImportTarget(
    val tmdbId: Int,
    val mediaType: String,
    val imdbId: String?,
    val details: TmdbDetailedItem,
    val canonicalKey: String,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episode: TmdbEpisodeInfo? = null
)

class BulkImportResolver(
    private val lookup: BulkImportLookup,
    private val cache: BulkImportLookupCache = BulkImportLookupCache(),
    private val apiKey: String,
    private val settings: BulkImportImportSettings = BulkImportImportSettings()
) {

    suspend fun resolveTarget(item: BulkImportItem): ResolvedBulkImportTarget? {
        val isTv = item.type.equals("tv", ignoreCase = true)
        val parentQuery = (item.originalTitle?.takeIf { it.isNotBlank() }
            ?: item.show?.takeIf { it.isNotBlank() }
            ?: item.query).trim()
        val imdbId = ImdbKeyNormalizer.normalize(item.imdbId)
        val parentYear = item.seriesYear
            ?: if (item.season != null && item.episode != null) null else item.year
        val country = item.country?.trim()?.takeIf { it.isNotEmpty() }

        return if (isTv) {
            val series = resolveSeries(
                hint = parentQuery,
                imdbId = imdbId,
                year = parentYear,
                country = country,
                originalTitleHint = item.originalTitle,
                includeExcluded = item.includeExcluded
            ) ?: return null
            if (item.season != null && item.episode != null) {
                val season = item.season
                val episode = item.episode
                val episodeInfo = resolveEpisode(series, season, episode) ?: return null
                ResolvedBulkImportTarget(
                    tmdbId = series.tmdbId,
                    mediaType = "tv",
                    imdbId = series.imdbId,
                    details = series.details,
                    canonicalKey = canonicalEpisodeKey(series.tmdbId, season, episode),
                    seasonNumber = season,
                    episodeNumber = episode,
                    episode = episodeInfo
                )
            } else {
                ResolvedBulkImportTarget(
                    tmdbId = series.tmdbId,
                    mediaType = "tv",
                    imdbId = series.imdbId,
                    details = series.details,
                    canonicalKey = series.canonicalKey
                )
            }
        } else {
            resolveMovie(
                hint = item.query,
                imdbId = imdbId,
                year = item.year,
                country = country,
                originalTitleHint = item.originalTitle,
                includeExcluded = item.includeExcluded
            )
        }
    }

    /**
     * Resolves a canonical parent TV series ONCE per group so episode entries never trigger
     * duplicate TMDB show searches with conflicting episode years.
     */
    suspend fun resolveSeriesGroup(group: BulkImportSeriesGroup): List<Pair<PreparedBulkImportItem, ResolvedBulkImportTarget?>> {
        val lookupHint = group.originalTitle?.takeIf { it.isNotBlank() } ?: group.parentQuery
        val series = resolveSeries(
            hint = lookupHint,
            imdbId = group.imdbId,
            year = group.seriesStartYear,
            country = group.preferredCountryIso,
            originalTitleHint = group.originalTitle,
            includeExcluded = group.items.any { it.item.includeExcluded }
        ) ?: return group.items.map { it to null }

        return group.items.map { prepared ->
            val target = if (prepared.isEpisode) {
                val season = prepared.item.season ?: return@map prepared to null
                val episode = prepared.item.episode ?: return@map prepared to null
                val episodeInfo = resolveEpisode(series, season, episode)
                episodeInfo?.let {
                    ResolvedBulkImportTarget(
                        tmdbId = series.tmdbId,
                        mediaType = "tv",
                        imdbId = series.imdbId,
                        details = series.details,
                        canonicalKey = canonicalEpisodeKey(series.tmdbId, season, episode),
                        seasonNumber = season,
                        episodeNumber = episode,
                        episode = it
                    )
                }
            } else {
                ResolvedBulkImportTarget(
                    tmdbId = series.tmdbId,
                    mediaType = "tv",
                    imdbId = series.imdbId,
                    details = series.details,
                    canonicalKey = series.canonicalKey
                )
            }
            prepared to target
        }
    }

    private suspend fun resolveSeries(
        hint: String,
        imdbId: String?,
        year: Int?,
        country: String? = null,
        originalTitleHint: String? = null,
        includeExcluded: Boolean = false
    ): ResolvedSeries? {
        if (imdbId != null) {
            val found = cache.findByImdb(imdbId) { lookup.findByImdbId(imdbId, apiKey) }
            if (found != null && found.mediaType.equals("tv", ignoreCase = true)) {
                if (!strictMatch(found, originalTitleHint, null, null)) return null
                val details = cache.details(found.compositeId) {
                    lookup.fetchDetails(found.tmdbId, "tv", apiKey)
                }
                val resolvedImdb = ImdbKeyNormalizer.normalize(details.imdbId) ?: imdbId
                return ResolvedSeries(
                    tmdbId = found.tmdbId,
                    imdbId = resolvedImdb,
                    details = details,
                    canonicalKey = canonicalSeriesKey(resolvedImdb, found.tmdbId)
                )
            }
        }

        val candidateHints = buildList {
            add(hint.trim())
            originalTitleHint?.trim()?.takeIf { it.isNotBlank() && !it.equals(hint.trim(), ignoreCase = true) }?.let(::add)
            val strippedParens = hint.replace(Regex("""\s*\([^)]*\)\s*"""), " ").trim()
            if (strippedParens.isNotBlank() && none { it.equals(strippedParens, ignoreCase = true) }) {
                add(strippedParens)
            }
            val parsedClean = ua.kinoteka.app.data.model.SearchQueryParser.parse(hint).cleanQuery.trim()
            if (parsedClean.isNotBlank() && none { it.equals(parsedClean, ignoreCase = true) }) {
                add(parsedClean)
            }
        }

        var candidates: List<TmdbSearchResult> = emptyList()
        for (searchHint in candidateHints) {
            val attempts = if (year != null) listOf<Int?>(year, null) else listOf<Int?>(null)
            for (attemptYear in attempts) {
                val searchKey = "search_tv|${normalizeImportText(searchHint)}|${attemptYear ?: -1}|${country ?: ""}"
                val hits = cache.search(searchKey) { lookup.search(searchHint, "tv", attemptYear, apiKey) }
                    .filter { strictMatch(it, originalTitleHint, year, country) }
                if (hits.isNotEmpty()) {
                    candidates = hits
                    break
                }
            }
            if (candidates.isNotEmpty()) break
        }
        // кілька однаково підхожих варіантів: краще не вгадувати
        if (!originalTitleHint.isNullOrBlank() && candidates.size > 1) return null
        val ranked = rankTmdbCandidates(
            candidates = candidates,
            query = hint,
            year = year,
            mediaType = "tv",
            preferredCountryIso = country ?: settings.preferredCountryIso,
            originalTitleHint = originalTitleHint,
            includeExcluded = includeExcluded
        )
        val best = ranked.firstOrNull { it.mediaType.equals("tv", ignoreCase = true) } ?: return null
        val details = cache.details(best.compositeId) { lookup.fetchDetails(best.tmdbId, "tv", apiKey) }
        val resolvedImdb = ImdbKeyNormalizer.normalize(details.imdbId) ?: imdbId
        return ResolvedSeries(
            tmdbId = best.tmdbId,
            imdbId = resolvedImdb,
            details = details,
            canonicalKey = canonicalSeriesKey(resolvedImdb, best.tmdbId)
        )
    }

    private fun strictMatch(c: TmdbSearchResult, original: String?, year: Int?, country: String?): Boolean {
        val wanted = normalizeImportText(original)
        if (wanted.isEmpty()) return true
        if (listOf(c.originalTitle, c.title, c.englishTitle).none { normalizeImportText(it) == wanted }) return false
        if (year != null && c.year != year) return false
        val iso = country?.trim().orEmpty()
        return iso.length != 2 || c.originCountries.isEmpty() ||
            c.originCountries.any { it.equals(iso, ignoreCase = true) }
    }

    private suspend fun resolveEpisode(
        series: ResolvedSeries,
        seasonNumber: Int,
        episodeNumber: Int
    ): TmdbEpisodeInfo? {
        val key = "episode_${series.tmdbId}_S${seasonNumber}E${episodeNumber}"
        return cache.episode(key) { lookup.fetchEpisode(series.tmdbId, seasonNumber, episodeNumber, apiKey) }
            ?: cache.seasonEpisodes("season_${series.tmdbId}_S${seasonNumber}") {
                lookup.fetchSeasonEpisodes(series.tmdbId, seasonNumber, apiKey)
            }.firstOrNull { it.episodeNumber == episodeNumber }
    }

    private suspend fun resolveMovie(
        hint: String,
        imdbId: String?,
        year: Int?,
        country: String? = null,
        originalTitleHint: String? = null,
        includeExcluded: Boolean = false
    ): ResolvedBulkImportTarget? {
        if (imdbId != null) {
            val found = cache.findByImdb(imdbId) { lookup.findByImdbId(imdbId, apiKey) }
            if (found != null && found.mediaType.equals("movie", ignoreCase = true)) {
                if (!strictMatch(found, originalTitleHint, null, null)) return null
                val details = cache.details(found.compositeId) {
                    lookup.fetchDetails(found.tmdbId, "movie", apiKey)
                }
                val resolvedImdb = ImdbKeyNormalizer.normalize(details.imdbId) ?: imdbId
                return ResolvedBulkImportTarget(
                    tmdbId = found.tmdbId,
                    mediaType = "movie",
                    imdbId = resolvedImdb,
                    details = details,
                    canonicalKey = canonicalMovieKey(resolvedImdb, found.tmdbId)
                )
            }
        }

        val searchKey = "search_movie|${normalizeImportText(hint)}|${year ?: -1}|${country ?: ""}"
        val candidates = cache.search(searchKey) { lookup.search(hint, "movie", year, apiKey) }
            .filter { strictMatch(it, originalTitleHint, year, country) }
        if (!originalTitleHint.isNullOrBlank() && candidates.size > 1) return null
        val ranked = rankTmdbCandidates(
            candidates = candidates,
            query = hint,
            year = year,
            mediaType = "movie",
            preferredCountryIso = country ?: settings.preferredCountryIso,
            originalTitleHint = originalTitleHint,
            includeExcluded = includeExcluded
        )
        val best = ranked.firstOrNull() ?: return null
        val details = cache.details(best.compositeId) { lookup.fetchDetails(best.tmdbId, "movie", apiKey) }
        val resolvedImdb = ImdbKeyNormalizer.normalize(details.imdbId) ?: imdbId
        return ResolvedBulkImportTarget(
            tmdbId = best.tmdbId,
            mediaType = "movie",
            imdbId = resolvedImdb,
            details = details,
            canonicalKey = canonicalMovieKey(resolvedImdb, best.tmdbId)
        )
    }

    private data class ResolvedSeries(
        val tmdbId: Int,
        val imdbId: String?,
        val details: TmdbDetailedItem,
        val canonicalKey: String
    )
}