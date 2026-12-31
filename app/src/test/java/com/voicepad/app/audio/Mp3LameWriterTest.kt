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
        val cases = listOf(
            24 to 16_000, // MPEG-2 low bitrate
            32 to 48_000, // MPEG-1 preset
            64 to 48_000, // MPEG-1 default
            75 to 48_000, // Custom non-standard ABR bitrate
            128 to 48_000, // MPEG-1 high preset
        )

        cases.forEach { (bitrateKbps, sampleRateHz) ->
            val outFile = tempFolder.newFile("test_${bitrateKbps}.mp3")
            val pcm = generateSinePcm(sampleRateHz, durationMs = 1_500L, freqHz = 440.0)
            val writer = Mp3LameWriter(
                outputFile = outFile,
                sampleRateHz = sampleRateHz,
                bitrateKbps = bitrateKbps,
            )
            val chunkSize = sampleRateHz / 25
            var offset = 0
            while (offset < pcm.size) {
                val count = minOf(chunkSize, pcm.size - offset)
                val slice = pcm.copyOfRange(offset, offset + count)
                writer.writePcm(slice, count)
                offset += count
            }
            writer.finish()

            val bytes = outFile.readBytes()
            assertTrue("Expected non-empty MP3 for $bitrateKbps kbps", bytes.size > 512)
            // Verify valid MPEG audio frame sync word (first 11 bits set: 0xFF and top 3 bits 0xE0).
            assertEquals("Invalid frame sync byte0 for $bitrateKbps kbps", 0xFF, bytes[0].toInt() and 0xFF)
            assertEquals("Invalid frame sync byte1 for $bitrateKbps kbps", 0xE0, bytes[1].toInt() and 0xE0)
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
            bitrateKbps = 128,
            channelCount = 2,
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
