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
    val genreIds: List<Int>
) {
    val compositeId: String get() = "${mediaType}_$tmdbId"
    val posterUrl: String? get() = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }
    val category: MediaCategory get() = MediaCategory.resolve(mediaType, genreIds)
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
    val sortField: SortField = SortField.IMDB,
    val sortDirection: SortDirection = SortDirection.DESC
)

data class GeminiExtractionResult(
    val title: String,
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
