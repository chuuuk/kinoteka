package ua.kinoteka.app.data.model

data class AppUser(
    val uid: String,
    val displayName: String,
    val email: String
) {
    val label: String
        get() = displayName.ifBlank { email.substringBefore("@").ifBlank { uid.take(8) } }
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
    val messageBody: String? = null
) {
    val compositeFilmId: String get() = "${mediaType}_$tmdbId"
    val isThankYou: Boolean get() = type == TYPE_THANK_YOU
    val isReleaseAlert: Boolean
        get() = type == TYPE_RELEASE_THEATRICAL || type == TYPE_RELEASE_DIGITAL
    val releaseBadgeLabel: String?
        get() = when (type) {
            TYPE_RELEASE_THEATRICAL -> "Світовий реліз"
            TYPE_RELEASE_DIGITAL -> "Цифровий реліз"
            else -> null
        }

    companion object {
        const val TYPE_RECOMMENDATION = "recommendation"
        const val TYPE_THANK_YOU = "thank_you"
        const val TYPE_RELEASE_THEATRICAL = "release_theatrical"
        const val TYPE_RELEASE_DIGITAL = "release_digital"
    }
}
