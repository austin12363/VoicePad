package com.voicepad.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.voicepad.app.ui.theme.LocalReducedMotion

/**
 * Horizontal pill step indicator with expressive spring width expansion for the active step.
 */
@Composable
fun ExpressiveStepIndicator(
    currentStep: Int,
    totalSteps: Int,
    modifier: Modifier = Modifier,
) {
    if (totalSteps <= 0) return
    val clampedStep = currentStep.coerceIn(0, totalSteps - 1)
    val reducedMotion = LocalReducedMotion.current

    Row(
        modifier = modifier.semantics {
            contentDescription = "Step ${clampedStep + 1} of $totalSteps"
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until totalSteps) {
            val isActive = index == clampedStep
            val isCompleted = index < clampedStep

            val weight by animateFloatAsState(
                targetValue = if (isActive) 2.2f else 1f,
                animationSpec = if (reducedMotion) {
                    snap()
                } else {
                    spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow,
                    )
                },
                label = "step_weight_$index",
            )

            val color by animateColorAsState(
                targetValue = when {
                    isActive -> MaterialTheme.colorScheme.primary
                    isCompleted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                },
                animationSpec = if (reducedMotion) snap() else tween(durationMillis = 200),
                label = "step_color_$index",
            )

            Box(
                modifier = Modifier
                    .weight(weight)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
