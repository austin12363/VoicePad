package com.voicepad.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voicepad.app.audio.RecorderPhase
import com.voicepad.app.audio.RecordingSessionState
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.util.formatFileSize
import com.voicepad.app.util.formatTimerTenths

/**
 * Material 3 Expressive bottom control that starts recording immediately on tap
 * and morphs upward/outward out of the Record pill into a floating screen-recorder
 * style mini window while a session is active.
 */
@Composable
fun MorphingMiniRecorder(
    session: RecordingSessionState,
    selectedLanguageCode: String,
    isSaving: Boolean,
    onStartRecording: () -> Unit,
    onTogglePauseResume: () -> Unit,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onExpand: () -> Unit,
    onSelectQuickLanguage: (String) -> Unit,
    onOpenLanguageSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isActive = session.phase != RecorderPhase.IDLE || isSaving
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val sizeSpring = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    Box(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .animateContentSize(animationSpec = sizeSpring),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedContent(
            targetState = isActive,
            transitionSpec = {
                if (targetState) {
                    (fadeIn(effectsSpec) + scaleIn(
                        initialScale = 0.72f,
                        transformOrigin = TransformOrigin(0.5f, 1f),
                    )) togetherWith (fadeOut(effectsSpec) + scaleOut(
                        targetScale = 0.85f,
                        transformOrigin = TransformOrigin(0.5f, 1f),
                    ))
                } else {
                    (fadeIn(effectsSpec) + scaleIn(
                        initialScale = 0.85f,
                        transformOrigin = TransformOrigin(0.5f, 1f),
                    )) togetherWith (fadeOut(effectsSpec) + scaleOut(
                        targetScale = 0.72f,
                        transformOrigin = TransformOrigin(0.5f, 1f),
                    ))
                }
            },
            label = "morphing_mini_recorder",
        ) { expanded ->
            if (!expanded) {
                Surface(
                    onClick = onStartRecording,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Record",
                            style = MaterialTheme.typography.labelLarge.copy(
                                letterSpacing = 0.2.sp,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            } else {
                ExpandedMiniRecorderCard(
                    session = session,
                    selectedLanguageCode = selectedLanguageCode,
                    isSaving = isSaving,
                    onTogglePauseResume = onTogglePauseResume,
                    onSave = onSave,
                    onRequestDiscard = {
                        if (session.elapsedMs >= DISCARD_CONFIRM_THRESHOLD_MS) {
                            showDiscardConfirm = true
                        } else {
                            onDiscard()
                        }
                    },
                    onExpand = onExpand,
                    onSelectQuickLanguage = onSelectQuickLanguage,
                    onOpenLanguageSheet = onOpenLanguageSheet,
                )
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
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
                    text = "This ${formatTimerTenths(session.elapsedMs)} clip hasn't been saved yet and will be deleted.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDiscard()
                    },
                ) {
                    Text(
                        text = "Discard",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text(text = "Keep")
                }
            },
        )
    }
}

@Composable
private fun ExpandedMiniRecorderCard(
    session: RecordingSessionState,
    selectedLanguageCode: String,
    isSaving: Boolean,
    onTogglePauseResume: () -> Unit,
    onSave: () -> Unit,
    onRequestDiscard: () -> Unit,
    onExpand: () -> Unit,
    onSelectQuickLanguage: (String) -> Unit,
    onOpenLanguageSheet: () -> Unit,
) {
    val isRecording = session.phase == RecorderPhase.RECORDING
    val normalizedLang = WhisperLanguages.normalizeCode(selectedLanguageCode)

    val dotAlpha = if (isRecording) {
        val transition = rememberInfiniteTransition(label = "mini_rec_dot")
        val alpha by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "mini_rec_dot_alpha",
        )
        alpha
    } else {
        1f
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top bar: pulsing dot + timer + codec/size pill + expand button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .graphicsLayer { alpha = dotAlpha }
                        .clip(CircleShape)
                        .background(
                            if (isRecording) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                        ),
                )
                Text(
                    text = formatTimerTenths(session.elapsedMs),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                if (!isRecording && !isSaving) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            text = "PAUSED",
                            style = VoicePadTabularStyles.monoBadge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = "${session.audioCodec.shortLabel} · ~${formatFileSize(session.estimatedFileSizeBytes)}",
                        style = VoicePadTabularStyles.monoBadge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                IconButton(
                    onClick = onExpand,
                    enabled = !isSaving,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Expand recorder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Compact live reactive waveform
            LiveWaveformVisualizer(
                bars = session.liveWaveformBars,
                isRecording = isRecording,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .padding(end = 6.dp),
            )

            // Quick post-recording language selector strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MINI_LANGUAGE_OPTIONS.forEach { (code, label) ->
                    val isSelected = normalizedLang == code
                    FilterChip(
                        selected = isSelected,
                        enabled = !isSaving,
                        onClick = { onSelectQuickLanguage(code) },
                        shape = CircleShape,
                        modifier = Modifier.height(30.dp),
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = !isSaving,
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
                Surface(
                    onClick = onOpenLanguageSheet,
                    enabled = !isSaving,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = WhisperLanguages.badgeFor(selectedLanguageCode),
                            style = VoicePadTabularStyles.monoBadge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "All languages",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            // Bottom transport dock: Discard · Pause/Resume · Done
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    onClick = onRequestDiscard,
                    enabled = !isSaving,
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Discard recording",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Surface(
                    onClick = onTogglePauseResume,
                    enabled = !isSaving,
                    modifier = Modifier.height(44.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isRecording) {
                                Icons.Rounded.Pause
                            } else {
                                Icons.Rounded.PlayArrow
                            },
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                        )
                        Text(
                            text = if (isRecording) "Pause" else "Resume",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }

                Button(
                    onClick = onSave,
                    enabled = !isSaving,
                    shape = CircleShape,
                    modifier = Modifier.height(44.dp),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                    ),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private const val DISCARD_CONFIRM_THRESHOLD_MS = 3_000L

private val MINI_LANGUAGE_OPTIONS = listOf(
    "" to "Auto",
    "tl,en" to "Taglish",
    "tl" to "TL",
    "en" to "EN",
)
