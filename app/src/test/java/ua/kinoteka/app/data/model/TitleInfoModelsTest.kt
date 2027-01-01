package ua.kinoteka.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleInfoModelsTest {

    @Test
    fun contentTypeDetection_checksAnimeFirst() {
        // Animation + Japanese => Anime (both movie and tv)
        assertEquals(
            TitleInfoContentType.ANIME,
            resolveTitleInfoContentType("tv", listOf(16, 18), "ja")
        )
        assertEquals(
            TitleInfoContentType.ANIME,
            resolveTitleInfoContentType("movie", listOf(16), "JA")
        )
        assertEquals("Про аніме", TitleInfoContentType.ANIME.headerTitle)
        assertEquals("Ролі озвучували", TitleInfoContentType.ANIME.castSectionTitle)

        // Animation + non-Japanese => Animated series / Animated movie
        assertEquals(
            TitleInfoContentType.ANIMATED_SERIES,
            resolveTitleInfoContentType("tv", listOf(16, 35), "en")
        )
        assertEquals("Про мультсеріал", TitleInfoContentType.ANIMATED_SERIES.headerTitle)
        assertEquals("Ролі озвучували", TitleInfoContentType.ANIMATED_SERIES.castSectionTitle)

        assertEquals(
            TitleInfoContentType.ANIMATED_MOVIE,
            resolveTitleInfoContentType("movie", listOf(16, 10751), "en")
        )
        assertEquals("Про мультфільм", TitleInfoContentType.ANIMATED_MOVIE.headerTitle)
        assertEquals("Ролі озвучували", TitleInfoContentType.ANIMATED_MOVIE.castSectionTitle)

        // Non-animation => Series / Movie
        assertEquals(
            TitleInfoContentType.SERIES,
            resolveTitleInfoContentType("tv", listOf(18, 80), "en")
        )
        assertEquals("Про серіал", TitleInfoContentType.SERIES.headerTitle)
        assertEquals("У головних ролях", TitleInfoContentType.SERIES.castSectionTitle)

        assertEquals(
            TitleInfoContentType.MOVIE,
            resolveTitleInfoContentType("movie", listOf(18, 53), "en")
        )
        assertEquals("Про фільм", TitleInfoContentType.MOVIE.headerTitle)
        assertEquals("У головних ролях", TitleInfoContentType.MOVIE.castSectionTitle)
    }

    @Test
    fun slotHiding_hidesRowsWhenPrimaryAndFallbackAreMissing() {
        val emptyDetails = TitleInfoDetails(
            tmdbId = 1,
            mediaType = "tv",
            originalLanguage = "",
            status = null,
            firstAirDate = null,
            episodeRunTimeMinutes = null,
            directors = emptyList(),
            creators = emptyList(),
            networks = emptyList(),
            studios = emptyList(),
            ageRating = null,
            awards = "N/A"
        )
        assertTrue(emptyDetails.toInfoRows().isEmpty())
    }

    @Test
    fun slotFallbacks_workForTvSeries() {
        val details = TitleInfoDetails(
            tmdbId = 2,
            mediaType = "tv",
            originalLanguage = "en",
            status = null,
            firstAirDate = "2024-05-10",
            episodeRunTimeMinutes = 45,
            directors = listOf(TitleInfoPerson(id = 10, name = "Режисер Тест")),
            creators = emptyList(),
            networks = emptyList(),
            studios = listOf(TitleInfoCompany(id = 20, name = "Студія Тест", isNetwork = false)),
            ageRating = TitleInfoAgeRating("TV-MA", "US")
        )
        val rows = details.toInfoRows()
        val labels = rows.map { it.label }
        assertEquals(
            listOf("Режисер", "Тривалість серії", "Віковий рейтинг", "Дата прем’єри", "Студія", "Мова оригіналу"),
            labels
        )
        assertEquals("18+ (US TV-MA)", (rows[2].value as TitleInfoRowValue.Plain).text)
        assertEquals("Англійська", (rows[5].value as TitleInfoRowValue.Plain).text)
    }

    @Test
    fun ageRatingFallback_prefersUaOverUsWithUkrainianBadgeMapping() {
        val uaAndUs = TitleInfoDetails.selectPreferredAgeRating(
            listOf("US" to "PG-13", "UA" to "16+")
        )
        assertEquals("UA", uaAndUs?.region)
        assertEquals("16+", uaAndUs?.displayText)

        assertEquals("0+ (US G)", TitleInfoAgeRating("G", "US").displayText)
        assertEquals("0+ (US TV-G)", TitleInfoAgeRating("TV-G", "US").displayText)
        assertEquals("0+ (US TV-Y)", TitleInfoAgeRating("TV-Y", "US").displayText)
        assertEquals("6+ (US PG)", TitleInfoAgeRating("PG", "US").displayText)
        assertEquals("12+ (US TV-PG)", TitleInfoAgeRating("TV-PG", "US").displayText)
        assertEquals("13+ (US PG-13)", TitleInfoAgeRating("PG-13", "US").displayText)
        assertEquals("16+ (US TV-14)", TitleInfoAgeRating("TV-14", "US").displayText)
        assertEquals("16+ (US R)", TitleInfoAgeRating("R", "US").displayText)
        assertEquals("18+ (US NC-17)", TitleInfoAgeRating("NC-17", "US").displayText)
        assertEquals("18+ (US TV-MA)", TitleInfoAgeRating("TV-MA", "US").displayText)

        val none = TitleInfoDetails.selectPreferredAgeRating(
            listOf("DE" to "12", "FR" to "16")
        )
        assertNull(none)
    }

    @Test
    fun awardsLocalization_handlesPluralizationAndFallback() {
        assertEquals(
            "1 Оскар · 3 перемоги · 5 номінацій",
            TitleInfoDetails.localizeAwardsUk("Won 1 Oscar. 3 wins & 5 nominations total")
        )
        assertEquals(
            "2 Оскари · 1 перемога · 2 номінації",
            TitleInfoDetails.localizeAwardsUk("Won 2 Oscars. 1 win & 2 nominations total")
        )
        assertEquals(
            "5 Оскарів · 14 перемог · 11 номінацій",
            TitleInfoDetails.localizeAwardsUk("Won 5 Oscars. 14 wins & 11 nominations")
        )
        assertEquals(
            "2 номінації на Оскар · 10 перемог",
            TitleInfoDetails.localizeAwardsUk("Nominated for 2 Oscars. 10 wins total")
        )
        assertEquals(
            "Special Jury Prize",
            TitleInfoDetails.localizeAwardsUk("Special Jury Prize")
        )
    }

    @Test
    fun blockOrder_includesTitleInfoFirstByDefault() {
        assertEquals(
            listOf(
                SeriesAccordionBlock.TITLE_INFO,
                SeriesAccordionBlock.SEASONS,
                SeriesAccordionBlock.SIMILAR
            ),
            SeriesAccordionBlock.defaultOrder
        )
        // Legacy saved order without title_info automatically prepends TITLE_INFO
        assertEquals(
            listOf(
                SeriesAccordionBlock.TITLE_INFO,
                SeriesAccordionBlock.SEASONS,
                SeriesAccordionBlock.SIMILAR
            ),
            SeriesAccordionBlock.normalizeOrder(listOf("seasons", "similar"))
        )
        // Custom order preserves user placement
        assertEquals(
            listOf(
                SeriesAccordionBlock.SEASONS,
                SeriesAccordionBlock.TITLE_INFO,
                SeriesAccordionBlock.SIMILAR
            ),
            SeriesAccordionBlock.normalizeOrder(listOf("seasons", "title_info", "similar"))
        )
    }

    @Test
    fun personInitials_andProfileUrlWork() {
        val person = TitleInfoPerson(id = 1, name = "Меттью Ріс", profilePath = "/abc.jpg")
        assertEquals("МР", person.initials)
        assertEquals("https://image.tmdb.org/t/p/w185/abc.jpg", person.profileUrl)

        val noPhoto = TitleInfoPerson(id = 2, name = "Кейт О’Флінн", profilePath = null)
        assertNull(noPhoto.profileUrl)
        assertEquals(2, noPhoto.initials.length)
    }

    @Test
    fun showTitleInfoToggle_defaultsToEnabled() {
        val defaults = ua.kinoteka.app.data.preferences.UserPreferences()
        assertTrue(defaults.showTitleInfo)
        assertEquals(false, defaults.hasNonDefaultLocalSettings)

        val disabled = defaults.copy(showTitleInfo = false)
        assertTrue(disabled.hasNonDefaultLocalSettings)
    }
}
