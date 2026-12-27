package ua.kinoteka.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import ua.kinoteka.app.data.model.MediaCategory

@Entity(tableName = "films")
data class FilmEntity(
    @PrimaryKey
    val id: String, // "${mediaType}_${tmdbId}"
    val tmdbId: Int,
    val mediaType: String, // "movie" or "tv"
    val category: String, // "movie", "tv", "cartoon"
    val titleUk: String,
    val originalTitle: String,
    val overview: String,
    val overviewEn: String? = null,
    val posterUrl: String?,
    val year: Int?,
    val imdbId: String?,
    val imdbRating: Double?,
    val tmdbRating: Double?,
    val genres: List<String>,
    val genreIds: List<Int>,
    val countries: List<String>,
    val runtimeMinutes: Int?,
    val seasonsCount: Int?,
    val trailerKey: String?,
    val isWatched: Boolean,
    val isRewatch: Boolean,
    val isFavorite: Boolean = false,
    val customLists: List<String>,
    val addedBy: String,
    val addedByUid: String = "",
    val addedAt: Long,
    val updatedAt: Long = addedAt,
    val isPersonal: Boolean = true,
    val collectionId: Int? = null,
    val collectionName: String? = null,
    val theatricalReleaseDate: String? = null, // ISO YYYY-MM-DD (movie theatrical/primary or TV first_air_date)
    val digitalReleaseDate: String? = null, // ISO YYYY-MM-DD (TMDB movie release type 4, null if same as theatrical)
    val director: String? = null,
    val vibeTags: List<String> = emptyList(),
    val themedEpisodesJson: String = "[]",
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0,
    val inWatchlist: Boolean = false,
    val tasteRating: Int? = null,
    val parentTmdbId: Int = 0,
    val parentImdbId: String? = null,
    val parentCanonicalKey: String = "",
    val episodeTitle: String? = null,
    val episodeAirYear: Int? = null,
    val seriesStackKey: String = "",
    val seriesStackId: String = ""
) {
    val mediaCategory: MediaCategory
        get() = MediaCategory.resolve(mediaType, genreIds)

    val displayRating: Double?
        get() = imdbRating?.takeIf { it > 0.0 } ?: tmdbRating?.takeIf { it > 0.0 }

    val hasOfficialImdbRating: Boolean
        get() = imdbRating != null && imdbRating > 0.0
}
