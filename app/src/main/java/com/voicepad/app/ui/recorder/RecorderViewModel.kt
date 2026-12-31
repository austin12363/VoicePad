package com.voicepad.app.ui.recorder

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.audio.RecorderController
import com.voicepad.app.audio.RecorderPhase
import com.voicepad.app.audio.RecordingSessionState
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.data.db.buildFullTranscript
import com.voicepad.app.data.db.encodeSegments
import com.voicepad.app.data.db.encodeWaveformPeaks
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.data.repository.RecordingRepository
import com.voicepad.app.model.ModelManager
import com.voicepad.app.model.WhisperLanguages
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
    private val modelManager: ModelManager,
) : ViewModel() {

    val sessionState: StateFlow<RecordingSessionState> = recorderController.state

    private val _selectedLanguage = MutableStateFlow("")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _selectedTask = MutableStateFlow(UserPreferencesRepository.TASK_TRANSCRIBE)
    val selectedTask: StateFlow<String> = _selectedTask.asStateFlow()

    private val _audioCodec = MutableStateFlow(AudioCodec.OPUS)
    val audioCodec: StateFlow<AudioCodec> = _audioCodec.asStateFlow()

    private val _bitrateKbps = MutableStateFlow(AudioCodec.OPUS.defaultBitrateKbps)
    val bitrateKbps: StateFlow<Int> = _bitrateKbps.asStateFlow()

    private val _liveTranscriptionEnabled = MutableStateFlow(true)
    val liveTranscriptionEnabled: StateFlow<Boolean> = _liveTranscriptionEnabled.asStateFlow()

    private val _modelsAvailable = MutableStateFlow(modelManager.areModelsPresent())
    val modelsAvailable: StateFlow<Boolean> = _modelsAvailable.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _savedRecordingId = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val savedRecordingId: SharedFlow<String> = _savedRecordingId.asSharedFlow()

    @Volatile
    private var hasUserOverriddenSelection = false
    @Volatile
    private var hasUserOverriddenLiveToggle = false

    init {
        viewModelScope.launch {
            userPreferencesRepository.preferencesFlow.collect { prefs ->
                _audioCodec.value = prefs.audioCodec
                _bitrateKbps.value = prefs.audioBitrateKbps
                if (!hasUserOverriddenSelection) {
                    _selectedLanguage.value = prefs.defaultLanguage
                    _selectedTask.value = normalizeTask(prefs.defaultTask)
                    recorderController.setLiveLanguageAndTask(
                        prefs.defaultLanguage,
                        normalizeTask(prefs.defaultTask),
                    )
                }
                if (!hasUserOverriddenLiveToggle) {
                    _liveTranscriptionEnabled.value = prefs.liveTranscriptionEnabled
                    recorderController.setLiveTranscriptionEnabled(prefs.liveTranscriptionEnabled)
                }
            }
        }

        viewModelScope.launch {
            modelManager.downloadState.collect {
                _modelsAvailable.value = modelManager.areModelsPresent()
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
                    val requestedLanguage = _selectedLanguage.value
                    val task = _selectedTask.value

                    if (result.liveTranscriptionComplete) {
                        val requestedSpec = WhisperLanguages.parseLanguageSpec(requestedLanguage)
                        val counts = linkedMapOf<String, Int>()
                        result.liveSegments.forEach { seg ->
                            if (seg.languageCode.isNotBlank()) {
                                counts[seg.languageCode] = (counts[seg.languageCode] ?: 0) + 1
                            }
                        }
                        val resolvedLanguage = when (requestedSpec) {
                            is WhisperLanguages.LanguageSpec.CodeSwitch -> requestedLanguage
                            is WhisperLanguages.LanguageSpec.Fixed -> requestedSpec.code
                            WhisperLanguages.LanguageSpec.Auto ->
                                TranscriptionWorker.resolveAutoLanguageCode(counts)
                        }

                        val prefs = runCatching {
                            userPreferencesRepository.preferencesFlow.first()
                        }.getOrNull()
                        val capabilities = modelManager.deviceCapabilities
                        val cleanupModel = prefs?.resolvedCleanupModel(capabilities)
                        val shouldRunCleanup = result.liveSegments.isNotEmpty() &&
                            prefs?.resolvedCleanupEnabled(capabilities) == true &&
                            cleanupModel != null &&
                            modelManager.isCleanupModelPresent(cleanupModel)

                        val entity = RecordingEntity(
                            id = recordingId,
                            title = title,
                            filePath = result.filePath,
                            createdAtEpochMs = nowMs,
                            durationMs = result.durationMs,
                            fileSizeBytes = result.fileSizeBytes,
                            languageCode = resolvedLanguage,
                            task = task,
                            status = if (shouldRunCleanup) {
                                TranscriptionStatus.TRANSCRIBING
                            } else {
                                TranscriptionStatus.COMPLETED
                            },
                            fullTranscript = buildFullTranscript(result.liveSegments),
                            segmentsJson = encodeSegments(result.liveSegments),
                            waveformPeaksJson = encodeWaveformPeaks(result.waveformPeaks),
                        )
                        recordingRepository.upsert(entity)
                        if (shouldRunCleanup) {
                            TranscriptionWorker.enqueueCleanupOnly(
                                context = appContext,
                                recordingId = entity.id,
                            )
                        }
                        _savedRecordingId.emit(entity.id)
                    } else {
                        val entity = RecordingEntity(
                            id = recordingId,
                            title = title,
                            filePath = result.filePath,
                            createdAtEpochMs = nowMs,
                            durationMs = result.durationMs,
                            fileSizeBytes = result.fileSizeBytes,
                            languageCode = requestedLanguage,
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
                    }
                } finally {
                    _isSaving.value = false
                }
            }
        }
    }

    fun refreshModelAvailability() {
        _modelsAvailable.value = modelManager.areModelsPresent()
    }

    fun startOrToggleRecording() {
        when (sessionState.value.phase) {
            RecorderPhase.IDLE -> {
                _modelsAvailable.value = modelManager.areModelsPresent()
                recorderController.startRecording(
                    codec = _audioCodec.value,
                    bitrateKbps = _bitrateKbps.value,
                    liveTranscriptionEnabled = _liveTranscriptionEnabled.value,
                    languageCode = _selectedLanguage.value,
                    task = _selectedTask.value,
                )
            }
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
        val normalizedCode = WhisperLanguages.normalizeCode(code)
        val normalizedTask = normalizeTask(task)
        _selectedLanguage.value = normalizedCode
        _selectedTask.value = normalizedTask
        recorderController.setLiveLanguageAndTask(normalizedCode, normalizedTask)
    }

    fun toggleLiveTranscription() {
        hasUserOverriddenLiveToggle = true
        val next = !_liveTranscriptionEnabled.value
        _liveTranscriptionEnabled.value = next
        recorderController.setLiveTranscriptionEnabled(next)
        viewModelScope.launch {
            userPreferencesRepository.setLiveTranscriptionEnabled(next)
        }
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
            modelManager: ModelManager,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RecorderViewModel(
                    appContext = appContext.applicationContext,
                    recorderController = recorderController,
                    recordingRepository = recordingRepository,
                    userPreferencesRepository = userPreferencesRepository,
                    modelManager = modelManager,
                )
            }
        }
    }
}
