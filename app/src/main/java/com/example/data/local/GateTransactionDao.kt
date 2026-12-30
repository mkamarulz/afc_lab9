package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GateTransactionDao {
    @Query("SELECT * FROM gate_transactions ORDER BY timestamp_millis DESC, id DESC")
    fun observeAll(): Flow<List<GateTransactionEntity>>

    @Query("SELECT * FROM gate_transactions ORDER BY timestamp_millis DESC, id DESC")
    suspend fun getAll(): List<GateTransactionEntity>

    @Query("SELECT * FROM gate_transactions WHERE sync_status != 'SYNCED' ORDER BY timestamp_millis ASC")
    suspend fun getUnsent(): List<GateTransactionEntity>

    @Query("SELECT COUNT(*) FROM gate_transactions WHERE sync_status != 'SYNCED'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM gate_transactions WHERE sync_status = 'SYNCED'")
    fun observeSyncedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: GateTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<GateTransactionEntity>)

    @Query("UPDATE gate_transactions SET sync_status = 'SYNCED', last_error = NULL WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query(
        "UPDATE gate_transactions SET sync_status = :status, retry_count = retry_count + 1, last_error = :error WHERE id = :id"
    )
    suspend fun markAttemptFailed(id: String, status: String, error: String)

    @Query("DELETE FROM gate_transactions")
    suspend fun clearAll()
}
