package com.voicepad.app.ui.settings

import android.os.Build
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.BuildConfig
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.data.prefs.ThemeMode
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.CleanupLlmModel
import com.voicepad.app.model.CleanupModelDownloadState
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.DeviceTier
import com.voicepad.app.model.IntegrityReport
import com.voicepad.app.model.ModelDownloadState
import com.voicepad.app.model.ModelHeadroomStatus
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.model.WhisperModelVariant
import com.voicepad.app.ui.components.LanguageBadge
import com.voicepad.app.ui.components.LanguageSelectorBottomSheet
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.util.formatFileSize
import com.voicepad.app.util.formatMbProgress

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }
    var showRedownloadDialog by rememberSaveable { mutableStateOf(false) }
    var showCleanupRedownloadDialog by rememberSaveable { mutableStateOf(false) }
    var showCleanupDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showCustomBitrateDialog by rememberSaveable { mutableStateOf(false) }
    var pendingModelSwitch by remember { mutableStateOf<WhisperModelVariant?>(null) }
    var pendingCleanupSwitch by remember { mutableStateOf<CleanupLlmModel?>(null) }

    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val canEnableAmoled = uiState.preferences.themeMode != ThemeMode.LIGHT
    val activeCodec = uiState.preferences.audioCodec
    val activeBitrate = activeCodec.clampBitrateKbps(uiState.preferences.audioBitrateKbps)
    val isCustomBitrate = activeBitrate !in activeCodec.presetBitratesKbps
    val activeModelVariant = uiState.activeWhisperVariant
    val capabilities = uiState.deviceCapabilities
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
                .verticalScroll(rememberScrollState()),
        ) {
            // Appearance Section
            SectionLabel(text = "APPEARANCE")

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(10.dp))

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    THEME_OPTIONS.forEachIndexed { index, (mode, label) ->
                        val selected = uiState.preferences.themeMode == mode
                        SegmentedButton(
                            selected = selected,
                            onClick = { viewModel.setThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = THEME_OPTIONS.size,
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                activeBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant,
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

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = canEnableAmoled) {
                        viewModel.setUseAmoledDark(!uiState.preferences.useAmoledDark)
                    }
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AMOLED Dark",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (canEnableAmoled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (canEnableAmoled) {
                            "Pure black (#000000) surfaces for OLED displays"
                        } else {
                            "Switch theme to Dark or System to enable"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = uiState.preferences.useAmoledDark && canEnableAmoled,
                    onCheckedChange = viewModel::setUseAmoledDark,
                    enabled = canEnableAmoled,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = supportsDynamicColor) {
                        viewModel.setUseDynamicColor(!uiState.preferences.useDynamicColor)
                    }
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Dynamic Color",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (supportsDynamicColor) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (supportsDynamicColor) {
                            "Adapt surfaces and accents from your wallpaper"
                        } else {
                            "Requires Android 12 or newer"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = uiState.preferences.useDynamicColor && supportsDynamicColor,
                    onCheckedChange = viewModel::setUseDynamicColor,
                    enabled = supportsDynamicColor,
                )
            }

            SectionDivider()

            // Audio Recording Section
            SectionLabel(text = "AUDIO RECORDING")

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Audio format",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        CODEC_OPTIONS.forEachIndexed { index, (codec, label) ->
                            val selected = activeCodec == codec
                            SegmentedButton(
                                selected = selected,
                                onClick = { viewModel.setAudioCodec(codec) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = CODEC_OPTIONS.size,
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    activeBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant,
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

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Bitrate",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "$activeBitrate kbps · ~${formatFileSize(activeCodec.estimatedBytesPerHour(activeBitrate))}/hr",
                            style = VoicePadTabularStyles.monoBadge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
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
                                        text = "$preset kbps",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum",
                                        ),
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

                        FilterChip(
                            selected = isCustomBitrate,
                            onClick = { showCustomBitrateDialog = true },
                            shape = CircleShape,
                            label = {
                                Text(
                                    text = if (isCustomBitrate) "Custom (${activeBitrate}k)" else "Custom",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    maxLines = 1,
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
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }

                    Text(
                        text = "Allowed range for ${activeCodec.displayName}: ${activeCodec.minBitrateKbps}–${activeCodec.maxBitrateKbps} kbps mono",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SectionDivider()

            // Transcription Section
            SectionLabel(text = "TRANSCRIPTION")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showLanguageSheet = true }
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LanguageBadge(languageCode = uiState.preferences.defaultLanguage)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Default language & task",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${WhisperLanguages.displayNameFor(uiState.preferences.defaultLanguage)} · $taskLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Edit default language",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        viewModel.setLiveTranscriptionEnabled(!uiState.preferences.liveTranscriptionEnabled)
                    }
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live real-time transcription",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Transcribe speech live while recording with per-phrase language switching",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = uiState.preferences.liveTranscriptionEnabled,
                    onCheckedChange = viewModel::setLiveTranscriptionEnabled,
                )
            }

            SectionDivider()

            // Offline AI Model Section (ASR)
            SectionLabel(text = "OFFLINE AI MODEL (ASR)")

            ModelSettingsSection(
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
                    if (variant != activeModelVariant) {
                        pendingModelSwitch = variant
                    }
                },
                onVerifyIntegrity = viewModel::verifyIntegrity,
                onRequestRedownload = { showRedownloadDialog = true },
                onCancelDownload = viewModel::cancelDownload,
                onDeleteUnusedModels = viewModel::deleteUnusedModels,
                onDismissReport = viewModel::dismissIntegrityReport,
            )

            // Optional Stage 2 Cleanup LLM Section (Hidden on Tier 3 Entry / Low-RAM)
            if (capabilities?.isCleanupLlmSupported == true) {
                SectionDivider()
                SectionLabel(text = "ON-DEVICE TRANSCRIPT CLEANUP (STAGE 2)")

                CleanupLlmSettingsSection(
                    capabilities = capabilities,
                    enabled = uiState.cleanupLlmEnabled,
                    activeModel = uiState.activeCleanupModel,
                    downloadedModels = uiState.downloadedCleanupModels,
                    downloadState = uiState.cleanupDownloadState,
                    storageBytes = uiState.cleanupStorageBytes,
                    unusedStorageBytes = uiState.unusedCleanupStorageBytes,
                    isVerifyingIntegrity = uiState.isVerifyingCleanupIntegrity,
                    integrityReport = uiState.cleanupIntegrityReport,
                    onToggleEnabled = viewModel::setCleanupLlmEnabled,
                    onRequestSelectModel = { model ->
                        if (model != uiState.activeCleanupModel) {
                            pendingCleanupSwitch = model
                        }
                    },
                    onDownload = { viewModel.downloadOrRedownloadCleanupModel(forceRedownload = false) },
                    onRequestRedownload = { showCleanupRedownloadDialog = true },
                    onCancelDownload = viewModel::cancelCleanupDownload,
                    onVerifyIntegrity = viewModel::verifyCleanupIntegrity,
                    onRequestDelete = { showCleanupDeleteDialog = true },
                    onDeleteUnused = viewModel::deleteUnusedCleanupModels,
                    onDismissReport = viewModel::dismissCleanupIntegrityReport,
                )
            }

            SectionDivider()

            // About Section
            SectionLabel(text = "ABOUT")

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "VoicePad v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "100% Offline · sherpa-onnx · llama.cpp · Opus / AAC / MP3",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Model releases: ${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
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

    val switchTarget = pendingModelSwitch
    if (switchTarget != null) {
        val isDownloaded = switchTarget in uiState.downloadedVariants
        val warningMessage = capabilities?.warningMessageFor(switchTarget)
        AlertDialog(
            onDismissRequest = { pendingModelSwitch = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = if (isDownloaded) {
                        "Switch to ${switchTarget.displayName}?"
                    } else {
                        "Download ${switchTarget.displayName}?"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isDownloaded) {
                            "${switchTarget.displayName} (~${formatFileSize(switchTarget.estimatedRamBytes)} RAM) is already on this device and ready to use immediately."
                        } else {
                            "This switches your active ASR model and downloads ${formatFileSize(switchTarget.totalBytes)} (~${formatFileSize(switchTarget.estimatedRamBytes)} estimated RAM) with SHA-256 verification."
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
                Button(
                    onClick = {
                        pendingModelSwitch = null
                        viewModel.selectModelVariant(switchTarget, startDownloadIfMissing = true)
                    },
                    shape = CircleShape,
                ) {
                    Text(
                        text = when {
                            isDownloaded && warningMessage != null -> "Switch Anyway"
                            isDownloaded -> "Switch"
                            warningMessage != null -> "Download Anyway"
                            else -> "Switch & Download"
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingModelSwitch = null },
                    shape = CircleShape,
                ) {
                    Text(text = "Cancel")
                }
            },
        )
    }

    val cleanupSwitchTarget = pendingCleanupSwitch
    if (cleanupSwitchTarget != null) {
        val isDownloaded = cleanupSwitchTarget in uiState.downloadedCleanupModels
        AlertDialog(
            onDismissRequest = { pendingCleanupSwitch = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = if (isDownloaded) {
                        "Switch to ${cleanupSwitchTarget.shortLabel}?"
                    } else {
                        "Download ${cleanupSwitchTarget.shortLabel}?"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = if (isDownloaded) {
                        "${cleanupSwitchTarget.displayName} is already downloaded and ready for Stage 2 cleanup."
                    } else {
                        "Downloads ${formatFileSize(cleanupSwitchTarget.fileSpec.expectedBytes)} (~${formatFileSize(cleanupSwitchTarget.estimatedRamBytes)} estimated RAM) with SHA-256 verification for on-device transcript formatting."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingCleanupSwitch = null
                        viewModel.selectCleanupModel(cleanupSwitchTarget, startDownloadIfMissing = true)
                    },
                    shape = CircleShape,
                ) {
                    Text(text = if (isDownloaded) "Switch" else "Switch & Download")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingCleanupSwitch = null },
                    shape = CircleShape,
                ) {
                    Text(text = "Cancel")
                }
            },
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
                    text = "This removes the local ${activeModelVariant.displayName} files and downloads ${formatFileSize(activeModelVariant.totalBytes)} again with SHA-256 verification.",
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
                    Text(text = "Re-download")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRedownloadDialog = false },
                    shape = CircleShape,
                ) {
                    Text(text = "Cancel")
                }
            },
        )
    }

    val activeCleanupModel = uiState.activeCleanupModel
    if (showCleanupRedownloadDialog && activeCleanupModel != null) {
        AlertDialog(
            onDismissRequest = { showCleanupRedownloadDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "Re-download cleanup model?",
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = "This removes ${activeCleanupModel.displayName} and downloads ${formatFileSize(activeCleanupModel.fileSpec.expectedBytes)} again with SHA-256 verification.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCleanupRedownloadDialog = false
                        viewModel.downloadOrRedownloadCleanupModel(forceRedownload = true)
                    },
                    shape = CircleShape,
                ) {
                    Text(text = "Re-download")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCleanupRedownloadDialog = false },
                    shape = CircleShape,
                ) {
                    Text(text = "Cancel")
                }
            },
        )
    }

    if (showCleanupDeleteDialog && activeCleanupModel != null) {
        AlertDialog(
            onDismissRequest = { showCleanupDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "Delete cleanup model?",
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = "Removes ${activeCleanupModel.displayName} (${formatFileSize(uiState.cleanupStorageBytes)}) from this device. Raw Whisper transcripts will still work normally.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCleanupDeleteDialog = false
                        viewModel.deleteActiveCleanupModel()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(text = "Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCleanupDeleteDialog = false },
                    shape = CircleShape,
                ) {
                    Text(text = "Cancel")
                }
            },
        )
    }
}

@Composable
private fun DeviceCapabilityCard(
    capabilities: DeviceCapabilities,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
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
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = capabilities.tier.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = when (capabilities.tier) {
                        DeviceTier.ULTRA_FLAGSHIP -> MaterialTheme.colorScheme.primaryContainer
                        DeviceTier.MID_RANGE -> MaterialTheme.colorScheme.secondaryContainer
                        DeviceTier.ENTRY_LOW_RAM -> MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = capabilities.tier.badgeLabel,
                        style = VoicePadTabularStyles.monoBadge,
                        color = when (capabilities.tier) {
                            DeviceTier.ULTRA_FLAGSHIP -> MaterialTheme.colorScheme.onPrimaryContainer
                            DeviceTier.MID_RANGE -> MaterialTheme.colorScheme.onSecondaryContainer
                            DeviceTier.ENTRY_LOW_RAM -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Text(
                text = capabilities.formattedSummary(),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Auto-recommended: ${capabilities.recommendedAsrModel.shortLabel} · " +
                    when (capabilities.tier) {
                        DeviceTier.ULTRA_FLAGSHIP -> "Stage 2 AI cleanup enabled by default"
                        DeviceTier.MID_RANGE -> "Optional lightweight 1.5B–1.7B cleanup (> 2.5 GB free RAM)"
                        DeviceTier.ENTRY_LOW_RAM -> "Local cleanup LLM hidden to prevent OOM kills"
                    },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw ->
                        if (raw.length <= 4 && raw.all { it.isDigit() }) {
                            input = raw
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { Text("Bitrate (kbps)") },
                    suffix = {
                        Text(
                            text = "kbps",
                            style = VoicePadTabularStyles.monoBadge,
                        )
                    },
                    isError = input.isNotEmpty() && !isValid,
                    supportingText = {
                        Text(
                            text = if (validBitrate != null) {
                                "Estimated size: ~${formatFileSize(codec.estimatedBytesPerHour(validBitrate))}/hr"
                            } else {
                                "Enter a value between ${codec.minBitrateKbps} and ${codec.maxBitrateKbps} kbps"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (validBitrate != null) {
                                onConfirm(validBitrate)
                            }
                        },
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (validBitrate != null) {
                        onConfirm(validBitrate)
                    }
                },
                enabled = isValid,
                shape = CircleShape,
            ) {
                Text(text = "Apply")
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
private fun ModelSettingsSection(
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
            val fileIndex = (downloadState.currentFileIndex + 1)
                .coerceIn(1, downloadState.totalFiles.coerceAtLeast(1))
            "Downloading ${downloadState.variant.shortLabel} ($fileIndex/${downloadState.totalFiles})"
        }
        is ModelDownloadState.Verifying -> "Verifying ${downloadState.currentFileName}"
        is ModelDownloadState.Error -> "Download failed"
        is ModelDownloadState.Ready -> "Ready on device"
        ModelDownloadState.Idle -> if (modelsPresent) "Ready on device" else "Not downloaded"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (capabilities != null) {
            DeviceCapabilityCard(capabilities = capabilities)
        }

        // Model tier selector cards (all 3 tiers selectable with override warnings)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WhisperModelVariant.entries.forEach { variant ->
                val isActive = variant == activeVariant
                val isDownloaded = variant in downloadedVariants
                val headroom = capabilities?.headroomFor(variant) ?: ModelHeadroomStatus.SAFE
                SettingsModelVariantCard(
                    variant = variant,
                    headroom = headroom,
                    isActive = isActive,
                    isDownloaded = isDownloaded,
                    enabled = !isActive && !isBusy,
                    onClick = { onRequestSelectVariant(variant) },
                )
            }
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeVariant.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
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

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Text(
                    text = formatFileSize(storageBytes),
                    style = VoicePadTabularStyles.monoBadge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        if (downloadState is ModelDownloadState.Downloading) {
            val safeTotal = downloadState.totalBytes.coerceAtLeast(1L)
            val fraction = (downloadState.downloadedBytes.toFloat() / safeTotal.toFloat())
                .coerceIn(0f, 1f)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    TextButton(onClick = onCancelDownload) {
                        Text(text = "Cancel")
                    }
                }
                LinearWavyProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                if (downloadState.usingFallback) {
                    Text(
                        text = "Using Hugging Face mirror",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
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
            IntegrityReportPanel(
                report = integrityReport,
                onDismiss = onDismissReport,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isVerifyingIntegrity) "Checking..." else "Verify Integrity",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            OutlinedButton(
                onClick = onRequestRedownload,
                enabled = !isVerifyingIntegrity && !isBusy,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = if (modelsPresent) Icons.Rounded.Refresh else Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (modelsPresent) "Re-download" else "Download",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (unusedStorageBytes > 0L && !isBusy) {
            Surface(
                onClick = onDeleteUnusedModels,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth(),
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
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Free unused model storage (${formatFileSize(unusedStorageBytes)})",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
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
private fun SettingsModelVariantCard(
    variant: WhisperModelVariant,
    headroom: ModelHeadroomStatus,
    isActive: Boolean,
    isDownloaded: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val hasWarning = headroom == ModelHeadroomStatus.EXCEEDS_HEADROOM ||
        headroom == ModelHeadroomStatus.HIGH_OOM_RISK
    val containerColor = if (isActive) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = when {
        isActive -> MaterialTheme.colorScheme.primary
        headroom == ModelHeadroomStatus.HIGH_OOM_RISK -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val statusPillText = when {
        isActive && isDownloaded -> "ACTIVE"
        isActive -> "ACTIVE · NOT DOWNLOADED"
        isDownloaded -> "DOWNLOADED"
        else -> "TAP TO DOWNLOAD"
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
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
                    if (isActive) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Active",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp),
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
                PillBadge(
                    text = statusPillText,
                    containerColor = if (isActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (isActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                PillBadge(
                    text = "~${formatFileSize(variant.estimatedRamBytes)} RAM",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
private fun CleanupLlmSettingsSection(
    capabilities: DeviceCapabilities,
    enabled: Boolean,
    activeModel: CleanupLlmModel?,
    downloadedModels: Set<CleanupLlmModel>,
    downloadState: CleanupModelDownloadState,
    storageBytes: Long,
    unusedStorageBytes: Long,
    isVerifyingIntegrity: Boolean,
    integrityReport: IntegrityReport?,
    onToggleEnabled: (Boolean) -> Unit,
    onRequestSelectModel: (CleanupLlmModel) -> Unit,
    onDownload: () -> Unit,
    onRequestRedownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onVerifyIntegrity: () -> Unit,
    onRequestDelete: () -> Unit,
    onDeleteUnused: () -> Unit,
    onDismissReport: () -> Unit,
) {
    val isDownloading = downloadState is CleanupModelDownloadState.Downloading
    val isVerifyingDownload = downloadState is CleanupModelDownloadState.Verifying
    val isBusy = isDownloading || isVerifyingDownload
    val activePresent = activeModel != null && activeModel in downloadedModels

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleEnabled(!enabled) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                tint = if (enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI transcript cleanup (Wispr-style)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Punctuation, filler removal & self-correction while keeping Taglish intact",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggleEnabled,
            )
        }

        if (capabilities.tier == DeviceTier.MID_RANGE) {
            Text(
                text = "Requires > 2.5 GB available RAM at runtime; Whisper unloads before cleanup runs to prevent OOM kills.",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            capabilities.allowedCleanupModels.forEach { model ->
                val isSelected = model == activeModel
                val isDownloaded = model in downloadedModels
                val isRecommended = model == capabilities.defaultCleanupModel
                CleanupModelCard(
                    model = model,
                    isSelected = isSelected,
                    isDownloaded = isDownloaded,
                    isRecommended = isRecommended,
                    enabled = !isSelected && !isBusy,
                    onClick = { onRequestSelectModel(model) },
                )
            }
        }

        if (activeModel != null) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeModel.shortLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = when (downloadState) {
                            is CleanupModelDownloadState.Downloading -> "Downloading ${downloadState.model.shortLabel}…"
                            is CleanupModelDownloadState.Verifying -> "Verifying ${downloadState.model.fileSpec.fileName}"
                            is CleanupModelDownloadState.Error -> "Download failed"
                            is CleanupModelDownloadState.Ready -> if (activePresent) "Ready on device" else "Not downloaded"
                            CleanupModelDownloadState.Idle -> if (activePresent) "Ready on device" else "Not downloaded (raw transcript used)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = formatFileSize(storageBytes),
                        style = VoicePadTabularStyles.monoBadge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            if (downloadState is CleanupModelDownloadState.Downloading) {
                val safeTotal = downloadState.totalBytes.coerceAtLeast(1L)
                val fraction = (downloadState.downloadedBytes.toFloat() / safeTotal.toFloat())
                    .coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        TextButton(onClick = onCancelDownload) {
                            Text(text = "Cancel")
                        }
                    }
                    LinearWavyProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    if (downloadState.usingFallback) {
                        Text(
                            text = "Using Hugging Face mirror",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            } else if (downloadState is CleanupModelDownloadState.Verifying) {
                LinearWavyProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            } else if (downloadState is CleanupModelDownloadState.Error) {
                Text(
                    text = downloadState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (integrityReport != null) {
                IntegrityReportPanel(
                    report = integrityReport,
                    onDismiss = onDismissReport,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (activePresent) {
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
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isVerifyingIntegrity) "Checking..." else "Verify",
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = onRequestRedownload,
                        enabled = !isVerifyingIntegrity && !isBusy,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Re-download", maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = onDownload,
                        enabled = !isBusy,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Download ${activeModel.shortLabel} (${formatFileSize(activeModel.fileSpec.expectedBytes)})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (activePresent && !isBusy) {
                TextButton(
                    onClick = onRequestDelete,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Delete ${activeModel.shortLabel} (${formatFileSize(storageBytes)})")
                }
            }

            if (unusedStorageBytes > 0L && !isBusy) {
                Surface(
                    onClick = onDeleteUnused,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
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
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Free unused cleanup models (${formatFileSize(unusedStorageBytes)})",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CleanupModelCard(
    model: CleanupLlmModel,
    isSelected: Boolean,
    isDownloaded: Boolean,
    isRecommended: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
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
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatFileSize(model.fileSpec.expectedBytes),
                    style = VoicePadTabularStyles.monoBadge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            Text(
                text = model.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PillBadge(
                    text = when {
                        isSelected && isDownloaded -> "SELECTED · READY"
                        isSelected -> "SELECTED"
                        isDownloaded -> "DOWNLOADED"
                        else -> "TAP TO DOWNLOAD"
                    },
                    containerColor = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                PillBadge(
                    text = "~${formatFileSize(model.estimatedRamBytes)} RAM",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (isRecommended) {
                    PillBadge(
                        text = "RECOMMENDED",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun PillBadge(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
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
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun IntegrityReportPanel(
    report: IntegrityReport,
    onDismiss: () -> Unit,
) {
    val containerColor = if (report.allValid) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        imageVector = if (report.allValid) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.ErrorOutline
                        },
                        contentDescription = null,
                        tint = if (report.allValid) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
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
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss report",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            report.files.forEachIndexed { index, status ->
                val isValid = status.exists && status.sizeMatches && status.sha256Matches
                val detail = when {
                    !status.exists -> "Missing"
                    !status.sizeMatches -> "Size mismatch"
                    !status.sha256Matches -> "SHA-256 mismatch"
                    else -> "SHA-256 OK"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                            text = detail,
                            style = VoicePadTabularStyles.monoBadge,
                            color = if (isValid) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        )
                    }
                    Text(
                        text = formatFileSize(status.actualBytes),
                        style = VoicePadTabularStyles.scrubberTime,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                if (index < report.files.lastIndex) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = VoicePadTabularStyles.monoBadge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            start = 24.dp,
            end = 24.dp,
            top = 20.dp,
            bottom = 6.dp,
        ),
    )
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        modifier = Modifier
            .padding(top = 12.dp)
            .padding(horizontal = 24.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

private val THEME_OPTIONS = listOf(
    ThemeMode.SYSTEM to "System",
    ThemeMode.LIGHT to "Light",
    ThemeMode.DARK to "Dark",
)

private val CODEC_OPTIONS = listOf(
    AudioCodec.OPUS to "Opus (.ogg)",
    AudioCodec.AAC to "AAC (.m4a)",
    AudioCodec.MP3 to "MP3 (.mp3)",
)
