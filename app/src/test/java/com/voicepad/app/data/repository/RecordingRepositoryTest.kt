package com.voicepad.app.data.repository

import com.voicepad.app.data.db.RecordingDao
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.data.db.decodeSegments
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingRepositoryTest {
    @Test
    fun search_trimsQueryAndUsesObserveAllWhenBlank() = runTest {
        val dao = FakeRecordingDao()
        val repository = RecordingRepository(dao)
        val meeting = sampleRecording(
            id = "rec-1",
            title = "Team Standup",
            createdAtEpochMs = 200L,
            fullTranscript = "Ship the beta release",
        )
        val grocery = sampleRecording(
            id = "rec-2",
            title = "Errands",
            createdAtEpochMs = 100L,
            fullTranscript = "Buy coffee beans",
        )
        repository.upsert(meeting)
        repository.upsert(grocery)

        val allFromBlank = repository.search("   ").first()
        assertEquals(listOf(meeting, grocery), allFromBlank)
        assertNull(dao.lastSearchQuery)

        val matched = repository.search("  coffee  ").first()
        assertEquals(listOf(grocery), matched)
        assertEquals("coffee", dao.lastSearchQuery)
    }

    @Test
    fun renameRecording_trimsTitleAndIgnoresBlank() = runTest {
        val dao = FakeRecordingDao()
        val repository = RecordingRepository(dao)
        repository.upsert(sampleRecording(id = "rec-1", title = "Original Title"))

        repository.renameRecording("rec-1", "   ")
        assertEquals("Original Title", repository.getById("rec-1")?.title)

        repository.renameRecording("rec-1", "  Updated Title  ")
        assertEquals("Updated Title", repository.getById("rec-1")?.title)
    }

    @Test
    fun markQueued_resetsStatusProgressAndError() = runTest {
        val dao = FakeRecordingDao()
        val repository = RecordingRepository(dao)
        repository.upsert(
            sampleRecording(
                id = "rec-1",
                status = TranscriptionStatus.FAILED,
                languageCode = "en",
                task = "transcribe",
                progressChunk = 3,
                totalChunks = 5,
                errorMessage = "Out of memory",
            ),
        )

        repository.markQueued(id = "rec-1", languageCode = " tl ", task = "TRANSLATE")

        val updated = repository.getById("rec-1")!!
        assertEquals(TranscriptionStatus.QUEUED, updated.status)
        assertEquals(0, updated.progressChunk)
        assertEquals(0, updated.totalChunks)
        assertNull(updated.errorMessage)
        assertEquals("tl", updated.languageCode)
        assertEquals("translate", updated.task)
    }

    @Test
    fun saveTranscriptionResult_storesSegmentsAndClearsProgress() = runTest {
        val dao = FakeRecordingDao()
        val repository = RecordingRepository(dao)
        repository.upsert(
            sampleRecording(
                id = "rec-1",
                status = TranscriptionStatus.TRANSCRIBING,
                progressChunk = 2,
                totalChunks = 4,
                errorMessage = "Transient warning",
                isTranscriptEdited = true,
            ),
        )
        val segments = listOf(
            TranscriptSegment(startMs = 0L, endMs = 1_500L, text = "  Kumusta ka?  "),
            TranscriptSegment(startMs = 1_500L, endMs = 3_000L, text = "How are you?"),
        )

        repository.saveTranscriptionResult(
            id = "rec-1",
            segments = segments,
            languageCode = "tl",
            task = "transcribe",
        )

        val saved = repository.getById("rec-1")!!
        assertEquals(TranscriptionStatus.COMPLETED, saved.status)
        assertEquals("tl", saved.languageCode)
        assertEquals("transcribe", saved.task)
        assertEquals(0, saved.progressChunk)
        assertEquals(0, saved.totalChunks)
        assertNull(saved.errorMessage)
        assertFalse(saved.isTranscriptEdited)
        assertEquals("Kumusta ka?\n\nHow are you?", saved.fullTranscript)
        assertEquals(segments, decodeSegments(saved.segmentsJson))
    }

    @Test
    fun saveEditedSegments_preservesLanguageAndTaskAndMarksEdited() = runTest {
        val dao = FakeRecordingDao()
        val repository = RecordingRepository(dao)
        repository.upsert(
            sampleRecording(
                id = "rec-1",
                languageCode = "tl",
                task = "translate",
                status = TranscriptionStatus.COMPLETED,
                isTranscriptEdited = false,
            ),
        )
        val edited = listOf(
            TranscriptSegment(startMs = 0L, endMs = 2_000L, text = "Corrected line one."),
            TranscriptSegment(startMs = 2_000L, endMs = 4_000L, text = "Corrected line two."),
        )

        repository.saveEditedSegments(id = "rec-1", segments = edited)

        val saved = repository.getById("rec-1")!!
        assertEquals("tl", saved.languageCode)
        assertEquals("translate", saved.task)
        assertEquals(TranscriptionStatus.COMPLETED, saved.status)
        assertTrue(saved.isTranscriptEdited)
        assertEquals("Corrected line one.\n\nCorrected line two.", saved.fullTranscript)
        assertEquals(edited, decodeSegments(saved.segmentsJson))
    }

    @Test
    fun saveEditedSegments_missingRecordingIsNoOp() = runTest {
        val dao = FakeRecordingDao()
        val repository = RecordingRepository(dao)

        repository.saveEditedSegments(
            id = "missing",
            segments = listOf(TranscriptSegment(0L, 1_000L, "Text")),
        )

        assertNull(repository.getById("missing"))
    }

    @Test
    fun deleteRecording_removesDbRowAndDeletesAudioFile() = runTest {
        val dao = FakeRecordingDao()
        val repository = RecordingRepository(dao)
        val tempAudio = File.createTempFile("voicepad_test_", ".ogg").apply {
            writeBytes(byteArrayOf(0x4F, 0x67, 0x67, 0x53))
        }
        assertTrue(tempAudio.exists())

        repository.upsert(sampleRecording(id = "rec-del", filePath = tempAudio.absolutePath))

        repository.deleteRecording("rec-del")

        assertNull(repository.getById("rec-del"))
        assertFalse(tempAudio.exists())
    }

    @Test
    fun deleteRecording_handlesAlreadyMissingFile() = runTest {
        val dao = FakeRecordingDao()
        val repository = RecordingRepository(dao)
        val nonExistent = File(System.getProperty("java.io.tmpdir"), "does_not_exist_${System.nanoTime()}.ogg")
        assertFalse(nonExistent.exists())

        repository.upsert(sampleRecording(id = "rec-missing-file", filePath = nonExistent.absolutePath))

        repository.deleteRecording("rec-missing-file")

        assertNull(repository.getById("rec-missing-file"))
    }

    @Test
    fun deleteGroup_unassignsRecordingsWithoutDeletingThem() = runTest {
        val dao = FakeRecordingDao()
        val groupDao = FakeRecordingGroupDao()
        val repository = RecordingRepository(dao, groupDao)

        val group = repository.createGroup("Work", "terracotta", "work")!!
        repository.upsert(sampleRecording(id = "rec-1"))
        repository.assignGroup(listOf("rec-1"), group.id)
        assertEquals(group.id, repository.getById("rec-1")?.groupId)

        repository.deleteGroup(group.id)
        val remaining = repository.getById("rec-1")
        assertTrue(remaining != null)
        assertNull(remaining?.groupId)
        assertTrue(repository.observeGroups().first().isEmpty())
    }

    @Test
    fun applyAutoTitle_neverOverwritesManuallyRenamedTitle() = runTest {
        val dao = FakeRecordingDao()
        val repository = RecordingRepository(dao)
        repository.upsert(sampleRecording(id = "rec-1", title = "Recording · 14:00"))

        repository.applyAutoTitleIfNotUserEdited("rec-1", "Sprint review")
        assertEquals("Sprint review", repository.getById("rec-1")?.title)

        repository.renameRecording("rec-1", "My Custom Name")
        repository.applyAutoTitleIfNotUserEdited("rec-1", "Should not overwrite")
        assertEquals("My Custom Name", repository.getById("rec-1")?.title)
        assertTrue(repository.getById("rec-1")?.isTitleUserEdited == true)
    }

    @Test
    fun renameSpeaker_updatesMatchingSegmentsAndRebuildsTranscript() = runTest {
        val dao = FakeRecordingDao()
        val repository = RecordingRepository(dao)
        repository.upsert(sampleRecording(id = "rec-1", status = TranscriptionStatus.COMPLETED))
        repository.saveTranscriptionResult(
            id = "rec-1",
            segments = listOf(
                TranscriptSegment(0L, 1_000L, "Hello", speakerLabel = "Speaker 1"),
                TranscriptSegment(1_000L, 2_000L, "Hi there", speakerLabel = "Speaker 2"),
            ),
            languageCode = "en",
            task = "transcribe",
        )

        repository.renameSpeaker("rec-1", "Speaker 1", "Alex")
        val updated = repository.getById("rec-1")!!
        assertEquals("Alex", decodeSegments(updated.segmentsJson)[0].speakerLabel)
        assertEquals("Speaker 2", decodeSegments(updated.segmentsJson)[1].speakerLabel)
        assertTrue(updated.fullTranscript.contains("Alex:"))
    }

    private fun sampleRecording(
        id: String,
        title: String = "Voice Note",
        filePath: String = "/tmp/$id.ogg",
        createdAtEpochMs: Long = 1_700_000_000_000L,
        durationMs: Long = 10_000L,
        fileSizeBytes: Long = 40_000L,
        languageCode: String = "",
        task: String = "transcribe",
        status: TranscriptionStatus = TranscriptionStatus.QUEUED,
        progressChunk: Int = 0,
        totalChunks: Int = 0,
        errorMessage: String? = null,
        fullTranscript: String = "",
        segmentsJson: String = "[]",
        isTranscriptEdited: Boolean = false,
        waveformPeaksJson: String = "[]",
    ): RecordingEntity = RecordingEntity(
        id = id,
        title = title,
        filePath = filePath,
        createdAtEpochMs = createdAtEpochMs,
        durationMs = durationMs,
        fileSizeBytes = fileSizeBytes,
        languageCode = languageCode,
        task = task,
        status = status,
        progressChunk = progressChunk,
        totalChunks = totalChunks,
        errorMessage = errorMessage,
        fullTranscript = fullTranscript,
        segmentsJson = segmentsJson,
        isTranscriptEdited = isTranscriptEdited,
        waveformPeaksJson = waveformPeaksJson,
    )

    private class FakeRecordingGroupDao : com.voicepad.app.data.db.RecordingGroupDao {
        private val groups = MutableStateFlow<Map<String, com.voicepad.app.data.db.RecordingGroupEntity>>(emptyMap())

        override fun observeAll(): Flow<List<com.voicepad.app.data.db.RecordingGroupEntity>> =
            groups.map { it.values.sortedBy { g -> g.sortOrder } }

        override suspend fun getById(id: String) = groups.value[id]

        override suspend fun upsert(group: com.voicepad.app.data.db.RecordingGroupEntity) {
            groups.value = groups.value + (group.id to group)
        }

        override suspend fun deleteById(id: String) {
            groups.value = groups.value - id
        }
    }

    private class FakeRecordingDao : RecordingDao {
        private val state = MutableStateFlow<Map<String, RecordingEntity>>(emptyMap())
        var lastSearchQuery: String? = null

        override fun observeAll(): Flow<List<RecordingEntity>> =
            state.map { map -> map.values.sortedByDescending { it.createdAtEpochMs } }

        override fun search(query: String): Flow<List<RecordingEntity>> {
            lastSearchQuery = query
            return state.map { map ->
                map.values
                    .filter { entity ->
                        entity.title.contains(query, ignoreCase = true) ||
                            entity.fullTranscript.contains(query, ignoreCase = true)
                    }
                    .sortedByDescending { it.createdAtEpochMs }
            }
        }

        override fun observeById(id: String): Flow<RecordingEntity?> =
            state.map { map -> map[id] }

        override suspend fun getById(id: String): RecordingEntity? = state.value[id]

        override suspend fun upsert(entity: RecordingEntity) {
            state.value = state.value + (entity.id to entity)
        }

        override suspend fun updateTitle(id: String, title: String) {
            val current = state.value[id] ?: return
            state.value = state.value + (id to current.copy(title = title, isTitleUserEdited = true))
        }

        override suspend fun updateAutoTitle(id: String, title: String) {
            val current = state.value[id] ?: return
            if (!current.isTitleUserEdited) {
                state.value = state.value + (id to current.copy(title = title))
            }
        }

        override suspend fun updateGroupForIds(ids: List<String>, groupId: String?) {
            state.value = state.value.toMutableMap().apply {
                ids.forEach { id ->
                    this[id]?.let { put(id, it.copy(groupId = groupId)) }
                }
            }
        }

        override suspend fun clearGroupReferences(groupId: String) {
            state.value = state.value.mapValues { (_, entity) ->
                if (entity.groupId == groupId) entity.copy(groupId = null) else entity
            }
        }

        override suspend fun updateAudioMetadata(
            id: String,
            durationMs: Long,
            waveformPeaksJson: String,
        ) {
            val current = state.value[id] ?: return
            state.value = state.value + (
                id to current.copy(
                    durationMs = durationMs,
                    waveformPeaksJson = waveformPeaksJson,
                )
                )
        }

        override suspend fun updateTranscriptionProgress(
            id: String,
            status: TranscriptionStatus,
            progressChunk: Int,
            totalChunks: Int,
            errorMessage: String?,
        ) {
            val current = state.value[id] ?: return
            state.value = state.value + (
                id to current.copy(
                    status = status,
                    progressChunk = progressChunk,
                    totalChunks = totalChunks,
                    errorMessage = errorMessage,
                )
                )
        }

        override suspend fun updatePartialTranscript(
            id: String,
            fullTranscript: String,
            segmentsJson: String,
            languageCode: String,
            progressChunk: Int,
            totalChunks: Int,
            status: TranscriptionStatus,
        ) {
            val current = state.value[id] ?: return
            state.value = state.value + (
                id to current.copy(
                    fullTranscript = fullTranscript,
                    segmentsJson = segmentsJson,
                    languageCode = languageCode,
                    progressChunk = progressChunk,
                    totalChunks = totalChunks,
                    status = status,
                    errorMessage = null,
                )
                )
        }

        override suspend fun updateTranscript(
            id: String,
            fullTranscript: String,
            segmentsJson: String,
            languageCode: String,
            task: String,
            status: TranscriptionStatus,
            isEdited: Boolean,
        ) {
            val current = state.value[id] ?: return
            state.value = state.value + (
                id to current.copy(
                    fullTranscript = fullTranscript,
                    segmentsJson = segmentsJson,
                    languageCode = languageCode,
                    task = task,
                    status = status,
                    progressChunk = 0,
                    totalChunks = 0,
                    errorMessage = null,
                    isTranscriptEdited = isEdited,
                )
                )
        }

        override suspend fun deleteById(id: String) {
            state.value = state.value - id
        }
    }
}
