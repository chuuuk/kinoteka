package ua.kinoteka.app.ui.util

import ua.kinoteka.app.data.local.FilmEntity
import ua.kinoteka.app.data.model.ResolvedExternalRecommendation
import ua.kinoteka.app.ui.viewmodel.GeminiRecommendationsUiState
import ua.kinoteka.app.util.ImdbKeyNormalizer

/**
 * Plan for batch-assigning AI recommendation results to collections.
 *
 * Pure and side-effect free so it can be unit tested without a repository.
 */
data class BatchCollectionPlan(
    val updateLibraryFilms: List<FilmEntity>,
    val createFromImdb: List<ResolvedExternalRecommendation>,
    val processedKeys: Set<String>
)

/**
 * Splits the current recommendation results into:
 * - library films whose custom lists must be extended (merged, never replaced),
 * - IMDb results that must be created in the library first,
 *
 * Keys are deduplicated via [ImdbKeyNormalizer.stableKey] (canonical tt-key,
 * TMDB composite, title+year fallback) so the same title is never assigned twice.
 */
fun planBatchCollectionAssignment(
    state: GeminiRecommendationsUiState,
    listNames: List<String>,
    libraryById: Map<String, FilmEntity>
): BatchCollectionPlan {
    val processed = mutableSetOf<String>()
    val updates = mutableListOf<FilmEntity>()
    val creates = mutableListOf<ResolvedExternalRecommendation>()

    state.fromLibrary
        .mapNotNull { rec -> rec.libraryId?.let { libraryById[it] } }
        .distinctBy { it.id }
        .forEach { film ->
            val key = ImdbKeyNormalizer.stableKey(
                imdbId = film.imdbId,
                tmdbId = film.tmdbId,
                mediaType = film.mediaType,
                title = film.titleUk,
                year = film.year
            )
            if (processed.add(key)) {
                updates.add(film)
            }
        }

    state.fromImdb.forEach { ext ->
        libraryById[ext.tmdb.compositeId]?.let { existing ->
            val key = ImdbKeyNormalizer.stableKey(
                imdbId = existing.imdbId,
                tmdbId = existing.tmdbId,
                mediaType = existing.mediaType,
                title = existing.titleUk,
                year = existing.year
            )
            if (processed.add(key)) {
                updates.add(existing)
            }
        } ?: run {
            val key = ImdbKeyNormalizer.stableKey(
                imdbId = null,
                tmdbId = ext.tmdb.tmdbId,
                mediaType = ext.tmdb.mediaType,
                title = ext.tmdb.title,
                year = ext.tmdb.year
            )
            if (processed.add(key)) {
                creates.add(ext)
            }
        }
    }

    return BatchCollectionPlan(updates, creates, processed)
}
