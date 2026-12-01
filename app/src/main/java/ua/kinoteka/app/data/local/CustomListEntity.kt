package ua.kinoteka.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_lists")
data class CustomListEntity(
    @PrimaryKey
    val name: String,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val isShared: Boolean = false,
    val ownerUid: String = "",
    val sharedWithUids: List<String> = emptyList(),
    val listId: String = "",
    val ownerEmail: String = "",
    val sharedWithEmails: List<String> = emptyList()
) {
    /** Canonical Firestore document ID in `shared_lists/{docId}` (falls back to name for legacy docs). */
    val cloudDocId: String
        get() = listId.ifBlank { name }
}
