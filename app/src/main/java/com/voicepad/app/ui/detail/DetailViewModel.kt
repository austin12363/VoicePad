package com.voicepad.app.ui.detail

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voicepad.app.audio.PlaybackController
import com.voicepad.app.audio.PlaybackUiState
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.RecordingGroupEntity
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
    val groups: List<RecordingGroupEntity> = emptyList(),
    val isLoading: Boolean = true,
    val segments: List<TranscriptSegment> = emptyList(),
    val waveformPeaks: List<Float> = emptyList(),
    val playback: PlaybackUiState = PlaybackUiState(),
    val isEditingTitle: Boolean = false,
    val isEditingTranscript: Boolean = false,
    val editedSegmentTexts: List<String> = emptyList(),
    val snackbarMessage: String? = null,
) {
    val hasUnsavedTranscriptChanges: Boolean
        get() = isEditingTranscript && (
            editedSegmentTexts.size != segments.size ||
                editedSegmentTexts.indices.any { idx ->
                    editedSegmentTexts[idx].trim() != segments[idx].text.trim()
                }
            )
}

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
            recordingRepository.observeGroups().collect { groupList ->
                _uiState.update { it.copy(groups = groupList) }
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
            recordingRepository.renameRecording(current.id, trimmed)
        }
    }

    fun cancelEditingTitle() {
        _uiState.update { it.copy(isEditingTitle = false) }
    }

    fun assignGroup(groupId: String?) {
        val current = _uiState.value.recording ?: return
        viewModelScope.launch {
            recordingRepository.assignGroup(listOf(current.id), groupId)
        }
    }

    fun createGroupAndAssign(name: String, colorKey: String, iconKey: String) {
        val current = _uiState.value.recording ?: return
        viewModelScope.launch {
            val created = recordingRepository.createGroup(
                name = name,
                colorKey = colorKey,
                iconKey = iconKey,
                sortOrder = _uiState.value.groups.size,
            )
            if (created != null) {
                recordingRepository.assignGroup(listOf(current.id), created.id)
            }
        }
    }

    fun renameSpeaker(oldLabel: String, newLabel: String) {
        val current = _uiState.value.recording ?: return
        viewModelScope.launch {
            recordingRepository.renameSpeaker(current.id, oldLabel, newLabel)
            postMessage("Renamed $oldLabel to ${newLabel.trim()}")
        }
    }

    fun togglePlayPause() {
        val recording = _uiState.value.recording ?: return
        if (playbackController.state.value.loadedRecordingId != recording.id) {
            attemptedLoadRecordingId = recording.id
            lastLoadedFilePath = recording.filePath
            playbackController.load(
                recordingId = recording.id,
                filePath = recording.filePath,
                fallbackDurationMs = recording.durationMs,
            )
        }
        playbackController.togglePlayPause()
    }

    fun seekTo(positionMs: Long) {
        val recording = _uiState.value.recording ?: return
        if (playbackController.state.value.loadedRecordingId != recording.id) {
            attemptedLoadRecordingId = recording.id
            lastLoadedFilePath = recording.filePath
            playbackController.load(
                recordingId = recording.id,
                filePath = recording.filePath,
                fallbackDurationMs = recording.durationMs,
            )
        }
        playbackController.seekTo(positionMs)
    }

    fun cycleSpeed() {
        val current = playbackController.state.value.playbackSpeed
        val idx = SPEED_STEPS.indexOfFirst { abs(it - current) < 0.01f }
        val next = if (idx < 0) SPEED_STEPS[1] else SPEED_STEPS[(idx + 1) % SPEED_STEPS.size]
        playbackController.setSpeed(next)
    }

    fun toggleSkipSilence() {
        playbackController.toggleSkipSilence()
    }

    fun startEditingTranscript() {
        val current = _uiState.value
        val recording = current.recording ?: return
        val baseSegments = if (current.segments.isNotEmpty()) {
            current.segments
        } else if (recording.fullTranscript.isNotBlank()) {
            listOf(
                TranscriptSegment(
                    startMs = 0L,
                    endMs = recording.durationMs,
                    text = recording.fullTranscript,
                    languageCode = recording.languageCode,
                ),
            )
        } else {
            return
        }
        editingSegmentsSnapshot = baseSegments
        _uiState.update {
            it.copy(
                segments = baseSegments,
                isEditingTranscript = true,
                editedSegmentTexts = baseSegments.map { seg -> seg.text },
            )
        }
    }

    fun updateEditedSegmentText(index: Int, newText: String) {
        _uiState.update { current ->
            if (index !in current.editedSegmentTexts.indices) {
                current
            } else {
                val updated = current.editedSegmentTexts.toMutableList()
                updated[index] = newText
                current.copy(editedSegmentTexts = updated)
            }
        }
    }

    fun saveEditedTranscript() {
        val current = _uiState.value
        val recording = current.recording ?: return
        val snapshot = editingSegmentsSnapshot.ifEmpty { current.segments }
        val updatedSegments = snapshot.mapIndexedNotNull { idx, segment ->
            val editedText = current.editedSegmentTexts.getOrNull(idx)?.trim().orEmpty()
            if (editedText.isEmpty()) null else segment.copy(text = editedText)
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
            recordingRepository.saveEditedSegments(recording.id, updatedSegments)
            postMessage("Transcript saved")
        }
    }

    fun cancelEditingTranscript() {
        val latest = _uiState.value.recording
        editingSegmentsSnapshot = emptyList()
        _uiState.update {
            it.copy(
                isEditingTranscript = false,
                editedSegmentTexts = emptyList(),
                segments = latest?.let { rec -> decodeSegments(rec.segmentsJson) } ?: emptyList(),
            )
        }
    }

    fun retryTranscription() {
        val recording = _uiState.value.recording ?: return
        retranscribe(recording.languageCode, recording.task)
    }

    fun retranscribe(languageCode: String, task: String) {
        val recording = _uiState.value.recording ?: return
        editingSegmentsSnapshot = emptyList()
        _uiState.update {
            it.copy(
                isEditingTranscript = false,
                editedSegmentTexts = emptyList(),
            )
        }
        viewModelScope.launch {
            recordingRepository.markQueued(
                id = recording.id,
                languageCode = languageCode,
                task = task,
            )
            TranscriptionWorker.enqueue(
                context = appContext,
                recordingId = recording.id,
                language = languageCode,
                task = task,
            )
            postMessage("Re-transcribing offline…")
        }
    }

    fun deleteRecording(onDeleted: () -> Unit) {
        val recording = _uiState.value.recording ?: return
        isDeleting = true
        if (playbackController.state.value.loadedRecordingId == recording.id) {
            playbackController.stopAndUnload()
        }
        viewModelScope.launch {
            recordingRepository.deleteRecording(recording.id)
            onDeleted()
        }
    }

    fun postMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        if (playbackController.state.value.isPlaying) {
            playbackController.pause()
        }
    }

    companion object {
        private val SPEED_STEPS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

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
                    appContext = appContext,
                    recordingRepository = recordingRepository,
                    playbackController = playbackController,
                ) as T
            }
        }
    }
}
