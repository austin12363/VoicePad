package com.voicepad.app.ui.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.audio.AudioBitrateMode
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.audio.AudioEncodingEffort
import com.voicepad.app.audio.AudioInputPreset
import com.voicepad.app.audio.AudioSampleRateMode
import com.voicepad.app.data.prefs.ThemeMode
import com.voicepad.app.ui.components.ExpressiveGroupItem
import com.voicepad.app.ui.components.ExpressiveGroupedColumn
import com.voicepad.app.ui.components.ExpressiveIconContainer
import com.voicepad.app.ui.components.ExpressiveNavRow
import com.voicepad.app.ui.components.ExpressiveSectionHeader
import com.voicepad.app.ui.components.ExpressiveSlider
import com.voicepad.app.ui.components.ExpressiveSwitchRow
import com.voicepad.app.ui.components.ExpressiveTonalPill
import com.voicepad.app.ui.components.rememberVoicePadHaptics
import com.voicepad.app.ui.theme.LocalReducedMotion
import com.voicepad.app.ui.theme.expressiveCardContainerColor
import com.voicepad.app.util.VoicePadNotifications
import com.voicepad.app.util.formatFileSize
import kotlin.math.roundToInt

private val APPEARANCE_THEME_OPTIONS = listOf(
    ThemeMode.SYSTEM to "System",
    ThemeMode.LIGHT to "Light",
    ThemeMode.DARK to "Dark",
)

private val AUDIO_CODEC_OPTIONS = listOf(
    AudioCodec.OPUS to "Opus",
    AudioCodec.AAC to "xHE-AAC",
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
    val reducedMotion = LocalReducedMotion.current

    val prefs = uiState.preferences
    val micCaps = uiState.microphoneCapabilities
    val encoderCaps = uiState.audioEncoderCapabilities
    val encodingOptions = prefs.audioEncodingOptions
    val stereoEnabled = prefs.resolvedStereoEnabled(micCaps)
    val channelCount = if (stereoEnabled) 2 else 1
    val activeCodec = prefs.audioCodec
    val activeBitrate = activeCodec.clampBitrateKbps(prefs.audioBitrateKbps)
    val isCustomBitrate = activeBitrate !in activeCodec.presetBitratesKbps
    val isBandwidthLockedForAac = activeCodec == AudioCodec.AAC &&
        (encoderCaps.supportsXheAac || channelCount >= 2 || activeBitrate <= 48)

    var customSliderOpen by rememberSaveable(activeCodec.name) {
        mutableStateOf(activeBitrate !in activeCodec.presetBitratesKbps)
    }
    var sliderBitrateKbps by remember(activeCodec.name) {
        mutableIntStateOf(activeCodec.snapSliderBitrateKbps(activeBitrate))
    }
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(activeCodec, activeBitrate) {
        sliderBitrateKbps = activeCodec.snapSliderBitrateKbps(activeBitrate)
        if (activeBitrate !in activeCodec.presetBitratesKbps) {
            customSliderOpen = true
        }
    }

    val displayedBitrate = if (customSliderOpen) sliderBitrateKbps else activeBitrate
    val displayedPresetLabel = activeCodec.presetLabelOrNull(displayedBitrate) ?: "Custom"
    val formatSummary = when (activeCodec) {
        AudioCodec.OPUS -> "Best speech clarity at low bitrates · .ogg"
        AudioCodec.AAC -> if (encoderCaps.supportsXheAac) {
            "Ultra-low bitrate xHE-AAC speech · .m4a"
        } else {
            "Encodes as ${encoderCaps.activeAacProfileLabel} (.m4a) · xHE-AAC needs Android 17.1+"
        }
        AudioCodec.MP3 -> "Universal compatibility across all players · .mp3"
    }

    val expandEnter = if (reducedMotion) {
        EnterTransition.None
    } else {
        fadeIn(tween(180)) + expandVertically(tween(220))
    }
    val collapseExit = if (reducedMotion) {
        ExitTransition.None
    } else {
        fadeOut(tween(140)) + shrinkVertically(tween(200))
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (advancedExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 200),
        label = "advancedEncodingChevron",
    )

    SettingsScaffold(
        title = "Recording & Audio",
        subtitle = "Format, bitrate, and microphone routing",
        onNavigateBack = onNavigateBack,
    ) {
        // Codec, Bitrate & Progressive Advanced Encoding
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Audio format & bitrate")
            ExpressiveGroupedColumn {
                ExpressiveGroupItem(
                    position = 0,
                    total = 2,
                    contentPadding = PaddingValues(16.dp),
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
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = formatSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$displayedBitrate kbps · $displayedPresetLabel · ${if (channelCount >= 2) "Stereo" else "Mono"}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        ExpressiveTonalPill(
                            text = "~${formatFileSize(activeCodec.estimatedBytesPerHour(displayedBitrate))}/hr",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        activeCodec.presets.forEach { preset ->
                            val isSelected = !customSliderOpen && activeBitrate == preset.kbps
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptics.tap()
                                    customSliderOpen = false
                                    sliderBitrateKbps = activeCodec.snapSliderBitrateKbps(preset.kbps)
                                    viewModel.setAudioBitrateKbps(preset.kbps)
                                },
                                shape = CircleShape,
                                border = null,
                                label = {
                                    Text(
                                        text = "${preset.kbps}k",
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
                            selected = customSliderOpen || isCustomBitrate,
                            onClick = {
                                haptics.tap()
                                customSliderOpen = !customSliderOpen
                            },
                            shape = CircleShape,
                            border = null,
                            label = {
                                Text(
                                    text = if (isCustomBitrate || customSliderOpen) {
                                        "Custom · ${displayedBitrate}k"
                                    } else {
                                        "Custom"
                                    },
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

                    AnimatedVisibility(
                        visible = customSliderOpen,
                        enter = expandEnter,
                        exit = collapseExit,
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = "Custom bitrate",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = activeCodec.qualityDescription(sliderBitrateKbps),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            val canDecrease = sliderBitrateKbps > activeCodec.sliderMinBitrateKbps
                                            val canIncrease = sliderBitrateKbps < activeCodec.sliderMaxBitrateKbps
                                            IconButton(
                                                onClick = {
                                                    val next = activeCodec.snapSliderBitrateKbps(
                                                        sliderBitrateKbps - activeCodec.sliderStepKbps,
                                                    )
                                                    sliderBitrateKbps = next
                                                    haptics.segmentTick()
                                                    viewModel.setAudioBitrateKbps(next)
                                                },
                                                enabled = canDecrease,
                                                modifier = Modifier.size(48.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Remove,
                                                    contentDescription = "Decrease bitrate",
                                                )
                                            }
                                            Text(
                                                text = "${sliderBitrateKbps}k",
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            IconButton(
                                                onClick = {
                                                    val next = activeCodec.snapSliderBitrateKbps(
                                                        sliderBitrateKbps + activeCodec.sliderStepKbps,
                                                    )
                                                    sliderBitrateKbps = next
                                                    haptics.segmentTick()
                                                    viewModel.setAudioBitrateKbps(next)
                                                },
                                                enabled = canIncrease,
                                                modifier = Modifier.size(48.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Increase bitrate",
                                                )
                                            }
                                        }
                                    }

                                    ExpressiveSlider(
                                        value = sliderBitrateKbps.toFloat(),
                                        onValueChange = { raw ->
                                            val snapped = activeCodec.snapSliderBitrateKbps(raw.roundToInt())
                                            if (snapped != sliderBitrateKbps) {
                                                sliderBitrateKbps = snapped
                                                haptics.segmentTick()
                                            }
                                        },
                                        valueRange = activeCodec.sliderMinBitrateKbps.toFloat()..
                                            activeCodec.sliderMaxBitrateKbps.toFloat(),
                                        steps = 0,
                                        onValueChangeFinished = {
                                            viewModel.setAudioBitrateKbps(sliderBitrateKbps)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "${activeCodec.sliderMinBitrateKbps} kbps · Smaller",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "${activeCodec.sliderMaxBitrateKbps} kbps · Sharper",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ExpressiveGroupItem(
                    position = 1,
                    total = 2,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                haptics.tap()
                                advancedExpanded = !advancedExpanded
                            }
                            .semantics {
                                stateDescription = if (advancedExpanded) "Expanded" else "Collapsed"
                            }
                            .defaultMinSize(minHeight = 64.dp)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ExpressiveIconContainer(icon = Icons.Rounded.Tune)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Advanced encoding",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = encodingOptions.summaryLabel(
                                    includeEffort = activeCodec != AudioCodec.AAC,
                                    forceFullBandwidth = isBandwidthLockedForAac,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = if (advancedExpanded) "Collapse" else "Expand",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.rotate(chevronRotation),
                        )
                    }

                    AnimatedVisibility(
                        visible = advancedExpanded,
                        enter = expandEnter,
                        exit = collapseExit,
                    ) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            // Rate control
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Rate control",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    val modes = AudioBitrateMode.entries
                                    modes.forEachIndexed { index, mode ->
                                        SegmentedButton(
                                            selected = encodingOptions.bitrateMode == mode,
                                            onClick = {
                                                haptics.tap()
                                                viewModel.setAudioBitrateMode(mode)
                                            },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = modes.size,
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
                                                    text = mode.displayName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = encodingOptions.bitrateMode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (activeCodec == AudioCodec.OPUS) {
                                    Text(
                                        text = "Live recording uses single-pass VBR with maximum encoder effort. True two-pass VBR requires a finished file and cannot run during live capture.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                    )
                                }
                            }

                            // Encoding effort (Opus & MP3)
                            if (activeCodec != AudioCodec.AAC) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Encoding effort",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                        val efforts = AudioEncodingEffort.entries
                                        efforts.forEachIndexed { index, effort ->
                                            SegmentedButton(
                                                selected = encodingOptions.effort == effort,
                                                onClick = {
                                                    haptics.tap()
                                                    viewModel.setAudioEncodingEffort(effort)
                                                },
                                                shape = SegmentedButtonDefaults.itemShape(
                                                    index = index,
                                                    count = efforts.size,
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
                                                        text = effort.displayName,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                },
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = encodingOptions.effort.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            // Audio bandwidth
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Audio bandwidth",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    val rates = AudioSampleRateMode.entries
                                    rates.forEachIndexed { index, mode ->
                                        val selected = if (isBandwidthLockedForAac) {
                                            mode == AudioSampleRateMode.FULL_48K
                                        } else {
                                            encodingOptions.sampleRateMode == mode
                                        }
                                        SegmentedButton(
                                            selected = selected,
                                            enabled = !isBandwidthLockedForAac,
                                            onClick = {
                                                haptics.tap()
                                                viewModel.setAudioSampleRateMode(mode)
                                            },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = rates.size,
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
                                                    text = mode.shortLabel,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = if (isBandwidthLockedForAac) {
                                        "Locked to 48 kHz for ${encoderCaps.activeAacProfileLabel} low-bitrate & stereo compatibility."
                                    } else {
                                        encodingOptions.sampleRateMode.description
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (!encodingOptions.isDefault) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(
                                        onClick = {
                                            haptics.tap()
                                            viewModel.resetAudioEncodingOptions()
                                        },
                                        shape = CircleShape,
                                    ) {
                                        Text("Reset to recommended")
                                    }
                                }
                            }
                        }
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
}
