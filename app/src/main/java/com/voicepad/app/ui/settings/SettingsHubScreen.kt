package com.voicepad.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.BuildConfig
import com.voicepad.app.data.prefs.ThemeMode
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.speech.AiTitleModelState
import com.voicepad.app.speech.SpeakerModelState
import com.voicepad.app.ui.components.ExpressiveGroupedColumn
import com.voicepad.app.ui.components.ExpressiveIconContainer
import com.voicepad.app.ui.components.ExpressiveNavRow
import com.voicepad.app.ui.components.ExpressiveSectionHeader
import com.voicepad.app.ui.components.ExpressiveTonalPill
import com.voicepad.app.ui.components.rememberVoicePadHaptics
import com.voicepad.app.update.UpdateUiState

/**
 * Shared scaffold for Settings Hub and sub-screens using Material 3 1.5.0
 * `LargeFlexibleTopAppBar` with exit-until-collapsed scroll behavior.
 */
@Composable
internal fun SettingsScaffold(
    title: String,
    subtitle: String? = null,
    onNavigateBack: () -> Unit,
    floatingActionButton: @Composable () -> Unit = {},
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val haptics = rememberVoicePadHaptics()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        floatingActionButton = floatingActionButton,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                subtitle = subtitle?.let { sub ->
                    {
                        Text(
                            text = sub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            haptics.tap()
                            onNavigateBack()
                        },
                        modifier = Modifier.size(48.dp),
                    ) {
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
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        val baseModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .let { if (scrollable) it.verticalScroll(rememberScrollState()) else it }
            .padding(horizontal = 16.dp)

        Column(
            modifier = baseModifier,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = content,
        )
    }
}

@Composable
fun SettingsHubScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenRecording: () -> Unit,
    onOpenGroups: () -> Unit,
    onOpenSpeech: () -> Unit,
    onOpenAiVoice: () -> Unit,
    onOpenUpdates: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = rememberVoicePadHaptics()
    val prefs = uiState.preferences
    val micCaps = uiState.microphoneCapabilities
    val stereoEnabled = prefs.resolvedStereoEnabled(micCaps)
    val activeBitrate = prefs.audioCodec.clampBitrateKbps(prefs.audioBitrateKbps)

    val appearanceSummary = buildList {
        add(
            when (prefs.themeMode) {
                ThemeMode.SYSTEM -> "System"
                ThemeMode.LIGHT -> "Light"
                ThemeMode.DARK -> "Dark"
            },
        )
        if (prefs.themeMode != ThemeMode.LIGHT && prefs.useAmoledDark) add("AMOLED")
        if (prefs.useDynamicColor) add("Dynamic color")
    }.joinToString(" · ")

    val recordingSummary = "${prefs.audioCodec.displayName} ${activeBitrate} kbps · ${if (stereoEnabled) "Stereo" else "Mono"}"
    val groupCount = uiState.groups.size
    val groupsSummary = when (groupCount) {
        0 -> "No groups yet"
        1 -> "1 group"
        else -> "$groupCount groups"
    }

    val speechSummary = "${uiState.activeWhisperVariant.shortLabel} · ${WhisperLanguages.displayNameFor(prefs.defaultLanguage)}"

    val aiVoiceSummary = buildList {
        if (!prefs.autoTitleFromTranscript) {
            add("Auto-title off")
        } else if (prefs.useAiTitleGenerator && uiState.aiTitleModelState is AiTitleModelState.Ready) {
            add("Gemma 3 titles")
        } else {
            add("Instant titles")
        }
        val speakerReady = uiState.speakerModelState is SpeakerModelState.Ready
        if (prefs.whisperTuning.speakerIdentificationEnabled && speakerReady) {
            add("Speaker ID on")
        } else if (speakerReady) {
            add("Speaker ID ready")
        } else {
            add("Speaker ID optional")
        }
    }.joinToString(" · ")

    val updateAvailable = uiState.updateState as? UpdateUiState.UpdateAvailable
    val updateReady = uiState.updateState as? UpdateUiState.ReadyToInstall
    val updatesBadge = when {
        updateReady != null -> "Ready"
        updateAvailable != null -> updateAvailable.release.tagName
        else -> null
    }

    SettingsScaffold(
        title = "Settings",
        subtitle = "Offline studio preferences",
        onNavigateBack = onNavigateBack,
    ) {
        // Optional prominent banner when a newer release is found or downloaded
        if (updateAvailable != null || updateReady != null) {
            val bannerTitle = if (updateReady != null) {
                "${updateReady.release.tagName} ready to install"
            } else {
                "VoicePad ${updateAvailable?.release?.tagName} available"
            }
            val bannerBody = if (updateReady != null) {
                "Tap to finish installing the verified update."
            } else {
                "Download the latest release and review what changed."
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable {
                        haptics.tap()
                        onOpenUpdates()
                    },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ExpressiveIconContainer(
                        icon = Icons.Rounded.SystemUpdate,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = bannerTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = bannerBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                    ExpressiveTonalPill(
                        text = "Open",
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Personalize & Audio")
            ExpressiveGroupedColumn {
                ExpressiveNavRow(
                    position = 0,
                    total = 3,
                    title = "Appearance",
                    subtitle = appearanceSummary,
                    icon = Icons.Rounded.Palette,
                    onClick = onOpenAppearance,
                )
                ExpressiveNavRow(
                    position = 1,
                    total = 3,
                    title = "Recording & Audio",
                    subtitle = recordingSummary,
                    icon = Icons.Rounded.GraphicEq,
                    onClick = onOpenRecording,
                )
                ExpressiveNavRow(
                    position = 2,
                    total = 3,
                    title = "Groups",
                    subtitle = groupsSummary,
                    icon = Icons.Rounded.FolderOpen,
                    onClick = onOpenGroups,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "Offline Intelligence")
            ExpressiveGroupedColumn {
                ExpressiveNavRow(
                    position = 0,
                    total = 2,
                    title = "Speech & Models",
                    subtitle = speechSummary,
                    icon = Icons.Rounded.Memory,
                    onClick = onOpenSpeech,
                )
                ExpressiveNavRow(
                    position = 1,
                    total = 2,
                    title = "AI & Voice Features",
                    subtitle = aiVoiceSummary,
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = onOpenAiVoice,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveSectionHeader(title = "System")
            ExpressiveGroupedColumn {
                ExpressiveNavRow(
                    position = 0,
                    total = 1,
                    title = "Updates & About",
                    subtitle = "VoicePad v${BuildConfig.VERSION_NAME} · 100% offline",
                    icon = Icons.Rounded.SystemUpdate,
                    badgeText = updatesBadge,
                    onClick = onOpenUpdates,
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}
