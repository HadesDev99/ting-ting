package com.tuan.tingting.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query(
        "SELECT COALESCE(SUM(amountVnd), 0) FROM transactions " +
            "WHERE timestampMillis >= :startMillis AND isTest = 0 AND eventType = 'INCOMING'"
    )
    fun observeTotalSince(startMillis: Long): Flow<Long>

    @Query(
        "SELECT COUNT(*) FROM transactions " +
            "WHERE timestampMillis >= :startMillis AND isTest = 0 AND eventType = 'INCOMING'"
    )
    fun observeCountSince(startMillis: Long): Flow<Int>

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun clearAll()
}
