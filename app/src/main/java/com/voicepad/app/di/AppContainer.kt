package com.voicepad.app.di

import android.content.Context
import com.voicepad.app.audio.AudioEncoderCapabilities
import com.voicepad.app.audio.AudioEncoderCapabilitiesDetector
import com.voicepad.app.audio.AudioImportCoordinator
import com.voicepad.app.audio.MicrophoneCapabilities
import com.voicepad.app.audio.MicrophoneCapabilityDetector
import com.voicepad.app.audio.PlaybackController
import com.voicepad.app.audio.RecorderController
import com.voicepad.app.audio.RecordingSaveCoordinator
import com.voicepad.app.data.db.VoicePadDatabase
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.data.repository.RecordingRepository
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.DeviceTierDetector
import com.voicepad.app.model.ModelManager
import com.voicepad.app.speech.AiTitleEngine
import com.voicepad.app.speech.NeuralVadEngine
import com.voicepad.app.speech.SpeakerDiarizerEngine
import com.voicepad.app.speech.WhisperEngine
import com.voicepad.app.update.AppUpdateManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manual application-scoped dependency container holding shared VoicePad singletons.
 */
class AppContainer(context: Context) {
    private val appContext: Context = context.applicationContext

    val deviceCapabilities: DeviceCapabilities = DeviceTierDetector.detect(appContext)
    val audioEncoderCapabilities: AudioEncoderCapabilities = AudioEncoderCapabilitiesDetector.detect()
    private val _microphoneCapabilities = MutableStateFlow(MicrophoneCapabilityDetector.detect(appContext))
    val microphoneCapabilities: StateFlow<MicrophoneCapabilities> = _microphoneCapabilities.asStateFlow()

    val database: VoicePadDatabase = VoicePadDatabase.getInstance(appContext)
    val recordingRepository: RecordingRepository = RecordingRepository(
        dao = database.recordingDao(),
        groupDao = database.recordingGroupDao(),
    )
    val userPreferencesRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val modelManager: ModelManager = ModelManager(appContext, deviceCapabilities)
    val whisperEngine: WhisperEngine = WhisperEngine(appContext, deviceCapabilities)
    val neuralVadEngine: NeuralVadEngine = NeuralVadEngine(appContext)
    val speakerDiarizerEngine: SpeakerDiarizerEngine = SpeakerDiarizerEngine(appContext, deviceCapabilities)
    val aiTitleEngine: AiTitleEngine = AiTitleEngine(appContext, deviceCapabilities)
    val recorderController: RecorderController = RecorderController.getInstance(appContext)
    val recordingSaveCoordinator: RecordingSaveCoordinator = RecordingSaveCoordinator(
        appContext = appContext,
        recorderController = recorderController,
        recordingRepository = recordingRepository,
    )
    val audioImportCoordinator: AudioImportCoordinator = AudioImportCoordinator(
        appContext = appContext,
        recordingRepository = recordingRepository,
    )
    val playbackController: PlaybackController = PlaybackController(appContext)
    val appUpdateManager: AppUpdateManager = AppUpdateManager(appContext)

    fun refreshMicrophoneCapabilities() {
        _microphoneCapabilities.value = MicrophoneCapabilityDetector.detect(appContext)
    }
}
