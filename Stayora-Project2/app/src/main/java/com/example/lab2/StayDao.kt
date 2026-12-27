
package com.example.lab2

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StayDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStay(stay: StayEntity)

    @Query("SELECT * FROM saved_stays ORDER BY id DESC")
    fun getAllSavedStays(): Flow<List<StayEntity>>

    @Delete
    suspend fun deleteStay(stay: StayEntity)

    @Query("DELETE FROM saved_stays")
    suspend fun deleteAllSavedStays()

    @Query("DELETE FROM saved_stays WHERE title = :stayTitle")
    suspend fun deleteStayByTitle(stayTitle: String)
}
