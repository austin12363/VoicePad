package com.voicepad.app.audio

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Shared command/state bridge between Compose UI and [AudioRecorderService].
 */
class RecorderController(context: Context) {

    private val appContext: Context = context.applicationContext

    private val _state = MutableStateFlow(RecordingSessionState())
    val state: StateFlow<RecordingSessionState> = _state.asStateFlow()

    private val _liveLanguageCode = MutableStateFlow("")
    val liveLanguageCode: StateFlow<String> = _liveLanguageCode.asStateFlow()

    private val _liveTask = MutableStateFlow("transcribe")
    val liveTask: StateFlow<String> = _liveTask.asStateFlow()

    private val _liveTranscriptionEnabled = MutableStateFlow(true)
    val liveTranscriptionEnabled: StateFlow<Boolean> = _liveTranscriptionEnabled.asStateFlow()

    private val _completedRecordings = MutableSharedFlow<RecordingCompletedResult>(
        extraBufferCapacity = 1,
    )
    val completedRecordings: SharedFlow<RecordingCompletedResult> = _completedRecordings.asSharedFlow()

    fun setLiveLanguageAndTask(languageCode: String, task: String) {
        val normalizedLang = languageCode.trim()
        val normalizedTask = if (task.trim().equals("translate", ignoreCase = true)) {
            "translate"
        } else {
            "transcribe"
        }
        _liveLanguageCode.value = normalizedLang
        _liveTask.value = normalizedTask
        _state.update {
            it.copy(
                activeLanguageCode = normalizedLang,
                activeTask = normalizedTask,
            )
        }
    }

    fun setLiveTranscriptionEnabled(enabled: Boolean) {
        _liveTranscriptionEnabled.value = enabled
        _state.update {
            it.copy(
                liveTranscriptionEnabled = enabled,
                liveDraftText = if (enabled) it.liveDraftText else "",
                liveDraftLanguage = if (enabled) it.liveDraftLanguage else "",
            )
        }
    }

    fun startRecording(
        codec: AudioCodec = AudioCodec.OPUS,
        bitrateKbps: Int = codec.defaultBitrateKbps,
        liveTranscriptionEnabled: Boolean = true,
        languageCode: String = "",
        task: String = "transcribe",
    ) {
        val clampedBitrate = codec.clampBitrateKbps(bitrateKbps)
        val normalizedLang = languageCode.trim()
        val normalizedTask = if (task.trim().equals("translate", ignoreCase = true)) {
            "translate"
        } else {
            "transcribe"
        }

        _liveLanguageCode.value = normalizedLang
        _liveTask.value = normalizedTask
        _liveTranscriptionEnabled.value = liveTranscriptionEnabled

        val intent = Intent(appContext, AudioRecorderService::class.java).apply {
            action = AudioRecorderService.ACTION_START
            putExtra(AudioRecorderService.EXTRA_CODEC, codec.name)
            putExtra(AudioRecorderService.EXTRA_BITRATE_KBPS, clampedBitrate)
            putExtra(AudioRecorderService.EXTRA_LIVE_TRANSCRIPTION, liveTranscriptionEnabled)
            putExtra(AudioRecorderService.EXTRA_LANGUAGE_CODE, normalizedLang)
            putExtra(AudioRecorderService.EXTRA_TASK, normalizedTask)
        }
        runCatching {
            ContextCompat.startForegroundService(appContext, intent)
        }.onFailure { error ->
            updateState {
                it.copy(
                    phase = RecorderPhase.IDLE,
                    activeFilePath = null,
                    errorMessage = error.localizedMessage ?: "Unable to start recording service",
                )
            }
        }
    }

    fun pauseRecording() {
        dispatchServiceAction(AudioRecorderService.ACTION_PAUSE)
    }

    fun resumeRecording() {
        dispatchServiceAction(AudioRecorderService.ACTION_RESUME)
    }

    fun stopAndSave() {
        dispatchServiceAction(AudioRecorderService.ACTION_STOP_AND_SAVE)
    }

    fun discardRecording() {
        dispatchServiceAction(AudioRecorderService.ACTION_DISCARD)
    }

    fun clearError() {
        updateState { it.copy(errorMessage = null) }
    }

    internal fun updateState(transform: (RecordingSessionState) -> RecordingSessionState) {
        _state.update(transform)
    }

    internal fun resetState() {
        _state.value = RecordingSessionState(
            liveTranscriptionEnabled = _liveTranscriptionEnabled.value,
            activeLanguageCode = _liveLanguageCode.value,
            activeTask = _liveTask.value,
        )
    }

    internal fun emitCompleted(result: RecordingCompletedResult) {
        _completedRecordings.tryEmit(result)
    }

    private fun dispatchServiceAction(action: String) {
        val intent = Intent(appContext, AudioRecorderService::class.java).apply {
            this.action = action
        }
        runCatching {
            appContext.startService(intent)
        }
    }

    companion object {
        @Volatile
        private var instance: RecorderController? = null

        fun getInstance(context: Context): RecorderController {
            return instance ?: synchronized(this) {
                instance ?: RecorderController(context.applicationContext).also { instance = it }
            }
        }
    }
}
