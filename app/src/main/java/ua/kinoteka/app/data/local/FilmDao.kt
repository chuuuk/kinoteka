package ua.kinoteka.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FilmDao {
    @Query("SELECT * FROM films ORDER BY addedAt DESC")
    fun observeAllFilms(): Flow<List<FilmEntity>>

    @Query("SELECT * FROM films")
    suspend fun getAllFilmsOnce(): List<FilmEntity>

    @Query("SELECT * FROM films WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): FilmEntity?

    @Query("SELECT id FROM films")
    fun observeAllFilmIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(film: FilmEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(films: List<FilmEntity>)

    @Query("DELETE FROM films WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM films WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM films WHERE id NOT IN (:keepIds)")
    suspend fun deleteNotIn(keepIds: List<String>)

    @Query("DELETE FROM films")
    suspend fun deleteAll()
}
