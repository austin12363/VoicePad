package com.voicepad.app.audio

import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Mp3LameWriterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun encodesStandardAndCustomBitratesToValidMp3Frames() {
        data class Case(
            val label: String,
            val bitrateKbps: Int,
            val sampleRateHz: Int,
            val options: AudioEncodingOptions = AudioEncodingOptions(),
        )

        val cases = listOf(
            Case("low_vbr", 24, 16_000, AudioEncodingOptions(AudioBitrateMode.VBR, AudioEncodingEffort.MAX_QUALITY)),
            Case("standard_cbr_128", 128, 48_000, AudioEncodingOptions(AudioBitrateMode.CBR, AudioEncodingEffort.BALANCED)),
            Case("nonstandard_cbr_fallback_168", 168, 48_000, AudioEncodingOptions(AudioBitrateMode.CBR, AudioEncodingEffort.MAX_QUALITY)),
            Case("nonstandard_vbr_168_fast", 168, 48_000, AudioEncodingOptions(AudioBitrateMode.VBR, AudioEncodingEffort.FAST)),
            Case("studio_vbr_256", 256, 48_000, AudioEncodingOptions(AudioBitrateMode.VBR, AudioEncodingEffort.MAX_QUALITY)),
            Case("studio_cbr_256_fast", 256, 48_000, AudioEncodingOptions(AudioBitrateMode.CBR, AudioEncodingEffort.FAST)),
        )

        cases.forEach { case ->
            val outFile = tempFolder.newFile("test_${case.label}.mp3")
            val pcm = generateSinePcm(case.sampleRateHz, durationMs = 1_500L, freqHz = 440.0)
            val writer = Mp3LameWriter(
                outputFile = outFile,
                sampleRateHz = case.sampleRateHz,
                bitrateKbps = case.bitrateKbps,
                encodingOptions = case.options,
            )
            val chunkSize = case.sampleRateHz / 25
            var offset = 0
            while (offset < pcm.size) {
                val count = minOf(chunkSize, pcm.size - offset)
                val slice = pcm.copyOfRange(offset, offset + count)
                writer.writePcm(slice, count)
                offset += count
            }
            writer.finish()

            val bytes = outFile.readBytes()
            assertTrue("Expected non-empty MP3 for ${case.label}", bytes.size > 512)
            // Verify valid MPEG audio frame sync word (first 11 bits set: 0xFF and top 3 bits 0xE0).
            assertEquals("Invalid frame sync byte0 for ${case.label}", 0xFF, bytes[0].toInt() and 0xFF)
            assertEquals("Invalid frame sync byte1 for ${case.label}", 0xE0, bytes[1].toInt() and 0xE0)
        }
    }

    @Test
    fun encodesStereoInterleavedPcmToValidMp3Frames() {
        val sampleRateHz = 48_000
        val outFile = tempFolder.newFile("test_stereo.mp3")
        val frames = sampleRateHz // 1 second
        val interleaved = ShortArray(frames * 2) { idx ->
            val frame = idx / 2
            val freq = if (idx % 2 == 0) 440.0 else 660.0
            val sample = 0.45 * sin(2.0 * PI * freq * frame / sampleRateHz)
            (sample * Short.MAX_VALUE).toInt().toShort()
        }
        val writer = Mp3LameWriter(
            outputFile = outFile,
            sampleRateHz = sampleRateHz,
            bitrateKbps = 168,
            channelCount = 2,
            encodingOptions = AudioEncodingOptions(
                bitrateMode = AudioBitrateMode.VBR,
                effort = AudioEncodingEffort.MAX_QUALITY,
            ),
        )
        val chunkShorts = 2_048
        var offset = 0
        while (offset < interleaved.size) {
            val count = minOf(chunkShorts, interleaved.size - offset)
            val slice = interleaved.copyOfRange(offset, offset + count)
            writer.writePcm(slice, count)
            offset += count
        }
        writer.finish()

        val bytes = outFile.readBytes()
        assertTrue("Expected non-empty stereo MP3", bytes.size > 1_024)
        assertEquals(0xFF, bytes[0].toInt() and 0xFF)
        assertEquals(0xE0, bytes[1].toInt() and 0xE0)
    }

    private fun generateSinePcm(sampleRateHz: Int, durationMs: Long, freqHz: Double): ShortArray {
        val count = ((sampleRateHz.toLong() * durationMs) / 1_000L).toInt()
        return ShortArray(count) { i ->
            val sample = 0.5 * sin(2.0 * PI * freqHz * i / sampleRateHz)
            (sample * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
