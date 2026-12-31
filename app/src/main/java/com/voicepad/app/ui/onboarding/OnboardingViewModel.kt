package com.voicepad.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voicepad.app.audio.MicrophoneCapabilities
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.ModelDownloadState
import com.voicepad.app.model.ModelHeadroomStatus
import com.voicepad.app.model.ModelManager
import com.voicepad.app.model.WhisperModelVariant
import com.voicepad.app.speech.AiTitleEngine
import com.voicepad.app.speech.AiTitleModelState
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
    val microphoneCapabilities: MicrophoneCapabilities = MicrophoneCapabilities(),
    val stereoEnabled: Boolean = false,
    val defaultLanguage: String = "",
    val defaultTask: String = UserPreferencesRepository.TASK_TRANSCRIBE,
    val selectedModelVariant: WhisperModelVariant = WhisperModelVariant.SMALL,
    val deviceCapabilities: DeviceCapabilities? = null,
    val downloadState: ModelDownloadState = ModelDownloadState.Idle,
    val useAiTitleGenerator: Boolean = false,
    val aiTitleModelState: AiTitleModelState = AiTitleModelState.NotDownloaded,
    val selfCheckState: SelfCheckState = SelfCheckState.Idle,
    val modelsAlreadyPresent: Boolean = false,
) {
    val isModelReady: Boolean
        get() = downloadState is ModelDownloadState.Ready ||
            (modelsAlreadyPresent &&
                downloadState !is ModelDownloadState.Downloading &&
                downloadState !is ModelDownloadState.Verifying &&
                downloadState !is ModelDownloadState.Error)

    fun headroomFor(variant: WhisperModelVariant): ModelHeadroomStatus =
        deviceCapabilities?.headroomFor(variant) ?: ModelHeadroomStatus.SAFE

    fun warningMessageFor(variant: WhisperModelVariant): String? =
        deviceCapabilities?.warningMessageFor(variant)
}

class OnboardingViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val modelManager: ModelManager,
    private val whisperEngine: WhisperEngine,
    private val microphoneCapabilities: StateFlow<MicrophoneCapabilities>,
    private val onRefreshMicrophoneCapabilities: () -> Unit,
    private val aiTitleEngine: AiTitleEngine,
) : ViewModel() {

    private val capabilities: DeviceCapabilities = modelManager.deviceCapabilities

    private val _uiState = MutableStateFlow(
        OnboardingUiState(
            microphoneCapabilities = microphoneCapabilities.value,
            stereoEnabled = microphoneCapabilities.value.canDefaultToStereo,
            selectedModelVariant = modelManager.activeVariant,
            deviceCapabilities = capabilities,
            downloadState = modelManager.downloadState.value,
            aiTitleModelState = aiTitleEngine.modelState.value,
            modelsAlreadyPresent = modelManager.areModelsPresent(modelManager.activeVariant),
        ),
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private var selfCheckAutoStarted = false
    private var hasSeededPreferences = false
    private var hasCheckedInitialJump = false
    private var userChangedLanguageOrTask = false
    private var userChangedModelVariant = false
    private var userChangedStereo = false
    private var userChangedTitleMode = false
    private var stereoOverrideFromPrefs: Boolean? = null

    init {
        viewModelScope.launch {
            modelManager.downloadState.collect { state ->
                val active = _uiState.value.selectedModelVariant
                val present = modelManager.areModelsPresent(active)
                _uiState.update { current ->
                    current.copy(
                        downloadState = state,
                        modelsAlreadyPresent = present,
                    )
                }
            }
        }

        viewModelScope.launch {
            aiTitleEngine.modelState.collect { titleState ->
                _uiState.update { current ->
                    current.copy(aiTitleModelState = titleState)
                }
            }
        }

        viewModelScope.launch {
            microphoneCapabilities.collect { micCaps ->
                _uiState.update { current ->
                    val resolvedStereo = if (!micCaps.supportsStereoCapture) {
                        false
                    } else if (userChangedStereo) {
                        current.stereoEnabled
                    } else {
                        stereoOverrideFromPrefs ?: micCaps.canDefaultToStereo
                    }
                    current.copy(
                        microphoneCapabilities = micCaps,
                        stereoEnabled = resolvedStereo,
                    )
                }
            }
        }

        viewModelScope.launch {
            val prefs = userPreferencesRepository.preferencesFlow.first()
            if (!hasSeededPreferences) {
                hasSeededPreferences = true
                stereoOverrideFromPrefs = prefs.stereoRecordingOverride
                val resolvedModel = if (userChangedModelVariant) {
                    _uiState.value.selectedModelVariant
                } else {
                    prefs.resolvedWhisperVariant(capabilities)
                }
                modelManager.setActiveVariant(resolvedModel)
                val micCaps = microphoneCapabilities.value
                _uiState.update { current ->
                    current.copy(
                        defaultLanguage = if (userChangedLanguageOrTask) {
                            current.defaultLanguage
                        } else {
                            prefs.defaultLanguage
                        },
                        defaultTask = if (userChangedLanguageOrTask) {
                            current.defaultTask
                        } else {
                            prefs.defaultTask
                        },
                        stereoEnabled = if (userChangedStereo) {
                            current.stereoEnabled
                        } else {
                            prefs.resolvedStereoEnabled(micCaps)
                        },
                        useAiTitleGenerator = if (userChangedTitleMode) {
                            current.useAiTitleGenerator
                        } else {
                            prefs.useAiTitleGenerator
                        },
                        selectedModelVariant = resolvedModel,
                        modelsAlreadyPresent = modelManager.areModelsPresent(resolvedModel),
                        downloadState = modelManager.downloadState.value,
                    )
                }
            }
        }
    }

    /**
     * If setup was already completed previously (e.g., returning user whose model
     * files were deleted or cleared) and mic permission is still granted, jump
     * straight to the Speech Engine & Language step.
     */
    fun jumpToModelsIfNeeded(micGranted: Boolean) {
        if (hasCheckedInitialJump) return
        hasCheckedInitialJump = true

        viewModelScope.launch {
            val prefs = userPreferencesRepository.preferencesFlow.first()
            val resolvedVariant = prefs.resolvedWhisperVariant(capabilities)
            modelManager.setActiveVariant(resolvedVariant)
            val present = modelManager.areModelsPresent(resolvedVariant)
            if (prefs.isSetupComplete && !present && micGranted) {
                _uiState.update { current ->
                    current.copy(
                        currentStep = STEP_MODEL_LANGUAGE,
                        movingForward = true,
                        isMicGranted = true,
                        micPermanentlyDenied = false,
                        selectedModelVariant = resolvedVariant,
                        modelsAlreadyPresent = false,
                    )
                }
                onEnterStep(STEP_MODEL_LANGUAGE)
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
        val wasGranted = _uiState.value.isMicGranted
        _uiState.update {
            it.copy(
                isMicGranted = granted,
                micPermanentlyDenied = if (granted) false else permanentlyDenied,
            )
        }
        if (granted && !wasGranted) {
            onRefreshMicrophoneCapabilities()
        }
    }

    fun updateNotificationPermission(granted: Boolean) {
        _uiState.update {
            it.copy(isNotificationGranted = granted)
        }
    }

    fun refreshMicrophoneCapabilities() {
        onRefreshMicrophoneCapabilities()
    }

    fun setStereoEnabled(enabled: Boolean) {
        val allowed = enabled && _uiState.value.microphoneCapabilities.supportsStereoCapture
        userChangedStereo = true
        stereoOverrideFromPrefs = allowed
        _uiState.update { it.copy(stereoEnabled = allowed) }
        viewModelScope.launch {
            userPreferencesRepository.setStereoRecordingEnabled(allowed)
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

    fun selectModelVariant(variant: WhisperModelVariant) {
        if (variant == _uiState.value.selectedModelVariant) return

        userChangedModelVariant = true
        modelManager.cancelDownload()
        modelManager.setActiveVariant(variant)
        selfCheckAutoStarted = false

        _uiState.update {
            it.copy(
                selectedModelVariant = variant,
                modelsAlreadyPresent = modelManager.areModelsPresent(variant),
                downloadState = modelManager.downloadState.value,
                selfCheckState = SelfCheckState.Idle,
            )
        }
        viewModelScope.launch {
            userPreferencesRepository.setWhisperModelVariant(variant)
        }
    }

    fun startOrRetryDownload(forceRedownload: Boolean = false) {
        val selected = _uiState.value.selectedModelVariant
        modelManager.enqueueDownload(variant = selected, forceRedownload = forceRedownload)
    }

    fun cancelDownload() {
        modelManager.cancelDownload()
    }

    fun selectInstantTitles() {
        userChangedTitleMode = true
        _uiState.update { it.copy(useAiTitleGenerator = false) }
        viewModelScope.launch {
            userPreferencesRepository.setUseAiTitleGenerator(false)
        }
    }

    fun selectAiTitles() {
        userChangedTitleMode = true
        _uiState.update { it.copy(useAiTitleGenerator = true) }
        if (aiTitleEngine.isModelPresent()) {
            viewModelScope.launch {
                userPreferencesRepository.setUseAiTitleGenerator(true)
            }
        }
    }

    fun downloadAiTitleModel() {
        userChangedTitleMode = true
        _uiState.update { it.copy(useAiTitleGenerator = true) }
        viewModelScope.launch {
            val result = aiTitleEngine.downloadModel()
            if (result.isSuccess && aiTitleEngine.isModelPresent()) {
                userPreferencesRepository.setUseAiTitleGenerator(true)
            }
        }
    }

    fun cancelAiTitleDownload() {
        aiTitleEngine.cancelDownload()
    }

    fun runSelfCheck() {
        if (_uiState.value.selfCheckState is SelfCheckState.Running) return
        selfCheckAutoStarted = true
        val selected = _uiState.value.selectedModelVariant
        _uiState.update { it.copy(selfCheckState = SelfCheckState.Running) }

        viewModelScope.launch {
            val result = whisperEngine.selfCheck(variant = selected)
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
            userPreferencesRepository.setWhisperModelVariant(_uiState.value.selectedModelVariant)
            userPreferencesRepository.setUseAiTitleGenerator(
                _uiState.value.useAiTitleGenerator && aiTitleEngine.isModelPresent(),
            )
            if (userChangedStereo) {
                userPreferencesRepository.setStereoRecordingEnabled(_uiState.value.stereoEnabled)
            }
            userPreferencesRepository.setSetupComplete(true)
            onComplete()
        }
    }

    private fun onEnterStep(step: Int) {
        when (step) {
            STEP_PERMISSIONS -> {
                onRefreshMicrophoneCapabilities()
            }

            STEP_MODEL_LANGUAGE -> {
                val selected = _uiState.value.selectedModelVariant
                val present = modelManager.areModelsPresent(selected)
                _uiState.update {
                    it.copy(
                        modelsAlreadyPresent = present,
                        downloadState = modelManager.downloadState.value,
                    )
                }
            }

            STEP_READY -> {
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
        const val STEP_MODEL_LANGUAGE = 2
        const val STEP_READY = 3
        const val LAST_STEP = 3
        const val TOTAL_STEPS = 4

        fun factory(
            userPreferencesRepository: UserPreferencesRepository,
            modelManager: ModelManager,
            whisperEngine: WhisperEngine,
            microphoneCapabilities: StateFlow<MicrophoneCapabilities>,
            onRefreshMicrophoneCapabilities: () -> Unit,
            aiTitleEngine: AiTitleEngine,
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
                    microphoneCapabilities = microphoneCapabilities,
                    onRefreshMicrophoneCapabilities = onRefreshMicrophoneCapabilities,
                    aiTitleEngine = aiTitleEngine,
                ) as T
            }
        }
    }
}
