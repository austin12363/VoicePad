package com.voicepad.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.util.formatFileSize

/**
 * Compact hairline monospace badge for Whisper language codes (`AUTO`, `TL`, `EN`, ...).
 */
@Composable
fun LanguageBadge(
    languageCode: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Text(
            text = WhisperLanguages.badgeFor(languageCode),
            style = VoicePadTabularStyles.monoBadge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/**
 * Subtle tonal pill showing formatted file size with tabular digits (`~124 KB`, `375.5 MB`).
 */
@Composable
fun FileSizePill(
    bytes: Long,
    prefix: String = "",
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Text(
            text = "$prefix${formatFileSize(bytes)}",
            style = VoicePadTabularStyles.monoBadge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

/**
 * Calm inline status indicator dot and tabular label for recording transcription state.
 */
@Composable
fun TranscriptionStatusBadge(
    status: TranscriptionStatus,
    progressChunk: Int = 0,
    totalChunks: Int = 0,
    modifier: Modifier = Modifier,
) {
    val dotColor = when (status) {
        TranscriptionStatus.QUEUED -> MaterialTheme.colorScheme.tertiary
        TranscriptionStatus.TRANSCRIBING -> MaterialTheme.colorScheme.tertiary
        TranscriptionStatus.COMPLETED -> MaterialTheme.colorScheme.onSurfaceVariant
        TranscriptionStatus.FAILED -> MaterialTheme.colorScheme.error
    }

    val textColor = when (status) {
        TranscriptionStatus.FAILED -> MaterialTheme.colorScheme.error
        TranscriptionStatus.TRANSCRIBING,
        TranscriptionStatus.QUEUED,
        -> MaterialTheme.colorScheme.tertiary
        TranscriptionStatus.COMPLETED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val label = when (status) {
        TranscriptionStatus.QUEUED -> "Queued"
        TranscriptionStatus.TRANSCRIBING -> {
            if (totalChunks > 0) {
                "Transcribing ${progressChunk.coerceIn(1, totalChunks)}/$totalChunks"
            } else {
                "Transcribing"
            }
        }
        TranscriptionStatus.COMPLETED -> "Ready"
        TranscriptionStatus.FAILED -> "Failed"
    }

    val dotAlpha = if (status == TranscriptionStatus.TRANSCRIBING) {
        val transition = rememberInfiniteTransition(label = "status_dot_pulse")
        val pulse by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "status_dot_alpha",
        )
        pulse
    } else {
        1.0f
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .graphicsLayer { alpha = dotAlpha }
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = textColor,
            maxLines = 1,
        )
    }
}
