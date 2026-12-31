package com.voicepad.app.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Shape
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
import com.voicepad.app.ui.components.LanguageBadge
import com.voicepad.app.ui.components.LanguageSelectorBottomSheet
import com.voicepad.app.ui.theme.VoicePadTabularStyles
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
            StudioBrandGlyph(modifier = Modifier.size(72.dp))
            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "VoicePad",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Private voice notes that transcribe on your phone — built for Taglish, multi-mic stereo, and zero cloud uploads.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(28.dp))

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val features = listOf(
                    Triple(
                        Icons.Rounded.CloudOff,
                        "100% offline transcription",
                        "Whisper runs locally after setup. Audio never leaves this device.",
                    ),
                    Triple(
                        Icons.Rounded.GraphicEq,
                        "Multi-mic & stereo ready",
                        "Detects built-in and external mics for mono or true stereo capture.",
                    ),
                    Triple(
                        Icons.Rounded.RecordVoiceOver,
                        "Multi-voice speaker ID",
                        "Optional on-device voiceprint pack labels speakers in conversations.",
                    ),
                    Triple(
                        Icons.Rounded.Storage,
                        "Compact Opus, AAC & MP3",
                        "Tune bitrates so long recordings take only megabytes, not gigabytes.",
                    ),
                )
                features.forEachIndexed { index, (icon, title, description) ->
                    Surface(
                        shape = connectedItemShape(index, features.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            TonalIconBadge(icon = icon)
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
            label = "Get Started",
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
                text = "Permissions & Hardware",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Grant access and verify the microphones and memory tier detected on this phone.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(22.dp))
            StepSectionLabel("PERMISSIONS")
            Spacer(modifier = Modifier.height(8.dp))

            val permCount = if (supportsPostNotifications) 2 else 1
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Surface(
                    shape = connectedItemShape(0, permCount),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PermissionItemRow(
                        icon = Icons.Rounded.Mic,
                        title = "Microphone",
                        badgeLabel = "REQUIRED",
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
                    Surface(
                        shape = connectedItemShape(1, permCount),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PermissionItemRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Notifications",
                            badgeLabel = "OPTIONAL",
                            description = "Show controls during background recording & downloads.",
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
                    shape = RoundedCornerShape(20.dp),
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
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = "Open App Settings, enable Microphone permission, and return here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        OutlinedButton(
                            onClick = onOpenAppSettings,
                            shape = CircleShape,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.45f),
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open App Settings")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            StepSectionLabel("DETECTED HARDWARE")
            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val hwCardCount = if (deviceCapabilities != null) 2 else 1
                var cardIdx = 0

                if (deviceCapabilities != null) {
                    Surface(
                        shape = connectedItemShape(cardIdx++, hwCardCount),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TonalIconBadge(icon = Icons.Rounded.Memory)
                                    Column {
                                        Text(
                                            text = deviceCapabilities.tier.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = deviceCapabilities.formattedSummary(),
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                MonoStatusPill(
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
                }

                // Microphones & Stereo toggle
                Surface(
                    shape = connectedItemShape(cardIdx, hwCardCount),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TonalIconBadge(icon = Icons.Rounded.GraphicEq)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Microphones",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = microphoneCapabilities.summaryLabel(),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = onRefreshMics,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh microphones",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        if (microphoneCapabilities.micDetails.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                microphoneCapabilities.micDetails.take(4).forEach { mic ->
                                    MonoStatusPill(
                                        text = "${mic.locationLabel} · ${mic.directionalityLabel}",
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = microphoneCapabilities.supportsStereoCapture) {
                                    onToggleStereo(!stereoEnabled)
                                }
                                .padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Record in Stereo",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (microphoneCapabilities.supportsStereoCapture) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Text(
                                    text = if (microphoneCapabilities.supportsStereoCapture) {
                                        "Uses paired mics at 48 kHz for spatial recordings."
                                    } else {
                                        "This device reports mono-only capture."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = stereoEnabled && microphoneCapabilities.supportsStereoCapture,
                                onCheckedChange = onToggleStereo,
                                enabled = microphoneCapabilities.supportsStereoCapture,
                            )
                        }
                    }
                }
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
                            "Grant Permissions"
                        } else {
                            "Allow Microphone"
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TonalIconBadge(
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
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                MonoStatusPill(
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
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            OutlinedButton(
                onClick = onAction,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                text = "Speech Engine & Language",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Pick your offline Whisper model and default language. VoicePad recommends a safe tier for your phone.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(22.dp))
            StepSectionLabel("WHISPER MODEL")
            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
                        shape = connectedItemShape(index, variants.size),
                        onClick = { onSelectVariant(variant) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            ModelDownloadStatusCard(
                variant = selectedModelVariant,
                downloadState = downloadState,
                isModelReady = isModelReady,
                onRetryOrStart = onRetryOrStart,
                onCancel = onCancel,
            )

            Spacer(modifier = Modifier.height(22.dp))
            StepSectionLabel("AUTO-TITLING (OPTIONAL)")
            Spacer(modifier = Modifier.height(8.dp))

            AutoTitlingChoiceGroup(
                useAiTitleGenerator = useAiTitleGenerator,
                aiTitleModelState = aiTitleModelState,
                onSelectInstantTitles = onSelectInstantTitles,
                onSelectAiTitles = onSelectAiTitles,
                onDownloadAiTitleModel = onDownloadAiTitleModel,
                onCancelAiTitleDownload = onCancelAiTitleDownload,
            )

            Spacer(modifier = Modifier.height(22.dp))
            StepSectionLabel("DEFAULT LANGUAGE")
            Spacer(modifier = Modifier.height(8.dp))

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
                        onClick = { onSelectLanguageAndTask(language.code, selectedTask) },
                        shape = CircleShape,
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            borderWidth = 1.dp,
                            selectedBorderWidth = 1.dp,
                        ),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Surface(
                    onClick = { showLanguageSheet = true },
                    shape = connectedItemShape(0, 2),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LanguageBadge(languageCode = selectedLanguage)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = WhisperLanguages.displayNameFor(selectedLanguage),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Browse all 99+ Whisper languages",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Choose language",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = connectedItemShape(1, 2),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ONBOARDING_TASK_OPTIONS.forEachIndexed { index, (taskValue, label) ->
                                SegmentedButton(
                                    selected = selectedTask == taskValue,
                                    onClick = { onSelectLanguageAndTask(selectedLanguage, taskValue) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = ONBOARDING_TASK_OPTIONS.size,
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                )
                            }
                        }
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
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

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
    shape: Shape,
    onClick: () -> Unit,
) {
    val hasWarning = headroom == ModelHeadroomStatus.EXCEEDS_HEADROOM ||
        headroom == ModelHeadroomStatus.HIGH_OOM_RISK
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        headroom == ModelHeadroomStatus.HIGH_OOM_RISK -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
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
                            modifier = Modifier.size(17.dp),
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
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatFileSize(variant.totalBytes),
                    style = VoicePadTabularStyles.monoBadge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            Text(
                text = variant.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MonoStatusPill(
                    text = "~${formatFileSize(variant.estimatedRamBytes)} RAM",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val (badgeLabel, bg, fg) = when (headroom) {
                    ModelHeadroomStatus.RECOMMENDED -> Triple(
                        "RECOMMENDED",
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    ModelHeadroomStatus.SAFE -> Triple(
                        "SAFE",
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ModelHeadroomStatus.EXCEEDS_HEADROOM -> Triple(
                        "EXCEEDS HEADROOM",
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    ModelHeadroomStatus.HIGH_OOM_RISK -> Triple(
                        "HIGH OOM RISK",
                        MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                MonoStatusPill(text = badgeLabel, containerColor = bg, contentColor = fg)
            }

            if (warningMessage != null && isSelected) {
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
}

@Composable
private fun ModelDownloadStatusCard(
    variant: WhisperModelVariant,
    downloadState: ModelDownloadState,
    isModelReady: Boolean,
    onRetryOrStart: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = when {
            isModelReady -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            downloadState is ModelDownloadState.Error -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            1.dp,
            when {
                isModelReady -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                downloadState is ModelDownloadState.Error -> MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            },
        ),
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
                        MonoStatusPill(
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
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Button(
                        onClick = onRetryOrStart,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry Download")
                    }
                }

                else -> {
                    Text(
                        text = "Downloads ${formatFileSize(variant.totalBytes)} once with SHA-256 verification. Resumes safely if interrupted.",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onRetryOrStart,
                        shape = CircleShape,
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 0.dp,
                        ),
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
    val instantSelected = !useAiTitleGenerator
    val aiSelected = useAiTitleGenerator
    val aiSizeLabel = formatFileSize(AiTitleEngine.EXPECTED_BYTES)
    val aiRamLabel = formatFileSize(AiTitleEngine.ESTIMATED_RAM_BYTES)

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        // Card 0: Instant built-in heuristic titler
        Surface(
            onClick = onSelectInstantTitles,
            shape = connectedItemShape(0, 2),
            color = if (instantSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            border = BorderStroke(
                width = if (instantSelected) 1.5.dp else 1.dp,
                color = if (instantSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                },
            ),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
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
                            text = "Instant Titles (Built-in)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "0 MB",
                        style = VoicePadTabularStyles.monoBadge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Text(
                    text = "Instant offline headline from your transcript. Works on every phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MonoStatusPill(
                        text = "DEFAULT",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    MonoStatusPill(
                        text = "ZERO RAM",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Card 1: Optional Gemma 3 270M Instruct AI Smart Titles
        Surface(
            onClick = onSelectAiTitles,
            shape = connectedItemShape(1, 2),
            color = if (aiSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            border = BorderStroke(
                width = if (aiSelected) 1.5.dp else 1.dp,
                color = if (aiSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                },
            ),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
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
                            text = "AI Smart Titles (Gemma 3 270M)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = aiSizeLabel,
                        style = VoicePadTabularStyles.monoBadge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                Text(
                    text = "Summarizes English, Tagalog & Taglish notes into natural 3–6 word titles. Falls back to Instant Titles if skipped.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MonoStatusPill(
                        text = "OPTIONAL",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MonoStatusPill(
                        text = "~$aiRamLabel RAM",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                when (aiTitleModelState) {
                    AiTitleModelState.NotDownloaded -> {
                        if (aiSelected) {
                            Button(
                                onClick = onDownloadAiTitleModel,
                                shape = CircleShape,
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            ) {
                                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download $aiSizeLabel")
                            }
                        } else {
                            OutlinedButton(
                                onClick = onDownloadAiTitleModel,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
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
                            MonoStatusPill(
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
                                modifier = Modifier.size(16.dp),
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
                        OutlinedButton(
                            onClick = onDownloadAiTitleModel,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry")
                        }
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
                    LoadingIndicator(
                        modifier = Modifier.size(72.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "Checking offline engine",
                        style = MaterialTheme.typography.headlineMedium,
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
                    Surface(
                        modifier = Modifier.size(80.dp),
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(42.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "Ready to record",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Everything runs 100% locally. You can add groups, tune Whisper Large, or enable multi-voice detection anytime in Settings.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        FlowRow(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LanguageBadge(languageCode = selectedLanguage)
                            MonoStatusPill(
                                text = taskLabel,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            MonoStatusPill(
                                text = selectedModelVariant.shortLabel,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            MonoStatusPill(
                                text = if (aiTitlesActive) "AI TITLES" else "INSTANT TITLES",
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
                            MonoStatusPill(
                                text = if (stereoEnabled) "STEREO" else "MONO",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            deviceCapabilities?.let {
                                MonoStatusPill(
                                    text = it.tier.badgeLabel,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                is SelfCheckState.Failed -> {
                    Surface(
                        modifier = Modifier.size(80.dp),
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Self-check failed",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "Engine check failed",
                        style = MaterialTheme.typography.headlineMedium,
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
                    OutlinedButton(
                        onClick = onRetry,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Retry Check")
                    }
                }
            }
        }

        PrimaryPillButton(
            label = "Open VoicePad",
            onClick = onFinish,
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

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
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
    Button(
        onClick = onClick,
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

@Composable
private fun TonalIconBadge(
    icon: ImageVector,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
    contentColor: Color = MaterialTheme.colorScheme.primary,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun MonoStatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Text(
            text = text,
            style = VoicePadTabularStyles.monoBadge,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun StepSectionLabel(text: String) {
    Text(
        text = text,
        style = VoicePadTabularStyles.monoBadge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp),
    )
}

private fun connectedItemShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(22.dp)
    index == 0 -> RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
    else -> RoundedCornerShape(6.dp)
}

private val ONBOARDING_TASK_OPTIONS = listOf(
    UserPreferencesRepository.TASK_TRANSCRIBE to "Transcribe",
    UserPreferencesRepository.TASK_TRANSLATE to "Translate to English",
)
