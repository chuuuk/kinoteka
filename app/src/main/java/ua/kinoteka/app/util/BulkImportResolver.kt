package ua.kinoteka.app.util

import java.util.Locale
import ua.kinoteka.app.data.model.BulkImportItem
import ua.kinoteka.app.data.model.BulkImportReasonCode
import ua.kinoteka.app.data.model.BulkImportStatus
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

/**
 * Detailed resolution outcome for one row. The pipeline uses this (instead of the
 * nullable [resolveTarget]) so ambiguity, missing seasons/episodes and metadata
 * conflicts propagate a closed reason code instead of collapsing into "not found".
 */
data class BulkImportItemResolution(
    val status: BulkImportStatus,
    val reasonCode: BulkImportReasonCode?,
    val stage: String,
    val detail: String,
    val target: ResolvedBulkImportTarget? = null,
    val candidates: List<TmdbSearchResult> = emptyList(),
    val seriesTmdbId: Int? = null,
    val provisionalKey: String? = null,
    val rowIndex: Int = -1,
    val throwable: Throwable? = null
)

private fun resolvedResolution(
    target: ResolvedBulkImportTarget,
    provisionalKey: String?,
    rowIndex: Int
) = BulkImportItemResolution(
    status = BulkImportStatus.IMPORTED,
    reasonCode = null,
    stage = "resolve",
    detail = "Розв'язано",
    target = target,
    seriesTmdbId = if (target.seasonNumber == null) target.tmdbId else null,
    provisionalKey = provisionalKey,
    rowIndex = rowIndex
)

private fun notFoundResolution(
    reason: BulkImportReasonCode,
    stage: String,
    detail: String,
    candidates: List<TmdbSearchResult> = emptyList(),
    seriesTmdbId: Int? = null,
    provisionalKey: String? = null,
    rowIndex: Int = -1
) = BulkImportItemResolution(
    status = BulkImportStatus.NOT_FOUND,
    reasonCode = reason,
    stage = stage,
    detail = detail,
    candidates = candidates,
    seriesTmdbId = seriesTmdbId,
    provisionalKey = provisionalKey,
    rowIndex = rowIndex
)

private fun ambiguousResolution(
    reason: BulkImportReasonCode,
    stage: String,
    detail: String,
    candidates: List<TmdbSearchResult>,
    seriesTmdbId: Int? = null,
    provisionalKey: String? = null,
    rowIndex: Int = -1
) = BulkImportItemResolution(
    status = BulkImportStatus.NEEDS_REVIEW,
    reasonCode = reason,
    stage = stage,
    detail = detail,
    candidates = candidates,
    seriesTmdbId = seriesTmdbId,
    provisionalKey = provisionalKey,
    rowIndex = rowIndex
)

private fun failedResolution(
    reason: BulkImportReasonCode,
    stage: String,
    detail: String,
    throwable: Throwable? = null,
    provisionalKey: String? = null,
    rowIndex: Int = -1
) = BulkImportItemResolution(
    status = BulkImportStatus.FAILED,
    reasonCode = reason,
    stage = stage,
    detail = detail,
    provisionalKey = provisionalKey,
    rowIndex = rowIndex,
    throwable = throwable
)

private sealed interface EntityLookup {
    data class Found(
        val tmdbId: Int,
        val mediaType: String,
        val imdbId: String?,
        val details: TmdbDetailedItem,
        val candidates: List<TmdbSearchResult>
    ) : EntityLookup {
        val canonicalKey: String
            get() = if (mediaType.equals("tv", ignoreCase = true)) {
                canonicalSeriesKey(imdbId, tmdbId)
            } else {
                canonicalMovieKey(imdbId, tmdbId)
            }
    }

    data class Ambiguous(
        val candidates: List<TmdbSearchResult>,
        val detail: String
    ) : EntityLookup

    data class Missing(
        val candidates: List<TmdbSearchResult>,
        val detail: String
    ) : EntityLookup
}

private sealed interface EpisodeLookup {
    data class Found(val episode: TmdbEpisodeInfo) : EpisodeLookup
    data class Ambiguous(
        val reason: BulkImportReasonCode,
        val detail: String,
        val candidates: List<TmdbEpisodeInfo>
    ) : EpisodeLookup
    data class Missing(
        val reason: BulkImportReasonCode,
        val detail: String,
        val seasonEpisodes: List<TmdbEpisodeInfo>
    ) : EpisodeLookup
}

class BulkImportResolver(
    private val lookup: BulkImportLookup,
    private val cache: BulkImportLookupCache = BulkImportLookupCache(),
    private val apiKey: String,
    private val settings: BulkImportImportSettings = BulkImportImportSettings()
) {

    suspend fun resolveTarget(item: BulkImportItem): ResolvedBulkImportTarget? =
        resolveTargetDetailed(item).target

    suspend fun resolveTargetDetailed(item: BulkImportItem): BulkImportItemResolution {
        val rowIndex = item.rowIndex
        return if (item.type.equals("tv", ignoreCase = true)) {
            val parentQuery = (item.originalTitle?.takeIf { it.isNotBlank() }
                ?: item.show?.takeIf { it.isNotBlank() }
                ?: item.query).trim()
            val imdbId = ImdbKeyNormalizer.normalize(item.imdbId)
            val parentYear = item.seriesYear ?: item.year
            val country = item.country?.trim()?.takeIf { it.isNotEmpty() }

            when (val series = resolveSeriesDetailed(
                hint = parentQuery,
                imdbId = imdbId,
                year = parentYear,
                country = country,
                originalTitleHint = item.originalTitle,
                includeExcluded = item.includeExcluded
            )) {
                is EntityLookup.Ambiguous -> ambiguousResolution(
                    reason = BulkImportReasonCode.AMBIGUOUS_CANDIDATES,
                    stage = "show_lookup",
                    detail = series.detail,
                    candidates = series.candidates,
                    provisionalKey = null,
                    rowIndex = rowIndex
                )
                is EntityLookup.Missing -> notFoundResolution(
                    reason = BulkImportReasonCode.SHOW_NOT_FOUND,
                    stage = "show_lookup",
                    detail = series.detail,
                    candidates = series.candidates,
                    provisionalKey = null,
                    rowIndex = rowIndex
                )
                is EntityLookup.Found -> resolveSeriesItem(series, item, rowIndex)
            }
        } else {
            val imdbId = ImdbKeyNormalizer.normalize(item.imdbId)
            val country = item.country?.trim()?.takeIf { it.isNotEmpty() }
            when (val movie = resolveMovieDetailed(
                hint = item.query,
                imdbId = imdbId,
                year = item.year,
                country = country,
                originalTitleHint = item.originalTitle,
                includeExcluded = item.includeExcluded
            )) {
                is EntityLookup.Ambiguous -> ambiguousResolution(
                    reason = BulkImportReasonCode.AMBIGUOUS_CANDIDATES,
                    stage = "show_lookup",
                    detail = movie.detail,
                    candidates = movie.candidates,
                    provisionalKey = null,
                    rowIndex = rowIndex
                )
                is EntityLookup.Missing -> notFoundResolution(
                    reason = BulkImportReasonCode.SHOW_NOT_FOUND,
                    stage = "show_lookup",
                    detail = movie.detail,
                    candidates = movie.candidates,
                    provisionalKey = null,
                    rowIndex = rowIndex
                )
                is EntityLookup.Found -> resolvedResolution(
                    target = ResolvedBulkImportTarget(
                        tmdbId = movie.tmdbId,
                        mediaType = movie.mediaType,
                        imdbId = movie.imdbId,
                        details = movie.details,
                        canonicalKey = movie.canonicalKey
                    ),
                    provisionalKey = null,
                    rowIndex = rowIndex
                )
            }
        }
    }

    /**
     * Resolves a series group ONCE and returns a per-row outcome, so ambiguous parents
     * or missing episodes are attributed to every affected row with its own reason.
     */
    suspend fun resolveSeriesGroupDetailed(
        group: BulkImportSeriesGroup
    ): List<BulkImportItemResolution> {
        val lookupHint = group.originalTitle?.takeIf { it.isNotBlank() } ?: group.parentQuery
        val series = resolveSeriesDetailed(
            hint = lookupHint,
            imdbId = group.imdbId,
            year = group.seriesStartYear,
            country = group.preferredCountryIso,
            originalTitleHint = group.originalTitle,
            includeExcluded = group.items.any { it.item.includeExcluded }
        )

        return group.items.map { prepared ->
            val item = prepared.item
            val rowIndex = item.rowIndex
            when (series) {
                is EntityLookup.Ambiguous -> ambiguousResolution(
                    reason = BulkImportReasonCode.AMBIGUOUS_CANDIDATES,
                    stage = "show_lookup",
                    detail = series.detail,
                    candidates = series.candidates,
                    provisionalKey = prepared.provisionalKey,
                    rowIndex = rowIndex
                ).copy(provisionalKey = prepared.provisionalKey, rowIndex = rowIndex)

                is EntityLookup.Missing -> notFoundResolution(
                    reason = BulkImportReasonCode.SHOW_NOT_FOUND,
                    stage = "show_lookup",
                    detail = series.detail,
                    candidates = series.candidates,
                    provisionalKey = prepared.provisionalKey,
                    rowIndex = rowIndex
                )

                is EntityLookup.Found -> {
                    val seriesTarget = ResolvedBulkImportTarget(
                        tmdbId = series.tmdbId,
                        mediaType = "tv",
                        imdbId = series.imdbId,
                        details = series.details,
                        canonicalKey = series.canonicalKey
                    )
                    val isEpisode = item.season != null && (item.episode != null || item.episodeTitle != null || item.airDate != null)
                    if (!isEpisode) {
                        resolvedResolution(seriesTarget, prepared.provisionalKey, rowIndex)
                    } else {
                        val episodeResolution = resolveEpisodeDetailed(
                            series = series,
                            seasonNumber = item.season!!,
                            episodeNumber = item.episode,
                            episodeTitle = item.episodeTitle,
                            airDate = item.airDate
                        )
                        when (episodeResolution) {
                            is EpisodeLookup.Found -> resolvedResolution(
                                target = ResolvedBulkImportTarget(
                                    tmdbId = series.tmdbId,
                                    mediaType = "tv",
                                    imdbId = series.imdbId,
                                    details = series.details,
                                    canonicalKey = canonicalEpisodeKey(
                                        series.tmdbId,
                                        item.season!!,
                                        item.episode ?: episodeResolution.episode.episodeNumber
                                    ),
                                    seasonNumber = item.season,
                                    episodeNumber = item.episode ?: episodeResolution.episode.episodeNumber,
                                    episode = episodeResolution.episode
                                ),
                                provisionalKey = prepared.provisionalKey,
                                rowIndex = rowIndex
                            )

                            is EpisodeLookup.Ambiguous -> ambiguousResolution(
                                reason = episodeResolution.reason,
                                stage = "episode_lookup",
                                detail = episodeResolution.detail,
                                candidates = episodeResolution.candidates.map { ep ->
                                    TmdbSearchResult(
                                        tmdbId = ep.tmdbId,
                                        mediaType = "tv",
                                        title = ep.name,
                                        originalTitle = ep.originalName,
                                        overview = ep.overview,
                                        posterPath = null,
                                        year = ep.airDate?.take(4)?.toIntOrNull(),
                                        firstAirDate = ep.airDate,
                                        voteAverage = ep.voteAverage ?: 0.0,
                                        genreIds = emptyList(),
                                        originCountries = emptyList()
                                    )
                                },
                                seriesTmdbId = series.tmdbId,
                                provisionalKey = prepared.provisionalKey,
                                rowIndex = rowIndex
                            )

                            is EpisodeLookup.Missing -> notFoundResolution(
                                reason = episodeResolution.reason,
                                stage = "episode_lookup",
                                detail = episodeResolution.detail,
                                seriesTmdbId = series.tmdbId,
                                provisionalKey = prepared.provisionalKey,
                                rowIndex = rowIndex
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Legacy API: returns the resolved target or null. Ambiguity and missing rows
     * return null; use [resolveTargetDetailed] for the reason code.
     */
    suspend fun resolveSeriesGroup(
        group: BulkImportSeriesGroup
    ): List<Pair<PreparedBulkImportItem, ResolvedBulkImportTarget?>> {
        val resolutions = resolveSeriesGroupDetailed(group)
        val byKey = resolutions.associateBy { it.provisionalKey }
        return group.items.map { prepared ->
            prepared to byKey[prepared.provisionalKey]?.target
        }
    }

    private suspend fun resolveSeriesItem(
        series: EntityLookup.Found,
        item: BulkImportItem,
        rowIndex: Int
    ): BulkImportItemResolution {
        val isEpisode = item.season != null && (item.episode != null || item.episodeTitle != null || item.airDate != null)
        if (!isEpisode) {
            return resolvedResolution(
                target = ResolvedBulkImportTarget(
                    tmdbId = series.tmdbId,
                    mediaType = "tv",
                    imdbId = series.imdbId,
                    details = series.details,
                    canonicalKey = series.canonicalKey
                ),
                provisionalKey = null,
                rowIndex = rowIndex
            )
        }
        return when (val episode = resolveEpisodeDetailed(
            series = series,
            seasonNumber = item.season!!,
            episodeNumber = item.episode,
            episodeTitle = item.episodeTitle,
            airDate = item.airDate
        )) {
            is EpisodeLookup.Found -> resolvedResolution(
                target = ResolvedBulkImportTarget(
                    tmdbId = series.tmdbId,
                    mediaType = "tv",
                    imdbId = series.imdbId,
                    details = series.details,
                    canonicalKey = canonicalEpisodeKey(
                        series.tmdbId,
                        item.season!!,
                        item.episode ?: episode.episode.episodeNumber
                    ),
                    seasonNumber = item.season,
                    episodeNumber = item.episode ?: episode.episode.episodeNumber,
                    episode = episode.episode
                ),
                provisionalKey = null,
                rowIndex = rowIndex
            )

            is EpisodeLookup.Ambiguous -> ambiguousResolution(
                reason = episode.reason,
                stage = "episode_lookup",
                detail = episode.detail,
                candidates = episode.candidates.map { ep ->
                    TmdbSearchResult(
                        tmdbId = ep.tmdbId,
                        mediaType = "tv",
                        title = ep.name,
                        originalTitle = ep.originalName,
                        overview = ep.overview,
                        posterPath = null,
                        year = ep.airDate?.take(4)?.toIntOrNull(),
                        firstAirDate = ep.airDate,
                        voteAverage = ep.voteAverage ?: 0.0,
                        genreIds = emptyList(),
                        originCountries = emptyList()
                    )
                },
                seriesTmdbId = series.tmdbId,
                provisionalKey = null,
                rowIndex = rowIndex
            )

            is EpisodeLookup.Missing -> notFoundResolution(
                reason = episode.reason,
                stage = "episode_lookup",
                detail = episode.detail,
                seriesTmdbId = series.tmdbId,
                provisionalKey = null,
                rowIndex = rowIndex
            )
        }
    }

    private suspend fun resolveSeriesDetailed(
        hint: String,
        imdbId: String?,
        year: Int?,
        country: String?,
        originalTitleHint: String?,
        includeExcluded: Boolean
    ): EntityLookup {
        if (imdbId != null) {
            val found = cache.findByImdb(imdbId) { lookup.findByImdbId(imdbId, apiKey) }
            if (found != null && found.mediaType.equals("tv", ignoreCase = true)) {
                val details = cache.details(found.compositeId) {
                    lookup.fetchDetails(found.tmdbId, "tv", apiKey)
                }
                val resolvedImdb = ImdbKeyNormalizer.normalize(details.imdbId) ?: imdbId
                return EntityLookup.Found(
                    tmdbId = found.tmdbId,
                    mediaType = "tv",
                    imdbId = resolvedImdb,
                    details = details,
                    candidates = listOf(found)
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
                if (hits.isNotEmpty()) {
                    candidates = hits
                    break
                } else {
                    AppLogger.info(LogSource.TMDB, "BulkImport: пошук серіалу \"$searchHint\" (рік=${attemptYear ?: "будь-який"}, країна=${country ?: "будь-яка"}) не дав результатів")
                }
            }
            if (candidates.isNotEmpty()) break
        }

        if (candidates.isEmpty()) {
            return EntityLookup.Missing(
                emptyList(),
                "Немає кандидатів серіалу для \"$hint\" (рік=${year ?: "будь-який"}, країна=${country ?: "будь-яка"})"
            )
        }

        val filtered = candidates.filter { strictMatch(it, originalTitleHint, year, country) }
        if (filtered.isEmpty()) {
            return EntityLookup.Missing(
                emptyList(),
                "Немає кандидатів серіалу для \"$hint\" після суворої фільтрації"
            )
        }
        val searchCandidates = filtered
        val ranked = rankCandidatesWithScores(
            candidates = searchCandidates,
            query = hint,
            year = year,
            mediaType = "tv",
            preferredCountryIso = country ?: settings.preferredCountryIso,
            originalTitleHint = originalTitleHint,
            includeExcluded = includeExcluded
        )
        val tvRanked = ranked.filter { it.first.mediaType.equals("tv", ignoreCase = true) }
        if (tvRanked.isEmpty()) {
            return EntityLookup.Missing(
                searchCandidates,
                "Кандидати знайдені, але жоден не є серіалом"
            )
        }

        val bestPair = tvRanked.first()
        val best = bestPair.first
        val topScore = bestPair.second
        val secondPair = tvRanked.getOrNull(1)
        val secondScore = secondPair?.second ?: 0.0

        val normQuery = normalizeImportText(hint)
        val normOrigHint = normalizeImportText(originalTitleHint)
        val bestTitle = normalizeImportText(best.title)
        val bestOrig = normalizeImportText(best.originalTitle)
        val hasExactTitle = (normQuery.isNotEmpty() && (bestTitle == normQuery || bestOrig == normQuery)) ||
            (normOrigHint.isNotEmpty() && (bestTitle == normOrigHint || bestOrig == normOrigHint))
        val hasClearMargin = secondPair == null || (topScore - secondScore >= 15.0)
        val isAutoSelectable = imdbId != null || (hasExactTitle && topScore >= 60.0 && hasClearMargin)

        if (!isAutoSelectable || (secondPair != null && isAmbiguous(best, secondPair.first, topScore, secondScore, imdbId))) {
            return EntityLookup.Ambiguous(
                tvRanked.take(5).map { it.first },
                buildString {
                    append("Потрібна перевірка для \"$hint\" (немає точного збігу або чіткого відриву релевантності): ")
                    tvRanked.take(5).forEach { (candidate, score) ->
                        append(candidate.tmdbId).append("('").append(candidate.title).append("', ").append(score.toInt()).append(") ")
                    }
                }
            )
        }

        val details = cache.details(best.compositeId) { lookup.fetchDetails(best.tmdbId, "tv", apiKey) }
        val resolvedImdb = ImdbKeyNormalizer.normalize(details.imdbId) ?: imdbId
        return EntityLookup.Found(
            tmdbId = best.tmdbId,
            mediaType = "tv",
            imdbId = resolvedImdb,
            details = details,
            candidates = tvRanked.take(5).map { it.first }
        )
    }

    private suspend fun resolveMovieDetailed(
        hint: String,
        imdbId: String?,
        year: Int?,
        country: String?,
        originalTitleHint: String?,
        includeExcluded: Boolean
    ): EntityLookup {
        if (imdbId != null) {
            val found = cache.findByImdb(imdbId) { lookup.findByImdbId(imdbId, apiKey) }
            if (found != null && found.mediaType.equals("movie", ignoreCase = true)) {
                if (!strictMatch(found, originalTitleHint, null, null)) {
                    return EntityLookup.Missing(
                        listOf(found),
                        "Фільм за IMDb не відповідає запиту \"$hint\""
                    )
                }
                val details = cache.details(found.compositeId) {
                    lookup.fetchDetails(found.tmdbId, "movie", apiKey)
                }
                val resolvedImdb = ImdbKeyNormalizer.normalize(details.imdbId) ?: imdbId
                return EntityLookup.Found(
                    tmdbId = found.tmdbId,
                    mediaType = "movie",
                    imdbId = resolvedImdb,
                    details = details,
                    candidates = listOf(found)
                )
            }
        }

        val searchKey = "search_movie|${normalizeImportText(hint)}|${year ?: -1}|${country ?: ""}"
        var candidates = cache.search(searchKey) { lookup.search(hint, "movie", year, apiKey) }
            .filter { strictMatch(it, originalTitleHint, year, country) }
        if (candidates.isEmpty() && year != null) {
            val fallbackKey = "search_movie|${normalizeImportText(hint)}|-1|${country ?: ""}"
            candidates = cache.search(fallbackKey) { lookup.search(hint, "movie", null, apiKey) }
                .filter { strictMatch(it, originalTitleHint, null, country) }
        }
        if (candidates.isEmpty()) {
            return EntityLookup.Missing(
                emptyList(),
                "Немає кандидатів фільму для \"$hint\" (рік=${year ?: "будь-який"}, країна=${country ?: "будь-яка"})"
            )
        }

        val ranked = rankCandidatesWithScores(
            candidates = candidates,
            query = hint,
            year = year,
            mediaType = "movie",
            preferredCountryIso = country ?: settings.preferredCountryIso,
            originalTitleHint = originalTitleHint,
            includeExcluded = includeExcluded
        )
        val bestPair = ranked.first()
        val best = bestPair.first
        val topScore = bestPair.second
        val secondPair = ranked.getOrNull(1)
        val secondScore = secondPair?.second ?: 0.0

        val normQuery = normalizeImportText(hint)
        val normOrigHint = normalizeImportText(originalTitleHint)
        val bestTitle = normalizeImportText(best.title)
        val bestOrig = normalizeImportText(best.originalTitle)
        val hasExactTitle = (normQuery.isNotEmpty() && (bestTitle == normQuery || bestOrig == normQuery)) ||
            (normOrigHint.isNotEmpty() && (bestTitle == normOrigHint || bestOrig == normOrigHint))
        val hasClearMargin = secondPair == null || (topScore - secondScore >= 15.0)
        val isAutoSelectable = imdbId != null || (hasExactTitle && topScore >= 60.0 && hasClearMargin)

        if (!isAutoSelectable || (secondPair != null && isAmbiguous(best, secondPair.first, topScore, secondScore, imdbId))) {
            return EntityLookup.Ambiguous(
                ranked.take(5).map { it.first },
                buildString {
                    append("Потрібна перевірка для фільму \"$hint\": ")
                    ranked.take(5).forEach { (candidate, score) ->
                        append(candidate.tmdbId).append("('").append(candidate.title).append("', ").append(score.toInt()).append(") ")
                    }
                }
            )
        }

        val details = cache.details(best.compositeId) { lookup.fetchDetails(best.tmdbId, "movie", apiKey) }
        val resolvedImdb = ImdbKeyNormalizer.normalize(details.imdbId) ?: imdbId
        return EntityLookup.Found(
            tmdbId = best.tmdbId,
            mediaType = "movie",
            imdbId = resolvedImdb,
            details = details,
            candidates = ranked.take(5).map { it.first }
        )
    }

    private fun strictMatch(c: TmdbSearchResult, original: String?, year: Int?, country: String?): Boolean {
        val normTitle = normalizeImportText(c.title)
        val normOrig = normalizeImportText(c.originalTitle)
        val normQuery = normalizeImportText(original)
        val origins = c.originCountries.map { it.trim().uppercase(Locale.US) }.toSet()
        val normCountry = country?.trim()?.uppercase(Locale.US)?.takeIf { it.length == 2 && it.all(Char::isLetter) }

        if (normQuery.isNotEmpty()) {
            if (normTitle != normQuery && !normTitle.contains(normQuery)
                && normOrig != normQuery && !normOrig.contains(normQuery)
            ) {
                return false
            }
        }
        if (year != null) {
            val candYear = c.firstAirDate?.take(4)?.toIntOrNull() ?: c.year
            if (candYear != null && kotlin.math.abs(candYear - year) > 1) return false
        }
        if (normCountry != null && origins.isNotEmpty() && !(normCountry in origins)) return false
        return true
    }

    private suspend fun resolveEpisodeDetailed(
        series: EntityLookup.Found,
        seasonNumber: Int,
        episodeNumber: Int?,
        episodeTitle: String?,
        airDate: String?
    ): EpisodeLookup {
        val seasonEpisodesList = cache.seasonEpisodes("season_${series.tmdbId}_S${seasonNumber}") {
            lookup.fetchSeasonEpisodes(series.tmdbId, seasonNumber, apiKey)
        }

        if (seasonNumber == 0 && seasonEpisodesList.isEmpty()) {
            return EpisodeLookup.Missing(
                BulkImportReasonCode.SEASON_MISSING_IN_TMDB,
                buildString {
                    append("Сезон S").append(seasonNumber).append(" не знайдено в TMDB")
                },
                seasonEpisodesList
            )
        }

        // 1. air_date (+-1 day) — first for season 0 specials
        if (seasonNumber == 0 && airDate?.isNotBlank() == true) {
            val airDateMatches = seasonEpisodesList.filter { ep ->
                ep.airDate?.isNotBlank() == true && datesWithinOneDay(ep.airDate!!, airDate!!)
            }
            if (airDateMatches.isNotEmpty()) {
                if (airDateMatches.size == 1) {
                    return EpisodeLookup.Found(airDateMatches.first())
                }
                val disambiguated = disambiguateSeason0Candidates(airDateMatches, episodeTitle)
                if (disambiguated != null) return EpisodeLookup.Found(disambiguated)
                return EpisodeLookup.Ambiguous(
                    BulkImportReasonCode.SEASON_0_AMBIGUOUS_MATCH,
                    buildString {
                        append("Кілька спецвипусків S0 з датою ").append(airDate!!)
                        append(": ")
                        append(airDateMatches.joinToString(", ") { "E${it.episodeNumber}" })
                    },
                    airDateMatches
                )
            }
        }

        // 2. normalized episode_title (local/original/en-US)
        if (episodeTitle?.isNotBlank() == true) {
            val titleMatches = seasonEpisodesList.filter { matchesEpisodeTitle(it, episodeTitle!!) }
            if (titleMatches.isNotEmpty()) {
                if (titleMatches.size == 1) {
                    val conflict = metadataConflict(titleMatches.first(), episodeTitle, airDate)
                    if (conflict != null) {
                        return EpisodeLookup.Missing(
                            BulkImportReasonCode.EPISODE_METADATA_CONFLICT,
                            conflict,
                            seasonEpisodesList
                        )
                    }
                    return EpisodeLookup.Found(titleMatches.first())
                }
                val disambiguated = disambiguateSeason0Candidates(titleMatches, episodeTitle)
                if (disambiguated != null) return EpisodeLookup.Found(disambiguated)
                return EpisodeLookup.Ambiguous(
                    BulkImportReasonCode.SEASON_0_AMBIGUOUS_MATCH,
                    buildString {
                        append("Кілька епізодів сезону S").append(seasonNumber)
                        append(" збігаються з назвою '$episodeTitle': ")
                        append(titleMatches.joinToString(", ") { "E${it.episodeNumber}" })
                    },
                    titleMatches
                )
            }
        }

        // 3. episode hint
        if (episodeNumber != null && episodeNumber > 0) {
            val matched = seasonEpisodesList.firstOrNull { it.episodeNumber == episodeNumber }
                ?: cache.episode("episode_${series.tmdbId}_S${seasonNumber}E${episodeNumber}") {
                    lookup.fetchEpisode(series.tmdbId, seasonNumber, episodeNumber, apiKey)
                }
                ?: return EpisodeLookup.Missing(
                    BulkImportReasonCode.EPISODE_MISSING_IN_SEASON,
                    buildString {
                        append("Сезон S").append(seasonNumber).append("E").append(episodeNumber)
                        append(" не знайдено в серіалі ${series.tmdbId}")
                    },
                    seasonEpisodesList
                )

            val conflictDetails = metadataConflict(matched, episodeTitle, airDate)
            if (conflictDetails != null) {
                return EpisodeLookup.Missing(
                    BulkImportReasonCode.EPISODE_METADATA_CONFLICT,
                    conflictDetails,
                    seasonEpisodesList
                )
            }
            return EpisodeLookup.Found(matched)
        }

        // Not found after checking season 0
        return EpisodeLookup.Missing(
            BulkImportReasonCode.EPISODE_MISSING_IN_SEASON,
            buildString {
                append("Епізод не знайдено в сезоні S").append(seasonNumber)
            },
            seasonEpisodesList
        )
    }

    private fun metadataConflict(
        episode: TmdbEpisodeInfo,
        episodeTitle: String?,
        airDate: String?
    ): String? {
        if (!episodeTitle.isNullOrBlank() && !matchesEpisodeTitle(episode, episodeTitle)) {
            return "Назва епізоду '$episodeTitle' не збігається з TMDB ('${episode.name}')"
        }
        if (airDate != null && airDate.isNotBlank() && episode.airDate != null && episode.airDate != airDate) {
            return "Дата виходу $airDate не збігається з TMDB ('${episode.airDate}')"
        }
        return null
    }

    private fun matchesEpisodeTitle(episode: TmdbEpisodeInfo, wanted: String): Boolean {
        val normWanted = normalizeImportText(wanted)
        if (normWanted.isEmpty()) return false
        val name = normalizeImportText(episode.name)
        val original = normalizeImportText(episode.originalName)
        if (name.isBlank() && original.isBlank()) return false
        return (name.isNotBlank() && (name == normWanted || name.contains(normWanted) || normWanted.contains(name))) ||
            (original.isNotBlank() && (original == normWanted || original.contains(normWanted) || normWanted.contains(original)))
    }

    private fun datesWithinOneDay(date1: String, date2: String): Boolean {
        val d1 = parseIsoDate(date1) ?: return false
        val d2 = parseIsoDate(date2) ?: return false
        return kotlin.math.abs(d1 - d2) <= 86400000L
    }

    private fun parseIsoDate(date: String): Long? {
        try {
            return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                .parse(date)?.time
        } catch (_: Exception) {
            return null
        }
    }

    /**
     * Overview keyword overlap as a candidate-ranking/review hint only — never auto-selects on
     * overview alone. Returns the single best candidate when one clearly outranks the rest by
     * shared keywords between [episodeTitle] and the candidate's overview; otherwise null so the
     * caller emits needs_review.
     */
    private fun disambiguateSeason0Candidates(
        candidates: List<TmdbEpisodeInfo>,
        episodeTitle: String?
    ): TmdbEpisodeInfo? {
        if (candidates.size <= 1) return null
        val titleWords = normalizeImportText(episodeTitle)
            .split(" ").filter { it.isNotEmpty() }.toSet()
        if (titleWords.isEmpty()) return null

        val scored = candidates.map { ep ->
            val overviewWords = normalizeImportText(ep.overview)
                .split(" ").filter { it.isNotEmpty() }.toSet()
            ep to titleWords.intersect(overviewWords).size
        }
        val maxScore = scored.maxByOrNull { it.second }?.second ?: 0
        val winners = scored.filter { it.second == maxScore }
        return if (winners.size == 1 && maxScore > 0) winners.first().first else null
    }

    private fun isAmbiguous(
        top: TmdbSearchResult,
        second: TmdbSearchResult,
        topScore: Double,
        secondScore: Double,
        imdbId: String?
    ): Boolean {
        if (top.tmdbId == second.tmdbId) return false
        if (imdbId != null) return false
        if (kotlin.math.abs(topScore - secondScore) > 5.0) return false
        val topTitle = normalizeImportText(top.title)
        val secondTitle = normalizeImportText(second.title)
        val sameTitle = topTitle == secondTitle ||
            topTitle.contains(secondTitle) || secondTitle.contains(topTitle)
        val topOriginal = normalizeImportText(top.originalTitle)
        val secondOriginal = normalizeImportText(second.originalTitle)
        val sameOriginal = topOriginal == secondOriginal ||
            topOriginal.contains(secondOriginal) || secondOriginal.contains(topOriginal)
        val sameYear = top.year == null && second.year == null || top.year == second.year
        val topCountries = top.originCountries.map { it.trim().uppercase(Locale.US) }.toSet()
        val secondCountries = second.originCountries.map { it.trim().uppercase(Locale.US) }.toSet()
        val sameCountry = topCountries.isEmpty() || secondCountries.isEmpty() ||
            topCountries.any { it in secondCountries }
        return sameTitle && sameOriginal && sameYear && sameCountry
    }
}

private fun rankCandidatesWithScores(
    candidates: List<TmdbSearchResult>,
    query: String,
    year: Int?,
    mediaType: String,
    preferredCountryIso: String?,
    originalTitleHint: String?,
    includeExcluded: Boolean
): List<Pair<TmdbSearchResult, Double>> {
    val cleanQuery = ua.kinoteka.app.data.model.SearchQueryParser.parse(query).cleanQuery.ifBlank { query }
    return candidates
        .map { candidate ->
            candidate to candidateScore(
                candidate = candidate,
                cleanQuery = cleanQuery,
                year = year,
                preferredCountryIso = preferredCountryIso,
                originalTitleHint = originalTitleHint,
                includeExcluded = includeExcluded,
                firstAirDate = candidate.firstAirDate
            )
        }
        .sortedWith(
            compareByDescending<Pair<TmdbSearchResult, Double>> { it.second }
                .thenByDescending { it.first.voteCount }
                .thenBy { it.first.tmdbId }
        )
}