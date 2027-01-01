package com.voicepad.app.audio

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build

enum class AudioBitrateMode(
    val displayName: String,
    val description: String,
) {
    VBR(
        displayName = "Smart VBR",
        description = "Allocates more bits to speech and less to silence for smaller, cleaner files.",
    ),
    CBR(
        displayName = "Constant",
        description = "Fixed bitrate throughout the recording for predictable file sizes.",
    );

    companion object {
        fun fromName(raw: String?): AudioBitrateMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: VBR
    }
}

enum class AudioEncodingEffort(
    val displayName: String,
    val opusComplexity: Int,
    val lameQuality: Int,
    val description: String,
) {
    FAST(
        displayName = "Fast",
        opusComplexity = 3,
        lameQuality = 7,
        description = "Lowest CPU usage and battery draw.",
    ),
    BALANCED(
        displayName = "Balanced",
        opusComplexity = 6,
        lameQuality = 5,
        description = "Good mix of quality and efficiency.",
    ),
    MAX_QUALITY(
        displayName = "Best",
        opusComplexity = 10,
        lameQuality = 2,
        description = "Highest encoder effort for the clearest audio at low bitrates.",
    );

    companion object {
        fun fromName(raw: String?): AudioEncodingEffort =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MAX_QUALITY
    }
}

enum class AudioSampleRateMode(
    val displayName: String,
    val shortLabel: String,
    val sampleRateHz: Int?,
    val description: String,
) {
    AUTO(
        displayName = "Auto",
        shortLabel = "Auto",
        sampleRateHz = null,
        description = "Picks 16 kHz for compact voice or 48 kHz for higher bitrates and stereo.",
    ),
    VOICE_16K(
        displayName = "Voice (16 kHz)",
        shortLabel = "16 kHz",
        sampleRateHz = 16_000,
        description = "Tuned for human speech and matches Whisper's native sample rate.",
    ),
    FULL_48K(
        displayName = "Full (48 kHz)",
        shortLabel = "48 kHz",
        sampleRateHz = 48_000,
        description = "Captures full audio bandwidth for music, ambience, or stereo mics.",
    );

    companion object {
        fun fromName(raw: String?): AudioSampleRateMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

data class AudioEncodingOptions(
    val bitrateMode: AudioBitrateMode = AudioBitrateMode.VBR,
    val effort: AudioEncodingEffort = AudioEncodingEffort.MAX_QUALITY,
    val sampleRateMode: AudioSampleRateMode = AudioSampleRateMode.AUTO,
) {
    val isDefault: Boolean
        get() = bitrateMode == AudioBitrateMode.VBR &&
            effort == AudioEncodingEffort.MAX_QUALITY &&
            sampleRateMode == AudioSampleRateMode.AUTO

    fun summaryLabel(
        includeEffort: Boolean = true,
        forceFullBandwidth: Boolean = false,
    ): String {
        val parts = buildList {
            add(bitrateMode.displayName)
            if (includeEffort) add(effort.displayName)
            add(if (forceFullBandwidth) "48 kHz" else sampleRateMode.shortLabel)
        }
        return parts.joinToString(" · ")
    }
}

data class AudioEncoderCapabilities(
    val supportsXheAac: Boolean = false,
    val supportsHeAac: Boolean = false,
    val opusSupportsVbr: Boolean = false,
    val opusComplexityMin: Int = 0,
    val opusComplexityMax: Int = 10,
    val xheAacMinBitrateKbps: Int = 12,
    val xheAacMaxBitrateKbps: Int = 400,
) {
    val activeAacProfileLabel: String
        get() = when {
            supportsXheAac -> "xHE-AAC"
            supportsHeAac -> "HE-AAC"
            else -> "AAC-LC"
        }
}

object AudioEncoderCapabilitiesDetector {
    fun detect(): AudioEncoderCapabilities {
        val canUseXheAacApi = Build.VERSION.SDK_INT >= 37 &&
            Build.VERSION.SDK_INT_FULL >= Build.VERSION_CODES_FULL.CINNAMON_BUN_1

        return runCatching {
            val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            var supportsXheAac = false
            var supportsHeAac = false
            var opusSupportsVbr = false
            var opusComplexityMin = 0
            var opusComplexityMax = 10
            var xheAacMinBitrateKbps = 12
            var xheAacMaxBitrateKbps = 400

            for (info in codecList.codecInfos) {
                if (!info.isEncoder) continue
                for (type in info.supportedTypes) {
                    when {
                        type.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true) -> {
                            val caps = runCatching { info.getCapabilitiesForType(type) }.getOrNull() ?: continue
                            val profiles = caps.profileLevels
                            if (profiles.any { it.profile == MediaCodecInfo.CodecProfileLevel.AACObjectHE }) {
                                supportsHeAac = true
                            }
                            if (canUseXheAacApi &&
                                profiles.any { it.profile == MediaCodecInfo.CodecProfileLevel.AACObjectXHE }
                            ) {
                                supportsXheAac = true
                                val bitrateRange = caps.audioCapabilities?.bitrateRange
                                if (bitrateRange != null) {
                                    xheAacMinBitrateKbps = (bitrateRange.lower / 1000).coerceAtLeast(12)
                                    xheAacMaxBitrateKbps = (bitrateRange.upper / 1000).coerceAtLeast(xheAacMinBitrateKbps)
                                }
                            }
                        }

                        type.equals(MediaFormat.MIMETYPE_AUDIO_OPUS, ignoreCase = true) -> {
                            val caps = runCatching { info.getCapabilitiesForType(type) }.getOrNull() ?: continue
                            val encoderCaps = caps.encoderCapabilities
                            if (encoderCaps != null) {
                                if (encoderCaps.isBitrateModeSupported(MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR)) {
                                    opusSupportsVbr = true
                                }
                                val complexityRange = encoderCaps.complexityRange
                                if (complexityRange != null) {
                                    opusComplexityMin = complexityRange.lower
                                    opusComplexityMax = complexityRange.upper
                                }
                            }
                        }
                    }
                }
            }

            AudioEncoderCapabilities(
                supportsXheAac = supportsXheAac,
                supportsHeAac = supportsHeAac,
                opusSupportsVbr = opusSupportsVbr,
                opusComplexityMin = opusComplexityMin,
                opusComplexityMax = opusComplexityMax,
                xheAacMinBitrateKbps = xheAacMinBitrateKbps,
                xheAacMaxBitrateKbps = xheAacMaxBitrateKbps,
            )
        }.getOrDefault(AudioEncoderCapabilities())
    }
}
