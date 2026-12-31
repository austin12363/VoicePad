package com.voicepad.app.di

import android.content.Context
import com.voicepad.app.audio.PlaybackController
import com.voicepad.app.audio.RecorderController
import com.voicepad.app.audio.RecordingSaveCoordinator
import com.voicepad.app.data.db.VoicePadDatabase
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.data.repository.RecordingRepository
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.DeviceTierDetector
import com.voicepad.app.model.ModelManager
import com.voicepad.app.speech.WhisperEngine

/**
 * Manual application-scoped dependency container holding shared VoicePad singletons.
 */
class AppContainer(context: Context) {
    private val appContext: Context = context.applicationContext

    val deviceCapabilities: DeviceCapabilities = DeviceTierDetector.detect(appContext)
    val database: VoicePadDatabase = VoicePadDatabase.getInstance(appContext)
    val recordingRepository: RecordingRepository = RecordingRepository(database.recordingDao())
    val userPreferencesRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val modelManager: ModelManager = ModelManager(appContext, deviceCapabilities)
    val whisperEngine: WhisperEngine = WhisperEngine(appContext, deviceCapabilities)
    val recorderController: RecorderController = RecorderController.getInstance(appContext)
    val recordingSaveCoordinator: RecordingSaveCoordinator = RecordingSaveCoordinator(
        appContext = appContext,
        recorderController = recorderController,
        recordingRepository = recordingRepository,
    )
    val playbackController: PlaybackController = PlaybackController(appContext)
}
