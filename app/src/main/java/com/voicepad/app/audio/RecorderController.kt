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

    private val _completedRecordings = MutableSharedFlow<RecordingCompletedResult>(
        extraBufferCapacity = 1,
    )
    val completedRecordings: SharedFlow<RecordingCompletedResult> = _completedRecordings.asSharedFlow()

    fun startRecording() {
        val intent = Intent(appContext, AudioRecorderService::class.java).apply {
            action = AudioRecorderService.ACTION_START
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
        _state.value = RecordingSessionState()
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
