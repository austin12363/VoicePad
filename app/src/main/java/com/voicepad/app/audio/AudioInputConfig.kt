package com.voicepad.app.audio

import android.media.MediaRecorder
import java.util.Locale

/**
 * Hardware audio input presets mapped safely to Android [MediaRecorder.AudioSource] values.
 */
enum class AudioInputPreset(
    val displayName: String,
    val shortLabel: String,
    val description: String,
    val androidAudioSource: Int,
) {
    STANDARD(
        displayName = "Standard Mic",
        shortLabel = "Standard",
        description = "Balanced voice capture with system tuning.",
        androidAudioSource = MediaRecorder.AudioSource.MIC,
    ),
    CAMCORDER(
        displayName = "Dual / Camcorder",
        shortLabel = "Camcorder",
        description = "Prefers paired stereo microphones when available.",
        androidAudioSource = MediaRecorder.AudioSource.CAMCORDER,
    ),
    UNPROCESSED(
        displayName = "Raw / Unprocessed",
        shortLabel = "Raw",
        description = "Minimal AGC/noise suppression when hardware supports it.",
        androidAudioSource = MediaRecorder.AudioSource.UNPROCESSED,
    );

    companion object {
        fun fromName(raw: String?): AudioInputPreset {
            val normalized = raw?.trim()?.uppercase(Locale.ROOT) ?: return STANDARD
            return entries.firstOrNull { it.name == normalized } ?: STANDARD
        }
    }
}

data class DetectedMicInfo(
    val id: Int,
    val label: String,
    val locationLabel: String,
    val directionalityLabel: String,
)

data class MicrophoneCapabilities(
    val builtInMicCount: Int = 1,
    val externalInputNames: List<String> = emptyList(),
    val supportsStereoCapture: Boolean = false,
    val supportsUnprocessedSource: Boolean = false,
    val micDetails: List<DetectedMicInfo> = emptyList(),
) {
    val canDefaultToStereo: Boolean
        get() = supportsStereoCapture && builtInMicCount >= 2

    fun summaryLabel(): String {
        val micPhrase = when (builtInMicCount) {
            0 -> "No built-in mic detected"
            1 -> "1 built-in mic"
            else -> "$builtInMicCount built-in mics"
        }
        val stereoPhrase = if (supportsStereoCapture) "Stereo ready" else "Mono only"
        val extPhrase = if (externalInputNames.isNotEmpty()) {
            " · +${externalInputNames.size} external"
        } else {
            ""
        }
        return "$micPhrase · $stereoPhrase$extPhrase"
    }
}
