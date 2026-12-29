package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PhotoDao {
    @Query("SELECT * FROM photos ORDER BY createdAt DESC")
    fun observeAllPhotos(): Flow<List<PhotoEntry>>

    @Query("SELECT * FROM photos WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PhotoEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(entry: PhotoEntry): Long

    @Update
    suspend fun updatePhoto(entry: PhotoEntry)

    @Query("DELETE FROM photos WHERE id = :id")
    suspend fun deleteById(id: Long)
}
