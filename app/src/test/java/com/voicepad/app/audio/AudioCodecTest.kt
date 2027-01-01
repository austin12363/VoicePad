package com.voicepad.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioCodecTest {

    @Test
    fun clampingAndPresetsRespectEachCodecRange() {
        assertEquals(6, AudioCodec.OPUS.clampBitrateKbps(1))
        assertEquals(24, AudioCodec.OPUS.clampBitrateKbps(24))
        assertEquals(510, AudioCodec.OPUS.clampBitrateKbps(999))
        assertEquals(listOf(16, 24, 48), AudioCodec.OPUS.presetBitratesKbps)

        assertEquals(12, AudioCodec.AAC.clampBitrateKbps(4))
        assertEquals(16, AudioCodec.AAC.clampBitrateKbps(16))
        assertEquals(256, AudioCodec.AAC.clampBitrateKbps(512))
        assertEquals(listOf(12, 16, 24), AudioCodec.AAC.presetBitratesKbps)
        assertEquals("xHE-AAC", AudioCodec.AAC.displayName)

        assertEquals(16, AudioCodec.MP3.clampBitrateKbps(8))
        assertEquals(168, AudioCodec.MP3.clampBitrateKbps(168))
        assertEquals(320, AudioCodec.MP3.clampBitrateKbps(400))
        assertEquals(listOf(128, 168, 256), AudioCodec.MP3.presetBitratesKbps)
    }

    @Test
    fun sliderSnappingAndQualityHelpersBehavePredictably() {
        assertEquals(6, AudioCodec.OPUS.snapSliderBitrateKbps(1))
        assertEquals(24, AudioCodec.OPUS.snapSliderBitrateKbps(23))
        assertEquals(192, AudioCodec.OPUS.snapSliderBitrateKbps(500))

        assertEquals(12, AudioCodec.AAC.snapSliderBitrateKbps(8))
        assertEquals(16, AudioCodec.AAC.snapSliderBitrateKbps(15))
        assertEquals(192, AudioCodec.AAC.snapSliderBitrateKbps(256))

        assertEquals(32, AudioCodec.MP3.snapSliderBitrateKbps(10))
        assertEquals(128, AudioCodec.MP3.snapSliderBitrateKbps(128))
        assertEquals(168, AudioCodec.MP3.snapSliderBitrateKbps(166))
        assertEquals(256, AudioCodec.MP3.snapSliderBitrateKbps(255))
        assertEquals(320, AudioCodec.MP3.snapSliderBitrateKbps(400))

        assertEquals("Compact", AudioCodec.OPUS.presetLabelOrNull(16))
        assertEquals("Balanced", AudioCodec.AAC.presetLabelOrNull(16))
        assertEquals("High", AudioCodec.MP3.presetLabelOrNull(168))
        assertNull(AudioCodec.OPUS.presetLabelOrNull(30))

        assertTrue(AudioCodec.OPUS.qualityDescription(10).isNotBlank())
        assertTrue(AudioCodec.OPUS.qualityDescription(24).isNotBlank())
        assertTrue(AudioCodec.AAC.qualityDescription(12).isNotBlank())
        assertTrue(AudioCodec.AAC.qualityDescription(64).isNotBlank())
        assertTrue(AudioCodec.MP3.qualityDescription(128).isNotBlank())
        assertTrue(AudioCodec.MP3.qualityDescription(256).isNotBlank())
    }

    @Test
    fun sampleRateSelectionMatchesCodecModeAndXheAac() {
        assertEquals(16_000, AudioCodec.OPUS.captureSampleRateHz(24))
        assertEquals(16_000, AudioCodec.OPUS.captureSampleRateHz(32))
        assertEquals(48_000, AudioCodec.OPUS.captureSampleRateHz(48))
        assertEquals(
            48_000,
            AudioCodec.OPUS.captureSampleRateHz(24, sampleRateMode = AudioSampleRateMode.FULL_48K),
        )
        assertEquals(
            16_000,
            AudioCodec.OPUS.captureSampleRateHz(96, sampleRateMode = AudioSampleRateMode.VOICE_16K),
        )

        assertEquals(48_000, AudioCodec.AAC.captureSampleRateHz(12, useXheAac = true))
        assertEquals(
            48_000,
            AudioCodec.AAC.captureSampleRateHz(
                16,
                sampleRateMode = AudioSampleRateMode.VOICE_16K,
                useXheAac = true,
            ),
        )
        assertEquals(
            48_000,
            AudioCodec.AAC.captureSampleRateHz(24, sampleRateMode = AudioSampleRateMode.VOICE_16K),
        )
        assertEquals(
            16_000,
            AudioCodec.AAC.captureSampleRateHz(64, sampleRateMode = AudioSampleRateMode.VOICE_16K),
        )

        assertEquals(16_000, AudioCodec.MP3.captureSampleRateHz(24))
        assertEquals(48_000, AudioCodec.MP3.captureSampleRateHz(128))
        assertEquals(
            16_000,
            AudioCodec.MP3.captureSampleRateHz(128, sampleRateMode = AudioSampleRateMode.VOICE_16K),
        )

        assertEquals(48_000, AudioCodec.OPUS.captureSampleRateHz(24, channelCount = 2))
        assertEquals(48_000, AudioCodec.AAC.captureSampleRateHz(16, channelCount = 2))
        assertEquals(48_000, AudioCodec.MP3.captureSampleRateHz(24, channelCount = 2))

        assertEquals(24, AudioCodec.OPUS.recommendedBitrateKbps(channelCount = 1))
        assertEquals(48, AudioCodec.OPUS.recommendedBitrateKbps(channelCount = 2))
        assertEquals(16, AudioCodec.AAC.recommendedBitrateKbps(channelCount = 1))
        assertEquals(32, AudioCodec.AAC.recommendedBitrateKbps(channelCount = 2))
        assertEquals(128, AudioCodec.MP3.recommendedBitrateKbps(channelCount = 1))
        assertEquals(168, AudioCodec.MP3.recommendedBitrateKbps(channelCount = 2))
    }

    @Test
    fun fromNameAndFromFilePathResolveCorrectly() {
        assertEquals(AudioCodec.OPUS, AudioCodec.fromName(null))
        assertEquals(AudioCodec.OPUS, AudioCodec.fromName("unknown"))
        assertEquals(AudioCodec.AAC, AudioCodec.fromName("aac"))
        assertEquals(AudioCodec.AAC, AudioCodec.fromName("xhe-aac"))
        assertEquals(AudioCodec.AAC, AudioCodec.fromName("XHE_AAC"))
        assertEquals(AudioCodec.AAC, AudioCodec.fromName("xheaac"))
        assertEquals(AudioCodec.MP3, AudioCodec.fromName("MP3"))

        assertEquals(AudioCodec.OPUS, AudioCodec.fromFilePath("/files/note.ogg"))
        assertEquals(AudioCodec.AAC, AudioCodec.fromFilePath("/files/note.m4a"))
        assertEquals(AudioCodec.AAC, AudioCodec.fromFilePath("/files/note.AAC"))
        assertEquals(AudioCodec.MP3, AudioCodec.fromFilePath("/files/note.mp3"))
        assertEquals(AudioCodec.OPUS, AudioCodec.fromFilePath("/files/note.bin"))
        assertFalse(AudioCodec.AAC.presets.any { it.kbps == 64 })
    }

    @Test
    fun sizeEstimatorsComputeExpectedByteRates() {
        // 24 kbps = 3,000 B/s = 10,800,000 B/hr
        assertEquals(10_800_000L, AudioCodec.OPUS.estimatedBytesPerHour(24))
        assertEquals(30_000L, AudioCodec.OPUS.estimatedBytesForDuration(24, 10_000L))
        assertTrue(AudioCodec.MP3.estimatedBytesPerHour(128) > AudioCodec.OPUS.estimatedBytesPerHour(24))
        assertTrue(AudioCodec.AAC.estimatedBytesPerHour(12) < AudioCodec.OPUS.estimatedBytesPerHour(16))
    }
}
