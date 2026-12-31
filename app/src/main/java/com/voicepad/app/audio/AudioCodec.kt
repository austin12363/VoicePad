package com.voicepad.app.audio

import java.util.Locale

/**
 * Supported recording container/codec formats with safe bitrate bounds, presets,
 * sample rate selection, stereo-aware recommendations, and size estimation helpers.
 */
enum class AudioCodec(
    val displayName: String,
    val shortLabel: String,
    val fileExtension: String,
    val mimeType: String,
    val defaultBitrateKbps: Int,
    val minBitrateKbps: Int,
    val maxBitrateKbps: Int,
    val presetBitratesKbps: List<Int>,
) {
    OPUS(
        displayName = "Opus",
        shortLabel = "OPUS",
        fileExtension = "ogg",
        mimeType = "audio/ogg",
        defaultBitrateKbps = 24,
        minBitrateKbps = 6,
        maxBitrateKbps = 510,
        presetBitratesKbps = listOf(16, 24, 32, 48, 64, 96),
    ),
    AAC(
        displayName = "AAC",
        shortLabel = "AAC",
        fileExtension = "m4a",
        mimeType = "audio/mp4",
        defaultBitrateKbps = 64,
        minBitrateKbps = 16,
        maxBitrateKbps = 256,
        presetBitratesKbps = listOf(32, 64, 96, 128, 192),
    ),
    MP3(
        displayName = "MP3",
        shortLabel = "MP3",
        fileExtension = "mp3",
        mimeType = "audio/mpeg",
        defaultBitrateKbps = 64,
        minBitrateKbps = 16,
        maxBitrateKbps = 320,
        presetBitratesKbps = listOf(32, 64, 96, 128, 192, 256),
    );

    fun clampBitrateKbps(kbps: Int): Int = kbps.coerceIn(minBitrateKbps, maxBitrateKbps)

    fun recommendedBitrateKbps(channelCount: Int = 1): Int = when (this) {
        OPUS -> if (channelCount >= 2) 48 else defaultBitrateKbps
        AAC -> if (channelCount >= 2) 128 else defaultBitrateKbps
        MP3 -> if (channelCount >= 2) 128 else defaultBitrateKbps
    }

    fun captureSampleRateHz(bitrateKbps: Int, channelCount: Int = 1): Int {
        if (channelCount >= 2) return 48_000
        return when (this) {
            OPUS -> if (bitrateKbps <= 48) 16_000 else 48_000
            AAC -> if (bitrateKbps < 32) 16_000 else 48_000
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
            return entries.firstOrNull { it.name == normalized } ?: OPUS
        }

        fun fromFilePath(path: String): AudioCodec {
            val lower = path.trim().lowercase(Locale.ROOT)
            return when {
                lower.endsWith(".m4a") || lower.endsWith(".aac") -> AAC
                lower.endsWith(".mp3") -> MP3
                else -> OPUS
            }
        }
    }
}
