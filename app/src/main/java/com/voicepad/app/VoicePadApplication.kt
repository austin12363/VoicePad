package com.voicepad.app

import android.app.Application
import android.content.ComponentCallbacks2
import com.voicepad.app.di.AppContainer
import com.voicepad.app.model.ModelConfig
import com.voicepad.app.speech.SpeechRuntimeDependencies
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class VoicePadApplication : Application() {

    lateinit var appContainer: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        val container = AppContainer(this)
        appContainer = container

        SpeechRuntimeDependencies.initializer = { context ->
            val app = context.applicationContext as? VoicePadApplication
            if (app != null && app::appContainer.isInitialized) {
                SpeechRuntimeDependencies.recordingRepository = app.appContainer.recordingRepository
                SpeechRuntimeDependencies.modelManager = app.appContainer.modelManager
                SpeechRuntimeDependencies.whisperEngine = app.appContainer.whisperEngine
                SpeechRuntimeDependencies.neuralVadEngine = app.appContainer.neuralVadEngine
                SpeechRuntimeDependencies.speakerDiarizerEngine = app.appContainer.speakerDiarizerEngine
                SpeechRuntimeDependencies.aiTitleEngine = app.appContainer.aiTitleEngine
            }
        }
        SpeechRuntimeDependencies.recordingRepository = container.recordingRepository
        SpeechRuntimeDependencies.modelManager = container.modelManager
        SpeechRuntimeDependencies.whisperEngine = container.whisperEngine
        SpeechRuntimeDependencies.neuralVadEngine = container.neuralVadEngine
        SpeechRuntimeDependencies.speakerDiarizerEngine = container.speakerDiarizerEngine
        SpeechRuntimeDependencies.aiTitleEngine = container.aiTitleEngine

        applicationScope.launch(Dispatchers.IO) {
            runCatching {
                val legacyDir = File(filesDir, ModelConfig.LEGACY_CLEANUP_MODEL_DIR_NAME)
                if (legacyDir.exists()) {
                    legacyDir.deleteRecursively()
                }
            }
        }

        applicationScope.launch {
            runCatching {
                val prefs = container.userPreferencesRepository.preferencesFlow.first()
                container.modelManager.setActiveVariant(
                    prefs.resolvedWhisperVariant(container.deviceCapabilities),
                )
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!::appContainer.isInitialized) return
        @Suppress("DEPRECATION")
        val releaseModels = level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND

        if (releaseModels) {
            applicationScope.launch {
                runCatching { appContainer.whisperEngine.release() }
                runCatching { appContainer.neuralVadEngine.release() }
                runCatching { appContainer.speakerDiarizerEngine.release() }
                runCatching { appContainer.aiTitleEngine.release() }
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        if (!::appContainer.isInitialized) return
        applicationScope.launch {
            runCatching { appContainer.whisperEngine.release() }
            runCatching { appContainer.neuralVadEngine.release() }
            runCatching { appContainer.speakerDiarizerEngine.release() }
            runCatching { appContainer.aiTitleEngine.release() }
        }
    }
}
