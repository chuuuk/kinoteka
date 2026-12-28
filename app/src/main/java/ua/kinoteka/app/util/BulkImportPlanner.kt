package ua.kinoteka.app.util

import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.BulkImportItem
import ua.kinoteka.app.data.model.TmdbSearchResult
import ua.kinoteka.app.data.model.SearchQueryParser
import java.util.Locale
import kotlin.math.ln
import kotlin.math.min

data class BulkImportImportSettings(
    val preferredCountryIso: String? = null,
    val excludeExcludedByDefault: Boolean = true
)

data class PreparedBulkImportItem(
    val item: BulkImportItem,
    val parentQuery: String,
    val isEpisode: Boolean,
    val parentLookupKey: String,
    val provisionalKey: String,
    val excluded: Boolean = false,
    val exclusionReason: String? = null,
    val duplicate: Boolean = false
)

data class BulkImportPlan(
    val items: List<PreparedBulkImportItem>,
    val excluded: List<PreparedBulkImportItem>,
    val duplicates: List<PreparedBulkImportItem>
)

/**
 * Series-first group: all TV / episode entries sharing the same canonical parent series
 * are grouped BEFORE TMDB lookup so the parent show is resolved at most once.
 */
data class BulkImportSeriesGroup(
    val groupKey: String,
    val parentQuery: String,
    val originalTitle: String?,
    val imdbId: String?,
    val preferredCountryIso: String?,
    val seriesStartYear: Int?,
    val items: List<PreparedBulkImportItem>
)

fun groupImportItemsBySeries(plan: BulkImportPlan): List<BulkImportSeriesGroup> {
    val tvItems = plan.items.filter { it.item.type.equals("tv", ignoreCase = true) }
    val grouped = linkedMapOf<String, MutableList<PreparedBulkImportItem>>()
    for (prepared in tvItems) {
        grouped.getOrPut(prepared.parentLookupKey) { mutableListOf() }.add(prepared)
    }
    return grouped.map { (key, members) ->
        val lead = members.firstOrNull { !it.isEpisode } ?: members.first()
        val seriesStartYear = members.firstNotNullOfOrNull { it.item.seriesYear }
            ?: members.firstNotNullOfOrNull { it.item.year }
        val originalTitle = members.firstNotNullOfOrNull { it.item.originalTitle?.takeIf(String::isNotBlank) }
        val imdbId = members.firstNotNullOfOrNull { ImdbKeyNormalizer.normalize(it.item.imdbId) }
        val country = members.firstNotNullOfOrNull { it.item.country?.trim()?.uppercase(Locale.US)?.takeIf { c -> c.length == 2 } }
        BulkImportSeriesGroup(
            groupKey = key,
            parentQuery = lead.parentQuery,
            originalTitle = originalTitle,
            imdbId = imdbId,
            preferredCountryIso = country,
            seriesStartYear = seriesStartYear,
            items = members
        )
    }
}

fun normalizeImportText(text: String?): String {
    if (text.isNullOrBlank()) return ""
    val lower = text.lowercase(Locale.US)
    val cleaned = buildString {
        for (ch in lower) {
            if (ch.isLetterOrDigit()) append(ch) else append(' ')
        }
    }
    return Regex("\\s+").replace(cleaned, " ").trim()
}

fun isExcludedImportTitle(
    title: String?,
    originalTitle: String?,
    includeExcluded: Boolean = false
): String? {
    if (includeExcluded) return null
    val text = normalizeImportText(listOfNotNull(title, originalTitle).joinToString(" "))
    if (text.isEmpty()) return null

    val rules = listOf(
        "спін-оф / спин-оф" to listOf("spin off", "spinoff", "side story", "спін оф", "спин оф"),
        "коментар / audio commentary" to listOf("commentary", "коментар", "кінокоментар"),
        "бонус / extras / за кулісами" to listOf(
            "extras",
            "bonus feature",
            "bonus features",
            "behind the scenes",
            "deleted scene",
            "deleted scenes",
            "featurette",
            "featurettes",
            "promo",
            "promos",
            "trailer",
            "trailers",
            "за кулісами",
            "бонус",
            "вилучені сцени",
            "додатковий матеріал"
        ),
        "документальний" to listOf("documentary", "documentaries", "doc", "документальн")
    )

    for ((reason, needles) in rules) {
        if (needles.any { text.contains(it) }) return reason
    }
    return null
}

fun prepareBulkImport(
    items: List<BulkImportItem>,
    settings: BulkImportImportSettings = BulkImportImportSettings()
): BulkImportPlan {
    val prepared = items.map { item ->
        val parentQuery = (item.show?.takeIf { it.isNotBlank() } ?: item.query).trim()
        val isEpisode = item.season != null && (item.episode != null || item.episodeTitle != null || item.airDate != null)
        val imdbId = ImdbKeyNormalizer.normalize(item.imdbId)
        val normType = if (item.type.equals("tv", ignoreCase = true)) "tv" else "movie"
        val normTitle = normalizeImportText(item.originalTitle?.takeIf { it.isNotBlank() } ?: parentQuery)
        val normCountry = item.country?.trim()?.uppercase(Locale.US)
            ?.takeIf { it.length == 2 && it.all(Char::isLetter) }
            .orEmpty()
        val parentLookupKey = if (imdbId != null) {
            "$normType|$imdbId"
        } else {
            val startYearPart = if (!isEpisode && normCountry.isEmpty() && item.year != null) "|${item.year}" else ""
            "$normType|$normTitle|$normCountry$startYearPart|${item.seriesYear ?: ""}"
        }
        val provisionalKey = buildString {
            append(if (normType == "tv") "tv" else "movie")
            append(':')
            if (imdbId != null) append(imdbId) else append(normalizeImportText(parentQuery))
            if (isEpisode) {
                append(':').append(item.season)
                if (item.episode != null) {
                    append(':').append(item.episode)
                } else if (item.episodeTitle != null) {
                    append(":t").append(normalizeImportText(item.episodeTitle))
                } else {
                    append(":a").append(item.airDate ?: "")
                }
            } else {
                append(':').append(item.year ?: 0)
            }
        }
        val reason = if (settings.excludeExcludedByDefault && !(item.season != null && item.season == 0)) {
            // season == 0 specials are decoupled from spin-off/extras/documentary
            // exclusion filters; they are only excluded by explicit content rules,
            // never by season number alone.
            isExcludedImportTitle(item.query, item.title, item.includeExcluded)
        } else null
        PreparedBulkImportItem(
            item = item,
            parentQuery = parentQuery,
            isEpisode = isEpisode,
            parentLookupKey = parentLookupKey,
            provisionalKey = provisionalKey,
            excluded = reason != null,
            exclusionReason = reason
        )
    }

    val seen = mutableSetOf<String>()
    val unique = mutableListOf<PreparedBulkImportItem>()
    val duplicates = mutableListOf<PreparedBulkImportItem>()
    for (preparedItem in prepared) {
        if (!seen.add(preparedItem.provisionalKey)) {
            duplicates.add(preparedItem.copy(duplicate = true))
        } else {
            unique.add(preparedItem)
        }
    }

    return BulkImportPlan(
        items = unique.filter { !it.excluded },
        excluded = unique.filter { it.excluded },
        duplicates = duplicates
    )
}

private val LOW_PRIORITY_CLONE_TOKENS = listOf(
    "parody", "пародія", "пародия",
    "spin off", "spinoff", "спін оф", "спин оф",
    "special", "specials", "спецвипуск", "спецэпизод",
    "remake", "ремейк", "рімейк",
    "making of", "behind the scenes", "aftershow", "recap"
)

fun candidateScore(
    candidate: TmdbSearchResult,
    cleanQuery: String,
    year: Int?,
    preferredCountryIso: String?,
    originalTitleHint: String? = null,
    includeExcluded: Boolean = false,
    firstAirDate: String? = null
): Double {
    val query = normalizeImportText(cleanQuery)
    val origHint = normalizeImportText(originalTitleHint)
    val title = normalizeImportText(candidate.title)
    val original = normalizeImportText(candidate.originalTitle)
    val originsUpper = candidate.originCountries.map { it.trim().uppercase(Locale.US) }.toSet()
    val origLang = candidate.originalLanguage.trim().lowercase(Locale.US)
    var score = 0.0

    if (query.isNotEmpty()) {
        if (title == query) score += 100.0
        else if (title.startsWith(query)) score += 70.0
        else if (title.contains(query)) score += 40.0

        if (original == query) score += 85.0
        else if (original.contains(query)) score += 30.0
    }

    if (origHint.isNotEmpty()) {
        if (original == origHint) score += 90.0
        else if (original.startsWith(origHint)) score += 50.0
        else if (original.contains(origHint)) score += 25.0
    }

    // Deterministic year scoring over first_air_date proximity (+ explicit year field),
    // with safe fallback when metadata is missing.
    val candidateYear = candidate.year
    val firstAirYear = firstAirDate?.take(4)?.toIntOrNull() ?: candidateYear
    if (year != null) {
        when {
            firstAirYear == year -> score += 40.0
            candidateYear == year -> score += 35.0
            firstAirYear != null && kotlin.math.abs(firstAirYear - year) == 1 -> score += 5.0
            firstAirYear != null && candidateYear != null && kotlin.math.abs(candidateYear - year) == 1 -> score += 5.0
            firstAirYear != null || candidateYear != null -> score -= 45.0
        }
    }

    val preferred = preferredCountryIso?.trim()?.uppercase(Locale.US)
        ?.takeIf { it.length == 2 && it.all(Char::isLetter) }
    if (preferred != null) {
        if (preferred in originsUpper) {
            score += 80.0
        } else if (originsUpper.isNotEmpty()) {
            score -= 70.0
        }
    } else if (candidate.mediaType == "tv") {
        // Reject unrequested Russian remakes/adaptations when user did not ask for RU.
        if ("RU" in originsUpper || origLang == "ru") {
            score -= 120.0
        }
    }

    // Penalize empty/stub or low-vote parodies, spin-offs, specials, and clones.
    if (candidate.voteCount == 0 && candidate.overview.isBlank()) {
        score -= 50.0
    } else if (candidate.voteCount in 0..24) {
        score -= 35.0
    }
    if (!includeExcluded) {
        val combinedMeta = "$title $original"
        val queryMeta = "$query $origHint"
        if (LOW_PRIORITY_CLONE_TOKENS.any { token -> combinedMeta.contains(token) && !queryMeta.contains(token) }) {
            score -= 60.0
        }
    }

    score += min(ln(candidate.popularity + 1.0) * 4.0, 12.0)
    score += min(ln(candidate.voteCount + 1.0) * 2.5, 14.0)
    if (candidate.mediaType == "tv") score += 1.0
    return score
}

fun rankTmdbCandidates(
    candidates: List<TmdbSearchResult>,
    query: String,
    year: Int?,
    mediaType: String,
    preferredCountryIso: String? = null,
    originalTitleHint: String? = null,
    includeExcluded: Boolean = false
): List<TmdbSearchResult> {
    val cleanQuery = SearchQueryParser.parse(query).cleanQuery.ifBlank { query }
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
        .map { it.first }
}

fun canonicalSeriesKey(imdbId: String?, tmdbId: Int): String =
    ImdbKeyNormalizer.normalize(imdbId) ?: "tv_$tmdbId"

fun canonicalMovieKey(imdbId: String?, tmdbId: Int): String =
    ImdbKeyNormalizer.normalize(imdbId) ?: "movie_$tmdbId"

fun canonicalEpisodeKey(seriesTmdbId: Int, seasonNumber: Int, episodeNumber: Int): String =
    "tv_${seriesTmdbId}_S${seasonNumber}E${episodeNumber}"

/**
 * Canonical uniqueness key for any imported media entry.
 *
 * Format: `{mediaType}|{canonicalParentKey}|S{seasonNumber}E{episodeNumber}`
 *
 * - movies/series (non-episode): seasonNumber = 0, episodeNumber = 0
 * - episodes: real season/episode (season == 0 allowed for specials)
 *
 * Enforced across session sets, batch planning, Room and Firestore pre-write checks.
 */
fun canonicalImportKey(
    mediaType: String,
    canonicalParentKey: String,
    seasonNumber: Int,
    episodeNumber: Int
): String = "$mediaType|$canonicalParentKey|S${seasonNumber}E${episodeNumber}"

/**
 * Stable canonical parent series key. Prefers canonical IMDb id, falls back to
 * TMDB composite, otherwise title+country+seriesYear fallback.
 */
fun canonicalParentKey(
    mediaType: String,
    imdbId: String?,
    tmdbId: Int?,
    title: String?,
    country: String?,
    seriesYear: Int?
): String {
    val normType = if (mediaType.equals("tv", ignoreCase = true)) "tv" else "movie"
    val normImdb = ImdbKeyNormalizer.normalize(imdbId)
    if (normImdb != null) return "$normType|imdb_$normImdb"
    if (tmdbId != null && tmdbId > 0) return "$normType|tmdb_$tmdbId"
    val normTitle = normalizeImportText(title)
    val normCountry = normalizeCountryIso(country)
    val yearPart = seriesYear?.let { "|y$it" } ?: ""
    val countryPart = if (normCountry.isNotEmpty()) "|c$normCountry" else ""
    return "$normType|t$normTitle$countryPart$yearPart"
}

fun normalizeCountryIso(country: String?): String =
    country?.trim()?.uppercase(Locale.US)
        ?.takeIf { c -> c.length == 2 && c.all(Char::isLetter) }
        .orEmpty()

fun canonicalKeyForFilm(film: FilmEntity): String =
    if (film.seasonNumber > 0 || film.episodeNumber > 0) {
        canonicalEpisodeKey(film.tmdbId, film.seasonNumber, film.episodeNumber)
    } else {
        ImdbKeyNormalizer.normalize(film.imdbId) ?: film.id
    }

fun mergeCustomLists(existing: List<String>, incoming: List<String>): List<String> =
    (existing + incoming).distinct()