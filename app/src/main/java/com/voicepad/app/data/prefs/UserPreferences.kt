package com.voicepad.app.data.prefs

import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.model.CleanupLlmModel
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.WhisperModelVariant

data class UserPreferences(
    val isSetupComplete: Boolean = false,
    val defaultLanguage: String = "",
    val defaultTask: String = "transcribe",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = true,
    val useAmoledDark: Boolean = false,
    val audioCodec: AudioCodec = AudioCodec.OPUS,
    val audioBitrateKbps: Int = AudioCodec.OPUS.defaultBitrateKbps,
    val liveTranscriptionEnabled: Boolean = true,
    val whisperModelVariantOverride: WhisperModelVariant? = null,
    val cleanupLlmEnabledOverride: Boolean? = null,
    val cleanupLlmModelOverride: CleanupLlmModel? = null,
) {
    fun resolvedWhisperVariant(capabilities: DeviceCapabilities): WhisperModelVariant =
        whisperModelVariantOverride ?: capabilities.recommendedAsrModel

    fun resolvedCleanupEnabled(capabilities: DeviceCapabilities): Boolean =
        if (!capabilities.isCleanupLlmSupported) {
            false
        } else {
            cleanupLlmEnabledOverride ?: capabilities.defaultCleanupLlmEnabled
        }

    fun resolvedCleanupModel(capabilities: DeviceCapabilities): CleanupLlmModel? {
        if (!capabilities.isCleanupLlmSupported) return null
        return cleanupLlmModelOverride?.takeIf { it in capabilities.allowedCleanupModels }
            ?: capabilities.defaultCleanupModel
    }
}
