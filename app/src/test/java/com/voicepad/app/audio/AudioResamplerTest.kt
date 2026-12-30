package com.voicepad.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class AudioResamplerTest {

    @Test
    fun emptyInputReturnsEmpty() {
        val input = FloatArray(0)
        val result = AudioResampler.resampleTo16kHz(input, 48_000)
        assertEquals(0, result.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroSampleRateThrows() {
        AudioResampler.resampleTo16kHz(FloatArray(16), 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeSampleRateThrows() {
        AudioResampler.resampleTo16kHz(FloatArray(16), -16_000)
    }

    @Test
    fun sixteenKilohertzReturnsDefensiveCopy() {
        val input = floatArrayOf(0f, 0.25f, -0.5f, 0.75f)
        val result = AudioResampler.resampleTo16kHz(input, 16_000)
        assertNotSame(input, result)
        assertTrue(input.contentEquals(result))
        result[0] = 1f
        assertEquals(0f, input[0], 0f)
    }

    @Test
    fun decimation48kProducesExactOneThirdLength() {
        val exact = FloatArray(48_000)
        assertEquals(16_000, AudioResampler.resampleTo16kHz(exact, 48_000).size)

        val remainder = FloatArray(48_002)
        assertEquals(16_000, AudioResampler.resampleTo16kHz(remainder, 48_000).size)

        val tiny = FloatArray(2)
        assertEquals(0, AudioResampler.resampleTo16kHz(tiny, 48_000).size)
    }

    @Test
    fun decimation48kPreserves1kHzSineFrequency() {
        val sine48k = generateSine(freqHz = 1_000.0, sampleRate = 48_000, durationSeconds = 1.0, amplitude = 0.8)
        val resampled = AudioResampler.resampleTo16kHz(sine48k, 48_000)

        assertEquals(16_000, resampled.size)
        val crossings = countZeroCrossings(resampled)
        // 1 kHz sine crosses zero 2000 times per second; allow small edge tolerance.
        assertTrue("Expected ~2000 zero crossings, got $crossings", crossings in 1990..2010)

        val rms = computeRms(resampled)
        val expectedRms = 0.8 / sqrt(2.0)
        assertEquals(expectedRms, rms, 0.05)
    }

    @Test
    fun decimation48kAttenuatesHighFrequencyAliasSignal() {
        val alias12k = generateSine(freqHz = 12_000.0, sampleRate = 48_000, durationSeconds = 0.5, amplitude = 0.8)
        val resampled = AudioResampler.resampleTo16kHz(alias12k, 48_000)

        val inputRms = computeRms(alias12k)
        val outputRms = computeRms(resampled)
        assertTrue(
            "Expected strong attenuation of 12 kHz tone; inputRms=$inputRms outputRms=$outputRms",
            outputRms < inputRms * 0.02,
        )
    }

    @Test
    fun outputIsFiniteAndClampedForExtremeInputs() {
        val input = FloatArray(480) { i ->
            when {
                i % 50 == 0 -> Float.NaN
                i % 50 == 1 -> Float.POSITIVE_INFINITY
                i % 50 == 2 -> Float.NEGATIVE_INFINITY
                i % 2 == 0 -> 2.5f
                else -> -2.5f
            }
        }
        val resampled = AudioResampler.resampleTo16kHz(input, 48_000)
        assertTrue(resampled.all { it.isFinite() && it in -1f..1f })
    }

    @Test
    fun arbitrarySampleRatesResampleCorrectly() {
        // 44.1 kHz -> 16 kHz
        val sine44k = generateSine(freqHz = 1_000.0, sampleRate = 44_100, durationSeconds = 0.5, amplitude = 0.7)
        val from44k = AudioResampler.resampleTo16kHz(sine44k, 44_100)
        assertEquals((sine44k.size.toLong() * 16_000L / 44_100L).toInt(), from44k.size)
        val crossings44k = countZeroCrossings(from44k)
        assertTrue("44.1k->16k crossings expected ~1000, got $crossings44k", crossings44k in 990..1010)
        assertTrue(from44k.all { it.isFinite() && it in -1f..1f })

        // 24 kHz -> 16 kHz
        val sine24k = generateSine(freqHz = 1_000.0, sampleRate = 24_000, durationSeconds = 0.5, amplitude = 0.7)
        val from24k = AudioResampler.resampleTo16kHz(sine24k, 24_000)
        assertEquals((sine24k.size.toLong() * 16_000L / 24_000L).toInt(), from24k.size)
        val crossings24k = countZeroCrossings(from24k)
        assertTrue("24k->16k crossings expected ~1000, got $crossings24k", crossings24k in 990..1010)

        // 8 kHz -> 16 kHz (upsample)
        val sine8k = generateSine(freqHz = 1_000.0, sampleRate = 8_000, durationSeconds = 0.5, amplitude = 0.7)
        val from8k = AudioResampler.resampleTo16kHz(sine8k, 8_000)
        assertEquals(8_000, from8k.size)
        val crossings8k = countZeroCrossings(from8k)
        assertTrue("8k->16k crossings expected ~1000, got $crossings8k", crossings8k in 990..1010)
    }

    private fun generateSine(
        freqHz: Double,
        sampleRate: Int,
        durationSeconds: Double,
        amplitude: Double,
    ): FloatArray {
        val count = (sampleRate * durationSeconds).toInt()
        return FloatArray(count) { i ->
            (amplitude * sin(2.0 * PI * freqHz * i / sampleRate)).toFloat()
        }
    }

    private fun countZeroCrossings(samples: FloatArray): Int {
        var crossings = 0
        for (i in 1 until samples.size) {
            val prev = samples[i - 1]
            val curr = samples[i]
            if ((prev < 0f && curr >= 0f) || (prev >= 0f && curr < 0f)) {
                crossings++
            }
        }
        return crossings
    }

    private fun computeRms(samples: FloatArray): Double {
        if (samples.isEmpty()) return 0.0
        var sumSq = 0.0
        for (s in samples) {
            sumSq += s.toDouble() * s.toDouble()
        }
        return sqrt(sumSq / samples.size)
    }
}
