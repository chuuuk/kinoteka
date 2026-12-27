package ua.kinoteka.app.util

import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.BulkImportItem
import ua.kinoteka.app.data.model.TmdbDetailedItem
import ua.kinoteka.app.data.model.TmdbEpisodeInfo
import ua.kinoteka.app.data.model.TmdbSearchResult
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BulkImportPlannerTest {

    private fun searchResult(
        tmdbId: Int,
        title: String,
        countries: List<String>,
        year: Int? = 2005,
        popularity: Double = 100.0,
        voteCount: Int = 1000
    ): TmdbSearchResult = TmdbSearchResult(
        tmdbId = tmdbId,
        mediaType = "tv",
        title = title,
        originalTitle = title,
        overview = "",
        posterPath = null,
        year = year,
        voteAverage = 8.0,
        genreIds = emptyList(),
        popularity = popularity,
        voteCount = voteCount,
        originCountries = countries
    )

    private fun film(
        id: String,
        tmdbId: Int,
        imdbId: String?,
        season: Int = 0,
        episode: Int = 0
    ): FilmEntity = FilmEntity(
        id = id,
        tmdbId = tmdbId,
        mediaType = "tv",
        category = "tv",
        titleUk = "Test",
        originalTitle = "Test",
        overview = "",
        posterUrl = null,
        year = 2020,
        imdbId = imdbId,
        imdbRating = null,
        tmdbRating = null,
        genres = emptyList(),
        genreIds = emptyList(),
        countries = emptyList(),
        runtimeMinutes = null,
        seasonsCount = 1,
        trailerKey = null,
        isWatched = false,
        isRewatch = false,
        customLists = emptyList(),
        addedBy = "test",
        addedAt = 0L,
        seasonNumber = season,
        episodeNumber = episode
    )

    @Test
    fun `prepare groups episodes by parent and deduplicates exact rows`() {
        val items = listOf(
            BulkImportItem(
                query = "The Office",
                year = 2005,
                type = "tv",
                status = "watched",
                lists = listOf("Want"),
                show = "The Office",
                season = 1,
                episode = 1
            ),
            BulkImportItem(
                query = "The Office",
                year = 2006,
                type = "tv",
                status = "watched",
                lists = listOf("Want"),
                show = "The Office",
                season = 2,
                episode = 3
            ),
            BulkImportItem(
                query = "The Office",
                year = 2005,
                type = "tv",
                status = "watched",
                lists = listOf("Want"),
                show = "The Office",
                season = 1,
                episode = 1
            )
        )

        val plan = prepareBulkImport(items)

        assertEquals(2, plan.items.size)
        assertEquals(1, plan.duplicates.size)
        assertTrue(plan.items.all { it.isEpisode })
        assertEquals("The Office", plan.items[0].parentQuery)
        assertEquals("The Office", plan.items[1].parentQuery)
        assertEquals("tv:the office:1:1", plan.duplicates[0].provisionalKey)
    }

    @Test
    fun `prepare excludes spinoffs commentaries extras and documentaries unless explicitly included`() {
        val excludedItems = listOf(
            BulkImportItem(query = "The Office (UK) Spin-Off", year = 2005, type = "tv", status = "watchlist", lists = emptyList()),
            BulkImportItem(query = "Audio Commentary", year = 2005, type = "movie", status = "watchlist", lists = emptyList()),
            BulkImportItem(query = "Behind the Scenes", year = 2005, type = "movie", status = "watchlist", lists = emptyList()),
            BulkImportItem(query = "Planet Earth Documentary", year = 2006, type = "tv", status = "watchlist", lists = emptyList()),
            BulkImportItem(
                query = "Extended Audio Commentary",
                year = 2005,
                type = "movie",
                status = "watchlist",
                lists = emptyList(),
                includeExcluded = true
            )
        )

        val plan = prepareBulkImport(excludedItems)

        assertEquals(1, plan.items.size)
        assertEquals(4, plan.excluded.size)
        assertTrue(plan.excluded.all { it.exclusionReason != null })
        assertTrue(plan.items.any { it.item.includeExcluded })
    }

    @Test
    fun `rank prefers preferred country but never drops candidates`() {
        val us = searchResult(1, "The Office", listOf("US"))
        val uk = searchResult(2, "The Office", listOf("GB"))

        val gbFirst = rankTmdbCandidates(listOf(us, uk), "The Office", 2005, "tv", "GB")
        assertEquals(2, gbFirst.size)
        assertEquals(2, gbFirst.first().tmdbId)
        assertTrue(gbFirst.any { it.tmdbId == 1 })

        val noPreference = rankTmdbCandidates(listOf(us, uk), "The Office", 2005, "tv", null)
        assertEquals(2, noPreference.size)

        val unavailablePreference = rankTmdbCandidates(listOf(us, uk), "The Office", 2005, "tv", "FR")
        assertEquals(2, unavailablePreference.size)
    }

    @Test
    fun `canonical keys use lowercase imdb then tmdb composite then episode key`() {
        assertEquals("tt1234567", canonicalSeriesKey("TT1234567", 123))
        assertEquals("tv_123", canonicalSeriesKey(null, 123))
        assertEquals("tt1234567", canonicalMovieKey("TT1234567", 456))
        assertEquals("movie_456", canonicalMovieKey(null, 456))
        assertEquals("tv_123_S1E2", canonicalEpisodeKey(123, 1, 2))
    }

    @Test
    fun `canonical film key prefers episode key for episodes`() {
        val series = film("tv_123", 123, "tt0000999")
        val episode = film("tv_123_S1E2", 123, "tt0000999", season = 1, episode = 2)

        assertEquals("tt0000999", canonicalKeyForFilm(series))
        assertEquals("tv_123_S1E2", canonicalKeyForFilm(episode))
    }

    @Test
    fun `merge custom lists binds every target list without duplicates`() {
        assertEquals(
            listOf("Want", "Favorites", "New"),
            mergeCustomLists(listOf("Want", "Favorites"), listOf("Want", "New"))
        )
        assertEquals(listOf("A", "B"), mergeCustomLists(emptyList(), listOf("A", "B")))
        assertEquals(listOf("Want"), mergeCustomLists(listOf("Want"), emptyList()))
    }

    @Test
    fun `resolver searches parent once for multiple episodes with different years`() = kotlinx.coroutines.runBlocking {
        val seriesDetails = TmdbDetailedItem(
            tmdbId = 123,
            mediaType = "tv",
            titleUk = "The Office",
            originalTitle = "The Office",
            overviewUk = "",
            overviewEn = "",
            posterUrl = null,
            year = 2005,
            imdbId = "tt111",
            tmdbRating = 8.9,
            genres = emptyList(),
            genreIds = emptyList(),
            countries = emptyList(),
            runtimeMinutes = null,
            seasonsCount = 2,
            trailerKey = null
        )
        val ep1 = TmdbEpisodeInfo(
            tmdbId = 1001,
            seriesTmdbId = 123,
            seasonNumber = 1,
            episodeNumber = 1,
            name = "Pilot",
            originalName = "Pilot",
            overview = "",
            airDate = "2005-03-24",
            voteAverage = 8.0,
            voteCount = 100,
            runtimeMinutes = 30
        )
        val ep2 = TmdbEpisodeInfo(
            tmdbId = 1002,
            seriesTmdbId = 123,
            seasonNumber = 1,
            episodeNumber = 2,
            name = "Diversity Day",
            originalName = "Diversity Day",
            overview = "",
            airDate = "2005-03-31",
            voteAverage = 8.0,
            voteCount = 100,
            runtimeMinutes = 30
        )

        val lookup = object : BulkImportLookup {
            val searches = mutableListOf<Pair<String, Int?>>()
            val details = mutableListOf<Int>()
            val episodes = mutableListOf<Triple<Int, Int, Int>>()

            override suspend fun search(
                query: String,
                mediaType: String,
                year: Int?,
                apiKey: String
            ): List<TmdbSearchResult> {
                searches += query to year
                return listOf(searchResult(123, "The Office", listOf("US"), year = 2005))
            }

            override suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult? = null

            override suspend fun fetchDetails(
                tmdbId: Int,
                mediaType: String,
                apiKey: String
            ): TmdbDetailedItem {
                details += tmdbId
                return seriesDetails
            }

            override suspend fun fetchEpisode(
                seriesTmdbId: Int,
                seasonNumber: Int,
                episodeNumber: Int,
                apiKey: String
            ): TmdbEpisodeInfo? {
                episodes += Triple(seriesTmdbId, seasonNumber, episodeNumber)
                return if (episodeNumber == 1) ep1 else ep2
            }

            override suspend fun fetchSeasonEpisodes(
                seriesTmdbId: Int,
                seasonNumber: Int,
                apiKey: String
            ): List<TmdbEpisodeInfo> = emptyList()
        }

        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "tmdb-key")
        val first = resolver.resolveTarget(
            BulkImportItem(
                query = "Pilot",
                year = 2005,
                type = "tv",
                status = "watched",
                lists = emptyList(),
                show = "The Office",
                season = 1,
                episode = 1
            )
        )
        val second = resolver.resolveTarget(
            BulkImportItem(
                query = "Diversity Day",
                year = 2006,
                type = "tv",
                status = "watched",
                lists = emptyList(),
                show = "The Office",
                season = 1,
                episode = 2
            )
        )

        assertNotNull(first)
        assertNotNull(second)
        assertEquals("tv_123_S1E1", first!!.canonicalKey)
        assertEquals("tv_123_S1E2", second!!.canonicalKey)
        assertEquals(1, lookup.searches.size)
        assertEquals("The Office" to null, lookup.searches[0])
        assertEquals(1, lookup.details.size)
        assertEquals(2, lookup.episodes.size)
    }

    @Test
    fun `resolver ranks parent candidates by preferred country`() = kotlinx.coroutines.runBlocking {
        val seriesDetails = TmdbDetailedItem(
            tmdbId = 321,
            mediaType = "tv",
            titleUk = "The Office",
            originalTitle = "The Office",
            overviewUk = "",
            overviewEn = "",
            posterUrl = null,
            year = 2005,
            imdbId = "tt0002222",
            tmdbRating = 8.9,
            genres = emptyList(),
            genreIds = emptyList(),
            countries = emptyList(),
            runtimeMinutes = null,
            seasonsCount = 2,
            trailerKey = null
        )
        val lookup = object : BulkImportLookup {
            override suspend fun search(
                query: String,
                mediaType: String,
                year: Int?,
                apiKey: String
            ): List<TmdbSearchResult> = listOf(
                searchResult(111, "The Office", listOf("US"), year = 2005),
                searchResult(321, "The Office", listOf("GB"), year = 2005)
            )

            override suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult? = null

            override suspend fun fetchDetails(
                tmdbId: Int,
                mediaType: String,
                apiKey: String
            ): TmdbDetailedItem {
                check(tmdbId == 321)
                return seriesDetails
            }

            override suspend fun fetchEpisode(
                seriesTmdbId: Int,
                seasonNumber: Int,
                episodeNumber: Int,
                apiKey: String
            ): TmdbEpisodeInfo? = null

            override suspend fun fetchSeasonEpisodes(
                seriesTmdbId: Int,
                seasonNumber: Int,
                apiKey: String
            ): List<TmdbEpisodeInfo> = emptyList()
        }

        val resolver = BulkImportResolver(
            lookup = lookup,
            apiKey = "tmdb-key",
            settings = BulkImportImportSettings(preferredCountryIso = "GB")
        )
        val resolved = resolver.resolveTarget(
            BulkImportItem(
                query = "The Office",
                year = 2005,
                type = "tv",
                status = "watchlist",
                lists = emptyList()
            )
        )

        assertNotNull(resolved)
        assertEquals(321, resolved!!.tmdbId)
        assertEquals("tt0002222", resolved.canonicalKey)
    }
}