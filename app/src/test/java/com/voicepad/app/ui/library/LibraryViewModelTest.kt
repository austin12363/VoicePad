package com.voicepad.app.ui.library

import com.voicepad.app.data.db.RecordingDao
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.data.repository.RecordingRepository
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun groupRecordingsByDateBucketsTodayYesterdayAndEarlier() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val todayMorning = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 8)
        }.timeInMillis
        val yesterday = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis
        val earlier = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -5)
        }.timeInMillis

        val items = listOf(
            sample("1", "Today note", todayMorning),
            sample("2", "Yesterday note", yesterday),
            sample("3", "Older note", earlier),
        )

        val groups = LibraryViewModel.groupRecordingsByDate(items, nowMs = now)
        assertEquals(listOf(DateBucket.TODAY, DateBucket.YESTERDAY, DateBucket.EARLIER), groups.map { it.bucket })
        assertEquals(listOf("1"), groups[0].items.map { it.id })
        assertEquals(listOf("2"), groups[1].items.map { it.id })
        assertEquals(listOf("3"), groups[2].items.map { it.id })
    }

    @Test
    fun selectionModeEnterToggleSelectAllClearAndBulkDeleteWork() = runTest {
        val dao = InMemoryRecordingDao(
            listOf(
                sample("a", "First", 300L),
                sample("b", "Second", 200L),
                sample("c", "Third", 100L),
            ),
        )
        val viewModel = LibraryViewModel(RecordingRepository(dao))
        advanceUntilIdle()

        assertTrue(viewModel.selectedIds.value.isEmpty())

        viewModel.enterSelection("a")
        assertEquals(setOf("a"), viewModel.selectedIds.value)

        viewModel.toggleSelection("b")
        assertEquals(setOf("a", "b"), viewModel.selectedIds.value)

        viewModel.toggleSelection("a")
        assertEquals(setOf("b"), viewModel.selectedIds.value)

        viewModel.selectAll(listOf("a", "b", "c"))
        assertEquals(setOf("a", "b", "c"), viewModel.selectedIds.value)

        viewModel.deleteRecordings(setOf("a", "c"))
        advanceUntilIdle()
        assertEquals(setOf("b"), viewModel.selectedIds.value)
        assertEquals(listOf("b"), dao.getAllSnapshot().map { it.id })

        viewModel.clearSelection()
        assertTrue(viewModel.selectedIds.value.isEmpty())
    }

    @Test
    fun renameRecordingTrimsTitleAndIgnoresBlank() = runTest {
        val dao = InMemoryRecordingDao(listOf(sample("a", "Note · 21:03", 100L)))
        val viewModel = LibraryViewModel(RecordingRepository(dao))
        advanceUntilIdle()

        viewModel.renameRecording("a", "   ")
        advanceUntilIdle()
        assertEquals("Note · 21:03", dao.getById("a")?.title)

        viewModel.renameRecording("a", "  Client Call Notes  ")
        advanceUntilIdle()
        assertEquals("Client Call Notes", dao.getById("a")?.title)
    }

    private fun sample(id: String, title: String, createdAt: Long): RecordingEntity =
        RecordingEntity(
            id = id,
            title = title,
            filePath = "",
            createdAtEpochMs = createdAt,
            durationMs = 12_000L,
            fileSizeBytes = 36_000L,
            languageCode = "tl,en",
            task = "transcribe",
            status = TranscriptionStatus.COMPLETED,
            fullTranscript = "Sample transcript",
        )

    private class InMemoryRecordingDao(initial: List<RecordingEntity>) : RecordingDao {
        private val items = MutableStateFlow(initial.associateBy { it.id }.toMutableMap())

        fun getAllSnapshot(): List<RecordingEntity> =
            items.value.values.sortedByDescending { it.createdAtEpochMs }

        override fun observeAll(): Flow<List<RecordingEntity>> =
            items.map { map -> map.values.sortedByDescending { it.createdAtEpochMs } }

        override fun search(query: String): Flow<List<RecordingEntity>> =
            items.map { map ->
                map.values
                    .filter {
                        it.title.contains(query, ignoreCase = true) ||
                            it.fullTranscript.contains(query, ignoreCase = true)
                    }
                    .sortedByDescending { it.createdAtEpochMs }
            }

        override fun observeById(id: String): Flow<RecordingEntity?> =
            items.map { it[id] }

        override suspend fun getById(id: String): RecordingEntity? = items.value[id]

        override suspend fun upsert(entity: RecordingEntity) {
            items.value = items.value.toMutableMap().apply { put(entity.id, entity) }
        }

        override suspend fun updateTitle(id: String, title: String) {
            val existing = items.value[id] ?: return
            items.value = items.value.toMutableMap().apply {
                put(id, existing.copy(title = title, isTitleUserEdited = true))
            }
        }

        override suspend fun updateAutoTitle(id: String, title: String) {
            val existing = items.value[id] ?: return
            if (!existing.isTitleUserEdited) {
                items.value = items.value.toMutableMap().apply { put(id, existing.copy(title = title)) }
            }
        }

        override suspend fun updateGroupForIds(ids: List<String>, groupId: String?) {
            items.value = items.value.toMutableMap().apply {
                ids.forEach { id ->
                    this[id]?.let { put(id, it.copy(groupId = groupId)) }
                }
            }
        }

        override suspend fun clearGroupReferences(groupId: String) {
            items.value = items.value.mapValues { (_, entity) ->
                if (entity.groupId == groupId) entity.copy(groupId = null) else entity
            }.toMutableMap()
        }

        override suspend fun updateAudioMetadata(
            id: String,
            durationMs: Long,
            waveformPeaksJson: String,
        ) {
            val existing = items.value[id] ?: return
            items.value = items.value.toMutableMap().apply {
                put(
                    id,
                    existing.copy(
                        durationMs = durationMs,
                        waveformPeaksJson = waveformPeaksJson,
                    ),
                )
            }
        }

        override suspend fun updateTranscriptionProgress(
            id: String,
            status: TranscriptionStatus,
            progressChunk: Int,
            totalChunks: Int,
            errorMessage: String?,
        ) {
            val existing = items.value[id] ?: return
            items.value = items.value.toMutableMap().apply {
                put(
                    id,
                    existing.copy(
                        status = status,
                        progressChunk = progressChunk,
                        totalChunks = totalChunks,
                        errorMessage = errorMessage,
                    ),
                )
            }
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
            val existing = items.value[id] ?: return
            items.value = items.value.toMutableMap().apply {
                put(
                    id,
                    existing.copy(
                        fullTranscript = fullTranscript,
                        segmentsJson = segmentsJson,
                        languageCode = languageCode,
                        progressChunk = progressChunk,
                        totalChunks = totalChunks,
                        status = status,
                        errorMessage = null,
                    ),
                )
            }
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
            val existing = items.value[id] ?: return
            items.value = items.value.toMutableMap().apply {
                put(
                    id,
                    existing.copy(
                        fullTranscript = fullTranscript,
                        segmentsJson = segmentsJson,
                        languageCode = languageCode,
                        task = task,
                        status = status,
                        isTranscriptEdited = isEdited,
                    ),
                )
            }
        }

        override suspend fun deleteById(id: String) {
            items.value = items.value.toMutableMap().apply { remove(id) }
        }
    }
}
