package ua.kinoteka.app.data.model

data class TmdbSearchResult(
    val tmdbId: Int,
    val mediaType: String, // "movie" or "tv"
    val title: String,
    val originalTitle: String,
    val overview: String,
    val posterPath: String?,
    val year: Int?,
    val voteAverage: Double?,
    val genreIds: List<Int>,
    val englishTitle: String = "",
    val popularity: Double = 0.0,
    val voteCount: Int = 0,
    val originCountries: List<String> = emptyList()
) {
    val compositeId: String get() = "${mediaType}_$tmdbId"
    val posterUrl: String? get() = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }
    val category: MediaCategory get() = MediaCategory.resolve(mediaType, genreIds)
}

data class ParsedSearchQuery(
    val rawQuery: String,
    val cleanQuery: String,
    val extractedYear: Int?
)

object SearchQueryParser {
    private val standaloneYearRegex = Regex("""(?<!\d)\(?((?:19|20)\d{2})\)?(?!\d)""")
    private val nonWordRegex = Regex("""[^\p{L}\p{N}\s]+""")
    private val multiSpaceRegex = Regex("""\s+""")

    /**
     * Extracts a standalone 4-digit year (1900..2099) from queries like "it 1990", "воно 1990",
     * or "dune (2021)" while leaving pure year titles like "1917" or "2012" intact.
     */
    fun parse(raw: String): ParsedSearchQuery {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return ParsedSearchQuery(rawQuery = "", cleanQuery = "", extractedYear = null)
        }
        val matches = standaloneYearRegex.findAll(trimmed).toList()
        if (matches.isEmpty()) {
            return ParsedSearchQuery(rawQuery = trimmed, cleanQuery = trimmed, extractedYear = null)
        }
        // Prefer the last standalone year token (e.g. "Blade Runner 2049 2017" -> year 2017, title "Blade Runner 2049")
        val lastMatch = matches.last()
        val yearCandidate = lastMatch.groupValues[1].toIntOrNull()
        val stripped = trimmed.removeRange(lastMatch.range)
            .replace(multiSpaceRegex, " ")
            .trim()
            .trim(',', '-', ':', '·', '•')
            .trim()
        return if (yearCandidate != null && stripped.isNotBlank()) {
            ParsedSearchQuery(rawQuery = trimmed, cleanQuery = stripped, extractedYear = yearCandidate)
        } else {
            ParsedSearchQuery(rawQuery = trimmed, cleanQuery = trimmed, extractedYear = null)
        }
    }

    fun normalize(text: String): String =
        text.lowercase()
            .replace('’', '\'')
            .replace('`', '\'')
            .replace(nonWordRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
}

data class TmdbDetailedItem(
    val tmdbId: Int,
    val mediaType: String,
    val titleUk: String,
    val originalTitle: String,
    val overviewUk: String,
    val overviewEn: String?,
    val posterUrl: String?,
    val year: Int?,
    val imdbId: String?,
    val tmdbRating: Double?,
    val genres: List<String>,
    val genreIds: List<Int>,
    val countries: List<String>,
    val runtimeMinutes: Int?,
    val seasonsCount: Int?,
    val trailerKey: String?,
    val collectionId: Int? = null,
    val collectionName: String? = null,
    val theatricalReleaseDate: String? = null,
    val digitalReleaseDate: String? = null
)

data class TmdbCollectionSearchResult(
    val collectionId: Int,
    val name: String,
    val overview: String,
    val posterPath: String?
) {
    val posterUrl: String? get() = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }
}

data class TmdbCollectionDetails(
    val collectionId: Int,
    val name: String,
    val overview: String,
    val posterUrl: String?,
    val parts: List<TmdbSearchResult>
)

data class TmdbDiscoverQuery(
    val categories: Set<MediaCategory> = emptySet(),
    val genreId: Int? = null,
    val year: Int? = null,
    val minRating: Double? = null,
    val originCountryIso: String? = null,
    val sortField: SortField = SortField.IMDB,
    val sortDirection: SortDirection = SortDirection.DESC
)

data class GeminiExtractionResult(
    val title: String,
    val originalTitle: String? = null,
    val altTitle: String? = null,
    val year: Int? = null,
    val type: String? = null // "movie" or "tv" or null
)

data class BulkImportItem(
    val query: String,
    val year: Int?,
    val type: String, // "movie" or "tv"
    val status: String, // "watchlist", "watched", "rewatch"
    val lists: List<String>
)

data class BulkImportProgress(
    val current: Int,
    val total: Int,
    val currentTitle: String,
    val importedCount: Int,
    val skippedCount: Int,
    val notFoundCount: Int
)

data class BulkImportSummary(
    val total: Int,
    val importedCount: Int,
    val skippedCount: Int,
    val notFoundItems: List<String>
)

data class GeminiFillSummary(
    val addedTitles: List<String>,
    val updatedExistingTitles: List<String>,
    val notFoundTitles: List<String>
)

data class GeminiRecommendationItem(
    val libraryId: String? = null,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val mediaType: String = "movie", // "movie" or "tv"
    val reason: String = "",
    val episodes: String? = null
) {
    val stableKey: String
        get() = libraryId?.takeIf { it.isNotBlank() }
            ?: "${mediaType}_${title.trim().lowercase()}_${year ?: 0}"
}

data class UnifiedRecommendationsRaw(
    val fromLibrary: List<GeminiRecommendationItem> = emptyList(),
    val fromImdb: List<GeminiRecommendationItem> = emptyList()
)

data class ResolvedExternalRecommendation(
    val item: GeminiRecommendationItem,
    val tmdb: TmdbSearchResult
)

data class UnifiedRecommendationsResolved(
    val fromLibrary: List<GeminiRecommendationItem> = emptyList(),
    val fromImdb: List<ResolvedExternalRecommendation> = emptyList()
)

data class PlotSearchMatch(
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val mediaType: String = "movie",
    val matchReason: String = ""
)

data class ResolvedPlotMatch(
    val match: PlotSearchMatch,
    val libraryFilmId: String? = null,
    val tmdbResult: TmdbSearchResult? = null
) {
    val stableKey: String
        get() = libraryFilmId ?: tmdbResult?.compositeId
            ?: "${match.mediaType}_${match.title.trim().lowercase()}_${match.year ?: 0}"
}

enum class TasteVerdict(val apiValue: String, val defaultLabelUk: String) {
    RECOMMEND("recommend", "Рекомендую"),
    MIXED("mixed", "Під настрій"),
    NOT_RECOMMEND("not_recommend", "Не рекомендую");

    companion object {
        fun fromApi(raw: String): TasteVerdict = when (raw.trim().lowercase()) {
            "recommend", "recommended", "yes" -> RECOMMEND
            "not_recommend", "not_recommended", "skip", "no" -> NOT_RECOMMEND
            else -> MIXED
        }
    }
}

data class TasteEvaluationResult(
    val verdict: TasteVerdict,
    val verdictLabel: String,
    val reasons: List<String>
)

enum class SpecialEpisodeTheme(val labelUk: String, val sortOrder: Int) {
    CHRISTMAS_NEW_YEAR("Різдвяні / новорічні", 0),
    HALLOWEEN("Геловін", 1),
    OTHER("Інші спецвипуски", 2)
}

data class SpecialEpisodeItem(
    val tvTmdbId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val originalTitle: String = "",
    val overview: String,
    val airDate: String? = null,
    val runtimeMinutes: Int? = null,
    val theme: SpecialEpisodeTheme = SpecialEpisodeTheme.OTHER,
    val isAiEnriched: Boolean = false
) {
    val stableKey: String get() = "${tvTmdbId}_S${seasonNumber}E${episodeNumber}"

    /**
     * User-facing subtitle that NEVER shows "Сезон 0":
     * - Ukrainian: "Спецвипуск #4 • 2023 • 55 хв"
     * - English:   "Special #4 • 2023 • 55 min"
     */
    fun formatSubtitle(appLanguage: String = "uk"): String {
        val isEn = appLanguage.equals("en", ignoreCase = true)
        val parts = mutableListOf<String>()
        parts.add(if (isEn) "Special #$episodeNumber" else "Спецвипуск #$episodeNumber")
        airDate?.take(4)?.takeIf { it.length == 4 && it.all(Char::isDigit) }?.let { parts.add(it) }
        runtimeMinutes?.takeIf { it > 0 }?.let { mins ->
            parts.add(if (isEn) "$mins min" else "$mins хв")
        }
        return parts.joinToString(" • ")
    }
}

data class SimilarFilmItem(
    val tmdbResult: TmdbSearchResult,
    val reasonUk: String
) {
    val compositeId: String get() = tmdbResult.compositeId
}
