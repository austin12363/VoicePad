package com.voicepad.app

import android.app.Application
import android.content.ComponentCallbacks2
import com.voicepad.app.di.AppContainer
import com.voicepad.app.speech.SpeechRuntimeDependencies
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
            }
        }
        SpeechRuntimeDependencies.recordingRepository = container.recordingRepository
        SpeechRuntimeDependencies.modelManager = container.modelManager
        SpeechRuntimeDependencies.whisperEngine = container.whisperEngine
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        val shouldReleaseModel = level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        if (shouldReleaseModel && ::appContainer.isInitialized) {
            applicationScope.launch {
                runCatching { appContainer.whisperEngine.release() }
            }
        }
    }
}
