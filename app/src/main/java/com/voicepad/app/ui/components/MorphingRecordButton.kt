package com.voicepad.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.voicepad.app.ui.theme.LocalIsDarkTheme
import com.voicepad.app.ui.theme.LocalReducedMotion

/**
 * Bold Material 3 Expressive morphing shutter button (no outer wireframe halo).
 * Smoothly morphs between a full pill/circle and a rounded squircle while recording,
 * honoring system reduced-motion settings and delivering tactile haptic feedback.
 */
@Composable
fun MorphingRecordButton(
    isRecording: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 68.dp,
    widthWhenActive: Dp = 92.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val haptics = rememberVoicePadHaptics()

    val buttonWidth by animateDpAsState(
        targetValue = if (isRecording) widthWhenActive else size,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "record_button_width",
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isRecording) 22.dp else size / 2,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "record_button_corner",
    )
    val pressScale = if (isPressed && enabled && !reducedMotion) 0.94f else 1.0f

    val containerColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.surfaceContainerHighest
            isRecording -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.error
        },
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 180),
        label = "record_button_fill",
    )
    val glyphColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            isRecording -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onError
        },
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 180),
        label = "record_button_glyph_color",
    )

    val shape = RoundedCornerShape(cornerRadius)
    val accessibilityLabel = if (isRecording) "Pause recording" else "Start recording"

    Box(
        modifier = modifier
            .width(buttonWidth)
            .height(size)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(containerColor)
            .border(
                width = 0.75.dp,
                brush = liquidGlassRimBrush(isDark = LocalIsDarkTheme.current, tinted = true),
                shape = shape,
            )
            .semantics { contentDescription = accessibilityLabel }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = glyphColor),
                onClick = {
                    haptics.primaryAction()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = isRecording,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(snap()).togetherWith(fadeOut(snap()))
                } else {
                    (fadeIn(tween(140)) + scaleIn(initialScale = 0.78f, animationSpec = spring(dampingRatio = 0.72f)))
                        .togetherWith(fadeOut(tween(100)) + scaleOut(targetScale = 0.78f))
                }
            },
            label = "record_button_glyph",
        ) { recording ->
            if (recording) {
                val barHeight = (size * 0.34f).coerceIn(16.dp, 26.dp)
                val barWidth = (barHeight * 0.28f).coerceIn(4.5.dp, 6.5.dp)
                val barGap = (barWidth * 0.95f).coerceIn(4.dp, 6.dp)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(barGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(barWidth)
                            .height(barHeight)
                            .clip(CircleShape)
                            .background(glyphColor),
                    )
                    Box(
                        modifier = Modifier
                            .width(barWidth)
                            .height(barHeight)
                            .clip(CircleShape)
                            .background(glyphColor),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size((size * 0.34f).coerceIn(14.dp, 24.dp))
                        .clip(CircleShape)
                        .background(glyphColor),
                )
            }
        }
    }
}
