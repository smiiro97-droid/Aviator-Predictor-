package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RoundRecordDao {
    @Query("SELECT * FROM round_records ORDER BY timestampMillis DESC, id DESC")
    fun getAllRoundsFlow(): Flow<List<RoundRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRound(round: RoundRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRounds(rounds: List<RoundRecordEntity>)

    @Query("DELETE FROM round_records WHERE id = :id")
    suspend fun deleteRoundById(id: Long)

    @Query("DELETE FROM round_records")
    suspend fun clearAllRounds()
}
