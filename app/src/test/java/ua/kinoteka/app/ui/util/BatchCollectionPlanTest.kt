package ua.kinoteka.app.ui.util

import org.junit.Test
import kotlin.test.assertEquals
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.GeminiRecommendationItem
import ua.kinoteka.app.ui.viewmodel.GeminiRecommendationsUiState
import ua.kinoteka.app.data.model.ResolvedExternalRecommendation
import ua.kinoteka.app.data.model.TmdbSearchResult

private fun film(
    id: String,
    tmdbId: Int = 0,
    imdbId: String? = null,
    titleUk: String = "Title",
    mediaType: String = "movie",
    year: Int? = null,
    isWatched: Boolean = false,
    isRewatch: Boolean = false,
    customLists: List<String> = emptyList(),
    addedBy: String = "test",
    addedAt: Long = 0
): FilmEntity =
    FilmEntity(
        id = id,
        tmdbId = tmdbId,
        mediaType = mediaType,
        category = "movie",
        titleUk = titleUk,
        originalTitle = "",
        overview = "",
        posterUrl = null,
        year = year,
        imdbId = imdbId,
        imdbRating = null,
        tmdbRating = null,
        genres = emptyList(),
        genreIds = emptyList(),
        countries = emptyList(),
        runtimeMinutes = null,
        seasonsCount = null,
        trailerKey = null,
        isWatched = isWatched,
        isRewatch = isRewatch,
        customLists = customLists,
        addedBy = addedBy,
        addedAt = addedAt
    )

private fun rec(libraryId: String? = null, title: String = "T", year: Int? = null, mediaType: String = "movie") =
    GeminiRecommendationItem(libraryId = libraryId, title = title, year = year, mediaType = mediaType, reason = "r")

private fun imdbResult(tmdbId: Int, mediaType: String = "movie", title: String = "T", year: Int? = null): ResolvedExternalRecommendation {
    val tmdb = TmdbSearchResult(
        tmdbId = tmdbId,
        mediaType = mediaType,
        title = title,
        originalTitle = title,
        overview = "",
        posterPath = null,
        year = year,
        voteAverage = null,
        genreIds = emptyList()
    )
    return ResolvedExternalRecommendation(
        item = rec(title = title, year = year, mediaType = mediaType),
        tmdb = tmdb
    )
}

class BatchCollectionPlanTest {

    @Test
    fun libraryFilmsArePlannedForUpdate() {
        val f1 = film("movie_1", 1, imdbId = "tt0111161")
        val f2 = film("movie_2", 2)
        val state = GeminiRecommendationsUiState(
            query = "matrix",
            fromLibrary = listOf(rec(libraryId = "movie_1"), rec(libraryId = "movie_2"))
        )
        val library = mapOf("movie_1" to f1, "movie_2" to f2)

        val plan = planBatchCollectionAssignment(state, listOf("Улюблені"), library)

        assertEquals(listOf(f1, f2), plan.updateLibraryFilms)
        assertEquals(0, plan.createFromImdb.size)
    }

    @Test
    fun imdbResultAlreadyInLibraryUpdatesInsteadOfCreate() {
        val f = film("movie_7", 7, imdbId = "tt0111161")
        val state = GeminiRecommendationsUiState(
            query = "x",
            fromImdb = listOf(imdbResult(7, title = "T"))
        )
        val library = mapOf("movie_7" to f)

        val plan = planBatchCollectionAssignment(state, listOf("Список"), library)

        assertEquals(listOf(f), plan.updateLibraryFilms)
        assertEquals(0, plan.createFromImdb.size)
    }

    @Test
    fun newImdbResultIsPlannedForCreation() {
        val state = GeminiRecommendationsUiState(
            query = "x",
            fromImdb = listOf(imdbResult(9, title = "New"))
        )

        val plan = planBatchCollectionAssignment(state, listOf("Список"), emptyMap())

        assertEquals(0, plan.updateLibraryFilms.size)
        assertEquals(1, plan.createFromImdb.size)
        assertEquals(9, plan.createFromImdb.first().tmdb.tmdbId)
    }

    @Test
    fun dedupByNormalizedImdbKeyAcrossLibraryAndImdb() {
        val f = film("movie_1", 1, imdbId = "tt0111161")
        val state = GeminiRecommendationsUiState(
            query = "x",
            fromLibrary = listOf(rec(libraryId = "movie_1")),
            fromImdb = listOf(imdbResult(1, title = "Same"))
        )
        val library = mapOf("movie_1" to f)

        val plan = planBatchCollectionAssignment(state, listOf("Список"), library)

        assertEquals(listOf(f), plan.updateLibraryFilms)
        assertEquals(0, plan.createFromImdb.size)
    }

    @Test
    fun dedupByTmdbCompositeWhenNoImdbId() {
        val f = film("movie_5", 5)
        val state = GeminiRecommendationsUiState(
            query = "x",
            fromLibrary = listOf(rec(libraryId = "movie_5")),
            fromImdb = listOf(imdbResult(5, title = "Same"))
        )
        val library = mapOf("movie_5" to f)

        val plan = planBatchCollectionAssignment(state, listOf("Список"), library)

        assertEquals(listOf(f), plan.updateLibraryFilms)
        assertEquals(0, plan.createFromImdb.size)
    }

    @Test
    fun titleYearFallbackKeysAreDeduped() {
        val f1 = film("movie_a", 0, titleUk = "The Matrix", year = 1999)
        val state = GeminiRecommendationsUiState(
            query = "x",
            fromLibrary = listOf(rec(libraryId = "movie_a", title = "The Matrix", year = 1999)),
            fromImdb = listOf(imdbResult(0, title = "The Matrix", year = 1999))
        )
        val library = mapOf("movie_a" to f1)

        val plan = planBatchCollectionAssignment(state, listOf("Список"), library)

        assertEquals(listOf(f1), plan.updateLibraryFilms)
        assertEquals(0, plan.createFromImdb.size)
    }

    @Test
    fun distinctTitlesAreAllProcessed() {
        val f1 = film("movie_1", 1)
        val f2 = film("movie_2", 2)
        val state = GeminiRecommendationsUiState(
            query = "x",
            fromLibrary = listOf(rec(libraryId = "movie_1"), rec(libraryId = "movie_2")),
            fromImdb = listOf(imdbResult(3), imdbResult(4))
        )
        val library = mapOf("movie_1" to f1, "movie_2" to f2)

        val plan = planBatchCollectionAssignment(state, listOf("А", "Б"), library)

        assertEquals(2, plan.updateLibraryFilms.size)
        assertEquals(2, plan.createFromImdb.size)
        assertEquals(4, plan.processedKeys.size)
    }
}
