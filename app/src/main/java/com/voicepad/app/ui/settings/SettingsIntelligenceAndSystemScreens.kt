package com.voicepad.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.BuildConfig
import com.voicepad.app.data.db.RecordingGroupEntity
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.DeviceTier
import com.voicepad.app.model.IntegrityReport
import com.voicepad.app.model.ModelDownloadState
import com.voicepad.app.model.ModelHeadroomStatus
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.model.WhisperModelVariant
import com.voicepad.app.speech.AiTitleEngine
import com.voicepad.app.speech.AiTitleModelState
import com.voicepad.app.speech.SpeakerDiarizerEngine
import com.voicepad.app.speech.SpeakerModelState
import com.voicepad.app.speech.WhisperTuningConfig
import com.voicepad.app.speech.WhisperTuningPreset
import com.voicepad.app.ui.components.CreateOrEditGroupDialog
import com.voicepad.app.ui.components.ExpressiveGroupItem
import com.voicepad.app.ui.components.ExpressiveGroupedColumn
import com.voicepad.app.ui.components.ExpressiveIconContainer
import com.voicepad.app.ui.components.ExpressiveNavRow
import com.voicepad.app.ui.components.ExpressiveSectionHeader
import com.voicepad.app.ui.components.ExpressiveSlider
import com.voicepad.app.ui.components.ExpressiveSwitchRow
import com.voicepad.app.ui.components.ExpressiveTonalPill
import com.voicepad.app.ui.components.LanguageBadge
import com.voicepad.app.ui.components.LanguageSelectorBottomSheet
import com.voicepad.app.ui.components.LiquidGlassHairline
import com.voicepad.app.ui.components.LiquidGlassPill
import com.voicepad.app.ui.components.LiquidGlassVariant
import com.voicepad.app.ui.components.groupColorFor
import com.voicepad.app.ui.components.groupIconFor
import com.voicepad.app.ui.components.rememberVoicePadHaptics
import com.voicepad.app.ui.theme.LocalIsDarkTheme
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.ui.theme.expressiveCardContainerColor
import com.voicepad.app.util.formatFileSize
import com.voicepad.app.util.formatMbProgress
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeechModelsSettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = rememberVoicePadHaptics()

    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }
    var showRedownloadDialog by rememberSaveable { mutableStateOf(false) }
    var showFineTune by rememberSaveable { mutableStateOf(false) }
    var pendingModelSwitch by remember { mutableStateOf<WhisperModelVariant?>(null) }

    val prefs = uiState.preferences
    val activeModelVariant = uiState.activeWhisperVariant
    val capabilities = uiState.deviceCapabilities
    val tuning = prefs.whisperTuning
    val taskLabel = if (prefs.defaultTask == UserPreferencesRepository.TASK_TRANSLATE) {
        "Translate to English"
    } else {
        "Transcribe"
    }
    val downloadState = uiState.downloadState
    val isDownloading = downloadState is ModelDownloadState.Downloading
    val isVerifyingDownload = downloadState is ModelDownloadState.Verifying
    val isBusy = isDownloading || isVerifyingDownload

    SettingsScaffold(
        title = "Speech & Models",
        subtitle = "Language, Whisper packs, and decoding tuning",
        onNavigateBack = onNavigateBack,
    ) {
        // Language & task
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Language & task")
            ExpressiveGroupedColumn {
                ExpressiveNavRow(
                    position = 0,
                    total = 1,
                    title = "Default language & task",
                    subtitle = "${WhisperLanguages.displayNameFor(prefs.defaultLanguage)} · $taskLabel",
                    trailing = {
                        LanguageBadge(languageCode = prefs.defaultLanguage)
                    },
                    onClick = { showLanguageSheet = true },
                )
            }
        }

        // Whisper Model Tiers
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(
                title = "Whisper models",
                trailing = {
                    ExpressiveTonalPill(
                        text = formatFileSize(uiState.storageBytes),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )

            ExpressiveGroupedColumn {
                // Status & device recommendation header row
                ExpressiveGroupItem(
                    position = 0,
                    total = 2,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    val statusDotColor = when {
                        downloadState is ModelDownloadState.Error -> MaterialTheme.colorScheme.error
                        isBusy -> MaterialTheme.colorScheme.tertiary
                        uiState.modelsPresent -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outline
                    }
                    val statusText = when (downloadState) {
                        is ModelDownloadState.Downloading -> {
                            val idx = (downloadState.currentFileIndex + 1).coerceIn(1, downloadState.totalFiles.coerceAtLeast(1))
                            "Downloading ${downloadState.variant.shortLabel} ($idx/${downloadState.totalFiles})"
                        }
                        is ModelDownloadState.Verifying -> "Verifying ${downloadState.currentFileName}"
                        is ModelDownloadState.Error -> "Download failed"
                        is ModelDownloadState.Ready -> "Ready on device"
                        ModelDownloadState.Idle -> if (uiState.modelsPresent) "Ready on device" else "Not downloaded"
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ExpressiveIconContainer(icon = Icons.Rounded.Memory)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeModelVariant.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(statusDotColor),
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        capabilities?.let { caps ->
                            ExpressiveTonalPill(
                                text = caps.tier.badgeLabel,
                                containerColor = when (caps.tier) {
                                    DeviceTier.ULTRA_FLAGSHIP -> MaterialTheme.colorScheme.primaryContainer
                                    DeviceTier.MID_RANGE -> MaterialTheme.colorScheme.secondaryContainer
                                    DeviceTier.ENTRY_LOW_RAM -> MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = when (caps.tier) {
                                    DeviceTier.ULTRA_FLAGSHIP -> MaterialTheme.colorScheme.onPrimaryContainer
                                    DeviceTier.MID_RANGE -> MaterialTheme.colorScheme.onSecondaryContainer
                                    DeviceTier.ENTRY_LOW_RAM -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }

                    capabilities?.let { caps ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "${caps.tier.displayName} · Recommended: ${caps.recommendedAsrModel.shortLabel} (${caps.recommendedThreads} threads)",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (downloadState is ModelDownloadState.Downloading) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val safeTotal = downloadState.totalBytes.coerceAtLeast(1L)
                        val fraction = (downloadState.downloadedBytes.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formatMbProgress(downloadState.downloadedBytes, downloadState.totalBytes),
                                style = VoicePadTabularStyles.scrubberTime,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            TextButton(onClick = viewModel::cancelDownload) {
                                Text("Cancel")
                            }
                        }
                        LinearWavyProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )
                    } else if (downloadState is ModelDownloadState.Verifying) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearWavyProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )
                    } else if (downloadState is ModelDownloadState.Error) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = downloadState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    uiState.integrityReport?.let { report ->
                        Spacer(modifier = Modifier.height(12.dp))
                        IntegrityReportPanel(
                            report = report,
                            onDismiss = viewModel::dismissIntegrityReport,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                haptics.tap()
                                viewModel.verifyIntegrity()
                            },
                            enabled = !uiState.isVerifyingIntegrity && !isBusy,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            if (uiState.isVerifyingIntegrity) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                Icon(Icons.Rounded.VerifiedUser, null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (uiState.isVerifyingIntegrity) "Checking…" else "Verify", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = {
                                haptics.tap()
                                showRedownloadDialog = true
                            },
                            enabled = !uiState.isVerifyingIntegrity && !isBusy,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Icon(
                                imageVector = if (uiState.modelsPresent) Icons.Rounded.Refresh else Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (uiState.modelsPresent) "Re-download" else "Download", maxLines = 1)
                        }
                    }

                    if (uiState.unusedStorageBytes > 0L && !isBusy) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            onClick = {
                                haptics.primaryAction()
                                viewModel.deleteUnusedModels()
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Free unused model storage (${formatFileSize(uiState.unusedStorageBytes)})",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Individual Whisper model tier selection cards
                ExpressiveGroupItem(
                    position = 1,
                    total = 2,
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        WhisperModelVariant.entries.forEach { variant ->
                            val isActive = variant == activeModelVariant
                            val isDownloaded = variant in uiState.downloadedVariants
                            val headroom = capabilities?.headroomFor(variant) ?: ModelHeadroomStatus.SAFE
                            val hasWarning = headroom == ModelHeadroomStatus.EXCEEDS_HEADROOM ||
                                headroom == ModelHeadroomStatus.HIGH_OOM_RISK

                            Surface(
                                onClick = {
                                    if (!isActive && !isBusy) {
                                        haptics.tap()
                                        pendingModelSwitch = variant
                                    }
                                },
                                enabled = !isActive && !isBusy,
                                shape = RoundedCornerShape(18.dp),
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            if (isActive) {
                                                Icon(
                                                    Icons.Rounded.CheckCircle,
                                                    "Active",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            } else if (hasWarning) {
                                                Icon(
                                                    Icons.Rounded.WarningAmber,
                                                    "Warning",
                                                    tint = if (headroom == ModelHeadroomStatus.HIGH_OOM_RISK) {
                                                        MaterialTheme.colorScheme.error
                                                    } else {
                                                        MaterialTheme.colorScheme.tertiary
                                                    },
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            Text(
                                                text = variant.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = formatFileSize(variant.totalBytes),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        ExpressiveTonalPill(
                                            text = when {
                                                isActive && isDownloaded -> "Active"
                                                isActive -> "Active · Missing"
                                                isDownloaded -> "Downloaded"
                                                else -> "Tap to download"
                                            },
                                            containerColor = if (isActive) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.7f)
                                            },
                                            contentColor = if (isActive) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                        ExpressiveTonalPill(
                                            text = "~${formatFileSize(variant.estimatedRamBytes)} RAM",
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.55f),
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        when (headroom) {
                                            ModelHeadroomStatus.RECOMMENDED -> ExpressiveTonalPill(
                                                text = "Recommended",
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                            ModelHeadroomStatus.EXCEEDS_HEADROOM -> ExpressiveTonalPill(
                                                text = "Tight RAM",
                                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                            )
                                            ModelHeadroomStatus.HIGH_OOM_RISK -> ExpressiveTonalPill(
                                                text = "High OOM risk",
                                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                            )
                                            ModelHeadroomStatus.SAFE -> Unit
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Whisper Tuning
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Decoding tuning")
            ExpressiveGroupedColumn {
                ExpressiveGroupItem(
                    position = 0,
                    total = 1,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ExpressiveIconContainer(icon = Icons.Rounded.Tune)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Whisper preset",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = tuning.preset.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            WhisperTuningPreset.BALANCED,
                            WhisperTuningPreset.CONVERSATIONAL,
                            WhisperTuningPreset.DEEP_CONTEXT,
                        ).forEach { preset ->
                            val selected = tuning.preset == preset
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    haptics.tap()
                                    viewModel.applyWhisperTuningPreset(preset)
                                },
                                shape = CircleShape,
                                border = null,
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        onClick = {
                            haptics.tap()
                            showFineTune = !showFineTune
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (tuning.preset == WhisperTuningPreset.CUSTOM) {
                                    "Fine-tune parameters (Custom)"
                                } else {
                                    "Fine-tune parameters"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Icon(
                                imageVector = if (showFineTune) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showFineTune) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showFineTune,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(
                            modifier = Modifier.padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            TuningSliderItem(
                                title = "Chunk window (max length)",
                                helper = "Longer chunks give more context; shorter splits turns faster.",
                                valueLabel = "${tuning.maxChunkSeconds.roundToInt()}s",
                                value = tuning.maxChunkSeconds,
                                valueRange = 6f..30f,
                                onValueChange = { maxSec ->
                                    val snappedMax = maxSec.roundToInt().toFloat()
                                    viewModel.setWhisperChunkWindow(
                                        snappedMax,
                                        tuning.targetChunkSeconds.coerceAtMost(snappedMax),
                                    )
                                },
                            )

                            TuningSliderItem(
                                title = "Preferred split target",
                                helper = "Aims to cut cleanly at pauses near this length.",
                                valueLabel = "${tuning.targetChunkSeconds.roundToInt()}s",
                                value = tuning.targetChunkSeconds.coerceAtMost(tuning.maxChunkSeconds),
                                valueRange = 4f..tuning.maxChunkSeconds.coerceAtLeast(5f),
                                onValueChange = { targetSec ->
                                    viewModel.setWhisperChunkWindow(
                                        tuning.maxChunkSeconds,
                                        targetSec.roundToInt().toFloat(),
                                    )
                                },
                            )

                            TuningSliderItem(
                                title = "Pause detection gap",
                                helper = "Silence length needed before starting a new chunk.",
                                valueLabel = "${tuning.pauseMs} ms",
                                value = tuning.pauseMs.toFloat(),
                                valueRange = 150f..1200f,
                                onValueChange = { ms ->
                                    val snapped = ((ms / 50f).roundToInt() * 50).toLong()
                                    viewModel.setWhisperPauseMs(snapped)
                                },
                            )

                            TuningSliderItem(
                                title = "Tail padding",
                                helper = "Extra quiet frames after a chunk so final syllables aren't clipped.",
                                valueLabel = "${tuning.tailPaddings}",
                                value = tuning.tailPaddings.toFloat(),
                                valueRange = 400f..2500f,
                                onValueChange = { pad ->
                                    val snapped = (pad / 100f).roundToInt() * 100
                                    viewModel.setWhisperTailPaddings(snapped)
                                },
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val effectiveThreads = capabilities?.let { tuning.effectiveThreads(it) }
                                    ?: (tuning.threadCountOverride ?: 4)
                                Text(
                                    text = "CPU threads (${if (tuning.threadCountOverride == null) "Auto · $effectiveThreads" else "$effectiveThreads"})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf<Int?>(null, 2, 4, 6, 8).forEach { count ->
                                        val selected = tuning.threadCountOverride == count
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                haptics.tap()
                                                viewModel.setWhisperThreadCountOverride(count)
                                            },
                                            shape = CircleShape,
                                            border = null,
                                            label = { Text(count?.toString() ?: "Auto") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            ),
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        )
                                    }
                                }
                            }

                            LiquidGlassHairline()

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                                    .clickable {
                                        haptics.toggle()
                                        viewModel.setWhisperFilterHallucinations(!tuning.filterHallucinations)
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Filter silence hallucinations",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Skips phantom phrases like \"Thank you for watching\" during silence.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                androidx.compose.material3.Switch(
                                    checked = tuning.filterHallucinations,
                                    onCheckedChange = null,
                                )
                            }

                            TextButton(
                                onClick = {
                                    haptics.tap()
                                    viewModel.resetWhisperTuning()
                                },
                                modifier = Modifier.align(Alignment.End),
                            ) {
                                Text("Reset defaults")
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }

    if (showLanguageSheet) {
        LanguageSelectorBottomSheet(
            selectedLanguageCode = prefs.defaultLanguage,
            selectedTask = prefs.defaultTask,
            onSelect = { code, task ->
                viewModel.setDefaultLanguageAndTask(code, task)
                showLanguageSheet = false
            },
            onDismiss = { showLanguageSheet = false },
            showTaskToggle = true,
        )
    }

    pendingModelSwitch?.let { switchTarget ->
        ModelSwitchDialog(
            switchTarget = switchTarget,
            isDownloaded = switchTarget in uiState.downloadedVariants,
            warningMessage = capabilities?.warningMessageFor(switchTarget),
            onConfirm = {
                pendingModelSwitch = null
                viewModel.selectModelVariant(switchTarget, startDownloadIfMissing = true)
            },
            onDismiss = { pendingModelSwitch = null },
        )
    }

    if (showRedownloadDialog) {
        AlertDialog(
            onDismissRequest = { showRedownloadDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = "Re-download model?",
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = "This removes local ${activeModelVariant.displayName} files and downloads ${formatFileSize(activeModelVariant.totalBytes)} again with SHA-256 verification.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRedownloadDialog = false
                        viewModel.redownloadModels()
                    },
                    shape = CircleShape,
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                ) {
                    Text("Re-download")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRedownloadDialog = false }, shape = CircleShape) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun TuningSliderItem(
    title: String,
    helper: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            ExpressiveTonalPill(
                text = valueLabel,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = helper,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ExpressiveSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiVoiceSettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = rememberVoicePadHaptics()
    val prefs = uiState.preferences
    val tuning = prefs.whisperTuning
    val sizeLabel = formatFileSize(AiTitleEngine.EXPECTED_BYTES)
    val ramLabel = formatFileSize(AiTitleEngine.ESTIMATED_RAM_BYTES)
    val speakerReady = uiState.speakerModelState is SpeakerModelState.Ready

    SettingsScaffold(
        title = "AI & Voice Features",
        subtitle = "Optional offline packs for titles and speakers",
        onNavigateBack = onNavigateBack,
    ) {
        // Auto-Titling
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Smart recording titles")
            ExpressiveGroupedColumn {
                ExpressiveSwitchRow(
                    position = 0,
                    total = if (prefs.autoTitleFromTranscript) 3 else 1,
                    title = "Auto-title from transcript",
                    subtitle = if (prefs.autoTitleFromTranscript) {
                        "Names new recordings without overwriting manual edits"
                    } else {
                        "Uses timestamp names until you rename recordings"
                    },
                    checked = prefs.autoTitleFromTranscript,
                    icon = Icons.Rounded.AutoAwesome,
                    onCheckedChange = viewModel::setAutoTitleFromTranscript,
                )

                if (prefs.autoTitleFromTranscript) {
                    val useAi = prefs.useAiTitleGenerator
                    ExpressiveGroupItem(
                        position = 1,
                        total = 3,
                        containerColor = if (!useAi) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            expressiveCardContainerColor()
                        },
                        onClick = {
                            haptics.tap()
                            viewModel.setUseAiTitleGenerator(false)
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 68.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(selected = !useAi, onClick = null)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Instant built-in",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Fast keyword titles using zero extra storage",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            ExpressiveTonalPill(
                                text = "0 MB",
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    ExpressiveGroupItem(
                        position = 2,
                        total = 3,
                        containerColor = if (useAi) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            expressiveCardContainerColor()
                        },
                        onClick = {
                            haptics.tap()
                            viewModel.setUseAiTitleGenerator(true)
                        },
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(selected = useAi, onClick = null)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Gemma 3 270M Instruct",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Summarizes English, Tagalog & Taglish into 3–6 word titles (~$ramLabel RAM)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            ExpressiveTonalPill(
                                text = sizeLabel,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        when (val aiState = uiState.aiTitleModelState) {
                            AiTitleModelState.NotDownloaded -> {
                                Button(
                                    onClick = {
                                        haptics.primaryAction()
                                        viewModel.downloadAiTitleModel()
                                    },
                                    shape = CircleShape,
                                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Download pack ($sizeLabel)")
                                }
                            }

                            is AiTitleModelState.Downloading -> {
                                val total = aiState.totalBytes.coerceAtLeast(1L)
                                val fraction = (aiState.downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                LinearWavyProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = formatMbProgress(aiState.downloadedBytes, aiState.totalBytes),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(onClick = viewModel::cancelAiTitleDownload) {
                                        Text("Cancel")
                                    }
                                }
                            }

                            AiTitleModelState.Verifying -> {
                                LinearWavyProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                )
                                Text(
                                    text = "Verifying SHA-256 checksum…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }

                            is AiTitleModelState.Error -> {
                                Text(
                                    text = aiState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                                FilledTonalButton(
                                    onClick = {
                                        haptics.tap()
                                        viewModel.downloadAiTitleModel()
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text("Retry download")
                                }
                            }

                            AiTitleModelState.Ready -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Ready",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "Installed on device",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            haptics.reject()
                                            viewModel.deleteAiTitleModel()
                                        },
                                    ) {
                                        Text("Remove pack", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Multi-Voice Speaker ID
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Multi-voice speaker ID")
            ExpressiveGroupedColumn {
                ExpressiveSwitchRow(
                    position = 0,
                    total = 2,
                    title = "Label speakers locally",
                    subtitle = if (speakerReady) {
                        "Tags Speaker 1, Speaker 2, etc. on transcripts"
                    } else {
                        "Download the optional ${formatFileSize(SpeakerDiarizerEngine.EXPECTED_BYTES)} voiceprint pack to enable"
                    },
                    checked = tuning.speakerIdentificationEnabled && speakerReady,
                    enabled = speakerReady,
                    icon = Icons.Rounded.RecordVoiceOver,
                    onCheckedChange = viewModel::setSpeakerIdentificationEnabled,
                )

                ExpressiveGroupItem(
                    position = 1,
                    total = 2,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    when (val speakerState = uiState.speakerModelState) {
                        SpeakerModelState.NotDownloaded -> {
                            Button(
                                onClick = {
                                    haptics.primaryAction()
                                    viewModel.downloadSpeakerModel()
                                },
                                shape = CircleShape,
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Download voiceprint pack (${formatFileSize(SpeakerDiarizerEngine.EXPECTED_BYTES)})")
                            }
                        }

                        is SpeakerModelState.Downloading -> {
                            val total = speakerState.totalBytes.coerceAtLeast(1L)
                            val fraction = (speakerState.downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            LinearWavyProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                            Text(
                                text = formatMbProgress(speakerState.downloadedBytes, speakerState.totalBytes),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }

                        SpeakerModelState.Verifying -> {
                            LinearWavyProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                            Text(
                                text = "Verifying SHA-256 checksum…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }

                        is SpeakerModelState.Error -> {
                            Text(
                                text = speakerState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            FilledTonalButton(
                                onClick = {
                                    haptics.tap()
                                    viewModel.downloadSpeakerModel()
                                },
                                shape = CircleShape,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Retry download")
                            }
                        }

                        SpeakerModelState.Ready -> {
                            Text(
                                text = "Speaker separation sensitivity",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    "Fewer" to WhisperTuningConfig.SPEAKER_THRESHOLD_FEWER,
                                    "Balanced" to WhisperTuningConfig.DEFAULT_SPEAKER_THRESHOLD,
                                    "More" to WhisperTuningConfig.SPEAKER_THRESHOLD_MORE,
                                ).forEach { (label, value) ->
                                    val selected = abs(tuning.speakerSensitivityThreshold - value) < 0.04f
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            haptics.tap()
                                            viewModel.setSpeakerSensitivityThreshold(value)
                                        },
                                        shape = CircleShape,
                                        border = null,
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        ),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(
                                onClick = {
                                    haptics.reject()
                                    viewModel.deleteSpeakerModel()
                                },
                                modifier = Modifier.align(Alignment.End),
                            ) {
                                Text("Remove pack", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
fun GroupsSettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = rememberVoicePadHaptics()
    val isDark = LocalIsDarkTheme.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<RecordingGroupEntity?>(null) }

    SettingsScaffold(
        title = "Groups",
        subtitle = "Color-coded categories for recordings",
        onNavigateBack = onNavigateBack,
        floatingActionButton = {
            LiquidGlassPill(
                onClick = {
                    haptics.tap()
                    showCreateDialog = true
                },
                variant = LiquidGlassVariant.TINTED,
                tintColor = MaterialTheme.colorScheme.primary,
                elevation = 6.dp,
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 16.dp),
                modifier = Modifier.defaultMinSize(minHeight = 56.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("New group", style = MaterialTheme.typography.labelLarge)
            }
        },
    ) {
        if (uiState.groups.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(MaterialShapes.Cookie7Sided.toShape())
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Text(
                        text = "No groups yet",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Organize meetings, lectures, or ideas with color-coded labels. Deleting a group keeps every recording safe.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            ExpressiveGroupedColumn {
                uiState.groups.forEachIndexed { index, group ->
                    val accent = groupColorFor(group.colorKey, isDark)
                    ExpressiveGroupItem(
                        position = index,
                        total = uiState.groups.size,
                        onClick = {
                            haptics.tap()
                            editingGroup = group
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 68.dp)
                                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accent.copy(alpha = if (isDark) 0.22f else 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = groupIconFor(group.iconKey),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Text(
                                text = group.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    haptics.tap()
                                    editingGroup = group
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit ${group.name}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptics.reject()
                                    viewModel.deleteGroup(group.id)
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete ${group.name}",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = "Deleting a group only unassigns recordings — audio files are never removed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        Spacer(modifier = Modifier.height(84.dp))
    }

    if (showCreateDialog) {
        CreateOrEditGroupDialog(
            onConfirm = { name, colorKey, iconKey ->
                showCreateDialog = false
                viewModel.createGroup(name, colorKey, iconKey)
            },
            onDismiss = { showCreateDialog = false },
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
}

@Composable
fun UpdatesAboutSettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val capabilities = uiState.deviceCapabilities
    var showChangelogsSheet by rememberSaveable { mutableStateOf(false) }

    SettingsScaffold(
        title = "Updates & About",
        subtitle = "Release channel and device diagnostics",
        onNavigateBack = onNavigateBack,
    ) {
        // Hero SoftBurst badge
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(MaterialShapes.SoftBurst.toShape())
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(34.dp),
                    )
                }
                Text(
                    text = "VoicePad",
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                ExpressiveTonalPill(
                    text = "Version ${BuildConfig.VERSION_NAME}",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }

        // Software update controls
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Software updates")
            ExpressiveGroupedColumn {
                ExpressiveGroupItem(
                    position = 0,
                    total = 2,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    UpdateDownloadCard(
                        updateState = uiState.updateState,
                        currentVersion = BuildConfig.VERSION_NAME,
                        canInstallPackages = viewModel::canRequestPackageInstalls,
                        onCheckUpdates = viewModel::checkForUpdates,
                        onDownloadUpdate = viewModel::downloadUpdate,
                        onInstallApk = { apkFile ->
                            runCatching { context.startActivity(viewModel.createInstallIntent(apkFile)) }
                        },
                        onDismissError = viewModel::dismissUpdateError,
                        onOpenChangelogs = {
                            if (uiState.releases.isEmpty()) viewModel.checkForUpdates()
                            showChangelogsSheet = true
                        },
                    )
                }

                ExpressiveNavRow(
                    position = 1,
                    total = 2,
                    title = "View changelogs",
                    subtitle = "Release notes & previous builds from GitHub",
                    icon = Icons.Rounded.History,
                    onClick = {
                        if (uiState.releases.isEmpty()) viewModel.checkForUpdates()
                        showChangelogsSheet = true
                    },
                )
            }
        }

        // Device hardware key-value rows
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Device & runtime")
            val rows = buildList {
                capabilities?.let {
                    add("Device tier" to it.tier.displayName)
                    add("Hardware profile" to it.formattedSummary())
                    add("Recommended model" to "${it.recommendedAsrModel.shortLabel} (${it.recommendedThreads} threads)")
                }
                add("Audio formats" to "Opus · AAC · MP3")
                add("Speech engine" to "100% offline · sherpa-onnx")
            }
            ExpressiveGroupedColumn {
                rows.forEachIndexed { index, (label, value) ->
                    ExpressiveGroupItem(
                        position = index,
                        total = rows.size,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 12.dp),
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }

    if (showChangelogsSheet) {
        ChangelogsBottomSheet(
            releases = uiState.releases,
            currentVersion = BuildConfig.VERSION_NAME,
            onCheckUpdates = viewModel::checkForUpdates,
            onSelectReleaseToDownload = viewModel::downloadUpdate,
            onDismiss = { showChangelogsSheet = false },
        )
    }
}

@Composable
private fun ModelSwitchDialog(
    switchTarget: WhisperModelVariant,
    isDownloaded: Boolean,
    warningMessage: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(28.dp),
        tonalElevation = 0.dp,
        title = {
            Text(
                text = if (isDownloaded) "Switch to ${switchTarget.displayName}?" else "Download ${switchTarget.displayName}?",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isDownloaded) {
                        "${switchTarget.displayName} (~${formatFileSize(switchTarget.estimatedRamBytes)} RAM) is ready on this device."
                    } else {
                        "Downloads ${formatFileSize(switchTarget.totalBytes)} (~${formatFileSize(switchTarget.estimatedRamBytes)} RAM) with SHA-256 verification."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (warningMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = warningMessage,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
            ) {
                Text(
                    when {
                        isDownloaded && warningMessage != null -> "Switch anyway"
                        isDownloaded -> "Switch"
                        warningMessage != null -> "Download anyway"
                        else -> "Switch & download"
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun IntegrityReportPanel(
    report: IntegrityReport,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (report.allValid) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
        },
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (report.allValid) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (report.allValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (report.allValid) "All checksums match" else "Integrity issue detected",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Dismiss report",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(modifier = Modifier.padding(end = 10.dp)) {
                report.files.forEachIndexed { index, status ->
                    val isValid = status.exists && status.sizeMatches && status.sha256Matches
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = status.fileName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when {
                                    !status.exists -> "Missing"
                                    !status.sizeMatches -> "Size mismatch"
                                    !status.sha256Matches -> "SHA-256 mismatch"
                                    else -> "SHA-256 OK"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )
                        }
                        Text(
                            text = formatFileSize(status.actualBytes),
                            style = VoicePadTabularStyles.scrubberTime,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (index < report.files.lastIndex) {
                        LiquidGlassHairline()
                    }
                }
            }
        }
    }
}
