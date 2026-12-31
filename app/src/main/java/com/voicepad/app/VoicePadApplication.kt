package com.voicepad.app

import android.app.Application
import android.content.ComponentCallbacks2
import com.voicepad.app.di.AppContainer
import com.voicepad.app.speech.SpeechRuntimeDependencies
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
                SpeechRuntimeDependencies.transcriptCleanerEngine =
                    app.appContainer.transcriptCleanerEngine
            }
        }
        SpeechRuntimeDependencies.recordingRepository = container.recordingRepository
        SpeechRuntimeDependencies.modelManager = container.modelManager
        SpeechRuntimeDependencies.whisperEngine = container.whisperEngine
        SpeechRuntimeDependencies.transcriptCleanerEngine = container.transcriptCleanerEngine

        applicationScope.launch {
            runCatching {
                val prefs = container.userPreferencesRepository.preferencesFlow.first()
                container.modelManager.setActiveVariant(
                    prefs.resolvedWhisperVariant(container.deviceCapabilities),
                )
                container.modelManager.setActiveCleanupModel(
                    prefs.resolvedCleanupModel(container.deviceCapabilities),
                )
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!::appContainer.isInitialized) return
        @Suppress("DEPRECATION")
        val releaseCleaner = level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
        @Suppress("DEPRECATION")
        val releaseWhisper = level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL

        if (releaseCleaner || releaseWhisper) {
            applicationScope.launch {
                if (releaseCleaner) {
                    runCatching { appContainer.transcriptCleanerEngine.release() }
                }
                if (releaseWhisper) {
                    runCatching { appContainer.whisperEngine.release() }
                }
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        if (!::appContainer.isInitialized) return
        applicationScope.launch {
            runCatching { appContainer.transcriptCleanerEngine.release() }
            runCatching { appContainer.whisperEngine.release() }
        }
    }
}
