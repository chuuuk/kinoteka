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

    /**
     * Returns true only if this shared list includes at least one distinct member
     * other than the currently signed-in user ([currentUid] / [currentEmail]).
     */
    fun hasExternalMember(currentUid: String, currentEmail: String = ""): Boolean {
        if (!isShared) return false
        val meUid = currentUid.trim()
        val meEmail = currentEmail.trim().lowercase()
        val otherUidPresent = (ownerUid.isNotBlank() && ownerUid.trim() != meUid) ||
            sharedWithUids.any { it.isNotBlank() && it.trim() != meUid }
        if (otherUidPresent) return true
        val otherEmailPresent = (ownerEmail.isNotBlank() && ownerEmail.trim().lowercase() != meEmail) ||
            sharedWithEmails.any { it.isNotBlank() && it.trim().lowercase() != meEmail }
        return otherEmailPresent
    }
}
