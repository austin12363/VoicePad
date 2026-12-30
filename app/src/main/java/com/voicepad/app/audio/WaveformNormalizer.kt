package com.voicepad.app.audio

import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Maps raw Android microphone amplitudes and recorded peak sequences onto a
 * perceptually balanced `[0.05f, 1.0f]` range suitable for waveform rendering.
 */
object WaveformNormalizer {

    const val MIN_BAR_HEIGHT: Float = 0.05f
    const val MAX_BAR_HEIGHT: Float = 1.0f

    private const val MAX_RAW_AMPLITUDE: Double = 32_767.0
    private const val NOISE_FLOOR_DB: Double = -60.0

    /**
     * Scales Android `MediaRecorder.maxAmplitude` (`0..32767`) onto a logarithmic
     * dB curve within `0.05f..1.0f`. Zero and negative values clamp to `0.05f`.
     */
    fun normalizeAmplitude(rawAmplitude: Int): Float {
        if (rawAmplitude <= 0) return MIN_BAR_HEIGHT
        val clamped = rawAmplitude.toDouble().coerceAtMost(MAX_RAW_AMPLITUDE)
        val db = 20.0 * log10(clamped / MAX_RAW_AMPLITUDE)
        val normalized = ((db - NOISE_FLOOR_DB) / -NOISE_FLOOR_DB).coerceIn(0.0, 1.0)
        val scaled = MIN_BAR_HEIGHT + normalized * (MAX_BAR_HEIGHT - MIN_BAR_HEIGHT)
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

    private fun sanitizeBar(value: Float): Float {
        if (!value.isFinite()) return MIN_BAR_HEIGHT
        return value.coerceIn(MIN_BAR_HEIGHT, MAX_BAR_HEIGHT)
    }
}
