package com.voicepad.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioCodecTest {

    @Test
    fun clampingRespectsEachCodecRange() {
        assertEquals(6, AudioCodec.OPUS.clampBitrateKbps(1))
        assertEquals(24, AudioCodec.OPUS.clampBitrateKbps(24))
        assertEquals(510, AudioCodec.OPUS.clampBitrateKbps(999))

        assertEquals(16, AudioCodec.AAC.clampBitrateKbps(4))
        assertEquals(128, AudioCodec.AAC.clampBitrateKbps(128))
        assertEquals(256, AudioCodec.AAC.clampBitrateKbps(512))

        assertEquals(16, AudioCodec.MP3.clampBitrateKbps(8))
        assertEquals(75, AudioCodec.MP3.clampBitrateKbps(75))
        assertEquals(320, AudioCodec.MP3.clampBitrateKbps(400))
    }

    @Test
    fun sampleRateSelectionMatchesCodecAndBitrate() {
        assertEquals(16_000, AudioCodec.OPUS.captureSampleRateHz(24))
        assertEquals(16_000, AudioCodec.OPUS.captureSampleRateHz(48))
        assertEquals(48_000, AudioCodec.OPUS.captureSampleRateHz(64))

        assertEquals(16_000, AudioCodec.AAC.captureSampleRateHz(24))
        assertEquals(48_000, AudioCodec.AAC.captureSampleRateHz(64))

        assertEquals(16_000, AudioCodec.MP3.captureSampleRateHz(24))
        assertEquals(48_000, AudioCodec.MP3.captureSampleRateHz(128))

        assertEquals(48_000, AudioCodec.OPUS.captureSampleRateHz(24, channelCount = 2))
        assertEquals(48_000, AudioCodec.AAC.captureSampleRateHz(24, channelCount = 2))
        assertEquals(48_000, AudioCodec.MP3.captureSampleRateHz(24, channelCount = 2))

        assertEquals(48, AudioCodec.OPUS.recommendedBitrateKbps(channelCount = 2))
        assertEquals(128, AudioCodec.AAC.recommendedBitrateKbps(channelCount = 2))
        assertEquals(128, AudioCodec.MP3.recommendedBitrateKbps(channelCount = 2))
    }

    @Test
    fun fromNameAndFromFilePathResolveCorrectly() {
        assertEquals(AudioCodec.OPUS, AudioCodec.fromName(null))
        assertEquals(AudioCodec.OPUS, AudioCodec.fromName("unknown"))
        assertEquals(AudioCodec.AAC, AudioCodec.fromName("aac"))
        assertEquals(AudioCodec.MP3, AudioCodec.fromName("MP3"))

        assertEquals(AudioCodec.OPUS, AudioCodec.fromFilePath("/files/note.ogg"))
        assertEquals(AudioCodec.AAC, AudioCodec.fromFilePath("/files/note.m4a"))
        assertEquals(AudioCodec.AAC, AudioCodec.fromFilePath("/files/note.AAC"))
        assertEquals(AudioCodec.MP3, AudioCodec.fromFilePath("/files/note.mp3"))
        assertEquals(AudioCodec.OPUS, AudioCodec.fromFilePath("/files/note.bin"))
    }

    @Test
    fun sizeEstimatorsComputeExpectedByteRates() {
        // 24 kbps = 3,000 B/s = 10,800,000 B/hr
        assertEquals(10_800_000L, AudioCodec.OPUS.estimatedBytesPerHour(24))
        assertEquals(30_000L, AudioCodec.OPUS.estimatedBytesForDuration(24, 10_000L))
        assertTrue(AudioCodec.MP3.estimatedBytesPerHour(128) > AudioCodec.OPUS.estimatedBytesPerHour(24))
    }
}
