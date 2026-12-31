package com.voicepad.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveformNormalizerTest {

    @Test
    fun zeroAndNegativeClampToMinimum() {
        assertEquals(0.05f, WaveformNormalizer.normalizeAmplitude(0), 1e-6f)
        assertEquals(0.05f, WaveformNormalizer.normalizeAmplitude(-1), 1e-6f)
        assertEquals(0.05f, WaveformNormalizer.normalizeAmplitude(Int.MIN_VALUE), 1e-6f)
    }

    @Test
    fun maxAndAboveMaxClampToOne() {
        assertEquals(1.0f, WaveformNormalizer.normalizeAmplitude(32_767), 1e-6f)
        assertEquals(1.0f, WaveformNormalizer.normalizeAmplitude(50_000), 1e-6f)
    }

    @Test
    fun normalizeAmplitudeIsMonotonicAndBounded() {
        val levels = listOf(0, 10, 50, 100, 500, 1_000, 5_000, 15_000, 32_767)
        val normalized = levels.map { WaveformNormalizer.normalizeAmplitude(it) }

        normalized.forEach { value ->
            assertTrue("Value out of bounds: $value", value in 0.05f..1.0f)
        }
        for (i in 1 until normalized.size) {
            assertTrue(
                "Expected monotonic curve: ${normalized[i - 1]} <= ${normalized[i]}",
                normalized[i - 1] <= normalized[i],
            )
        }
        // Ambient hiss below -44 dBFS (e.g. ~150 RMS) stays flat at minimum floor.
        assertEquals(0.05f, WaveformNormalizer.normalizeAmplitude(150), 1e-6f)
        // Moderate speech rises smoothly without pegging at max.
        val moderate = WaveformNormalizer.normalizeAmplitude(3_277)
        val loud = WaveformNormalizer.normalizeAmplitude(12_000)
        assertTrue("Expected moderate speech in 0.25..0.60, got $moderate", moderate in 0.25f..0.60f)
        assertTrue("Expected loud speech > 0.65, got $loud", loud > 0.65f)
    }

    @Test
    fun downsamplePeaksHandlesEmptyAndNonPositiveTarget() {
        assertTrue(WaveformNormalizer.downsamplePeaks(emptyList(), 64).isEmpty())
        assertTrue(WaveformNormalizer.downsamplePeaks(listOf(0.5f), 0).isEmpty())
        assertTrue(WaveformNormalizer.downsamplePeaks(listOf(0.5f), -4).isEmpty())
    }

    @Test
    fun downsamplePeaksSmallerThanTargetPreservesAndSanitizes() {
        val input = listOf(-1f, 0f, 0.4f, Float.NaN, 2.5f)
        val result = WaveformNormalizer.downsamplePeaks(input, targetBars = 64)

        assertEquals(5, result.size)
        assertEquals(0.05f, result[0], 1e-6f)
        assertEquals(0.05f, result[1], 1e-6f)
        assertEquals(0.4f, result[2], 1e-6f)
        assertEquals(0.05f, result[3], 1e-6f)
        assertEquals(1.0f, result[4], 1e-6f)
    }

    @Test
    fun downsamplePeaksLargerThanTargetReturnsExactBarCountAndCapturesSpike() {
        val input = MutableList(512) { 0.1f }
        input[256] = 1.0f

        val result = WaveformNormalizer.downsamplePeaks(input, targetBars = 64)
        assertEquals(64, result.size)
        assertTrue(result.all { it in 0.05f..1.0f })

        val middleBucket = result[32]
        assertTrue("Expected spike bucket > 0.6f, got $middleBucket", middleBucket > 0.6f)
        assertTrue("Expected quiet bucket < 0.2f, got ${result[0]}", result[0] < 0.2f)
    }
}
