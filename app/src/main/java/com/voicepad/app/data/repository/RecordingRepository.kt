package com.voicepad.app.data.repository

import com.voicepad.app.data.db.RecordingDao
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.data.db.buildFullTranscript
import com.voicepad.app.data.db.encodeSegments
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class RecordingRepository(
    private val dao: RecordingDao,
) {
    fun observeAll(): Flow<List<RecordingEntity>> = dao.observeAll()

    fun search(query: String): Flow<List<RecordingEntity>> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            dao.observeAll()
        } else {
            dao.search(trimmed)
        }
    }

    fun observeById(id: String): Flow<RecordingEntity?> = dao.observeById(id)

    suspend fun getById(id: String): RecordingEntity? = dao.getById(id)

    suspend fun upsert(recording: RecordingEntity) {
        dao.upsert(recording)
    }

    suspend fun renameRecording(id: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        dao.updateTitle(id = id, title = trimmed)
    }

    suspend fun markQueued(
        id: String,
        languageCode: String,
        task: String,
    ) {
        val existing = dao.getById(id) ?: return
        dao.upsert(
            existing.copy(
                languageCode = languageCode.trim(),
                task = normalizeTask(task),
                status = TranscriptionStatus.QUEUED,
                progressChunk = 0,
                totalChunks = 0,
                errorMessage = null,
            ),
        )
    }

    suspend fun updateTranscriptionProgress(
        id: String,
        status: TranscriptionStatus,
        progressChunk: Int,
        totalChunks: Int,
        errorMessage: String? = null,
    ) {
        dao.updateTranscriptionProgress(
            id = id,
            status = status,
            progressChunk = progressChunk,
            totalChunks = totalChunks,
            errorMessage = errorMessage,
        )
    }

    suspend fun saveTranscriptionResult(
        id: String,
        segments: List<TranscriptSegment>,
        languageCode: String,
        task: String,
    ) {
        dao.updateTranscript(
            id = id,
            fullTranscript = buildFullTranscript(segments),
            segmentsJson = encodeSegments(segments),
            languageCode = languageCode.trim(),
            task = normalizeTask(task),
            status = TranscriptionStatus.COMPLETED,
            isEdited = false,
        )
    }

    suspend fun saveEditedSegments(
        id: String,
        segments: List<TranscriptSegment>,
    ) {
        val current = dao.getById(id) ?: return
        dao.updateTranscript(
            id = id,
            fullTranscript = buildFullTranscript(segments),
            segmentsJson = encodeSegments(segments),
            languageCode = current.languageCode,
            task = current.task,
            status = TranscriptionStatus.COMPLETED,
            isEdited = true,
        )
    }

    suspend fun deleteRecording(id: String) {
        val existing = dao.getById(id)
        dao.deleteById(id)
        if (existing != null && existing.filePath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(existing.filePath)
                    if (file.exists()) {
                        file.delete()
                    }
                }
            }
        }
    }

    private fun normalizeTask(task: String): String =
        if (task.trim().lowercase(Locale.ROOT) == "translate") {
            "translate"
        } else {
            "transcribe"
        }
}
