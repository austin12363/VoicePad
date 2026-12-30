package com.voicepad.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.ModelDownloadState
import com.voicepad.app.model.ModelManager
import com.voicepad.app.speech.WhisperEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SelfCheckState {
    data object Idle : SelfCheckState
    data object Running : SelfCheckState
    data object Passed : SelfCheckState
    data class Failed(val message: String) : SelfCheckState
}

data class OnboardingUiState(
    val currentStep: Int = 0,
    val movingForward: Boolean = true,
    val isMicGranted: Boolean = false,
    val isNotificationGranted: Boolean = false,
    val micPermanentlyDenied: Boolean = false,
    val defaultLanguage: String = "",
    val defaultTask: String = UserPreferencesRepository.TASK_TRANSCRIBE,
    val downloadState: ModelDownloadState = ModelDownloadState.Idle,
    val selfCheckState: SelfCheckState = SelfCheckState.Idle,
    val modelsAlreadyPresent: Boolean = false,
) {
    val isModelReady: Boolean
        get() = downloadState is ModelDownloadState.Ready ||
            (modelsAlreadyPresent &&
                downloadState !is ModelDownloadState.Downloading &&
                downloadState !is ModelDownloadState.Verifying &&
                downloadState !is ModelDownloadState.Error)
}

class OnboardingViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val modelManager: ModelManager,
    private val whisperEngine: WhisperEngine,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(
            downloadState = modelManager.downloadState.value,
            modelsAlreadyPresent = modelManager.areModelsPresent(),
        ),
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private var downloadAutoStarted = false
    private var selfCheckAutoStarted = false
    private var hasSeededPreferences = false
    private var hasCheckedInitialJump = false
    private var userChangedLanguageOrTask = false

    init {
        viewModelScope.launch {
            modelManager.downloadState.collect { state ->
                val present = modelManager.areModelsPresent()
                _uiState.update { current ->
                    current.copy(
                        downloadState = state,
                        modelsAlreadyPresent = present,
                    )
                }
            }
        }

        viewModelScope.launch {
            val prefs = userPreferencesRepository.preferencesFlow.first()
            if (!hasSeededPreferences && !userChangedLanguageOrTask) {
                hasSeededPreferences = true
                _uiState.update { current ->
                    current.copy(
                        defaultLanguage = prefs.defaultLanguage,
                        defaultTask = prefs.defaultTask,
                    )
                }
            }
        }
    }

    /**
     * If setup was already completed previously (e.g., returning user whose model
     * files were deleted or cleared) and mic permission is still granted, jump
     * straight to the Model Download step.
     */
    fun jumpToModelsIfNeeded(micGranted: Boolean) {
        if (hasCheckedInitialJump) return
        hasCheckedInitialJump = true

        viewModelScope.launch {
            val prefs = userPreferencesRepository.preferencesFlow.first()
            val present = modelManager.areModelsPresent()
            if (prefs.isSetupComplete && !present && micGranted) {
                _uiState.update { current ->
                    current.copy(
                        currentStep = STEP_MODEL_DOWNLOAD,
                        movingForward = true,
                        isMicGranted = true,
                        micPermanentlyDenied = false,
                        modelsAlreadyPresent = false,
                    )
                }
                onEnterStep(STEP_MODEL_DOWNLOAD)
            }
        }
    }

    fun goNext() {
        val current = _uiState.value.currentStep
        if (current >= LAST_STEP) return
        val nextStep = current + 1
        _uiState.update {
            it.copy(
                currentStep = nextStep,
                movingForward = true,
            )
        }
        onEnterStep(nextStep)
    }

    fun goBack() {
        val current = _uiState.value.currentStep
        if (current <= FIRST_STEP) return
        _uiState.update {
            it.copy(
                currentStep = current - 1,
                movingForward = false,
            )
        }
    }

    fun updateMicPermission(granted: Boolean, permanentlyDenied: Boolean) {
        _uiState.update {
            it.copy(
                isMicGranted = granted,
                micPermanentlyDenied = if (granted) false else permanentlyDenied,
            )
        }
    }

    fun updateNotificationPermission(granted: Boolean) {
        _uiState.update {
            it.copy(isNotificationGranted = granted)
        }
    }

    fun selectLanguageAndTask(languageCode: String, task: String) {
        userChangedLanguageOrTask = true
        val normalizedLanguage = languageCode.trim()
        val normalizedTask = if (task == UserPreferencesRepository.TASK_TRANSLATE) {
            UserPreferencesRepository.TASK_TRANSLATE
        } else {
            UserPreferencesRepository.TASK_TRANSCRIBE
        }
        _uiState.update {
            it.copy(
                defaultLanguage = normalizedLanguage,
                defaultTask = normalizedTask,
            )
        }
        viewModelScope.launch {
            userPreferencesRepository.setDefaultLanguage(normalizedLanguage)
            userPreferencesRepository.setDefaultTask(normalizedTask)
        }
    }

    fun startOrRetryDownload(forceRedownload: Boolean = false) {
        downloadAutoStarted = true
        modelManager.enqueueDownload(forceRedownload = forceRedownload)
    }

    fun cancelDownload() {
        modelManager.cancelDownload()
    }

    fun runSelfCheck() {
        if (_uiState.value.selfCheckState is SelfCheckState.Running) return
        selfCheckAutoStarted = true
        _uiState.update { it.copy(selfCheckState = SelfCheckState.Running) }

        viewModelScope.launch {
            val result = whisperEngine.selfCheck()
            _uiState.update { current ->
                current.copy(
                    selfCheckState = result.fold(
                        onSuccess = { SelfCheckState.Passed },
                        onFailure = { error ->
                            SelfCheckState.Failed(
                                error.message?.takeIf { it.isNotBlank() }
                                    ?: "Unable to initialize the offline speech engine.",
                            )
                        },
                    ),
                )
            }
        }
    }

    fun completeOnboarding(onComplete: () -> Unit) {
        viewModelScope.launch {
            userPreferencesRepository.setSetupComplete(true)
            onComplete()
        }
    }

    private fun onEnterStep(step: Int) {
        when (step) {
            STEP_MODEL_DOWNLOAD -> {
                val present = modelManager.areModelsPresent()
                val currentDownload = modelManager.downloadState.value
                _uiState.update { it.copy(modelsAlreadyPresent = present) }

                val alreadyInFlightOrFailed = currentDownload is ModelDownloadState.Downloading ||
                    currentDownload is ModelDownloadState.Verifying ||
                    currentDownload is ModelDownloadState.Error
                if (!present && !alreadyInFlightOrFailed && !downloadAutoStarted) {
                    downloadAutoStarted = true
                    modelManager.enqueueDownload(forceRedownload = false)
                }
            }

            STEP_SELF_CHECK -> {
                if (!selfCheckAutoStarted && _uiState.value.selfCheckState is SelfCheckState.Idle) {
                    runSelfCheck()
                }
            }
        }
    }

    companion object {
        const val FIRST_STEP = 0
        const val STEP_WELCOME = 0
        const val STEP_PERMISSIONS = 1
        const val STEP_LANGUAGE = 2
        const val STEP_MODEL_DOWNLOAD = 3
        const val STEP_SELF_CHECK = 4
        const val LAST_STEP = 4
        const val TOTAL_STEPS = 5

        fun factory(
            userPreferencesRepository: UserPreferencesRepository,
            modelManager: ModelManager,
            whisperEngine: WhisperEngine,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(OnboardingViewModel::class.java)) {
                    "Unknown ViewModel class: ${modelClass.name}"
                }
                return OnboardingViewModel(
                    userPreferencesRepository = userPreferencesRepository,
                    modelManager = modelManager,
                    whisperEngine = whisperEngine,
                ) as T
            }
        }
    }
}
