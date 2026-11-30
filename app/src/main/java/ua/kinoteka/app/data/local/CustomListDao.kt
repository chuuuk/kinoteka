package ua.kinoteka.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomListDao {
    @Query("SELECT * FROM custom_lists ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAllLists(): Flow<List<CustomListEntity>>

    @Query("SELECT * FROM custom_lists ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllListsOnce(): List<CustomListEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(list: CustomListEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(list: CustomListEntity)

    @Query("DELETE FROM custom_lists WHERE name = :name")
    suspend fun deleteByName(name: String)

    @Query("DELETE FROM custom_lists WHERE isShared = 0")
    suspend fun deleteAllPersonal()

    @Query("DELETE FROM custom_lists")
    suspend fun deleteAll()
}
