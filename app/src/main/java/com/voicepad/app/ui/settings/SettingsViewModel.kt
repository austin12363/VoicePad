package com.voicepad.app.ui.settings

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voicepad.app.BuildConfig
import com.voicepad.app.audio.AudioBitrateMode
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.audio.AudioEncoderCapabilities
import com.voicepad.app.audio.AudioEncodingEffort
import com.voicepad.app.audio.AudioInputPreset
import com.voicepad.app.audio.AudioSampleRateMode
import com.voicepad.app.audio.MicrophoneCapabilities
import com.voicepad.app.data.db.RecordingGroupEntity
import com.voicepad.app.data.prefs.ThemeMode
import com.voicepad.app.data.prefs.UserPreferences
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.data.repository.RecordingRepository
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.IntegrityReport
import com.voicepad.app.model.ModelDownloadState
import com.voicepad.app.model.ModelManager
import com.voicepad.app.model.WhisperModelVariant
import com.voicepad.app.speech.AiTitleEngine
import com.voicepad.app.speech.AiTitleModelState
import com.voicepad.app.speech.SpeakerDiarizerEngine
import com.voicepad.app.speech.SpeakerModelState
import com.voicepad.app.speech.WhisperEngine
import com.voicepad.app.speech.WhisperTuningPreset
import com.voicepad.app.update.AppUpdateManager
import com.voicepad.app.update.ReleaseInfo
import com.voicepad.app.update.SemverComparator
import com.voicepad.app.update.UpdateUiState
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val deviceCapabilities: DeviceCapabilities? = null,
    val microphoneCapabilities: MicrophoneCapabilities = MicrophoneCapabilities(),
    val audioEncoderCapabilities: AudioEncoderCapabilities = AudioEncoderCapabilities(),
    val groups: List<RecordingGroupEntity> = emptyList(),
    val activeWhisperVariant: WhisperModelVariant = WhisperModelVariant.SMALL,
    val downloadedVariants: Set<WhisperModelVariant> = emptySet(),
    val storageBytes: Long = 0L,
    val modelsPresent: Boolean = false,
    val downloadState: ModelDownloadState = ModelDownloadState.Idle,
    val isVerifyingIntegrity: Boolean = false,
    val integrityReport: IntegrityReport? = null,
    val unusedStorageBytes: Long = 0L,
    val speakerModelState: SpeakerModelState = SpeakerModelState.NotDownloaded,
    val aiTitleModelState: AiTitleModelState = AiTitleModelState.NotDownloaded,
    val updateState: UpdateUiState = UpdateUiState.Idle,
    val releases: List<ReleaseInfo> = emptyList(),
)

private data class StorageSnapshot(
    val activeStorageBytes: Long,
    val activeModelsPresent: Boolean,
    val downloadedVariants: Set<WhisperModelVariant>,
    val unusedStorageBytes: Long,
)

private data class ModelSectionState(
    val downloadState: ModelDownloadState,
    val snapshot: StorageSnapshot,
    val isVerifyingIntegrity: Boolean,
    val integrityReport: IntegrityReport?,
)

private data class ModelPacksState(
    val speakerModelState: SpeakerModelState,
    val aiTitleModelState: AiTitleModelState,
)

private data class ExtrasState(
    val microphoneCapabilities: MicrophoneCapabilities,
    val groups: List<RecordingGroupEntity>,
    val packs: ModelPacksState,
    val updateState: UpdateUiState,
    val releases: List<ReleaseInfo>,
)

class SettingsViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val modelManager: ModelManager,
    private val whisperEngine: WhisperEngine,
    private val recordingRepository: RecordingRepository,
    private val microphoneCapabilities: StateFlow<MicrophoneCapabilities>,
    private val onRefreshMicrophoneCapabilities: () -> Unit,
    private val appUpdateManager: AppUpdateManager,
    private val speakerDiarizerEngine: SpeakerDiarizerEngine,
    private val aiTitleEngine: AiTitleEngine,
    private val audioEncoderCapabilities: AudioEncoderCapabilities = AudioEncoderCapabilities(),
) : ViewModel() {

    private val capabilities: DeviceCapabilities = modelManager.deviceCapabilities

    private val storageSnapshot = MutableStateFlow(
        computeStorageSnapshot(activeVariant = modelManager.activeVariant),
    )
    private val isVerifyingIntegrity = MutableStateFlow(false)
    private val integrityReport = MutableStateFlow<IntegrityReport?>(null)
    private val updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    private val releases = MutableStateFlow<List<ReleaseInfo>>(emptyList())

    private val modelSectionFlow = combine(
        modelManager.downloadState,
        storageSnapshot,
        isVerifyingIntegrity,
        integrityReport,
    ) { downloadState, snapshot, verifying, report ->
        ModelSectionState(
            downloadState = downloadState,
            snapshot = snapshot,
            isVerifyingIntegrity = verifying,
            integrityReport = report,
        )
    }

    private val packsFlow = combine(
        speakerDiarizerEngine.modelState,
        aiTitleEngine.modelState,
    ) { speakerState, aiTitleState ->
        ModelPacksState(
            speakerModelState = speakerState,
            aiTitleModelState = aiTitleState,
        )
    }

    private val extrasFlow = combine(
        microphoneCapabilities,
        recordingRepository.observeGroups(),
        packsFlow,
        updateState,
        releases,
    ) { micCaps, groups, packs, currentUpdate, releaseList ->
        ExtrasState(
            microphoneCapabilities = micCaps,
            groups = groups,
            packs = packs,
            updateState = currentUpdate,
            releases = releaseList,
        )
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.preferencesFlow,
        modelSectionFlow,
        extrasFlow,
    ) { prefs, modelSection, extras ->
        val resolvedVariant = prefs.resolvedWhisperVariant(capabilities)
        SettingsUiState(
            preferences = prefs,
            deviceCapabilities = capabilities,
            microphoneCapabilities = extras.microphoneCapabilities,
            audioEncoderCapabilities = audioEncoderCapabilities,
            groups = extras.groups,
            activeWhisperVariant = resolvedVariant,
            downloadedVariants = modelSection.snapshot.downloadedVariants,
            storageBytes = modelSection.snapshot.activeStorageBytes,
            modelsPresent = modelSection.snapshot.activeModelsPresent,
            downloadState = modelSection.downloadState,
            isVerifyingIntegrity = modelSection.isVerifyingIntegrity,
            integrityReport = modelSection.integrityReport,
            unusedStorageBytes = modelSection.snapshot.unusedStorageBytes,
            speakerModelState = extras.packs.speakerModelState,
            aiTitleModelState = extras.packs.aiTitleModelState,
            updateState = extras.updateState,
            releases = extras.releases,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(
            deviceCapabilities = capabilities,
            microphoneCapabilities = microphoneCapabilities.value,
            audioEncoderCapabilities = audioEncoderCapabilities,
            activeWhisperVariant = modelManager.activeVariant,
            downloadedVariants = storageSnapshot.value.downloadedVariants,
            storageBytes = storageSnapshot.value.activeStorageBytes,
            modelsPresent = storageSnapshot.value.activeModelsPresent,
            downloadState = modelManager.downloadState.value,
            unusedStorageBytes = storageSnapshot.value.unusedStorageBytes,
            speakerModelState = speakerDiarizerEngine.modelState.value,
            aiTitleModelState = aiTitleEngine.modelState.value,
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

    // Appearance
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

    fun setReduceTransparency(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setReduceTransparency(enabled)
        }
    }

    // Recording & Microphones
    fun refreshMicrophoneCapabilities() {
        onRefreshMicrophoneCapabilities()
    }

    fun setStereoRecordingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val allowed = enabled && microphoneCapabilities.value.supportsStereoCapture
            userPreferencesRepository.setStereoRecordingEnabled(allowed)
        }
    }

    fun setAudioInputPreset(preset: AudioInputPreset) {
        viewModelScope.launch {
            userPreferencesRepository.setAudioInputPreset(preset)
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

    fun setAudioBitrateMode(mode: AudioBitrateMode) {
        viewModelScope.launch {
            userPreferencesRepository.setAudioBitrateMode(mode)
        }
    }

    fun setAudioEncodingEffort(effort: AudioEncodingEffort) {
        viewModelScope.launch {
            userPreferencesRepository.setAudioEncodingEffort(effort)
        }
    }

    fun setAudioSampleRateMode(mode: AudioSampleRateMode) {
        viewModelScope.launch {
            userPreferencesRepository.setAudioSampleRateMode(mode)
        }
    }

    fun resetAudioEncodingOptions() {
        viewModelScope.launch {
            userPreferencesRepository.resetAudioEncodingOptions()
        }
    }

    // Language, Auto-Title & Whisper Model
    fun setDefaultLanguageAndTask(languageCode: String, task: String) {
        viewModelScope.launch {
            userPreferencesRepository.setDefaultLanguage(languageCode)
            userPreferencesRepository.setDefaultTask(task)
        }
    }

    fun setAutoTitleFromTranscript(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setAutoTitleFromTranscript(enabled)
        }
    }

    fun setUseAiTitleGenerator(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setUseAiTitleGenerator(enabled)
        }
    }

    fun downloadAiTitleModel() {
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

    fun deleteAiTitleModel() {
        viewModelScope.launch {
            userPreferencesRepository.setUseAiTitleGenerator(false)
            aiTitleEngine.deleteModel()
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

    // Multi-Voice Speaker Distinction
    fun setSpeakerIdentificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setSpeakerIdentificationEnabled(enabled)
        }
    }

    fun setSpeakerSensitivityThreshold(threshold: Float) {
        viewModelScope.launch {
            userPreferencesRepository.setSpeakerSensitivityThreshold(threshold)
        }
    }

    fun downloadSpeakerModel() {
        viewModelScope.launch {
            val result = speakerDiarizerEngine.downloadModel()
            if (result.isSuccess) {
                userPreferencesRepository.setSpeakerIdentificationEnabled(true)
            }
        }
    }

    fun deleteSpeakerModel() {
        viewModelScope.launch {
            userPreferencesRepository.setSpeakerIdentificationEnabled(false)
            speakerDiarizerEngine.deleteModel()
        }
    }

    // Whisper Tuning
    fun applyWhisperTuningPreset(preset: WhisperTuningPreset) {
        viewModelScope.launch {
            userPreferencesRepository.applyWhisperTuningPreset(preset)
        }
    }

    fun setWhisperChunkWindow(maxSeconds: Float, targetSeconds: Float) {
        viewModelScope.launch {
            userPreferencesRepository.setWhisperChunkWindow(maxSeconds, targetSeconds)
        }
    }

    fun setWhisperPauseMs(pauseMs: Long) {
        viewModelScope.launch {
            userPreferencesRepository.setWhisperPauseMs(pauseMs)
        }
    }

    fun setWhisperTailPaddings(tailPaddings: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setWhisperTailPaddings(tailPaddings)
        }
    }

    fun setWhisperThreadCountOverride(threads: Int?) {
        viewModelScope.launch {
            userPreferencesRepository.setWhisperThreadCountOverride(threads)
        }
    }

    fun setWhisperFilterHallucinations(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setWhisperFilterHallucinations(enabled)
        }
    }

    fun resetWhisperTuning() {
        viewModelScope.launch {
            userPreferencesRepository.resetWhisperTuning()
        }
    }

    // Groups
    fun createGroup(name: String, colorKey: String, iconKey: String) {
        viewModelScope.launch {
            recordingRepository.createGroup(
                name = name,
                colorKey = colorKey,
                iconKey = iconKey,
                sortOrder = uiState.value.groups.size,
            )
        }
    }

    fun updateGroup(group: RecordingGroupEntity) {
        viewModelScope.launch {
            recordingRepository.updateGroup(group)
        }
    }

    fun deleteGroup(groupId: String) {
        viewModelScope.launch {
            recordingRepository.deleteGroup(groupId)
        }
    }

    // Software Updates
    fun checkForUpdates() {
        if (updateState.value is UpdateUiState.Checking ||
            updateState.value is UpdateUiState.Downloading ||
            updateState.value is UpdateUiState.Verifying
        ) {
            return
        }
        updateState.value = UpdateUiState.Checking
        viewModelScope.launch {
            appUpdateManager.fetchReleases()
                .onSuccess { fetched ->
                    releases.value = fetched
                    val current = BuildConfig.VERSION_NAME
                    val newer = fetched
                        .filter { !it.isPreRelease && it.apkDownloadUrl != null }
                        .firstOrNull { SemverComparator.isNewerVersion(it.versionName, current) }
                    updateState.value = if (newer != null) {
                        UpdateUiState.UpdateAvailable(newer)
                    } else {
                        UpdateUiState.UpToDate(current)
                    }
                }
                .onFailure { error ->
                    updateState.value = UpdateUiState.Error(
                        error.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Unable to check GitHub Releases right now.",
                    )
                }
        }
    }

    fun downloadUpdate(release: ReleaseInfo) {
        if (updateState.value is UpdateUiState.Downloading ||
            updateState.value is UpdateUiState.Verifying
        ) {
            return
        }
        updateState.value = UpdateUiState.Downloading(
            release = release,
            downloadedBytes = 0L,
            totalBytes = release.apkSizeBytes,
        )
        viewModelScope.launch {
            val result = appUpdateManager.downloadApk(release) { downloaded, total ->
                updateState.value = UpdateUiState.Downloading(
                    release = release,
                    downloadedBytes = downloaded,
                    totalBytes = total,
                )
            }
            updateState.value = result.fold(
                onSuccess = { apkFile ->
                    UpdateUiState.ReadyToInstall(release = release, apkFile = apkFile)
                },
                onFailure = { error ->
                    UpdateUiState.Error(
                        error.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Update download failed. Please retry.",
                    )
                },
            )
        }
    }

    fun dismissUpdateError() {
        if (updateState.value is UpdateUiState.Error) {
            updateState.value = UpdateUiState.Idle
        }
    }

    fun canRequestPackageInstalls(): Boolean = appUpdateManager.canRequestPackageInstalls()

    fun createInstallIntent(apkFile: File): Intent = appUpdateManager.createInstallIntent(apkFile)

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
            recordingRepository: RecordingRepository,
            microphoneCapabilities: StateFlow<MicrophoneCapabilities>,
            onRefreshMicrophoneCapabilities: () -> Unit,
            appUpdateManager: AppUpdateManager,
            speakerDiarizerEngine: SpeakerDiarizerEngine,
            aiTitleEngine: AiTitleEngine,
            audioEncoderCapabilities: AudioEncoderCapabilities = AudioEncoderCapabilities(),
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
                    recordingRepository = recordingRepository,
                    microphoneCapabilities = microphoneCapabilities,
                    onRefreshMicrophoneCapabilities = onRefreshMicrophoneCapabilities,
                    appUpdateManager = appUpdateManager,
                    speakerDiarizerEngine = speakerDiarizerEngine,
                    aiTitleEngine = aiTitleEngine,
                    audioEncoderCapabilities = audioEncoderCapabilities,
                ) as T
            }
        }
    }
}
