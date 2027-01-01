package com.voicepad.app.audio

import java.util.Locale

data class BitratePreset(
    val kbps: Int,
    val label: String,
)

/**
 * Supported recording container/codec formats with safe bitrate bounds, presets,
 * slider stepping, sample rate selection, stereo-aware recommendations, and size estimation helpers.
 */
enum class AudioCodec(
    val displayName: String,
    val shortLabel: String,
    val fileExtension: String,
    val mimeType: String,
    val defaultBitrateKbps: Int,
    val minBitrateKbps: Int,
    val maxBitrateKbps: Int,
    val sliderMinBitrateKbps: Int,
    val sliderMaxBitrateKbps: Int,
    val sliderStepKbps: Int,
    val presets: List<BitratePreset>,
) {
    OPUS(
        displayName = "Opus",
        shortLabel = "OPUS",
        fileExtension = "ogg",
        mimeType = "audio/ogg",
        defaultBitrateKbps = 24,
        minBitrateKbps = 6,
        maxBitrateKbps = 510,
        sliderMinBitrateKbps = 6,
        sliderMaxBitrateKbps = 192,
        sliderStepKbps = 2,
        presets = listOf(
            BitratePreset(16, "Compact"),
            BitratePreset(24, "Balanced"),
            BitratePreset(48, "Studio"),
        ),
    ),
    AAC(
        displayName = "xHE-AAC",
        shortLabel = "xHE-AAC",
        fileExtension = "m4a",
        mimeType = "audio/mp4",
        defaultBitrateKbps = 16,
        minBitrateKbps = 12,
        maxBitrateKbps = 256,
        sliderMinBitrateKbps = 12,
        sliderMaxBitrateKbps = 192,
        sliderStepKbps = 2,
        presets = listOf(
            BitratePreset(12, "Ultra"),
            BitratePreset(16, "Balanced"),
            BitratePreset(24, "Rich"),
        ),
    ),
    MP3(
        displayName = "MP3",
        shortLabel = "MP3",
        fileExtension = "mp3",
        mimeType = "audio/mpeg",
        defaultBitrateKbps = 128,
        minBitrateKbps = 16,
        maxBitrateKbps = 320,
        sliderMinBitrateKbps = 32,
        sliderMaxBitrateKbps = 320,
        sliderStepKbps = 8,
        presets = listOf(
            BitratePreset(128, "Standard"),
            BitratePreset(168, "High"),
            BitratePreset(256, "Studio"),
        ),
    );

    val presetBitratesKbps: List<Int>
        get() = presets.map { it.kbps }

    fun clampBitrateKbps(kbps: Int): Int = kbps.coerceIn(minBitrateKbps, maxBitrateKbps)

    fun snapSliderBitrateKbps(rawKbps: Int): Int {
        val clamped = rawKbps.coerceIn(sliderMinBitrateKbps, sliderMaxBitrateKbps)
        val offset = clamped - sliderMinBitrateKbps
        val snappedOffset = ((offset + sliderStepKbps / 2) / sliderStepKbps) * sliderStepKbps
        return (sliderMinBitrateKbps + snappedOffset).coerceIn(sliderMinBitrateKbps, sliderMaxBitrateKbps)
    }

    fun presetLabelOrNull(kbps: Int): String? = presets.firstOrNull { it.kbps == kbps }?.label

    fun qualityDescription(bitrateKbps: Int): String = when (this) {
        OPUS -> when {
            bitrateKbps < 12 -> "Ultra-small · basic speech"
            bitrateKbps < 20 -> "Compact · clear notes"
            bitrateKbps < 36 -> "Balanced · crisp voice"
            bitrateKbps < 64 -> "High · meetings & podcasts"
            bitrateKbps < 128 -> "Rich · music & ambience"
            else -> "Transparent · archival"
        }
        AAC -> when {
            bitrateKbps < 16 -> "Ultra-small · voice memo"
            bitrateKbps < 24 -> "Balanced · crisp voice"
            bitrateKbps < 48 -> "Rich · natural speech"
            bitrateKbps < 96 -> "High · stereo & podcasts"
            bitrateKbps < 160 -> "Very high · music ready"
            else -> "Studio · archival"
        }
        MP3 -> when {
            bitrateKbps < 64 -> "Compact · basic voice"
            bitrateKbps < 112 -> "Light · casual speech"
            bitrateKbps < 160 -> "Standard · wide compatibility"
            bitrateKbps < 224 -> "High · crisp voice & detail"
            else -> "Studio · near-transparent"
        }
    }

    fun recommendedBitrateKbps(channelCount: Int = 1): Int = when (this) {
        OPUS -> if (channelCount >= 2) 48 else 24
        AAC -> if (channelCount >= 2) 32 else 16
        MP3 -> if (channelCount >= 2) 168 else 128
    }

    fun captureSampleRateHz(
        bitrateKbps: Int,
        channelCount: Int = 1,
        sampleRateMode: AudioSampleRateMode = AudioSampleRateMode.AUTO,
        useXheAac: Boolean = false,
    ): Int {
        if (this == AAC && (useXheAac || channelCount >= 2 || bitrateKbps <= 48)) {
            return 48_000
        }
        sampleRateMode.sampleRateHz?.let { return it }
        if (channelCount >= 2) return 48_000
        return when (this) {
            OPUS -> if (bitrateKbps <= 32) 16_000 else 48_000
            AAC -> 48_000
            MP3 -> if (bitrateKbps < 32) 16_000 else 48_000
        }
    }

    fun estimatedBytesPerHour(bitrateKbps: Int): Long =
        (bitrateKbps.coerceAtLeast(1).toLong() * 1_000L / 8L) * 3_600L

    fun estimatedBytesForDuration(bitrateKbps: Int, durationMs: Long): Long =
        (durationMs.coerceAtLeast(0L) * bitrateKbps.coerceAtLeast(1).toLong()) / 8L

    companion object {
        fun fromName(raw: String?): AudioCodec {
            val normalized = raw?.trim()?.uppercase(Locale.ROOT) ?: return OPUS
            return when (normalized) {
                "XHE_AAC", "XHE-AAC", "XHEAAC" -> AAC
                else -> entries.firstOrNull { it.name == normalized } ?: OPUS
            }
        }

        fun fromFilePath(path: String): AudioCodec {
            val lower = path.trim().lowercase(Locale.ROOT)
            return when {
                lower.endsWith(".m4a") || lower.endsWith(".aac") -> AAC
                lower.endsWith(".mp3") -> MP3
                else -> OPUS
            }
        }

        fun fileExtensionForPath(path: String): String {
            val fileName = path.trim().substringAfterLast('/').substringAfterLast('\\')
            val dotIndex = fileName.lastIndexOf('.')
            if (dotIndex <= 0 || dotIndex >= fileName.lastIndex) return "ogg"
            val ext = fileName.substring(dotIndex + 1).lowercase(Locale.ROOT)
            return if (ext.length in 1..6 && ext.all { it.isLetterOrDigit() }) ext else "ogg"
        }

        fun shortFormatLabelForPath(path: String): String {
            val ext = fileExtensionForPath(path)
            return when (ext) {
                "ogg", "oga", "opus" -> "OPUS"
                "m4a", "aac" -> "AAC"
                "mp3" -> "MP3"
                "wav" -> "WAV"
                "flac" -> "FLAC"
                "amr" -> "AMR"
                "3gp", "3ga" -> "3GP"
                "webm" -> "WEBM"
                "mp4" -> "MP4"
                "mka" -> "MKA"
                else -> ext.uppercase(Locale.ROOT)
            }
        }

        fun mimeTypeForPath(path: String): String {
            return when (fileExtensionForPath(path)) {
                "ogg", "oga" -> "audio/ogg"
                "opus" -> "audio/opus"
                "m4a", "mp4" -> "audio/mp4"
                "aac" -> "audio/aac"
                "mp3" -> "audio/mpeg"
                "wav" -> "audio/wav"
                "flac" -> "audio/flac"
                "amr" -> "audio/amr"
                "3gp", "3ga" -> "audio/3gpp"
                "webm" -> "audio/webm"
                "mka" -> "audio/x-matroska"
                else -> "audio/*"
            }
        }
    }
}
