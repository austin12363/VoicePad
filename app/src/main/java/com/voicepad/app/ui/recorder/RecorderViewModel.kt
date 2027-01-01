package com.voicepad.app.ui.recorder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.audio.AudioEncodingOptions
import com.voicepad.app.audio.AudioInputPreset
import com.voicepad.app.audio.MicrophoneCapabilities
import com.voicepad.app.audio.RecorderController
import com.voicepad.app.audio.RecorderPhase
import com.voicepad.app.audio.RecordingSaveCoordinator
import com.voicepad.app.audio.RecordingSessionState
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.WhisperLanguages
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class RecorderViewModel(
    private val recorderController: RecorderController,
    private val recordingSaveCoordinator: RecordingSaveCoordinator,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val microphoneCapabilities: StateFlow<MicrophoneCapabilities> =
        MutableStateFlow(MicrophoneCapabilities()),
) : ViewModel() {

    val sessionState: StateFlow<RecordingSessionState> = recorderController.state
    val isSaving: StateFlow<Boolean> = recordingSaveCoordinator.isSaving
    val savedRecordingId: SharedFlow<String> = recordingSaveCoordinator.savedRecordingIds

    private val _selectedLanguage = MutableStateFlow(recorderController.activeLanguageCode.value)
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _selectedTask = MutableStateFlow(recorderController.activeTask.value)
    val selectedTask: StateFlow<String> = _selectedTask.asStateFlow()

    private val _audioCodec = MutableStateFlow(AudioCodec.OPUS)
    val audioCodec: StateFlow<AudioCodec> = _audioCodec.asStateFlow()

    private val _bitrateKbps = MutableStateFlow(AudioCodec.OPUS.defaultBitrateKbps)
    val bitrateKbps: StateFlow<Int> = _bitrateKbps.asStateFlow()

    private val _channelCount = MutableStateFlow(1)
    val channelCount: StateFlow<Int> = _channelCount.asStateFlow()

    private val _inputPreset = MutableStateFlow(AudioInputPreset.STANDARD)
    val inputPreset: StateFlow<AudioInputPreset> = _inputPreset.asStateFlow()

    private val _encodingOptions = MutableStateFlow(AudioEncodingOptions())

    @Volatile
    private var hasUserOverriddenSelection = false

    init {
        viewModelScope.launch {
            combine(
                userPreferencesRepository.preferencesFlow,
                microphoneCapabilities,
            ) { prefs, micCaps ->
                prefs to micCaps
            }.collect { (prefs, micCaps) ->
                _audioCodec.value = prefs.audioCodec
                _bitrateKbps.value = prefs.audioBitrateKbps
                _channelCount.value = prefs.resolvedChannelCount(micCaps)
                _inputPreset.value = prefs.audioInputPreset
                _encodingOptions.value = prefs.audioEncodingOptions
                if (
                    !hasUserOverriddenSelection &&
                    recorderController.state.value.phase == RecorderPhase.IDLE
                ) {
                    val normalizedTask = normalizeTask(prefs.defaultTask)
                    _selectedLanguage.value = prefs.defaultLanguage
                    _selectedTask.value = normalizedTask
                    recorderController.setLanguageAndTask(prefs.defaultLanguage, normalizedTask)
                }
            }
        }
        viewModelScope.launch {
            recorderController.activeLanguageCode.collect { code ->
                _selectedLanguage.value = code
            }
        }
        viewModelScope.launch {
            recorderController.activeTask.collect { task ->
                _selectedTask.value = task
            }
        }
    }

    fun startOrToggleRecording() {
        when (sessionState.value.phase) {
            RecorderPhase.IDLE -> recorderController.startRecording(
                codec = _audioCodec.value,
                bitrateKbps = _bitrateKbps.value,
                channelCount = _channelCount.value,
                inputPreset = _inputPreset.value,
                languageCode = _selectedLanguage.value,
                task = _selectedTask.value,
                encodingOptions = _encodingOptions.value,
            )
            RecorderPhase.RECORDING -> recorderController.pauseRecording()
            RecorderPhase.PAUSED -> recorderController.resumeRecording()
        }
    }

    fun saveRecording() {
        if (sessionState.value.phase == RecorderPhase.IDLE || isSaving.value) return
        recordingSaveCoordinator.markSavingStarted()
        recorderController.stopAndSave()
    }

    fun discardRecording() {
        recordingSaveCoordinator.clearSaving()
        recorderController.discardRecording()
    }

    fun selectLanguageAndTask(code: String, task: String) {
        hasUserOverriddenSelection = true
        val normalizedCode = WhisperLanguages.normalizeCode(code)
        val normalizedTask = normalizeTask(task)
        _selectedLanguage.value = normalizedCode
        _selectedTask.value = normalizedTask
        recorderController.setLanguageAndTask(normalizedCode, normalizedTask)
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

    companion object {
        fun factory(
            recorderController: RecorderController,
            recordingSaveCoordinator: RecordingSaveCoordinator,
            userPreferencesRepository: UserPreferencesRepository,
            microphoneCapabilities: StateFlow<MicrophoneCapabilities>,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RecorderViewModel(
                    recorderController = recorderController,
                    recordingSaveCoordinator = recordingSaveCoordinator,
                    userPreferencesRepository = userPreferencesRepository,
                    microphoneCapabilities = microphoneCapabilities,
                )
            }
        }
    }
}
