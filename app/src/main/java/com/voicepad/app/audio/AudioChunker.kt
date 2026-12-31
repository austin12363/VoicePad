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

    /**
     * Splits mono PCM audio at natural speech pauses into phrase-sized chunks
     * (`minChunkSeconds..maxChunkSeconds`) so Whisper can switch languages per
     * utterance (e.g. Taglish) and playback highlighting stays tightly anchored.
     */
    fun chunkByUtterances(
        samples16k: FloatArray,
        sampleRate: Int = AudioResampler.WHISPER_SAMPLE_RATE,
        minChunkSeconds: Float = 2.0f,
        targetChunkSeconds: Float = 8.0f,
        maxChunkSeconds: Float = 15.0f,
        pauseMs: Long = UTTERANCE_PAUSE_MS,
    ): List<AudioChunk> {
        require(sampleRate > 0) { "sampleRate must be positive, was $sampleRate" }
        require(minChunkSeconds > 0f) { "minChunkSeconds must be positive, was $minChunkSeconds" }
        require(targetChunkSeconds >= minChunkSeconds) {
            "targetChunkSeconds ($targetChunkSeconds) must be >= minChunkSeconds ($minChunkSeconds)"
        }
        require(maxChunkSeconds >= targetChunkSeconds) {
            "maxChunkSeconds ($maxChunkSeconds) must be >= targetChunkSeconds ($targetChunkSeconds)"
        }

        if (samples16k.isEmpty()) return emptyList()

        val minSamples = (minChunkSeconds * sampleRate).toInt().coerceAtLeast(1)
        val mediumSamples = (3.0f * sampleRate).toInt().coerceAtLeast(minSamples)
        val targetSamples = (targetChunkSeconds * sampleRate).toInt().coerceAtLeast(mediumSamples)
        val maxSamplesLong = (maxChunkSeconds.toDouble() * sampleRate.toDouble()).toLong()
        require(maxSamplesLong <= Int.MAX_VALUE) { "maxChunkSeconds * sampleRate exceeds Int range" }
        val maxSamples = maxSamplesLong.toInt().coerceAtLeast(1)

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

        val frameSamples = ((sampleRate.toLong() * UTTERANCE_FRAME_MS) / 1000L)
            .toInt()
            .coerceAtLeast(1)
        val frameCount = samples16k.size / frameSamples
        if (frameCount < 4) {
            return chunkForWhisper(
                samples16k = samples16k,
                sampleRate = sampleRate,
                maxChunkSeconds = maxChunkSeconds.toInt().coerceAtLeast(1),
            )
        }

        val frameRms = DoubleArray(frameCount) { frameIdx ->
            val start = frameIdx * frameSamples
            val end = (start + frameSamples).coerceAtMost(samples16k.size)
            computeRms(samples16k, start, end)
        }

        val sortedRms = frameRms.copyOf().apply { sort() }
        val p15Rms = sortedRms[((frameCount - 1) * 15) / 100]
        val p90Rms = sortedRms[((frameCount - 1) * 90) / 100]
        val quietThreshold = maxOf(0.008, p15Rms * 1.6, p90Rms * 0.14)
        val effectivePauseMs = pauseMs.coerceIn(150L, 1_500L)
        val minPauseFrames = (effectivePauseMs / UTTERANCE_FRAME_MS).toInt().coerceAtLeast(1)
        val windowSamples = ((sampleRate.toLong() * SILENCE_WINDOW_MS) / 1000L)
            .toInt()
            .coerceAtLeast(1)
        val hopSamples = ((sampleRate.toLong() * WINDOW_HOP_MS) / 1000L)
            .toInt()
            .coerceAtLeast(1)
        val fallbackSearchStart = (maxSamples * 4) / 5
        val fallbackSearchEnd = ((maxSamplesLong * 99L) / 100L).toInt().coerceAtMost(maxSamples)

        val chunks = mutableListOf<AudioChunk>()
        var offset = 0
        var chunkIndex = 0

        while (offset < samples16k.size) {
            val remaining = samples16k.size - offset
            if (remaining <= maxSamples) {
                chunks.add(
                    AudioChunk(
                        index = chunkIndex,
                        startMs = samplesToMs(offset, sampleRate),
                        endMs = samplesToMs(samples16k.size, sampleRate),
                        samples = samples16k.copyOfRange(offset, samples16k.size),
                    ),
                )
                break
            }

            val splitAt = findUtteranceSplitIndex(
                samples = samples16k,
                frameRms = frameRms,
                frameSamples = frameSamples,
                quietThreshold = quietThreshold,
                offset = offset,
                mediumSamples = mediumSamples,
                targetSamples = targetSamples,
                maxSamples = maxSamples,
                minPauseFrames = minPauseFrames,
                windowSamples = windowSamples,
                hopSamples = hopSamples,
                fallbackSearchStart = fallbackSearchStart,
                fallbackSearchEnd = fallbackSearchEnd,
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

    private fun findUtteranceSplitIndex(
        samples: FloatArray,
        frameRms: DoubleArray,
        frameSamples: Int,
        quietThreshold: Double,
        offset: Int,
        mediumSamples: Int,
        targetSamples: Int,
        maxSamples: Int,
        minPauseFrames: Int,
        windowSamples: Int,
        hopSamples: Int,
        fallbackSearchStart: Int,
        fallbackSearchEnd: Int,
    ): Int {
        val hardLimit = (offset + maxSamples).coerceAtMost(samples.size)
        val startFrame = ((offset + mediumSamples) / frameSamples).coerceIn(0, frameRms.size)
        val targetFrame = ((offset + targetSamples) / frameSamples).coerceIn(startFrame, frameRms.size)
        val endFrame = (hardLimit / frameSamples).coerceIn(startFrame, frameRms.size)

        // First look for a clear natural pause (>= 350ms) between 3.0s and targetChunkSeconds.
        var runStart = -1
        for (f in startFrame until endFrame) {
            if (frameRms[f] <= quietThreshold) {
                if (runStart < 0) runStart = f
                val runLength = f - runStart + 1
                if (runLength >= minPauseFrames) {
                    val pauseEnd = findPauseEnd(frameRms, f, endFrame, quietThreshold)
                    val quietestFrame = findQuietestFrame(frameRms, runStart, pauseEnd)
                    return (quietestFrame * frameSamples + frameSamples / 2)
                        .coerceIn(offset + 1, hardLimit)
                }
            } else {
                runStart = -1
            }
        }

        // Next accept any brief quiet dip after targetChunkSeconds.
        var bestTargetFrame = -1
        var bestTargetRms = quietThreshold
        for (f in targetFrame until endFrame) {
            if (frameRms[f] <= bestTargetRms) {
                bestTargetRms = frameRms[f]
                bestTargetFrame = f
            }
        }
        if (bestTargetFrame >= 0) {
            return (bestTargetFrame * frameSamples + frameSamples / 2)
                .coerceIn(offset + 1, hardLimit)
        }

        // Fallback: split at quietest 200ms valley within [80%..99%] of maxChunkSeconds.
        return findBestSplitIndex(
            samples = samples,
            offset = offset,
            maxSamples = maxSamples,
            searchStartOffset = fallbackSearchStart,
            searchEndOffset = fallbackSearchEnd,
            windowSamples = windowSamples,
            hopSamples = hopSamples,
        )
    }

    private fun findPauseEnd(
        frameRms: DoubleArray,
        currentFrame: Int,
        limitFrame: Int,
        quietThreshold: Double,
    ): Int {
        var end = currentFrame
        while (end + 1 < limitFrame && frameRms[end + 1] <= quietThreshold) {
            end++
        }
        return end
    }

    private fun findQuietestFrame(
        frameRms: DoubleArray,
        startFrame: Int,
        endFrame: Int,
    ): Int {
        var bestIndex = startFrame
        var bestEnergy = frameRms[startFrame]
        for (f in (startFrame + 1)..endFrame) {
            if (frameRms[f] < bestEnergy) {
                bestEnergy = frameRms[f]
                bestIndex = f
            }
        }
        return bestIndex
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

    private const val UTTERANCE_FRAME_MS = 20L
    private const val UTTERANCE_PAUSE_MS = 350L
}
