package com.voicepad.app.audio

import kotlin.math.sqrt

data class AudioChunk(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val samples: FloatArray,
    val vadProbabilities: FloatArray? = null,
    val vadFrameMs: Long = DEFAULT_VAD_FRAME_MS,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioChunk) return false
        val vadMatches = when {
            vadProbabilities == null && other.vadProbabilities == null -> true
            vadProbabilities != null && other.vadProbabilities != null ->
                vadProbabilities.contentEquals(other.vadProbabilities)
            else -> false
        }
        return index == other.index &&
            startMs == other.startMs &&
            endMs == other.endMs &&
            vadFrameMs == other.vadFrameMs &&
            samples.contentEquals(other.samples) &&
            vadMatches
    }

    override fun hashCode(): Int {
        var result = index
        result = 31 * result + startMs.hashCode()
        result = 31 * result + endMs.hashCode()
        result = 31 * result + samples.contentHashCode()
        result = 31 * result + (vadProbabilities?.contentHashCode() ?: 0)
        result = 31 * result + vadFrameMs.hashCode()
        return result
    }

    companion object {
        const val DEFAULT_VAD_FRAME_MS: Long = 32L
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

    /**
     * Groups neural VAD speech probabilities into natural phrase-sized chunks with
     * hysteresis, brief consonant-dip bridging, safe midpoint-clamped padding, and
     * per-chunk sliced VAD probability arrays for downstream word alignment.
     */
    fun chunkByNeuralVad(
        samples16k: FloatArray,
        vadProbabilities: FloatArray,
        vadFrameMs: Long = AudioChunk.DEFAULT_VAD_FRAME_MS,
        sampleRate: Int = AudioResampler.WHISPER_SAMPLE_RATE,
        minChunkSeconds: Float = 1.5f,
        targetChunkSeconds: Float = 8.0f,
        maxChunkSeconds: Float = 15.0f,
        pauseMs: Long = UTTERANCE_PAUSE_MS,
    ): List<AudioChunk> {
        require(sampleRate > 0) { "sampleRate must be positive, was $sampleRate" }
        require(vadFrameMs > 0L) { "vadFrameMs must be positive, was $vadFrameMs" }
        require(minChunkSeconds > 0f) { "minChunkSeconds must be positive, was $minChunkSeconds" }
        require(targetChunkSeconds >= minChunkSeconds) {
            "targetChunkSeconds ($targetChunkSeconds) must be >= minChunkSeconds ($minChunkSeconds)"
        }
        require(maxChunkSeconds >= targetChunkSeconds) {
            "maxChunkSeconds ($maxChunkSeconds) must be >= targetChunkSeconds ($targetChunkSeconds)"
        }

        if (samples16k.isEmpty() || vadProbabilities.isEmpty()) return emptyList()

        val rawSpans = extractNeuralSpeechSpans(
            vadProbabilities = vadProbabilities,
            vadFrameMs = vadFrameMs,
        )
        if (rawSpans.isEmpty()) return emptyList()

        val minChunkMs = (minChunkSeconds * 1000f).toLong().coerceAtLeast(1L)
        val targetChunkMs = (targetChunkSeconds * 1000f).toLong().coerceAtLeast(minChunkMs)
        val maxChunkMs = (maxChunkSeconds * 1000f).toLong().coerceAtLeast(targetChunkMs)
        val effectivePauseMs = pauseMs.coerceIn(150L, 1_500L)
        val totalDurationMs = samplesToMs(samples16k.size, sampleRate)
        val maxSpanFrames = (maxChunkMs / vadFrameMs).toInt().coerceAtLeast(2)
        val targetSpanFrames = (targetChunkMs / vadFrameMs).toInt().coerceIn(1, maxSpanFrames)

        // First split any individual speech span longer than maxChunkMs.
        val boundedSpans = mutableListOf<FrameSpan>()
        for (span in rawSpans) {
            var currentStart = span.startFrame
            while ((span.endFrame - currentStart) * vadFrameMs > maxChunkMs &&
                span.endFrame - currentStart > 2
            ) {
                val splitFrame = findNeuralSplitFrame(
                    samples = samples16k,
                    vadProbabilities = vadProbabilities,
                    vadFrameMs = vadFrameMs,
                    sampleRate = sampleRate,
                    spanStart = currentStart,
                    spanEnd = span.endFrame,
                    targetFrames = targetSpanFrames,
                    maxFrames = maxSpanFrames,
                )
                boundedSpans += FrameSpan(currentStart, splitFrame)
                currentStart = splitFrame
            }
            if (span.endFrame > currentStart) {
                boundedSpans += FrameSpan(currentStart, span.endFrame)
            }
        }
        if (boundedSpans.isEmpty()) return emptyList()

        // Group adjacent speech spans into natural phrase chunks.
        val groupedChunks = mutableListOf<FrameSpan>()
        var groupStart = boundedSpans.first().startFrame
        var groupEnd = boundedSpans.first().endFrame

        for (i in 1 until boundedSpans.size) {
            val next = boundedSpans[i]
            val gapMs = ((next.startFrame - groupEnd) * vadFrameMs).coerceAtLeast(0L)
            val currentDurationMs = (groupEnd - groupStart) * vadFrameMs
            val projectedDurationMs = (next.endFrame - groupStart) * vadFrameMs

            val shouldSplit =
                (gapMs >= effectivePauseMs && currentDurationMs >= minChunkMs) ||
                    (gapMs >= VAD_SOFT_BREAK_GAP_MS && projectedDurationMs > targetChunkMs) ||
                    (projectedDurationMs > maxChunkMs)

            if (shouldSplit) {
                groupedChunks += FrameSpan(groupStart, groupEnd)
                groupStart = next.startFrame
                groupEnd = next.endFrame
            } else {
                groupEnd = next.endFrame
            }
        }
        groupedChunks += FrameSpan(groupStart, groupEnd)

        val chunks = ArrayList<AudioChunk>(groupedChunks.size)
        for (i in groupedChunks.indices) {
            val span = groupedChunks[i]
            val rawStartMs = (span.startFrame * vadFrameMs).coerceIn(0L, totalDurationMs)
            val rawEndMs = (span.endFrame * vadFrameMs).coerceIn(rawStartMs, totalDurationMs)

            val prevLimitMs = if (i == 0) {
                0L
            } else {
                val prevRawEndMs = (groupedChunks[i - 1].endFrame * vadFrameMs).coerceIn(0L, totalDurationMs)
                (prevRawEndMs + rawStartMs) / 2L
            }
            val nextLimitMs = if (i == groupedChunks.lastIndex) {
                totalDurationMs
            } else {
                val nextRawStartMs = (groupedChunks[i + 1].startFrame * vadFrameMs).coerceIn(0L, totalDurationMs)
                (rawEndMs + nextRawStartMs) / 2L
            }

            val paddedStartMs = (rawStartMs - VAD_PAD_MS).coerceIn(prevLimitMs, rawStartMs)
            val paddedEndMs = (rawEndMs + VAD_PAD_MS).coerceIn(rawEndMs, nextLimitMs)

            val startSample = msToSampleIndex(paddedStartMs, sampleRate).coerceIn(0, samples16k.size)
            val endSample = msToSampleIndex(paddedEndMs, sampleRate).coerceIn(startSample, samples16k.size)
            if (endSample <= startSample) continue

            val vadStartFrame = (paddedStartMs / vadFrameMs).toInt().coerceIn(0, vadProbabilities.size)
            val vadEndFrame = (((paddedEndMs + vadFrameMs - 1L) / vadFrameMs).toInt())
                .coerceIn(vadStartFrame, vadProbabilities.size)
            val vadSlice = vadProbabilities.copyOfRange(vadStartFrame, vadEndFrame)

            chunks += AudioChunk(
                index = chunks.size,
                startMs = samplesToMs(startSample, sampleRate),
                endMs = samplesToMs(endSample, sampleRate),
                samples = samples16k.copyOfRange(startSample, endSample),
                vadProbabilities = vadSlice,
                vadFrameMs = vadFrameMs,
            )
        }
        return chunks
    }

    private fun extractNeuralSpeechSpans(
        vadProbabilities: FloatArray,
        vadFrameMs: Long,
    ): List<FrameSpan> {
        val raw = mutableListOf<FrameSpan>()
        var inSpeech = false
        var startFrame = 0

        for (i in vadProbabilities.indices) {
            val prob = vadProbabilities[i].takeIf { it.isFinite() } ?: 0f
            if (!inSpeech && prob >= VAD_ENTER_THRESHOLD) {
                inSpeech = true
                startFrame = i
            } else if (inSpeech && prob < VAD_EXIT_THRESHOLD) {
                raw += FrameSpan(startFrame, i)
                inSpeech = false
            }
        }
        if (inSpeech) {
            raw += FrameSpan(startFrame, vadProbabilities.size)
        }
        if (raw.isEmpty()) return emptyList()

        // Bridge short silent dips (< 120 ms) so stop consonants don't fracture words.
        val maxBridgeFrames = (VAD_BRIDGE_GAP_MS / vadFrameMs).toInt().coerceAtLeast(1)
        val bridged = mutableListOf<FrameSpan>()
        var curStart = raw.first().startFrame
        var curEnd = raw.first().endFrame
        for (i in 1 until raw.size) {
            val next = raw[i]
            if (next.startFrame - curEnd < maxBridgeFrames) {
                curEnd = next.endFrame
            } else {
                bridged += FrameSpan(curStart, curEnd)
                curStart = next.startFrame
                curEnd = next.endFrame
            }
        }
        bridged += FrameSpan(curStart, curEnd)

        return bridged.filter { (it.endFrame - it.startFrame) * vadFrameMs >= VAD_MIN_SPEECH_MS }
    }

    private fun findNeuralSplitFrame(
        samples: FloatArray,
        vadProbabilities: FloatArray,
        vadFrameMs: Long,
        sampleRate: Int,
        spanStart: Int,
        spanEnd: Int,
        targetFrames: Int,
        maxFrames: Int,
    ): Int {
        val hardLimit = (spanStart + maxFrames).coerceAtMost(spanEnd - 1)
        var searchStart = (spanStart + targetFrames).coerceIn(spanStart + 1, hardLimit)
        var searchEnd = hardLimit

        if (searchEnd <= searchStart) {
            searchStart = (spanStart + ((maxFrames * 65L) / 100L).toInt()).coerceIn(spanStart + 1, hardLimit)
            searchEnd = (spanStart + ((maxFrames * 99L) / 100L).toInt()).coerceIn(searchStart, hardLimit)
        }

        val frameSamples = ((sampleRate.toLong() * vadFrameMs) / 1000L).toInt().coerceAtLeast(1)
        var bestFrame = searchEnd
        var bestProb = Float.POSITIVE_INFINITY
        var bestRms = Double.POSITIVE_INFINITY

        for (f in searchStart..searchEnd) {
            val p = vadProbabilities.getOrElse(f) { 0f }.let { if (it.isFinite()) it else 0f }
            val sStart = (f.toLong() * frameSamples.toLong()).toInt().coerceIn(0, samples.size)
            val sEnd = (sStart + frameSamples).coerceIn(sStart, samples.size)
            val rms = if (sEnd > sStart) computeRms(samples, sStart, sEnd) else 0.0
            if (p < bestProb - 1e-4f || (kotlin.math.abs(p - bestProb) <= 1e-4f && rms < bestRms)) {
                bestProb = p
                bestRms = rms
                bestFrame = f
            }
        }
        return bestFrame.coerceIn(spanStart + 1, spanEnd - 1)
    }

    private fun msToSampleIndex(ms: Long, sampleRate: Int): Int {
        return ((ms.coerceAtLeast(0L) * sampleRate.toLong()) / 1000L)
            .coerceIn(0L, Int.MAX_VALUE.toLong())
            .toInt()
    }

    private fun samplesToMs(sampleCount: Int, sampleRate: Int): Long {
        return (sampleCount.toLong() * 1000L) / sampleRate.toLong()
    }

    private data class FrameSpan(
        val startFrame: Int,
        val endFrame: Int,
    )

    private const val UTTERANCE_FRAME_MS = 20L
    private const val UTTERANCE_PAUSE_MS = 350L
    private const val VAD_ENTER_THRESHOLD = 0.45f
    private const val VAD_EXIT_THRESHOLD = 0.28f
    private const val VAD_BRIDGE_GAP_MS = 120L
    private const val VAD_MIN_SPEECH_MS = 96L
    private const val VAD_SOFT_BREAK_GAP_MS = 160L
    private const val VAD_PAD_MS = 100L
}
