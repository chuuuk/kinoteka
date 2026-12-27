package ua.kinoteka.app.util

import ua.kinoteka.app.data.model.TmdbDetailedItem
import ua.kinoteka.app.data.model.TmdbEpisodeInfo
import ua.kinoteka.app.data.model.TmdbSearchResult
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.coroutines.runBlocking

class BulkImportLookupCacheTest {

    private fun episode(episodeNumber: Int) = TmdbEpisodeInfo(
        tmdbId = episodeNumber,
        seriesTmdbId = 123,
        seasonNumber = 1,
        episodeNumber = episodeNumber,
        name = "Episode $episodeNumber",
        originalName = "Episode $episodeNumber",
        overview = "",
        airDate = null,
        voteAverage = 8.0,
        voteCount = 10,
        runtimeMinutes = 30
    )

    private fun details(tmdbId: Int) = TmdbDetailedItem(
        tmdbId = tmdbId,
        mediaType = "tv",
        titleUk = "Series",
        originalTitle = "Series",
        overviewUk = "",
        overviewEn = "",
        posterUrl = null,
        year = 2005,
        imdbId = "tt123",
        tmdbRating = 8.0,
        genres = emptyList(),
        genreIds = emptyList(),
        countries = emptyList(),
        runtimeMinutes = null,
        seasonsCount = 1,
        trailerKey = null
    )

    @Test
    fun `cache deduplicates search details episode and season lookups`() = runBlocking {
        val cache = BulkImportLookupCache()
        val searches = mutableListOf<Int>()
        val episodes = mutableListOf<Triple<Int, Int, Int>>()
        val seasons = mutableListOf<Int>()

        val first = cache.search("key") {
            searches += 1
            emptyList<TmdbSearchResult>()
        }
        val second = cache.search("key") {
            searches += 2
            emptyList<TmdbSearchResult>()
        }
        assertSame(first, second)
        assertEquals(1, searches.size)
        assertEquals(1, cache.searchCalls)

        cache.details("tv_123") { details(123) }
        cache.details("tv_123") { error("should not be called twice") }
        assertEquals(1, cache.detailsCalls)

        val ep = cache.episode("episode_123_S1E1") {
            episodes += Triple(123, 1, 1)
            episode(1)
        }
        val epCached = cache.episode("episode_123_S1E1") {
            episodes += Triple(123, 1, 1)
            error("should not be called twice")
        }
        assertSame(ep, epCached)
        assertEquals(1, episodes.size)
        assertEquals(1, cache.episodeCalls)

        cache.seasonEpisodes("season_123_S1") {
            seasons += 1
            listOf(episode(1))
        }
        cache.seasonEpisodes("season_123_S1") {
            seasons += 2
            emptyList()
        }
        assertEquals(1, seasons.size)
        assertEquals(1, cache.seasonEpisodeCalls)

        assertNull(cache.findByImdb("tt1") { null })
        assertNull(cache.findByImdb("tt1") { error("should not be called twice") })
        assertEquals(1, cache.imdbFindCalls)
    }
}