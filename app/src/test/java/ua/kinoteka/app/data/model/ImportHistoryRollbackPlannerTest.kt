package ua.kinoteka.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kinoteka.app.data.local.FilmEntity

class ImportHistoryRollbackPlannerTest {

    private fun sampleFilm(
        id: String,
        addedAt: Long = 1000L,
        updatedAt: Long = 1000L,
        customLists: List<String> = emptyList(),
        isFavorite: Boolean = false
    ) = FilmEntity(
        id = id,
        tmdbId = id.substringAfter("_").toIntOrNull() ?: 1,
        mediaType = "movie",
        category = "movie",
        titleUk = "Title $id",
        originalTitle = "Original $id",
        overview = "",
        posterUrl = null,
        year = 2024,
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
        customLists = customLists,
        addedBy = "me",
        addedAt = addedAt,
        updatedAt = updatedAt,
        isFavorite = isFavorite
    )

    @Test
    fun deletesUntouchedCreatedAndDetachesPreExisting() {
        val untouched = sampleFilm("movie_1", addedAt = 1000L, updatedAt = 1000L, customLists = listOf("Імпорт"))
        val modified = sampleFilm("movie_2", addedAt = 1000L, updatedAt = 2000L, customLists = listOf("Імпорт", "Улюблене"))
        val preExisting = sampleFilm("movie_3", addedAt = 500L, updatedAt = 500L, customLists = listOf("Моє", "Імпорт"))

        val entry = ImportHistoryEntry(
            id = "batch-1",
            timestamp = 1000L,
            sourceLabel = "Масовий імпорт",
            itemCount = 2,
            createdKeys = listOf("movie_1", "movie_2"),
            targetLists = listOf("Імпорт"),
            createdSnapshots = mapOf("movie_1" to 1000L, "movie_2" to 1000L),
            attachedExistingKeys = listOf("movie_3")
        )

        val plan = ImportHistoryRollbackPlanner.plan(entry, listOf(untouched, modified, preExisting))

        assertEquals(listOf("movie_1"), plan.filmsToDelete.map { it.id })
        assertEquals(1, plan.preservedModifiedCount)
        val detachedById = plan.detachUpdates.associate { it.first.id to it.second }
        assertEquals(listOf("Улюблене"), detachedById["movie_2"])
        assertEquals(listOf("Моє"), detachedById["movie_3"])
    }

    @Test
    fun preservesFavoriteCreatedItem() {
        val fav = sampleFilm("movie_10", addedAt = 1000L, updatedAt = 1000L, isFavorite = true)
        val entry = ImportHistoryEntry(
            id = "batch-2",
            timestamp = 1000L,
            sourceLabel = "Масовий імпорт",
            itemCount = 1,
            createdKeys = listOf("movie_10"),
            createdSnapshots = mapOf("movie_10" to 1000L)
        )

        val plan = ImportHistoryRollbackPlanner.plan(entry, listOf(fav))

        assertTrue(plan.filmsToDelete.isEmpty())
        assertEquals(1, plan.preservedModifiedCount)
    }

    @Test
    fun emptyAndNullJsonReturnEmptyList() {
        assertTrue(ImportHistoryEntry.listFromJsonString(null).isEmpty())
        assertTrue(ImportHistoryEntry.listFromJsonString("").isEmpty())
    }

    @Test
    fun doesNotDeleteItemWithUnrelatedUserList() {
        val moved = sampleFilm(
            "movie_20",
            addedAt = 1000L,
            updatedAt = 1000L,
            customLists = listOf("Імпорт", "Моя підбірка")
        )
        val entry = ImportHistoryEntry(
            id = "batch-3",
            timestamp = 1000L,
            sourceLabel = "Масовий імпорт",
            itemCount = 1,
            createdKeys = listOf("movie_20"),
            targetLists = listOf("Імпорт"),
            createdSnapshots = mapOf("movie_20" to 1000L)
        )

        val plan = ImportHistoryRollbackPlanner.plan(entry, listOf(moved))

        assertTrue(plan.filmsToDelete.isEmpty())
        assertEquals(1, plan.preservedModifiedCount)
        assertEquals(listOf("Моя підбірка"), plan.detachUpdates.single().second)
    }
}
