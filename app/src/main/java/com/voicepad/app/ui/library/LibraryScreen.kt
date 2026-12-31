package com.voicepad.app.ui.library

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.audio.RecorderPhase
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.RecordingGroupEntity
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.ui.components.CreateOrEditGroupDialog
import com.voicepad.app.ui.components.GroupBadgePill
import com.voicepad.app.ui.components.GroupPickerBottomSheet
import com.voicepad.app.ui.components.LanguageSelectorBottomSheet
import com.voicepad.app.ui.components.MorphingMiniRecorder
import com.voicepad.app.ui.components.TranscriptionStatusBadge
import com.voicepad.app.ui.components.groupColorFor
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.util.ExportUtils
import com.voicepad.app.util.TitleGenerator
import com.voicepad.app.util.formatDuration
import com.voicepad.app.util.formatFileSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onExpandRecorder: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }

    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val allRecordingsCount by viewModel.allRecordingsCount.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val groupCounts by viewModel.groupCounts.collectAsStateWithLifecycle()
    val selectedGroupFilter by viewModel.selectedGroupFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isSearchActive by viewModel.isSearchActive.collectAsStateWithLifecycle()
    val hasLoaded by viewModel.hasLoaded.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
    val session by viewModel.recordingSession.collectAsStateWithLifecycle()
    val isSavingRecording by viewModel.isSavingRecording.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val selectedTask by viewModel.selectedTask.collectAsStateWithLifecycle()

    val isSelectionMode = selectedIds.isNotEmpty()
    val allSelected = recordings.isNotEmpty() && selectedIds.size == recordings.size
    val isRecorderActive = session.phase != RecorderPhase.IDLE || isSavingRecording
    val groupsById = remember(groups) { groups.associateBy { it.id } }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var showPermissionBanner by remember { mutableStateOf(false) }
    var permissionDeniedOnce by remember { mutableStateOf(false) }
    var pendingRenameRecording by remember { mutableStateOf<RecordingEntity?>(null) }
    var pendingDeleteIds by remember { mutableStateOf<Set<String>?>(null) }
    var pendingGroupAssignIds by remember { mutableStateOf<Set<String>?>(null) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<RecordingGroupEntity?>(null) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var backProgress by remember { mutableFloatStateOf(0f) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            permissionDeniedOnce = false
            showPermissionBanner = false
            viewModel.startInstantRecording()
        } else {
            permissionDeniedOnce = true
            showPermissionBanner = true
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                hasMicPermission = granted
                if (granted) {
                    permissionDeniedOnce = false
                    showPermissionBanner = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val groupedRecordings = remember(recordings) {
        LibraryViewModel.groupRecordingsByDate(recordings)
    }

    PredictiveBackHandler(enabled = isSelectionMode || isSearchActive) { progress ->
        try {
            progress.collect { backEvent ->
                backProgress = backEvent.progress
            }
            backProgress = 0f
            when {
                isSelectionMode -> viewModel.clearSelection()
                isSearchActive -> viewModel.toggleSearch()
            }
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }

    val handleStartInstantRecord = {
        if (hasMicPermission) {
            showPermissionBanner = false
            viewModel.startInstantRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val shareSelection: (List<RecordingEntity>) -> Unit = { items ->
        ExportUtils.shareMultipleAudio(context, items).onFailure { error ->
            Toast.makeText(
                context,
                error.message ?: "Unable to share recording.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                if (backProgress > 0f) {
                    val scale = 1f - (backProgress * 0.03f)
                    scaleX = scale
                    scaleY = scale
                }
            },
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isSelectionMode) {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                navigationIcon = {
                    when {
                        isSelectionMode -> {
                            IconButton(onClick = viewModel::clearSelection) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Exit selection",
                                )
                            }
                        }
                        isSearchActive -> {
                            IconButton(onClick = viewModel::toggleSearch) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Close search",
                                )
                            }
                        }
                    }
                },
                title = {
                    when {
                        isSelectionMode -> {
                            Text(
                                text = "${selectedIds.size} selected",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                maxLines = 1,
                            )
                        }
                        isSearchActive -> {
                            InlineSearchPill(
                                query = searchQuery,
                                onQueryChange = viewModel::updateSearchQuery,
                                onClear = viewModel::clearSearch,
                            )
                        }
                        else -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "VoicePad",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.6).sp,
                                    ),
                                    maxLines = 1,
                                )
                                if (allRecordingsCount > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shadowElevation = 0.dp,
                                        tonalElevation = 0.dp,
                                    ) {
                                        Text(
                                            text = allRecordingsCount.toString(),
                                            style = VoicePadTabularStyles.monoBadge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                actions = {
                    if (isSelectionMode) {
                        IconButton(
                            onClick = {
                                if (allSelected) {
                                    viewModel.clearSelection()
                                } else {
                                    viewModel.selectAll(recordings.map { it.id })
                                }
                            },
                        ) {
                            Icon(
                                imageVector = if (allSelected) {
                                    Icons.Rounded.Deselect
                                } else {
                                    Icons.Rounded.SelectAll
                                },
                                contentDescription = if (allSelected) "Deselect all" else "Select all",
                            )
                        }
                    } else {
                        if (!isSearchActive) {
                            IconButton(onClick = viewModel::toggleSearch) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Search recordings",
                                )
                            }
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Horizontal Group Filter Chip Bar
                if (!isSelectionMode && (groups.isNotEmpty() || allRecordingsCount > 0)) {
                    GroupFilterBar(
                        groups = groups,
                        groupCounts = groupCounts,
                        totalCount = allRecordingsCount,
                        selectedFilter = selectedGroupFilter,
                        onSelectFilter = viewModel::selectGroupFilter,
                        onAddGroup = { showCreateGroupDialog = true },
                        onLongPressGroup = { group ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            editingGroup = group
                        },
                    )
                }

                AnimatedVisibility(
                    visible = showPermissionBanner && !hasMicPermission,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(140)),
                ) {
                    LibraryNoticeBanner(
                        icon = Icons.Rounded.MicOff,
                        message = if (permissionDeniedOnce) {
                            "Microphone permission is off. Enable it in Settings to record."
                        } else {
                            "Allow microphone access to start recording."
                        },
                        actionLabel = if (permissionDeniedOnce) "Settings" else "Allow",
                        onAction = {
                            if (permissionDeniedOnce) {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                )
                                context.startActivity(intent)
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onDismiss = { showPermissionBanner = false },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }

                AnimatedVisibility(
                    visible = session.errorMessage != null,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(140)),
                ) {
                    LibraryErrorBanner(
                        message = session.errorMessage.orEmpty(),
                        onDismiss = viewModel::clearRecorderError,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }

                when {
                    !hasLoaded -> Unit

                    recordings.isEmpty() -> {
                        val isSearching = isSearchActive && searchQuery.isNotBlank()
                        val isFilteredByGroup = selectedGroupFilter != GroupFilter.All
                        LibraryEmptyState(
                            isSearchResult = isSearching,
                            isGroupEmpty = !isSearching && isFilteredByGroup,
                            query = searchQuery,
                            onClearAction = {
                                if (isSearching) viewModel.clearSearch()
                                else viewModel.selectGroupFilter(GroupFilter.All)
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 32.dp)
                                .padding(bottom = 112.dp),
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = 4.dp,
                                bottom = if (isRecorderActive) 236.dp else 112.dp,
                            ),
                        ) {
                            groupedRecordings.forEachIndexed { groupIndex, group ->
                                item(key = "header_${group.bucket.name}") {
                                    Text(
                                        text = group.bucket.label,
                                        style = VoicePadTabularStyles.monoBadge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(
                                            start = 24.dp,
                                            end = 24.dp,
                                            top = if (groupIndex == 0) 6.dp else 18.dp,
                                            bottom = 8.dp,
                                        ),
                                    )
                                }

                                itemsIndexed(
                                    items = group.items,
                                    key = { _, item -> item.id },
                                ) { itemIndex, recording ->
                                    val isFirst = itemIndex == 0
                                    val isLast = itemIndex == group.items.lastIndex
                                    val isSelected = recording.id in selectedIds
                                    RecordingGroupCard(
                                        recording = recording,
                                        assignedGroup = recording.groupId?.let { groupsById[it] },
                                        showGroupChip = selectedGroupFilter == GroupFilter.All,
                                        bucket = group.bucket,
                                        is24Hour = is24Hour,
                                        isFirst = isFirst,
                                        isLast = isLast,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = isSelected,
                                        onClick = {
                                            if (isSelectionMode) {
                                                viewModel.toggleSelection(recording.id)
                                            } else {
                                                onOpenDetail(recording.id)
                                            }
                                        },
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.enterSelection(recording.id)
                                        },
                                        onRename = { pendingRenameRecording = recording },
                                        onMoveToGroup = { pendingGroupAssignIds = setOf(recording.id) },
                                        onSelect = { viewModel.enterSelection(recording.id) },
                                        onShare = { shareSelection(listOf(recording)) },
                                        onDelete = { pendingDeleteIds = setOf(recording.id) },
                                    )
                                    if (!isLast) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating bottom layer: Selection Action Dock OR Morphing Mini-Recorder Popup
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                if (isSelectionMode && !isRecorderActive) {
                    val selectedItems = remember(recordings, selectedIds) {
                        recordings.filter { it.id in selectedIds }
                    }
                    SelectionActionDock(
                        selectedCount = selectedIds.size,
                        onRename = {
                            if (selectedItems.size == 1) {
                                pendingRenameRecording = selectedItems.first()
                            }
                        },
                        onGroup = { pendingGroupAssignIds = selectedIds.toSet() },
                        onShare = { shareSelection(selectedItems) },
                        onDelete = { pendingDeleteIds = selectedIds.toSet() },
                    )
                } else {
                    MorphingMiniRecorder(
                        session = session,
                        selectedLanguageCode = selectedLanguage,
                        isSaving = isSavingRecording,
                        onStartRecording = handleStartInstantRecord,
                        onTogglePauseResume = viewModel::togglePauseResume,
                        onSave = viewModel::saveRecording,
                        onDiscard = viewModel::discardRecording,
                        onExpand = onExpandRecorder,
                        onSelectQuickLanguage = { code ->
                            viewModel.selectLanguageAndTask(code, selectedTask)
                        },
                        onOpenLanguageSheet = { showLanguageSheet = true },
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    )
                }
            }
        }
    }

    pendingRenameRecording?.let { target ->
        RenameRecordingDialog(
            initialTitle = target.title,
            onConfirm = { newTitle ->
                pendingRenameRecording = null
                viewModel.renameRecording(target.id, newTitle)
            },
            onDismiss = { pendingRenameRecording = null },
        )
    }

    pendingGroupAssignIds?.let { targetIds ->
        val currentCommonGroup = if (targetIds.size == 1) {
            recordings.firstOrNull { it.id == targetIds.first() }?.groupId
        } else {
            null
        }
        GroupPickerBottomSheet(
            groups = groups,
            currentGroupId = currentCommonGroup,
            title = if (targetIds.size == 1) "Move to group" else "Group ${targetIds.size} recordings",
            onSelectGroup = { groupId ->
                pendingGroupAssignIds = null
                viewModel.assignGroupToRecordings(targetIds, groupId)
                if (isSelectionMode) viewModel.clearSelection()
            },
            onRequestCreateGroup = {
                showCreateGroupDialog = true
            },
            onDismiss = { pendingGroupAssignIds = null },
        )
    }

    if (showCreateGroupDialog) {
        CreateOrEditGroupDialog(
            onConfirm = { name, colorKey, iconKey ->
                showCreateGroupDialog = false
                val targetIds = pendingGroupAssignIds
                pendingGroupAssignIds = null
                viewModel.createGroup(name, colorKey, iconKey) { created ->
                    if (!targetIds.isNullOrEmpty()) {
                        viewModel.assignGroupToRecordings(targetIds, created.id)
                        if (isSelectionMode) viewModel.clearSelection()
                    }
                }
            },
            onDismiss = { showCreateGroupDialog = false },
        )
    }

    editingGroup?.let { target ->
        CreateOrEditGroupDialog(
            initialGroup = target,
            onConfirm = { name, colorKey, iconKey ->
                editingGroup = null
                viewModel.updateGroup(target.copy(name = name, colorKey = colorKey, iconKey = iconKey))
            },
            onDelete = {
                editingGroup = null
                viewModel.deleteGroup(target.id)
            },
            onDismiss = { editingGroup = null },
        )
    }

    pendingDeleteIds?.let { idsToDelete ->
        val singleTarget = if (idsToDelete.size == 1) {
            recordings.firstOrNull { it.id == idsToDelete.first() }
        } else {
            null
        }
        AlertDialog(
            onDismissRequest = { pendingDeleteIds = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = if (idsToDelete.size == 1) {
                        "Delete recording?"
                    } else {
                        "Delete ${idsToDelete.size} recordings?"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Text(
                    text = if (singleTarget != null) {
                        "\"${singleTarget.title}\" and its local audio file will be permanently removed from this device."
                    } else {
                        "The selected recordings and their local audio files will be permanently removed from this device."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteIds = null
                        viewModel.deleteRecordings(idsToDelete)
                    },
                ) {
                    Text(
                        text = if (idsToDelete.size == 1) "Delete" else "Delete All",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteIds = null }) {
                    Text(text = "Cancel")
                }
            },
        )
    }

    if (showLanguageSheet) {
        LanguageSelectorBottomSheet(
            selectedLanguageCode = selectedLanguage,
            selectedTask = selectedTask,
            onSelect = { code, task ->
                viewModel.selectLanguageAndTask(code, task)
                showLanguageSheet = false
            },
            onDismiss = { showLanguageSheet = false },
            showTaskToggle = true,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupFilterBar(
    groups: List<RecordingGroupEntity>,
    groupCounts: Map<String, Int>,
    totalCount: Int,
    selectedFilter: GroupFilter,
    onSelectFilter: (GroupFilter) -> Unit,
    onAddGroup: () -> Unit,
    onLongPressGroup: (RecordingGroupEntity) -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.surface.red < 0.3f && MaterialTheme.colorScheme.surface.green < 0.3f
    val ungroupedCount = groupCounts[LibraryViewModel.UNGROUPED_COUNT_KEY] ?: 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GroupFilterChip(
            label = "All",
            count = totalCount,
            dotColor = null,
            selected = selectedFilter == GroupFilter.All,
            onClick = { onSelectFilter(GroupFilter.All) },
        )
        if (groups.isNotEmpty() && ungroupedCount > 0) {
            GroupFilterChip(
                label = "Ungrouped",
                count = ungroupedCount,
                dotColor = MaterialTheme.colorScheme.outline,
                selected = selectedFilter == GroupFilter.Ungrouped,
                onClick = { onSelectFilter(GroupFilter.Ungrouped) },
            )
        }
        groups.forEach { group ->
            val count = groupCounts[group.id] ?: 0
            GroupFilterChip(
                label = group.name,
                count = count,
                dotColor = groupColorFor(group.colorKey, isDark),
                selected = selectedFilter == GroupFilter.ByGroup(group.id),
                onClick = { onSelectFilter(GroupFilter.ByGroup(group.id)) },
                onLongClick = { onLongPressGroup(group) },
            )
        }
        Surface(
            onClick = onAddGroup,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "New group",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                if (groups.isEmpty()) {
                    Text(
                        text = "Group",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupFilterChip(
    label: String,
    count: Int,
    dotColor: androidx.compose.ui.graphics.Color?,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        shape = CircleShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
            if (count > 0) {
                Text(
                    text = count.toString(),
                    style = VoicePadTabularStyles.monoBadge.copy(fontSize = 10.sp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecordingGroupCard(
    recording: RecordingEntity,
    assignedGroup: RecordingGroupEntity?,
    showGroupChip: Boolean,
    bucket: DateBucket,
    is24Hour: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRename: () -> Unit,
    onMoveToGroup: () -> Unit,
    onSelect: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val topRadius = if (isFirst) 22.dp else 6.dp
    val bottomRadius = if (isLast) 22.dp else 6.dp
    val shape = RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius,
    )

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(160),
        label = "card_container",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(160),
        label = "card_border",
    )

    val isFallbackClockTitle = remember(recording.title) {
        TitleGenerator.isFallbackClockTitle(recording.title)
    }
    val compactTime = remember(recording.createdAtEpochMs, bucket, is24Hour) {
        formatCompactTimestamp(recording.createdAtEpochMs, bucket, is24Hour)
    }
    // Never repeat today's clock time under a fallback title that already displays it.
    val showTimestamp = !isFallbackClockTitle || bucket == DateBucket.EARLIER
    val hasSnippet = (recording.status == TranscriptionStatus.COMPLETED || recording.status == TranscriptionStatus.TRANSCRIBING) &&
        recording.fullTranscript.isNotBlank()
    val hasFailureDetail = recording.status == TranscriptionStatus.FAILED &&
        !recording.errorMessage.isNullOrBlank()
    val showStatusBadge = recording.status != TranscriptionStatus.COMPLETED

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = if (isSelectionMode) 16.dp else 4.dp,
                    top = 11.dp,
                    bottom = 11.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnimatedVisibility(
                visible = isSelectionMode,
                enter = scaleIn(tween(150)) + fadeIn(tween(120)),
                exit = scaleOut(tween(120)) + fadeOut(tween(100)),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                // Row 1: Smart title + tabular duration + overflow menu
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = recording.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatDuration(recording.durationMs),
                        style = VoicePadTabularStyles.scrubberTime,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    if (!isSelectionMode) {
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More options",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                shape = RoundedCornerShape(16.dp),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Rename", style = MaterialTheme.typography.bodyMedium) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onRename()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Move to group", style = MaterialTheme.typography.bodyMedium) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onMoveToGroup()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Select", style = MaterialTheme.typography.bodyMedium) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.CheckCircleOutline, null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onSelect()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Share", style = MaterialTheme.typography.bodyMedium) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onShare()
                                    },
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Delete",
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDelete()
                                    },
                                )
                            }
                        }
                    }
                }

                // Row 2: Single-line transcript preview or failure detail
                if (hasSnippet) {
                    Text(
                        text = recording.fullTranscript.replace('\n', ' ').trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = if (isSelectionMode) 0.dp else 12.dp),
                    )
                } else if (hasFailureDetail) {
                    Text(
                        text = recording.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = if (isSelectionMode) 0.dp else 12.dp),
                    )
                }

                // Row 3: Compact metadata footer (non-redundant timestamp, size, stereo/group/language chips)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = if (isSelectionMode) 0.dp else 12.dp, top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (showTimestamp) {
                        Text(
                            text = compactTime,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                        )
                        MetadataDot()
                    }
                    Text(
                        text = formatFileSize(recording.fileSizeBytes),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1,
                    )
                    if (recording.channelCount >= 2) {
                        Text(
                            text = "ST",
                            style = VoicePadTabularStyles.monoBadge.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = WhisperLanguages.badgeFor(recording.languageCode),
                        style = VoicePadTabularStyles.monoBadge.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    if (recording.task == UserPreferencesRepository.TASK_TRANSLATE) {
                        Text(
                            text = "→EN",
                            style = VoicePadTabularStyles.monoBadge.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                    if (showGroupChip && assignedGroup != null) {
                        GroupBadgePill(group = assignedGroup)
                    }
                    if (showStatusBadge) {
                        Spacer(modifier = Modifier.weight(1f))
                        TranscriptionStatusBadge(
                            status = recording.status,
                            progressChunk = recording.progressChunk,
                            totalChunks = recording.totalChunks,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionActionDock(
    selectedCount: Int,
    onRename: () -> Unit,
    onGroup: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val canRename = selectedCount == 1
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            TextButton(
                onClick = onRename,
                enabled = canRename,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Rename", maxLines = 1)
            }
            TextButton(
                onClick = onGroup,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Group", maxLines = 1)
            }
            TextButton(
                onClick = onShare,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Share", maxLines = 1)
            }
            TextButton(
                onClick = onDelete,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Delete",
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun RenameRecordingDialog(
    initialTitle: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by rememberSaveable(initialTitle) { mutableStateOf(initialTitle) }
    val trimmed = title.trim()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        title = {
            Text(
                text = "Rename recording",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                label = { Text("Title") },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (trimmed.isNotEmpty()) {
                            onConfirm(trimmed)
                        }
                    },
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(trimmed) },
                enabled = trimmed.isNotEmpty(),
                shape = CircleShape,
            ) {
                Text(text = "Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = CircleShape,
            ) {
                Text(text = "Cancel")
            }
        },
    )
}

@Composable
private fun InlineSearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .padding(end = 4.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search titles or transcripts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { keyboardController?.hide() },
                    ),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryNoticeBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onAction) {
                Text(text = actionLabel)
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun LibraryErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss error",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun MetadataDot() {
    Text(
        text = "·",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
    )
}

@Composable
private fun LibraryEmptyState(
    isSearchResult: Boolean,
    isGroupEmpty: Boolean,
    query: String,
    onClearAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.size(72.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = when {
                        isSearchResult -> Icons.Rounded.SearchOff
                        isGroupEmpty -> Icons.Rounded.FolderOpen
                        else -> Icons.Rounded.GraphicEq
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = when {
                isSearchResult -> "No matching notes"
                isGroupEmpty -> "Nothing in this group yet"
                else -> "Your library is quiet"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                isSearchResult -> "Nothing matched \"$query\" in your titles or transcripts."
                isGroupEmpty -> "Tap Record to save directly here, or move existing recordings into this group."
                else -> "Tap Record to start capturing immediately. Transcription runs privately on this device."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (isSearchResult || isGroupEmpty) {
            Spacer(modifier = Modifier.height(20.dp))
            Surface(
                onClick = onClearAction,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Text(
                    text = if (isSearchResult) "Clear search" else "Show all",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }
}

private fun formatCompactTimestamp(epochMs: Long, bucket: DateBucket, is24Hour: Boolean): String = when (bucket) {
    DateBucket.TODAY, DateBucket.YESTERDAY -> {
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(epochMs))
    }
    DateBucket.EARLIER ->
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epochMs))
}
