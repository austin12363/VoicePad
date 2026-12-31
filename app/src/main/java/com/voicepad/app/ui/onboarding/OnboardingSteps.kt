package com.voicepad.app.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.voicepad.app.audio.MicrophoneCapabilities
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.DeviceTier
import com.voicepad.app.model.ModelDownloadState
import com.voicepad.app.model.ModelHeadroomStatus
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.model.WhisperModelVariant
import com.voicepad.app.speech.AiTitleEngine
import com.voicepad.app.speech.AiTitleModelState
import com.voicepad.app.ui.components.ExpressiveGroupItem
import com.voicepad.app.ui.components.ExpressiveGroupedColumn
import com.voicepad.app.ui.components.ExpressiveIconContainer
import com.voicepad.app.ui.components.ExpressiveNavRow
import com.voicepad.app.ui.components.ExpressiveSectionHeader
import com.voicepad.app.ui.components.ExpressiveSwitchRow
import com.voicepad.app.ui.components.ExpressiveTonalPill
import com.voicepad.app.ui.components.LanguageBadge
import com.voicepad.app.ui.components.LanguageSelectorBottomSheet
import com.voicepad.app.ui.components.rememberVoicePadHaptics
import com.voicepad.app.ui.theme.LocalReducedMotion
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.ui.theme.expressiveCardContainerColor
import com.voicepad.app.util.formatFileSize
import com.voicepad.app.util.formatMbProgress

@Composable
internal fun WelcomeStep(
    onGetStarted: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            StudioBrandGlyph(modifier = Modifier.size(88.dp))
            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "VoicePad",
                style = MaterialTheme.typography.displayMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Private voice notes that transcribe on your phone — built for Taglish, multi-mic stereo, and zero cloud uploads.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(28.dp))

            ExpressiveGroupedColumn {
                val features = listOf(
                    Triple(
                        Icons.Rounded.CloudOff,
                        "100% offline transcription",
                        "Whisper runs locally after setup. Audio never leaves this device.",
                    ),
                    Triple(
                        Icons.Rounded.GraphicEq,
                        "Multi-mic & stereo ready",
                        "Detects built-in and external mics for mono or stereo capture.",
                    ),
                    Triple(
                        Icons.Rounded.RecordVoiceOver,
                        "Multi-voice speaker ID",
                        "Optional on-device voiceprint pack labels speakers in conversations.",
                    ),
                    Triple(
                        Icons.Rounded.Storage,
                        "Compact Opus, AAC & MP3",
                        "Tune bitrates so long recordings take only megabytes.",
                    ),
                )
                features.forEachIndexed { index, (icon, title, description) ->
                    ExpressiveGroupItem(
                        position = index,
                        total = features.size,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ExpressiveIconContainer(icon = icon)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        PrimaryPillButton(
            label = "Get started",
            onClick = onGetStarted,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PermissionsAndHardwareStep(
    isMicGranted: Boolean,
    isNotificationGranted: Boolean,
    micPermanentlyDenied: Boolean,
    deviceCapabilities: DeviceCapabilities?,
    microphoneCapabilities: MicrophoneCapabilities,
    stereoEnabled: Boolean,
    onMicPermissionResult: () -> Unit,
    onNotificationPermissionResult: () -> Unit,
    onMicRequested: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRefreshMics: () -> Unit,
    onToggleStereo: (Boolean) -> Unit,
    onContinue: () -> Unit,
) {
    val haptics = rememberVoicePadHaptics()
    val supportsPostNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val multipleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        if (results.containsKey(Manifest.permission.RECORD_AUDIO)) {
            onMicPermissionResult()
        } else {
            onNotificationPermissionResult()
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        onMicPermissionResult()
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        onNotificationPermissionResult()
    }

    val requestMissing = {
        val missing = buildList {
            if (!isMicGranted) {
                onMicRequested()
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (supportsPostNotifications && !isNotificationGranted) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        when (missing.size) {
            0 -> Unit
            1 -> if (missing.first() == Manifest.permission.RECORD_AUDIO) {
                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            else -> multipleLauncher.launch(missing.toTypedArray())
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Permissions & hardware",
                style = MaterialTheme.typography.headlineLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Grant access and confirm the microphones and memory tier detected on this phone.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(22.dp))
            ExpressiveSectionHeader(title = "Permissions")
            Spacer(modifier = Modifier.height(4.dp))

            val permCount = if (supportsPostNotifications) 2 else 1
            ExpressiveGroupedColumn {
                ExpressiveGroupItem(position = 0, total = permCount) {
                    PermissionItemRow(
                        icon = Icons.Rounded.Mic,
                        title = "Microphone",
                        badgeLabel = "Required",
                        description = "Record voice notes directly on this device.",
                        isGranted = isMicGranted,
                        actionLabel = if (micPermanentlyDenied) "Settings" else "Allow",
                        onAction = {
                            if (micPermanentlyDenied) {
                                onOpenAppSettings()
                            } else {
                                onMicRequested()
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                    )
                }

                if (supportsPostNotifications) {
                    ExpressiveGroupItem(position = 1, total = permCount) {
                        PermissionItemRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Notifications",
                            badgeLabel = "Optional",
                            description = "Show controls during background recording and downloads.",
                            isGranted = isNotificationGranted,
                            actionLabel = "Allow",
                            onAction = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                        )
                    }
                }
            }

            if (micPermanentlyDenied && !isMicGranted) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Microphone access is turned off",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = "Open App Settings, enable Microphone permission, and return here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        FilledTonalButton(
                            onClick = onOpenAppSettings,
                            shape = CircleShape,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open App Settings")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            ExpressiveSectionHeader(title = "Detected hardware")
            Spacer(modifier = Modifier.height(4.dp))

            val hwCount = if (deviceCapabilities != null) 3 else 2
            var hwIdx = 0
            ExpressiveGroupedColumn {
                if (deviceCapabilities != null) {
                    ExpressiveGroupItem(
                        position = hwIdx++,
                        total = hwCount,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                ExpressiveIconContainer(icon = Icons.Rounded.Memory)
                                Column {
                                    Text(
                                        text = deviceCapabilities.tier.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = deviceCapabilities.formattedSummary(),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            ExpressiveTonalPill(
                                text = deviceCapabilities.tier.badgeLabel,
                                containerColor = when (deviceCapabilities.tier) {
                                    DeviceTier.ULTRA_FLAGSHIP -> MaterialTheme.colorScheme.primaryContainer
                                    DeviceTier.MID_RANGE -> MaterialTheme.colorScheme.secondaryContainer
                                    DeviceTier.ENTRY_LOW_RAM -> MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = when (deviceCapabilities.tier) {
                                    DeviceTier.ULTRA_FLAGSHIP -> MaterialTheme.colorScheme.onPrimaryContainer
                                    DeviceTier.MID_RANGE -> MaterialTheme.colorScheme.onSecondaryContainer
                                    DeviceTier.ENTRY_LOW_RAM -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }

                ExpressiveGroupItem(
                    position = hwIdx++,
                    total = hwCount,
                    contentPadding = PaddingValues(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ExpressiveIconContainer(icon = Icons.Rounded.GraphicEq)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Microphones",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = microphoneCapabilities.summaryLabel(),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                haptics.tap()
                                onRefreshMics()
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh microphones",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (microphoneCapabilities.micDetails.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(end = 10.dp),
                        ) {
                            microphoneCapabilities.micDetails.take(4).forEach { mic ->
                                ExpressiveTonalPill(
                                    text = "${mic.locationLabel} · ${mic.directionalityLabel}",
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                ExpressiveSwitchRow(
                    position = hwIdx,
                    total = hwCount,
                    title = "Record in stereo",
                    subtitle = if (microphoneCapabilities.supportsStereoCapture) {
                        "Uses paired mics at 48 kHz for spatial recordings."
                    } else {
                        "This device reports mono-only capture."
                    },
                    checked = stereoEnabled && microphoneCapabilities.supportsStereoCapture,
                    enabled = microphoneCapabilities.supportsStereoCapture,
                    onCheckedChange = onToggleStereo,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
        ) {
            if (!isMicGranted) {
                if (micPermanentlyDenied) {
                    PrimaryPillButton(
                        label = "Open App Settings",
                        onClick = onOpenAppSettings,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    PrimaryPillButton(
                        label = if (supportsPostNotifications && !isNotificationGranted) {
                            "Grant permissions"
                        } else {
                            "Allow microphone"
                        },
                        onClick = requestMissing,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                PrimaryPillButton(
                    label = "Continue",
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun PermissionItemRow(
    icon: ImageVector,
    title: String,
    badgeLabel: String,
    description: String,
    isGranted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val haptics = rememberVoicePadHaptics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 72.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExpressiveIconContainer(
            icon = if (isGranted) Icons.Rounded.Check else icon,
            containerColor = if (isGranted) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (isGranted) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                ExpressiveTonalPill(
                    text = badgeLabel,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isGranted) {
            Text(
                text = "Granted",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            FilledTonalButton(
                onClick = {
                    haptics.tap()
                    onAction()
                },
                shape = CircleShape,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpeechEngineAndLanguageStep(
    selectedModelVariant: WhisperModelVariant,
    deviceCapabilities: DeviceCapabilities?,
    selectedLanguage: String,
    selectedTask: String,
    downloadState: ModelDownloadState,
    isModelReady: Boolean,
    useAiTitleGenerator: Boolean,
    aiTitleModelState: AiTitleModelState,
    onSelectVariant: (WhisperModelVariant) -> Unit,
    onSelectLanguageAndTask: (languageCode: String, task: String) -> Unit,
    onSelectInstantTitles: () -> Unit,
    onSelectAiTitles: () -> Unit,
    onDownloadAiTitleModel: () -> Unit,
    onCancelAiTitleDownload: () -> Unit,
    onRetryOrStart: () -> Unit,
    onCancel: () -> Unit,
    onContinue: () -> Unit,
) {
    val haptics = rememberVoicePadHaptics()
    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }
    val normalizedCode = selectedLanguage.trim().lowercase()
    val pinnedLanguages = remember { WhisperLanguages.PINNED_LANGUAGES }
    val isDownloadingOrVerifying =
        downloadState is ModelDownloadState.Downloading || downloadState is ModelDownloadState.Verifying

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Speech engine & language",
                style = MaterialTheme.typography.headlineLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Pick your offline Whisper model and default language. VoicePad recommends a safe tier for your phone.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(22.dp))
            ExpressiveSectionHeader(title = "Whisper model")
            Spacer(modifier = Modifier.height(4.dp))

            ExpressiveGroupedColumn {
                val variants = WhisperModelVariant.entries
                variants.forEachIndexed { index, variant ->
                    val headroom = deviceCapabilities?.headroomFor(variant) ?: ModelHeadroomStatus.SAFE
                    val warning = deviceCapabilities?.warningMessageFor(variant)
                    val isSelected = selectedModelVariant == variant
                    ConnectedModelChoiceCard(
                        variant = variant,
                        headroom = headroom,
                        warningMessage = warning,
                        isSelected = isSelected,
                        enabled = !isDownloadingOrVerifying,
                        position = index,
                        total = variants.size,
                        onClick = {
                            haptics.tap()
                            onSelectVariant(variant)
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            ModelDownloadStatusCard(
                variant = selectedModelVariant,
                downloadState = downloadState,
                isModelReady = isModelReady,
                onRetryOrStart = onRetryOrStart,
                onCancel = onCancel,
            )

            Spacer(modifier = Modifier.height(22.dp))
            ExpressiveSectionHeader(title = "Auto-titling (optional)")
            Spacer(modifier = Modifier.height(4.dp))

            AutoTitlingChoiceGroup(
                useAiTitleGenerator = useAiTitleGenerator,
                aiTitleModelState = aiTitleModelState,
                onSelectInstantTitles = {
                    haptics.tap()
                    onSelectInstantTitles()
                },
                onSelectAiTitles = {
                    haptics.tap()
                    onSelectAiTitles()
                },
                onDownloadAiTitleModel = onDownloadAiTitleModel,
                onCancelAiTitleDownload = onCancelAiTitleDownload,
            )

            Spacer(modifier = Modifier.height(22.dp))
            ExpressiveSectionHeader(title = "Default language")
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pinnedLanguages.forEach { language ->
                    val isSelected = language.code.lowercase() == normalizedCode
                    val label = when {
                        language.code.isEmpty() -> language.displayName
                        language.code.contains(',') -> language.displayName
                        else -> "${language.displayName} (${language.code})"
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            haptics.tap()
                            onSelectLanguageAndTask(language.code, selectedTask)
                        },
                        shape = CircleShape,
                        border = null,
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            ExpressiveGroupedColumn {
                ExpressiveNavRow(
                    position = 0,
                    total = 2,
                    title = WhisperLanguages.displayNameFor(selectedLanguage),
                    subtitle = "Browse all 99+ Whisper languages",
                    trailing = {
                        LanguageBadge(languageCode = selectedLanguage)
                    },
                    onClick = { showLanguageSheet = true },
                )

                ExpressiveGroupItem(
                    position = 1,
                    total = 2,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ONBOARDING_TASK_OPTIONS.forEachIndexed { index, (taskValue, label) ->
                            SegmentedButton(
                                selected = selectedTask == taskValue,
                                onClick = {
                                    haptics.tap()
                                    onSelectLanguageAndTask(selectedLanguage, taskValue)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ONBOARDING_TASK_OPTIONS.size,
                                ),
                                border = BorderStroke(0.dp, Color.Transparent),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    activeBorderColor = Color.Transparent,
                                    inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    inactiveBorderColor = Color.Transparent,
                                ),
                                icon = {},
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (selectedTask == UserPreferencesRepository.TASK_TRANSLATE) {
                            "Translates spoken audio into English text."
                        } else {
                            "Preserves the spoken language mix, including natural Taglish."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        // Continue stays gated ONLY on Whisper isModelReady (optional AI titler never blocks setup)
        PrimaryPillButton(
            label = "Continue",
            onClick = onContinue,
            enabled = isModelReady,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
        )
    }

    if (showLanguageSheet) {
        LanguageSelectorBottomSheet(
            selectedLanguageCode = selectedLanguage,
            selectedTask = selectedTask,
            onSelect = { code, task ->
                onSelectLanguageAndTask(code, task)
                showLanguageSheet = false
            },
            onDismiss = { showLanguageSheet = false },
            showTaskToggle = true,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConnectedModelChoiceCard(
    variant: WhisperModelVariant,
    headroom: ModelHeadroomStatus,
    warningMessage: String?,
    isSelected: Boolean,
    enabled: Boolean,
    position: Int,
    total: Int,
    onClick: () -> Unit,
) {
    val hasWarning = headroom == ModelHeadroomStatus.EXCEEDS_HEADROOM ||
        headroom == ModelHeadroomStatus.HIGH_OOM_RISK
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        expressiveCardContainerColor()
    }

    ExpressiveGroupItem(
        position = position,
        total = total,
        containerColor = containerColor,
        enabled = enabled,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                } else if (hasWarning) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = "Memory warning",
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
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = formatFileSize(variant.totalBytes),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = variant.tagline,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ExpressiveTonalPill(
                text = "~${formatFileSize(variant.estimatedRamBytes)} RAM",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val (badgeLabel, bg, fg) = when (headroom) {
                ModelHeadroomStatus.RECOMMENDED -> Triple(
                    "Recommended",
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.onSecondaryContainer,
                )
                ModelHeadroomStatus.SAFE -> Triple(
                    "Safe",
                    MaterialTheme.colorScheme.surfaceContainerHigh,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ModelHeadroomStatus.EXCEEDS_HEADROOM -> Triple(
                    "Tight RAM",
                    MaterialTheme.colorScheme.tertiaryContainer,
                    MaterialTheme.colorScheme.onTertiaryContainer,
                )
                ModelHeadroomStatus.HIGH_OOM_RISK -> Triple(
                    "High OOM risk",
                    MaterialTheme.colorScheme.errorContainer,
                    MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            ExpressiveTonalPill(text = badgeLabel, containerColor = bg, contentColor = fg)
        }

        if (warningMessage != null && isSelected) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = warningMessage,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = if (headroom == ModelHeadroomStatus.HIGH_OOM_RISK) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.tertiary
                },
            )
        }
    }
}

@Composable
private fun ModelDownloadStatusCard(
    variant: WhisperModelVariant,
    downloadState: ModelDownloadState,
    isModelReady: Boolean,
    onRetryOrStart: () -> Unit,
    onCancel: () -> Unit,
) {
    val haptics = rememberVoicePadHaptics()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = when {
            isModelReady -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            downloadState is ModelDownloadState.Error -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                downloadState is ModelDownloadState.Downloading -> {
                    val safeTotal = downloadState.totalBytes.coerceAtLeast(1L)
                    val fraction = (downloadState.downloadedBytes.toFloat() / safeTotal.toFloat())
                        .coerceIn(0f, 1f)
                    val percent = (fraction * 100f).toInt().coerceIn(0, 100)
                    val displayIndex = (downloadState.currentFileIndex + 1)
                        .coerceIn(1, downloadState.totalFiles.coerceAtLeast(1))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatMbProgress(downloadState.downloadedBytes, downloadState.totalBytes),
                            style = VoicePadTabularStyles.scrubberTime,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ExpressiveTonalPill(
                            text = "$percent%",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    LinearWavyProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "File $displayIndex/${downloadState.totalFiles} · ${downloadState.currentFileName}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onCancel) {
                            Text("Cancel")
                        }
                    }
                }

                downloadState is ModelDownloadState.Verifying -> {
                    Text(
                        text = "Verifying SHA-256 · ${downloadState.currentFileName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    LinearWavyProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                }

                isModelReady -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Ready",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${variant.shortLabel} verified on device",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${formatFileSize(variant.totalBytes)} ready for 100% offline transcription.",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                downloadState is ModelDownloadState.Error -> {
                    Text(
                        text = downloadState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Button(
                        onClick = {
                            haptics.primaryAction()
                            onRetryOrStart()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry download")
                    }
                }

                else -> {
                    Text(
                        text = "Downloads ${formatFileSize(variant.totalBytes)} once with SHA-256 verification. Resumes safely if interrupted.",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {
                            haptics.primaryAction()
                            onRetryOrStart()
                        },
                        shape = CircleShape,
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Download ${variant.shortLabel} (${formatFileSize(variant.totalBytes)})")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoTitlingChoiceGroup(
    useAiTitleGenerator: Boolean,
    aiTitleModelState: AiTitleModelState,
    onSelectInstantTitles: () -> Unit,
    onSelectAiTitles: () -> Unit,
    onDownloadAiTitleModel: () -> Unit,
    onCancelAiTitleDownload: () -> Unit,
) {
    val haptics = rememberVoicePadHaptics()
    val instantSelected = !useAiTitleGenerator
    val aiSelected = useAiTitleGenerator
    val aiSizeLabel = formatFileSize(AiTitleEngine.EXPECTED_BYTES)
    val aiRamLabel = formatFileSize(AiTitleEngine.ESTIMATED_RAM_BYTES)

    ExpressiveGroupedColumn {
        // Card 0: Instant built-in heuristic titler
        ExpressiveGroupItem(
            position = 0,
            total = 2,
            containerColor = if (instantSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                expressiveCardContainerColor()
            },
            onClick = onSelectInstantTitles,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (instantSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = "Instant titles (built-in)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "0 MB",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Instant offline headline from your transcript. Works on every phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ExpressiveTonalPill(
                    text = "Default",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                ExpressiveTonalPill(
                    text = "Zero RAM",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Card 1: Optional Gemma 3 270M Instruct AI Smart Titles
        ExpressiveGroupItem(
            position = 1,
            total = 2,
            containerColor = if (aiSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                expressiveCardContainerColor()
            },
            onClick = onSelectAiTitles,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (aiSelected) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.AutoAwesome
                        },
                        contentDescription = if (aiSelected) "Selected" else null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "AI smart titles (Gemma 3 270M)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = aiSizeLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Summarizes English, Tagalog & Taglish notes into natural 3–6 word titles. Falls back to Instant titles if skipped.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ExpressiveTonalPill(
                    text = "Optional",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ExpressiveTonalPill(
                    text = "~$aiRamLabel RAM",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            when (aiTitleModelState) {
                AiTitleModelState.NotDownloaded -> {
                    if (aiSelected) {
                        Button(
                            onClick = {
                                haptics.primaryAction()
                                onDownloadAiTitleModel()
                            },
                            shape = CircleShape,
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download $aiSizeLabel")
                        }
                    } else {
                        FilledTonalButton(
                            onClick = {
                                haptics.primaryAction()
                                onDownloadAiTitleModel()
                            },
                            shape = CircleShape,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download $aiSizeLabel")
                        }
                    }
                }

                is AiTitleModelState.Downloading -> {
                    val safeTotal = aiTitleModelState.totalBytes.coerceAtLeast(1L)
                    val fraction = (aiTitleModelState.downloadedBytes.toFloat() / safeTotal.toFloat())
                        .coerceIn(0f, 1f)
                    val percent = (fraction * 100f).toInt().coerceIn(0, 100)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatMbProgress(aiTitleModelState.downloadedBytes, aiTitleModelState.totalBytes),
                            style = VoicePadTabularStyles.scrubberTime,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ExpressiveTonalPill(
                            text = "$percent%",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearWavyProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onCancelAiTitleDownload) {
                            Text("Cancel")
                        }
                    }
                }

                AiTitleModelState.Verifying -> {
                    Text(
                        text = "Verifying SHA-256 checksum…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearWavyProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                }

                AiTitleModelState.Ready -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Ready",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Gemma 3 270M ready",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                is AiTitleModelState.Error -> {
                    Text(
                        text = aiTitleModelState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = {
                            haptics.tap()
                            onDownloadAiTitleModel()
                        },
                        shape = CircleShape,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReadyStep(
    selfCheckState: SelfCheckState,
    selectedModelVariant: WhisperModelVariant,
    selectedLanguage: String,
    selectedTask: String,
    stereoEnabled: Boolean,
    deviceCapabilities: DeviceCapabilities?,
    useAiTitleGenerator: Boolean,
    aiTitleModelState: AiTitleModelState,
    onRetry: () -> Unit,
    onFinish: () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val haptics = rememberVoicePadHaptics()
    val taskLabel = if (selectedTask == UserPreferencesRepository.TASK_TRANSLATE) {
        "Translate to EN"
    } else {
        "Transcribe"
    }
    val aiTitlesActive = useAiTitleGenerator && aiTitleModelState is AiTitleModelState.Ready

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (selfCheckState) {
                SelfCheckState.Idle,
                SelfCheckState.Running,
                -> {
                    if (reducedMotion) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(MaterialShapes.SoftBurst.toShape())
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    } else {
                        ContainedLoadingIndicator(
                            modifier = Modifier.size(84.dp),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            indicatorColor = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "Checking offline engine",
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Verifying ${selectedModelVariant.displayName} loads cleanly in memory.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                SelfCheckState.Passed -> {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(MaterialShapes.SoftBurst.toShape())
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Verified",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "Ready to record",
                        style = MaterialTheme.typography.headlineLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Everything runs 100% locally. You can add groups, tune Whisper, or enable speaker ID anytime in Settings.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        FlowRow(
                            modifier = Modifier.padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LanguageBadge(languageCode = selectedLanguage)
                            ExpressiveTonalPill(
                                text = taskLabel,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            ExpressiveTonalPill(
                                text = selectedModelVariant.shortLabel,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            ExpressiveTonalPill(
                                text = if (aiTitlesActive) "AI titles" else "Instant titles",
                                containerColor = if (aiTitlesActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (aiTitlesActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            ExpressiveTonalPill(
                                text = if (stereoEnabled) "Stereo" else "Mono",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            deviceCapabilities?.let {
                                ExpressiveTonalPill(
                                    text = it.tier.badgeLabel,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                is SelfCheckState.Failed -> {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(MaterialShapes.Cookie7Sided.toShape())
                            .background(MaterialTheme.colorScheme.errorContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Self-check failed",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "Engine check failed",
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = selfCheckState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    FilledTonalButton(
                        onClick = {
                            haptics.tap()
                            onRetry()
                        },
                        shape = CircleShape,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Retry check")
                    }
                }
            }
        }

        PrimaryPillButton(
            label = "Open VoicePad",
            onClick = {
                haptics.primaryAction()
                onFinish()
            },
            enabled = selfCheckState is SelfCheckState.Passed,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
        )
    }
}

@Composable
private fun StudioBrandGlyph(modifier: Modifier = Modifier) {
    val containerColor = MaterialTheme.colorScheme.primaryContainer
    val barColor = MaterialTheme.colorScheme.primary
    val accentColor = MaterialTheme.colorScheme.onPrimaryContainer

    Box(
        modifier = modifier
            .clip(MaterialShapes.Cookie9Sided.toShape())
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
        ) {
            val fractions = floatArrayOf(0.36f, 0.72f, 1.0f, 0.62f, 0.30f)
            val count = fractions.size
            val gap = size.width * 0.09f
            val barWidth = (size.width - gap * (count - 1)) / count
            val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

            fractions.forEachIndexed { index, fraction ->
                val barHeight = size.height * fraction
                val x = index * (barWidth + gap)
                val y = (size.height - barHeight) / 2f
                drawRoundRect(
                    color = if (index == 2) barColor else accentColor.copy(alpha = 0.78f),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = radius,
                )
            }
        }
    }
}

@Composable
internal fun PrimaryPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = rememberVoicePadHaptics()
    Button(
        onClick = {
            haptics.primaryAction()
            onClick()
        },
        enabled = enabled,
        modifier = modifier.height(56.dp),
        shape = CircleShape,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp,
            hoveredElevation = 0.dp,
            focusedElevation = 0.dp,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
        )
    }
}

private val ONBOARDING_TASK_OPTIONS = listOf(
    UserPreferencesRepository.TASK_TRANSCRIBE to "Transcribe",
    UserPreferencesRepository.TASK_TRANSLATE to "Translate to English",
)
