package com.voicepad.app.ui.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.audio.AudioInputPreset
import com.voicepad.app.data.prefs.ThemeMode
import com.voicepad.app.ui.components.ExpressiveGroupItem
import com.voicepad.app.ui.components.ExpressiveGroupedColumn
import com.voicepad.app.ui.components.ExpressiveIconContainer
import com.voicepad.app.ui.components.ExpressiveNavRow
import com.voicepad.app.ui.components.ExpressiveSectionHeader
import com.voicepad.app.ui.components.ExpressiveSwitchRow
import com.voicepad.app.ui.components.ExpressiveTonalPill
import com.voicepad.app.ui.components.rememberVoicePadHaptics
import com.voicepad.app.ui.theme.expressiveCardContainerColor
import com.voicepad.app.util.VoicePadNotifications
import com.voicepad.app.util.formatFileSize

private val APPEARANCE_THEME_OPTIONS = listOf(
    ThemeMode.SYSTEM to "System",
    ThemeMode.LIGHT to "Light",
    ThemeMode.DARK to "Dark",
)

private val AUDIO_CODEC_OPTIONS = listOf(
    AudioCodec.OPUS to "Opus",
    AudioCodec.AAC to "AAC",
    AudioCodec.MP3 to "MP3",
)

@Composable
fun AppearanceSettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = rememberVoicePadHaptics()
    val prefs = uiState.preferences
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val canEnableAmoled = prefs.themeMode != ThemeMode.LIGHT

    SettingsScaffold(
        title = "Appearance",
        subtitle = "Theme, pure black, and wallpaper color",
        onNavigateBack = onNavigateBack,
    ) {
        // Live mini preview strip reflecting active palette tokens
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Preview",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    ExpressiveTonalPill(
                        text = buildString {
                            append(
                                when (prefs.themeMode) {
                                    ThemeMode.SYSTEM -> "System"
                                    ThemeMode.LIGHT -> "Light"
                                    ThemeMode.DARK -> "Dark"
                                },
                            )
                            if (canEnableAmoled && prefs.useAmoledDark) append(" · AMOLED")
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = expressiveCardContainerColor(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Morning standup notes",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "02:14 · Ready to read",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        // Mini waveform bars reflecting primary accent
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(10.dp, 20.dp, 14.dp, 24.dp, 12.dp).forEach { barHeight ->
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(barHeight)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Theme")
            ExpressiveGroupedColumn {
                ExpressiveGroupItem(
                    position = 0,
                    total = 3,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(bottom = 12.dp),
                    ) {
                        ExpressiveIconContainer(icon = Icons.Rounded.Palette)
                        Column {
                            Text(
                                text = "Color mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Follow device appearance or lock light/dark",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        APPEARANCE_THEME_OPTIONS.forEachIndexed { index, (mode, label) ->
                            SegmentedButton(
                                selected = prefs.themeMode == mode,
                                onClick = {
                                    haptics.tap()
                                    viewModel.setThemeMode(mode)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = APPEARANCE_THEME_OPTIONS.size,
                                ),
                                border = BorderStroke(0.dp, Color.Transparent),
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
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                        }
                    }
                }

                ExpressiveSwitchRow(
                    position = 1,
                    total = 3,
                    title = "AMOLED pure black",
                    subtitle = if (canEnableAmoled) {
                        "True #000000 surfaces on OLED displays in dark mode"
                    } else {
                        "Switch color mode to Dark or System to enable"
                    },
                    checked = prefs.useAmoledDark && canEnableAmoled,
                    enabled = canEnableAmoled,
                    icon = Icons.Rounded.Contrast,
                    onCheckedChange = viewModel::setUseAmoledDark,
                )

                ExpressiveSwitchRow(
                    position = 2,
                    total = 3,
                    title = "Dynamic color",
                    subtitle = if (supportsDynamicColor) {
                        "Adapt accents from your Android wallpaper"
                    } else {
                        "Requires Android 12 or newer"
                    },
                    checked = prefs.useDynamicColor && supportsDynamicColor,
                    enabled = supportsDynamicColor,
                    icon = Icons.Rounded.AutoAwesome,
                    onCheckedChange = viewModel::setUseDynamicColor,
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordingSettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = rememberVoicePadHaptics()
    var showCustomBitrateDialog by rememberSaveable { mutableStateOf(false) }

    val prefs = uiState.preferences
    val micCaps = uiState.microphoneCapabilities
    val stereoEnabled = prefs.resolvedStereoEnabled(micCaps)
    val channelCount = if (stereoEnabled) 2 else 1
    val activeCodec = prefs.audioCodec
    val activeBitrate = activeCodec.clampBitrateKbps(prefs.audioBitrateKbps)
    val isCustomBitrate = activeBitrate !in activeCodec.presetBitratesKbps

    SettingsScaffold(
        title = "Recording & Audio",
        subtitle = "Format, bitrate, and microphone routing",
        onNavigateBack = onNavigateBack,
    ) {
        // Codec & Bitrate
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Audio format & bitrate")
            ExpressiveGroupedColumn {
                ExpressiveGroupItem(
                    position = 0,
                    total = 1,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AUDIO_CODEC_OPTIONS.forEachIndexed { index, (codec, label) ->
                            SegmentedButton(
                                selected = activeCodec == codec,
                                onClick = {
                                    haptics.tap()
                                    viewModel.setAudioCodec(codec)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = AUDIO_CODEC_OPTIONS.size,
                                ),
                                border = BorderStroke(0.dp, Color.Transparent),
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
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$activeBitrate kbps · ${if (channelCount >= 2) "Stereo" else "Mono"}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ExpressiveTonalPill(
                            text = "~${formatFileSize(activeCodec.estimatedBytesPerHour(activeBitrate))}/hr",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        activeCodec.presetBitratesKbps.forEach { preset ->
                            val isSelected = activeBitrate == preset
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptics.tap()
                                    viewModel.setAudioBitrateKbps(preset)
                                },
                                shape = CircleShape,
                                border = null,
                                label = {
                                    Text(
                                        text = "${preset}k",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                        }
                        FilterChip(
                            selected = isCustomBitrate,
                            onClick = {
                                haptics.tap()
                                showCustomBitrateDialog = true
                            },
                            shape = CircleShape,
                            border = null,
                            label = {
                                Text(
                                    text = if (isCustomBitrate) "Custom (${activeBitrate}k)" else "Custom",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                )
                            },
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
        }

        // Microphones & Stereo
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Microphones & channels")
            ExpressiveGroupedColumn {
                ExpressiveGroupItem(
                    position = 0,
                    total = 2,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp,
                        top = 12.dp,
                        end = 8.dp,
                        bottom = 14.dp,
                    ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ExpressiveIconContainer(icon = Icons.Rounded.Mic)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Detected microphones",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = micCaps.summaryLabel(),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                haptics.tap()
                                viewModel.refreshMicrophoneCapabilities()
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

                    if (micCaps.micDetails.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(end = 8.dp),
                        ) {
                            micCaps.micDetails.take(4).forEach { mic ->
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
                    position = 1,
                    total = 2,
                    title = "Stereo recording",
                    subtitle = if (micCaps.supportsStereoCapture) {
                        "2-channel 48 kHz capture (recommended ${activeCodec.recommendedBitrateKbps(2)} kbps)"
                    } else {
                        "Mono only on this device hardware"
                    },
                    checked = stereoEnabled,
                    enabled = micCaps.supportsStereoCapture,
                    onCheckedChange = viewModel::setStereoRecordingEnabled,
                )
            }
        }

        // Input Preset radio rows
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Microphone input preset")
            ExpressiveGroupedColumn {
                val presets = AudioInputPreset.entries
                presets.forEachIndexed { index, preset ->
                    val isSelected = prefs.audioInputPreset == preset
                    val enabled = preset != AudioInputPreset.UNPROCESSED || micCaps.supportsUnprocessedSource
                    ExpressiveGroupItem(
                        position = index,
                        total = presets.size,
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            expressiveCardContainerColor()
                        },
                        enabled = enabled,
                        onClick = {
                            haptics.tap()
                            viewModel.setAudioInputPreset(preset)
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 68.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 68.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                                enabled = enabled,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = preset.shortLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (enabled) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Text(
                                    text = if (enabled) {
                                        preset.description
                                    } else {
                                        "Unavailable on this device microphone"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Notifications & Live Updates
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Notifications & Live Updates")
            ExpressiveGroupedColumn {
                val context = LocalContext.current
                val supportsLiveUpdates = Build.VERSION.SDK_INT >= VoicePadNotifications.API_LIVE_UPDATES
                var liveUpdatesEnabled by remember {
                    mutableStateOf(VoicePadNotifications.canPostLiveUpdates(context))
                }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    liveUpdatesEnabled = VoicePadNotifications.canPostLiveUpdates(context)
                }
                val badgeText = when {
                    supportsLiveUpdates && liveUpdatesEnabled -> "Active"
                    supportsLiveUpdates -> "Enable"
                    else -> null
                }
                val badgeContainer = if (supportsLiveUpdates && liveUpdatesEnabled) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                }
                val badgeContent = if (supportsLiveUpdates && liveUpdatesEnabled) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                }
                ExpressiveNavRow(
                    position = 0,
                    total = 1,
                    title = if (supportsLiveUpdates) "Live Updates" else "Recording notifications",
                    subtitle = if (supportsLiveUpdates) {
                        if (liveUpdatesEnabled) {
                            "Promoted status bar chip and lock screen progress are allowed"
                        } else {
                            "Allow promoted ongoing notifications for the live timer chip"
                        }
                    } else {
                        "Manage recording timer, transcription, and download alerts"
                    },
                    icon = Icons.Rounded.NotificationsActive,
                    badgeText = badgeText,
                    badgeContainerColor = badgeContainer,
                    badgeContentColor = badgeContent,
                    onClick = {
                        val opened = runCatching {
                            context.startActivity(
                                VoicePadNotifications.createLiveUpdateSettingsIntent(context),
                            )
                        }.isSuccess
                        if (!opened) {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    },
                                )
                            }
                        }
                    },
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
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
}

@Composable
private fun CustomBitrateDialog(
    codec: AudioCodec,
    currentBitrateKbps: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberVoicePadHaptics()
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
                suffix = { Text("kbps", style = MaterialTheme.typography.labelMedium) },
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
                    onDone = {
                        if (validBitrate != null) {
                            haptics.primaryAction()
                            onConfirm(validBitrate)
                        }
                    },
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (validBitrate != null) {
                        haptics.primaryAction()
                        onConfirm(validBitrate)
                    }
                },
                enabled = isValid,
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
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
