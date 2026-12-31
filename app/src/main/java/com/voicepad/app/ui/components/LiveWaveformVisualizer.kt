package com.voicepad.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.voicepad.app.ui.theme.LocalReducedMotion
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Smooth 60fps scrolling waveform visualizer modeled after a studio tape meter.
 * Interpolates incoming amplitude samples on every display frame using time-based
 * exponential smoothing, keeping layout/recomposition outside the draw loop.
 */
@Composable
fun LiveWaveformVisualizer(
    bars: List<Float>,
    isRecording: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 56,
) {
    val safeBarCount = barCount.coerceAtLeast(1)
    val latestBars by rememberUpdatedState(bars)
    val latestRecording by rememberUpdatedState(isRecording)
    val reducedMotion = LocalReducedMotion.current

    val displayedBars = remember(safeBarCount) { FloatArray(safeBarCount) { IDLE_BAR_LEVEL } }
    var frameTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(safeBarCount, bars, isRecording, reducedMotion) {
        if (reducedMotion) {
            val source = latestBars
            for (i in 0 until safeBarCount) {
                val srcIndex = source.size - safeBarCount + i
                displayedBars[i] = if (srcIndex in source.indices) {
                    source[srcIndex].coerceIn(MIN_BAR_LEVEL, 1f)
                } else {
                    IDLE_BAR_LEVEL
                }
            }
            frameTick = frameTick + 1L
            return@LaunchedEffect
        }

        var lastNanos = 0L
        while (true) {
            val stillMoving = withFrameNanos { nanos ->
                val dtSeconds = if (lastNanos == 0L) {
                    1f / 60f
                } else {
                    ((nanos - lastNanos) / 1_000_000_000f).coerceIn(1f / 240f, 0.05f)
                }
                lastNanos = nanos

                val source = latestBars
                val smoothFactor = 1f - exp(-SMOOTHING_RATE * dtSeconds)
                var maxDelta = 0f

                for (i in 0 until safeBarCount) {
                    val target = if (source.isEmpty()) {
                        IDLE_BAR_LEVEL
                    } else {
                        val srcIndex = source.size - safeBarCount + i
                        if (srcIndex in source.indices) {
                            source[srcIndex].coerceIn(MIN_BAR_LEVEL, 1f)
                        } else {
                            IDLE_BAR_LEVEL
                        }
                    }

                    val current = displayedBars[i]
                    val next = current + (target - current) * smoothFactor
                    val delta = abs(target - next)
                    displayedBars[i] = if (delta < SETTLE_EPSILON) target else next
                    if (delta > maxDelta) maxDelta = delta
                }

                frameTick = nanos
                latestRecording || maxDelta >= SETTLE_EPSILON
            }
            if (!stillMoving) break
        }
    }

    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
    val axisColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp),
    ) {
        @Suppress("UNUSED_EXPRESSION")
        frameTick

        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val centerY = height / 2f
        val axisStroke = 1.dp.toPx()
        val playheadOffset = if (isRecording) 10.dp.toPx() else 0f
        val drawableWidth = (width - playheadOffset).coerceAtLeast(1f)

        drawLine(
            color = axisColor,
            start = Offset(0f, centerY),
            end = Offset(width, centerY),
            strokeWidth = axisStroke,
        )

        val step = drawableWidth / safeBarCount
        val strokeWidth = (step * 0.54f).coerceIn(2.5.dp.toPx(), 4.5.dp.toPx())
        val minHalfHeight = 2.dp.toPx()
        val maxHalfHeight = (height / 2f) - 10.dp.toPx()

        for (i in 0 until safeBarCount) {
            val amplitude = displayedBars[i].coerceIn(0f, 1f)
            val x = step * i + step / 2f
            val halfHeight = (minHalfHeight + amplitude * (maxHalfHeight - minHalfHeight))
                .coerceAtLeast(minHalfHeight)

            val barColor = if (isRecording) {
                val progress = if (safeBarCount > 1) i.toFloat() / (safeBarCount - 1) else 1f
                val alpha = 0.38f + 0.62f * progress
                activeColor.copy(alpha = alpha)
            } else {
                inactiveColor
            }

            drawLine(
                color = barColor,
                start = Offset(x, centerY - halfHeight),
                end = Offset(x, centerY + halfHeight),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }

        if (isRecording) {
            val headX = drawableWidth + 3.dp.toPx()
            drawLine(
                color = activeColor.copy(alpha = 0.72f),
                start = Offset(headX, 8.dp.toPx()),
                end = Offset(headX, height - 8.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Compact static waveform thumbnail for recording detail headers.
 */
@Composable
fun MiniWaveformPreview(
    peaks: List<Float>,
    modifier: Modifier = Modifier,
) {
    val barColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.62f)
    val emptyColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val barCount = ((width / 5.dp.toPx()).roundToInt()).coerceIn(14, 56)
        val step = width / barCount
        val strokeWidth = (step * 0.50f).coerceIn(2.dp.toPx(), 3.2.dp.toPx())
        val centerY = height / 2f
        val minHalf = 2.dp.toPx()
        val maxHalf = (height / 2f - 2.dp.toPx()).coerceAtLeast(minHalf)

        for (i in 0 until barCount) {
            val sample = if (peaks.isEmpty()) {
                0f
            } else {
                val mappedIndex = ((i.toFloat() / barCount) * peaks.size)
                    .toInt()
                    .coerceIn(0, peaks.lastIndex)
                peaks[mappedIndex].coerceIn(0f, 1f)
            }

            val halfHeight = minHalf + sample * (maxHalf - minHalf)
            val x = step * i + step / 2f

            drawLine(
                color = if (peaks.isEmpty()) emptyColor else barColor,
                start = Offset(x, centerY - halfHeight),
                end = Offset(x, centerY + halfHeight),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

private const val IDLE_BAR_LEVEL = 0.04f
private const val MIN_BAR_LEVEL = 0.04f
private const val SMOOTHING_RATE = 18f
private const val SETTLE_EPSILON = 0.002f
