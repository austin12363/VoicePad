package com.voicepad.app.ui.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.BuildConfig
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.audio.AudioInputPreset
import com.voicepad.app.data.prefs.ThemeMode
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.DeviceCapabilities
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
import com.voicepad.app.ui.components.LanguageBadge
import com.voicepad.app.ui.components.LanguageSelectorBottomSheet
import com.voicepad.app.ui.components.ManageGroupsSheet
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.util.formatFileSize
import com.voicepad.app.util.formatMbProgress
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }
    var showManageGroupsSheet by rememberSaveable { mutableStateOf(false) }
    var showChangelogsSheet by rememberSaveable { mutableStateOf(false) }
    var showRedownloadDialog by rememberSaveable { mutableStateOf(false) }
    var showCustomBitrateDialog by rememberSaveable { mutableStateOf(false) }
    var showFineTune by rememberSaveable { mutableStateOf(false) }
    var pendingModelSwitch by remember { mutableStateOf<WhisperModelVariant?>(null) }

    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val canEnableAmoled = uiState.preferences.themeMode != ThemeMode.LIGHT
    val micCaps = uiState.microphoneCapabilities
    val stereoEnabled = uiState.preferences.resolvedStereoEnabled(micCaps)
    val channelCount = if (stereoEnabled) 2 else 1
    val activeCodec = uiState.preferences.audioCodec
    val activeBitrate = activeCodec.clampBitrateKbps(uiState.preferences.audioBitrateKbps)
    val isCustomBitrate = activeBitrate !in activeCodec.presetBitratesKbps
    val activeModelVariant = uiState.activeWhisperVariant
    val capabilities = uiState.deviceCapabilities
    val tuning = uiState.preferences.whisperTuning
    val taskLabel = if (uiState.preferences.defaultTask == UserPreferencesRepository.TASK_TRANSLATE) {
        "Translate to English"
    } else {
        "Transcribe"
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // 1. APPEARANCE
            SettingsGroup(title = "APPEARANCE") {
                ConnectedCard(position = 0, total = 3) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SettingIconBadge(icon = Icons.Rounded.Palette)
                            Text(
                                text = "Theme",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            THEME_OPTIONS.forEachIndexed { index, (mode, label) ->
                                SegmentedButton(
                                    selected = uiState.preferences.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = THEME_OPTIONS.size,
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
                    }
                }

                ConnectedCard(
                    position = 1,
                    total = 3,
                    onClick = if (canEnableAmoled) {
                        { viewModel.setUseAmoledDark(!uiState.preferences.useAmoledDark) }
                    } else {
                        null
                    },
                ) {
                    ToggleSettingRow(
                        icon = Icons.Rounded.Contrast,
                        title = "AMOLED Pure Black",
                        subtitle = if (canEnableAmoled) {
                            "True #000000 backgrounds for OLED displays"
                        } else {
                            "Switch theme to Dark or System to enable"
                        },
                        checked = uiState.preferences.useAmoledDark && canEnableAmoled,
                        enabled = canEnableAmoled,
                        onCheckedChange = viewModel::setUseAmoledDark,
                    )
                }

                ConnectedCard(
                    position = 2,
                    total = 3,
                    onClick = if (supportsDynamicColor) {
                        { viewModel.setUseDynamicColor(!uiState.preferences.useDynamicColor) }
                    } else {
                        null
                    },
                ) {
                    ToggleSettingRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Dynamic Color",
                        subtitle = if (supportsDynamicColor) {
                            "Match accents from your wallpaper"
                        } else {
                            "Requires Android 12 or newer"
                        },
                        checked = uiState.preferences.useDynamicColor && supportsDynamicColor,
                        enabled = supportsDynamicColor,
                        onCheckedChange = viewModel::setUseDynamicColor,
                    )
                }
            }

            // 2. RECORDING & MICROPHONES
            SettingsGroup(title = "RECORDING & MICROPHONES") {
                ConnectedCard(position = 0, total = 3) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SettingIconBadge(icon = Icons.Rounded.GraphicEq)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Detected Microphones",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = micCaps.summaryLabel(),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = viewModel::refreshMicrophoneCapabilities,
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

                        if (micCaps.micDetails.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                micCaps.micDetails.take(4).forEach { mic ->
                                    PillBadge(
                                        text = "${mic.locationLabel} · ${mic.directionalityLabel}",
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = micCaps.supportsStereoCapture) {
                                    viewModel.setStereoRecordingEnabled(!stereoEnabled)
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Stereo Recording",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (micCaps.supportsStereoCapture) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Text(
                                    text = if (micCaps.supportsStereoCapture) {
                                        "Records 2-channel 48 kHz audio (recommended ${activeCodec.recommendedBitrateKbps(2)} kbps)"
                                    } else {
                                        "Mono only on this device hardware"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = stereoEnabled,
                                onCheckedChange = viewModel::setStereoRecordingEnabled,
                                enabled = micCaps.supportsStereoCapture,
                            )
                        }
                    }
                }

                ConnectedCard(position = 1, total = 3) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Microphone Input Preset",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AudioInputPreset.entries.forEach { preset ->
                                val isSelected = uiState.preferences.audioInputPreset == preset
                                val enabled = preset != AudioInputPreset.UNPROCESSED || micCaps.supportsUnprocessedSource
                                FilterChip(
                                    selected = isSelected,
                                    enabled = enabled,
                                    onClick = { viewModel.setAudioInputPreset(preset) },
                                    shape = CircleShape,
                                    label = { Text(preset.shortLabel) },
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = enabled,
                                        selected = isSelected,
                                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                                        selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                        borderWidth = 1.dp,
                                        selectedBorderWidth = 1.dp,
                                    ),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                )
                            }
                        }
                        Text(
                            text = uiState.preferences.audioInputPreset.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                ConnectedCard(position = 2, total = 3) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Audio Format & Bitrate",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            CODEC_OPTIONS.forEachIndexed { index, (codec, label) ->
                                SegmentedButton(
                                    selected = activeCodec == codec,
                                    onClick = { viewModel.setAudioCodec(codec) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = CODEC_OPTIONS.size,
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "$activeBitrate kbps (${if (channelCount >= 2) "stereo" else "mono"})",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "~${formatFileSize(activeCodec.estimatedBytesPerHour(activeBitrate))}/hr",
                                style = VoicePadTabularStyles.monoBadge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            activeCodec.presetBitratesKbps.forEach { preset ->
                                val isSelected = activeBitrate == preset
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.setAudioBitrateKbps(preset) },
                                    shape = CircleShape,
                                    label = {
                                        Text(
                                            text = "${preset}k",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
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
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                )
                            }
                            FilterChip(
                                selected = isCustomBitrate,
                                onClick = { showCustomBitrateDialog = true },
                                shape = CircleShape,
                                label = {
                                    Text(
                                        text = if (isCustomBitrate) "Custom (${activeBitrate}k)" else "Custom",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    )
                                },
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isCustomBitrate,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                    borderWidth = 1.dp,
                                    selectedBorderWidth = 1.dp,
                                ),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                        }
                    }
                }
            }

            // 3. SPEECH & WHISPER TUNING
            SettingsGroup(title = "SPEECH, MULTI-VOICE & WHISPER") {
                ConnectedCard(position = 0, total = 5, onClick = { showLanguageSheet = true }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LanguageBadge(languageCode = uiState.preferences.defaultLanguage)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Default language & task",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${WhisperLanguages.displayNameFor(uiState.preferences.defaultLanguage)} · $taskLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Edit language",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                ConnectedCard(position = 1, total = 5) {
                    AutoTitleCardContent(
                        autoTitleEnabled = uiState.preferences.autoTitleFromTranscript,
                        useAiTitleGenerator = uiState.preferences.useAiTitleGenerator,
                        aiTitleModelState = uiState.aiTitleModelState,
                        onToggleAutoTitle = viewModel::setAutoTitleFromTranscript,
                        onSelectUseAiTitle = viewModel::setUseAiTitleGenerator,
                        onDownload = viewModel::downloadAiTitleModel,
                        onCancelDownload = viewModel::cancelAiTitleDownload,
                        onDelete = viewModel::deleteAiTitleModel,
                    )
                }

                ConnectedCard(position = 2, total = 5) {
                    ModelSettingsCardContent(
                        capabilities = capabilities,
                        activeVariant = activeModelVariant,
                        downloadedVariants = uiState.downloadedVariants,
                        unusedStorageBytes = uiState.unusedStorageBytes,
                        storageBytes = uiState.storageBytes,
                        modelsPresent = uiState.modelsPresent,
                        downloadState = uiState.downloadState,
                        isVerifyingIntegrity = uiState.isVerifyingIntegrity,
                        integrityReport = uiState.integrityReport,
                        onRequestSelectVariant = { variant ->
                            if (variant != activeModelVariant) pendingModelSwitch = variant
                        },
                        onVerifyIntegrity = viewModel::verifyIntegrity,
                        onRequestRedownload = { showRedownloadDialog = true },
                        onCancelDownload = viewModel::cancelDownload,
                        onDeleteUnusedModels = viewModel::deleteUnusedModels,
                        onDismissReport = viewModel::dismissIntegrityReport,
                    )
                }

                // Multi-Voice Speaker Distinction Card
                ConnectedCard(position = 3, total = 5) {
                    SpeakerDistinctionCardContent(
                        speakerModelState = uiState.speakerModelState,
                        enabled = tuning.speakerIdentificationEnabled,
                        sensitivityThreshold = tuning.speakerSensitivityThreshold,
                        onToggleEnabled = viewModel::setSpeakerIdentificationEnabled,
                        onSelectSensitivity = viewModel::setSpeakerSensitivityThreshold,
                        onDownload = viewModel::downloadSpeakerModel,
                        onDelete = viewModel::deleteSpeakerModel,
                    )
                }

                // Approachable Whisper Tuning Presets + Collapsible Fine-Tune
                ConnectedCard(position = 4, total = 5) {
                    WhisperTuningCardContent(
                        tuning = tuning,
                        capabilities = capabilities,
                        expanded = showFineTune,
                        onToggleExpanded = { showFineTune = !showFineTune },
                        onSelectPreset = viewModel::applyWhisperTuningPreset,
                        onChangeChunkWindow = viewModel::setWhisperChunkWindow,
                        onChangePauseMs = viewModel::setWhisperPauseMs,
                        onChangeTailPaddings = viewModel::setWhisperTailPaddings,
                        onChangeThreads = viewModel::setWhisperThreadCountOverride,
                        onChangeFilterHallucinations = viewModel::setWhisperFilterHallucinations,
                        onReset = viewModel::resetWhisperTuning,
                    )
                }
            }

            // 4. GROUPS
            SettingsGroup(title = "ORGANIZATION") {
                ConnectedCard(position = 0, total = 1, onClick = { showManageGroupsSheet = true }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SettingIconBadge(icon = Icons.Rounded.FolderOpen)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Manage Groups",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Create, rename, or color-code categories",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        PillBadge(
                            text = "${uiState.groups.size}",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Manage groups",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 5. SOFTWARE UPDATES & ABOUT
            SettingsGroup(title = "UPDATES & ABOUT") {
                ConnectedCard(position = 0, total = 3) {
                    Column(modifier = Modifier.padding(16.dp)) {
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
                }

                ConnectedCard(
                    position = 1,
                    total = 3,
                    onClick = {
                        if (uiState.releases.isEmpty()) viewModel.checkForUpdates()
                        showChangelogsSheet = true
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SettingIconBadge(icon = Icons.Rounded.History)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "View Changelogs",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Release notes & previous builds from GitHub",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open changelogs",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                ConnectedCard(position = 2, total = 3) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SettingIconBadge(icon = Icons.Rounded.Info)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "VoicePad v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "100% Offline · sherpa-onnx · Opus / AAC / MP3",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            capabilities?.let {
                                Text(
                                    text = "${it.tier.displayName} · ${it.formattedSummary()}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }

    if (showLanguageSheet) {
        LanguageSelectorBottomSheet(
            selectedLanguageCode = uiState.preferences.defaultLanguage,
            selectedTask = uiState.preferences.defaultTask,
            onSelect = { code, task ->
                viewModel.setDefaultLanguageAndTask(code, task)
                showLanguageSheet = false
            },
            onDismiss = { showLanguageSheet = false },
            showTaskToggle = true,
        )
    }

    if (showManageGroupsSheet) {
        ManageGroupsSheet(
            groups = uiState.groups,
            onCreateGroup = viewModel::createGroup,
            onUpdateGroup = viewModel::updateGroup,
            onDeleteGroup = viewModel::deleteGroup,
            onDismiss = { showManageGroupsSheet = false },
        )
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

    if (showCustomBitrateDialog) {
        CustomBitrateDialog(
            codec = activeCodec,
            currentBitrateKbps = activeBitrate,
            onConfirm = { newBitrate ->
                viewModel.setAudioBitrateKbps(newBitrate)
                showCustomBitrateDialog = false
            },
            onDismiss = { showCustomBitrateDialog = false },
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
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = title,
            style = VoicePadTabularStyles.monoBadge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, bottom = 5.dp),
        )
        content()
    }
}

@Composable
private fun ConnectedCard(
    position: Int,
    total: Int,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = connectedShape(position, total)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = border,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
            content = content,
        )
    } else {
        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = border,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
            content = content,
        )
    }
}

@Composable
private fun ToggleSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingIconBadge(icon = icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun SettingIconBadge(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoTitleCardContent(
    autoTitleEnabled: Boolean,
    useAiTitleGenerator: Boolean,
    aiTitleModelState: AiTitleModelState,
    onToggleAutoTitle: (Boolean) -> Unit,
    onSelectUseAiTitle: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    val sizeLabel = formatFileSize(AiTitleEngine.EXPECTED_BYTES)
    val ramLabel = formatFileSize(AiTitleEngine.ESTIMATED_RAM_BYTES)

    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleAutoTitle(!autoTitleEnabled) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingIconBadge(icon = Icons.Rounded.AutoAwesome)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto-title from transcript",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (!autoTitleEnabled) {
                        "Uses timestamp names until you rename recordings"
                    } else if (useAiTitleGenerator && aiTitleModelState is AiTitleModelState.Ready) {
                        "Using Gemma 3 270M with Instant fallback"
                    } else {
                        "Instant built-in titles; optional Gemma 3 270M pack"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = autoTitleEnabled,
                onCheckedChange = onToggleAutoTitle,
            )
        }

        AnimatedVisibility(
            visible = autoTitleEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val options = listOf(
                        "Instant · 0 MB" to false,
                        "AI Smart · Gemma 3 270M" to true,
                    )
                    options.forEach { (label, useAi) ->
                        val selected = useAiTitleGenerator == useAi
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectUseAiTitle(useAi) },
                            shape = CircleShape,
                            label = { Text(label) },
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                borderWidth = 1.dp,
                                selectedBorderWidth = 1.dp,
                            ),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }

                if (useAiTitleGenerator || aiTitleModelState !is AiTitleModelState.NotDownloaded) {
                    Text(
                        text = "$sizeLabel optional pack (~$ramLabel RAM). Summarizes English, Tagalog & Taglish into 3–6 word titles without overwriting manual edits.",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    when (aiTitleModelState) {
                        AiTitleModelState.NotDownloaded -> {
                            Button(
                                onClick = onDownload,
                                shape = CircleShape,
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            ) {
                                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Download Title Model ($sizeLabel)")
                            }
                        }

                        is AiTitleModelState.Downloading -> {
                            val total = aiTitleModelState.totalBytes.coerceAtLeast(1L)
                            val fraction = (aiTitleModelState.downloadedBytes.toFloat() / total.toFloat())
                                .coerceIn(0f, 1f)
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
                                    text = formatMbProgress(
                                        aiTitleModelState.downloadedBytes,
                                        aiTitleModelState.totalBytes,
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(onClick = onCancelDownload) {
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
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        is AiTitleModelState.Error -> {
                            Text(
                                text = aiTitleModelState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            OutlinedButton(
                                onClick = onDownload,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Text("Retry Download")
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
                                TextButton(onClick = onDelete) {
                                    Text("Remove Pack", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeakerDistinctionCardContent(
    speakerModelState: SpeakerModelState,
    enabled: Boolean,
    sensitivityThreshold: Float,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectSensitivity: (Float) -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    val isReady = speakerModelState is SpeakerModelState.Ready
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingIconBadge(icon = Icons.Rounded.RecordVoiceOver)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Multi-Voice Speaker ID",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Labels Speaker 1, Speaker 2, etc. locally (optional 26.5 MB pack)",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = enabled && isReady,
                onCheckedChange = onToggleEnabled,
                enabled = isReady,
            )
        }

        when (speakerModelState) {
            SpeakerModelState.NotDownloaded -> {
                Button(
                    onClick = onDownload,
                    shape = CircleShape,
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                ) {
                    Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Download Voiceprint Pack (${formatFileSize(SpeakerDiarizerEngine.EXPECTED_BYTES)})")
                }
            }

            is SpeakerModelState.Downloading -> {
                val total = speakerModelState.totalBytes.coerceAtLeast(1L)
                val fraction = (speakerModelState.downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                LinearWavyProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                Text(
                    text = formatMbProgress(speakerModelState.downloadedBytes, speakerModelState.totalBytes),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            is SpeakerModelState.Error -> {
                Text(
                    text = speakerModelState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                OutlinedButton(
                    onClick = onDownload,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text("Retry Download")
                }
            }

            SpeakerModelState.Ready -> {
                Text(
                    text = "Sensitivity",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val options = listOf(
                        "Fewer" to WhisperTuningConfig.SPEAKER_THRESHOLD_FEWER,
                        "Balanced" to WhisperTuningConfig.DEFAULT_SPEAKER_THRESHOLD,
                        "More" to WhisperTuningConfig.SPEAKER_THRESHOLD_MORE,
                    )
                    options.forEach { (label, value) ->
                        val selected = kotlin.math.abs(sensitivityThreshold - value) < 0.04f
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSensitivity(value) },
                            shape = CircleShape,
                            label = { Text(label) },
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                borderWidth = 1.dp,
                                selectedBorderWidth = 1.dp,
                            ),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                    TextButton(onClick = onDelete) {
                        Text("Remove Pack", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhisperTuningCardContent(
    tuning: WhisperTuningConfig,
    capabilities: DeviceCapabilities?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectPreset: (WhisperTuningPreset) -> Unit,
    onChangeChunkWindow: (Float, Float) -> Unit,
    onChangePauseMs: (Long) -> Unit,
    onChangeTailPaddings: (Int) -> Unit,
    onChangeThreads: (Int?) -> Unit,
    onChangeFilterHallucinations: (Boolean) -> Unit,
    onReset: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingIconBadge(icon = Icons.Rounded.Tune)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Whisper Tuning",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = tuning.preset.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                WhisperTuningPreset.BALANCED,
                WhisperTuningPreset.CONVERSATIONAL,
                WhisperTuningPreset.DEEP_CONTEXT,
            ).forEach { preset ->
                val selected = tuning.preset == preset
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPreset(preset) },
                    shape = CircleShape,
                    label = { Text(preset.label) },
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        borderWidth = 1.dp,
                        selectedBorderWidth = 1.dp,
                    ),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }

        Surface(
            onClick = onToggleExpanded,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (tuning.preset == WhisperTuningPreset.CUSTOM) {
                        "Fine-Tune Parameters (Custom)"
                    } else {
                        "Fine-Tune Parameters"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier.padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TuningSliderRow(
                    title = "Chunk window (max length)",
                    helper = "Longer chunks give Whisper Large more context; shorter splits turns faster.",
                    valueLabel = "${tuning.maxChunkSeconds.roundToInt()}s",
                    value = tuning.maxChunkSeconds,
                    valueRange = 6f..30f,
                    onValueChange = { maxSec ->
                        val snappedMax = maxSec.roundToInt().toFloat()
                        onChangeChunkWindow(snappedMax, tuning.targetChunkSeconds.coerceAtMost(snappedMax))
                    },
                )

                TuningSliderRow(
                    title = "Preferred split target",
                    helper = "Aims to cut cleanly at pauses around this length.",
                    valueLabel = "${tuning.targetChunkSeconds.roundToInt()}s",
                    value = tuning.targetChunkSeconds.coerceAtMost(tuning.maxChunkSeconds),
                    valueRange = 4f..tuning.maxChunkSeconds.coerceAtLeast(5f),
                    onValueChange = { targetSec ->
                        onChangeChunkWindow(tuning.maxChunkSeconds, targetSec.roundToInt().toFloat())
                    },
                )

                TuningSliderRow(
                    title = "Pause detection gap",
                    helper = "Silence length needed before starting a new sentence chunk.",
                    valueLabel = "${tuning.pauseMs} ms",
                    value = tuning.pauseMs.toFloat(),
                    valueRange = 150f..1200f,
                    onValueChange = { ms ->
                        val snapped = ((ms / 50f).roundToInt() * 50).toLong()
                        onChangePauseMs(snapped)
                    },
                )

                TuningSliderRow(
                    title = "Tail padding",
                    helper = "Extra quiet frames after a chunk so final syllables aren't clipped.",
                    valueLabel = "${tuning.tailPaddings}",
                    value = tuning.tailPaddings.toFloat(),
                    valueRange = 400f..2500f,
                    onValueChange = { pad ->
                        val snapped = (pad / 100f).roundToInt() * 100
                        onChangeTailPaddings(snapped)
                    },
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val effectiveThreads = capabilities?.let { tuning.effectiveThreads(it) } ?: (tuning.threadCountOverride ?: 4)
                    Text(
                        text = "CPU threads (${if (tuning.threadCountOverride == null) "Auto · $effectiveThreads" else "$effectiveThreads"})",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val threadChoices: List<Int?> = listOf(null, 2, 4, 6, 8)
                        threadChoices.forEach { count ->
                            val selected = tuning.threadCountOverride == count
                            FilterChip(
                                selected = selected,
                                onClick = { onChangeThreads(count) },
                                shape = CircleShape,
                                label = { Text(count?.toString() ?: "Auto") },
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                    borderWidth = 1.dp,
                                    selectedBorderWidth = 1.dp,
                                ),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onChangeFilterHallucinations(!tuning.filterHallucinations) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Filter silence hallucinations",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Skips phantom phrases like \"Thank you for watching\" during silence.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = tuning.filterHallucinations,
                        onCheckedChange = onChangeFilterHallucinations,
                    )
                }

                TextButton(
                    onClick = onReset,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Reset Defaults")
                }
            }
        }
    }
}

@Composable
private fun TuningSliderRow(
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
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            PillBadge(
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
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
        )
    }
}

@Composable
private fun ModelSettingsCardContent(
    capabilities: DeviceCapabilities?,
    activeVariant: WhisperModelVariant,
    downloadedVariants: Set<WhisperModelVariant>,
    unusedStorageBytes: Long,
    storageBytes: Long,
    modelsPresent: Boolean,
    downloadState: ModelDownloadState,
    isVerifyingIntegrity: Boolean,
    integrityReport: IntegrityReport?,
    onRequestSelectVariant: (WhisperModelVariant) -> Unit,
    onVerifyIntegrity: () -> Unit,
    onRequestRedownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onDeleteUnusedModels: () -> Unit,
    onDismissReport: () -> Unit,
) {
    val isDownloading = downloadState is ModelDownloadState.Downloading
    val isVerifyingDownload = downloadState is ModelDownloadState.Verifying
    val isBusy = isDownloading || isVerifyingDownload

    val statusDotColor = when {
        downloadState is ModelDownloadState.Error -> MaterialTheme.colorScheme.error
        isBusy -> MaterialTheme.colorScheme.tertiary
        modelsPresent -> MaterialTheme.colorScheme.primary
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
        ModelDownloadState.Idle -> if (modelsPresent) "Ready on device" else "Not downloaded"
    }

    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                SettingIconBadge(icon = Icons.Rounded.Memory)
                Column {
                    Text(
                        text = "Offline AI Model",
                        style = MaterialTheme.typography.titleSmall,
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
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            PillBadge(
                text = formatFileSize(storageBytes),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        capabilities?.let { caps ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${caps.tier.displayName} · Auto: ${caps.recommendedAsrModel.shortLabel} (${caps.recommendedThreads}T)",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PillBadge(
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

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WhisperModelVariant.entries.forEach { variant ->
                val isActive = variant == activeVariant
                val isDownloaded = variant in downloadedVariants
                val headroom = capabilities?.headroomFor(variant) ?: ModelHeadroomStatus.SAFE
                SettingsModelVariantRow(
                    variant = variant,
                    headroom = headroom,
                    isActive = isActive,
                    isDownloaded = isDownloaded,
                    enabled = !isActive && !isBusy,
                    onClick = { onRequestSelectVariant(variant) },
                )
            }
        }

        if (downloadState is ModelDownloadState.Downloading) {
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
                TextButton(onClick = onCancelDownload) {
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
            LinearWavyProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        } else if (downloadState is ModelDownloadState.Error) {
            Text(
                text = downloadState.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (integrityReport != null) {
            IntegrityReportPanel(report = integrityReport, onDismiss = onDismissReport)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onVerifyIntegrity,
                enabled = !isVerifyingIntegrity && !isBusy,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f),
            ) {
                if (isVerifyingIntegrity) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(Icons.Rounded.VerifiedUser, null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(if (isVerifyingIntegrity) "Checking..." else "Verify", maxLines = 1)
            }
            OutlinedButton(
                onClick = onRequestRedownload,
                enabled = !isVerifyingIntegrity && !isBusy,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = if (modelsPresent) Icons.Rounded.Refresh else Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (modelsPresent) "Re-download" else "Download", maxLines = 1)
            }
        }

        if (unusedStorageBytes > 0L && !isBusy) {
            Surface(
                onClick = onDeleteUnusedModels,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Free unused model storage (${formatFileSize(unusedStorageBytes)})",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsModelVariantRow(
    variant: WhisperModelVariant,
    headroom: ModelHeadroomStatus,
    isActive: Boolean,
    isDownloaded: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val hasWarning = headroom == ModelHeadroomStatus.EXCEEDS_HEADROOM ||
        headroom == ModelHeadroomStatus.HIGH_OOM_RISK
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = when {
                isActive -> MaterialTheme.colorScheme.primary
                headroom == ModelHeadroomStatus.HIGH_OOM_RISK -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            },
        ),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (isActive) {
                        Icon(Icons.Rounded.CheckCircle, "Active", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    } else if (hasWarning) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            "Warning",
                            tint = if (headroom == ModelHeadroomStatus.HIGH_OOM_RISK) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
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
                    style = VoicePadTabularStyles.monoBadge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PillBadge(
                    text = when {
                        isActive && isDownloaded -> "ACTIVE"
                        isActive -> "ACTIVE · MISSING"
                        isDownloaded -> "DOWNLOADED"
                        else -> "TAP TO DOWNLOAD"
                    },
                    containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PillBadge(
                    text = "~${formatFileSize(variant.estimatedRamBytes)} RAM",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                when (headroom) {
                    ModelHeadroomStatus.RECOMMENDED -> PillBadge(
                        text = "RECOMMENDED",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    ModelHeadroomStatus.EXCEEDS_HEADROOM -> PillBadge(
                        text = "EXCEEDS HEADROOM",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    ModelHeadroomStatus.HIGH_OOM_RISK -> PillBadge(
                        text = "HIGH OOM RISK",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    ModelHeadroomStatus.SAFE -> Unit
                }
            }
        }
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
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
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
            Button(onClick = onConfirm, shape = CircleShape) {
                Text(
                    when {
                        isDownloaded && warningMessage != null -> "Switch Anyway"
                        isDownloaded -> "Switch"
                        warningMessage != null -> "Download Anyway"
                        else -> "Switch & Download"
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
private fun CustomBitrateDialog(
    codec: AudioCodec,
    currentBitrateKbps: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by rememberSaveable(codec.name, currentBitrateKbps) {
        mutableStateOf(currentBitrateKbps.toString())
    }
    val parsed = input.toIntOrNull()
    val validBitrate = parsed?.takeIf { it in codec.minBitrateKbps..codec.maxBitrateKbps }
    val isValid = validBitrate != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(28.dp),
        tonalElevation = 0.dp,
        title = {
            Text(
                text = "Custom ${codec.displayName} bitrate",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { raw ->
                    if (raw.length <= 4 && raw.all { it.isDigit() }) input = raw
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                label = { Text("Bitrate (kbps)") },
                suffix = { Text("kbps", style = VoicePadTabularStyles.monoBadge) },
                isError = input.isNotEmpty() && !isValid,
                supportingText = {
                    Text(
                        text = if (validBitrate != null) {
                            "Estimated size: ~${formatFileSize(codec.estimatedBytesPerHour(validBitrate))}/hr"
                        } else {
                            "Enter ${codec.minBitrateKbps}–${codec.maxBitrateKbps} kbps"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (validBitrate != null) onConfirm(validBitrate) },
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { if (validBitrate != null) onConfirm(validBitrate) },
                enabled = isValid,
                shape = CircleShape,
            ) {
                Text("Apply")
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
        shape = RoundedCornerShape(16.dp),
        color = if (report.allValid) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, "Dismiss report", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            report.files.forEachIndexed { index, status ->
                val isValid = status.exists && status.sizeMatches && status.sha256Matches
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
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
                            style = VoicePadTabularStyles.monoBadge,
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
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
            }
        }
    }
}

@Composable
private fun PillBadge(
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

private fun connectedShape(position: Int, total: Int): Shape = when {
    total <= 1 -> RoundedCornerShape(22.dp)
    position == 0 -> RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    position == total - 1 -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
    else -> RoundedCornerShape(6.dp)
}

private val THEME_OPTIONS = listOf(
    ThemeMode.SYSTEM to "System",
    ThemeMode.LIGHT to "Light",
    ThemeMode.DARK to "Dark",
)

private val CODEC_OPTIONS = listOf(
    AudioCodec.OPUS to "Opus",
    AudioCodec.AAC to "AAC",
    AudioCodec.MP3 to "MP3",
)
