package ua.kinoteka.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.ui.components.isFilmShared

class SharedLibraryReuseHelperTest {

    private fun makeFilm(
        tmdbId: Int = 550,
        mediaType: String = "movie",
        isWatched: Boolean = false,
        inWatchlist: Boolean = true,
        customLists: List<String> = emptyList(),
        isPersonal: Boolean = true
    ): FilmEntity = FilmEntity(
        id = "${mediaType}_$tmdbId",
        tmdbId = tmdbId,
        mediaType = mediaType,
        category = if (mediaType == "tv") "tv" else "movie",
        titleUk = "Тест",
        originalTitle = "Test",
        overview = "",
        posterUrl = null,
        year = 2024,
        imdbId = null,
        imdbRating = null,
        tmdbRating = 8.0,
        genres = emptyList(),
        genreIds = emptyList(),
        countries = emptyList(),
        runtimeMinutes = 120,
        seasonsCount = null,
        trailerKey = null,
        isWatched = isWatched,
        isRewatch = false,
        customLists = customLists,
        addedBy = "User",
        addedAt = 1L,
        isPersonal = isPersonal,
        inWatchlist = inWatchlist
    )

    @Test
    fun canonicalId_reusesExactSharedOrPeerId() {
        val id = SharedLibraryReuseHelper.resolveCanonicalId(
            mediaType = "tv",
            tmdbId = 1399,
            existingSharedIds = setOf("tv_1399"),
            peerFilmIds = emptySet()
        )
        assertEquals("tv_1399", id)
    }

    @Test
    fun sharedItemNotInPersonal_isSelectableWithSharedBadgeAndNoAddToSelfText() {
        val res = SharedLibraryReuseHelper.evaluateShareItem(
            mediaType = "movie",
            tmdbId = 550,
            targetTab = ShareTargetTab.WATCHLIST,
            personalFilmsById = emptyMap(),
            sharedFilmIds = setOf("movie_550"),
            peerFilmIds = emptySet()
        )
        assertTrue(res.canSelect)
        assertTrue(res.isShared)
        assertEquals(ShareAddStatus.SHARED_ADD_TO_ME, res.status)
        assertNull(res.statusText)
    }

    @Test
    fun peerItemNotInPersonal_isSelectableWhenTargetIsWatched() {
        val res = SharedLibraryReuseHelper.evaluateShareItem(
            mediaType = "tv",
            tmdbId = 999,
            targetTab = ShareTargetTab.WATCHED,
            personalFilmsById = emptyMap(),
            sharedFilmIds = emptySet(),
            peerFilmIds = setOf("tv_999")
        )
        assertTrue(res.canSelect)
        assertTrue(res.isShared)
        assertNull(res.statusText)
    }

    @Test
    fun existingWatchlistItem_whenAddingToWatched_isSelectableNotDuplicate() {
        val film = makeFilm(tmdbId = 550, isWatched = false, inWatchlist = true)
        val res = SharedLibraryReuseHelper.evaluateShareItem(
            mediaType = "movie",
            tmdbId = 550,
            targetTab = ShareTargetTab.WATCHED,
            personalFilmsById = mapOf(film.id to film),
            sharedFilmIds = setOf("movie_550"),
            peerFilmIds = emptySet()
        )
        assertTrue(res.canSelect)
        assertTrue(res.isShared)
        assertEquals(ShareAddStatus.CAN_MOVE_TO_WATCHED, res.status)
        assertEquals("Можна в переглянуті", res.statusText)
    }

    @Test
    fun existingWatchlistItem_whenAddingToWatchlist_isLockedAsDuplicate() {
        val film = makeFilm(tmdbId = 550, isWatched = false, inWatchlist = true)
        val res = SharedLibraryReuseHelper.evaluateShareItem(
            mediaType = "movie",
            tmdbId = 550,
            targetTab = ShareTargetTab.WATCHLIST,
            personalFilmsById = mapOf(film.id to film),
            sharedFilmIds = emptySet(),
            peerFilmIds = emptySet()
        )
        assertFalse(res.canSelect)
        assertEquals(ShareAddStatus.DUPLICATE_LOCKED, res.status)
    }

    @Test
    fun alreadyWatchedItem_isLockedOnlyForWatchedOrExistingCustomList() {
        val film = makeFilm(tmdbId = 550, isWatched = true, inWatchlist = false, customLists = listOf("Класика"))
        val resWatched = SharedLibraryReuseHelper.evaluateShareItem(
            mediaType = "movie",
            tmdbId = 550,
            targetTab = ShareTargetTab.WATCHED,
            personalFilmsById = mapOf(film.id to film),
            sharedFilmIds = setOf("movie_550"),
            peerFilmIds = emptySet()
        )
        val resSameCustom = SharedLibraryReuseHelper.evaluateShareItem(
            mediaType = "movie",
            tmdbId = 550,
            targetTab = "Класика",
            personalFilmsById = mapOf(film.id to film),
            sharedFilmIds = setOf("movie_550"),
            peerFilmIds = emptySet()
        )
        val resOtherCustom = SharedLibraryReuseHelper.evaluateShareItem(
            mediaType = "movie",
            tmdbId = 550,
            targetTab = "Улюблене",
            personalFilmsById = mapOf(film.id to film),
            sharedFilmIds = setOf("movie_550"),
            peerFilmIds = emptySet()
        )
        assertFalse(resWatched.canSelect)
        assertFalse(resSameCustom.canSelect)
        assertTrue(resOtherCustom.canSelect)
        assertEquals(ShareAddStatus.DUPLICATE_LOCKED, resWatched.status)
        assertEquals(ShareAddStatus.DUPLICATE_LOCKED, resSameCustom.status)
        assertEquals(ShareAddStatus.CAN_ADD_TO_CUSTOM_LIST, resOtherCustom.status)
    }

    @Test
    fun existingTargetTabsForFilm_highlightsExactTabsForChipRow() {
        val film = makeFilm(tmdbId = 550, isWatched = false, inWatchlist = true, customLists = listOf("Топ", "Вечір"))
        val tabs = SharedLibraryReuseHelper.existingTargetTabsForFilm(film)
        assertEquals(setOf(ShareTargetTab.WATCHLIST, "Топ", "Вечір"), tabs)

        val watched = makeFilm(tmdbId = 551, isWatched = true, inWatchlist = false, customLists = listOf("Класика"))
        assertEquals(setOf(ShareTargetTab.WATCHED, "Класика"), SharedLibraryReuseHelper.existingTargetTabsForFilm(watched))

        assertTrue(SharedLibraryReuseHelper.existingTargetTabsForFilm(null).isEmpty())
    }

    @Test
    fun brandNewItem_isSelectableWithoutSharedBadge() {
        val res = SharedLibraryReuseHelper.evaluateShareItem(
            mediaType = "movie",
            tmdbId = 12345,
            targetTab = ShareTargetTab.WATCHLIST,
            personalFilmsById = emptyMap(),
            sharedFilmIds = emptySet(),
            peerFilmIds = emptySet()
        )
        assertTrue(res.canSelect)
        assertFalse(res.isShared)
        assertEquals(ShareAddStatus.NEW, res.status)
        assertNull(res.statusText)
    }

    @Test
    fun crossAccountSharedVisibility_preservedAcrossTabsAndCollections() {
        val inWatchlist = makeFilm(tmdbId = 777, isWatched = false, inWatchlist = true, customLists = emptyList())
        val inWatched = makeFilm(tmdbId = 777, isWatched = true, inWatchlist = false, customLists = emptyList())
        val inCustom = makeFilm(tmdbId = 777, isWatched = false, inWatchlist = false, customLists = listOf("На вихідні"))

        val peerIds = setOf("movie_777")
        assertTrue(isFilmShared(inWatchlist, emptySet(), peerFilmIds = peerIds))
        assertTrue(isFilmShared(inWatched, emptySet(), peerFilmIds = peerIds))
        assertTrue(isFilmShared(inCustom, emptySet(), peerFilmIds = peerIds))
        assertFalse(isFilmShared(inWatchlist, emptySet(), peerFilmIds = emptySet()))
    }
}
