package com.voicepad.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.voicepad.app.ui.theme.LocalReducedMotion

/**
 * Borderless Material 3 Expressive progress card shown below already-revealed
 * transcript chunks while Whisper decodes the next chunk on-device.
 */
@Composable
fun BreathingTranscriptionCard(
    isQueued: Boolean,
    progressChunk: Int,
    totalChunks: Int,
    hasRevealedChunks: Boolean,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val breath = if (reducedMotion) {
        0.5f
    } else {
        val infinite = rememberInfiniteTransition(label = "breathing_transcription")
        val animated by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "breath_pulse",
        )
        animated
    }

    val containerAccent = if (isQueued) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val indicatorContainer = if (isQueued) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val shimmerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.08f + 0.07f * breath)

    val statusTitle = when {
        isQueued -> "Queued for offline transcription…"
        totalChunks > 0 -> {
            val part = progressChunk.coerceIn(1, totalChunks)
            if (hasRevealedChunks) "Listening to part $part of $totalChunks…"
            else "Transcribing part $part of $totalChunks…"
        }
        else -> "Preparing audio on device…"
    }

    val statusCaption = when {
        isQueued -> "Audio stays on this device and streams chunk by chunk once decoding starts."
        hasRevealedChunks -> "Completed sections appear above as Whisper finishes each part."
        else -> "Processing locally with Whisper. Each part appears here as soon as it's decoded."
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (reducedMotion) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(MaterialShapes.SoftBurst.toShape())
                            .background(indicatorContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = containerAccent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                } else {
                    ContainedLoadingIndicator(
                        modifier = Modifier.size(48.dp),
                        containerColor = indicatorContainer,
                        indicatorColor = containerAccent,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = statusCaption,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!isQueued && totalChunks > 0 && progressChunk > 1) {
                val fraction = ((progressChunk - 1).toFloat() / totalChunks.toFloat()).coerceIn(0f, 1f)
                val animatedProgress by animateFloatAsState(
                    targetValue = fraction,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 180f),
                    label = "breathing_chunk_progress",
                )
                LinearWavyProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxWidth(),
                    color = containerAccent,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            } else {
                LinearWavyProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = containerAccent,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(shimmerColor),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(shimmerColor),
                )
            }
        }
    }
}
