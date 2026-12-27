package ua.kinoteka.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import ua.kinoteka.app.data.model.BulkImportItem
import ua.kinoteka.app.data.model.TmdbSearchResult

class SeriesStackArchitectureTest {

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
    fun `multiple episodes across different air years produce single parent lookup and unified stack`() {
        val items = listOf(
            BulkImportItem(
                query = "Friends",
                originalTitle = "Friends",
                year = 1994,
                country = "US",
                type = "tv",
                status = "watched",
                lists = emptyList(),
                season = 1,
                episode = 10
            ),
            BulkImportItem(
                query = "Friends",
                originalTitle = "Friends",
                year = 2000,
                country = "US",
                type = "tv",
                status = "watched",
                lists = emptyList(),
                season = 7,
                episode = 10
            ),
            BulkImportItem(
                query = "Friends",
                originalTitle = "Friends",
                year = 2002,
                country = "US",
                type = "tv",
                status = "watched",
                lists = emptyList(),
                season = 9,
                episode = 10
            )
        )

        val plan = prepareBulkImport(items)
        val groups = groupImportItemsBySeries(plan)

        assertEquals(1, groups.size)
        assertEquals(3, groups[0].items.size)
        assertEquals("Friends", groups[0].originalTitle)
        assertEquals("US", groups[0].preferredCountryIso)
    }

    @Test
    fun `animated series follow exact same series season episode linking`() {
        val items = listOf(
            BulkImportItem(
                query = "The Simpsons",
                originalTitle = "The Simpsons",
                year = 1989,
                country = "US",
                type = "tv",
                status = "watched",
                lists = emptyList(),
                season = 1,
                episode = 1
            ),
            BulkImportItem(
                query = "Futurama",
                originalTitle = "Futurama",
                year = 1999,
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

        assertEquals(2, groups.size)
        assertEquals("The Simpsons", groups[0].originalTitle)
        assertEquals("Futurama", groups[1].originalTitle)
    }

    @Test
    fun `anti adaptation mapping rejects foreign remakes for office and how i met your mother`() {
        val usOffice = tvCandidate(2316, "The Office", "The Office", 2005, listOf("US"), "en", 8000)
        val ruOffice = tvCandidate(24876, "Офис", "Ofis", 2010, listOf("RU"), "ru", 10)

        val rankedOffice = rankTmdbCandidates(
            candidates = listOf(ruOffice, usOffice),
            query = "The Office",
            year = 2005,
            mediaType = "tv",
            preferredCountryIso = "US"
        )
        assertEquals(2316, rankedOffice.first().tmdbId)

        val usHimym = tvCandidate(1100, "How I Met Your Mother", "How I Met Your Mother", 2005, listOf("US"), "en", 6000)
        val ruHimym = tvCandidate(9999, "Как я встретил вашу маму", "Kak ya vstrel", 2010, listOf("RU"), "ru", 15)

        val rankedHimym = rankTmdbCandidates(
            candidates = listOf(ruHimym, usHimym),
            query = "How I Met Your Mother",
            year = 2005,
            mediaType = "tv",
            preferredCountryIso = "US"
        )
        assertEquals(1100, rankedHimym.first().tmdbId)
    }
}
