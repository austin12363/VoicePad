package com.voicepad.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voicepad.app.audio.RecorderPhase
import com.voicepad.app.audio.RecordingSessionState
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.util.formatTimerTenths

/**
 * Single continuous Material 3 Expressive surface that starts recording on tap,
 * morphs fluidly upward/outward from the Record pill into a sleek floating mini window,
 * and container-transforms into full-screen `RecorderScreen` via `SharedTransitionScope`.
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
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val isActive = session.phase != RecorderPhase.IDLE || isSaving
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val sizeSpring = spring<IntSize>(dampingRatio = 0.80f, stiffness = 360f)
    val boundsSpring = spring<androidx.compose.ui.geometry.Rect>(dampingRatio = 0.84f, stiffness = 380f)

    val containerColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "mini_recorder_container",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "mini_recorder_border",
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isActive) 28.dp else 32.dp,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
        label = "mini_recorder_corner",
    )

    val sharedSurfaceModifier = if (isActive && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = SHARED_RECORDER_SURFACE),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> boundsSpring },
                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(cornerRadius)),
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier.padding(horizontal = 16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = sharedSurfaceModifier
                .then(if (isActive) Modifier.fillMaxWidth().widthIn(max = 420.dp) else Modifier)
                .animateContentSize(
                    animationSpec = sizeSpring,
                    alignment = Alignment.BottomCenter,
                ),
            shape = RoundedCornerShape(cornerRadius),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            AnimatedContent(
                targetState = isActive,
                transitionSpec = {
                    fadeIn(tween(durationMillis = 190, delayMillis = 60)) togetherWith
                        fadeOut(tween(durationMillis = 120))
                },
                label = "morphing_mini_recorder_content",
            ) { expanded ->
                if (!expanded) {
                    Surface(
                        onClick = onStartRecording,
                        color = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(cornerRadius),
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
                    ExpandedMiniRecorderContent(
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
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    )
                }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandedMiniRecorderContent(
    session: RecordingSessionState,
    selectedLanguageCode: String,
    isSaving: Boolean,
    onTogglePauseResume: () -> Unit,
    onSave: () -> Unit,
    onRequestDiscard: () -> Unit,
    onExpand: () -> Unit,
    onSelectQuickLanguage: (String) -> Unit,
    onOpenLanguageSheet: () -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val isRecording = session.phase == RecorderPhase.RECORDING
    val normalizedLang = WhisperLanguages.normalizeCode(selectedLanguageCode)
    var languageMenuExpanded by remember { mutableStateOf(false) }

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

    val elementSpring = spring<androidx.compose.ui.geometry.Rect>(dampingRatio = 0.85f, stiffness = 380f)
    @Composable
    fun sharedElementModifier(key: String): Modifier =
        if (sharedTransitionScope != null && animatedVisibilityScope != null) {
            with(sharedTransitionScope) {
                Modifier.sharedElement(
                    sharedContentState = rememberSharedContentState(key = key),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = { _, _ -> elementSpring },
                )
            }
        } else {
            Modifier
        }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Top bar: dot + timer + codec/ch badge + compact language popover button + expand button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = sharedElementModifier(SHARED_RECORDER_DOT)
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
                modifier = sharedElementModifier(SHARED_RECORDER_TIMER),
            )
            if (session.channelCount >= 2) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = "ST",
                        style = VoicePadTabularStyles.monoBadge.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))

            // Quick language pill popover (no horizontal chip row cluttering the popup)
            Box {
                Surface(
                    onClick = { languageMenuExpanded = true },
                    enabled = !isSaving,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 9.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = WhisperLanguages.badgeFor(selectedLanguageCode),
                            style = VoicePadTabularStyles.monoBadge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Change language",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                DropdownMenu(
                    expanded = languageMenuExpanded,
                    onDismissRequest = { languageMenuExpanded = false },
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                ) {
                    FlowRow(
                        modifier = Modifier
                            .widthIn(min = 216.dp, max = 260.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MINI_LANGUAGE_OPTIONS.forEach { (code, label) ->
                            val isSelected = normalizedLang == code
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    onSelectQuickLanguage(code)
                                    languageMenuExpanded = false
                                },
                                shape = CircleShape,
                                modifier = Modifier.height(32.dp),
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    DropdownMenuItem(
                        text = { Text("All languages…", style = MaterialTheme.typography.bodyMedium) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Translate, null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            languageMenuExpanded = false
                            onOpenLanguageSheet()
                        },
                    )
                }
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

        // Sleek live reactive waveform
        LiveWaveformVisualizer(
            bars = session.liveWaveformBars,
            isRecording = isRecording,
            modifier = sharedElementModifier(SHARED_RECORDER_WAVEFORM)
                .fillMaxWidth()
                .height(44.dp)
                .padding(end = 6.dp),
        )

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
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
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

const val SHARED_RECORDER_SURFACE = "recorder_surface"
const val SHARED_RECORDER_DOT = "recorder_dot"
const val SHARED_RECORDER_TIMER = "recorder_timer"
const val SHARED_RECORDER_WAVEFORM = "recorder_waveform"

private const val DISCARD_CONFIRM_THRESHOLD_MS = 3_000L

private val MINI_LANGUAGE_OPTIONS = listOf(
    "" to "Auto",
    "tl,en" to "Taglish",
    "tl" to "TL",
    "en" to "EN",
)
