package ua.kinoteka.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.ui.viewmodel.LibraryDisplayItem
import ua.kinoteka.app.ui.viewmodel.groupFilmsForStacks

class SeriesStackGroupingTest {

    private fun film(
        id: String,
        tmdbId: Int,
        mediaType: String = "tv",
        seasonNumber: Int = 0,
        episodeNumber: Int = 0,
        titleUk: String = "Title",
        year: Int? = 2020,
        collectionId: Int? = null
    ): FilmEntity = FilmEntity(
        id = id,
        tmdbId = tmdbId,
        mediaType = mediaType,
        category = "tv",
        titleUk = titleUk,
        originalTitle = titleUk,
        overview = "",
        posterUrl = null,
        year = year,
        imdbId = null,
        imdbRating = null,
        tmdbRating = null,
        genres = emptyList(),
        genreIds = emptyList(),
        countries = emptyList(),
        runtimeMinutes = null,
        seasonsCount = null,
        trailerKey = null,
        isWatched = false,
        isRewatch = false,
        customLists = emptyList(),
        addedBy = "test",
        addedAt = 1L,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        collectionId = collectionId
    )

    @Test
    fun seasonZeroSpecialsCollapseIntoOneSeriesStack() {
        val films = (1..4).map { i ->
            film(id = "tv_101_S0E$i", tmdbId = 101, seasonNumber = 0, episodeNumber = i, titleUk = "Spec $i")
        }

        val result = groupFilmsForStacks(films)

        val stacks = result.filterIsInstance<LibraryDisplayItem.Stack>()
        val singles = result.filterIsInstance<LibraryDisplayItem.Single>()
        assertEquals(1, stacks.size)
        assertEquals(4, stacks.first().films.size)
        assertEquals(0, singles.size)
        assertEquals(-101, stacks.first().collectionId)
    }

    @Test
    fun seasonZeroSpecialsShareStackKeyWithParentTmdbId() {
        val tmdbId = 101
        val films = listOf(
            film(id = "tv_101_S0E1", tmdbId = tmdbId, seasonNumber = 0, episodeNumber = 1),
            film(id = "tv_101_S0E2", tmdbId = tmdbId, seasonNumber = 0, episodeNumber = 2),
            film(id = "tv_101_S0E3", tmdbId = tmdbId, seasonNumber = 0, episodeNumber = 3),
            film(id = "tv_101_S0E4", tmdbId = tmdbId, seasonNumber = 0, episodeNumber = 4)
        )
        val result = groupFilmsForStacks(films)
        val stack = result.filterIsInstance<LibraryDisplayItem.Stack>().firstOrNull()
        assertNotNull(stack)
        assertEquals(-tmdbId, stack!!.collectionId)
        assertEquals(4, stack!!.films.count { it.seasonNumber == 0 && it.episodeNumber > 0 })
    }

    @Test
    fun singleSeasonZeroSpecialStaysSingleWhenNoSibling() {
        val films = listOf(
            film(id = "tv_101_S0E1", tmdbId = 101, seasonNumber = 0, episodeNumber = 1)
        )
        val result = groupFilmsForStacks(films)
        assertEquals(1, result.filterIsInstance<LibraryDisplayItem.Single>().size)
        assertTrue(result.filterIsInstance<LibraryDisplayItem.Stack>().isEmpty())
    }

    @Test
    fun parentSeriesCardSeasonZeroEpisodeZeroStaysSingle() {
        val films = listOf(
            film(id = "tv_101", tmdbId = 101, seasonNumber = 0, episodeNumber = 0, titleUk = "Doctor Who")
        )
        val result = groupFilmsForStacks(films)
        assertEquals(1, result.filterIsInstance<LibraryDisplayItem.Single>().size)
        assertTrue(result.filterIsInstance<LibraryDisplayItem.Stack>().isEmpty())
    }

    @Test
    fun seasonGreaterThanZeroEpisodesStillGroup() {
        val films = listOf(
            film(id = "tv_101_S1E1", tmdbId = 101, seasonNumber = 1, episodeNumber = 1),
            film(id = "tv_101_S2E1", tmdbId = 101, seasonNumber = 2, episodeNumber = 1)
        )
        val result = groupFilmsForStacks(films)
        assertEquals(1, result.filterIsInstance<LibraryDisplayItem.Stack>().size)
        assertEquals(2, result.filterIsInstance<LibraryDisplayItem.Stack>().first().films.size)
    }

    @Test
    fun seasonZeroAndRegularEpisodesShareOneStack() {
        val films = listOf(
            film(id = "tv_101_S0E1", tmdbId = 101, seasonNumber = 0, episodeNumber = 1),
            film(id = "tv_101_S1E1", tmdbId = 101, seasonNumber = 1, episodeNumber = 1)
        )
        val result = groupFilmsForStacks(films)
        val stacks = result.filterIsInstance<LibraryDisplayItem.Stack>()
        assertEquals(1, stacks.size)
        assertEquals(2, stacks.first().films.size)
    }

    @Test
    fun moviesSharingCollectionIdGroup() {
        val films = listOf(
            film(id = "movie_1", tmdbId = 1, mediaType = "movie", collectionId = 55),
            film(id = "movie_2", tmdbId = 2, mediaType = "movie", collectionId = 55)
        )
        val result = groupFilmsForStacks(films)
        val stacks = result.filterIsInstance<LibraryDisplayItem.Stack>()
        assertEquals(1, stacks.size)
        assertEquals(2, stacks.first().films.size)
    }
}
