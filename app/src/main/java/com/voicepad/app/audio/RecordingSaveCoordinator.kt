package com.voicepad.app.audio

import android.content.Context
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.data.db.encodeWaveformPeaks
import com.voicepad.app.data.repository.RecordingRepository
import com.voicepad.app.speech.TranscriptionWorker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Single application-scoped owner for persisting completed recordings and
 * enqueuing [TranscriptionWorker], so both the Library Mini-Recorder Popup and
 * full-screen RecorderScreen share one save pipeline without double-saving.
 */
class RecordingSaveCoordinator(
    private val appContext: Context,
    private val recorderController: RecorderController,
    private val recordingRepository: RecordingRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _savedRecordingIds = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val savedRecordingIds: SharedFlow<String> = _savedRecordingIds.asSharedFlow()

    init {
        scope.launch {
            recorderController.completedRecordings.collect { result ->
                persistCompletedRecording(result)
            }
        }
        scope.launch {
            recorderController.state.collect { state ->
                if (_isSaving.value && state.phase == RecorderPhase.IDLE && state.errorMessage != null) {
                    _isSaving.value = false
                }
            }
        }
    }

    fun markSavingStarted() {
        _isSaving.value = true
    }

    fun clearSaving() {
        _isSaving.value = false
    }

    private suspend fun persistCompletedRecording(result: RecordingCompletedResult) {
        _isSaving.value = true
        try {
            val nowMs = System.currentTimeMillis()
            val entity = RecordingEntity(
                id = UUID.randomUUID().toString(),
                title = formatDefaultTitle(nowMs),
                filePath = result.filePath,
                createdAtEpochMs = nowMs,
                durationMs = result.durationMs,
                fileSizeBytes = result.fileSizeBytes,
                languageCode = recorderController.activeLanguageCode.value,
                task = recorderController.activeTask.value,
                status = TranscriptionStatus.QUEUED,
                waveformPeaksJson = encodeWaveformPeaks(result.waveformPeaks),
            )
            recordingRepository.upsert(entity)
            TranscriptionWorker.enqueue(
                context = appContext,
                recordingId = entity.id,
                language = entity.languageCode,
                task = entity.task,
            )
            _savedRecordingIds.emit(entity.id)
        } finally {
            _isSaving.value = false
        }
    }

    companion object {
        internal fun formatDefaultTitle(epochMs: Long): String {
            val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
            return "Note · ${formatter.format(Date(epochMs))}"
        }
    }
}
