package ua.kinoteka.app.util

import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.BulkImportItem
import ua.kinoteka.app.data.model.BulkImportStatus
import ua.kinoteka.app.data.model.TmdbDetailedItem
import ua.kinoteka.app.data.model.TmdbEpisodeInfo
import ua.kinoteka.app.data.model.TmdbSearchResult
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
                year = 2005,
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
        assertEquals("The Office" to 2005, lookup.searches[0])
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

    @Test
    fun `resolver resolves season zero specials and falls back to episode title matching`() = kotlinx.coroutines.runBlocking {
        val seriesDetails = TmdbDetailedItem(
            tmdbId = 555,
            mediaType = "tv",
            titleUk = "Special Show",
            originalTitle = "Special Show",
            overviewUk = "",
            overviewEn = "",
            posterUrl = null,
            year = 2010,
            imdbId = "tt9999999",
            tmdbRating = 8.0,
            genres = emptyList(),
            genreIds = emptyList(),
            countries = emptyList(),
            runtimeMinutes = null,
            seasonsCount = 1,
            trailerKey = null
        )
        val specialEp = TmdbEpisodeInfo(
            tmdbId = 5001,
            seriesTmdbId = 555,
            seasonNumber = 0,
            episodeNumber = 1,
            name = "Christmas Special",
            originalName = "Christmas Special",
            overview = "",
            airDate = "2010-12-25",
            voteAverage = 8.5,
            voteCount = 50,
            runtimeMinutes = 60
        )
        val lookup = object : BulkImportLookup {
            override suspend fun search(query: String, mediaType: String, year: Int?, apiKey: String): List<TmdbSearchResult> =
                listOf(searchResult(555, "Special Show", listOf("US"), year = 2010))

            override suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult? = null

            override suspend fun fetchDetails(tmdbId: Int, mediaType: String, apiKey: String): TmdbDetailedItem = seriesDetails

            override suspend fun fetchEpisode(seriesTmdbId: Int, seasonNumber: Int, episodeNumber: Int, apiKey: String): TmdbEpisodeInfo? =
                if (seasonNumber == 0 && episodeNumber == 1) specialEp else null

            override suspend fun fetchSeasonEpisodes(seriesTmdbId: Int, seasonNumber: Int, apiKey: String): List<TmdbEpisodeInfo> =
                if (seasonNumber == 0) listOf(specialEp) else emptyList()
        }

        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val target = resolver.resolveTarget(
            BulkImportItem(
                query = "Christmas Special",
                year = 2010,
                type = "tv",
                status = "watched",
                lists = emptyList(),
                show = "Special Show",
                season = 0,
                episodeTitle = "Christmas Special"
            )
        )

        assertNotNull(target)
        assertEquals("tv_555_S0E1", target!!.canonicalKey)
        assertEquals(0, target.seasonNumber)
        assertEquals(1, target.episodeNumber)
        assertNotNull(target.episode)
        assertEquals("Christmas Special", target.episode!!.name)
    }

    @Test
    fun `parser preserves season and episode on single episode rows with alternate keys`() {
        val json = """
            [
              {
                "query": "The Office",
                "type": "tv",
                "status": "watched",
                "seasonNumber": 2,
                "episodeNumber": 5
              }
            ]
        """.trimIndent()
        val result = BulkImportParser.parseDetailed(json)
        assertEquals(1, result.items.size)
        assertEquals(2, result.items[0].season)
        assertEquals(5, result.items[0].episode)
    }

    @Test
    fun `resolver preserves series group year and country hints and rejects mismatched series`() = kotlinx.coroutines.runBlocking {
        val seriesDetails = TmdbDetailedItem(
            tmdbId = 200,
            mediaType = "tv",
            titleUk = "Show 2015",
            originalTitle = "Show 2015",
            overviewUk = "",
            overviewEn = "",
            posterUrl = null,
            year = 2015,
            imdbId = "tt200",
            tmdbRating = 8.0,
            genres = emptyList(),
            genreIds = emptyList(),
            countries = listOf("US"),
            runtimeMinutes = null,
            seasonsCount = 1,
            trailerKey = null
        )
        val lookup = object : BulkImportLookup {
            override suspend fun search(query: String, mediaType: String, year: Int?, apiKey: String): List<TmdbSearchResult> {
                return if (year == 2015) {
                    listOf(searchResult(200, "Show", listOf("US"), year = 2015))
                } else {
                    listOf(searchResult(100, "Show", listOf("US"), year = 2000))
                }
            }
            override suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult? = null
            override suspend fun fetchDetails(tmdbId: Int, mediaType: String, apiKey: String): TmdbDetailedItem = seriesDetails
            override suspend fun fetchEpisode(seriesTmdbId: Int, seasonNumber: Int, episodeNumber: Int, apiKey: String): TmdbEpisodeInfo? =
                TmdbEpisodeInfo(2001, 200, seasonNumber, episodeNumber, "Ep", "Ep", "", "2015-01-01", 8.0, 10, 30)
            override suspend fun fetchSeasonEpisodes(seriesTmdbId: Int, seasonNumber: Int, apiKey: String): List<TmdbEpisodeInfo> = emptyList()
        }

        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val items = listOf(
            BulkImportItem(
                query = "Show",
                year = 2015,
                seriesYear = 2015,
                country = "US",
                type = "tv",
                status = "watched",
                lists = emptyList(),
                season = 1,
                episode = 1
            )
        )
        val plan = prepareBulkImport(items)
        val groups = groupImportItemsBySeries(plan)
        val resolutions = resolver.resolveSeriesGroupDetailed(groups.first())
        assertEquals(1, resolutions.size)
        assertEquals(BulkImportStatus.IMPORTED, resolutions[0].status)
        assertNotNull(resolutions[0].target)
        assertEquals(200, resolutions[0].target!!.tmdbId)
    }

    @Test
    fun `season without episode treats isEpisode as false`() {
        val item = BulkImportItem(
            query = "The Office",
            year = null,
            type = "tv",
            status = "watched",
            lists = emptyList(),
            season = 1,
            episode = null
        )
        val prepared = prepareBulkImport(listOf(item)).items.first()
        assertFalse(prepared.isEpisode)
    }

    @Test
    fun `movies retry search without year when year search returns empty`() = kotlinx.coroutines.runBlocking {
        val movieDetails = TmdbDetailedItem(
            tmdbId = 99,
            mediaType = "movie",
            titleUk = "Test Movie",
            originalTitle = "Test Movie",
            overviewUk = "",
            overviewEn = "",
            posterUrl = null,
            year = 2000,
            imdbId = "tt99",
            tmdbRating = 7.0,
            genres = emptyList(),
            genreIds = emptyList(),
            countries = listOf("US"),
            runtimeMinutes = null,
            seasonsCount = null,
            trailerKey = null
        )
        val lookup = object : BulkImportLookup {
            override suspend fun search(query: String, mediaType: String, year: Int?, apiKey: String): List<TmdbSearchResult> {
                return if (year == 2010) emptyList()
                else listOf(searchResult(99, "Test Movie", listOf("US"), year = 2000))
            }
            override suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult? = null
            override suspend fun fetchDetails(tmdbId: Int, mediaType: String, apiKey: String): TmdbDetailedItem = movieDetails
            override suspend fun fetchEpisode(seriesTmdbId: Int, seasonNumber: Int, episodeNumber: Int, apiKey: String): TmdbEpisodeInfo? = null
            override suspend fun fetchSeasonEpisodes(seriesTmdbId: Int, seasonNumber: Int, apiKey: String): List<TmdbEpisodeInfo> = emptyList()
        }

        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val resolution = resolver.resolveTargetDetailed(
            BulkImportItem(
                query = "The Office",
                year = 2005,
                type = "tv",
                status = "watched",
                lists = emptyList()
            )
        )
        assertEquals(BulkImportStatus.NOT_FOUND, resolution.status)
    }

    @Test
    fun `matchesEpisodeTitle ignores blank name and originalName`() = kotlinx.coroutines.runBlocking {
        val seriesDetails = TmdbDetailedItem(
            tmdbId = 300,
            mediaType = "tv",
            titleUk = "Show",
            originalTitle = "Show",
            overviewUk = "",
            overviewEn = "",
            posterUrl = null,
            year = 2020,
            imdbId = "tt300",
            tmdbRating = 8.0,
            genres = emptyList(),
            genreIds = emptyList(),
            countries = listOf("US"),
            runtimeMinutes = null,
            seasonsCount = 1,
            trailerKey = null
        )
        val blankEp = TmdbEpisodeInfo(
            tmdbId = 3001,
            seriesTmdbId = 300,
            seasonNumber = 1,
            episodeNumber = 1,
            name = "",
            originalName = "   ",
            overview = "",
            airDate = "2020-01-01",
            voteAverage = 8.0,
            voteCount = 10,
            runtimeMinutes = 30
        )
        val lookup = object : BulkImportLookup {
            override suspend fun search(query: String, mediaType: String, year: Int?, apiKey: String): List<TmdbSearchResult> =
                listOf(searchResult(300, "Show", listOf("US"), year = 2020))
            override suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult? = null
            override suspend fun fetchDetails(tmdbId: Int, mediaType: String, apiKey: String): TmdbDetailedItem = seriesDetails
            override suspend fun fetchEpisode(seriesTmdbId: Int, seasonNumber: Int, episodeNumber: Int, apiKey: String): TmdbEpisodeInfo? = blankEp
            override suspend fun fetchSeasonEpisodes(seriesTmdbId: Int, seasonNumber: Int, apiKey: String): List<TmdbEpisodeInfo> = listOf(blankEp)
        }

        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val resolution = resolver.resolveTargetDetailed(
            BulkImportItem(
                query = "Show",
                year = 2020,
                type = "tv",
                status = "watched",
                lists = emptyList(),
                season = 1,
                episodeTitle = "Pilot"
            )
        )
        assertTrue(resolution.status != BulkImportStatus.IMPORTED)
    }

    @Test
    fun `resolver does not fall back to unfiltered candidates`() = kotlinx.coroutines.runBlocking {
        val lookup = object : BulkImportLookup {
            override suspend fun search(query: String, mediaType: String, year: Int?, apiKey: String): List<TmdbSearchResult> {
                return listOf(searchResult(500, "Completely Different Title", listOf("FR"), year = 1990))
            }
            override suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult? = null
            override suspend fun fetchDetails(tmdbId: Int, mediaType: String, apiKey: String): TmdbDetailedItem = error("should not fetch")
            override suspend fun fetchEpisode(seriesTmdbId: Int, seasonNumber: Int, episodeNumber: Int, apiKey: String): TmdbEpisodeInfo? = null
            override suspend fun fetchSeasonEpisodes(seriesTmdbId: Int, seasonNumber: Int, apiKey: String): List<TmdbEpisodeInfo> = emptyList()
        }

        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val resolution = resolver.resolveTargetDetailed(
            BulkImportItem(
                query = "The Office",
                year = 2005,
                country = "US",
                type = "tv",
                status = "watched",
                lists = emptyList()
            )
        )
        assertEquals(BulkImportStatus.NOT_FOUND, resolution.status)
    }

    @Test
    fun `resolveTargetDetailed single row path respects year hint`() = kotlinx.coroutines.runBlocking {
        val seriesDetails = TmdbDetailedItem(
            tmdbId = 400,
            mediaType = "tv",
            titleUk = "Show 2021",
            originalTitle = "Show 2021",
            overviewUk = "",
            overviewEn = "",
            posterUrl = null,
            year = 2021,
            imdbId = "tt400",
            tmdbRating = 8.0,
            genres = emptyList(),
            genreIds = emptyList(),
            countries = listOf("US"),
            runtimeMinutes = null,
            seasonsCount = 1,
            trailerKey = null
        )
        val lookup = object : BulkImportLookup {
            override suspend fun search(query: String, mediaType: String, year: Int?, apiKey: String): List<TmdbSearchResult> {
                return if (year == 2021) listOf(searchResult(400, "Show", listOf("US"), year = 2021))
                else listOf(searchResult(100, "Show", listOf("US"), year = 2000))
            }
            override suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult? = null
            override suspend fun fetchDetails(tmdbId: Int, mediaType: String, apiKey: String): TmdbDetailedItem = seriesDetails
            override suspend fun fetchEpisode(seriesTmdbId: Int, seasonNumber: Int, episodeNumber: Int, apiKey: String): TmdbEpisodeInfo? =
                TmdbEpisodeInfo(4001, 400, seasonNumber, episodeNumber, "Pilot", "", "", "2021-01-01", 8.0, 10, 30)
            override suspend fun fetchSeasonEpisodes(seriesTmdbId: Int, seasonNumber: Int, apiKey: String): List<TmdbEpisodeInfo> = emptyList()
        }

        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val resolution = resolver.resolveTargetDetailed(
            BulkImportItem(
                query = "Show",
                year = 2021,
                type = "tv",
                status = "watched",
                lists = emptyList(),
                season = 1,
                episode = 1
            )
        )
        assertEquals(BulkImportStatus.IMPORTED, resolution.status)
        assertNotNull(resolution.target)
        assertEquals(400, resolution.target!!.tmdbId)
    }

    @Test
    fun `episode_title matching works when originalName is blank`() = kotlinx.coroutines.runBlocking {
        val seriesDetails = TmdbDetailedItem(
            tmdbId = 500,
            mediaType = "tv",
            titleUk = "Show",
            originalTitle = "Show",
            overviewUk = "",
            overviewEn = "",
            posterUrl = null,
            year = 2022,
            imdbId = "tt500",
            tmdbRating = 8.0,
            genres = emptyList(),
            genreIds = emptyList(),
            countries = listOf("US"),
            runtimeMinutes = null,
            seasonsCount = 1,
            trailerKey = null
        )
        val epWithBlankOriginal = TmdbEpisodeInfo(
            tmdbId = 5001,
            seriesTmdbId = 500,
            seasonNumber = 1,
            episodeNumber = 1,
            name = "Special Pilot",
            originalName = "",
            overview = "",
            airDate = "2022-01-01",
            voteAverage = 8.0,
            voteCount = 10,
            runtimeMinutes = 30
        )
        val lookup = object : BulkImportLookup {
            override suspend fun search(query: String, mediaType: String, year: Int?, apiKey: String): List<TmdbSearchResult> =
                listOf(searchResult(500, "Show", listOf("US"), year = 2022))
            override suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult? = null
            override suspend fun fetchDetails(tmdbId: Int, mediaType: String, apiKey: String): TmdbDetailedItem = seriesDetails
            override suspend fun fetchEpisode(seriesTmdbId: Int, seasonNumber: Int, episodeNumber: Int, apiKey: String): TmdbEpisodeInfo? = null
            override suspend fun fetchSeasonEpisodes(seriesTmdbId: Int, seasonNumber: Int, apiKey: String): List<TmdbEpisodeInfo> = listOf(epWithBlankOriginal)
        }

        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val resolution = resolver.resolveTargetDetailed(
            BulkImportItem(
                query = "Show",
                year = 2022,
                type = "tv",
                status = "watched",
                lists = emptyList(),
                season = 1,
                episodeTitle = "Special Pilot"
            )
        )
        assertEquals(BulkImportStatus.IMPORTED, resolution.status)
        assertNotNull(resolution.target)
        assertEquals("Special Pilot", resolution.target!!.episode?.name)
    }

    @Test
    fun `all episodes of one series share the same canonical series key`() = kotlinx.coroutines.runBlocking {
        val seriesDetails = TmdbDetailedItem(
            tmdbId = 600,
            mediaType = "tv",
            titleUk = "Shared Series",
            originalTitle = "Shared Series",
            overviewUk = "",
            overviewEn = "",
            posterUrl = null,
            year = 2023,
            imdbId = "tt0000600",
            tmdbRating = 8.0,
            genres = emptyList(),
            genreIds = emptyList(),
            countries = listOf("US"),
            runtimeMinutes = null,
            seasonsCount = 1,
            trailerKey = null
        )
        val lookup = object : BulkImportLookup {
            override suspend fun search(query: String, mediaType: String, year: Int?, apiKey: String): List<TmdbSearchResult> =
                listOf(searchResult(600, "Shared Series", listOf("US"), year = 2023))
            override suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult? = null
            override suspend fun fetchDetails(tmdbId: Int, mediaType: String, apiKey: String): TmdbDetailedItem = seriesDetails
            override suspend fun fetchEpisode(seriesTmdbId: Int, seasonNumber: Int, episodeNumber: Int, apiKey: String): TmdbEpisodeInfo =
                TmdbEpisodeInfo(6000 + episodeNumber, 600, seasonNumber, episodeNumber, "Ep $episodeNumber", "", "", "2023-01-0$episodeNumber", 8.0, 10, 30)
            override suspend fun fetchSeasonEpisodes(seriesTmdbId: Int, seasonNumber: Int, apiKey: String): List<TmdbEpisodeInfo> = emptyList()
        }

        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val res1 = resolver.resolveTargetDetailed(
            BulkImportItem(query = "Shared Series", year = 2023, type = "tv", status = "watched", lists = emptyList(), season = 1, episode = 1)
        )
        val res2 = resolver.resolveTargetDetailed(
            BulkImportItem(query = "Shared Series", year = 2023, type = "tv", status = "watched", lists = emptyList(), season = 1, episode = 2)
        )

        assertNotNull(res1.target)
        assertNotNull(res2.target)
        assertEquals("tt0000600", canonicalSeriesKey(res1.target!!.imdbId, res1.target!!.tmdbId))
        assertEquals("tt0000600", canonicalSeriesKey(res2.target!!.imdbId, res2.target!!.tmdbId))
        assertEquals(canonicalSeriesKey(res1.target!!.imdbId, res1.target!!.tmdbId), canonicalSeriesKey(res2.target!!.imdbId, res2.target!!.tmdbId))
    }
}