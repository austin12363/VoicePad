package com.voicepad.app.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {
    @Query("SELECT * FROM recordings ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<RecordingEntity>>

    @Query(
        "SELECT * FROM recordings " +
            "WHERE title LIKE '%' || :query || '%' OR fullTranscript LIKE '%' || :query || '%' " +
            "ORDER BY createdAtEpochMs DESC",
    )
    fun search(query: String): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<RecordingEntity?>

    @Query("SELECT * FROM recordings WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RecordingEntity?

    @Upsert
    suspend fun upsert(entity: RecordingEntity)

    @Query("UPDATE recordings SET title = :title WHERE id = :id")
    suspend fun updateTitle(id: String, title: String)

    @Query(
        "UPDATE recordings " +
            "SET status = :status, progressChunk = :progressChunk, totalChunks = :totalChunks, errorMessage = :errorMessage " +
            "WHERE id = :id",
    )
    suspend fun updateTranscriptionProgress(
        id: String,
        status: TranscriptionStatus,
        progressChunk: Int,
        totalChunks: Int,
        errorMessage: String?,
    )

    @Query(
        "UPDATE recordings " +
            "SET fullTranscript = :fullTranscript, segmentsJson = :segmentsJson, languageCode = :languageCode, " +
            "task = :task, status = :status, progressChunk = 0, totalChunks = 0, errorMessage = NULL, " +
            "isTranscriptEdited = :isEdited " +
            "WHERE id = :id",
    )
    suspend fun updateTranscript(
        id: String,
        fullTranscript: String,
        segmentsJson: String,
        languageCode: String,
        task: String,
        status: TranscriptionStatus,
        isEdited: Boolean,
    )

    @Query("DELETE FROM recordings WHERE id = :id")
    suspend fun deleteById(id: String)
}
