package com.voicepad.app.audio

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bandlimited PCM resampler converting arbitrary mono float waveforms to the
 * 16 kHz sample rate expected by Whisper via `sherpa-onnx`.
 *
 * Includes a dedicated precomputed 3:1 low-pass FIR decimation path for 48 kHz
 * input, matching the standard RFC 7845 output rate of Android's Opus decoder.
 */
object AudioResampler {

    const val WHISPER_SAMPLE_RATE: Int = 16_000

    private const val TARGET_CUTOFF_HZ: Double = 7_200.0
    private const val DECIMATE_3X_RATE: Int = 48_000
    private const val DECIMATE_3X_FACTOR: Int = 3
    private const val DECIMATE_3X_HALF_WIDTH: Int = 47 // 95 taps total (Blackman window)

    private val decimate3xKernel: FloatArray = buildLowPassKernel(
        normalizedCutoff = TARGET_CUTOFF_HZ / DECIMATE_3X_RATE.toDouble(),
        halfWidth = DECIMATE_3X_HALF_WIDTH,
    )

    /**
     * Resamples mono PCM float [samples] from [sourceSampleRate] Hz to 16 kHz.
     * Returns an empty array for empty input and a defensive copy when already 16 kHz.
     */
    fun resampleTo16kHz(samples: FloatArray, sourceSampleRate: Int): FloatArray {
        require(sourceSampleRate > 0) {
            "sourceSampleRate must be positive, was $sourceSampleRate"
        }
        if (samples.isEmpty()) return samples
        if (sourceSampleRate == WHISPER_SAMPLE_RATE) return samples.copyOf()

        if (sourceSampleRate == DECIMATE_3X_RATE) {
            return decimate3x(samples)
        }

        val targetLength = ((samples.size.toLong() * WHISPER_SAMPLE_RATE) / sourceSampleRate).toInt()
        if (targetLength <= 0) return FloatArray(0)

        return if (sourceSampleRate > WHISPER_SAMPLE_RATE) {
            downsampleGeneral(samples, sourceSampleRate, targetLength)
        } else {
            upsampleLinear(samples, sourceSampleRate, targetLength)
        }
    }

    private fun decimate3x(samples: FloatArray): FloatArray {
        val outputLength = samples.size / DECIMATE_3X_FACTOR
        if (outputLength <= 0) return FloatArray(0)

        val output = FloatArray(outputLength)
        val kernel = decimate3xKernel
        val half = DECIMATE_3X_HALF_WIDTH
        val inputSize = samples.size

        for (outIndex in 0 until outputLength) {
            val center = outIndex * DECIMATE_3X_FACTOR
            var acc = 0.0
            for (k in -half..half) {
                val sampleIdx = reflectIndex(center + k, inputSize)
                val s = sanitizeSample(samples[sampleIdx])
                acc += s * kernel[k + half]
            }
            output[outIndex] = acc.toFloat().coerceIn(-1f, 1f)
        }
        return output
    }

    private fun downsampleGeneral(
        samples: FloatArray,
        sourceSampleRate: Int,
        targetLength: Int,
    ): FloatArray {
        val ratio = sourceSampleRate.toDouble() / WHISPER_SAMPLE_RATE.toDouble()
        val halfWidth = ceil(32.0 * ratio).toInt().coerceIn(16, 64)
        val cutoffHz = minOf(TARGET_CUTOFF_HZ, 0.45 * WHISPER_SAMPLE_RATE.toDouble())
        val kernel = buildLowPassKernel(
            normalizedCutoff = cutoffHz / sourceSampleRate.toDouble(),
            halfWidth = halfWidth,
        )

        val inputSize = samples.size
        val lastIndex = inputSize - 1
        val output = FloatArray(targetLength)

        // Cache the last two filtered integer positions so monotonic reads avoid duplicate FIR work.
        var cachedIdxA = -1
        var cachedValA = 0f
        var cachedIdxB = -1
        var cachedValB = 0f

        fun filteredAt(index: Int): Float {
            if (index == cachedIdxA) return cachedValA
            if (index == cachedIdxB) return cachedValB
            var acc = 0.0
            for (k in -halfWidth..halfWidth) {
                val sampleIdx = reflectIndex(index + k, inputSize)
                acc += sanitizeSample(samples[sampleIdx]) * kernel[k + halfWidth]
            }
            val value = acc.toFloat()
            cachedIdxA = cachedIdxB
            cachedValA = cachedValB
            cachedIdxB = index
            cachedValB = value
            return value
        }

        for (outIndex in 0 until targetLength) {
            val srcPos = outIndex.toDouble() * ratio
            val i0 = srcPos.toInt().coerceIn(0, lastIndex)
            val i1 = (i0 + 1).coerceAtMost(lastIndex)
            val frac = (srcPos - i0).toFloat().coerceIn(0f, 1f)
            val y0 = filteredAt(i0)
            val y1 = if (i1 == i0) y0 else filteredAt(i1)
            output[outIndex] = (y0 + (y1 - y0) * frac).coerceIn(-1f, 1f)
        }
        return output
    }

    private fun upsampleLinear(
        samples: FloatArray,
        sourceSampleRate: Int,
        targetLength: Int,
    ): FloatArray {
        val step = sourceSampleRate.toDouble() / WHISPER_SAMPLE_RATE.toDouble()
        val lastIndex = samples.size - 1
        val output = FloatArray(targetLength)

        for (outIndex in 0 until targetLength) {
            val srcPos = outIndex.toDouble() * step
            val i0 = srcPos.toInt().coerceIn(0, lastIndex)
            val i1 = (i0 + 1).coerceAtMost(lastIndex)
            val frac = (srcPos - i0).toFloat().coerceIn(0f, 1f)
            val y0 = sanitizeSample(samples[i0])
            val y1 = sanitizeSample(samples[i1])
            output[outIndex] = (y0 + (y1 - y0) * frac).coerceIn(-1f, 1f)
        }
        return output
    }

    /**
     * Builds a unit-DC-gain Blackman-windowed sinc low-pass FIR kernel.
     * [normalizedCutoff] is `cutoffHz / sampleRate` in `(0.0, 0.5)`.
     */
    private fun buildLowPassKernel(normalizedCutoff: Double, halfWidth: Int): FloatArray {
        val length = 2 * halfWidth + 1
        val raw = DoubleArray(length)
        var sum = 0.0
        val twoFc = 2.0 * normalizedCutoff
        val maxN = (length - 1).toDouble()

        for (i in 0 until length) {
            val n = (i - halfWidth).toDouble()
            val sinc = if (i == halfWidth) {
                twoFc
            } else {
                sin(PI * twoFc * n) / (PI * n)
            }
            val w = 0.42 -
                0.5 * cos(2.0 * PI * i / maxN) +
                0.08 * cos(4.0 * PI * i / maxN)
            val tap = sinc * w
            raw[i] = tap
            sum += tap
        }

        val norm = if (sum != 0.0) sum else 1.0
        return FloatArray(length) { i -> (raw[i] / norm).toFloat() }
    }

    private fun reflectIndex(index: Int, size: Int): Int {
        if (size <= 1) return 0
        if (index in 0 until size) return index
        val period = 2 * (size - 1)
        var mod = index % period
        if (mod < 0) mod += period
        return if (mod < size) mod else period - mod
    }

    private fun sanitizeSample(value: Float): Float {
        return if (value.isFinite()) value else 0f
    }
}
