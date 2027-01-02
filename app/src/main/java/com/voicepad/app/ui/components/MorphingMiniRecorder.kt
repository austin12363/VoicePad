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
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voicepad.app.audio.RecorderPhase
import com.voicepad.app.audio.RecordingSessionState
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.ui.theme.LocalIsDarkTheme
import com.voicepad.app.ui.theme.LocalReducedMotion
import com.voicepad.app.util.formatTimerTenths

/**
 * Single continuous Liquid Glass surface that starts recording on tap,
 * morphs fluidly upward/outward from the primary-tinted Record pill into a floating frosted
 * mini window, and container-transforms into full-screen `RecorderScreen` via `SharedTransitionScope`.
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
    val reducedMotion = LocalReducedMotion.current
    val haptics = rememberVoicePadHaptics()
    val collapsedInteraction = remember { MutableInteractionSource() }
    val collapsedPressed by collapsedInteraction.collectIsPressedAsState()
    val collapsedScale by animateFloatAsState(
        targetValue = if (!isActive && collapsedPressed && !reducedMotion) 0.96f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "record_pill_press_scale",
    )

    val sizeSpring = spring<IntSize>(dampingRatio = 0.80f, stiffness = 360f)
    val boundsSpring = spring<androidx.compose.ui.geometry.Rect>(dampingRatio = 0.84f, stiffness = 380f)

    val cornerRadius by animateDpAsState(
        targetValue = if (isActive) 28.dp else 32.dp,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 380f),
        label = "mini_recorder_corner",
    )
    val shadowElevation by animateDpAsState(
        targetValue = if (isActive) 8.dp else 5.dp,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 200),
        label = "mini_recorder_elevation",
    )
    val shape = RoundedCornerShape(cornerRadius)

    val sharedSurfaceModifier = if (isActive && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = SHARED_RECORDER_SURFACE),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> if (reducedMotion) snap() else boundsSpring },
                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                clipInOverlayDuringTransition = OverlayClip(shape),
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier.padding(horizontal = 16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = sharedSurfaceModifier
                .graphicsLayer {
                    scaleX = collapsedScale
                    scaleY = collapsedScale
                }
                .then(if (isActive) Modifier.fillMaxWidth().widthIn(max = 420.dp) else Modifier)
                .then(
                    if (reducedMotion) Modifier else Modifier.animateContentSize(
                        animationSpec = sizeSpring,
                        alignment = Alignment.BottomCenter,
                    ),
                )
                .liquidGlass(
                    shape = shape,
                    variant = if (isActive) LiquidGlassVariant.REGULAR else LiquidGlassVariant.TINTED,
                    tintColor = MaterialTheme.colorScheme.primary,
                    interactionSource = if (!isActive) collapsedInteraction else null,
                    elevation = shadowElevation,
                ),
        ) {
            AnimatedContent(
                targetState = isActive,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(snap()).togetherWith(fadeOut(snap()))
                    } else {
                        fadeIn(tween(durationMillis = 190, delayMillis = 60)) togetherWith
                            fadeOut(tween(durationMillis = 120))
                    }
                },
                label = "morphing_mini_recorder_content",
            ) { expanded ->
                if (!expanded) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 56.dp)
                            .clickable(
                                role = Role.Button,
                                interactionSource = collapsedInteraction,
                                indication = null,
                            ) {
                                haptics.primaryAction()
                                onStartRecording()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = "Record",
                                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.2.sp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                } else {
                    ExpandedMiniRecorderContent(
                        session = session,
                        selectedLanguageCode = selectedLanguageCode,
                        isSaving = isSaving,
                        onTogglePauseResume = {
                            haptics.primaryAction()
                            onTogglePauseResume()
                        },
                        onSave = {
                            haptics.primaryAction()
                            onSave()
                        },
                        onRequestDiscard = {
                            haptics.reject()
                            if (session.elapsedMs >= DISCARD_CONFIRM_THRESHOLD_MS) {
                                showDiscardConfirm = true
                            } else {
                                onDiscard()
                            }
                        },
                        onExpand = {
                            haptics.tap()
                            onExpand()
                        },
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
                        haptics.reject()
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
    val reducedMotion = LocalReducedMotion.current
    val haptics = rememberVoicePadHaptics()

    val dotAlpha = if (isRecording && !reducedMotion) {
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
            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Top row: dot + timer + Stereo pill + 48dp language popover + 48dp expand button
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
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = sharedElementModifier(SHARED_RECORDER_TIMER),
            )
            if (session.channelCount >= 2) {
                ExpressiveTonalPill(
                    text = "Stereo",
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(modifier = Modifier.weight(1f))

            Box {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        onClick = {
                            haptics.tap()
                            languageMenuExpanded = true
                        },
                        enabled = !isSaving,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 11.dp, end = 7.dp, top = 7.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = WhisperLanguages.badgeFor(selectedLanguageCode),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Change language",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                DropdownMenu(
                    expanded = languageMenuExpanded,
                    onDismissRequest = { languageMenuExpanded = false },
                    shape = RoundedCornerShape(22.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 0.dp,
                    shadowElevation = 4.dp,
                ) {
                    FlowRow(
                        modifier = Modifier
                            .widthIn(min = 216.dp, max = 264.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MINI_LANGUAGE_OPTIONS.forEach { (code, label) ->
                            val isSelected = normalizedLang == code
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptics.tap()
                                    onSelectQuickLanguage(code)
                                    languageMenuExpanded = false
                                },
                                shape = CircleShape,
                                border = null,
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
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
                    LiquidGlassHairline()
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
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInFull,
                    contentDescription = "Expand recorder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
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
                .padding(end = 10.dp),
        )

        // Bottom transport row with 48dp minimum touch targets
        val isDark = LocalIsDarkTheme.current
        val neutralControlFill = if (isDark) {
            Color.White.copy(alpha = 0.11f)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                onClick = onRequestDiscard,
                enabled = !isSaving,
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                color = neutralControlFill,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Discard recording",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Surface(
                onClick = onTogglePauseResume,
                enabled = !isSaving,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                shape = CircleShape,
                color = neutralControlFill,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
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
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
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
