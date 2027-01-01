package ua.kinoteka.app.util

import ua.kinoteka.app.data.local.FilmEntity

object ShareTargetTab {
    const val WATCHLIST = "__watchlist__"
    const val WATCHED = "__watched__"
}

enum class ShareAddStatus {
    NEW,
    SHARED_ADD_TO_ME,
    CAN_MOVE_TO_WATCHED,
    CAN_ADD_TO_CUSTOM_LIST,
    DUPLICATE_LOCKED
}

data class ShareItemResolution(
    val canonicalId: String,
    val status: ShareAddStatus,
    val isShared: Boolean,
    val statusText: String?,
    val canSelect: Boolean,
    val existingPersonalFilm: FilmEntity?
)

object SharedLibraryReuseHelper {

    /**
     * Resolves the canonical ID (`{mediaType}_{tmdbId}`) so shared items and mutually visible
     * peer entries always reuse the exact same ID without creating duplicate metadata documents.
     */
    fun resolveCanonicalId(
        mediaType: String,
        tmdbId: Int,
        existingSharedIds: Set<String> = emptySet(),
        peerFilmIds: Set<String> = emptySet()
    ): String {
        val candidate = "${mediaType.trim().lowercase()}_$tmdbId"
        if (candidate in existingSharedIds || candidate in peerFilmIds) return candidate
        return candidate
    }

    /**
     * Returns the set of target tab keys (`WATCHLIST`, `WATCHED`, and normalized custom list names)
     * where an existing personal film is already present, for highlighting list chips.
     */
    fun existingTargetTabsForFilm(film: FilmEntity?): Set<String> {
        if (film == null) return emptySet()
        return buildSet {
            if (film.isWatched) add(ShareTargetTab.WATCHED)
            if (film.inWatchlist && !film.isWatched) add(ShareTargetTab.WATCHLIST)
            film.customLists.forEach { raw ->
                val clean = raw.trim()
                if (clean.isNotEmpty()) add(clean)
            }
        }
    }

    /**
     * Determines whether an incoming item in "Додати в Кінотеку" is selectable, shared,
     * movable to "Переглянуті", addable to a custom list, or locked as a duplicate.
     * Selection is locked ONLY when the item is already present in the currently selected
     * target list (or already watched when target is watched).
     */
    fun evaluateShareItem(
        mediaType: String,
        tmdbId: Int,
        targetTab: String,
        personalFilmsById: Map<String, FilmEntity>,
        sharedFilmIds: Set<String>,
        peerFilmIds: Set<String>
    ): ShareItemResolution {
        val canonicalId = resolveCanonicalId(mediaType, tmdbId, sharedFilmIds, peerFilmIds)
        val existingPersonal = personalFilmsById[canonicalId]
        val isShared = canonicalId in sharedFilmIds ||
            tmdbId.toString() in sharedFilmIds ||
            canonicalId in peerFilmIds ||
            tmdbId.toString() in peerFilmIds

        if (existingPersonal == null) {
            return if (isShared) {
                ShareItemResolution(
                    canonicalId = canonicalId,
                    status = ShareAddStatus.SHARED_ADD_TO_ME,
                    isShared = true,
                    statusText = null,
                    canSelect = true,
                    existingPersonalFilm = null
                )
            } else {
                ShareItemResolution(
                    canonicalId = canonicalId,
                    status = ShareAddStatus.NEW,
                    isShared = false,
                    statusText = null,
                    canSelect = true,
                    existingPersonalFilm = null
                )
            }
        }

        // Item already exists in the current user's personal library:
        // lock ONLY when already present in the currently selected target list
        // (or already watched when target is "Переглянуті").
        return when (targetTab) {
            ShareTargetTab.WATCHED -> {
                if (existingPersonal.isWatched) {
                    ShareItemResolution(
                        canonicalId = canonicalId,
                        status = ShareAddStatus.DUPLICATE_LOCKED,
                        isShared = isShared,
                        statusText = "Вже в переглянутих",
                        canSelect = false,
                        existingPersonalFilm = existingPersonal
                    )
                } else {
                    ShareItemResolution(
                        canonicalId = canonicalId,
                        status = ShareAddStatus.CAN_MOVE_TO_WATCHED,
                        isShared = isShared,
                        statusText = "Можна в переглянуті",
                        canSelect = true,
                        existingPersonalFilm = existingPersonal
                    )
                }
            }

            ShareTargetTab.WATCHLIST -> {
                if (existingPersonal.inWatchlist && !existingPersonal.isWatched) {
                    ShareItemResolution(
                        canonicalId = canonicalId,
                        status = ShareAddStatus.DUPLICATE_LOCKED,
                        isShared = isShared,
                        statusText = "Вже у «Подивитись»",
                        canSelect = false,
                        existingPersonalFilm = existingPersonal
                    )
                } else {
                    ShareItemResolution(
                        canonicalId = canonicalId,
                        status = ShareAddStatus.CAN_ADD_TO_CUSTOM_LIST,
                        isShared = isShared,
                        statusText = null,
                        canSelect = true,
                        existingPersonalFilm = existingPersonal
                    )
                }
            }

            else -> {
                val alreadyInTargetList = existingPersonal.customLists.any {
                    it.trim().equals(targetTab.trim(), ignoreCase = true)
                }
                if (alreadyInTargetList) {
                    ShareItemResolution(
                        canonicalId = canonicalId,
                        status = ShareAddStatus.DUPLICATE_LOCKED,
                        isShared = isShared,
                        statusText = "Вже у «$targetTab»",
                        canSelect = false,
                        existingPersonalFilm = existingPersonal
                    )
                } else {
                    ShareItemResolution(
                        canonicalId = canonicalId,
                        status = ShareAddStatus.CAN_ADD_TO_CUSTOM_LIST,
                        isShared = isShared,
                        statusText = null,
                        canSelect = true,
                        existingPersonalFilm = existingPersonal
                    )
                }
            }
        }
    }

    /**
     * Checks whether a film should display the "Спільне" indicator across mutually visible
     * accounts whenever they reference the same canonical ID, regardless of which tab/collection
     * the item currently lives in.
     */
    fun isCanonicalSharedAcrossAccounts(
        film: FilmEntity,
        sharedFilmIds: Set<String> = emptySet(),
        peerFilmIds: Set<String> = emptySet()
    ): Boolean {
        if (!film.isPersonal) return true
        val canonicalId = film.id
        if (canonicalId in sharedFilmIds || canonicalId in peerFilmIds) return true
        if (film.tmdbId > 0) {
            val tmdbStr = film.tmdbId.toString()
            if (tmdbStr in sharedFilmIds || tmdbStr in peerFilmIds) return true
        }
        return false
    }
}
