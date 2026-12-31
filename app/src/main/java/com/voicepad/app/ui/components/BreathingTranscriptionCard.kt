package com.voicepad.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Organic Material 3 Expressive breathing card shown below already-revealed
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
    val infinite = rememberInfiniteTransition(label = "breathing_transcription")
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath_pulse",
    )
    val rotationDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "scallop_spin",
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val containerAccent = if (isQueued) {
        MaterialTheme.colorScheme.tertiary
    } else {
        primaryColor
    }
    val haloColor = containerAccent.copy(alpha = 0.12f + 0.10f * breath)
    val coreColor = containerAccent.copy(alpha = 0.78f + 0.22f * breath)
    val shimmerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.08f + 0.08f * breath)
    val scallopPath = remember { Path() }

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
        isQueued -> "Audio stays on this device and will stream chunk by chunk as soon as decoding starts."
        hasRevealedChunks -> "Completed sections appear above as Whisper finishes each part."
        else -> "Processing locally with Whisper. Each part will appear here as soon as it's decoded."
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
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
                // Breathing scalloped Material 3 Expressive emblem
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(44.dp)
                            .graphicsLayer {
                                val outerScale = 0.88f + 0.20f * breath
                                scaleX = outerScale
                                scaleY = outerScale
                            },
                    ) {
                        drawCircle(color = haloColor)
                    }
                    Canvas(
                        modifier = Modifier
                            .size(30.dp)
                            .graphicsLayer {
                                val coreScale = 0.88f + 0.14f * breath
                                scaleX = coreScale
                                scaleY = coreScale
                            },
                    ) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val baseR = (size.minDimension / 2f) * 0.78f
                        val amp = baseR * (0.14f + 0.05f * breath)
                        val lobes = 6
                        val steps = 72
                        scallopPath.reset()
                        for (s in 0..steps) {
                            val theta = (s.toDouble() / steps) * 2.0 * PI
                            val r = baseR + amp * sin(lobes * theta).toFloat()
                            val x = cx + r * cos(theta).toFloat()
                            val y = cy + r * sin(theta).toFloat()
                            if (s == 0) scallopPath.moveTo(x, y) else scallopPath.lineTo(x, y)
                        }
                        scallopPath.close()
                        rotate(degrees = rotationDeg) {
                            drawPath(path = scallopPath, color = coreColor)
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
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
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                )
            } else {
                LinearWavyProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = containerAccent,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                )
            }

            // Soft breathing placeholder lines for the upcoming transcript chunk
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
