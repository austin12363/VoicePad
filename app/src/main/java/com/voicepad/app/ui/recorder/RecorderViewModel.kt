package com.voicepad.app.ui.recorder

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.voicepad.app.audio.RecorderController
import com.voicepad.app.audio.RecorderPhase
import com.voicepad.app.audio.RecordingSessionState
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.data.db.encodeWaveformPeaks
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.data.repository.RecordingRepository
import com.voicepad.app.speech.TranscriptionWorker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RecorderViewModel(
    private val appContext: Context,
    private val recorderController: RecorderController,
    private val recordingRepository: RecordingRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    val sessionState: StateFlow<RecordingSessionState> = recorderController.state

    private val _selectedLanguage = MutableStateFlow("")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _selectedTask = MutableStateFlow(UserPreferencesRepository.TASK_TRANSCRIBE)
    val selectedTask: StateFlow<String> = _selectedTask.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _savedRecordingId = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val savedRecordingId: SharedFlow<String> = _savedRecordingId.asSharedFlow()

    @Volatile
    private var hasUserOverriddenSelection = false

    init {
        viewModelScope.launch {
            val prefs = runCatching {
                userPreferencesRepository.preferencesFlow.first()
            }.getOrNull()
            if (prefs != null && !hasUserOverriddenSelection) {
                _selectedLanguage.value = prefs.defaultLanguage
                _selectedTask.value = normalizeTask(prefs.defaultTask)
            }
        }

        viewModelScope.launch {
            recorderController.state.collect { state ->
                if (_isSaving.value && state.phase == RecorderPhase.IDLE && state.errorMessage != null) {
                    _isSaving.value = false
                }
            }
        }

        viewModelScope.launch {
            recorderController.completedRecordings.collect { result ->
                _isSaving.value = true
                try {
                    val nowMs = System.currentTimeMillis()
                    val recordingId = UUID.randomUUID().toString()
                    val title = formatAutoTitle(nowMs)
                    val languageCode = _selectedLanguage.value
                    val task = _selectedTask.value

                    val entity = RecordingEntity(
                        id = recordingId,
                        title = title,
                        filePath = result.filePath,
                        createdAtEpochMs = nowMs,
                        durationMs = result.durationMs,
                        fileSizeBytes = result.fileSizeBytes,
                        languageCode = languageCode,
                        task = task,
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
                    _savedRecordingId.emit(entity.id)
                } finally {
                    _isSaving.value = false
                }
            }
        }
    }

    fun startOrToggleRecording() {
        when (sessionState.value.phase) {
            RecorderPhase.IDLE -> recorderController.startRecording()
            RecorderPhase.RECORDING -> recorderController.pauseRecording()
            RecorderPhase.PAUSED -> recorderController.resumeRecording()
        }
    }

    fun saveRecording() {
        if (sessionState.value.phase == RecorderPhase.IDLE || _isSaving.value) return
        _isSaving.value = true
        recorderController.stopAndSave()
    }

    fun discardRecording() {
        _isSaving.value = false
        recorderController.discardRecording()
    }

    fun selectLanguageAndTask(code: String, task: String) {
        hasUserOverriddenSelection = true
        _selectedLanguage.value = code.trim()
        _selectedTask.value = normalizeTask(task)
    }

    fun clearError() {
        recorderController.clearError()
    }

    private fun normalizeTask(task: String): String =
        if (task.trim().lowercase(Locale.ROOT) == UserPreferencesRepository.TASK_TRANSLATE) {
            UserPreferencesRepository.TASK_TRANSLATE
        } else {
            UserPreferencesRepository.TASK_TRANSCRIBE
        }

    private fun formatAutoTitle(epochMs: Long): String {
        val formatter = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
        return "VoicePad Note · ${formatter.format(Date(epochMs))}"
    }

    companion object {
        fun factory(
            appContext: Context,
            recorderController: RecorderController,
            recordingRepository: RecordingRepository,
            userPreferencesRepository: UserPreferencesRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RecorderViewModel(
                    appContext = appContext.applicationContext,
                    recorderController = recorderController,
                    recordingRepository = recordingRepository,
                    userPreferencesRepository = userPreferencesRepository,
                )
            }
        }
    }
}
