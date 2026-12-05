package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TimeEntryDao {

    @Query("SELECT * FROM time_entries ORDER BY dateEpochDay DESC, createdAtMillis DESC")
    fun observeAllEntries(): Flow<List<TimeEntryEntity>>

    @Query("SELECT * FROM time_entries ORDER BY dateEpochDay ASC, createdAtMillis ASC")
    suspend fun getAllEntriesOnce(): List<TimeEntryEntity>

    @Query("SELECT uuid FROM time_entries")
    suspend fun getAllUuids(): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: TimeEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnoreConflicts(entries: List<TimeEntryEntity>): List<Long>

    @Update
    suspend fun update(entry: TimeEntryEntity)

    @Query("DELETE FROM time_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM time_entries")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(entries: List<TimeEntryEntity>) {
        deleteAll()
        insertAllIgnoreConflicts(entries)
    }
}
