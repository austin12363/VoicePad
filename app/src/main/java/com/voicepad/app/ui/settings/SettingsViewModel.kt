package com.voicepad.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.data.prefs.ThemeMode
import com.voicepad.app.data.prefs.UserPreferences
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.CleanupLlmModel
import com.voicepad.app.model.CleanupModelDownloadState
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.IntegrityReport
import com.voicepad.app.model.ModelDownloadState
import com.voicepad.app.model.ModelManager
import com.voicepad.app.model.WhisperModelVariant
import com.voicepad.app.speech.TranscriptCleanerEngine
import com.voicepad.app.speech.WhisperEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val deviceCapabilities: DeviceCapabilities? = null,
    val activeWhisperVariant: WhisperModelVariant = WhisperModelVariant.SMALL,
    val downloadedVariants: Set<WhisperModelVariant> = emptySet(),
    val storageBytes: Long = 0L,
    val modelsPresent: Boolean = false,
    val downloadState: ModelDownloadState = ModelDownloadState.Idle,
    val isVerifyingIntegrity: Boolean = false,
    val integrityReport: IntegrityReport? = null,
    val unusedStorageBytes: Long = 0L,
    val cleanupLlmEnabled: Boolean = false,
    val activeCleanupModel: CleanupLlmModel? = null,
    val downloadedCleanupModels: Set<CleanupLlmModel> = emptySet(),
    val cleanupDownloadState: CleanupModelDownloadState = CleanupModelDownloadState.Idle,
    val cleanupStorageBytes: Long = 0L,
    val unusedCleanupStorageBytes: Long = 0L,
    val isVerifyingCleanupIntegrity: Boolean = false,
    val cleanupIntegrityReport: IntegrityReport? = null,
)

private data class StorageSnapshot(
    val activeStorageBytes: Long,
    val activeModelsPresent: Boolean,
    val downloadedVariants: Set<WhisperModelVariant>,
    val unusedStorageBytes: Long,
    val downloadedCleanupModels: Set<CleanupLlmModel>,
    val activeCleanupStorageBytes: Long,
    val unusedCleanupStorageBytes: Long,
)

private data class VerificationState(
    val isVerifyingAsr: Boolean = false,
    val asrReport: IntegrityReport? = null,
    val isVerifyingCleanup: Boolean = false,
    val cleanupReport: IntegrityReport? = null,
)

class SettingsViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val modelManager: ModelManager,
    private val whisperEngine: WhisperEngine,
    private val transcriptCleanerEngine: TranscriptCleanerEngine,
) : ViewModel() {

    private val capabilities: DeviceCapabilities = modelManager.deviceCapabilities

    private val storageSnapshot = MutableStateFlow(
        computeStorageSnapshot(
            activeVariant = modelManager.activeVariant,
            activeCleanupModel = modelManager.activeCleanupModel,
        ),
    )
    private val verificationState = MutableStateFlow(VerificationState())

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.preferencesFlow,
        modelManager.downloadState,
        modelManager.cleanupDownloadState,
        storageSnapshot,
        verificationState,
    ) { prefs, downloadState, cleanupDownloadState, snapshot, verification ->
        val resolvedVariant = prefs.resolvedWhisperVariant(capabilities)
        val resolvedCleanupEnabled = prefs.resolvedCleanupEnabled(capabilities)
        val resolvedCleanupModel = prefs.resolvedCleanupModel(capabilities)
        SettingsUiState(
            preferences = prefs,
            deviceCapabilities = capabilities,
            activeWhisperVariant = resolvedVariant,
            downloadedVariants = snapshot.downloadedVariants,
            storageBytes = snapshot.activeStorageBytes,
            modelsPresent = snapshot.activeModelsPresent,
            downloadState = downloadState,
            isVerifyingIntegrity = verification.isVerifyingAsr,
            integrityReport = verification.asrReport,
            unusedStorageBytes = snapshot.unusedStorageBytes,
            cleanupLlmEnabled = resolvedCleanupEnabled,
            activeCleanupModel = resolvedCleanupModel,
            downloadedCleanupModels = snapshot.downloadedCleanupModels,
            cleanupDownloadState = cleanupDownloadState,
            cleanupStorageBytes = snapshot.activeCleanupStorageBytes,
            unusedCleanupStorageBytes = snapshot.unusedCleanupStorageBytes,
            isVerifyingCleanupIntegrity = verification.isVerifyingCleanup,
            cleanupIntegrityReport = verification.cleanupReport,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(
            deviceCapabilities = capabilities,
            activeWhisperVariant = modelManager.activeVariant,
            downloadedVariants = storageSnapshot.value.downloadedVariants,
            storageBytes = storageSnapshot.value.activeStorageBytes,
            modelsPresent = storageSnapshot.value.activeModelsPresent,
            downloadState = modelManager.downloadState.value,
            unusedStorageBytes = storageSnapshot.value.unusedStorageBytes,
            cleanupLlmEnabled = capabilities.defaultCleanupLlmEnabled,
            activeCleanupModel = capabilities.defaultCleanupModel,
            downloadedCleanupModels = storageSnapshot.value.downloadedCleanupModels,
            cleanupDownloadState = modelManager.cleanupDownloadState.value,
            cleanupStorageBytes = storageSnapshot.value.activeCleanupStorageBytes,
            unusedCleanupStorageBytes = storageSnapshot.value.unusedCleanupStorageBytes,
        ),
    )

    init {
        viewModelScope.launch {
            modelManager.downloadState.collect {
                refreshStorage()
            }
        }
        viewModelScope.launch {
            modelManager.cleanupDownloadState.collect {
                refreshStorage()
            }
        }
        viewModelScope.launch {
            modelManager.activeVariantFlow.collect { variant ->
                refreshStorage(variant = variant)
            }
        }
        viewModelScope.launch {
            modelManager.activeCleanupModelFlow.collect { model ->
                refreshStorage(cleanupModel = model)
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            userPreferencesRepository.setThemeMode(mode)
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setUseDynamicColor(enabled)
        }
    }

    fun setUseAmoledDark(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setUseAmoledDark(enabled)
        }
    }

    fun setAudioCodec(codec: AudioCodec) {
        viewModelScope.launch {
            userPreferencesRepository.setAudioCodec(codec, codec.defaultBitrateKbps)
        }
    }

    fun setAudioBitrateKbps(bitrateKbps: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setAudioBitrateKbps(bitrateKbps)
        }
    }

    fun setLiveTranscriptionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setLiveTranscriptionEnabled(enabled)
        }
    }

    fun setDefaultLanguageAndTask(languageCode: String, task: String) {
        viewModelScope.launch {
            userPreferencesRepository.setDefaultLanguage(languageCode)
            userPreferencesRepository.setDefaultTask(task)
        }
    }

    fun selectModelVariant(
        variant: WhisperModelVariant,
        startDownloadIfMissing: Boolean = true,
    ) {
        viewModelScope.launch {
            verificationState.value = verificationState.value.copy(asrReport = null)
            modelManager.cancelDownload()
            whisperEngine.release()
            userPreferencesRepository.setWhisperModelVariant(variant)
            modelManager.setActiveVariant(variant)
            refreshStorage(variant = variant)
            if (startDownloadIfMissing && !modelManager.areModelsPresent(variant)) {
                modelManager.enqueueDownload(variant = variant, forceRedownload = false)
            }
        }
    }

    fun verifyIntegrity() {
        if (verificationState.value.isVerifyingAsr) return
        val active = uiState.value.activeWhisperVariant
        viewModelScope.launch {
            verificationState.value = verificationState.value.copy(isVerifyingAsr = true)
            try {
                val report = modelManager.verifyModelsIntegrity(active)
                verificationState.value = verificationState.value.copy(asrReport = report)
                refreshStorage(variant = active)
            } finally {
                verificationState.value = verificationState.value.copy(isVerifyingAsr = false)
            }
        }
    }

    fun redownloadModels() {
        val active = uiState.value.activeWhisperVariant
        viewModelScope.launch {
            verificationState.value = verificationState.value.copy(asrReport = null)
            whisperEngine.release()
            modelManager.deleteModels(active)
            refreshStorage(variant = active)
            modelManager.enqueueDownload(variant = active, forceRedownload = true)
        }
    }

    fun deleteUnusedModels() {
        val active = uiState.value.activeWhisperVariant
        viewModelScope.launch {
            modelManager.deleteUnusedModels(keepVariant = active)
            refreshStorage(variant = active)
        }
    }

    fun cancelDownload() {
        modelManager.cancelDownload()
        refreshStorage()
    }

    fun dismissIntegrityReport() {
        verificationState.value = verificationState.value.copy(asrReport = null)
    }

    fun setCleanupLlmEnabled(enabled: Boolean) {
        if (!capabilities.isCleanupLlmSupported) return
        viewModelScope.launch {
            userPreferencesRepository.setCleanupLlmEnabled(enabled)
            if (!enabled) {
                transcriptCleanerEngine.release()
            }
        }
    }

    fun selectCleanupModel(
        model: CleanupLlmModel,
        startDownloadIfMissing: Boolean = true,
    ) {
        if (!modelManager.isCleanupModelAllowed(model)) return
        viewModelScope.launch {
            verificationState.value = verificationState.value.copy(cleanupReport = null)
            modelManager.cancelCleanupModelDownload()
            transcriptCleanerEngine.release()
            userPreferencesRepository.setCleanupLlmModel(model)
            modelManager.setActiveCleanupModel(model)
            refreshStorage(cleanupModel = model)
            if (startDownloadIfMissing && !modelManager.isCleanupModelPresent(model)) {
                modelManager.enqueueCleanupModelDownload(model = model, forceRedownload = false)
            }
        }
    }

    fun downloadOrRedownloadCleanupModel(forceRedownload: Boolean = false) {
        val active = uiState.value.activeCleanupModel ?: return
        if (!modelManager.isCleanupModelAllowed(active)) return
        viewModelScope.launch {
            verificationState.value = verificationState.value.copy(cleanupReport = null)
            if (forceRedownload) {
                transcriptCleanerEngine.release()
                modelManager.deleteCleanupModel(active)
                refreshStorage(cleanupModel = active)
            }
            modelManager.enqueueCleanupModelDownload(model = active, forceRedownload = forceRedownload)
        }
    }

    fun cancelCleanupDownload() {
        modelManager.cancelCleanupModelDownload()
        refreshStorage()
    }

    fun verifyCleanupIntegrity() {
        if (verificationState.value.isVerifyingCleanup) return
        val active = uiState.value.activeCleanupModel ?: return
        viewModelScope.launch {
            verificationState.value = verificationState.value.copy(isVerifyingCleanup = true)
            try {
                val report = modelManager.verifyCleanupModelIntegrity(active)
                verificationState.value = verificationState.value.copy(cleanupReport = report)
                refreshStorage(cleanupModel = active)
            } finally {
                verificationState.value = verificationState.value.copy(isVerifyingCleanup = false)
            }
        }
    }

    fun deleteActiveCleanupModel() {
        val active = uiState.value.activeCleanupModel ?: return
        viewModelScope.launch {
            verificationState.value = verificationState.value.copy(cleanupReport = null)
            transcriptCleanerEngine.release()
            modelManager.deleteCleanupModel(active)
            refreshStorage(cleanupModel = active)
        }
    }

    fun deleteUnusedCleanupModels() {
        val active = uiState.value.activeCleanupModel
        viewModelScope.launch {
            modelManager.deleteUnusedCleanupModels(keepModel = active)
            refreshStorage(cleanupModel = active)
        }
    }

    fun dismissCleanupIntegrityReport() {
        verificationState.value = verificationState.value.copy(cleanupReport = null)
    }

    fun refreshStorage(
        variant: WhisperModelVariant = modelManager.activeVariant,
        cleanupModel: CleanupLlmModel? = modelManager.activeCleanupModel,
    ) {
        storageSnapshot.value = computeStorageSnapshot(variant, cleanupModel)
    }

    private fun computeStorageSnapshot(
        activeVariant: WhisperModelVariant,
        activeCleanupModel: CleanupLlmModel?,
    ): StorageSnapshot {
        val downloadedVariants = WhisperModelVariant.entries
            .filter { modelManager.areModelsPresent(it) }
            .toSet()
        val downloadedCleanup = CleanupLlmModel.entries
            .filter { modelManager.isCleanupModelPresent(it) }
            .toSet()
        return StorageSnapshot(
            activeStorageBytes = modelManager.currentStorageBytes(activeVariant),
            activeModelsPresent = activeVariant in downloadedVariants,
            downloadedVariants = downloadedVariants,
            unusedStorageBytes = modelManager.unusedModelsStorageBytes(keepVariant = activeVariant),
            downloadedCleanupModels = downloadedCleanup,
            activeCleanupStorageBytes = activeCleanupModel?.let {
                modelManager.cleanupModelStorageBytes(it)
            } ?: 0L,
            unusedCleanupStorageBytes = modelManager.unusedCleanupModelsStorageBytes(
                keepModel = activeCleanupModel,
            ),
        )
    }

    companion object {
        fun factory(
            userPreferencesRepository: UserPreferencesRepository,
            modelManager: ModelManager,
            whisperEngine: WhisperEngine,
            transcriptCleanerEngine: TranscriptCleanerEngine,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
                    "Unknown ViewModel class: ${modelClass.name}"
                }
                return SettingsViewModel(
                    userPreferencesRepository = userPreferencesRepository,
                    modelManager = modelManager,
                    whisperEngine = whisperEngine,
                    transcriptCleanerEngine = transcriptCleanerEngine,
                ) as T
            }
        }
    }
}
