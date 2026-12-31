package com.voicepad.app.ui.recorder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.audio.RecorderPhase
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.ui.components.FileSizePill
import com.voicepad.app.ui.components.LanguageSelectorBottomSheet
import com.voicepad.app.ui.components.LiveWaveformVisualizer
import com.voicepad.app.ui.components.MorphingRecordButton
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.util.formatDuration
import com.voicepad.app.util.formatTimerTenths

@Composable
fun RecorderScreen(
    viewModel: RecorderViewModel,
    onDiscardOrBack: () -> Unit,
    onSaved: (recordingId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val selectedTask by viewModel.selectedTask.collectAsStateWithLifecycle()
    val audioCodec by viewModel.audioCodec.collectAsStateWithLifecycle()
    val bitrateKbps by viewModel.bitrateKbps.collectAsStateWithLifecycle()
    val liveTranscriptionEnabled by viewModel.liveTranscriptionEnabled.collectAsStateWithLifecycle()
    val modelsAvailable by viewModel.modelsAvailable.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            permissionDeniedOnce = false
            viewModel.startOrToggleRecording()
        } else {
            permissionDeniedOnce = true
        }
    }

    // Re-check RECORD_AUDIO and model status when returning from system settings.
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
                }
                viewModel.refreshModelAvailability()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.savedRecordingId.collect { recordingId ->
            onSaved(recordingId)
        }
    }

    val isSessionActive = session.phase != RecorderPhase.IDLE

    BackHandler {
        if (isSessionActive) {
            showDiscardDialog = true
        } else {
            onDiscardOrBack()
        }
    }

    val taskLabel = if (selectedTask == UserPreferencesRepository.TASK_TRANSLATE) {
        "Translate"
    } else {
        "Transcribe"
    }
    val displayedCodec = if (isSessionActive) session.audioCodec else audioCodec
    val displayedBitrate = if (isSessionActive) session.bitrateKbps else bitrateKbps

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Top bar: close + live toggle + language/task selector pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = {
                        if (isSessionActive) {
                            showDiscardDialog = true
                        } else {
                            onDiscardOrBack()
                        }
                    },
                    enabled = !isSaving,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = if (isSessionActive) "Discard recording" else "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val liveActive = liveTranscriptionEnabled && modelsAvailable
                    Surface(
                        onClick = viewModel::toggleLiveTranscription,
                        enabled = !isSaving,
                        shape = CircleShape,
                        color = if (liveActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            1.dp,
                            if (liveActive) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Subtitles,
                                contentDescription = "Toggle live transcription",
                                tint = if (liveActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Live",
                                style = VoicePadTabularStyles.monoBadge,
                                color = if (liveActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                            )
                        }
                    }

                    Surface(
                        onClick = { showLanguageSheet = true },
                        enabled = !isSaving,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 13.dp, end = 9.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = "${WhisperLanguages.badgeFor(selectedLanguage)} · $taskLabel",
                                style = VoicePadTabularStyles.monoBadge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Change language or task",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // Inline banners (permission revoked / recorder error)
            AnimatedVisibility(
                visible = !hasMicPermission && session.phase == RecorderPhase.IDLE,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140)),
            ) {
                PermissionNoticeBanner(
                    permissionDenied = permissionDeniedOnce,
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
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }

            AnimatedVisibility(
                visible = session.errorMessage != null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140)),
            ) {
                RecorderErrorBanner(
                    message = session.errorMessage.orEmpty(),
                    onDismiss = viewModel::clearError,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }

            // Center hero studio canvas
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (liveTranscriptionEnabled) Arrangement.Top else Arrangement.Center,
            ) {
                if (liveTranscriptionEnabled) {
                    Spacer(modifier = Modifier.height(6.dp))
                }

                RecorderStatusCaption(
                    phase = session.phase,
                    isSaving = isSaving,
                )

                Spacer(modifier = Modifier.height(if (liveTranscriptionEnabled) 8.dp else 14.dp))

                Text(
                    text = formatTimerTenths(session.elapsedMs),
                    style = VoicePadTabularStyles.timerDisplay,
                    color = if (session.phase == RecorderPhase.IDLE) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Codec/bitrate pill + estimated file size while recording
                Row(
                    modifier = Modifier.height(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            text = "${displayedCodec.shortLabel} · $displayedBitrate kbps",
                            style = VoicePadTabularStyles.monoBadge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }

                    AnimatedVisibility(
                        visible = isSessionActive,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(140)),
                    ) {
                        FileSizePill(
                            bytes = session.estimatedFileSizeBytes,
                            prefix = "~",
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (liveTranscriptionEnabled) 10.dp else 20.dp))

                // Quick mid-recording language switch strip (Taglish, Auto, TL, EN)
                QuickLanguageSwitchRow(
                    selectedLanguageCode = selectedLanguage,
                    enabled = !isSaving,
                    onSelectLanguage = { code ->
                        viewModel.selectLanguageAndTask(code, selectedTask)
                    },
                )

                Spacer(modifier = Modifier.height(if (liveTranscriptionEnabled) 12.dp else 24.dp))

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                LiveWaveformVisualizer(
                    bars = session.liveWaveformBars,
                    isRecording = session.phase == RecorderPhase.RECORDING,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (liveTranscriptionEnabled) 96.dp else 160.dp)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                if (liveTranscriptionEnabled) {
                    LiveTranscriptPane(
                        segments = session.liveSegments,
                        draftText = session.liveDraftText,
                        draftLanguage = session.liveDraftLanguage,
                        isProcessing = session.isLiveProcessing,
                        phase = session.phase,
                        modelsAvailable = modelsAvailable,
                        lastDetectedLanguage = session.lastDetectedLanguage,
                        selectedLanguageCode = selectedLanguage,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    )
                }
            }

            // Bottom hardware-inspired transport dock
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            val discardEnabled = isSessionActive && !isSaving
                            Surface(
                                onClick = { showDiscardDialog = true },
                                enabled = discardEnabled,
                                modifier = Modifier.size(52.dp),
                                shape = CircleShape,
                                color = if (discardEnabled) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (discardEnabled) {
                                        MaterialTheme.colorScheme.outlineVariant
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    },
                                ),
                                shadowElevation = 0.dp,
                                tonalElevation = 0.dp,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Discard recording",
                                        tint = if (discardEnabled) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                        },
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }

                        MorphingRecordButton(
                            isRecording = session.phase == RecorderPhase.RECORDING,
                            enabled = !isSaving,
                            size = 88.dp,
                            onClick = {
                                if (session.phase == RecorderPhase.IDLE && !hasMicPermission) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    viewModel.startOrToggleRecording()
                                }
                            },
                        )

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            val saveEnabled = isSessionActive && !isSaving
                            Surface(
                                onClick = viewModel::saveRecording,
                                enabled = saveEnabled,
                                shape = CircleShape,
                                color = if (saveEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = if (!saveEnabled && !isSaving) {
                                    BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    )
                                } else {
                                    null
                                },
                                shadowElevation = 0.dp,
                                tonalElevation = 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (isSaving) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = if (saveEnabled) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            },
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Text(
                                        text = if (isSaving) "Saving" else "Save",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (saveEnabled) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        },
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLanguageSheet) {
        LanguageSelectorBottomSheet(
            selectedLanguageCode = selectedLanguage,
            selectedTask = selectedTask,
            onSelect = { languageCode, task ->
                viewModel.selectLanguageAndTask(languageCode, task)
                showLanguageSheet = false
            },
            onDismiss = { showLanguageSheet = false },
            showTaskToggle = true,
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = "Discard recording?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Text(
                    text = "This capture hasn't been saved yet and will be deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        viewModel.discardRecording()
                        onDiscardOrBack()
                    },
                ) {
                    Text(
                        text = "Discard",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(text = "Keep recording")
                }
            },
        )
    }
}

@Composable
private fun QuickLanguageSwitchRow(
    selectedLanguageCode: String,
    enabled: Boolean,
    onSelectLanguage: (String) -> Unit,
) {
    val normalized = WhisperLanguages.normalizeCode(selectedLanguageCode)
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QUICK_LANGUAGE_OPTIONS.forEach { (code, label) ->
            val isSelected = normalized == code
            FilterChip(
                selected = isSelected,
                enabled = enabled,
                onClick = { onSelectLanguage(code) },
                shape = CircleShape,
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                },
                border = FilterChipDefaults.filterChipBorder(
                    enabled = enabled,
                    selected = isSelected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    borderWidth = 1.dp,
                    selectedBorderWidth = 1.dp,
                ),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        }
    }
}

@Composable
private fun LiveTranscriptPane(
    segments: List<TranscriptSegment>,
    draftText: String,
    draftLanguage: String,
    isProcessing: Boolean,
    phase: RecorderPhase,
    modelsAvailable: Boolean,
    lastDetectedLanguage: String,
    selectedLanguageCode: String,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val hasDraft = draftText.isNotBlank()
    val totalItems = segments.size + if (hasDraft) 1 else 0

    LaunchedEffect(totalItems, draftText) {
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Pane header showing live status and detected language
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    val dotAlpha = if (isProcessing) {
                        val transition = rememberInfiniteTransition(label = "live_caption_dot")
                        val alpha by transition.animateFloat(
                            initialValue = 0.25f,
                            targetValue = 1.0f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse,
                            ),
                            label = "live_caption_dot_alpha",
                        )
                        alpha
                    } else {
                        1f
                    }
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .graphicsLayer { alpha = dotAlpha }
                            .clip(CircleShape)
                            .background(
                                when {
                                    !modelsAvailable -> MaterialTheme.colorScheme.outline
                                    isProcessing -> MaterialTheme.colorScheme.primary
                                    phase == RecorderPhase.RECORDING -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.outline
                                },
                            ),
                    )
                    Text(
                        text = when {
                            !modelsAvailable -> "MODEL REQUIRED"
                            isProcessing -> "TRANSCRIBING"
                            phase == RecorderPhase.RECORDING -> "LIVE CAPTIONS"
                            phase == RecorderPhase.PAUSED -> "PAUSED"
                            else -> "LIVE READY"
                        },
                        style = VoicePadTabularStyles.monoBadge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                val badgeCode = lastDetectedLanguage.ifBlank { selectedLanguageCode }
                if (badgeCode.isNotBlank() || selectedLanguageCode.isEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            text = if (lastDetectedLanguage.isNotBlank()) {
                                "Detected: ${WhisperLanguages.badgeFor(lastDetectedLanguage)}"
                            } else {
                                WhisperLanguages.badgeFor(selectedLanguageCode)
                            },
                            style = VoicePadTabularStyles.monoBadge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            if (totalItems == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = when {
                            !modelsAvailable -> "Download the Whisper model in Settings to enable live offline transcription."
                            phase == RecorderPhase.RECORDING -> "Listening… speak in Tagalog, English, or switch mid-sentence."
                            phase == RecorderPhase.PAUSED -> "Recording paused. Resume to continue live transcription."
                            else -> "Live offline transcription will appear here as you speak."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(
                        items = segments,
                        key = { index, seg -> "${index}_${seg.startMs}_${seg.endMs}" },
                    ) { _, segment ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = formatDuration(segment.startMs),
                                    style = VoicePadTabularStyles.monoBadge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (segment.languageCode.isNotBlank()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shadowElevation = 0.dp,
                                        tonalElevation = 0.dp,
                                    ) {
                                        Text(
                                            text = WhisperLanguages.badgeFor(segment.languageCode),
                                            style = VoicePadTabularStyles.monoBadge,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = segment.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    if (hasDraft) {
                        item(key = "live_draft") {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (draftLanguage.isNotBlank()) {
                                    Text(
                                        text = "${WhisperLanguages.badgeFor(draftLanguage)} · listening…",
                                        style = VoicePadTabularStyles.monoBadge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = draftText,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontStyle = FontStyle.Italic,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecorderStatusCaption(
    phase: RecorderPhase,
    isSaving: Boolean,
) {
    val label = when {
        isSaving -> "SAVING"
        phase == RecorderPhase.RECORDING -> "RECORDING"
        phase == RecorderPhase.PAUSED -> "PAUSED"
        else -> "READY"
    }
    val dotColor = when {
        isSaving -> MaterialTheme.colorScheme.onSurfaceVariant
        phase == RecorderPhase.RECORDING -> MaterialTheme.colorScheme.primary
        phase == RecorderPhase.PAUSED -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outline
    }
    val dotAlpha = if (phase == RecorderPhase.RECORDING && !isSaving) {
        val transition = rememberInfiniteTransition(label = "rec_indicator")
        val alpha by transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "rec_indicator_alpha",
        )
        alpha
    } else {
        1.0f
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .graphicsLayer { alpha = dotAlpha }
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = label,
            style = VoicePadTabularStyles.monoBadge,
            color = if (phase == RecorderPhase.RECORDING && !isSaving) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun PermissionNoticeBanner(
    permissionDenied: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.MicOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (permissionDenied) {
                    "Enable microphone access in Settings to record."
                } else {
                    "Microphone permission is required to capture audio."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(onClick = onAction) {
                Text(
                    text = if (permissionDenied) "Settings" else "Allow",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun RecorderErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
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
                modifier = Modifier.size(32.dp),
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

private val QUICK_LANGUAGE_OPTIONS = listOf(
    "tl,en" to "Taglish",
    "" to "Auto",
    "tl" to "TL",
    "en" to "EN",
)
