package ua.kinoteka.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalNotificationDao {

    @Query("SELECT * FROM local_notifications ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<LocalNotificationEntity>>

    @Query("SELECT * FROM local_notifications WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LocalNotificationEntity?

    @Query("SELECT id FROM local_notifications")
    suspend fun getAllIdsOnce(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(item: LocalNotificationEntity): Long

    @Query("UPDATE local_notifications SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("DELETE FROM local_notifications WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM local_notifications")
    suspend fun deleteAll()
}
