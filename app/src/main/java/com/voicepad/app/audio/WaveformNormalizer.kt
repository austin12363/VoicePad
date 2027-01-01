package com.voicepad.app.audio

import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Maps raw Android microphone RMS amplitudes and recorded peak sequences onto a
 * perceptually balanced `[0.05f, 1.0f]` range so quiet room tone rests low while
 * normal speech breathes dynamically across the meter.
 */
object WaveformNormalizer {

    const val MIN_BAR_HEIGHT: Float = 0.05f
    const val MAX_BAR_HEIGHT: Float = 1.0f

    private const val MAX_RAW_AMPLITUDE: Double = 32_767.0
    private const val NOISE_FLOOR_DB: Double = -44.0
    private const val CEILING_DB: Double = -2.0
    private const val PERCEPTUAL_GAMMA: Double = 1.65

    /**
     * Scales 16-bit PCM RMS amplitude (`0..32767`) onto a realistic speech dB curve
     * with gentle perceptual gamma within `0.05f..1.0f`. Ambient hiss below -44 dBFS
     * clamps cleanly to `0.05f`.
     */
    fun normalizeAmplitude(rawAmplitude: Int): Float {
        if (rawAmplitude <= 0) return MIN_BAR_HEIGHT
        val clamped = rawAmplitude.toDouble().coerceAtMost(MAX_RAW_AMPLITUDE)
        val db = 20.0 * log10(clamped / MAX_RAW_AMPLITUDE)
        val linearDb = ((db - NOISE_FLOOR_DB) / (CEILING_DB - NOISE_FLOOR_DB)).coerceIn(0.0, 1.0)
        val shaped = linearDb.pow(PERCEPTUAL_GAMMA)
        val scaled = MIN_BAR_HEIGHT + shaped * (MAX_BAR_HEIGHT - MIN_BAR_HEIGHT)
        return scaled.toFloat().coerceIn(MIN_BAR_HEIGHT, MAX_BAR_HEIGHT)
    }

    /**
     * Downsamples an arbitrary list of normalized amplitude samples into at most
     * [targetBars] representative bars in `0.05f..1.0f`.
     */
    fun downsamplePeaks(samples: List<Float>, targetBars: Int = 64): List<Float> {
        if (samples.isEmpty() || targetBars <= 0) return emptyList()
        if (samples.size <= targetBars) {
            return samples.map(::sanitizeBar)
        }

        val result = ArrayList<Float>(targetBars)
        val total = samples.size
        for (bucket in 0 until targetBars) {
            val start = ((bucket.toLong() * total) / targetBars).toInt()
            val end = (((bucket + 1).toLong() * total) / targetBars).toInt().coerceAtLeast(start + 1)
            var peak = 0.0
            var sumSq = 0.0
            var count = 0
            for (i in start until end) {
                val value = sanitizeBar(samples[i]).toDouble()
                if (value > peak) peak = value
                sumSq += value * value
                count++
            }
            val rms = if (count > 0) sqrt(sumSq / count) else MIN_BAR_HEIGHT.toDouble()
            // Blend peak and RMS so consonants remain crisp while reflecting sustained energy.
            val combined = (0.65 * peak + 0.35 * rms).toFloat()
            result.add(combined.coerceIn(MIN_BAR_HEIGHT, MAX_BAR_HEIGHT))
        }
        return result
    }

    /**
     * Computes representative waveform bars (`0.05f..1.0f`) directly from mono normalized
     * float PCM samples (`-1f..1f`), using the same dBFS curve as live microphone capture.
     */
    fun computePeaksFromPcm(samples: FloatArray, targetBars: Int = 64): List<Float> {
        if (samples.isEmpty() || targetBars <= 0) return emptyList()
        val bucketCount = minOf(targetBars, samples.size)
        val result = ArrayList<Float>(bucketCount)
        val total = samples.size
        for (bucket in 0 until bucketCount) {
            val start = ((bucket.toLong() * total) / bucketCount).toInt()
            val end = (((bucket + 1).toLong() * total) / bucketCount).toInt()
                .coerceAtLeast(start + 1)
                .coerceAtMost(total)
            var sumSq = 0.0
            val count = end - start
            for (i in start until end) {
                val sample = samples[i]
                if (sample.isFinite()) {
                    val clamped = sample.toDouble().coerceIn(-1.0, 1.0)
                    sumSq += clamped * clamped
                }
            }
            val rms = if (count > 0) sqrt(sumSq / count) else 0.0
            val rawAmplitude = (rms * MAX_RAW_AMPLITUDE).toInt().coerceIn(0, MAX_RAW_AMPLITUDE.toInt())
            result.add(normalizeAmplitude(rawAmplitude))
        }
        return result
    }

    private fun sanitizeBar(value: Float): Float {
        if (!value.isFinite()) return MIN_BAR_HEIGHT
        return value.coerceIn(MIN_BAR_HEIGHT, MAX_BAR_HEIGHT)
    }
}
