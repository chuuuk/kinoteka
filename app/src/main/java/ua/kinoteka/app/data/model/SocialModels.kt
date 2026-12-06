package ua.kinoteka.app.data.model

data class AppUser(
    val uid: String,
    val displayName: String,
    val email: String,
    val isAdmin: Boolean = false,
    val isPending: Boolean = false,
    val allowedContacts: List<String>? = null
) {
    val label: String
        get() = displayName.ifBlank { email.substringBefore("@").ifBlank { uid.take(8) } }

    val normalizedEmail: String
        get() = email.trim().lowercase()

    /** Stable contact key used in allowedContacts: lowercase email if present, else uid. */
    val contactKey: String
        get() = normalizedEmail.ifBlank { uid }

    /** Matches another user by either uid or normalized email inside allowedContacts. */
    fun matchesIdentifier(identifier: String): Boolean {
        val clean = identifier.trim()
        if (clean.isBlank()) return false
        return uid == clean || (email.isNotBlank() && normalizedEmail == clean.lowercase())
    }
}

data class FilmNotification(
    val id: String,
    val recipientUid: String,
    val senderUid: String,
    val senderName: String,
    val tmdbId: Int,
    val mediaType: String, // "movie" or "tv"
    val titleUk: String,
    val posterUrl: String?,
    val year: Int?,
    val isRead: Boolean,
    val createdAt: Long,
    val isThanked: Boolean = false,
    val type: String = TYPE_RECOMMENDATION,
    val messageBody: String? = null,
    val isPriorityFavorite: Boolean = false
) {
    val compositeFilmId: String get() = "${mediaType}_$tmdbId"
    val isThankYou: Boolean get() = type == TYPE_THANK_YOU
    val isReleaseAlert: Boolean
        get() = type == TYPE_RELEASE_THEATRICAL ||
            type == TYPE_RELEASE_DIGITAL ||
            type == TYPE_RELEASE_EPISODE
    val releaseBadgeLabel: String?
        get() = when (type) {
            TYPE_RELEASE_THEATRICAL -> "Світовий реліз"
            TYPE_RELEASE_DIGITAL -> "Цифровий реліз"
            TYPE_RELEASE_EPISODE -> "Нова серія"
            else -> null
        }

    companion object {
        const val TYPE_RECOMMENDATION = "recommendation"
        const val TYPE_THANK_YOU = "thank_you"
        const val TYPE_RELEASE_THEATRICAL = "release_theatrical"
        const val TYPE_RELEASE_DIGITAL = "release_digital"
        const val TYPE_RELEASE_EPISODE = "release_episode"
    }
}

data class SharedAccountMatch(
    val uid: String,
    val displayName: String,
    val addedAt: Long,
    val isWatched: Boolean
)

data class PeerFilmRecord(
    val filmId: String,
    val tmdbId: Int,
    val imdbId: String?,
    val originalTitle: String,
    val titleUk: String,
    val year: Int?,
    val addedAt: Long,
    val isWatched: Boolean
)

/**
 * O(1) cross-account lookup index built from visible peer accounts' `users/{otherUid}/films` libraries.
 * Matches by:
 * 1. `tmdbId` (when > 0),
 * 2. normalized `imdbId` (when non-blank),
 * 3. fallback normalized `"${originalTitle.lowercase().trim()}_$year"`.
 */
data class PeerLibraryIndex(
    val byTmdbId: Map<Int, List<SharedAccountMatch>> = emptyMap(),
    val byImdbId: Map<String, List<SharedAccountMatch>> = emptyMap(),
    val byTitleYear: Map<String, List<SharedAccountMatch>> = emptyMap()
) {
    val isEmpty: Boolean
        get() = byTmdbId.isEmpty() && byImdbId.isEmpty() && byTitleYear.isEmpty()

    fun findMatches(
        tmdbId: Int,
        imdbId: String?,
        originalTitle: String,
        year: Int?
    ): List<SharedAccountMatch> {
        if (isEmpty) return emptyList()
        val found = linkedMapOf<String, SharedAccountMatch>()
        if (tmdbId > 0) {
            byTmdbId[tmdbId]?.forEach { found.putIfAbsent(it.uid, it) }
        }
        val normImdb = imdbId?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        if (normImdb != null) {
            byImdbId[normImdb]?.forEach { found.putIfAbsent(it.uid, it) }
        }
        val normOrig = originalTitle.trim().lowercase()
        if (normOrig.isNotBlank() && year != null) {
            byTitleYear["${normOrig}_$year"]?.forEach { found.putIfAbsent(it.uid, it) }
        }
        return found.values.toList()
    }
}
