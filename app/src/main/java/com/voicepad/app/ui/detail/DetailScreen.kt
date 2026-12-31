package com.voicepad.app.ui.detail

import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.RecordingGroupEntity
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.ui.components.BreathingTranscriptionCard
import com.voicepad.app.ui.components.CreateOrEditGroupDialog
import com.voicepad.app.ui.components.FileSizePill
import com.voicepad.app.ui.components.FloatingPlaybackBar
import com.voicepad.app.ui.components.GroupBadgePill
import com.voicepad.app.ui.components.GroupPickerBottomSheet
import com.voicepad.app.ui.components.LanguageBadge
import com.voicepad.app.ui.components.LanguageSelectorBottomSheet
import com.voicepad.app.ui.components.MiniWaveformPreview
import com.voicepad.app.ui.components.TranscriptionStatusBadge
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.util.ExportUtils
import com.voicepad.app.util.WordTimingEstimator
import com.voicepad.app.util.formatDuration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showGroupSheet by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var pendingRenameSpeaker by remember { mutableStateOf<String?>(null) }
    var pendingRetranscribe by remember { mutableStateOf<Pair<String, String>?>(null) }

    val latestRecording by rememberUpdatedState(uiState.recording)
    val latestSegments by rememberUpdatedState(uiState.segments)

    val exportTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val targetUri = uri ?: return@rememberLauncherForActivityResult
        val recording = latestRecording ?: return@rememberLauncherForActivityResult
        val segmentsSnapshot = latestSegments
        coroutineScope.launch {
            val formatted = withContext(Dispatchers.Default) {
                ExportUtils.formatExportTxt(recording, segmentsSnapshot)
            }
            val result = withContext(Dispatchers.IO) {
                ExportUtils.writeTxtToUri(context, targetUri, formatted)
            }
            result
                .onSuccess { viewModel.postMessage("Exported transcript as .txt") }
                .onFailure { error ->
                    viewModel.postMessage(error.localizedMessage ?: "Failed to export transcript")
                }
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearMessage()
    }

    val recording = uiState.recording
    val assignedGroup = remember(recording?.groupId, uiState.groups) {
        recording?.groupId?.let { id -> uiState.groups.firstOrNull { it.id == id } }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.isEditingTranscript) "Editing transcript" else "Transcript",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                actions = {
                    if (recording != null) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete recording",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    titleContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        LinearWavyProgressIndicator(
                            modifier = Modifier.width(120.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }

                recording == null -> {
                    NotFoundState(
                        onNavigateBack = onNavigateBack,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                else -> {
                    val isCurrentRecordingLoaded =
                        uiState.playback.loadedRecordingId == recording.id
                    val displayedPositionMs =
                        if (isCurrentRecordingLoaded) uiState.playback.positionMs else 0L
                    val displayedDurationMs =
                        if (isCurrentRecordingLoaded && uiState.playback.durationMs > 0L) {
                            uiState.playback.durationMs
                        } else {
                            recording.durationMs
                        }
                    val isCurrentlyPlaying =
                        isCurrentRecordingLoaded && uiState.playback.isPlaying
                    val canEditTranscript =
                        recording.status == TranscriptionStatus.COMPLETED &&
                            (uiState.segments.isNotEmpty() || recording.fullTranscript.isNotBlank())
                    val hasTranscriptText = recording.fullTranscript.isNotBlank() ||
                        uiState.segments.any { it.text.isNotBlank() }

                    val scrollState = rememberScrollState()

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .imePadding(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .navigationBarsPadding()
                                .padding(top = 8.dp, bottom = 148.dp),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                                TitleSection(
                                    title = recording.title,
                                    isEditing = uiState.isEditingTitle,
                                    onStartEditing = viewModel::startEditingTitle,
                                    onCommit = viewModel::commitTitle,
                                    onCancel = viewModel::cancelEditingTitle,
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                MetadataRow(
                                    recording = recording,
                                    assignedGroup = assignedGroup,
                                    onClickGroup = { showGroupSheet = true },
                                )

                                if (uiState.waveformPeaks.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(18.dp))
                                    MiniWaveformPreview(
                                        peaks = uiState.waveformPeaks,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(34.dp),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            val recordingCodec = AudioCodec.fromFilePath(recording.filePath)
                            ActionChipRow(
                                shareLabel = "Share .${recordingCodec.fileExtension}",
                                canCopy = hasTranscriptText,
                                canExport = hasTranscriptText,
                                canEdit = canEditTranscript,
                                isEditing = uiState.isEditingTranscript,
                                onCopy = {
                                    val copyText = recording.fullTranscript.ifBlank {
                                        uiState.segments
                                            .map { it.text.trim() }
                                            .filter { it.isNotEmpty() }
                                            .joinToString("\n\n")
                                    }
                                    ExportUtils.copyTranscriptToClipboard(
                                        context = context,
                                        label = recording.title,
                                        text = copyText,
                                    )
                                    viewModel.postMessage("Transcript copied")
                                },
                                onExportTxt = {
                                    exportTxtLauncher.launch(
                                        ExportUtils.defaultExportTxtFileName(recording.title),
                                    )
                                },
                                onShareAudio = {
                                    ExportUtils.shareAudio(context, recording)
                                        .onFailure { error ->
                                            viewModel.postMessage(
                                                error.localizedMessage ?: "Unable to share audio file",
                                            )
                                        }
                                },
                                onRetranscribe = { showLanguageSheet = true },
                                onToggleEdit = {
                                    if (uiState.isEditingTranscript) {
                                        viewModel.saveEditedTranscript()
                                    } else {
                                        viewModel.startEditingTranscript()
                                    }
                                },
                            )

                            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                                Spacer(modifier = Modifier.height(20.dp))

                                HorizontalDivider(
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )

                                Spacer(modifier = Modifier.height(24.dp))

                                when (recording.status) {
                                    TranscriptionStatus.QUEUED -> {
                                        BreathingTranscriptionCard(
                                            isQueued = true,
                                            progressChunk = 0,
                                            totalChunks = 0,
                                            hasRevealedChunks = false,
                                        )
                                    }

                                    TranscriptionStatus.TRANSCRIBING -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                            if (uiState.segments.isNotEmpty()) {
                                                TranscriptReaderSection(
                                                    segments = uiState.segments,
                                                    fullTranscript = recording.fullTranscript,
                                                    durationMs = displayedDurationMs,
                                                    positionMs = displayedPositionMs,
                                                    isPlaying = isCurrentlyPlaying,
                                                    scrollState = scrollState,
                                                    onSeekTo = viewModel::seekTo,
                                                    onRetranscribe = { showLanguageSheet = true },
                                                    onRenameSpeaker = { oldLabel -> pendingRenameSpeaker = oldLabel },
                                                )
                                            }
                                            BreathingTranscriptionCard(
                                                isQueued = false,
                                                progressChunk = recording.progressChunk,
                                                totalChunks = recording.totalChunks,
                                                hasRevealedChunks = uiState.segments.isNotEmpty(),
                                            )
                                        }
                                    }

                                    TranscriptionStatus.FAILED -> FailedStatusCard(
                                        errorMessage = recording.errorMessage,
                                        onRetry = viewModel::retryTranscription,
                                    )

                                    TranscriptionStatus.COMPLETED -> {
                                        if (uiState.isEditingTranscript) {
                                            TranscriptEditorSection(
                                                segments = uiState.segments,
                                                editedTexts = uiState.editedSegmentTexts,
                                                onTextChange = viewModel::updateEditedSegmentText,
                                                onSave = viewModel::saveEditedTranscript,
                                                onCancel = viewModel::cancelEditingTranscript,
                                            )
                                        } else {
                                            TranscriptReaderSection(
                                                segments = uiState.segments,
                                                fullTranscript = recording.fullTranscript,
                                                durationMs = displayedDurationMs,
                                                positionMs = displayedPositionMs,
                                                isPlaying = isCurrentlyPlaying,
                                                scrollState = scrollState,
                                                onSeekTo = viewModel::seekTo,
                                                onRetranscribe = { showLanguageSheet = true },
                                                onRenameSpeaker = { oldLabel -> pendingRenameSpeaker = oldLabel },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Soft background feathering beneath the floating playback bar.
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(116.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                                        MaterialTheme.colorScheme.background,
                                    ),
                                ),
                            ),
                    )

                    // Floating playback dock pinned cleanly above navigation bar.
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val playbackError = uiState.playback.errorMessage
                        if (playbackError != null) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                                ),
                                shadowElevation = 0.dp,
                                tonalElevation = 0.dp,
                            ) {
                                Text(
                                    text = playbackError,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }

                        FloatingPlaybackBar(
                            isPlaying = isCurrentlyPlaying,
                            positionMs = displayedPositionMs,
                            durationMs = displayedDurationMs,
                            playbackSpeed = uiState.playback.playbackSpeed,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSeekTo = viewModel::seekTo,
                            onCycleSpeed = viewModel::cycleSpeed,
                            enabled = isCurrentRecordingLoaded && uiState.playback.errorMessage == null,
                            modifier = Modifier.widthIn(max = 640.dp),
                        )
                    }
                }
            }

            // Snackbar floats above the playback dock (and above the keyboard when typing).
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = if (recording != null) 96.dp else 16.dp),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                )
            }
        }
    }

    if (showDeleteDialog && recording != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = "Delete recording?",
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = "This permanently removes \"${recording.title}\" and its transcript from this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteRecording(onDeleted = onNavigateBack)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(text = "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(text = "Cancel")
                }
            },
        )
    }

    if (showGroupSheet && recording != null) {
        GroupPickerBottomSheet(
            groups = uiState.groups,
            currentGroupId = recording.groupId,
            onSelectGroup = { groupId ->
                showGroupSheet = false
                viewModel.assignGroup(groupId)
            },
            onRequestCreateGroup = {
                showGroupSheet = false
                showCreateGroupDialog = true
            },
            onDismiss = { showGroupSheet = false },
        )
    }

    if (showCreateGroupDialog) {
        CreateOrEditGroupDialog(
            onConfirm = { name, colorKey, iconKey ->
                showCreateGroupDialog = false
                viewModel.createGroupAndAssign(name, colorKey, iconKey)
            },
            onDismiss = { showCreateGroupDialog = false },
        )
    }

    pendingRenameSpeaker?.let { oldLabel ->
        RenameSpeakerDialog(
            currentLabel = oldLabel,
            onConfirm = { newLabel ->
                pendingRenameSpeaker = null
                viewModel.renameSpeaker(oldLabel, newLabel)
            },
            onDismiss = { pendingRenameSpeaker = null },
        )
    }

    if (showLanguageSheet && recording != null) {
        LanguageSelectorBottomSheet(
            selectedLanguageCode = recording.languageCode,
            selectedTask = recording.task,
            onSelect = { languageCode, task ->
                showLanguageSheet = false
                if (recording.isTranscriptEdited) {
                    pendingRetranscribe = languageCode to task
                } else {
                    viewModel.retranscribe(languageCode, task)
                }
            },
            onDismiss = { showLanguageSheet = false },
            showTaskToggle = true,
        )
    }

    val confirmTarget = pendingRetranscribe
    if (confirmTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingRetranscribe = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = "Overwrite manual edits?",
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = "Re-transcribing will replace your edited transcript with a fresh offline transcription.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val (languageCode, task) = confirmTarget
                        pendingRetranscribe = null
                        viewModel.retranscribe(languageCode, task)
                    },
                ) {
                    Text(text = "Re-transcribe")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRetranscribe = null }) {
                    Text(text = "Cancel")
                }
            },
        )
    }
}

@Composable
private fun TitleSection(
    title: String,
    isEditing: Boolean,
    onStartEditing: () -> Unit,
    onCommit: (String) -> Unit,
    onCancel: () -> Unit,
) {
    if (isEditing) {
        var fieldValue by remember(title) {
            mutableStateOf(
                TextFieldValue(
                    text = title,
                    selection = TextRange(title.length),
                ),
            )
        }
        val focusRequester = remember { FocusRequester() }

        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = fieldValue,
                onValueChange = { fieldValue = it },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                singleLine = false,
                maxLines = 2,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onCommit(fieldValue.text) },
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                ),
            )
            IconButton(
                onClick = { onCommit(fieldValue.text) },
                enabled = fieldValue.text.isNotBlank(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Save title",
                    tint = if (fieldValue.text.isNotBlank()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    },
                )
            }
            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cancel editing title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Edit title",
                    onClick = onStartEditing,
                )
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title.ifBlank { "Untitled recording" },
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Edit title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetadataRow(
    recording: RecordingEntity,
    assignedGroup: RecordingGroupEntity?,
    onClickGroup: () -> Unit,
) {
    val context = LocalContext.current
    val formattedDate = remember(recording.createdAtEpochMs) {
        val pattern = if (DateFormat.is24HourFormat(context)) {
            "MMM d, yyyy · HH:mm"
        } else {
            "MMM d, yyyy · h:mm a"
        }
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(recording.createdAtEpochMs))
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "·",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
            Text(
                text = formatDuration(recording.durationMs),
                style = VoicePadTabularStyles.scrubberTime,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            val recordingCodec = remember(recording.filePath) {
                AudioCodec.fromFilePath(recording.filePath)
            }
            FileSizePill(bytes = recording.fileSizeBytes)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Text(
                    text = ".${recordingCodec.fileExtension.uppercase(Locale.ROOT)}",
                    style = VoicePadTabularStyles.monoBadge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            if (recording.channelCount >= 2) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = "STEREO",
                        style = VoicePadTabularStyles.monoBadge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            LanguageBadge(languageCode = recording.languageCode)
            if (assignedGroup != null) {
                GroupBadgePill(
                    group = assignedGroup,
                    onClick = onClickGroup,
                )
            } else {
                Surface(
                    onClick = onClickGroup,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "+ Group",
                            style = VoicePadTabularStyles.monoBadge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (recording.task.equals("translate", ignoreCase = true)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "Translate",
                            style = VoicePadTabularStyles.monoBadge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
            TranscriptionStatusBadge(
                status = recording.status,
                progressChunk = recording.progressChunk,
                totalChunks = recording.totalChunks,
            )
            if (recording.isTranscriptEdited) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = "Edited",
                        style = VoicePadTabularStyles.monoBadge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionChipRow(
    shareLabel: String,
    canCopy: Boolean,
    canExport: Boolean,
    canEdit: Boolean,
    isEditing: Boolean,
    onCopy: () -> Unit,
    onExportTxt: () -> Unit,
    onShareAudio: () -> Unit,
    onRetranscribe: () -> Unit,
    onToggleEdit: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(modifier = Modifier.width(16.dp))
        ActionPill(
            label = "Copy",
            icon = Icons.Rounded.ContentCopy,
            enabled = canCopy,
            onClick = onCopy,
        )
        ActionPill(
            label = "Export .txt",
            icon = Icons.Rounded.FileDownload,
            enabled = canExport,
            onClick = onExportTxt,
        )
        ActionPill(
            label = shareLabel,
            icon = Icons.Rounded.Share,
            enabled = true,
            onClick = onShareAudio,
        )
        ActionPill(
            label = "Re-transcribe",
            icon = Icons.Rounded.Refresh,
            enabled = true,
            onClick = onRetranscribe,
        )
        if (canEdit) {
            ActionPill(
                label = if (isEditing) "Save" else "Edit",
                icon = if (isEditing) Icons.Rounded.Check else Icons.Rounded.Edit,
                enabled = true,
                highlighted = isEditing,
                onClick = onToggleEdit,
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
    }
}

@Composable
private fun ActionPill(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    val containerColor = when {
        highlighted -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
        highlighted -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        highlighted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FailedStatusCard(
    errorMessage: String?,
    onRetry: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Transcription failed",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Text(
                text = errorMessage?.takeIf { it.isNotBlank() }
                    ?: "Something went wrong while transcribing this recording.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = onRetry,
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp,
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Retry Transcription",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun TranscriptReaderSection(
    segments: List<TranscriptSegment>,
    fullTranscript: String,
    durationMs: Long,
    positionMs: Long,
    isPlaying: Boolean,
    scrollState: ScrollState,
    onSeekTo: (Long) -> Unit,
    onRetranscribe: () -> Unit,
    onRenameSpeaker: (String) -> Unit = {},
) {
    val displaySegments = remember(segments, fullTranscript, durationMs) {
        when {
            segments.isNotEmpty() -> segments
            fullTranscript.isNotBlank() -> listOf(
                TranscriptSegment(
                    startMs = 0L,
                    endMs = durationMs.coerceAtLeast(0L),
                    text = fullTranscript.trim(),
                ),
            )
            else -> emptyList()
        }
    }

    if (displaySegments.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "No speech detected in this recording.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "If this clip contains quiet or mixed-language speech, try re-transcribing with a specific language.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            ActionPill(
                label = "Re-transcribe",
                icon = Icons.Rounded.Refresh,
                enabled = true,
                onClick = onRetranscribe,
            )
        }
        return
    }

    val activeIndex = remember(displaySegments, positionMs, isPlaying) {
        if (!isPlaying && positionMs <= 0L) {
            -1
        } else {
            val match = displaySegments.indexOfFirst { segment ->
                positionMs >= segment.startMs && positionMs < segment.endMs
            }
            if (match >= 0) {
                match
            } else {
                displaySegments.indexOfLast { segment -> positionMs >= segment.startMs }
            }
        }
    }

    val speakerOrder = remember(displaySegments) {
        val map = LinkedHashMap<String, Int>()
        displaySegments.forEach { seg ->
            val label = seg.speakerLabel?.trim().orEmpty()
            if (label.isNotEmpty() && label !in map) {
                map[label] = map.size
            }
        }
        map
    }

    var sectionTopY by remember { mutableIntStateOf(0) }
    val segmentOffsets = remember { mutableStateMapOf<Int, Int>() }
    val scrollAnchorPx = with(LocalDensity.current) { 96.dp.roundToPx() }

    LaunchedEffect(activeIndex, isPlaying) {
        if (!isPlaying || activeIndex < 0 || scrollState.isScrollInProgress) return@LaunchedEffect
        val segOffset = segmentOffsets[activeIndex] ?: return@LaunchedEffect
        val targetScroll = (sectionTopY + segOffset - scrollAnchorPx).coerceAtLeast(0)
        scrollState.animateScrollTo(targetScroll, animationSpec = tween(durationMillis = 320))
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainerColor = MaterialTheme.colorScheme.onPrimaryContainer
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val upcomingWordColor = onSurfaceColor.copy(alpha = 0.52f)
    val upcomingSegmentColor = onSurfaceColor.copy(alpha = 0.72f)
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val isDark = MaterialTheme.colorScheme.surface.red < 0.3f && MaterialTheme.colorScheme.surface.green < 0.3f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                sectionTopY = coords.positionInParent().y.toInt()
            },
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        displaySegments.forEachIndexed { index, segment ->
            val isActive = index == activeIndex
            val trimmedText = remember(segment.text) { segment.text.trim() }
            val timedWords = remember(segment) {
                WordTimingEstimator.resolveTimedWords(segment)
            }
            val activeWordIdx = if (isActive) {
                WordTimingEstimator.activeWordIndex(timedWords, positionMs)
            } else {
                -1
            }

            val currentSpeaker = segment.speakerLabel?.trim()?.takeIf { it.isNotEmpty() }
            val prevSpeaker = displaySegments.getOrNull(index - 1)
                ?.speakerLabel?.trim()?.takeIf { it.isNotEmpty() }
            val showSpeakerPill = currentSpeaker != null && currentSpeaker != prevSpeaker

            val pillFill by animateColorAsState(
                targetValue = if (isActive) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                animationSpec = tween(durationMillis = 180),
                label = "segment_pill_fill",
            )
            val pillText by animateColorAsState(
                targetValue = if (isActive) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = tween(durationMillis = 180),
                label = "segment_pill_text",
            )
            val pillBorder by animateColorAsState(
                targetValue = if (isActive) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                animationSpec = tween(durationMillis = 180),
                label = "segment_pill_border",
            )
            val accentBarColor by animateColorAsState(
                targetValue = if (isActive) primaryColor else Color.Transparent,
                animationSpec = tween(durationMillis = 200),
                label = "segment_accent_bar",
            )

            val annotatedText = remember(
                trimmedText,
                timedWords,
                isActive,
                activeWordIdx,
                isPlaying,
                activeIndex,
                index,
                onSurfaceColor,
                onPrimaryContainerColor,
                primaryContainerColor,
                upcomingWordColor,
                upcomingSegmentColor,
            ) {
                buildAnnotatedString {
                    append(trimmedText)
                    if (isActive && activeWordIdx >= 0 && timedWords.isNotEmpty()) {
                        timedWords.forEachIndexed { wIdx, word ->
                            val style = when {
                                wIdx < activeWordIdx -> SpanStyle(color = onSurfaceColor)
                                wIdx == activeWordIdx -> SpanStyle(
                                    color = onPrimaryContainerColor,
                                    background = primaryContainerColor,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                else -> SpanStyle(color = upcomingWordColor)
                            }
                            addStyle(style, word.startIndex, word.endIndex)
                        }
                    } else if (isPlaying && activeIndex >= 0 && index > activeIndex) {
                        addStyle(SpanStyle(color = upcomingSegmentColor), 0, trimmedText.length)
                    } else {
                        addStyle(SpanStyle(color = onSurfaceColor), 0, trimmedText.length)
                    }
                }
            }

            var textLayoutResult by remember(trimmedText) { mutableStateOf<TextLayoutResult?>(null) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        segmentOffsets[index] = coords.positionInParent().y.toInt()
                    },
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp, bottom = 2.dp)
                        .width(3.dp)
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(accentBarColor),
                )
                Spacer(modifier = Modifier.width(10.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (showSpeakerPill) {
                            val speakerIdx = speakerOrder[currentSpeaker] ?: 0
                            val speakerAccent = speakerAccentColor(speakerIdx, isDark)
                            Surface(
                                onClick = { onRenameSpeaker(currentSpeaker) },
                                shape = CircleShape,
                                color = speakerAccent.copy(alpha = if (isDark) 0.22f else 0.14f),
                                border = BorderStroke(1.dp, speakerAccent.copy(alpha = 0.36f)),
                                shadowElevation = 0.dp,
                                tonalElevation = 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RecordVoiceOver,
                                        contentDescription = "Rename $currentSpeaker",
                                        tint = speakerAccent,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = currentSpeaker,
                                        style = VoicePadTabularStyles.monoBadge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = { onSeekTo(segment.startMs) },
                            shape = CircleShape,
                            color = pillFill,
                            border = BorderStroke(1.dp, pillBorder),
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                        ) {
                            Text(
                                text = formatDuration(segment.startMs),
                                style = VoicePadTabularStyles.monoBadge,
                                color = pillText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }

                        if (segment.languageCode.isNotBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isActive) {
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                                shadowElevation = 0.dp,
                                tonalElevation = 0.dp,
                            ) {
                                Text(
                                    text = WhisperLanguages.badgeFor(segment.languageCode),
                                    style = VoicePadTabularStyles.monoBadge,
                                    color = if (isActive) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    SelectionContainer {
                        Text(
                            text = annotatedText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = onSurfaceColor,
                            onTextLayout = { layout -> textLayoutResult = layout },
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(timedWords, touchSlop) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                                        val distance = (up.position - down.position).getDistance()
                                        if (distance <= touchSlop) {
                                            val layout = textLayoutResult ?: return@awaitEachGesture
                                            val charOffset = layout.getOffsetForPosition(up.position)
                                            val matchedWord = timedWords.firstOrNull {
                                                charOffset in it.startIndex..it.endIndex
                                            } ?: timedWords.minByOrNull {
                                                kotlin.math.abs(it.startIndex - charOffset)
                                            }
                                            if (matchedWord != null) {
                                                onSeekTo(matchedWord.startMs)
                                            }
                                        }
                                    }
                                },
                        )
                    }
                }
            }
        }
    }
}

private fun speakerAccentColor(speakerIndex: Int, isDark: Boolean): Color {
    val lightPalette = listOf(
        Color(0xFFB55433),
        Color(0xFF2E6F73),
        Color(0xFF5D5AA8),
        Color(0xFF3E7A48),
        Color(0xFF8C5B2E),
        Color(0xFF9A3E63),
    )
    val darkPalette = listOf(
        Color(0xFFE8A489),
        Color(0xFF83C8CC),
        Color(0xFFB5B2F0),
        Color(0xFF8FCF98),
        Color(0xFFDFB183),
        Color(0xFFE699B8),
    )
    val palette = if (isDark) darkPalette else lightPalette
    return palette[speakerIndex.coerceAtLeast(0) % palette.size]
}

@Composable
private fun RenameSpeakerDialog(
    currentLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember(currentLabel) {
        mutableStateOf(
            TextFieldValue(
                text = currentLabel,
                selection = TextRange(currentLabel.length),
            ),
        )
    }
    val trimmed = input.text.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        title = {
            Text(
                text = "Rename speaker",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.text.length <= 28) input = it },
                label = { Text("Speaker name") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (trimmed.isNotEmpty()) onConfirm(trimmed)
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { if (trimmed.isNotEmpty()) onConfirm(trimmed) },
                enabled = trimmed.isNotEmpty(),
                shape = CircleShape,
            ) {
                Text(text = "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        },
    )
}

@Composable
private fun TranscriptEditorSection(
    segments: List<TranscriptSegment>,
    editedTexts: List<String>,
    onTextChange: (Int, String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Tap any paragraph to adjust text.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCancel) {
                    Text(text = "Cancel")
                }
                Button(
                    onClick = onSave,
                    shape = CircleShape,
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Save Changes",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        segments.forEachIndexed { index, segment ->
            val textValue = editedTexts.getOrNull(index) ?: segment.text
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = formatDuration(segment.startMs),
                        style = VoicePadTabularStyles.monoBadge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                OutlinedTextField(
                    value = textValue,
                    onValueChange = { onTextChange(index, it) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onCancel) {
                Text(text = "Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onSave,
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp,
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "Save Changes",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun NotFoundState(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Recording not found",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "It may have been deleted from this device.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onNavigateBack,
            shape = CircleShape,
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 0.dp,
                pressedElevation = 0.dp,
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(
                text = "Go back",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
