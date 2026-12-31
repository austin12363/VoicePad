package com.voicepad.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.data.prefs.ThemeMode
import com.voicepad.app.data.prefs.UserPreferences
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.IntegrityReport
import com.voicepad.app.model.ModelDownloadState
import com.voicepad.app.model.ModelManager
import com.voicepad.app.model.WhisperModelVariant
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
)

private data class StorageSnapshot(
    val activeStorageBytes: Long,
    val activeModelsPresent: Boolean,
    val downloadedVariants: Set<WhisperModelVariant>,
    val unusedStorageBytes: Long,
)

class SettingsViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val modelManager: ModelManager,
    private val whisperEngine: WhisperEngine,
) : ViewModel() {

    private val capabilities: DeviceCapabilities = modelManager.deviceCapabilities

    private val storageSnapshot = MutableStateFlow(
        computeStorageSnapshot(activeVariant = modelManager.activeVariant),
    )
    private val isVerifyingIntegrity = MutableStateFlow(false)
    private val integrityReport = MutableStateFlow<IntegrityReport?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.preferencesFlow,
        modelManager.downloadState,
        storageSnapshot,
        isVerifyingIntegrity,
        integrityReport,
    ) { prefs, downloadState, snapshot, verifying, report ->
        val resolvedVariant = prefs.resolvedWhisperVariant(capabilities)
        SettingsUiState(
            preferences = prefs,
            deviceCapabilities = capabilities,
            activeWhisperVariant = resolvedVariant,
            downloadedVariants = snapshot.downloadedVariants,
            storageBytes = snapshot.activeStorageBytes,
            modelsPresent = snapshot.activeModelsPresent,
            downloadState = downloadState,
            isVerifyingIntegrity = verifying,
            integrityReport = report,
            unusedStorageBytes = snapshot.unusedStorageBytes,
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
        ),
    )

    init {
        viewModelScope.launch {
            modelManager.downloadState.collect {
                refreshStorage()
            }
        }
        viewModelScope.launch {
            modelManager.activeVariantFlow.collect { variant ->
                refreshStorage(variant = variant)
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
            integrityReport.value = null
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
        if (isVerifyingIntegrity.value) return
        val active = uiState.value.activeWhisperVariant
        viewModelScope.launch {
            isVerifyingIntegrity.value = true
            try {
                val report = modelManager.verifyModelsIntegrity(active)
                integrityReport.value = report
                refreshStorage(variant = active)
            } finally {
                isVerifyingIntegrity.value = false
            }
        }
    }

    fun redownloadModels() {
        val active = uiState.value.activeWhisperVariant
        viewModelScope.launch {
            integrityReport.value = null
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
        integrityReport.value = null
    }

    fun refreshStorage(variant: WhisperModelVariant = modelManager.activeVariant) {
        storageSnapshot.value = computeStorageSnapshot(variant)
    }

    private fun computeStorageSnapshot(activeVariant: WhisperModelVariant): StorageSnapshot {
        val downloadedVariants = WhisperModelVariant.entries
            .filter { modelManager.areModelsPresent(it) }
            .toSet()
        return StorageSnapshot(
            activeStorageBytes = modelManager.currentStorageBytes(activeVariant),
            activeModelsPresent = activeVariant in downloadedVariants,
            downloadedVariants = downloadedVariants,
            unusedStorageBytes = modelManager.unusedModelsStorageBytes(keepVariant = activeVariant),
        )
    }

    companion object {
        fun factory(
            userPreferencesRepository: UserPreferencesRepository,
            modelManager: ModelManager,
            whisperEngine: WhisperEngine,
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
                ) as T
            }
        }
    }
}
