package ua.kinoteka.app.util

import java.util.Locale
import kotlin.text.Regex
import kotlin.text.RegexOption

/**
 * Canonical IMDb key normalization for :app.
 *
 * Canonical key: lowercase `tt` + 6..10 digits (e.g. `tt0111161`).
 * Fallback chain when no usable tt-key exists: TMDB composite (`mediaType_tmdbId`),
 * then title+year (`mediaType_title_year`).
 */
object ImdbKeyNormalizer {

    private val ID_REGEX = Regex("^tt\\d{6,10}$")
    private val URL_REGEX = Regex("imdb\\.com/title/(tt\\d{6,10})", RegexOption.IGNORE_CASE)

    /** Canonical lowercase tt-key, or `null` when the raw value is missing/invalid. */
    fun normalize(raw: String?): String? =
        raw?.trim()?.lowercase(Locale.US)?.takeIf { ID_REGEX.matches(it) }

    /** Extracts and canonicalizes an IMDb id from an `imdb.com/title/tt...` URL. */
    fun fromUrl(url: String?): String? =
        URL_REGEX.find(url.orEmpty())?.groupValues[1]?.let { normalize(it) }

    /**
     * Stable dedup / assignment key: canonical tt-key preferred, otherwise TMDB
     * composite (`mediaType_tmdbId`), otherwise title+year fallback.
     */
    fun stableKey(
        imdbId: String?,
        tmdbId: Int,
        mediaType: String,
        title: String,
        year: Int?
    ): String {
        return normalize(imdbId)
            ?: if (tmdbId > 0) "${mediaType}_$tmdbId"
            else "${mediaType}_${title.trim().lowercase(Locale.US)}_${year ?: 0}"
    }

    fun canonicalSeriesKey(imdbId: String?, tmdbId: Int): String =
        normalize(imdbId) ?: "tv_$tmdbId"

    fun canonicalMovieKey(imdbId: String?, tmdbId: Int): String =
        normalize(imdbId) ?: "movie_$tmdbId"

    fun canonicalEpisodeKey(seriesTmdbId: Int, seasonNumber: Int, episodeNumber: Int): String =
        "tv_${seriesTmdbId}_S${seasonNumber}E${episodeNumber}"
}
