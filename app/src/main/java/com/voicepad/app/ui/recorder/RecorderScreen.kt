package com.voicepad.app.ui.recorder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.audio.RecorderPhase
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.ui.components.LanguageSelectorBottomSheet
import com.voicepad.app.ui.components.LiveWaveformVisualizer
import com.voicepad.app.ui.components.MorphingRecordButton
import com.voicepad.app.ui.components.SHARED_RECORDER_DOT
import com.voicepad.app.ui.components.SHARED_RECORDER_SURFACE
import com.voicepad.app.ui.components.SHARED_RECORDER_TIMER
import com.voicepad.app.ui.components.SHARED_RECORDER_WAVEFORM
import com.voicepad.app.ui.components.VoicePadPredictiveBackHandler
import com.voicepad.app.ui.components.predictiveBackBlockedResistance
import com.voicepad.app.ui.components.rememberPredictiveBackState
import com.voicepad.app.ui.components.rememberVoicePadHaptics
import com.voicepad.app.ui.theme.LocalReducedMotion
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.util.formatTimerTenths

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecorderScreen(
    viewModel: RecorderViewModel,
    onMinimizeOrBack: () -> Unit,
    onSaved: (recordingId: String) -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = LocalReducedMotion.current
    val haptics = rememberVoicePadHaptics()

    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val selectedTask by viewModel.selectedTask.collectAsStateWithLifecycle()
    val audioCodec by viewModel.audioCodec.collectAsStateWithLifecycle()
    val bitrateKbps by viewModel.bitrateKbps.collectAsStateWithLifecycle()
    val preferredChannels by viewModel.channelCount.collectAsStateWithLifecycle()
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
    var showLanguagePopover by remember { mutableStateOf(false) }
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
    val saveGuardBackState = rememberPredictiveBackState()

    VoicePadPredictiveBackHandler(
        enabled = isSaving,
        state = saveGuardBackState,
        onBackCommit = { haptics.reject() },
    )

    val taskLabel = if (selectedTask == UserPreferencesRepository.TASK_TRANSLATE) {
        "Translate"
    } else {
        "Transcribe"
    }
    val displayedCodec = if (isSessionActive) session.audioCodec else audioCodec
    val displayedBitrate = if (isSessionActive) session.bitrateKbps else bitrateKbps
    val displayedChannels = if (isSessionActive) session.channelCount else preferredChannels
    val channelLabel = if (displayedChannels >= 2) "Stereo" else "Mono"
    val normalizedLang = WhisperLanguages.normalizeCode(selectedLanguage)

    val boundsSpring = spring<androidx.compose.ui.geometry.Rect>(dampingRatio = 0.84f, stiffness = 380f)
    val sharedSurfaceModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = SHARED_RECORDER_SURFACE),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> if (reducedMotion) snap() else boundsSpring },
                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            )
        }
    } else {
        Modifier
    }
    @Composable
    fun sharedElementModifier(key: String): Modifier =
        if (sharedTransitionScope != null && animatedVisibilityScope != null) {
            with(sharedTransitionScope) {
                Modifier.sharedElement(
                    sharedContentState = rememberSharedContentState(key = key),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = { _, _ -> if (reducedMotion) snap() else boundsSpring },
                )
            }
        } else {
            Modifier
        }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .then(sharedSurfaceModifier),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .predictiveBackBlockedResistance(
                    state = saveGuardBackState,
                    maxResistanceDp = 10.dp,
                ),
        ) {
            // Top bar: 48dp FilledTonal minimize/close + borderless tonal language popover pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FilledTonalIconButton(
                    onClick = {
                        haptics.tap()
                        onMinimizeOrBack()
                    },
                    enabled = !isSaving,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (isSessionActive) {
                            Icons.Rounded.KeyboardArrowDown
                        } else {
                            Icons.Rounded.Close
                        },
                        contentDescription = if (isSessionActive) "Minimize to popup" else "Back",
                    )
                }

                Box {
                    Surface(
                        onClick = {
                            haptics.tap()
                            showLanguagePopover = true
                        },
                        enabled = !isSaving,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${WhisperLanguages.badgeFor(selectedLanguage)} · $taskLabel",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Change language or task",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showLanguagePopover,
                        onDismissRequest = { showLanguagePopover = false },
                        shape = RoundedCornerShape(24.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 0.dp,
                        shadowElevation = 4.dp,
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(min = 248.dp, max = 288.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Language",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                QUICK_LANGUAGE_OPTIONS.forEach { (code, label) ->
                                    val isSelected = normalizedLang == code
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            haptics.tap()
                                            viewModel.selectLanguageAndTask(code, selectedTask)
                                        },
                                        shape = CircleShape,
                                        border = null,
                                        label = {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        ),
                                    )
                                }
                            }

                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                val tasks = listOf(
                                    UserPreferencesRepository.TASK_TRANSCRIBE to "Transcribe",
                                    UserPreferencesRepository.TASK_TRANSLATE to "Translate",
                                )
                                tasks.forEachIndexed { idx, (taskCode, label) ->
                                    SegmentedButton(
                                        selected = selectedTask == taskCode,
                                        onClick = {
                                            haptics.tap()
                                            viewModel.selectLanguageAndTask(selectedLanguage, taskCode)
                                        },
                                        shape = SegmentedButtonDefaults.itemShape(idx, tasks.size),
                                        border = BorderStroke(0.dp, Color.Transparent),
                                        icon = {},
                                        colors = SegmentedButtonDefaults.colors(
                                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            activeBorderColor = Color.Transparent,
                                            inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                            inactiveBorderColor = Color.Transparent,
                                        ),
                                        label = {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        DropdownMenuItem(
                            text = { Text("All 99+ languages…", style = MaterialTheme.typography.bodyMedium) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Translate, null, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                showLanguagePopover = false
                                showLanguageSheet = true
                            },
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !hasMicPermission && session.phase == RecorderPhase.IDLE,
                enter = fadeIn(tween(if (reducedMotion) 0 else 180)),
                exit = fadeOut(tween(if (reducedMotion) 0 else 140)),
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
                enter = fadeIn(tween(if (reducedMotion) 0 else 180)),
                exit = fadeOut(tween(if (reducedMotion) 0 else 140)),
            ) {
                RecorderErrorBanner(
                    message = session.errorMessage.orEmpty(),
                    onDismiss = viewModel::clearError,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }

            // Spacious centered studio stage
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                RecorderStatusCaption(
                    phase = session.phase,
                    isSaving = isSaving,
                    dotModifier = sharedElementModifier(SHARED_RECORDER_DOT),
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = formatTimerTenths(session.elapsedMs),
                    style = VoicePadTabularStyles.timerDisplay,
                    color = if (session.phase == RecorderPhase.IDLE) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    modifier = sharedElementModifier(SHARED_RECORDER_TIMER),
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "$channelLabel · ${displayedCodec.shortLabel} $displayedBitrate kbps",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )

                Spacer(modifier = Modifier.height(32.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                ) {
                    LiveWaveformVisualizer(
                        bars = session.liveWaveformBars,
                        isRecording = session.phase == RecorderPhase.RECORDING,
                        modifier = sharedElementModifier(SHARED_RECORDER_WAVEFORM)
                            .fillMaxWidth()
                            .height(188.dp)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }
            }

            // Borderless floating capsule transport dock
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 20.dp, top = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(42.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shadowElevation = 4.dp,
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        val discardEnabled = isSessionActive && !isSaving
                        Surface(
                            onClick = {
                                haptics.reject()
                                showDiscardDialog = true
                            },
                            enabled = discardEnabled,
                            modifier = Modifier.size(56.dp),
                            shape = CircleShape,
                            color = if (discardEnabled) {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
                            },
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Discard recording",
                                    tint = if (discardEnabled) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    },
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        MorphingRecordButton(
                            isRecording = session.phase == RecorderPhase.RECORDING,
                            enabled = !isSaving,
                            size = 68.dp,
                            widthWhenActive = 92.dp,
                            onClick = {
                                if (session.phase == RecorderPhase.IDLE && !hasMicPermission) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    viewModel.startOrToggleRecording()
                                }
                            },
                        )

                        val saveEnabled = isSessionActive && !isSaving
                        Surface(
                            onClick = {
                                haptics.primaryAction()
                                viewModel.saveRecording()
                            },
                            enabled = saveEnabled,
                            modifier = Modifier.defaultMinSize(minWidth = 56.dp, minHeight = 56.dp),
                            shape = CircleShape,
                            color = if (saveEnabled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
                            },
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Save recording",
                                        tint = if (saveEnabled) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                        },
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = "Done",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (saveEnabled) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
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
                        haptics.reject()
                        showDiscardDialog = false
                        viewModel.discardRecording()
                        onMinimizeOrBack()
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
private fun RecorderStatusCaption(
    phase: RecorderPhase,
    isSaving: Boolean,
    dotModifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val dotAlpha = if (phase == RecorderPhase.RECORDING && !isSaving && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "rec_indicator")
        val alpha by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "rec_indicator_alpha",
        )
        alpha
    } else {
        1f
    }

    val label = when {
        isSaving -> "Saving"
        phase == RecorderPhase.RECORDING -> "Recording"
        phase == RecorderPhase.PAUSED -> "Paused"
        else -> "Ready"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (phase == RecorderPhase.RECORDING && !isSaving) {
            Box(
                modifier = dotModifier
                    .size(8.dp)
                    .graphicsLayer { alpha = dotAlpha }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = when {
                phase == RecorderPhase.RECORDING && !isSaving -> MaterialTheme.colorScheme.error
                phase == RecorderPhase.PAUSED -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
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
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.MicOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = if (permissionDenied) {
                    "Microphone access is disabled in system settings."
                } else {
                    "Allow microphone access to start recording."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onAction) {
                Text(text = if (permissionDenied) "Settings" else "Allow")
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

private val QUICK_LANGUAGE_OPTIONS = listOf(
    "" to "Auto",
    "tl,en" to "Taglish",
    "tl" to "TL",
    "en" to "EN",
)
