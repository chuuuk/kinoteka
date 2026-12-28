package ua.kinoteka.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ua.kinoteka.app.data.model.BulkImportItem
import ua.kinoteka.app.data.model.TmdbSearchResult

class BulkImportSeriesArchitectureTest {

    private fun tvCandidate(
        tmdbId: Int,
        title: String,
        originalTitle: String = title,
        year: Int = 2005,
        countries: List<String> = listOf("US"),
        originalLanguage: String = "en",
        voteCount: Int = 5000,
        popularity: Double = 80.0
    ) = TmdbSearchResult(
        tmdbId = tmdbId,
        mediaType = "tv",
        title = title,
        originalTitle = originalTitle,
        overview = "",
        posterPath = null,
        year = year,
        voteAverage = 8.0,
        genreIds = emptyList(),
        popularity = popularity,
        voteCount = voteCount,
        originCountries = countries,
        originalLanguage = originalLanguage
    )

    @Test
    fun groupsMultipleEpisodesIntoSingleSeriesGroupIgnoringEpisodeYears() {
        val items = listOf(
            BulkImportItem(
                query = "How I Met Your Mother",
                originalTitle = "How I Met Your Mother",
                year = 2006, // episode year, NOT series start year
                country = "US",
                type = "tv",
                status = "watched",
                lists = emptyList(),
                season = 2,
                episode = 10
            ),
            BulkImportItem(
                query = "How I Met Your Mother",
                originalTitle = "How I Met Your Mother",
                year = 2007, // episode year
                country = "US",
                type = "tv",
                status = "rewatch",
                lists = emptyList(),
                season = 2,
                episode = 11
            )
        )

        val plan = prepareBulkImport(items)
        val groups = groupImportItemsBySeries(plan)

        assertEquals(1, groups.size)
        assertEquals(2, groups[0].items.size)
        assertEquals(2006, groups[0].seriesStartYear)
        assertEquals("How I Met Your Mother", groups[0].originalTitle)
        assertEquals("US", groups[0].preferredCountryIso)
    }

    @Test
    fun rejectsUnrequestedRussianRemakeInFavorOfUsOriginal() {
        val usOriginal = tvCandidate(
            tmdbId = 1100,
            title = "Як я зустрів вашу маму",
            originalTitle = "How I Met Your Mother",
            year = 2005,
            countries = listOf("US"),
            originalLanguage = "en",
            voteCount = 4500
        )
        val ruRemake = tvCandidate(
            tmdbId = 9999,
            title = "Як я зустрів вашу маму",
            originalTitle = "Как я встретил вашу маму",
            year = 2010,
            countries = listOf("RU"),
            originalLanguage = "ru",
            voteCount = 15
        )

        val rankedDefault = rankTmdbCandidates(
            candidates = listOf(ruRemake, usOriginal),
            query = "Як я зустрів вашу маму",
            year = null,
            mediaType = "tv",
            preferredCountryIso = null
        )
        assertEquals(1100, rankedDefault.first().tmdbId)

        val rankedRuExplicit = rankTmdbCandidates(
            candidates = listOf(usOriginal, ruRemake),
            query = "Как я встретил вашу маму",
            year = 2010,
            mediaType = "tv",
            preferredCountryIso = "RU"
        )
        assertEquals(9999, rankedRuExplicit.first().tmdbId)
    }

    @Test
    fun penalizesLowVoteParodyAndSpinOffClones() {
        val original = tvCandidate(
            tmdbId = 2316,
            title = "The Office",
            year = 2005,
            countries = listOf("US"),
            voteCount = 4200
        )
        val parody = tvCandidate(
            tmdbId = 88888,
            title = "The Office Parody Special",
            year = 2005,
            countries = listOf("US"),
            voteCount = 4
        )

        val ranked = rankTmdbCandidates(
            candidates = listOf(parody, original),
            query = "The Office",
            year = 2005,
            mediaType = "tv"
        )
        assertEquals(2316, ranked.first().tmdbId)
    }

    @Test
    fun separatesUsAndGbSeriesGroupsByCanonicalParentKey() {
        val items = listOf(
            BulkImportItem(
                query = "The Office",
                originalTitle = "The Office",
                year = 2001,
                country = "GB",
                type = "tv",
                status = "watched",
                lists = listOf("UK Comedy")
            ),
            BulkImportItem(
                query = "The Office",
                originalTitle = "The Office",
                year = 2005,
                country = "US",
                type = "tv",
                status = "watched",
                lists = listOf("US Comedy")
            ),
            BulkImportItem(
                query = "The Office",
                originalTitle = "The Office",
                year = 2006, // episode year
                country = "US",
                type = "tv",
                status = "rewatch",
                lists = listOf("Favorites"),
                season = 2,
                episode = 10
            )
        )

        val plan = prepareBulkImport(items)
        val groups = groupImportItemsBySeries(plan)

        assertEquals(2, groups.size)
        val gbGroup = groups.first { it.preferredCountryIso == "GB" }
        val usGroup = groups.first { it.preferredCountryIso == "US" }
        assertEquals(1, gbGroup.items.size)
        assertEquals(2, usGroup.items.size)
        assertEquals(2005, usGroup.seriesStartYear)
        assertEquals(listOf("Favorites"), usGroup.items.first { it.isEpisode }.item.lists)
    }
}
