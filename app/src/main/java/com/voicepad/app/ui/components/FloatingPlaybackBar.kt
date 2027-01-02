package com.voicepad.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voicepad.app.ui.theme.LocalIsDarkTheme
import com.voicepad.app.ui.theme.LocalReducedMotion
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.util.formatDuration
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Floating borderless Material 3 Expressive playback dock with `48.dp` play/pause,
 * `SliderState`-backed scrubber, tabular timestamp readout, and `48.dp` speed cycle pill.
 */
@Composable
fun FloatingPlaybackBar(
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    playbackSpeed: Float,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCycleSpeed: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    skipSilenceEnabled: Boolean = false,
    onToggleSkipSilence: (() -> Unit)? = null,
) {
    val safeDurationMs = durationMs.coerceAtLeast(0L)
    val clampedPositionMs = positionMs.coerceIn(0L, safeDurationMs)
    val reducedMotion = LocalReducedMotion.current
    val haptics = rememberVoicePadHaptics()

    var isDragging by remember { mutableStateOf(false) }
    var dragPositionFloat by remember { mutableFloatStateOf(0f) }

    val sliderMax = safeDurationMs.toFloat().coerceAtLeast(1f)
    val sliderValue = if (isDragging) {
        dragPositionFloat.coerceIn(0f, sliderMax)
    } else {
        clampedPositionMs.toFloat().coerceIn(0f, sliderMax)
    }
    val displayedPositionMs = if (isDragging) dragPositionFloat.toLong() else clampedPositionMs

    val isDark = LocalIsDarkTheme.current
    val buttonContainer by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 180),
        label = "playback_btn_fill",
    )
    val buttonContent by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.onPrimary
        },
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 180),
        label = "playback_btn_icon",
    )
    val secondaryFill = if (isDark) {
        androidx.compose.ui.graphics.Color.White.copy(alpha = 0.10f)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(32.dp),
                variant = LiquidGlassVariant.REGULAR,
                elevation = 6.dp,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = {
                    haptics.primaryAction()
                    onTogglePlayPause()
                },
                enabled = enabled,
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                color = buttonContainer,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                AnimatedContent(
                    targetState = isPlaying,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(snap()).togetherWith(fadeOut(snap()))
                        } else {
                            (fadeIn(tween(120)) + scaleIn(initialScale = 0.8f, animationSpec = spring(dampingRatio = 0.72f)))
                                .togetherWith(fadeOut(tween(100)) + scaleOut(targetScale = 0.8f))
                        }
                    },
                    contentAlignment = Alignment.Center,
                    label = "playback_icon_anim",
                ) { playing ->
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Pause playback" else "Play recording",
                        tint = buttonContent,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ExpressiveSlider(
                    value = sliderValue,
                    onValueChange = { next ->
                        isDragging = true
                        dragPositionFloat = next
                    },
                    onValueChangeFinished = {
                        val targetMs = dragPositionFloat.toLong().coerceIn(0L, safeDurationMs)
                        isDragging = false
                        haptics.tap()
                        onSeekTo(targetMs)
                    },
                    valueRange = 0f..sliderMax,
                    enabled = enabled && safeDurationMs > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatDuration(displayedPositionMs),
                        style = VoicePadTabularStyles.scrubberTime,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = formatDuration(safeDurationMs),
                        style = VoicePadTabularStyles.scrubberTime,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    )
                }
            }

            if (onToggleSkipSilence != null) {
                Spacer(modifier = Modifier.width(8.dp))
                val skipFill by animateColorAsState(
                    targetValue = if (skipSilenceEnabled && enabled) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    } else {
                        secondaryFill
                    },
                    animationSpec = if (reducedMotion) snap() else tween(durationMillis = 160),
                    label = "skip_silence_fill",
                )
                val skipTint by animateColorAsState(
                    targetValue = when {
                        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        skipSilenceEnabled -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    animationSpec = if (reducedMotion) snap() else tween(durationMillis = 160),
                    label = "skip_silence_tint",
                )
                Surface(
                    onClick = {
                        haptics.tap()
                        onToggleSkipSilence()
                    },
                    enabled = enabled,
                    shape = CircleShape,
                    color = skipFill,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics {
                            contentDescription = "Skip silence"
                            stateDescription = if (skipSilenceEnabled) "On" else "Off"
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.FastForward,
                            contentDescription = null,
                            tint = skipTint,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                onClick = {
                    haptics.tap()
                    onCycleSpeed()
                },
                enabled = enabled,
                shape = CircleShape,
                color = secondaryFill,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                modifier = Modifier.defaultMinSize(minWidth = 52.dp, minHeight = 48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = formatPlaybackSpeed(playbackSpeed),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (enabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}

private fun formatPlaybackSpeed(speed: Float): String {
    val hundredths = (speed * 100f).roundToInt()
    val label = if (hundredths % 10 != 0) {
        String.format(Locale.US, "%.2f", speed)
    } else {
        String.format(Locale.US, "%.1f", speed)
    }
    return "${label}×"
}
