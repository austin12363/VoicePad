package com.voicepad.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tactile hardware-inspired record/pause transport control.
 * Morphs smoothly between a circular shutter button and a rounded square while recording,
 * paired with a subtle breathing outer tonal ring.
 */
@Composable
fun MorphingRecordButton(
    isRecording: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 84.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val innerSize = (size - 16.dp).coerceAtLeast(40.dp)
    val recordingCorner = (innerSize * 0.32f).coerceIn(14.dp, 22.dp)
    val cornerRadius by animateDpAsState(
        targetValue = if (isRecording) recordingCorner else innerSize / 2,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "record_button_corner",
    )

    val outerScale = if (isRecording && enabled) {
        val transition = rememberInfiniteTransition(label = "record_ring_breath")
        val breath by transition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "record_ring_scale",
        )
        breath
    } else {
        1.0f
    }

    val pressScale = if (isPressed && enabled) 0.94f else 1.0f

    val ringBorderColor by animateColorAsState(
        targetValue = if (isRecording && enabled) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(durationMillis = 220),
        label = "record_ring_border",
    )

    val innerContainerColor by animateColorAsState(
        targetValue = if (enabled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = tween(durationMillis = 180),
        label = "record_inner_fill",
    )

    val innerGlyphColor by animateColorAsState(
        targetValue = if (enabled) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        },
        animationSpec = tween(durationMillis = 180),
        label = "record_inner_glyph",
    )

    val innerShape = RoundedCornerShape(cornerRadius)
    val accessibilityLabel = if (isRecording) "Pause recording" else "Start recording"

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        // Outer tonal bezel ring with subtle breathing motion during active capture.
        Surface(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = outerScale
                    scaleY = outerScale
                },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, ringBorderColor),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            content = {},
        )

        // Inner morphing tactile shutter.
        Box(
            modifier = Modifier
                .size(innerSize)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(innerShape)
                .background(innerContainerColor)
                .semantics {
                    contentDescription = accessibilityLabel
                }
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    interactionSource = interactionSource,
                    indication = ripple(color = innerGlyphColor),
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = isRecording,
                transitionSpec = {
                    (fadeIn(tween(150)) + scaleIn(initialScale = 0.78f, animationSpec = spring(dampingRatio = 0.7f)))
                        .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.78f))
                },
                label = "record_button_glyph",
            ) { recording ->
                if (recording) {
                    val barHeight = (innerSize * 0.31f).coerceIn(14.dp, 24.dp)
                    val barWidth = (barHeight * 0.28f).coerceIn(4.dp, 6.5.dp)
                    val barGap = (barWidth * 0.9f).coerceIn(4.dp, 6.dp)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(barGap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(barWidth)
                                .height(barHeight)
                                .clip(CircleShape)
                                .background(innerGlyphColor),
                        )
                        Box(
                            modifier = Modifier
                                .width(barWidth)
                                .height(barHeight)
                                .clip(CircleShape)
                                .background(innerGlyphColor),
                        )
                    }
                } else {
                    val dotSize = (innerSize * 0.28f).coerceIn(12.dp, 20.dp)
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .clip(CircleShape)
                            .background(innerGlyphColor),
                    )
                }
            }
        }
    }
}
