package com.voicepad.app.ui.library

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.audio.AudioEncodingOptions
import com.voicepad.app.audio.AudioImportCoordinator
import com.voicepad.app.audio.AudioImportUiState
import com.voicepad.app.audio.AudioInputPreset
import com.voicepad.app.audio.MicrophoneCapabilities
import com.voicepad.app.audio.RecorderController
import com.voicepad.app.audio.RecorderPhase
import com.voicepad.app.audio.RecordingSaveCoordinator
import com.voicepad.app.audio.RecordingSessionState
import com.voicepad.app.data.db.GroupColorKey
import com.voicepad.app.data.db.GroupIconKey
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.RecordingGroupEntity
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.data.repository.RecordingRepository
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.speech.TranscriptionWorker
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DateBucket(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    EARLIER("Earlier"),
}

sealed interface GroupFilter {
    data object All : GroupFilter
    data object Ungrouped : GroupFilter
    data class ByGroup(val groupId: String) : GroupFilter
}

data class RecordingDateGroup(
    val bucket: DateBucket,
    val items: List<RecordingEntity>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val recordingRepository: RecordingRepository,
    private val recorderController: RecorderController? = null,
    private val recordingSaveCoordinator: RecordingSaveCoordinator? = null,
    private val audioImportCoordinator: AudioImportCoordinator? = null,
    private val userPreferencesRepository: UserPreferencesRepository? = null,
    private val microphoneCapabilities: StateFlow<MicrophoneCapabilities> =
        MutableStateFlow(MicrophoneCapabilities()),
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearchActive = MutableStateFlow(false)
    val isSearchActive: StateFlow<Boolean> = _isSearchActive.asStateFlow()

    private val _hasLoaded = MutableStateFlow(false)
    val hasLoaded: StateFlow<Boolean> = _hasLoaded.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedIds: StateFlow<Set<String>> = _selectedIds.asStateFlow()

    private val _selectedGroupFilter = MutableStateFlow<GroupFilter>(GroupFilter.All)
    val selectedGroupFilter: StateFlow<GroupFilter> = _selectedGroupFilter.asStateFlow()

    val groups: StateFlow<List<RecordingGroupEntity>> = recordingRepository.observeGroups()
        .onEach { list ->
            val currentFilter = _selectedGroupFilter.value
            if (currentFilter is GroupFilter.ByGroup && list.none { it.id == currentFilter.groupId }) {
                _selectedGroupFilter.value = GroupFilter.All
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val searchResults: StateFlow<List<RecordingEntity>> = _searchQuery
        .flatMapLatest { query -> recordingRepository.search(query) }
        .onEach { _hasLoaded.value = true }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val allRecordingsCount: StateFlow<Int> = searchResults
        .combine(_selectedGroupFilter) { list, _ -> list.size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0,
        )

    val recordings: StateFlow<List<RecordingEntity>> = combine(
        searchResults,
        _selectedGroupFilter,
    ) { list, filter ->
        when (filter) {
            GroupFilter.All -> list
            GroupFilter.Ungrouped -> list.filter { it.groupId == null }
            is GroupFilter.ByGroup -> list.filter { it.groupId == filter.groupId }
        }
    }.onEach { filtered ->
        val validIds = filtered.mapTo(HashSet()) { it.id }
        _selectedIds.update { current ->
            if (current.isEmpty()) current else current.intersect(validIds)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val groupCounts: StateFlow<Map<String, Int>> = combine(
        recordingRepository.observeAll(),
        groups,
    ) { all, _ ->
        val counts = mutableMapOf<String, Int>()
        all.forEach { rec ->
            val key = rec.groupId ?: UNGROUPED_COUNT_KEY
            counts[key] = (counts[key] ?: 0) + 1
        }
        counts
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyMap(),
    )

    private val fallbackSession = MutableStateFlow(RecordingSessionState())
    val recordingSession: StateFlow<RecordingSessionState> =
        recorderController?.state ?: fallbackSession.asStateFlow()

    private val fallbackSaving = MutableStateFlow(false)
    val isSavingRecording: StateFlow<Boolean> =
        recordingSaveCoordinator?.isSaving ?: fallbackSaving.asStateFlow()

    private val fallbackImportState = MutableStateFlow(AudioImportUiState())
    val importState: StateFlow<AudioImportUiState> =
        audioImportCoordinator?.state ?: fallbackImportState.asStateFlow()

    private val _selectedLanguage = MutableStateFlow(recorderController?.activeLanguageCode?.value.orEmpty())
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _selectedTask = MutableStateFlow(
        recorderController?.activeTask?.value ?: UserPreferencesRepository.TASK_TRANSCRIBE,
    )
    val selectedTask: StateFlow<String> = _selectedTask.asStateFlow()

    private val _audioCodec = MutableStateFlow(AudioCodec.OPUS)
    val audioCodec: StateFlow<AudioCodec> = _audioCodec.asStateFlow()

    private val _bitrateKbps = MutableStateFlow(AudioCodec.OPUS.defaultBitrateKbps)
    val bitrateKbps: StateFlow<Int> = _bitrateKbps.asStateFlow()

    private val _channelCount = MutableStateFlow(1)
    private val _inputPreset = MutableStateFlow(AudioInputPreset.STANDARD)
    private val _encodingOptions = MutableStateFlow(AudioEncodingOptions())

    @Volatile
    private var hasUserOverriddenLanguage = false

    init {
        userPreferencesRepository?.let { repo ->
            viewModelScope.launch {
                combine(repo.preferencesFlow, microphoneCapabilities) { prefs, micCaps ->
                    prefs to micCaps
                }.collect { (prefs, micCaps) ->
                    _audioCodec.value = prefs.audioCodec
                    _bitrateKbps.value = prefs.audioBitrateKbps
                    _channelCount.value = prefs.resolvedChannelCount(micCaps)
                    _inputPreset.value = prefs.audioInputPreset
                    _encodingOptions.value = prefs.audioEncodingOptions
                    val currentPhase = recorderController?.state?.value?.phase ?: RecorderPhase.IDLE
                    if (!hasUserOverriddenLanguage && currentPhase == RecorderPhase.IDLE) {
                        val normalizedTask = normalizeTask(prefs.defaultTask)
                        _selectedLanguage.value = prefs.defaultLanguage
                        _selectedTask.value = normalizedTask
                        recorderController?.setLanguageAndTask(prefs.defaultLanguage, normalizedTask)
                    }
                }
            }
        }
        recorderController?.let { controller ->
            viewModelScope.launch {
                controller.activeLanguageCode.collect { code ->
                    _selectedLanguage.value = code
                }
            }
            viewModelScope.launch {
                controller.activeTask.collect { task ->
                    _selectedTask.value = task
                }
            }
        }
    }

    fun selectGroupFilter(filter: GroupFilter) {
        _selectedGroupFilter.value = filter
        clearSelection()
    }

    fun createGroup(
        name: String,
        colorKey: String = GroupColorKey.TERRACOTTA.key,
        iconKey: String = GroupIconKey.FOLDER.key,
        onCreated: ((RecordingGroupEntity) -> Unit)? = null,
    ) {
        viewModelScope.launch {
            val created = recordingRepository.createGroup(
                name = name,
                colorKey = colorKey,
                iconKey = iconKey,
                sortOrder = groups.value.size,
            )
            if (created != null) {
                onCreated?.invoke(created)
            }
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

    fun assignGroupToRecordings(recordingIds: Collection<String>, groupId: String?) {
        if (recordingIds.isEmpty()) return
        viewModelScope.launch {
            recordingRepository.assignGroup(recordingIds, groupId)
        }
    }

    fun toggleSearch() {
        val nextActive = !_isSearchActive.value
        _isSearchActive.value = nextActive
        if (!nextActive) {
            _searchQuery.value = ""
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearSearch() {
        _searchQuery.value = ""
    }

    fun enterSelection(id: String) {
        _selectedIds.update { it + id }
    }

    fun toggleSelection(id: String) {
        _selectedIds.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun selectAll(visibleIds: Collection<String> = recordings.value.map { it.id }) {
        _selectedIds.value = visibleIds.toSet()
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun renameRecording(id: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            recordingRepository.renameRecording(id, trimmed)
        }
    }

    fun deleteRecording(id: String) {
        deleteRecordings(setOf(id))
    }

    fun deleteRecordings(ids: Set<String>) {
        if (ids.isEmpty()) return
        _selectedIds.update { it - ids }
        viewModelScope.launch {
            ids.forEach { id ->
                recordingRepository.deleteRecording(id)
            }
        }
    }

    fun retranscribeRecordings(context: Context, items: List<RecordingEntity>) {
        if (items.isEmpty()) return
        val appContext = context.applicationContext
        _selectedIds.value = emptySet()
        viewModelScope.launch {
            items.forEach { recording ->
                recordingRepository.markQueued(
                    id = recording.id,
                    languageCode = recording.languageCode,
                    task = recording.task,
                )
                TranscriptionWorker.enqueue(
                    context = appContext,
                    recordingId = recording.id,
                    language = recording.languageCode,
                    task = recording.task,
                )
            }
        }
    }

    fun startInstantRecording() {
        val controller = recorderController ?: return
        if (controller.state.value.phase != RecorderPhase.IDLE) return
        clearSelection()
        val activeGroupId = (_selectedGroupFilter.value as? GroupFilter.ByGroup)?.groupId
        controller.startRecording(
            codec = _audioCodec.value,
            bitrateKbps = _bitrateKbps.value,
            channelCount = _channelCount.value,
            inputPreset = _inputPreset.value,
            targetGroupId = activeGroupId,
            languageCode = _selectedLanguage.value,
            task = _selectedTask.value,
            encodingOptions = _encodingOptions.value,
        )
    }

    fun togglePauseResume() {
        val controller = recorderController ?: return
        when (controller.state.value.phase) {
            RecorderPhase.RECORDING -> controller.pauseRecording()
            RecorderPhase.PAUSED -> controller.resumeRecording()
            RecorderPhase.IDLE -> Unit
        }
    }

    fun saveRecording() {
        val controller = recorderController ?: return
        if (controller.state.value.phase == RecorderPhase.IDLE || isSavingRecording.value) return
        recordingSaveCoordinator?.markSavingStarted()
        controller.stopAndSave()
    }

    fun discardRecording() {
        recordingSaveCoordinator?.clearSaving()
        recorderController?.discardRecording()
    }

    fun selectLanguageAndTask(code: String, task: String) {
        hasUserOverriddenLanguage = true
        val normalizedCode = WhisperLanguages.normalizeCode(code)
        val normalizedTask = normalizeTask(task)
        _selectedLanguage.value = normalizedCode
        _selectedTask.value = normalizedTask
        recorderController?.setLanguageAndTask(normalizedCode, normalizedTask)
    }

    fun clearRecorderError() {
        recorderController?.clearError()
    }

    fun importAudioUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        clearSelection()
        val activeGroupId = (_selectedGroupFilter.value as? GroupFilter.ByGroup)?.groupId
        audioImportCoordinator?.importAudioUris(
            uris = uris,
            targetGroupId = activeGroupId,
            languageCode = _selectedLanguage.value,
            task = _selectedTask.value,
            openDetailOnSingleSuccess = true,
        )
    }

    fun clearImportMessages() {
        audioImportCoordinator?.clearMessages()
    }

    private fun normalizeTask(task: String): String =
        if (task.trim().lowercase(Locale.ROOT) == UserPreferencesRepository.TASK_TRANSLATE) {
            UserPreferencesRepository.TASK_TRANSLATE
        } else {
            UserPreferencesRepository.TASK_TRANSCRIBE
        }

    companion object {
        const val UNGROUPED_COUNT_KEY = "__ungrouped__"

        internal fun groupRecordingsByDate(
            recordings: List<RecordingEntity>,
            nowMs: Long = System.currentTimeMillis(),
        ): List<RecordingDateGroup> {
            if (recordings.isEmpty()) return emptyList()
            val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
            val yesterdayCal = Calendar.getInstance().apply {
                timeInMillis = nowMs
                add(Calendar.DAY_OF_YEAR, -1)
            }
            val nowYear = nowCal.get(Calendar.YEAR)
            val nowDay = nowCal.get(Calendar.DAY_OF_YEAR)
            val yestYear = yesterdayCal.get(Calendar.YEAR)
            val yestDay = yesterdayCal.get(Calendar.DAY_OF_YEAR)

            val grouped = linkedMapOf<DateBucket, MutableList<RecordingEntity>>()
            val cal = Calendar.getInstance()
            recordings.forEach { recording ->
                cal.timeInMillis = recording.createdAtEpochMs
                val recYear = cal.get(Calendar.YEAR)
                val recDay = cal.get(Calendar.DAY_OF_YEAR)
                val bucket = when {
                    recYear == nowYear && recDay == nowDay -> DateBucket.TODAY
                    recYear == yestYear && recDay == yestDay -> DateBucket.YESTERDAY
                    else -> DateBucket.EARLIER
                }
                grouped.getOrPut(bucket) { mutableListOf() }.add(recording)
            }
            return grouped.map { (bucket, items) -> RecordingDateGroup(bucket, items) }
        }

        fun factory(
            recordingRepository: RecordingRepository,
            recorderController: RecorderController,
            recordingSaveCoordinator: RecordingSaveCoordinator,
            audioImportCoordinator: AudioImportCoordinator,
            userPreferencesRepository: UserPreferencesRepository,
            microphoneCapabilities: StateFlow<MicrophoneCapabilities>,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LibraryViewModel(
                    recordingRepository = recordingRepository,
                    recorderController = recorderController,
                    recordingSaveCoordinator = recordingSaveCoordinator,
                    audioImportCoordinator = audioImportCoordinator,
                    userPreferencesRepository = userPreferencesRepository,
                    microphoneCapabilities = microphoneCapabilities,
                )
            }
        }
    }
}
