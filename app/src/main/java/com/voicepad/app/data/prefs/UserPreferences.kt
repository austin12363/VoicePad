package com.voicepad.app.data.prefs

import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.audio.AudioEncodingOptions
import com.voicepad.app.audio.AudioInputPreset
import com.voicepad.app.audio.MicrophoneCapabilities
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.WhisperModelVariant
import com.voicepad.app.speech.WhisperTuningConfig

data class UserPreferences(
    val isSetupComplete: Boolean = false,
    val defaultLanguage: String = "",
    val defaultTask: String = "transcribe",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = true,
    val useAmoledDark: Boolean = false,
    val reduceTransparency: Boolean = false,
    val audioCodec: AudioCodec = AudioCodec.OPUS,
    val audioBitrateKbps: Int = AudioCodec.OPUS.defaultBitrateKbps,
    val audioEncodingOptions: AudioEncodingOptions = AudioEncodingOptions(),
    val whisperModelVariantOverride: WhisperModelVariant? = null,
    val stereoRecordingOverride: Boolean? = null,
    val audioInputPreset: AudioInputPreset = AudioInputPreset.STANDARD,
    val autoTitleFromTranscript: Boolean = true,
    val useAiTitleGenerator: Boolean = false,
    val whisperTuning: WhisperTuningConfig = WhisperTuningConfig(),
) {
    fun resolvedWhisperVariant(capabilities: DeviceCapabilities): WhisperModelVariant =
        whisperModelVariantOverride ?: capabilities.recommendedAsrModel

    fun resolvedStereoEnabled(micCapabilities: MicrophoneCapabilities): Boolean {
        if (!micCapabilities.supportsStereoCapture) return false
        return stereoRecordingOverride ?: micCapabilities.canDefaultToStereo
    }

    fun resolvedChannelCount(micCapabilities: MicrophoneCapabilities): Int =
        if (resolvedStereoEnabled(micCapabilities)) 2 else 1
}
