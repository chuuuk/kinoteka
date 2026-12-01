package ua.kinoteka.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import ua.kinoteka.app.data.model.FilmNotification

@Entity(tableName = "local_notifications")
data class LocalNotificationEntity(
    @PrimaryKey
    val id: String, // e.g. "release_theatrical_movie_123_2026-12-01"
    val tmdbId: Int,
    val mediaType: String,
    val titleUk: String,
    val posterUrl: String?,
    val year: Int?,
    val type: String, // FilmNotification.TYPE_RELEASE_THEATRICAL, TYPE_RELEASE_DIGITAL, or TYPE_RELEASE_EPISODE
    val releaseDate: String, // ISO YYYY-MM-DD
    val messageBody: String,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val isPriorityFavorite: Boolean = false
) {
    fun toFilmNotification(recipientUid: String = ""): FilmNotification = FilmNotification(
        id = id,
        recipientUid = recipientUid,
        senderUid = "",
        senderName = when (type) {
            FilmNotification.TYPE_RELEASE_THEATRICAL -> "Світовий реліз"
            FilmNotification.TYPE_RELEASE_DIGITAL -> "Цифровий реліз"
            FilmNotification.TYPE_RELEASE_EPISODE -> "Нова серія"
            else -> "Кінотека"
        },
        tmdbId = tmdbId,
        mediaType = mediaType,
        titleUk = titleUk,
        posterUrl = posterUrl,
        year = year,
        isRead = isRead,
        createdAt = createdAt,
        isThanked = false,
        type = type,
        messageBody = messageBody,
        isPriorityFavorite = isPriorityFavorite
    )
}
