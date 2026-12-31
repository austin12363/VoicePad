package com.voicepad.app.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingGroupDao {
    @Query("SELECT * FROM recording_groups ORDER BY sortOrder ASC, createdAtEpochMs ASC")
    fun observeAll(): Flow<List<RecordingGroupEntity>>

    @Query("SELECT * FROM recording_groups WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RecordingGroupEntity?

    @Upsert
    suspend fun upsert(group: RecordingGroupEntity)

    @Query("DELETE FROM recording_groups WHERE id = :id")
    suspend fun deleteById(id: String)
}
