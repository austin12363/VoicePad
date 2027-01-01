package com.voicepad.app.speech

import android.content.Context
import com.voicepad.app.data.db.VoicePadDatabase
import com.voicepad.app.data.repository.RecordingRepository
import com.voicepad.app.model.DeviceTierDetector
import com.voicepad.app.model.ModelManager

object SpeechRuntimeDependencies {
    @Volatile var recordingRepository: RecordingRepository? = null
    @Volatile var whisperEngine: WhisperEngine? = null
    @Volatile var neuralVadEngine: NeuralVadEngine? = null
    @Volatile var modelManager: ModelManager? = null
    @Volatile var speakerDiarizerEngine: SpeakerDiarizerEngine? = null
    @Volatile var aiTitleEngine: AiTitleEngine? = null

    // Fallback factory hook in case WorkManager spins up in a fresh process:
    @Volatile var initializer: ((Context) -> Unit)? = null

    fun ensureInitialized(context: Context) {
        if (
            recordingRepository != null &&
            whisperEngine != null &&
            neuralVadEngine != null &&
            modelManager != null &&
            speakerDiarizerEngine != null &&
            aiTitleEngine != null
        ) {
            return
        }
        val appContext = context.applicationContext
        synchronized(this) {
            if (
                recordingRepository != null &&
                whisperEngine != null &&
                neuralVadEngine != null &&
                modelManager != null &&
                speakerDiarizerEngine != null &&
                aiTitleEngine != null
            ) {
                return
            }
            initializer?.invoke(appContext)
            val capabilities = modelManager?.deviceCapabilities ?: DeviceTierDetector.detect(appContext)
            if (recordingRepository == null) {
                val db = VoicePadDatabase.getInstance(appContext)
                recordingRepository = RecordingRepository(
                    dao = db.recordingDao(),
                    groupDao = db.recordingGroupDao(),
                )
            }
            if (modelManager == null) {
                modelManager = ModelManager(appContext, capabilities)
            }
            if (whisperEngine == null) {
                whisperEngine = WhisperEngine(appContext, capabilities)
            }
            if (neuralVadEngine == null) {
                neuralVadEngine = NeuralVadEngine(appContext)
            }
            if (speakerDiarizerEngine == null) {
                speakerDiarizerEngine = SpeakerDiarizerEngine(appContext, capabilities)
            }
            if (aiTitleEngine == null) {
                aiTitleEngine = AiTitleEngine(appContext, capabilities)
            }
        }
    }
}
