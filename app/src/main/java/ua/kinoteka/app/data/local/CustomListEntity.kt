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
    val sharedWithUids: List<String> = emptyList()
)
