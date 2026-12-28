package ua.kinoteka.app.util

import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.BulkImportItem
import ua.kinoteka.app.data.model.BulkImportReasonCode
import ua.kinoteka.app.data.model.BulkImportRowDiagnostic
import ua.kinoteka.app.data.model.BulkImportStatus
import ua.kinoteka.app.data.model.TmdbDetailedItem
import ua.kinoteka.app.data.model.TmdbEpisodeInfo
import ua.kinoteka.app.data.model.TmdbSearchResult

class BulkImportDiagnosticsTest {

    // ---------- reason-code propagation ----------

    @Test
    fun `ambiguous candidates propagate needs_review and ambiguous_candidates`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(
                candidate(111, "The Office", 2005, listOf("US")),
                candidate(321, "The Office", 2005, listOf("US"))
            ),
            details = mapOf(111 to seriesDetails(111), 321 to seriesDetails(321))
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = tvItem("The Office", 2005, "US", season = 1, episode = 1, rowIndex = 4)

        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.NEEDS_REVIEW, resolution.status)
        assertEquals(BulkImportReasonCode.AMBIGUOUS_CANDIDATES, resolution.reasonCode)
        assertEquals(listOf(111, 321), resolution.candidates.map { it.tmdbId })

        val diagnostic = resolution.toDiagnostic(item)
        val summary = buildBulkImportSummary(
            total = 1,
            excludedItems = emptyList(),
            outcomes = listOf(diagnostic)
        )
        assertEquals(1, summary.ambiguousItems.size)
        assertEquals(1, summary.reasonCounts.getValue("ambiguous_candidates"))
        assertEquals(1, summary.statusCounts.getValue(BulkImportStatus.NEEDS_REVIEW))
        assertEquals(1, summary.statusSum)
        assertEquals(1, summary.total)
    }

    @Test
    fun `season zero mismatch propagates season_missing_in_tmdb`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(candidate(101, "Stranger Things", 2016, listOf("US"))),
            details = mapOf(101 to seriesDetails(101)),
            seasonEpisodes = mapOf(
                101 to 0 to emptyList(),
                101 to 1 to listOf(episode(101, 1, "Episode 1", "2016-07-15"))
            )
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = tvItem("Stranger Things", 2016, "US", season = 0, episode = 3, rowIndex = 7)

        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.NOT_FOUND, resolution.status)
        assertEquals(BulkImportReasonCode.SEASON_MISSING_IN_TMDB, resolution.reasonCode)

        val summary = buildBulkImportSummary(
            total = 1,
            excludedItems = emptyList(),
            outcomes = listOf(resolution.toDiagnostic(item))
        )
        assertEquals(1, summary.notFoundItems.size)
        assertEquals(1, summary.reasonCounts.getValue("season_missing_in_tmdb"))
        assertEquals(1, summary.statusCounts.getValue(BulkImportStatus.NOT_FOUND))
        assertEquals(1, summary.statusSum)
    }

    @Test
    fun `missing episode propagates episode_missing_in_season`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(candidate(202, "The Crown", 2016, listOf("US"))),
            details = mapOf(202 to seriesDetails(202)),
            seasonEpisodes = mapOf(
                202 to 1 to listOf(
                    episode(202, 1, "Episode 1", "2016-11-04"),
                    episode(202, 2, "Episode 2", "2016-11-11")
                )
            )
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = tvItem("The Crown", 2016, "US", season = 1, episode = 9, rowIndex = 2)

        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.NOT_FOUND, resolution.status)
        assertEquals(BulkImportReasonCode.EPISODE_MISSING_IN_SEASON, resolution.reasonCode)
    }

    @Test
    fun `write failure propagates room_write_failed and preserves status sum`() = runBlocking {
        val target = movieTarget(42)
        val item = BulkImportItem(
            query = "Inception",
            year = 2010,
            type = "movie",
            status = "watchlist",
            lists = emptyList(),
            rowIndex = 0
        )
        val result = BulkImportWriteExecutor.write(
            BulkImportWriteRequest(
                rowIndex = 0,
                item = item,
                target = target,
                isEpisode = false,
                ensureParentCard = { },
                writeRow = { throw IllegalStateException("Room write exploded") }
            )
        )

        assertEquals(BulkImportStatus.FAILED, result.row.status)
        assertEquals(BulkImportReasonCode.ROOM_WRITE_FAILED, result.row.reasonCode)
        assertNull(result.parentFailure)

        val summary = buildBulkImportSummary(
            total = 1,
            excludedItems = emptyList(),
            outcomes = listOf(result.row)
        )
        assertEquals(1, summary.failedItems.size)
        assertEquals(1, summary.reasonCounts.getValue("room_write_failed"))
        assertEquals(1, summary.statusCounts.getValue(BulkImportStatus.FAILED))
        assertEquals(1, summary.statusSum)
        assertEquals(1, summary.total)
    }

    @Test
    fun `parent card failure is non-fatal and episode row still imports`() = runBlocking {
        val target = ResolvedBulkImportTarget(
            tmdbId = 77,
            mediaType = "tv",
            imdbId = null,
            details = seriesDetails(77),
            canonicalKey = canonicalEpisodeKey(77, 1, 1),
            seasonNumber = 1,
            episodeNumber = 1,
            episode = episode(77, 1, "Parent Test Episode", "2001-01-01")
        )
        val item = BulkImportItem(
            query = "Parent Test",
            year = 2001,
            country = "US",
            type = "tv",
            status = "watchlist",
            lists = emptyList(),
            season = 1,
            episode = 1,
            rowIndex = 3
        )
        val result = BulkImportWriteExecutor.write(
            BulkImportWriteRequest(
                rowIndex = 3,
                item = item,
                target = target,
                isEpisode = true,
                ensureParentCard = { throw IllegalStateException("parent card failed") },
                writeRow = { /* succeeds */ }
            )
        )

        assertEquals(BulkImportStatus.IMPORTED, result.row.status)
        assertNotNull(result.parentFailure)
        assertEquals(BulkImportReasonCode.PARENT_CARD_CREATE_FAILED, result.parentFailure!!.reasonCode)
        assertTrue(result.parentFailure!!.nonFatal)

        val summary = buildBulkImportSummary(
            total = 1,
            excludedItems = emptyList(),
            outcomes = listOf(result.row),
            warnings = listOf(result.parentFailure!!)
        )
        assertEquals(1, summary.importedCount)
        assertEquals(0, summary.statusCounts.getValue(BulkImportStatus.FAILED))
        assertEquals(1, summary.reasonCounts.getValue("parent_card_create_failed"))
        assertEquals(1, summary.statusSum)
    }

    @Test
    fun `season zero title ambiguity propagates season_0_ambiguous_match`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(candidate(303, "Tales from the Loop", 2017, listOf("US"))),
            details = mapOf(303 to seriesDetails(303)),
            seasonEpisodes = mapOf(
                303 to 0 to listOf(
                    episode(303, 1, "Special", "2017-06-01"),
                    episode(303, 2, "Special", "2017-06-08")
                )
            )
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = BulkImportItem(
            query = "Tales from the Loop",
            year = 2017,
            country = "US",
            type = "tv",
            status = "watchlist",
            lists = emptyList(),
            season = 0,
            episodeTitle = "Special",
            rowIndex = 5
        )

        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.NEEDS_REVIEW, resolution.status)
        assertEquals(BulkImportReasonCode.SEASON_0_AMBIGUOUS_MATCH, resolution.reasonCode)
    }

    @Test
    fun `episode metadata conflict propagates episode_metadata_conflict`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(candidate(404, "Dark", 2017, listOf("DE"))),
            details = mapOf(404 to seriesDetails(404)),
            seasonEpisodes = mapOf(
                404 to 1 to listOf(episode(404, 1, "Alpha", "2017-12-01"))
            )
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = BulkImportItem(
            query = "Dark",
            year = 2017,
            country = "DE",
            type = "tv",
            status = "watchlist",
            lists = emptyList(),
            season = 1,
            episode = 1,
            episodeTitle = "Beta",
            rowIndex = 6
        )

        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.NOT_FOUND, resolution.status)
        assertEquals(BulkImportReasonCode.EPISODE_METADATA_CONFLICT, resolution.reasonCode)
    }

    // ---------- status-sum invariant across all buckets ----------

    @Test
    fun `status sum plus excluded equals total across all reason buckets`() {
        val importedItem = BulkImportItem("Imported", 2000, type = "movie", status = "watchlist", lists = emptyList())
        val skippedItem = BulkImportItem("Skipped", 2001, type = "movie", status = "watchlist", lists = emptyList())
        val ambiguousItem = BulkImportItem("Ambiguous", 2002, type = "movie", status = "watchlist", lists = emptyList())
        val notFoundItem = BulkImportItem("Missing", 2003, type = "movie", status = "watchlist", lists = emptyList())
        val invalidItem = BulkImportItem("Bad", 2004, type = "movie", status = "watchlist", lists = emptyList())
        val failedItem = BulkImportItem("Broken", 2005, type = "movie", status = "watchlist", lists = emptyList())
        val duplicateItem = BulkImportItem("Duplicate", 2006, type = "movie", status = "watchlist", lists = emptyList())

        val outcomes = listOf(
            BulkImportRowDiagnostic(
                rowIndex = 0, status = BulkImportStatus.IMPORTED, reasonCode = null,
                query = "Imported", year = 2000, country = null,
                seasonNumber = null, episodeNumber = null, episodeTitle = null, airDate = null,
                stage = "room_write", detail = "ok", item = importedItem
            ),
            BulkImportRowDiagnostic(
                rowIndex = 1, status = BulkImportStatus.ALREADY_EXISTS, reasonCode = null,
                query = "Skipped", year = 2001, country = null,
                seasonNumber = null, episodeNumber = null, episodeTitle = null, airDate = null,
                stage = "existing", detail = "exists", item = skippedItem
            ),
            BulkImportRowDiagnostic(
                rowIndex = 2, status = BulkImportStatus.NEEDS_REVIEW,
                reasonCode = BulkImportReasonCode.AMBIGUOUS_CANDIDATES,
                query = "Ambiguous", year = 2002, country = null,
                seasonNumber = null, episodeNumber = null, episodeTitle = null, airDate = null,
                stage = "show_lookup", detail = "ambiguous", candidateTmdbIds = listOf(1, 2),
                item = ambiguousItem
            ),
            BulkImportRowDiagnostic(
                rowIndex = 3, status = BulkImportStatus.NOT_FOUND,
                reasonCode = BulkImportReasonCode.SHOW_NOT_FOUND,
                query = "Missing", year = 2003, country = null,
                seasonNumber = null, episodeNumber = null, episodeTitle = null, airDate = null,
                stage = "show_lookup", detail = "missing", item = notFoundItem
            ),
            BulkImportRowDiagnostic(
                rowIndex = 4, status = BulkImportStatus.INVALID,
                reasonCode = BulkImportReasonCode.INVALID_SCHEMA,
                query = "Bad", year = 2004, country = null,
                seasonNumber = null, episodeNumber = null, episodeTitle = null, airDate = null,
                stage = "parse", detail = "schema", item = invalidItem
            ),
            BulkImportRowDiagnostic(
                rowIndex = 5, status = BulkImportStatus.FAILED,
                reasonCode = BulkImportReasonCode.ROOM_WRITE_FAILED,
                query = "Broken", year = 2005, country = null,
                seasonNumber = null, episodeNumber = null, episodeTitle = null, airDate = null,
                stage = "room_write", detail = "boom", item = failedItem
            ),
            BulkImportRowDiagnostic(
                rowIndex = 6, status = BulkImportStatus.DUPLICATE_IN_FILE,
                reasonCode = BulkImportReasonCode.DUPLICATE_IN_FILE,
                query = "Duplicate", year = 2006, country = null,
                seasonNumber = null, episodeNumber = null, episodeTitle = null, airDate = null,
                stage = "plan", detail = "duplicate", item = duplicateItem
            )
        )

        val summary = buildBulkImportSummary(
            total = 8,
            excludedItems = listOf("Excluded"),
            outcomes = outcomes
        )

        assertEquals(8, summary.total)
        assertEquals(1, summary.excludedCount)
        assertEquals(7, summary.statusSum)
        assertEquals(7, summary.statusCounts.values.sum())
        assertEquals(7, outcomes.size)
        assertEquals(7 + 1, summary.total)

        assertEquals(1, summary.importedCount)
        assertEquals(1, summary.skippedCount)
        assertEquals(1, summary.ambiguousCount)
        assertEquals(1, summary.notFoundItems.size)
        assertEquals(1, summary.invalidCount)
        assertEquals(1, summary.failedCount)
        assertEquals(1, summary.duplicateItems.size)

        assertEquals(1, summary.reasonCounts.getValue("ambiguous_candidates"))
        assertEquals(1, summary.reasonCounts.getValue("show_not_found"))
        assertEquals(1, summary.reasonCounts.getValue("invalid_schema"))
        assertEquals(1, summary.reasonCounts.getValue("room_write_failed"))
        assertEquals(1, summary.reasonCounts.getValue("duplicate_in_file"))
        assertEquals(5, summary.reasonCounts.values.sum())
    }

    // ---------- parser schema diagnostics ----------

    @Test
    fun `parser reports per row invalid schema instead of dropping rows`() {
        val result = BulkImportParser.parseDetailed(
            """[
                {"query": "Good Movie", "year": 2010, "type": "movie"},
                {"query": "", "year": 2011},
                {"query": "Bad Year", "year": "not-a-year"}
            ]"""
        )
        assertEquals(1, result.items.size)
        assertEquals(2, result.invalidRows.size)
        assertTrue(result.invalidRows.all {
            it.status == BulkImportStatus.INVALID &&
                it.reasonCode == BulkImportReasonCode.INVALID_SCHEMA &&
                it.stage == "parse"
        })
        assertEquals(1, result.invalidRows[0].rowIndex)
        assertEquals(2, result.invalidRows[1].rowIndex)
        assertTrue(result.invalidRows[0].toLogMessage().contains("reason=invalid_schema"))
        assertTrue(result.invalidRows[0].toLogMessage().contains("row=1"))
        assertTrue(BulkImportParser.parse("""[{"query": ""}]""").isFailure)
    }

    @Test
    fun `reason code enum is the closed set from the spec`() {
        val expected = listOf(
            "invalid_schema", "duplicate_in_file",
            "show_not_found", "ambiguous_candidates",
            "season_missing_in_tmdb", "episode_missing_in_season",
            "season_0_ambiguous_match", "episode_metadata_conflict",
            "parent_card_create_failed",
            "key_collision_in_batch", "room_write_failed",
            "firestore_write_failed", "rate_limited_or_timeout"
        )
        assertEquals(expected.size, BulkImportReasonCode.entries.size)
        expected.forEach { code ->
            assertNotNull(BulkImportReasonCode.fromCode(code), "missing reason code $code")
        }
        assertNull(BulkImportReasonCode.fromCode("not_a_real_code"))
    }

    // ---------- season 0 fallback ----------

    @Test
    fun `season 0 air_date match within one day returns found`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(candidate(101, "Show", 2020, listOf("US"))),
            details = mapOf(101 to seriesDetails(101)),
            seasonEpisodes = mapOf(
                101 to 0 to listOf(
                    season0Episode(101, 1, "Special One", "2020-06-15")
                )
            )
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = BulkImportItem(
            query = "Show", year = 2020, country = "US", type = "tv",
            status = "watchlist", lists = emptyList(),
            season = 0, airDate = "2020-06-16", rowIndex = 0
        )
        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.IMPORTED, resolution.status)
        assertNull(resolution.reasonCode)
    }

    @Test
    fun `season 0 air_date exact match returns found`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(candidate(101, "Show", 2020, listOf("US"))),
            details = mapOf(101 to seriesDetails(101)),
            seasonEpisodes = mapOf(
                101 to 0 to listOf(
                    season0Episode(101, 1, "Special One", "2020-06-15")
                )
            )
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = BulkImportItem(
            query = "Show", year = 2020, country = "US", type = "tv",
            status = "watchlist", lists = emptyList(),
            season = 0, airDate = "2020-06-15", rowIndex = 0
        )
        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.IMPORTED, resolution.status)
        assertNull(resolution.reasonCode)
    }

    @Test
    fun `season 0 air_date ambiguity emits needs_review season_0_ambiguous_match`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(candidate(101, "Show", 2020, listOf("US"))),
            details = mapOf(101 to seriesDetails(101)),
            seasonEpisodes = mapOf(
                101 to 0 to listOf(
                    season0Episode(101, 1, "Special One", "2020-06-15"),
                    season0Episode(101, 2, "Special Two", "2020-06-16")
                )
            )
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = BulkImportItem(
            query = "Show", year = 2020, country = "US", type = "tv",
            status = "watchlist", lists = emptyList(),
            season = 0, airDate = "2020-06-15", rowIndex = 0
        )
        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.NEEDS_REVIEW, resolution.status)
        assertEquals(BulkImportReasonCode.SEASON_0_AMBIGUOUS_MATCH, resolution.reasonCode)
        assertEquals(2, resolution.candidates.size)
    }

    @Test
    fun `season 0 title match returns found`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(candidate(101, "Show", 2020, listOf("US"))),
            details = mapOf(101 to seriesDetails(101)),
            seasonEpisodes = mapOf(
                101 to 0 to listOf(
                    season0Episode(101, 1, "Special One", "2020-06-15"),
                    season0Episode(101, 2, "Special Two", "2020-06-16")
                )
            )
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = BulkImportItem(
            query = "Show", year = 2020, country = "US", type = "tv",
            status = "watchlist", lists = emptyList(),
            season = 0, episodeTitle = "Special One", rowIndex = 0
        )
        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.IMPORTED, resolution.status)
        assertNull(resolution.reasonCode)
    }

    @Test
    fun `season 0 title ambiguity with overview disambiguation returns found`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(candidate(101, "Show", 2020, listOf("US"))),
            details = mapOf(101 to seriesDetails(101)),
            seasonEpisodes = mapOf(
                101 to 0 to listOf(
                    season0Episode(101, 1, "Special Episode", "2020-06-15", "dragon fire magic"),
                    season0Episode(101, 2, "Special Episode", "2020-06-16", "knight sword honor")
                )
            )
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = BulkImportItem(
            query = "Show", year = 2020, country = "US", type = "tv",
            status = "watchlist", lists = emptyList(),
            season = 0, episodeTitle = "Special Episode dragon", rowIndex = 0
        )
        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.IMPORTED, resolution.status)
        assertNull(resolution.reasonCode)
    }

    @Test
    fun `season 0 title ambiguity unresolved emits needs_review`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(candidate(101, "Show", 2020, listOf("US"))),
            details = mapOf(101 to seriesDetails(101)),
            seasonEpisodes = mapOf(
                101 to 0 to listOf(
                    season0Episode(101, 1, "Special Episode", "2020-06-15", "dragon fire"),
                    season0Episode(101, 2, "Special Episode", "2020-06-16", "dragon magic")
                )
            )
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = BulkImportItem(
            query = "Show", year = 2020, country = "US", type = "tv",
            status = "watchlist", lists = emptyList(),
            season = 0, episodeTitle = "Special Episode dragon", rowIndex = 0
        )
        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.NEEDS_REVIEW, resolution.status)
        assertEquals(BulkImportReasonCode.SEASON_0_AMBIGUOUS_MATCH, resolution.reasonCode)
        assertEquals(2, resolution.candidates.size)
    }

    @Test
    fun `season 0 episode number match returns found`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(candidate(101, "Show", 2020, listOf("US"))),
            details = mapOf(101 to seriesDetails(101)),
            seasonEpisodes = mapOf(
                101 to 0 to listOf(
                    season0Episode(101, 1, "Special One", "2020-06-15"),
                    season0Episode(101, 2, "Special Two", "2020-06-16")
                )
            ),
            singleEpisodes = mapOf(
                Triple(101, 0, 3) to season0Episode(101, 3, "Special Three", "2020-06-17")
            )
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = BulkImportItem(
            query = "Show", year = 2020, country = "US", type = "tv",
            status = "watchlist", lists = emptyList(),
            season = 0, episode = 3, rowIndex = 0
        )
        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.IMPORTED, resolution.status)
        assertNull(resolution.reasonCode)
    }

    @Test
    fun `season 0 not found after checking season emits episode_missing_in_season`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(candidate(101, "Show", 2020, listOf("US"))),
            details = mapOf(101 to seriesDetails(101)),
            seasonEpisodes = mapOf(
                101 to 0 to listOf(
                    season0Episode(101, 1, "Special One", "2020-06-15")
                )
            )
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = BulkImportItem(
            query = "Show", year = 2020, country = "US", type = "tv",
            status = "watchlist", lists = emptyList(),
            season = 0, episode = 99, rowIndex = 0
        )
        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.NOT_FOUND, resolution.status)
        assertEquals(BulkImportReasonCode.EPISODE_MISSING_IN_SEASON, resolution.reasonCode)
    }

    @Test
    fun `season 0 missing from TMDB emits season_missing_in_tmdb`() = runBlocking {
        val lookup = FakeLookup(
            series = listOf(candidate(101, "Show", 2020, listOf("US"))),
            details = mapOf(101 to seriesDetails(101)),
            seasonEpisodes = mapOf(
                101 to 0 to emptyList()
            )
        )
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val item = BulkImportItem(
            query = "Show", year = 2020, country = "US", type = "tv",
            status = "watchlist", lists = emptyList(),
            season = 0, episode = 1, rowIndex = 0
        )
        val resolution = resolver.resolveTargetDetailed(item)
        assertEquals(BulkImportStatus.NOT_FOUND, resolution.status)
        assertEquals(BulkImportReasonCode.SEASON_MISSING_IN_TMDB, resolution.reasonCode)
    }

    // ---------- parent-card vs episode key isolation ----------

    @Test
    fun `canonicalKeyForFilm separates parent card from episode keys`() {
        val parent = FilmEntity(
            id = "tv_101", tmdbId = 101, mediaType = "tv", category = "tv",
            titleUk = "Show", originalTitle = "Show", overview = "", posterUrl = null,
            year = 2020, imdbId = null, tmdbRating = null, genres = emptyList(),
            genreIds = emptyList(), countries = listOf("US"), runtimeMinutes = null,
            seasonsCount = 1, trailerKey = null, isWatched = false, isRewatch = false,
            customLists = emptyList(), addedBy = "user", addedByUid = "uid",
            addedAt = 1000L, updatedAt = 1000L, isPersonal = true,
            imdbRating = null,
            seasonNumber = 0, episodeNumber = 0
        )
        val episode = FilmEntity(
            id = "tv_101_S0E1", tmdbId = 101, mediaType = "tv", category = "tv",
            titleUk = "Show: Special One", originalTitle = "Special One", overview = "",
            posterUrl = null, year = 2020, imdbId = null, imdbRating = null, tmdbRating = null,
            genres = emptyList(), genreIds = emptyList(), countries = listOf("US"),
            runtimeMinutes = null, seasonsCount = 1, trailerKey = null,
            isWatched = false, isRewatch = false, customLists = emptyList(),
            addedBy = "user", addedByUid = "uid", addedAt = 1000L, updatedAt = 1000L,
            isPersonal = true, seasonNumber = 0, episodeNumber = 1,
            parentTmdbId = 101, parentCanonicalKey = "tv_101",
            seriesStackKey = "tv_101"
        )

        val parentKey = canonicalKeyForFilm(parent)
        val episodeKey = canonicalKeyForFilm(episode)

        assertEquals("tv_101", parentKey)
        assertEquals("tv_101_S0E1", episodeKey)
        assertNotEquals(parentKey, episodeKey)

        // Legacy tt key must not collide with episode key
        val parentWithImdb = parent.copy(imdbId = "tt1234567")
        assertEquals("tt1234567", canonicalKeyForFilm(parentWithImdb))
        assertNotEquals("tt1234567", canonicalKeyForFilm(episode))

        assertEquals("tv_101_S0E1", canonicalEpisodeKey(101, 0, 1))
        assertEquals("tv_101", canonicalSeriesKey(null, 101))
    }

    // ---------- post-write summary ordering ----------

    @Test
    fun `summary status counts equal outcome count after writes`() {
        val importedItem = BulkImportItem("A", 2000, type = "movie", status = "watchlist", lists = emptyList())
        val notFoundItem = BulkImportItem("B", 2001, type = "tv", status = "watchlist", lists = emptyList(), season = 0, episode = 1)

        val outcomes = listOf(
            BulkImportRowDiagnostic(
                rowIndex = 0, status = BulkImportStatus.IMPORTED, reasonCode = null,
                query = "A", year = 2000, country = null,
                seasonNumber = null, episodeNumber = null, episodeTitle = null, airDate = null,
                stage = "room_write", detail = "imported", item = importedItem
            ),
            BulkImportRowDiagnostic(
                rowIndex = 1, status = BulkImportStatus.NOT_FOUND, reasonCode = BulkImportReasonCode.EPISODE_MISSING_IN_SEASON,
                query = "B", year = 2001, country = null,
                seasonNumber = 0, episodeNumber = 1, episodeTitle = null, airDate = null,
                stage = "episode_lookup", detail = "missing", item = notFoundItem,
                seriesTmdbId = 101
            )
        )

        val summary = buildBulkImportSummary(
            total = 2,
            excludedItems = emptyList(),
            outcomes = outcomes
        )

        // Summary is finalized only after all writes complete; status counts must balance.
        assertEquals(2, summary.total)
        assertEquals(2, summary.statusSum)
        assertEquals(1, summary.importedCount)
        assertEquals(1, summary.notFoundItems.size)
        assertEquals(1, summary.statusCounts.getValue(BulkImportStatus.NOT_FOUND))
        assertEquals(1, summary.reasonCounts.getValue("episode_missing_in_season"))
    }

    // ---------- helpers ----------

    private fun candidate(
        id: Int,
        title: String,
        year: Int,
        countries: List<String>
    ): TmdbSearchResult = TmdbSearchResult(
        tmdbId = id,
        mediaType = "tv",
        title = title,
        originalTitle = title,
        overview = "",
        posterPath = null,
        year = year,
        firstAirDate = "$year-01-01",
        voteAverage = 8.0,
        genreIds = emptyList(),
        originCountries = countries
    )

    private fun seriesDetails(id: Int): TmdbDetailedItem = TmdbDetailedItem(
        tmdbId = id,
        mediaType = "tv",
        titleUk = "Show $id",
        originalTitle = "Show $id",
        overviewUk = "",
        overviewEn = "",
        posterUrl = null,
        year = 2000,
        imdbId = null,
        tmdbRating = null,
        genres = emptyList(),
        genreIds = emptyList(),
        countries = listOf("US"),
        runtimeMinutes = null,
        seasonsCount = 1,
        trailerKey = null
    )

    private fun movieTarget(id: Int) = ResolvedBulkImportTarget(
        tmdbId = id,
        mediaType = "movie",
        imdbId = null,
        details = TmdbDetailedItem(
            tmdbId = id,
            mediaType = "movie",
            titleUk = "Movie $id",
            originalTitle = "Movie $id",
            overviewUk = "",
            overviewEn = "",
            posterUrl = null,
            year = 2000,
            imdbId = null,
            tmdbRating = null,
            genres = emptyList(),
            genreIds = emptyList(),
            countries = listOf("US"),
            runtimeMinutes = null,
            seasonsCount = null,
            trailerKey = null
        ),
        canonicalKey = canonicalMovieKey(null, id)
    )

    private fun tvItem(
        query: String,
        year: Int,
        country: String?,
        season: Int?,
        episode: Int?,
        rowIndex: Int = 0
    ): BulkImportItem = BulkImportItem(
        query = query,
        year = year,
        country = country,
        type = "tv",
        status = "watchlist",
        lists = emptyList(),
        season = season,
        episode = episode,
        rowIndex = rowIndex
    )

    private fun episode(
        seriesId: Int,
        number: Int,
        name: String,
        airDate: String
    ): TmdbEpisodeInfo = TmdbEpisodeInfo(
        tmdbId = seriesId * 1000 + number,
        seriesTmdbId = seriesId,
        seasonNumber = 1,
        episodeNumber = number,
        name = name,
        originalName = name,
        overview = "",
        airDate = airDate,
        voteAverage = 7.0,
        voteCount = 100,
        runtimeMinutes = 42
    )

    private fun season0Episode(
        seriesId: Int,
        number: Int,
        name: String,
        airDate: String,
        overview: String = ""
    ): TmdbEpisodeInfo = TmdbEpisodeInfo(
        tmdbId = seriesId * 1000 + number,
        seriesTmdbId = seriesId,
        seasonNumber = 0,
        episodeNumber = number,
        name = name,
        originalName = name,
        overview = overview,
        airDate = airDate,
        voteAverage = 7.0,
        voteCount = 100,
        runtimeMinutes = 42
    )

    private class FakeLookup(
        private val series: List<TmdbSearchResult>,
        private val movies: List<TmdbSearchResult> = emptyList(),
        private val details: Map<Int, TmdbDetailedItem> = emptyMap(),
        private val seasonEpisodes: Map<Pair<Int, Int>, List<TmdbEpisodeInfo>> = emptyMap(),
        private val singleEpisodes: Map<Triple<Int, Int, Int>, TmdbEpisodeInfo> = emptyMap()
    ) : BulkImportLookup {
        override suspend fun search(
            query: String,
            mediaType: String,
            year: Int?,
            apiKey: String
        ): List<TmdbSearchResult> = if (mediaType == "tv") series else movies

        override suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult? = null

        override suspend fun fetchDetails(
            tmdbId: Int,
            mediaType: String,
            apiKey: String
        ): TmdbDetailedItem = details[tmdbId] ?: error("No details for $tmdbId")

        override suspend fun fetchEpisode(
            seriesTmdbId: Int,
            seasonNumber: Int,
            episodeNumber: Int,
            apiKey: String
        ): TmdbEpisodeInfo? = singleEpisodes[Triple(seriesTmdbId, seasonNumber, episodeNumber)]

        override suspend fun fetchSeasonEpisodes(
            seriesTmdbId: Int,
            seasonNumber: Int,
            apiKey: String
        ): List<TmdbEpisodeInfo> = seasonEpisodes[seriesTmdbId to seasonNumber] ?: emptyList()
    }
}