package com.voicepad.app.audio

import kotlin.math.sqrt

data class AudioChunk(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val samples: FloatArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioChunk) return false
        return index == other.index &&
            startMs == other.startMs &&
            endMs == other.endMs &&
            samples.contentEquals(other.samples)
    }

    override fun hashCode(): Int {
        var result = index
        result = 31 * result + startMs.hashCode()
        result = 31 * result + endMs.hashCode()
        result = 31 * result + samples.contentHashCode()
        return result
    }
}

/**
 * Splits mono PCM audio into Whisper-sized chunks (`<= maxChunkSeconds`),
 * preferring low-energy silent valleys within the final ~20% of each chunk
 * so words are rarely bisected across boundaries.
 */
object AudioChunker {

    private const val SILENCE_WINDOW_MS = 200L
    private const val SEARCH_START_NUMERATOR = 4L // 24.0s / 30.0s = 0.80
    private const val SEARCH_START_DENOMINATOR = 5L
    private const val SEARCH_END_NUMERATOR = 298L // 29.8s / 30.0s = 0.9933
    private const val SEARCH_END_DENOMINATOR = 300L
    private const val WINDOW_HOP_MS = 10L

    fun chunkForWhisper(
        samples16k: FloatArray,
        sampleRate: Int = AudioResampler.WHISPER_SAMPLE_RATE,
        maxChunkSeconds: Int = 30,
    ): List<AudioChunk> {
        require(sampleRate > 0) { "sampleRate must be positive, was $sampleRate" }
        require(maxChunkSeconds > 0) { "maxChunkSeconds must be positive, was $maxChunkSeconds" }

        if (samples16k.isEmpty()) return emptyList()

        val maxSamplesLong = maxChunkSeconds.toLong() * sampleRate.toLong()
        require(maxSamplesLong <= Int.MAX_VALUE) { "maxChunkSeconds * sampleRate exceeds Int range" }
        val maxSamples = maxSamplesLong.toInt()

        if (samples16k.size <= maxSamples) {
            return listOf(
                AudioChunk(
                    index = 0,
                    startMs = 0L,
                    endMs = samplesToMs(samples16k.size, sampleRate),
                    samples = samples16k,
                ),
            )
        }

        val windowSamples = ((sampleRate.toLong() * SILENCE_WINDOW_MS) / 1000L)
            .toInt()
            .coerceAtLeast(1)
        val hopSamples = ((sampleRate.toLong() * WINDOW_HOP_MS) / 1000L)
            .toInt()
            .coerceAtLeast(1)
        val searchStartOffset = ((maxSamplesLong * SEARCH_START_NUMERATOR) / SEARCH_START_DENOMINATOR).toInt()
        val searchEndOffset = ((maxSamplesLong * SEARCH_END_NUMERATOR) / SEARCH_END_DENOMINATOR)
            .toInt()
            .coerceAtMost(maxSamples)

        val chunks = mutableListOf<AudioChunk>()
        var offset = 0
        var chunkIndex = 0

        while (offset < samples16k.size) {
            val remaining = samples16k.size - offset
            if (remaining <= maxSamples) {
                val end = samples16k.size
                chunks.add(
                    AudioChunk(
                        index = chunkIndex,
                        startMs = samplesToMs(offset, sampleRate),
                        endMs = samplesToMs(end, sampleRate),
                        samples = samples16k.copyOfRange(offset, end),
                    ),
                )
                break
            }

            val splitAt = findBestSplitIndex(
                samples = samples16k,
                offset = offset,
                maxSamples = maxSamples,
                searchStartOffset = searchStartOffset,
                searchEndOffset = searchEndOffset,
                windowSamples = windowSamples,
                hopSamples = hopSamples,
            )

            chunks.add(
                AudioChunk(
                    index = chunkIndex,
                    startMs = samplesToMs(offset, sampleRate),
                    endMs = samplesToMs(splitAt, sampleRate),
                    samples = samples16k.copyOfRange(offset, splitAt),
                ),
            )
            offset = splitAt
            chunkIndex++
        }

        return chunks
    }

    private fun findBestSplitIndex(
        samples: FloatArray,
        offset: Int,
        maxSamples: Int,
        searchStartOffset: Int,
        searchEndOffset: Int,
        windowSamples: Int,
        hopSamples: Int,
    ): Int {
        val hardLimit = (offset + maxSamples).coerceAtMost(samples.size)
        val searchStart = (offset + searchStartOffset).coerceAtLeast(offset + 1)
        val searchEnd = (offset + searchEndOffset).coerceAtMost(hardLimit)

        if (searchEnd - searchStart < windowSamples) {
            return hardLimit
        }

        val lastWindowStart = searchEnd - windowSamples
        var bestRms = Double.POSITIVE_INFINITY
        var bestWindowStart = -1

        var windowStart = searchStart
        while (windowStart <= lastWindowStart) {
            val rms = computeRms(samples, windowStart, windowStart + windowSamples)
            if (rms < bestRms) {
                bestRms = rms
                bestWindowStart = windowStart
            }
            windowStart += hopSamples
        }

        if (bestWindowStart < 0) return hardLimit
        val midpoint = bestWindowStart + windowSamples / 2
        return midpoint.coerceIn(offset + 1, hardLimit)
    }

    private fun computeRms(samples: FloatArray, start: Int, end: Int): Double {
        var sumSq = 0.0
        for (i in start until end) {
            val s = samples[i]
            if (s.isFinite()) {
                val d = s.toDouble()
                sumSq += d * d
            }
        }
        return sqrt(sumSq / (end - start).coerceAtLeast(1))
    }

    private fun samplesToMs(sampleCount: Int, sampleRate: Int): Long {
        return (sampleCount.toLong() * 1000L) / sampleRate.toLong()
    }
}
