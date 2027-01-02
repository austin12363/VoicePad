package com.voicepad.app.ui.detail

import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.RecordingGroupEntity
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.ui.components.BreathingTranscriptionCard
import com.voicepad.app.ui.components.CreateOrEditGroupDialog
import com.voicepad.app.ui.components.ExpressiveTonalPill
import com.voicepad.app.ui.components.FloatingPlaybackBar
import com.voicepad.app.ui.components.GroupBadgePill
import com.voicepad.app.ui.components.GroupPickerBottomSheet
import com.voicepad.app.ui.components.LanguageBadge
import com.voicepad.app.ui.components.LanguageSelectorBottomSheet
import com.voicepad.app.ui.components.LiquidGlassBackdropContainer
import com.voicepad.app.ui.components.LiquidGlassCapsuleBar
import com.voicepad.app.ui.components.LiquidGlassHairline
import com.voicepad.app.ui.components.LiquidGlassIconButton
import com.voicepad.app.ui.components.LiquidGlassScrollEdge
import com.voicepad.app.ui.components.LiquidGlassVariant
import com.voicepad.app.ui.components.MiniWaveformPreview
import com.voicepad.app.ui.components.TranscriptionStatusBadge
import com.voicepad.app.ui.components.VoicePadPredictiveBackHandler
import com.voicepad.app.ui.components.liquidGlass
import com.voicepad.app.ui.components.predictiveBackDismissBar
import com.voicepad.app.ui.components.predictiveBackSurface
import com.voicepad.app.ui.components.rememberPredictiveBackState
import com.voicepad.app.ui.components.rememberVoicePadHaptics
import com.voicepad.app.ui.theme.LocalIsDarkTheme
import com.voicepad.app.ui.theme.LocalReducedMotion
import com.voicepad.app.util.ExportUtils
import com.voicepad.app.util.WordTimingEstimator
import com.voicepad.app.util.formatDuration
import com.voicepad.app.util.formatFileSize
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
    val haptics = rememberVoicePadHaptics()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showDiscardEditsDialog by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showGroupSheet by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showTranscriptSearch by remember { mutableStateOf(false) }
    var transcriptSearchQuery by remember { mutableStateOf("") }
    var activeSearchMatchOrdinal by remember { mutableIntStateOf(0) }
    var pendingRenameSpeaker by remember { mutableStateOf<String?>(null) }
    var pendingRetranscribe by remember { mutableStateOf<Pair<String, String>?>(null) }
    val editBackState = rememberPredictiveBackState()

    val isEditingAny = uiState.isEditingTitle || uiState.isEditingTranscript
    val handleExitEditing: () -> Unit = {
        when {
            uiState.isEditingTitle -> viewModel.cancelEditingTitle()
            uiState.isEditingTranscript -> {
                if (uiState.hasUnsavedTranscriptChanges) {
                    haptics.reject()
                    showDiscardEditsDialog = true
                } else {
                    viewModel.cancelEditingTranscript()
                }
            }
        }
    }

    VoicePadPredictiveBackHandler(
        enabled = isEditingAny,
        state = editBackState,
        onBackCommit = handleExitEditing,
    )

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

    val exportSrtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip"),
    ) { uri ->
        val targetUri = uri ?: return@rememberLauncherForActivityResult
        val recording = latestRecording ?: return@rememberLauncherForActivityResult
        val segmentsSnapshot = latestSegments
        coroutineScope.launch {
            val formatted = withContext(Dispatchers.Default) {
                ExportUtils.formatExportSrt(recording, segmentsSnapshot)
            }
            val result = withContext(Dispatchers.IO) {
                ExportUtils.writeTxtToUri(context, targetUri, formatted)
            }
            result
                .onSuccess { viewModel.postMessage("Exported subtitles as .srt") }
                .onFailure { error ->
                    viewModel.postMessage(error.localizedMessage ?: "Failed to export .srt")
                }
        }
    }

    val exportMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown"),
    ) { uri ->
        val targetUri = uri ?: return@rememberLauncherForActivityResult
        val recording = latestRecording ?: return@rememberLauncherForActivityResult
        val segmentsSnapshot = latestSegments
        coroutineScope.launch {
            val formatted = withContext(Dispatchers.Default) {
                ExportUtils.formatExportMarkdown(recording, segmentsSnapshot)
            }
            val result = withContext(Dispatchers.IO) {
                ExportUtils.writeTxtToUri(context, targetUri, formatted)
            }
            result
                .onSuccess { viewModel.postMessage("Exported notes as .md") }
                .onFailure { error ->
                    viewModel.postMessage(error.localizedMessage ?: "Failed to export .md")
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
    val canEditTranscript = recording != null &&
        recording.status == TranscriptionStatus.COMPLETED &&
        (uiState.segments.isNotEmpty() || recording.fullTranscript.isNotBlank())

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val scrollState = rememberScrollState()
    val showCompactHeaderTitle by remember {
        derivedStateOf { uiState.isEditingTranscript || scrollState.value > 120 }
    }
    val topBarClearance = statusBarTop + 68.dp
    val bottomDockClearance = navBarBottom + 148.dp

    LiquidGlassBackdropContainer(
        modifier = modifier.fillMaxSize(),
        content = {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        LinearWavyProgressIndicator(
                            modifier = Modifier.width(120.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )
                    }
                }

                recording == null -> {
                    NotFoundState(
                        onNavigateBack = onNavigateBack,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topBarClearance),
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
                    val hasTranscriptText = recording.fullTranscript.isNotBlank() ||
                        uiState.segments.any { it.text.isNotBlank() }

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
                                .padding(top = topBarClearance + 8.dp, bottom = bottomDockClearance),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                                TitleSection(
                                    title = recording.title,
                                    isEditing = uiState.isEditingTitle,
                                    onStartEditing = viewModel::startEditingTitle,
                                    onCommit = viewModel::commitTitle,
                                    onCancel = viewModel::cancelEditingTitle,
                                    modifier = if (uiState.isEditingTitle) {
                                        Modifier.predictiveBackDismissBar(
                                            state = editBackState,
                                            maxShiftDp = 14.dp,
                                            maxFade = 0.25f,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                MetadataRow(
                                    recording = recording,
                                    assignedGroup = assignedGroup,
                                    onClickGroup = {
                                        haptics.tap()
                                        showGroupSheet = true
                                    },
                                    onClickLanguage = {
                                        haptics.tap()
                                        showLanguageSheet = true
                                    },
                                )

                                if (uiState.waveformPeaks.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(18.dp))
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shadowElevation = 0.dp,
                                        tonalElevation = 0.dp,
                                    ) {
                                        MiniWaveformPreview(
                                            peaks = uiState.waveformPeaks,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(44.dp)
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            val recordingExt = AudioCodec.fileExtensionForPath(recording.filePath)
                            val matchingSegmentIndices = remember(uiState.segments, transcriptSearchQuery) {
                                val q = transcriptSearchQuery.trim()
                                if (q.isEmpty()) {
                                    emptyList()
                                } else {
                                    uiState.segments.mapIndexedNotNull { idx, seg ->
                                        if (seg.text.contains(q, ignoreCase = true)) idx else null
                                    }
                                }
                            }
                            val clampedMatchOrdinal = if (matchingSegmentIndices.isEmpty()) {
                                0
                            } else {
                                activeSearchMatchOrdinal.coerceIn(0, matchingSegmentIndices.lastIndex)
                            }
                            val focusedMatchSegmentIndex = matchingSegmentIndices.getOrNull(clampedMatchOrdinal) ?: -1

                            ActionChipRow(
                                shareLabel = "Share .$recordingExt",
                                canCopy = hasTranscriptText,
                                canExport = hasTranscriptText,
                                canEdit = canEditTranscript,
                                isEditing = uiState.isEditingTranscript,
                                canSearch = hasTranscriptText && !uiState.isEditingTranscript,
                                isSearchOpen = showTranscriptSearch,
                                onToggleSearch = {
                                    haptics.tap()
                                    showTranscriptSearch = !showTranscriptSearch
                                    if (!showTranscriptSearch) {
                                        transcriptSearchQuery = ""
                                        activeSearchMatchOrdinal = 0
                                    }
                                },
                                onCopy = {
                                    haptics.tap()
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
                                    haptics.tap()
                                    showExportSheet = true
                                },
                                onShareAudio = {
                                    haptics.tap()
                                    ExportUtils.shareAudio(context, recording)
                                        .onFailure { error ->
                                            viewModel.postMessage(
                                                error.localizedMessage ?: "Unable to share audio file",
                                            )
                                        }
                                },
                                onRetranscribe = {
                                    haptics.tap()
                                    showLanguageSheet = true
                                },
                                onToggleEdit = {
                                    haptics.tap()
                                    if (uiState.isEditingTranscript) {
                                        viewModel.saveEditedTranscript()
                                    } else {
                                        showTranscriptSearch = false
                                        transcriptSearchQuery = ""
                                        viewModel.startEditingTranscript()
                                    }
                                },
                            )

                            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                                Spacer(modifier = Modifier.height(16.dp))

                                LiquidGlassHairline()

                                if (showTranscriptSearch && hasTranscriptText && !uiState.isEditingTranscript) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    TranscriptSearchBar(
                                        query = transcriptSearchQuery,
                                        onQueryChange = { next ->
                                            transcriptSearchQuery = next
                                            activeSearchMatchOrdinal = 0
                                        },
                                        matchCount = matchingSegmentIndices.size,
                                        currentMatchOrdinal = clampedMatchOrdinal,
                                        onPreviousMatch = {
                                            if (matchingSegmentIndices.isNotEmpty()) {
                                                haptics.tap()
                                                activeSearchMatchOrdinal =
                                                    (clampedMatchOrdinal - 1 + matchingSegmentIndices.size) % matchingSegmentIndices.size
                                            }
                                        },
                                        onNextMatch = {
                                            if (matchingSegmentIndices.isNotEmpty()) {
                                                haptics.tap()
                                                activeSearchMatchOrdinal =
                                                    (clampedMatchOrdinal + 1) % matchingSegmentIndices.size
                                            }
                                        },
                                        onClose = {
                                            haptics.tap()
                                            showTranscriptSearch = false
                                            transcriptSearchQuery = ""
                                            activeSearchMatchOrdinal = 0
                                        },
                                    )
                                }

                                Spacer(modifier = Modifier.height(22.dp))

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
                                                    searchQuery = transcriptSearchQuery,
                                                    focusedMatchSegmentIndex = focusedMatchSegmentIndex,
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
                                                onCancel = handleExitEditing,
                                                modifier = if (!uiState.isEditingTitle) {
                                                    Modifier.predictiveBackSurface(
                                                        state = editBackState,
                                                        maxShrink = 0.04f,
                                                        maxShiftDp = 16.dp,
                                                        maxFade = 0.14f,
                                                    )
                                                } else {
                                                    Modifier
                                                },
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
                                                searchQuery = transcriptSearchQuery,
                                                focusedMatchSegmentIndex = focusedMatchSegmentIndex,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        overlay = {
            // Top scroll edge dissolve beneath floating Liquid Glass navigation controls
            LiquidGlassScrollEdge(
                isTop = true,
                height = statusBarTop + 76.dp,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            // Floating Liquid Glass top bar: circular Back + fading title pill + Edit/Delete capsule
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LiquidGlassIconButton(
                    onClick = {
                        haptics.tap()
                        if (isEditingAny) {
                            handleExitEditing()
                        } else {
                            onNavigateBack()
                        }
                    },
                    contentDescription = if (isEditingAny) "Cancel editing" else "Back",
                ) {
                    Icon(
                        imageVector = if (isEditingAny) {
                            Icons.Rounded.Close
                        } else {
                            Icons.AutoMirrored.Rounded.ArrowBack
                        },
                        contentDescription = null,
                    )
                }

                AnimatedVisibility(
                    visible = showCompactHeaderTitle && recording != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        LiquidGlassCapsuleBar(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = if (uiState.isEditingTranscript) {
                                    "Editing transcript"
                                } else {
                                    recording?.title?.ifBlank { "Transcript" } ?: "Transcript"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (!(showCompactHeaderTitle && recording != null)) {
                    Spacer(modifier = Modifier.weight(1f))
                }

                if (canEditTranscript || recording != null) {
                    LiquidGlassCapsuleBar(
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
                    ) {
                        if (canEditTranscript) {
                            IconButton(
                                onClick = {
                                    haptics.tap()
                                    if (uiState.isEditingTranscript) {
                                        viewModel.saveEditedTranscript()
                                    } else {
                                        viewModel.startEditingTranscript()
                                    }
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = if (uiState.isEditingTranscript) Icons.Rounded.Check else Icons.Rounded.Edit,
                                    contentDescription = if (uiState.isEditingTranscript) "Save transcript" else "Edit transcript",
                                    tint = if (uiState.isEditingTranscript) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                haptics.reject()
                                showDeleteDialog = true
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete recording",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            if (recording != null && !uiState.isLoading) {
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

                // Soft scroll edge dissolve beneath the floating Liquid Glass playback dock
                LiquidGlassScrollEdge(
                    isTop = false,
                    height = navBarBottom + 124.dp,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )

                // Floating playback dock pinned cleanly above navigation bar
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
                            color = MaterialTheme.colorScheme.errorContainer,
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                        ) {
                            Text(
                                text = playbackError,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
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
                        skipSilenceEnabled = uiState.playback.skipSilenceEnabled,
                        onToggleSkipSilence = viewModel::toggleSkipSilence,
                        modifier = Modifier.widthIn(max = 640.dp),
                    )
                }
            }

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
        },
    )

    if (showDiscardEditsDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardEditsDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = "Discard transcript edits?",
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = "Your unsaved transcript changes will be discarded.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptics.reject()
                        showDiscardEditsDialog = false
                        viewModel.cancelEditingTranscript()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(text = "Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardEditsDialog = false }) {
                    Text(text = "Keep editing")
                }
            },
        )
    }

    if (showExportSheet && recording != null) {
        ExportFormatBottomSheet(
            onSelectTxt = {
                showExportSheet = false
                exportTxtLauncher.launch(ExportUtils.defaultExportTxtFileName(recording.title))
            },
            onSelectSrt = {
                showExportSheet = false
                exportSrtLauncher.launch(ExportUtils.defaultExportSrtFileName(recording.title))
            },
            onSelectMarkdown = {
                showExportSheet = false
                exportMarkdownLauncher.launch(ExportUtils.defaultExportMarkdownFileName(recording.title))
            },
            onDismiss = { showExportSheet = false },
        )
    }

    if (showDeleteDialog && recording != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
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
                        haptics.reject()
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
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
    modifier: Modifier = Modifier,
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
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            )
            IconButton(
                onClick = { onCommit(fieldValue.text) },
                enabled = fieldValue.text.isNotBlank(),
                modifier = Modifier.size(48.dp),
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
            IconButton(
                onClick = onCancel,
                modifier = Modifier.size(48.dp),
            ) {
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
                style = MaterialTheme.typography.headlineMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Edit title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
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
    onClickLanguage: () -> Unit,
) {
    val context = LocalContext.current
    val formatLabel = remember(recording.filePath) {
        AudioCodec.shortFormatLabelForPath(recording.filePath)
    }
    val summaryLine = remember(recording, formatLabel, context) {
        val pattern = if (DateFormat.is24HourFormat(context)) {
            "MMM d, yyyy · HH:mm"
        } else {
            "MMM d, yyyy · h:mm a"
        }
        val dateText = SimpleDateFormat(pattern, Locale.getDefault()).format(Date(recording.createdAtEpochMs))
        val channelPart = if (recording.channelCount >= 2) " $formatLabel Stereo" else " $formatLabel"
        "$dateText · ${formatDuration(recording.durationMs)} · ${formatFileSize(recording.fileSizeBytes)} ·$channelPart"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = summaryLine,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Interactive-only borderless tonal pills
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (assignedGroup != null) {
                GroupBadgePill(
                    group = assignedGroup,
                    onClick = onClickGroup,
                )
            } else {
                ExpressiveTonalPill(
                    text = "Add group",
                    icon = Icons.Rounded.FolderOpen,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onClickGroup,
                )
            }

            Surface(
                onClick = onClickLanguage,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                LanguageBadge(languageCode = recording.languageCode)
            }

            if (recording.task.equals("translate", ignoreCase = true)) {
                ExpressiveTonalPill(
                    text = "Translated",
                    icon = Icons.Rounded.Translate,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }

            if (recording.status != TranscriptionStatus.COMPLETED) {
                TranscriptionStatusBadge(
                    status = recording.status,
                    progressChunk = recording.progressChunk,
                    totalChunks = recording.totalChunks,
                )
            }

            if (recording.isTranscriptEdited) {
                ExpressiveTonalPill(
                    text = "Edited",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
    canSearch: Boolean,
    isSearchOpen: Boolean,
    onToggleSearch: () -> Unit,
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
        if (canSearch) {
            ActionPill(
                label = "Find",
                icon = Icons.Rounded.Search,
                enabled = true,
                highlighted = isSearchOpen,
                onClick = onToggleSearch,
            )
        }
        ActionPill(
            label = "Copy",
            icon = Icons.Rounded.ContentCopy,
            enabled = canCopy,
            onClick = onCopy,
        )
        ActionPill(
            label = "Export",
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
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
        highlighted -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            color = containerColor,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(17.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FailedStatusCard(
    errorMessage: String?,
    onRetry: () -> Unit,
) {
    val haptics = rememberVoicePadHaptics()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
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
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }

            Text(
                text = errorMessage?.takeIf { it.isNotBlank() }
                    ?: "Something went wrong while transcribing this recording.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
            )

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = {
                    haptics.primaryAction()
                    onRetry()
                },
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp,
                ),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Retry transcription",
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
    searchQuery: String = "",
    focusedMatchSegmentIndex: Int = -1,
) {
    val haptics = rememberVoicePadHaptics()
    val reducedMotion = LocalReducedMotion.current
    val isDark = LocalIsDarkTheme.current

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
                style = MaterialTheme.typography.bodyMedium,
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
        if (reducedMotion) {
            scrollState.scrollTo(targetScroll)
        } else {
            scrollState.animateScrollTo(targetScroll, animationSpec = tween(durationMillis = 320))
        }
    }

    LaunchedEffect(focusedMatchSegmentIndex, searchQuery) {
        if (focusedMatchSegmentIndex < 0 || searchQuery.isBlank()) return@LaunchedEffect
        val segOffset = segmentOffsets[focusedMatchSegmentIndex] ?: return@LaunchedEffect
        val targetScroll = (sectionTopY + segOffset - scrollAnchorPx).coerceAtLeast(0)
        if (reducedMotion) {
            scrollState.scrollTo(targetScroll)
        } else {
            scrollState.animateScrollTo(targetScroll, animationSpec = tween(durationMillis = 280))
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainerColor = MaterialTheme.colorScheme.onPrimaryContainer
    val tertiaryContainerColor = MaterialTheme.colorScheme.tertiaryContainer
    val onTertiaryContainerColor = MaterialTheme.colorScheme.onTertiaryContainer
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val upcomingWordColor = onSurfaceColor.copy(alpha = 0.50f)
    val upcomingSegmentColor = onSurfaceColor.copy(alpha = 0.72f)
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val readerBodyStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = 17.sp,
        lineHeight = 27.sp,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                sectionTopY = coords.positionInParent().y.toInt()
            },
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        displaySegments.forEachIndexed { index, segment ->
            val isActive = index == activeIndex
            val isFocusedSearchMatch = index == focusedMatchSegmentIndex && searchQuery.isNotBlank()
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
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                animationSpec = if (reducedMotion) snap() else tween(durationMillis = 180),
                label = "segment_pill_fill",
            )
            val pillText by animateColorAsState(
                targetValue = if (isActive) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = if (reducedMotion) snap() else tween(durationMillis = 180),
                label = "segment_pill_text",
            )
            val accentBarColor by animateColorAsState(
                targetValue = when {
                    isActive -> primaryColor
                    isFocusedSearchMatch -> MaterialTheme.colorScheme.tertiary
                    else -> Color.Transparent
                },
                animationSpec = if (reducedMotion) snap() else tween(durationMillis = 200),
                label = "segment_accent_bar",
            )

            val trimmedQuery = searchQuery.trim()
            val annotatedText = remember(
                trimmedText,
                timedWords,
                isActive,
                activeWordIdx,
                isPlaying,
                activeIndex,
                index,
                trimmedQuery,
                isFocusedSearchMatch,
                onSurfaceColor,
                onPrimaryContainerColor,
                primaryContainerColor,
                tertiaryContainerColor,
                onTertiaryContainerColor,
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

                    if (trimmedQuery.isNotEmpty()) {
                        var searchFrom = 0
                        while (searchFrom < trimmedText.length) {
                            val hitIdx = trimmedText.indexOf(trimmedQuery, startIndex = searchFrom, ignoreCase = true)
                            if (hitIdx < 0) break
                            val hitEnd = (hitIdx + trimmedQuery.length).coerceAtMost(trimmedText.length)
                            addStyle(
                                SpanStyle(
                                    color = onTertiaryContainerColor,
                                    background = if (isFocusedSearchMatch) {
                                        tertiaryContainerColor
                                    } else {
                                        tertiaryContainerColor.copy(alpha = 0.55f)
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                hitIdx,
                                hitEnd,
                            )
                            searchFrom = hitEnd
                        }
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
                        .padding(top = 6.dp, bottom = 2.dp)
                        .width(3.dp)
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(accentBarColor),
                )
                Spacer(modifier = Modifier.width(12.dp))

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
                                onClick = {
                                    haptics.tap()
                                    onRenameSpeaker(currentSpeaker)
                                },
                                shape = CircleShape,
                                color = speakerAccent.copy(alpha = if (isDark) 0.24f else 0.16f),
                                shadowElevation = 0.dp,
                                tonalElevation = 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RecordVoiceOver,
                                        contentDescription = "Rename $currentSpeaker",
                                        tint = speakerAccent,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = currentSpeaker,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = {
                                haptics.tap()
                                onSeekTo(segment.startMs)
                            },
                            shape = CircleShape,
                            color = pillFill,
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                        ) {
                            Text(
                                text = formatDuration(segment.startMs),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = pillText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }

                        if (segment.languageCode.isNotBlank()) {
                            ExpressiveTonalPill(
                                text = WhisperLanguages.badgeFor(segment.languageCode),
                                containerColor = if (isActive) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (isActive) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }

                    SelectionContainer {
                        Text(
                            text = annotatedText,
                            style = readerBodyStyle,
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
                                                haptics.tap()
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
    val haptics = rememberVoicePadHaptics()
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
                        if (trimmed.isNotEmpty()) {
                            haptics.primaryAction()
                            onConfirm(trimmed)
                        }
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (trimmed.isNotEmpty()) {
                        haptics.primaryAction()
                        onConfirm(trimmed)
                    }
                },
                enabled = trimmed.isNotEmpty(),
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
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
    modifier: Modifier = Modifier,
) {
    val haptics = rememberVoicePadHaptics()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Tap any paragraph to adjust text.",
                style = MaterialTheme.typography.bodyMedium,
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
                    onClick = {
                        haptics.primaryAction()
                        onSave()
                    },
                    shape = CircleShape,
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                    ),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(
                        text = "Save changes",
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
                ExpressiveTonalPill(
                    text = formatDuration(segment.startMs),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = textValue,
                    onValueChange = { onTextChange(index, it) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 17.sp,
                        lineHeight = 27.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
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
                onClick = {
                    haptics.primaryAction()
                    onSave()
                },
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp,
                ),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(
                    text = "Save changes",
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
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text(
                text = "Go back",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun TranscriptSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    matchCount: Int,
    currentMatchOrdinal: Int,
    onPreviousMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onClose: () -> Unit,
) {
    LiquidGlassCapsuleBar(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        elevation = 4.dp,
        contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = "Find in transcript…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
            ),
            modifier = Modifier.weight(1f),
        )
        if (query.isNotBlank()) {
            Text(
                text = if (matchCount == 0) "0" else "${currentMatchOrdinal + 1}/$matchCount",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        IconButton(
            onClick = onPreviousMatch,
            enabled = matchCount > 1,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Previous match",
            )
        }
        IconButton(
            onClick = onNextMatch,
            enabled = matchCount > 1,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Next match",
            )
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close search",
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportFormatBottomSheet(
    onSelectTxt: () -> Unit,
    onSelectSrt: () -> Unit,
    onSelectMarkdown: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Export transcript",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
            ExportFormatOptionRow(
                icon = Icons.Rounded.FileDownload,
                title = "Plain Text (.txt)",
                subtitle = "Timestamped transcript with speaker labels & notes",
                onClick = onSelectTxt,
            )
            ExportFormatOptionRow(
                icon = Icons.Rounded.Subtitles,
                title = "Subtitles (.srt)",
                subtitle = "Time-synced cues for video editors & players",
                onClick = onSelectSrt,
            )
            ExportFormatOptionRow(
                icon = Icons.Rounded.Description,
                title = "Markdown (.md)",
                subtitle = "Structured headings & speaker sections for notes apps",
                onClick = onSelectMarkdown,
            )
        }
    }
}

@Composable
private fun ExportFormatOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
