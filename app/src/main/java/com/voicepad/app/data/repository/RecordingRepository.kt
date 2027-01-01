package com.voicepad.app.data.repository

import com.voicepad.app.data.db.GroupColorKey
import com.voicepad.app.data.db.GroupIconKey
import com.voicepad.app.data.db.RecordingDao
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.RecordingGroupDao
import com.voicepad.app.data.db.RecordingGroupEntity
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.data.db.buildFullTranscript
import com.voicepad.app.data.db.encodeSegments
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

class RecordingRepository(
    private val dao: RecordingDao,
    private val groupDao: RecordingGroupDao? = null,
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

    fun observeGroups(): Flow<List<RecordingGroupEntity>> =
        groupDao?.observeAll() ?: flowOf(emptyList())

    suspend fun createGroup(
        name: String,
        colorKey: String = GroupColorKey.TERRACOTTA.key,
        iconKey: String = GroupIconKey.FOLDER.key,
        sortOrder: Int = 0,
    ): RecordingGroupEntity? {
        val targetDao = groupDao ?: return null
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val entity = RecordingGroupEntity(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            colorKey = GroupColorKey.fromKey(colorKey).key,
            iconKey = GroupIconKey.fromKey(iconKey).key,
            sortOrder = sortOrder,
            createdAtEpochMs = System.currentTimeMillis(),
        )
        targetDao.upsert(entity)
        return entity
    }

    suspend fun updateGroup(group: RecordingGroupEntity) {
        val targetDao = groupDao ?: return
        val trimmed = group.name.trim()
        if (trimmed.isEmpty()) return
        targetDao.upsert(
            group.copy(
                name = trimmed,
                colorKey = GroupColorKey.fromKey(group.colorKey).key,
                iconKey = GroupIconKey.fromKey(group.iconKey).key,
            ),
        )
    }

    /**
     * Deletes a group while keeping every recording and audio file intact
     * (clears `groupId` on member recordings first).
     */
    suspend fun deleteGroup(groupId: String) {
        dao.clearGroupReferences(groupId)
        groupDao?.deleteById(groupId)
    }

    suspend fun assignGroup(recordingIds: Collection<String>, groupId: String?) {
        if (recordingIds.isEmpty()) return
        dao.updateGroupForIds(ids = recordingIds.toList(), groupId = groupId)
    }

    suspend fun upsert(recording: RecordingEntity) {
        dao.upsert(recording)
    }

    suspend fun renameRecording(id: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        dao.updateTitle(id = id, title = trimmed)
    }

    suspend fun applyAutoTitleIfNotUserEdited(id: String, candidateTitle: String) {
        val trimmed = candidateTitle.trim()
        if (trimmed.isEmpty()) return
        dao.updateAutoTitle(id = id, title = trimmed)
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

    suspend fun updateAudioMetadata(
        id: String,
        durationMs: Long,
        waveformPeaksJson: String,
    ) {
        dao.updateAudioMetadata(
            id = id,
            durationMs = durationMs.coerceAtLeast(0L),
            waveformPeaksJson = waveformPeaksJson,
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

    suspend fun updatePartialTranscript(
        id: String,
        segments: List<TranscriptSegment>,
        languageCode: String,
        progressChunk: Int,
        totalChunks: Int,
    ) {
        dao.updatePartialTranscript(
            id = id,
            fullTranscript = buildFullTranscript(segments),
            segmentsJson = encodeSegments(segments),
            languageCode = languageCode.trim(),
            progressChunk = progressChunk,
            totalChunks = totalChunks,
            status = TranscriptionStatus.TRANSCRIBING,
        )
    }

    suspend fun renameSpeaker(
        recordingId: String,
        oldLabel: String,
        newLabel: String,
    ) {
        val trimmedNew = newLabel.trim()
        if (trimmedNew.isEmpty() || trimmedNew == oldLabel) return
        val current = dao.getById(recordingId) ?: return
        val updated = com.voicepad.app.data.db.decodeSegments(current.segmentsJson).map { segment ->
            if (segment.speakerLabel == oldLabel) segment.copy(speakerLabel = trimmedNew) else segment
        }
        dao.updateTranscript(
            id = recordingId,
            fullTranscript = buildFullTranscript(updated),
            segmentsJson = encodeSegments(updated),
            languageCode = current.languageCode,
            task = current.task,
            status = current.status,
            isEdited = current.isTranscriptEdited,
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
