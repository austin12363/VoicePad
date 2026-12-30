package com.voicepad.app.ui.detail

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voicepad.app.audio.PlaybackController
import com.voicepad.app.audio.PlaybackUiState
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.data.db.decodeSegments
import com.voicepad.app.data.db.decodeWaveformPeaks
import com.voicepad.app.data.repository.RecordingRepository
import com.voicepad.app.speech.TranscriptionWorker
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val recording: RecordingEntity? = null,
    val isLoading: Boolean = true,
    val segments: List<TranscriptSegment> = emptyList(),
    val waveformPeaks: List<Float> = emptyList(),
    val playback: PlaybackUiState = PlaybackUiState(),
    val isEditingTitle: Boolean = false,
    val isEditingTranscript: Boolean = false,
    val editedSegmentTexts: List<String> = emptyList(),
    val snackbarMessage: String? = null,
)

class DetailViewModel(
    private val recordingId: String,
    appContext: Context,
    private val recordingRepository: RecordingRepository,
    private val playbackController: PlaybackController,
) : ViewModel() {

    private val appContext: Context = appContext.applicationContext

    private val _uiState = MutableStateFlow(
        DetailUiState(playback = playbackController.state.value),
    )
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private var attemptedLoadRecordingId: String? = null
    private var lastLoadedFilePath: String? = null
    private var editingSegmentsSnapshot: List<TranscriptSegment> = emptyList()
    private var isDeleting: Boolean = false

    init {
        viewModelScope.launch {
            playbackController.state.collect { playbackState ->
                _uiState.update { it.copy(playback = playbackState) }
            }
        }

        viewModelScope.launch {
            recordingRepository.observeById(recordingId).collect { recording ->
                if (recording == null) {
                    editingSegmentsSnapshot = emptyList()
                    _uiState.update {
                        it.copy(
                            recording = null,
                            isLoading = false,
                            segments = emptyList(),
                            waveformPeaks = emptyList(),
                            isEditingTitle = false,
                            isEditingTranscript = false,
                            editedSegmentTexts = emptyList(),
                        )
                    }
                    return@collect
                }

                val decodedSegments = decodeSegments(recording.segmentsJson)
                val decodedPeaks = decodeWaveformPeaks(recording.waveformPeaksJson)

                _uiState.update { current ->
                    current.copy(
                        recording = recording,
                        isLoading = false,
                        segments = if (current.isEditingTranscript && editingSegmentsSnapshot.isNotEmpty()) {
                            editingSegmentsSnapshot
                        } else {
                            decodedSegments
                        },
                        waveformPeaks = decodedPeaks,
                    )
                }

                val currentLoadedId = playbackController.state.value.loadedRecordingId
                val shouldLoad = currentLoadedId != recording.id &&
                    (attemptedLoadRecordingId != recording.id || lastLoadedFilePath != recording.filePath)
                if (shouldLoad && !isDeleting) {
                    attemptedLoadRecordingId = recording.id
                    lastLoadedFilePath = recording.filePath
                    playbackController.load(
                        recordingId = recording.id,
                        filePath = recording.filePath,
                        fallbackDurationMs = recording.durationMs,
                    )
                }
            }
        }
    }

    fun startEditingTitle() {
        if (_uiState.value.recording == null) return
        _uiState.update { it.copy(isEditingTitle = true) }
    }

    fun commitTitle(newTitle: String) {
        val current = _uiState.value.recording
        val trimmed = newTitle.trim()
        _uiState.update { it.copy(isEditingTitle = false) }
        if (current == null || trimmed.isEmpty() || trimmed == current.title) return

        viewModelScope.launch {
            recordingRepository.renameRecording(recordingId, trimmed)
        }
    }

    fun cancelEditingTitle() {
        _uiState.update { it.copy(isEditingTitle = false) }
    }

    fun startEditingTranscript() {
        val state = _uiState.value
        val recording = state.recording ?: return
        val seedSegments = when {
            state.segments.isNotEmpty() -> state.segments
            recording.fullTranscript.isNotBlank() -> listOf(
                TranscriptSegment(
                    startMs = 0L,
                    endMs = recording.durationMs.coerceAtLeast(0L),
                    text = recording.fullTranscript.trim(),
                ),
            )
            else -> return
        }

        editingSegmentsSnapshot = seedSegments
        _uiState.update {
            it.copy(
                isEditingTranscript = true,
                segments = seedSegments,
                editedSegmentTexts = seedSegments.map { seg -> seg.text },
            )
        }
    }

    fun updateEditedSegmentText(index: Int, text: String) {
        _uiState.update { state ->
            if (index !in state.editedSegmentTexts.indices) return@update state
            val updated = state.editedSegmentTexts.toMutableList()
            updated[index] = text
            state.copy(editedSegmentTexts = updated)
        }
    }

    fun saveEditedTranscript() {
        val state = _uiState.value
        if (!state.isEditingTranscript) return

        val baseSegments = editingSegmentsSnapshot
        val updatedSegments = baseSegments.mapIndexedNotNull { index, segment ->
            val editedText = state.editedSegmentTexts.getOrNull(index)?.trim().orEmpty()
            if (editedText.isEmpty()) {
                null
            } else {
                segment.copy(text = editedText)
            }
        }

        editingSegmentsSnapshot = emptyList()
        _uiState.update {
            it.copy(
                isEditingTranscript = false,
                editedSegmentTexts = emptyList(),
                segments = updatedSegments,
            )
        }

        viewModelScope.launch {
            recordingRepository.saveEditedSegments(recordingId, updatedSegments)
            postMessage("Transcript saved")
        }
    }

    fun cancelEditingTranscript() {
        editingSegmentsSnapshot = emptyList()
        val recording = _uiState.value.recording
        val restoredSegments = recording?.let { decodeSegments(it.segmentsJson) }.orEmpty()
        _uiState.update {
            it.copy(
                isEditingTranscript = false,
                editedSegmentTexts = emptyList(),
                segments = restoredSegments,
            )
        }
    }

    fun retranscribe(languageCode: String, task: String) {
        if (_uiState.value.recording == null) return
        editingSegmentsSnapshot = emptyList()
        _uiState.update {
            it.copy(
                isEditingTranscript = false,
                editedSegmentTexts = emptyList(),
            )
        }

        viewModelScope.launch {
            recordingRepository.markQueued(recordingId, languageCode, task)
            TranscriptionWorker.enqueue(appContext, recordingId, languageCode, task)
            postMessage("Queued for offline transcription")
        }
    }

    fun retryTranscription() {
        val recording = _uiState.value.recording ?: return
        retranscribe(recording.languageCode, recording.task)
    }

    fun togglePlayPause() {
        if (playbackController.state.value.loadedRecordingId != recordingId) return
        playbackController.togglePlayPause()
    }

    fun seekTo(ms: Long) {
        if (playbackController.state.value.loadedRecordingId != recordingId) return
        playbackController.seekTo(ms.coerceAtLeast(0L))
    }

    fun cycleSpeed() {
        val options = PlaybackController.SPEED_OPTIONS
        if (options.isEmpty()) return
        val current = playbackController.state.value.playbackSpeed
        val currentIndex = options.indexOfFirst { abs(it - current) < 0.01f }
        val nextSpeed = options[(currentIndex + 1) % options.size]
        playbackController.setSpeed(nextSpeed)
    }

    fun pausePlayback() {
        if (playbackController.state.value.loadedRecordingId == recordingId) {
            playbackController.pause()
        }
    }

    fun deleteRecording(onDeleted: () -> Unit) {
        if (isDeleting) return
        isDeleting = true
        viewModelScope.launch {
            playbackController.stopAndUnload()
            recordingRepository.deleteRecording(recordingId)
            onDeleted()
        }
    }

    fun postMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        if (playbackController.state.value.loadedRecordingId == recordingId) {
            playbackController.pause()
        }
        super.onCleared()
    }

    companion object {
        fun factory(
            recordingId: String,
            appContext: Context,
            recordingRepository: RecordingRepository,
            playbackController: PlaybackController,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(DetailViewModel::class.java)) {
                    "Unknown ViewModel class: ${modelClass.name}"
                }
                return DetailViewModel(
                    recordingId = recordingId,
                    appContext = appContext.applicationContext,
                    recordingRepository = recordingRepository,
                    playbackController = playbackController,
                ) as T
            }
        }
    }
}
