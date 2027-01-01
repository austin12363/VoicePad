package com.voicepad.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioEncodingConfigTest {

    @Test
    fun fromNameHandlesCaseInsensitivityAndDefaults() {
        assertEquals(AudioBitrateMode.VBR, AudioBitrateMode.fromName(null))
        assertEquals(AudioBitrateMode.VBR, AudioBitrateMode.fromName("invalid"))
        assertEquals(AudioBitrateMode.CBR, AudioBitrateMode.fromName("cbr"))

        assertEquals(AudioEncodingEffort.MAX_QUALITY, AudioEncodingEffort.fromName(null))
        assertEquals(AudioEncodingEffort.MAX_QUALITY, AudioEncodingEffort.fromName("invalid"))
        assertEquals(AudioEncodingEffort.FAST, AudioEncodingEffort.fromName("fast"))
        assertEquals(AudioEncodingEffort.BALANCED, AudioEncodingEffort.fromName("Balanced"))

        assertEquals(AudioSampleRateMode.AUTO, AudioSampleRateMode.fromName(null))
        assertEquals(AudioSampleRateMode.AUTO, AudioSampleRateMode.fromName("invalid"))
        assertEquals(AudioSampleRateMode.VOICE_16K, AudioSampleRateMode.fromName("voice_16k"))
        assertEquals(AudioSampleRateMode.FULL_48K, AudioSampleRateMode.fromName("FULL_48K"))
    }

    @Test
    fun encodingOptionsDefaultAndSummaryLabels() {
        val defaultOptions = AudioEncodingOptions()
        assertTrue(defaultOptions.isDefault)
        assertEquals("Smart VBR · Best · Auto", defaultOptions.summaryLabel())
        assertEquals(
            "Smart VBR · 48 kHz",
            defaultOptions.summaryLabel(includeEffort = false, forceFullBandwidth = true),
        )

        val customOptions = AudioEncodingOptions(
            bitrateMode = AudioBitrateMode.CBR,
            effort = AudioEncodingEffort.FAST,
            sampleRateMode = AudioSampleRateMode.VOICE_16K,
        )
        assertFalse(customOptions.isDefault)
        assertEquals("Constant · Fast · 16 kHz", customOptions.summaryLabel())
    }

    @Test
    fun encoderCapabilitiesResolveActiveAacProfileLabel() {
        assertEquals(
            "xHE-AAC",
            AudioEncoderCapabilities(supportsXheAac = true, supportsHeAac = true).activeAacProfileLabel,
        )
        assertEquals(
            "HE-AAC",
            AudioEncoderCapabilities(supportsXheAac = false, supportsHeAac = true).activeAacProfileLabel,
        )
        assertEquals(
            "AAC-LC",
            AudioEncoderCapabilities(supportsXheAac = false, supportsHeAac = false).activeAacProfileLabel,
        )
    }
}
