package com.voicepad.app.ui.library

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.audio.AudioImportCoordinator
import com.voicepad.app.audio.RecorderPhase
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.RecordingGroupEntity
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.ui.components.CreateOrEditGroupDialog
import com.voicepad.app.ui.components.ExpressiveSectionHeader
import com.voicepad.app.ui.components.ExpressiveTonalPill
import com.voicepad.app.ui.components.GroupBadgePill
import com.voicepad.app.ui.components.GroupPickerBottomSheet
import com.voicepad.app.ui.components.LanguageSelectorBottomSheet
import com.voicepad.app.ui.components.LiquidGlassBackdropContainer
import com.voicepad.app.ui.components.LiquidGlassCapsuleBar
import com.voicepad.app.ui.components.LiquidGlassHairline
import com.voicepad.app.ui.components.LiquidGlassIconButton
import com.voicepad.app.ui.components.LiquidGlassScrollEdge
import com.voicepad.app.ui.components.LiquidGlassVariant
import com.voicepad.app.ui.components.MorphingMiniRecorder
import com.voicepad.app.ui.components.TranscriptionStatusBadge
import com.voicepad.app.ui.components.VoicePadPredictiveBackHandler
import com.voicepad.app.ui.components.groupColorFor
import com.voicepad.app.ui.components.liquidGlass
import com.voicepad.app.ui.components.predictiveBackDismissBar
import com.voicepad.app.ui.components.rememberPredictiveBackState
import com.voicepad.app.ui.components.rememberVoicePadHaptics
import com.voicepad.app.ui.theme.LocalIsDarkTheme
import com.voicepad.app.ui.theme.LocalReducedMotion
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.ui.theme.expressiveCardContainerColor
import com.voicepad.app.ui.theme.expressiveGroupedShape
import com.voicepad.app.util.ExportUtils
import com.voicepad.app.util.TitleGenerator
import com.voicepad.app.util.formatDuration
import com.voicepad.app.util.formatFileSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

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
    val haptics = rememberVoicePadHaptics()
    val reducedMotion = LocalReducedMotion.current
    val keyboardController = LocalSoftwareKeyboardController.current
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
    val importState by viewModel.importState.collectAsStateWithLifecycle()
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
    val modeBackState = rememberPredictiveBackState()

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

    val importAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importAudioUris(uris)
        }
    }

    LaunchedEffect(importState.statusMessage, importState.errorMessage, importState.isImporting) {
        if (importState.statusMessage != null && importState.errorMessage == null && !importState.isImporting) {
            delay(4_500L)
            viewModel.clearImportMessages()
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

    VoicePadPredictiveBackHandler(
        enabled = isSelectionMode || isSearchActive,
        state = modeBackState,
        onBackCommit = {
            when {
                isSelectionMode -> viewModel.clearSelection()
                isSearchActive -> {
                    keyboardController?.hide()
                    viewModel.toggleSearch()
                }
            }
        },
    )

    val handleStartInstantRecord = {
        if (hasMicPermission) {
            showPermissionBanner = false
            viewModel.startInstantRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val handleImportAudio = {
        haptics.tap()
        runCatching {
            importAudioLauncher.launch(AudioImportCoordinator.PICKER_MIME_TYPES)
        }.onFailure {
            Toast.makeText(
                context,
                "No file picker available on this device.",
                Toast.LENGTH_SHORT,
            ).show()
        }
        Unit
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

    val librarySubtitle = when (allRecordingsCount) {
        0 -> "Offline voice studio"
        1 -> "1 recording"
        else -> "$allRecordingsCount recordings"
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topBarClearance = statusBarTop + 76.dp
    val bottomClearance = navBarBottom + if (isRecorderActive) 224.dp else 108.dp
    val isDarkTheme = LocalIsDarkTheme.current

    LiquidGlassBackdropContainer(
        modifier = modifier.fillMaxSize(),
        content = {
            when {
                !hasLoaded -> Unit

                recordings.isEmpty() -> {
                    val isSearching = isSearchActive && searchQuery.isNotBlank()
                    val isFilteredByGroup = selectedGroupFilter != GroupFilter.All
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topBarClearance),
                    ) {
                        if (!isSelectionMode && (groups.isNotEmpty() || allRecordingsCount > 0)) {
                            GroupFilterBar(
                                groups = groups,
                                groupCounts = groupCounts,
                                totalCount = allRecordingsCount,
                                selectedFilter = selectedGroupFilter,
                                onSelectFilter = {
                                    haptics.tap()
                                    viewModel.selectGroupFilter(it)
                                },
                                onAddGroup = {
                                    haptics.tap()
                                    showCreateGroupDialog = true
                                },
                                onLongPressGroup = { group ->
                                    haptics.longPress()
                                    editingGroup = group
                                },
                            )
                        }
                        if (showPermissionBanner && !hasMicPermission) {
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
                        if (session.errorMessage != null) {
                            LibraryErrorBanner(
                                message = session.errorMessage.orEmpty(),
                                onDismiss = viewModel::clearRecorderError,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }
                        if (importState.isImporting) {
                            LibraryImportBanner(
                                currentIndex = importState.currentIndex,
                                totalCount = importState.totalCount,
                                currentFileName = importState.currentFileName,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }
                        if (importState.statusMessage != null && !importState.isImporting) {
                            LibraryInfoBanner(
                                message = importState.statusMessage.orEmpty(),
                                onDismiss = viewModel::clearImportMessages,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }
                        if (importState.errorMessage != null && !importState.isImporting) {
                            LibraryErrorBanner(
                                message = importState.errorMessage.orEmpty(),
                                onDismiss = viewModel::clearImportMessages,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }
                        LibraryEmptyState(
                            isSearchResult = isSearching,
                            isGroupEmpty = !isSearching && isFilteredByGroup,
                            query = searchQuery,
                            isImporting = importState.isImporting,
                            onImportAudio = handleImportAudio,
                            onClearAction = {
                                if (isSearching) viewModel.clearSearch()
                                else viewModel.selectGroupFilter(GroupFilter.All)
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 32.dp)
                                .padding(bottom = bottomClearance),
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = topBarClearance,
                            bottom = bottomClearance,
                        ),
                    ) {
                        if (!isSelectionMode && (groups.isNotEmpty() || allRecordingsCount > 0)) {
                            item(key = "group_filter_bar") {
                                GroupFilterBar(
                                    groups = groups,
                                    groupCounts = groupCounts,
                                    totalCount = allRecordingsCount,
                                    selectedFilter = selectedGroupFilter,
                                    onSelectFilter = {
                                        haptics.tap()
                                        viewModel.selectGroupFilter(it)
                                    },
                                    onAddGroup = {
                                        haptics.tap()
                                        showCreateGroupDialog = true
                                    },
                                    onLongPressGroup = { group ->
                                        haptics.longPress()
                                        editingGroup = group
                                    },
                                )
                            }
                        }

                        if (showPermissionBanner && !hasMicPermission) {
                            item(key = "permission_banner") {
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
                        }

                        if (session.errorMessage != null) {
                            item(key = "session_error_banner") {
                                LibraryErrorBanner(
                                    message = session.errorMessage.orEmpty(),
                                    onDismiss = viewModel::clearRecorderError,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                )
                            }
                        }

                        if (importState.isImporting) {
                            item(key = "import_progress_banner") {
                                LibraryImportBanner(
                                    currentIndex = importState.currentIndex,
                                    totalCount = importState.totalCount,
                                    currentFileName = importState.currentFileName,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                )
                            }
                        }

                        if (importState.statusMessage != null && !importState.isImporting) {
                            item(key = "import_status_banner") {
                                LibraryInfoBanner(
                                    message = importState.statusMessage.orEmpty(),
                                    onDismiss = viewModel::clearImportMessages,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                )
                            }
                        }

                        if (importState.errorMessage != null && !importState.isImporting) {
                            item(key = "import_error_banner") {
                                LibraryErrorBanner(
                                    message = importState.errorMessage.orEmpty(),
                                    onDismiss = viewModel::clearImportMessages,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                )
                            }
                        }

                        groupedRecordings.forEachIndexed { groupIndex, group ->
                            item(key = "header_${group.bucket.name}") {
                                ExpressiveSectionHeader(
                                    title = group.bucket.label,
                                    modifier = Modifier.padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = if (groupIndex == 0) 8.dp else 18.dp,
                                        bottom = 2.dp,
                                    ),
                                )
                            }

                            itemsIndexed(
                                items = group.items,
                                key = { _, item -> item.id },
                            ) { itemIndex, recording ->
                                val isSelected = recording.id in selectedIds
                                RecordingGroupCard(
                                    recording = recording,
                                    assignedGroup = recording.groupId?.let { groupsById[it] },
                                    showGroupChip = selectedGroupFilter == GroupFilter.All,
                                    bucket = group.bucket,
                                    is24Hour = is24Hour,
                                    position = itemIndex,
                                    total = group.items.size,
                                    isDarkTheme = isDarkTheme,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (isSelectionMode) {
                                            haptics.tap()
                                            viewModel.toggleSelection(recording.id)
                                        } else {
                                            haptics.tap()
                                            onOpenDetail(recording.id)
                                        }
                                    },
                                    onLongClick = {
                                        haptics.longPress()
                                        viewModel.enterSelection(recording.id)
                                    },
                                    onRename = { pendingRenameRecording = recording },
                                    onMoveToGroup = { pendingGroupAssignIds = setOf(recording.id) },
                                    onSelect = { viewModel.enterSelection(recording.id) },
                                    onShare = { shareSelection(listOf(recording)) },
                                    onDelete = { pendingDeleteIds = setOf(recording.id) },
                                )
                            }
                        }
                    }
                }
            }
        },
        overlay = {
            // Top scroll edge dissolve beneath floating Liquid Glass chrome
            LiquidGlassScrollEdge(
                isTop = true,
                height = statusBarTop + 88.dp,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            // Floating Liquid Glass top navigation chrome
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                if (isSelectionMode || isSearchActive) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .predictiveBackDismissBar(
                                state = modeBackState,
                                maxShrink = 0.03f,
                                maxShiftDp = 16.dp,
                                maxFade = 0.35f,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LiquidGlassIconButton(
                            onClick = {
                                haptics.tap()
                                if (isSelectionMode) viewModel.clearSelection()
                                else viewModel.toggleSearch()
                            },
                            contentDescription = if (isSelectionMode) "Exit selection" else "Close search",
                        ) {
                            Icon(
                                imageVector = if (isSelectionMode) {
                                    Icons.Rounded.Close
                                } else {
                                    Icons.AutoMirrored.Rounded.ArrowBack
                                },
                                contentDescription = null,
                            )
                        }

                        if (isSelectionMode) {
                            LiquidGlassCapsuleBar(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                contentPadding = PaddingValues(horizontal = 18.dp),
                            ) {
                                Text(
                                    text = "${selectedIds.size} selected",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            LiquidGlassIconButton(
                                onClick = {
                                    haptics.tap()
                                    if (allSelected) {
                                        viewModel.clearSelection()
                                    } else {
                                        viewModel.selectAll(recordings.map { it.id })
                                    }
                                },
                                contentDescription = if (allSelected) "Deselect all" else "Select all",
                            ) {
                                Icon(
                                    imageVector = if (allSelected) {
                                        Icons.Rounded.Deselect
                                    } else {
                                        Icons.Rounded.SelectAll
                                    },
                                    contentDescription = null,
                                )
                            }
                        } else {
                            InlineSearchPill(
                                query = searchQuery,
                                onQueryChange = viewModel::updateSearchQuery,
                                onClear = viewModel::clearSearch,
                                modifier = Modifier.weight(1f),
                            )
                            LiquidGlassIconButton(
                                onClick = {
                                    haptics.tap()
                                    onOpenSettings()
                                },
                                contentDescription = "Settings",
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp, end = 12.dp),
                        ) {
                            Text(
                                text = "VoicePad",
                                style = MaterialTheme.typography.headlineMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Text(
                                text = librarySubtitle,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        // Single monochromatic grouped Liquid Glass capsule
                        LiquidGlassCapsuleBar(
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
                        ) {
                            IconButton(
                                onClick = handleImportAudio,
                                enabled = !importState.isImporting,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.UploadFile,
                                    contentDescription = "Import audio",
                                    tint = if (importState.isImporting) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptics.tap()
                                    viewModel.toggleSearch()
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Search recordings",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptics.tap()
                                    onOpenSettings()
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Bottom scroll edge dissolve beneath floating Record / mini-recorder / selection bar
            LiquidGlassScrollEdge(
                isTop = false,
                height = navBarBottom + if (isRecorderActive) 156.dp else 96.dp,
                modifier = Modifier.align(Alignment.BottomCenter),
            )

            // Floating bottom layer: Liquid Glass Selection Toolbar OR Morphing Mini-Recorder Popup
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
                    SelectionFloatingToolbar(
                        selectedCount = selectedIds.size,
                        onRename = {
                            if (selectedItems.size == 1) {
                                haptics.tap()
                                pendingRenameRecording = selectedItems.first()
                            }
                        },
                        onGroup = {
                            haptics.tap()
                            pendingGroupAssignIds = selectedIds.toSet()
                        },
                        onRetranscribe = {
                            haptics.tap()
                            val count = selectedItems.size
                            viewModel.retranscribeRecordings(context, selectedItems)
                            Toast.makeText(
                                context,
                                if (count == 1) {
                                    "Queued recording for offline re-transcription"
                                } else {
                                    "Queued $count recordings for offline re-transcription"
                                },
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onShare = {
                            haptics.tap()
                            shareSelection(selectedItems)
                        },
                        onDelete = {
                            haptics.reject()
                            pendingDeleteIds = selectedIds.toSet()
                        },
                        modifier = Modifier.predictiveBackDismissBar(
                            state = modeBackState,
                            maxShrink = 0.06f,
                            maxShiftDp = 12.dp,
                            slideDownDp = 28.dp,
                            maxFade = 0.45f,
                        ),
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
        },
    )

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
                        haptics.reject()
                        pendingDeleteIds = null
                        viewModel.deleteRecordings(idsToDelete)
                    },
                ) {
                    Text(
                        text = if (idsToDelete.size == 1) "Delete" else "Delete all",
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
    val isDark = LocalIsDarkTheme.current
    val ungroupedCount = groupCounts[LibraryViewModel.UNGROUPED_COUNT_KEY] ?: 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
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
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 40.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "New group",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                if (groups.isEmpty()) {
                    Text(
                        text = "Group",
                        style = MaterialTheme.typography.labelLarge,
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
    dotColor: Color?,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    // 48dp minimum touch target wrapping a clean borderless tonal chip
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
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
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecordingGroupCard(
    recording: RecordingEntity,
    assignedGroup: RecordingGroupEntity?,
    showGroupChip: Boolean,
    bucket: DateBucket,
    is24Hour: Boolean,
    position: Int,
    total: Int,
    isDarkTheme: Boolean,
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
    val reducedMotion = LocalReducedMotion.current

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            expressiveCardContainerColor()
        },
        animationSpec = tween(if (reducedMotion) 0 else 160),
        label = "card_container",
    )

    val isFallbackClockTitle = remember(recording.title) {
        TitleGenerator.isFallbackClockTitle(recording.title)
    }
    val compactTime = remember(recording.createdAtEpochMs, bucket, is24Hour) {
        formatCompactTimestamp(recording.createdAtEpochMs, bucket, is24Hour)
    }
    val showTimestamp = !isFallbackClockTitle || bucket == DateBucket.EARLIER
    val hasSnippet = (recording.status == TranscriptionStatus.COMPLETED || recording.status == TranscriptionStatus.TRANSCRIBING) &&
        recording.fullTranscript.isNotBlank()
    val hasFailureDetail = recording.status == TranscriptionStatus.FAILED &&
        !recording.errorMessage.isNullOrBlank()
    val showStatusBadge = recording.status != TranscriptionStatus.COMPLETED

    val cardShape = expressiveGroupedShape(position = position, total = total)
    val outerHairlineModifier = if (isDarkTheme && total == 1) {
        Modifier.border(0.5.dp, Color.White.copy(alpha = 0.08f), cardShape)
    } else {
        Modifier
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(cardShape)
            .then(outerHairlineModifier)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        shape = cardShape,
        color = containerColor,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = if (isSelectionMode) 16.dp else 4.dp,
                        top = 12.dp,
                        bottom = 12.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AnimatedVisibility(
                    visible = isSelectionMode,
                    enter = scaleIn(tween(if (reducedMotion) 0 else 150)) + fadeIn(tween(if (reducedMotion) 0 else 120)),
                    exit = scaleOut(tween(if (reducedMotion) 0 else 120)) + fadeOut(tween(if (reducedMotion) 0 else 100)),
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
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
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // Row 1: Smart title + tabular duration + 48dp overflow button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = recording.title,
                            style = MaterialTheme.typography.titleMedium,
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
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "More options",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 6.dp,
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
                                    LiquidGlassHairline()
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
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = if (isSelectionMode) 0.dp else 12.dp),
                        )
                    } else if (hasFailureDetail) {
                        Text(
                            text = recording.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = if (isSelectionMode) 0.dp else 12.dp),
                        )
                    }

                    // Row 3: Calm metadata footer (timestamp, size, stereo/language/group chips)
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
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                maxLines = 1,
                            )
                            MetadataDot()
                        }
                        Text(
                            text = formatFileSize(recording.fileSizeBytes),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                        )
                        if (recording.channelCount >= 2) {
                            ExpressiveTonalPill(
                                text = "Stereo",
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        ExpressiveTonalPill(
                            text = WhisperLanguages.badgeFor(recording.languageCode),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (recording.task == UserPreferencesRepository.TASK_TRANSLATE) {
                            ExpressiveTonalPill(
                                text = "→ EN",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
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
            if (position < total - 1) {
                LiquidGlassHairline(startInset = if (isSelectionMode) 52.dp else 16.dp)
            }
        }
    }
}

@Composable
private fun SelectionFloatingToolbar(
    selectedCount: Int,
    onRename: () -> Unit,
    onGroup: () -> Unit,
    onRetranscribe: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canRename = selectedCount == 1
    LiquidGlassCapsuleBar(
        modifier = modifier,
        elevation = 8.dp,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    ) {
        IconButton(
            onClick = onRename,
            enabled = canRename,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Rename",
                tint = if (canRename) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                },
            )
        }
        IconButton(
            onClick = onGroup,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = "Move to group",
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        IconButton(
            onClick = onRetranscribe,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Re-transcribe",
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        IconButton(
            onClick = onShare,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = "Share",
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete",
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun RenameRecordingDialog(
    initialTitle: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberVoicePadHaptics()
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
                            haptics.primaryAction()
                            onConfirm(trimmed)
                        }
                    },
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    haptics.primaryAction()
                    onConfirm(trimmed)
                },
                enabled = trimmed.isNotEmpty(),
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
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

    LiquidGlassCapsuleBar(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        elevation = 3.dp,
        contentPadding = PaddingValues(start = 18.dp, end = 4.dp),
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
                    modifier = Modifier.size(48.dp),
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
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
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
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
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
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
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
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss error",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun LibraryImportBanner(
    currentIndex: Int,
    totalCount: Int,
    currentFileName: String?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (totalCount <= 1) {
                        "Importing audio…"
                    } else {
                        "Importing $currentIndex of $totalCount…"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                if (!currentFileName.isNullOrBlank()) {
                    Text(
                        text = currentFileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryInfoBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss message",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp),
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
    isImporting: Boolean,
    onImportAudio: () -> Unit,
    onClearAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(MaterialShapes.Cookie7Sided.toShape())
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = when {
                    isSearchResult -> Icons.Rounded.SearchOff
                    isGroupEmpty -> Icons.Rounded.FolderOpen
                    else -> Icons.Rounded.GraphicEq
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(34.dp),
            )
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
                isGroupEmpty -> "Tap Record or import audio files to save directly into this group."
                else -> "Tap Record to start capturing, or import audio files to transcribe privately on this device."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        when {
            isSearchResult -> {
                FilledTonalButton(
                    onClick = onClearAction,
                    shape = CircleShape,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(
                        text = "Clear search",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            isGroupEmpty -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = onImportAudio,
                        enabled = !isImporting,
                        shape = CircleShape,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Import audio",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    TextButton(
                        onClick = onClearAction,
                        shape = CircleShape,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(
                            text = "Show all",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            else -> {
                FilledTonalButton(
                    onClick = onImportAudio,
                    enabled = !isImporting,
                    shape = CircleShape,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Import audio",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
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
