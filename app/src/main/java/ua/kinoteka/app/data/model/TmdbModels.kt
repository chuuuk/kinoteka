package ua.kinoteka.app.data.model

data class TmdbSearchResult(
    val tmdbId: Int,
    val mediaType: String, // "movie" or "tv"
    val title: String,
    val originalTitle: String,
    val overview: String,
    val posterPath: String?,
    val year: Int?,
    val firstAirDate: String? = null,
    val voteAverage: Double?,
    val genreIds: List<Int>,
    val englishTitle: String = "",
    val popularity: Double = 0.0,
    val voteCount: Int = 0,
    val originCountries: List<String> = emptyList(),
    val originalLanguage: String = ""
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

    /**
     * Converts text to normalized phonetic Latin representation to enable bidirectional
     * Cyrillic <-> Latin matching for names (e.g. "нолан" <-> "Nolan", "спілберг" <-> "Spielberg",
     * "тарантіно" <-> "Tarantino", "кубрик" <-> "Kubrick").
     */
    fun toPhoneticLatin(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        val sb = StringBuilder()
        for (ch in lower) {
            when (ch) {
                'а' -> sb.append('a')
                'б' -> sb.append('b')
                'в' -> sb.append('v')
                'г', 'ґ' -> sb.append('g')
                'д' -> sb.append('d')
                'е', 'э' -> sb.append('e')
                'є' -> sb.append("ye")
                'ж' -> sb.append("zh")
                'з' -> sb.append('z')
                'и', 'ы' -> sb.append('y')
                'і' -> sb.append('i')
                'ї' -> sb.append("yi")
                'й' -> sb.append('y')
                'к' -> sb.append('k')
                'л' -> sb.append('l')
                'м' -> sb.append('m')
                'н' -> sb.append('n')
                'о', 'ё' -> sb.append('o')
                'п' -> sb.append('p')
                'р' -> sb.append('r')
                'с' -> sb.append('s')
                'т' -> sb.append('t')
                'у' -> sb.append('u')
                'ф' -> sb.append('f')
                'х' -> sb.append("kh")
                'ц' -> sb.append("ts")
                'ч' -> sb.append("ch")
                'ш' -> sb.append("sh")
                'щ' -> sb.append("shch")
                'ь', 'ъ', '\'', '`', '’' -> {}
                'ю' -> sb.append("yu")
                'я' -> sb.append("ya")
                else -> sb.append(ch)
            }
        }
        val rawLatin = sb.toString()
        val normalized = normalize(rawLatin)
        return normalized
            .replace("ph", "f")
            .replace("ck", "k")
            .replace("tch", "ch")
            .replace("sch", "sh")
            .replace("kh", "h")
            .replace("ie", "i")
            .replace("ee", "i")
            .replace("c", "k")
            .replace("w", "v")
            .replace("y", "i")
            .replace(multiSpaceRegex, " ")
            .trim()
    }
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
    val digitalReleaseDate: String? = null,
    val director: String? = null
)

data class TmdbEpisodeInfo(
    val tmdbId: Int,
    val seriesTmdbId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val name: String,
    val originalName: String,
    val overview: String,
    val airDate: String?,
    val voteAverage: Double?,
    val voteCount: Int,
    val runtimeMinutes: Int?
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
    val type: String? = null, // "movie" or "tv" or null
    val country: String? = null,
    val cast: List<String> = emptyList()
)

data class BulkImportItem(
    val query: String,
    val year: Int?,
    val country: String? = null,
    val type: String, // "movie" or "tv"
    val status: String, // "watchlist", "watched", "rewatch"
    val lists: List<String>,
    val show: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val title: String? = null,
    val originalTitle: String? = null,
    val imdbId: String? = null,
    val includeExcluded: Boolean = false,
    val seriesYear: Int? = null,
    val episodeTitle: String? = null,
    val airDate: String? = null,
    val rowIndex: Int = -1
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
    val notFoundItems: List<String>,
    val excludedItems: List<String> = emptyList(),
    val duplicateItems: List<String> = emptyList(),
    val ambiguousItems: List<String> = emptyList(),
    val invalidItems: List<String> = emptyList(),
    val failedItems: List<String> = emptyList(),
    val reasonCounts: Map<String, Int> = emptyMap(),
    val statusCounts: Map<BulkImportStatus, Int> = emptyMap(),
    val diagnostics: List<BulkImportRowDiagnostic> = emptyList()
) {
    val excludedCount: Int
        get() = excludedItems.size
    val ambiguousCount: Int
        get() = ambiguousItems.size
    val invalidCount: Int
        get() = invalidItems.size
    val failedCount: Int
        get() = failedItems.size
    val statusSum: Int
        get() = statusCounts.values.sum()
}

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

enum class SpecialEpisodeCategory(val labelUk: String, val sortOrder: Int) {
    ALL("Усі", 0),
    CHRISTMAS_NEW_YEAR("Різдвяні / Новорічні", 1),
    HALLOWEEN("Геловін", 2),
    OTHER_HOLIDAYS("Інші свята", 3),
    SPECIALS("Спецвипуски", 4);

    val shortHolidayLabel: String?
        get() = when (this) {
            CHRISTMAS_NEW_YEAR -> "Різдво"
            HALLOWEEN -> "Геловін"
            OTHER_HOLIDAYS -> "Свято"
            ALL, SPECIALS -> null
        }
}

typealias SpecialEpisodeTheme = SpecialEpisodeCategory

data class SpecialEpisodeItem(
    val tvTmdbId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val originalTitle: String = "",
    val overview: String = "",
    val airDate: String? = null,
    val runtimeMinutes: Int? = null,
    val category: SpecialEpisodeCategory = SpecialEpisodeCategory.SPECIALS,
    val isShortClip: Boolean = false,
    val isAiEnriched: Boolean = false
) {
    val stableKey: String get() = "${tvTmdbId}_S${seasonNumber}E${episodeNumber}"

    val theme: SpecialEpisodeCategory get() = category

    /**
     * Formatting per requirements:
     * Regular season: `Сезон {s} • Серія {e} • {year}`
     * Season 0 special: `Сезон 0 • Серія {e} • {year} • {runtime}`
     */
    fun formatSubtitle(appLanguage: String = "uk"): String {
        val parts = mutableListOf<String>()
        if (seasonNumber > 0) {
            parts.add("Сезон $seasonNumber • Серія $episodeNumber")
        } else {
            parts.add("Сезон 0 • Серія $episodeNumber")
        }
        airDate?.take(4)?.takeIf { it.length == 4 && it.all(Char::isDigit) }?.let { parts.add(it) }
        runtimeMinutes?.takeIf { it > 0 }?.let { mins ->
            parts.add("$mins хв")
        }
        return parts.joinToString(" • ")
    }
}

/**
 * AI-discovered themed/holiday episode from regular TV series seasons (separate from TMDB Season 0).
 * Persisted directly inside the series document in Room (`themedEpisodesJson`) and Firestore (`themedEpisodes`).
 */
data class ThemedEpisodeItem(
    val seasonNumber: Int,
    val episodeNumber: Int,
    val titleUk: String,
    val originalTitle: String = "",
    val year: Int? = null,
    val reasonUk: String = "",
    val themeLabel: String = "",
    val isWatched: Boolean = false
) {
    val stableKey: String
        get() = "S${seasonNumber}E${episodeNumber}"

    val codeLabel: String
        get() = "Сезон $seasonNumber • Серія $episodeNumber"

    val ukEpisodeLabel: String
        get() = "Сезон $seasonNumber • Серія $episodeNumber"
}

object ThemedEpisodeSerializer {
    fun toJson(items: List<ThemedEpisodeItem>): String {
        val arr = org.json.JSONArray()
        items.forEach { ep ->
            val obj = org.json.JSONObject().apply {
                put("seasonNumber", ep.seasonNumber)
                put("episodeNumber", ep.episodeNumber)
                put("titleUk", ep.titleUk)
                put("originalTitle", ep.originalTitle)
                if (ep.year != null) put("year", ep.year)
                put("reasonUk", ep.reasonUk)
                put("themeLabel", ep.themeLabel)
                put("isWatched", ep.isWatched)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<ThemedEpisodeItem> {
        if (raw.isNullOrBlank() || raw.trim() == "[]") return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            val result = mutableListOf<ThemedEpisodeItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val s = obj.optInt("seasonNumber", 0)
                val e = obj.optInt("episodeNumber", 0)
                if (s <= 0 || e <= 0) continue
                val titleUk = obj.optString("titleUk", "").trim()
                val orig = obj.optString("originalTitle", "").trim()
                if (titleUk.isBlank() && orig.isBlank()) continue
                val year = obj.optInt("year", 0).takeIf { it in 1920..2100 }
                result.add(
                    ThemedEpisodeItem(
                        seasonNumber = s,
                        episodeNumber = e,
                        titleUk = titleUk.ifBlank { orig },
                        originalTitle = orig,
                        year = year,
                        reasonUk = obj.optString("reasonUk", "").trim(),
                        themeLabel = obj.optString("themeLabel", "").trim(),
                        isWatched = obj.optBoolean("isWatched", false)
                    )
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    fun toFirestoreList(items: List<ThemedEpisodeItem>): List<Map<String, Any?>> =
        items.map { ep ->
            hashMapOf<String, Any?>(
                "seasonNumber" to ep.seasonNumber,
                "episodeNumber" to ep.episodeNumber,
                "titleUk" to ep.titleUk,
                "originalTitle" to ep.originalTitle,
                "year" to ep.year,
                "reasonUk" to ep.reasonUk,
                "themeLabel" to ep.themeLabel,
                "isWatched" to ep.isWatched
            )
        }

    fun fromFirestoreList(raw: Any?): List<ThemedEpisodeItem> {
        val list = raw as? List<*> ?: return emptyList()
        val result = mutableListOf<ThemedEpisodeItem>()
        list.forEach { entry ->
            val map = entry as? Map<*, *> ?: return@forEach
            val s = (map["seasonNumber"] as? Number)?.toInt() ?: 0
            val e = (map["episodeNumber"] as? Number)?.toInt() ?: 0
            if (s <= 0 || e <= 0) return@forEach
            val titleUk = (map["titleUk"] as? String)?.trim().orEmpty()
            val orig = (map["originalTitle"] as? String)?.trim().orEmpty()
            if (titleUk.isBlank() && orig.isBlank()) return@forEach
            val year = (map["year"] as? Number)?.toInt()?.takeIf { it in 1920..2100 }
            val reasonUk = (map["reasonUk"] as? String)?.trim().orEmpty()
            val themeLabel = (map["themeLabel"] as? String)?.trim().orEmpty()
            val isWatched = (map["isWatched"] as? Boolean) ?: false
            result.add(
                ThemedEpisodeItem(
                    seasonNumber = s,
                    episodeNumber = e,
                    titleUk = titleUk.ifBlank { orig },
                    originalTitle = orig,
                    year = year,
                    reasonUk = reasonUk,
                    themeLabel = themeLabel,
                    isWatched = isWatched
                )
            )
        }
        return result
    }
}

/**
 * Reorderable accordion blocks shown on TV series detail cards.
 */
enum class SeriesAccordionBlock(val key: String, val labelUk: String) {
    TITLE_INFO("title_info", "Про фільм / серіал"),
    SEASONS("seasons", "Сезони та серії"),
    SPECIAL_EPISODES("special_episodes", "Святкові й тематичні"),
    SIMILAR("similar", "Схожі");

    companion object {
        val defaultOrder: List<SeriesAccordionBlock> = listOf(
            TITLE_INFO,
            SEASONS,
            SIMILAR
        )

        fun fromKey(key: String?): SeriesAccordionBlock? {
            val clean = key?.trim()?.lowercase() ?: return null
            if (clean == "themed_episodes" || clean == "special_episodes" || clean == "seasons") return SEASONS
            return entries.firstOrNull { it.key.equals(clean, ignoreCase = true) }
        }

        fun normalizeOrder(rawKeys: List<String>): List<SeriesAccordionBlock> {
            val resolved = rawKeys.mapNotNull(::fromKey).distinct().toMutableList()
            defaultOrder.forEach { block ->
                if (!resolved.contains(block)) {
                    if (block == TITLE_INFO) resolved.add(0, block) else resolved.add(block)
                }
            }
            return resolved
        }
    }
}

data class SimilarFilmItem(
    val tmdbResult: TmdbSearchResult,
    val reasonUk: String
) {
    val compositeId: String get() = tmdbResult.compositeId
}
