package com.voicepad.app.speech

import android.content.Context
import com.voicepad.app.data.db.VoicePadDatabase
import com.voicepad.app.data.repository.RecordingRepository
import com.voicepad.app.model.DeviceTierDetector
import com.voicepad.app.model.ModelManager

object SpeechRuntimeDependencies {
    @Volatile var recordingRepository: RecordingRepository? = null
    @Volatile var whisperEngine: WhisperEngine? = null
    @Volatile var modelManager: ModelManager? = null
    @Volatile var transcriptCleanerEngine: TranscriptCleanerEngine? = null

    // Fallback factory hook in case WorkManager spins up in a fresh process:
    @Volatile var initializer: ((Context) -> Unit)? = null

    fun ensureInitialized(context: Context) {
        if (
            recordingRepository != null &&
            whisperEngine != null &&
            modelManager != null &&
            transcriptCleanerEngine != null
        ) {
            return
        }
        val appContext = context.applicationContext
        synchronized(this) {
            if (
                recordingRepository != null &&
                whisperEngine != null &&
                modelManager != null &&
                transcriptCleanerEngine != null
            ) {
                return
            }
            initializer?.invoke(appContext)
            val capabilities = modelManager?.deviceCapabilities ?: DeviceTierDetector.detect(appContext)
            if (recordingRepository == null) {
                recordingRepository = RecordingRepository(
                    VoicePadDatabase.getInstance(appContext).recordingDao(),
                )
            }
            if (modelManager == null) {
                modelManager = ModelManager(appContext, capabilities)
            }
            if (whisperEngine == null) {
                whisperEngine = WhisperEngine(appContext, capabilities)
            }
            if (transcriptCleanerEngine == null) {
                transcriptCleanerEngine = TranscriptCleanerEngine(
                    context = appContext,
                    deviceCapabilities = capabilities,
                    whisperEngine = whisperEngine,
                )
            }
        }
    }
}
