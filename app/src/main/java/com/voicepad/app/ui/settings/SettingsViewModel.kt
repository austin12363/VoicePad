package com.voicepad.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voicepad.app.data.prefs.ThemeMode
import com.voicepad.app.data.prefs.UserPreferences
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.IntegrityReport
import com.voicepad.app.model.ModelDownloadState
import com.voicepad.app.model.ModelManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val storageBytes: Long = 0L,
    val modelsPresent: Boolean = false,
    val downloadState: ModelDownloadState = ModelDownloadState.Idle,
    val isVerifyingIntegrity: Boolean = false,
    val integrityReport: IntegrityReport? = null,
)

class SettingsViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val modelManager: ModelManager,
) : ViewModel() {

    private val storageBytes = MutableStateFlow(modelManager.currentStorageBytes())
    private val modelsPresent = MutableStateFlow(modelManager.areModelsPresent())
    private val isVerifyingIntegrity = MutableStateFlow(false)
    private val integrityReport = MutableStateFlow<IntegrityReport?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.preferencesFlow,
        modelManager.downloadState,
        storageBytes,
        modelsPresent,
        combine(isVerifyingIntegrity, integrityReport) { verifying, report -> verifying to report },
    ) { prefs, downloadState, bytes, present, verification ->
        SettingsUiState(
            preferences = prefs,
            storageBytes = bytes,
            modelsPresent = present,
            downloadState = downloadState,
            isVerifyingIntegrity = verification.first,
            integrityReport = verification.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(
            storageBytes = storageBytes.value,
            modelsPresent = modelsPresent.value,
            downloadState = modelManager.downloadState.value,
        ),
    )

    init {
        viewModelScope.launch {
            modelManager.downloadState.collect {
                refreshStorage()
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

    fun setDefaultLanguageAndTask(languageCode: String, task: String) {
        viewModelScope.launch {
            userPreferencesRepository.setDefaultLanguage(languageCode)
            userPreferencesRepository.setDefaultTask(task)
        }
    }

    fun verifyIntegrity() {
        if (isVerifyingIntegrity.value) return
        viewModelScope.launch {
            isVerifyingIntegrity.value = true
            try {
                val report = modelManager.verifyModelsIntegrity()
                integrityReport.value = report
                refreshStorage()
            } finally {
                isVerifyingIntegrity.value = false
            }
        }
    }

    fun redownloadModels() {
        viewModelScope.launch {
            integrityReport.value = null
            modelManager.deleteModels()
            refreshStorage()
            modelManager.enqueueDownload(forceRedownload = true)
        }
    }

    fun cancelDownload() {
        modelManager.cancelDownload()
        refreshStorage()
    }

    fun refreshStorage() {
        storageBytes.value = modelManager.currentStorageBytes()
        modelsPresent.value = modelManager.areModelsPresent()
    }

    fun dismissIntegrityReport() {
        integrityReport.value = null
    }

    companion object {
        fun factory(
            userPreferencesRepository: UserPreferencesRepository,
            modelManager: ModelManager,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
                    "Unknown ViewModel class: ${modelClass.name}"
                }
                return SettingsViewModel(
                    userPreferencesRepository = userPreferencesRepository,
                    modelManager = modelManager,
                ) as T
            }
        }
    }
}
