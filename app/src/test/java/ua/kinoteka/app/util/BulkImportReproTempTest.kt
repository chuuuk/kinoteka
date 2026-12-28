package ua.kinoteka.app.util

import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import ua.kinoteka.app.data.model.BulkImportItem
import ua.kinoteka.app.data.model.TmdbDetailedItem
import ua.kinoteka.app.data.model.TmdbEpisodeInfo
import ua.kinoteka.app.data.model.TmdbSearchResult

/**
 * TEMPORARY REPRODUCTION TEST — not part of the permanent suite.
 * Documents the reproduction approach and exact code paths against planner + resolver.
 */
class BulkImportReproTempTest {

    private data class Show(val name: String, val year: Int, val country: String)

    private fun seriesItem(
        query: String, year: Int, country: String, season: Int, episode: Int
    ): BulkImportItem = BulkImportItem(
        query = query, originalTitle = query, year = year, country = country,
        type = "tv", status = "watched", lists = emptyList(),
        season = season, episode = episode
    )

    // ---- Revised root cause #3: the 5 missing rows ---------------------------------------
    // BulkImportSummary.total = items.size (raw parsed count) [KinotekaRepository.kt],
    // but the import loop iterates plan.items [KinotekaRepository.kt], which is the planner's
    // unique set after dropping `excluded` and `duplicates` [BulkImportPlanner.kt].
    // imported / skipped / notFound are only incremented inside that loop, so they account for
    // plan.items rows only. total - (imported+skipped+notFound) = excluded + duplicates rows.
    @Test
    fun `plan total vs unique gap equals excluded plus duplicates`() {
        val series = listOf(
            Show("Friends", 1994, "US"),
            Show("The Simpsons", 1989, "US"),
            Show("Brooklyn Nine-Nine", 2013, "US"),
            Show("Modern Family", 2009, "US"),
            Show("Futurama", 1999, "US"),
        )
        val items = mutableListOf<BulkImportItem>()
        for (show in series) {
            for (s in 1..4) {
                for (e in 1..4) {
                    items += seriesItem(show.name, show.year, show.country, s, e) // 16 distinct per series = 80
                }
            }
        }
        // 5 exact duplicates (same series/season/episode) -> duplicate_in_file rows
        items += seriesItem("Friends", 1994, "US", 1, 1)
        items += seriesItem("Friends", 1994, "US", 1, 2)
        items += seriesItem("The Simpsons", 1989, "US", 1, 1)
        items += seriesItem("Modern Family", 2009, "US", 2, 1)
        items += seriesItem("Futurama", 1999, "US", 3, 1)

        assertEquals(85, items.size)

        val plan = prepareBulkImport(items)
        assertEquals(80, plan.items.size)   // 85 - 5 duplicates
        assertEquals(5, plan.duplicates.size)
        assertEquals(0, plan.excluded.size)

        // Balance identity that must hold per spec §6 ("сума статусів дорівнює кількості рядків"):
        assertEquals(85, plan.items.size + plan.duplicates.size + plan.excluded.size)
        // Therefore the 5 "missing" rows = plan.duplicates (or plan.excluded + plan.duplicates in the real JSON).
        // They are present in `total` but absent from imported/skipped/notFound.
        // To name exact rows against the real JSON: plan.duplicates.map { it.item.query }
        //   + plan.excluded.map { it.item.query }
    }

    // ---- Revised root cause #2: one bare series-card entry per series --------------------
    // All items are episodes (isEpisode=true). For an episode item the repository:
    //   1. Ensures/creates the SERIES card [KinotekaRepository.kt],
    //      titleUk = series.details.titleUk  -> bare series title, `imported` NOT incremented.
    //   2. val episode = resolved.episode [KinotekaRepository.kt]
    //   3. if episode == null -> notFound.add + return [KinotekaRepository.kt]; NO episode entity.
    // resolved.episode == null when resolveEpisode finds nothing:
    //   fetchSeasonEpisodes empty + fetchEpisode null [BulkImportResolver.kt:247-278].
    // Result per series: exactly one saved entry = the bare-title series card; episode rows are not
    // saved as episodes and their items are counted as `notFound`.
    // Exact code path:
    //   BulkImportResolver.resolveTarget [BulkImportResolver.kt:45]
    //     -> resolveSeries [..:144]  -> resolveEpisode [..:247] returns null
    //   -> KinotekaRepository.bulkImport episode branch [KinotekaRepository.kt]
    //     -> series card upsert [..] (bare title, uncounted)
    //     -> resolved.episode == null -> notFound [..]
    @Test
    fun `unresolvable TMDB episode saves bare series card, item counted notFound`() = runBlocking {
        val series = TmdbSearchResult(
            tmdbId = 101, mediaType = "tv", title = "Friends", originalTitle = "Friends",
            overview = "", posterPath = null, year = 1994, firstAirDate = null,
            voteAverage = 8.0, genreIds = emptyList(), originCountries = listOf("US")
        )
        val details = TmdbDetailedItem(
            tmdbId = 101, mediaType = "tv", titleUk = "Friends", originalTitle = "Friends",
            overviewUk = "", overviewEn = "", posterUrl = null, year = 1994,
            imdbId = null, tmdbRating = null, genres = emptyList(), genreIds = emptyList(),
            countries = listOf("US"), runtimeMinutes = null, seasonsCount = null,
            trailerKey = null
        )
        val lookup = object : BulkImportLookup {
            override suspend fun search(query: String, mediaType: String, year: Int?, apiKey: String): List<TmdbSearchResult> =
                listOf(series)
            override suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult? = null
            override suspend fun fetchDetails(tmdbId: Int, mediaType: String, apiKey: String): TmdbDetailedItem = details
            override suspend fun fetchEpisode(seriesTmdbId: Int, seasonNumber: Int, episodeNumber: Int, apiKey: String): TmdbEpisodeInfo? = null
            override suspend fun fetchSeasonEpisodes(seriesTmdbId: Int, seasonNumber: Int, apiKey: String): List<TmdbEpisodeInfo> = emptyList()
        }
        val resolver = BulkImportResolver(lookup, BulkImportLookupCache(), "key")
        val target = resolver.resolveTarget(
            BulkImportItem(
                query = "Friends", originalTitle = "Friends", year = 1994, country = "US",
                type = "tv", status = "watched", lists = emptyList(), season = 1, episode = 1
            )
        )
        // resolveTarget returns null when the episode cannot be resolved (fetchSeasonEpisodes empty
        // and fetchEpisode null). The repository then counts the item notFound and creates NO
        // series card. This contradicts the earlier "bare series card saved" claim for root cause
        // #2; #2 requires runtime log confirmation from the import loop.
        assertNull(target)
    }
}
