package com.voicepad.app.speech

import com.voicepad.app.model.DeviceCapabilities
import java.util.Locale

enum class WhisperTuningPreset(
    val label: String,
    val subtitle: String,
    val maxChunkSeconds: Float,
    val targetChunkSeconds: Float,
    val pauseMs: Long,
    val tailPaddings: Int,
) {
    BALANCED(
        label = "Balanced",
        subtitle = "All-round accuracy and natural Taglish switching",
        maxChunkSeconds = 15f,
        targetChunkSeconds = 8f,
        pauseMs = 350L,
        tailPaddings = 1000,
    ),
    CONVERSATIONAL(
        label = "Taglish & Fast Turns",
        subtitle = "Shorter chunks for quick language or speaker shifts",
        maxChunkSeconds = 10f,
        targetChunkSeconds = 6f,
        pauseMs = 250L,
        tailPaddings = 800,
    ),
    DEEP_CONTEXT(
        label = "Deep Accuracy",
        subtitle = "Longer context window ideal for Whisper Large-v3-Turbo",
        maxChunkSeconds = 25f,
        targetChunkSeconds = 16f,
        pauseMs = 450L,
        tailPaddings = 1500,
    ),
    CUSTOM(
        label = "Custom",
        subtitle = "Your personalized Whisper tuning settings",
        maxChunkSeconds = 15f,
        targetChunkSeconds = 8f,
        pauseMs = 350L,
        tailPaddings = 1000,
    );

    companion object {
        fun fromName(raw: String?): WhisperTuningPreset {
            val normalized = raw?.trim()?.uppercase(Locale.ROOT) ?: return BALANCED
            return entries.firstOrNull { it.name == normalized } ?: BALANCED
        }
    }
}

data class WhisperTuningConfig(
    val preset: WhisperTuningPreset = WhisperTuningPreset.BALANCED,
    val maxChunkSeconds: Float = WhisperTuningPreset.BALANCED.maxChunkSeconds,
    val targetChunkSeconds: Float = WhisperTuningPreset.BALANCED.targetChunkSeconds,
    val pauseMs: Long = WhisperTuningPreset.BALANCED.pauseMs,
    val tailPaddings: Int = WhisperTuningPreset.BALANCED.tailPaddings,
    val threadCountOverride: Int? = null,
    val filterHallucinations: Boolean = true,
    val speakerIdentificationEnabled: Boolean = false,
    val speakerSensitivityThreshold: Float = DEFAULT_SPEAKER_THRESHOLD,
) {
    fun effectiveThreads(capabilities: DeviceCapabilities): Int =
        (threadCountOverride ?: capabilities.recommendedThreads).coerceIn(1, 8)

    companion object {
        const val SPEAKER_THRESHOLD_FEWER = 0.48f
        const val DEFAULT_SPEAKER_THRESHOLD = 0.58f
        const val SPEAKER_THRESHOLD_MORE = 0.68f
    }
}
