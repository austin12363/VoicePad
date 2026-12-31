package com.voicepad.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.audio.RecorderController
import com.voicepad.app.audio.RecorderPhase
import com.voicepad.app.audio.RecordingSaveCoordinator
import com.voicepad.app.audio.RecordingSessionState
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.data.repository.RecordingRepository
import com.voicepad.app.model.WhisperLanguages
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DateBucket(val label: String) {
    TODAY("TODAY"),
    YESTERDAY("YESTERDAY"),
    EARLIER("EARLIER"),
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
    private val userPreferencesRepository: UserPreferencesRepository? = null,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearchActive = MutableStateFlow(false)
    val isSearchActive: StateFlow<Boolean> = _isSearchActive.asStateFlow()

    private val _hasLoaded = MutableStateFlow(false)
    val hasLoaded: StateFlow<Boolean> = _hasLoaded.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedIds: StateFlow<Set<String>> = _selectedIds.asStateFlow()

    val recordings: StateFlow<List<RecordingEntity>> = _searchQuery
        .flatMapLatest { query -> recordingRepository.search(query) }
        .onEach { list ->
            _hasLoaded.value = true
            val validIds = list.mapTo(HashSet()) { it.id }
            _selectedIds.update { current ->
                if (current.isEmpty()) current else current.intersect(validIds)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val fallbackSession = MutableStateFlow(RecordingSessionState())
    val recordingSession: StateFlow<RecordingSessionState> =
        recorderController?.state ?: fallbackSession.asStateFlow()

    private val fallbackSaving = MutableStateFlow(false)
    val isSavingRecording: StateFlow<Boolean> =
        recordingSaveCoordinator?.isSaving ?: fallbackSaving.asStateFlow()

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

    @Volatile
    private var hasUserOverriddenLanguage = false

    init {
        userPreferencesRepository?.let { repo ->
            viewModelScope.launch {
                repo.preferencesFlow.collect { prefs ->
                    _audioCodec.value = prefs.audioCodec
                    _bitrateKbps.value = prefs.audioBitrateKbps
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

    fun startInstantRecording() {
        val controller = recorderController ?: return
        if (controller.state.value.phase != RecorderPhase.IDLE) return
        clearSelection()
        controller.startRecording(
            codec = _audioCodec.value,
            bitrateKbps = _bitrateKbps.value,
            languageCode = _selectedLanguage.value,
            task = _selectedTask.value,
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

    private fun normalizeTask(task: String): String =
        if (task.trim().lowercase(Locale.ROOT) == UserPreferencesRepository.TASK_TRANSLATE) {
            UserPreferencesRepository.TASK_TRANSLATE
        } else {
            UserPreferencesRepository.TASK_TRANSCRIBE
        }

    companion object {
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
            userPreferencesRepository: UserPreferencesRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LibraryViewModel(
                    recordingRepository = recordingRepository,
                    recorderController = recorderController,
                    recordingSaveCoordinator = recordingSaveCoordinator,
                    userPreferencesRepository = userPreferencesRepository,
                )
            }
        }
    }
}
