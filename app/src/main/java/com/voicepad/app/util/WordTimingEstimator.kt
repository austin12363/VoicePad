package com.voicepad.app.util

import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.data.db.WordTiming
import kotlin.math.sqrt

/**
 * Character-offset and timestamp span for a single spoken word inside
 * a [TranscriptSegment].
 */
data class TimedWord(
    val text: String,
    val startIndex: Int,
    val endIndex: Int,
    val startMs: Long,
    val endMs: Long,
)

data class AlignedSegmentTiming(
    val trimmedStartMs: Long,
    val trimmedEndMs: Long,
    val wordTimings: List<WordTiming>,
)

/**
 * Aligns spoken words to chunk audio using a voiced-speech energy envelope CDF
 * combined with Tagalog/English syllable-group + punctuation weighting. Falls
 * back cleanly to text-only estimation for older transcripts without stored timings.
 */
object WordTimingEstimator {

    private const val FRAME_MS = 20L
    private const val MARGIN_MS = 80L
    private const val BASE_WORD_WEIGHT = 0.6
    private const val MINOR_PAUSE_BONUS = 1.6
    private const val MAJOR_PAUSE_BONUS = 2.8
    private const val MIN_PAUSE_FRAMES = 8
    private const val PAUSE_SNAP_MAX_FRACTION = 0.08

    fun resolveTimedWords(segment: TranscriptSegment): List<TimedWord> {
        val trimmedText = segment.text.trim()
        if (trimmedText.isBlank()) return emptyList()
        val tokens = extractTokens(trimmedText)
        if (tokens.isEmpty()) return emptyList()

        if (segment.wordTimings.size == tokens.size) {
            return tokens.mapIndexed { idx, token ->
                val timing = segment.wordTimings[idx]
                val safeStart = timing.startMs.coerceAtLeast(0L)
                val safeEnd = maxOf(safeStart, timing.endMs)
                TimedWord(
                    text = token.text,
                    startIndex = token.startIndex,
                    endIndex = token.endIndex,
                    startMs = safeStart,
                    endMs = safeEnd,
                )
            }
        }
        return estimateWords(
            segmentText = trimmedText,
            startMs = segment.startMs,
            endMs = segment.endMs,
        )
    }

    /**
     * Tightens `[chunkStartMs, chunkEndMs]` to the actual voiced speech region
     * inside [samples16k] (with an [MARGIN_MS] onset/offset guard) so highlights
     * don't start prematurely during leading silence.
     */
    fun trimSpeechBounds(
        samples16k: FloatArray,
        chunkStartMs: Long,
        chunkEndMs: Long,
        sampleRate: Int = 16_000,
    ): Pair<Long, Long> {
        val safeStart = chunkStartMs.coerceAtLeast(0L)
        val safeEnd = maxOf(safeStart, chunkEndMs)
        if (samples16k.isEmpty() || sampleRate <= 0 || safeEnd <= safeStart) {
            return safeStart to safeEnd
        }

        val frameSamples = ((sampleRate.toLong() * FRAME_MS) / 1000L).toInt().coerceAtLeast(1)
        val frameCount = samples16k.size / frameSamples
        if (frameCount < 3) return safeStart to safeEnd

        val frameRms = computeFrameRms(samples16k, frameSamples, frameCount)
        val threshold = computeSpeechThreshold(frameRms)

        val firstActive = frameRms.indexOfFirst { it > threshold }
        val lastActive = frameRms.indexOfLast { it > threshold }
        if (firstActive < 0 || lastActive < firstActive) {
            return safeStart to safeEnd
        }

        val trimmedStart = (safeStart + firstActive * FRAME_MS - MARGIN_MS).coerceIn(safeStart, safeEnd)
        val trimmedEnd = (safeStart + (lastActive + 1) * FRAME_MS + MARGIN_MS).coerceIn(trimmedStart, safeEnd)
        return trimmedStart to trimmedEnd
    }

    /**
     * Maps each word's cumulative syllable+pause weight through the inverse
     * voiced-energy CDF of [samples16k] so word highlights track real speech bursts
     * and wait naturally during mid-sentence pauses.
     */
    fun alignWordsWithAudio(
        segmentText: String,
        samples16k: FloatArray,
        chunkStartMs: Long,
        chunkEndMs: Long,
        sampleRate: Int = 16_000,
    ): AlignedSegmentTiming {
        val safeStart = chunkStartMs.coerceAtLeast(0L)
        val safeEnd = maxOf(safeStart, chunkEndMs)
        val tokens = extractTokens(segmentText.trim())
        if (tokens.isEmpty()) {
            return AlignedSegmentTiming(safeStart, safeEnd, emptyList())
        }

        val (trimmedStart, trimmedEnd) = trimSpeechBounds(
            samples16k = samples16k,
            chunkStartMs = safeStart,
            chunkEndMs = safeEnd,
            sampleRate = sampleRate,
        )
        val spanMs = trimmedEnd - trimmedStart
        if (samples16k.isEmpty() || sampleRate <= 0 || spanMs <= 0L) {
            val fallback = estimateWords(segmentText.trim(), trimmedStart, trimmedEnd)
            return AlignedSegmentTiming(
                trimmedStartMs = trimmedStart,
                trimmedEndMs = trimmedEnd,
                wordTimings = fallback.map { WordTiming(it.startMs, it.endMs) },
            )
        }

        val frameSamples = ((sampleRate.toLong() * FRAME_MS) / 1000L).toInt().coerceAtLeast(1)
        val startOffsetSamples = (((trimmedStart - safeStart).coerceAtLeast(0L) * sampleRate) / 1000L).toInt()
        val endOffsetSamples = (((trimmedEnd - safeStart).coerceAtLeast(0L) * sampleRate) / 1000L)
            .toInt()
            .coerceIn(startOffsetSamples, samples16k.size)
        val sliceLen = endOffsetSamples - startOffsetSamples
        val frameCount = sliceLen / frameSamples
        if (frameCount < 3) {
            val fallback = estimateWords(segmentText.trim(), trimmedStart, trimmedEnd)
            return AlignedSegmentTiming(
                trimmedStartMs = trimmedStart,
                trimmedEndMs = trimmedEnd,
                wordTimings = fallback.map { WordTiming(it.startMs, it.endMs) },
            )
        }

        val frameRms = DoubleArray(frameCount) { idx ->
            val fStart = startOffsetSamples + idx * frameSamples
            val fEnd = (fStart + frameSamples).coerceAtMost(endOffsetSamples)
            computeRms(samples16k, fStart, fEnd)
        }
        val threshold = computeSpeechThreshold(frameRms)

        // Cumulative voiced energy CDF: silent mid-sentence pauses contribute 0 so highlights pause over silence.
        val cdf = DoubleArray(frameCount + 1)
        var totalEnergy = 0.0
        for (i in 0 until frameCount) {
            val voicedWeight = if (frameRms[i] > threshold) {
                (frameRms[i] - threshold).coerceAtLeast(0.002)
            } else {
                0.0
            }
            totalEnergy += voicedWeight
            cdf[i + 1] = totalEnergy
        }

        if (totalEnergy <= 1e-6) {
            val fallback = estimateWords(segmentText.trim(), trimmedStart, trimmedEnd)
            return AlignedSegmentTiming(
                trimmedStartMs = trimmedStart,
                trimmedEndMs = trimmedEnd,
                wordTimings = fallback.map { WordTiming(it.startMs, it.endMs) },
            )
        }

        val weights = DoubleArray(tokens.size) { idx -> wordWeight(tokens[idx].text) }
        val totalWeight = weights.sum().coerceAtLeast(1.0)
        val boundaryEnergies = DoubleArray(tokens.size + 1)
        var cumulativeWeight = 0.0
        for (i in tokens.indices) {
            cumulativeWeight += weights[i]
            boundaryEnergies[i + 1] = if (i == tokens.lastIndex) {
                totalEnergy
            } else {
                (cumulativeWeight / totalWeight) * totalEnergy
            }
        }

        val snappedGaps = arrayOfNulls<SilentGap>(tokens.size)
        if (tokens.size > 1) {
            for (gap in findInteriorSilentGaps(cdf, totalEnergy)) {
                var bestBoundary = 1
                var bestDelta = kotlin.math.abs(boundaryEnergies[1] - gap.energy)
                for (b in 2 until tokens.size) {
                    val delta = kotlin.math.abs(boundaryEnergies[b] - gap.energy)
                    if (delta < bestDelta) {
                        bestDelta = delta
                        bestBoundary = b
                    }
                }
                val prevWordEnergy = boundaryEnergies[bestBoundary] - boundaryEnergies[bestBoundary - 1]
                val nextWordEnergy = boundaryEnergies[bestBoundary + 1] - boundaryEnergies[bestBoundary]
                val avgAdjEnergy = (prevWordEnergy + nextWordEnergy) * 0.5
                val maxSnapDelta = minOf(totalEnergy * PAUSE_SNAP_MAX_FRACTION, avgAdjEnergy * 0.45)
                if (bestDelta <= maxSnapDelta) {
                    val existing = snappedGaps[bestBoundary]
                    if (existing == null || gap.frameCount > existing.frameCount) {
                        snappedGaps[bestBoundary] = gap
                    }
                }
            }
        }

        var prevEndMs = trimmedStart
        val timings = ArrayList<WordTiming>(tokens.size)

        for (i in tokens.indices) {
            val wordStart = if (i == 0) {
                trimmedStart
            } else {
                val startGap = snappedGaps[i]
                if (startGap != null) {
                    (trimmedStart + startGap.endFrame * FRAME_MS).coerceIn(prevEndMs, trimmedEnd)
                } else {
                    val startFramePos = interpolateCdfStartFrame(cdf, boundaryEnergies[i])
                    (trimmedStart + (startFramePos * FRAME_MS).toLong()).coerceIn(prevEndMs, trimmedEnd)
                }
            }
            val wordEnd = if (i == tokens.lastIndex) {
                trimmedEnd
            } else {
                val endGap = snappedGaps[i + 1]
                if (endGap != null) {
                    (trimmedStart + endGap.startFrame * FRAME_MS).coerceIn(wordStart, trimmedEnd)
                } else {
                    val endFramePos = interpolateCdfEndFrame(cdf, boundaryEnergies[i + 1])
                    (trimmedStart + (endFramePos * FRAME_MS).toLong()).coerceIn(wordStart, trimmedEnd)
                }
            }
            prevEndMs = wordEnd
            timings += WordTiming(startMs = wordStart, endMs = wordEnd)
        }

        return AlignedSegmentTiming(
            trimmedStartMs = trimmedStart,
            trimmedEndMs = trimmedEnd,
            wordTimings = timings,
        )
    }

    fun estimateWords(
        segmentText: String,
        startMs: Long,
        endMs: Long,
    ): List<TimedWord> {
        if (segmentText.isBlank()) return emptyList()

        val tokens = extractTokens(segmentText)
        if (tokens.isEmpty()) return emptyList()

        val safeStart = startMs.coerceAtLeast(0L)
        val safeEnd = maxOf(safeStart, endMs)
        val totalDuration = safeEnd - safeStart

        if (totalDuration == 0L) {
            return tokens.map { token ->
                TimedWord(
                    text = token.text,
                    startIndex = token.startIndex,
                    endIndex = token.endIndex,
                    startMs = safeStart,
                    endMs = safeStart,
                )
            }
        }

        val weights = DoubleArray(tokens.size) { idx -> wordWeight(tokens[idx].text) }
        val totalWeight = weights.sum().coerceAtLeast(1.0)

        var cumulativeWeight = 0.0
        var previousEndMs = safeStart
        return tokens.mapIndexed { idx, token ->
            val wordStart = previousEndMs
            cumulativeWeight += weights[idx]
            val wordEnd = if (idx == tokens.lastIndex) {
                safeEnd
            } else {
                val proportional = safeStart + ((cumulativeWeight / totalWeight) * totalDuration).toLong()
                proportional.coerceIn(wordStart, safeEnd)
            }
            previousEndMs = wordEnd
            TimedWord(
                text = token.text,
                startIndex = token.startIndex,
                endIndex = token.endIndex,
                startMs = wordStart,
                endMs = wordEnd,
            )
        }
    }

    /**
     * Returns the index of the active word at [positionMs], or `-1` when [words]
     * is empty or playback has not yet reached the first word.
     */
    fun activeWordIndex(
        words: List<TimedWord>,
        positionMs: Long,
    ): Int {
        if (words.isEmpty()) return -1
        if (positionMs < words.first().startMs) return -1
        if (positionMs >= words.last().startMs) return words.lastIndex

        var low = 0
        var high = words.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val word = words[mid]
            when {
                positionMs < word.startMs -> high = mid - 1
                positionMs >= word.endMs && mid < words.lastIndex -> low = mid + 1
                else -> return mid
            }
        }
        return high.coerceIn(0, words.lastIndex)
    }

    private fun interpolateCdfStartFrame(cdf: DoubleArray, targetEnergy: Double): Double {
        val lastIdx = cdf.lastIndex
        if (targetEnergy <= 0.0) {
            var k = 0
            while (k < lastIdx && cdf[k] <= 1e-9) {
                k++
            }
            return k.coerceAtLeast(0).toDouble()
        }
        if (targetEnergy >= cdf[lastIdx]) return lastIdx.toDouble()
        for (k in lastIdx - 1 downTo 0) {
            if (cdf[k] <= targetEnergy + 1e-9 && cdf[k + 1] > cdf[k]) {
                val delta = (cdf[k + 1] - cdf[k]).coerceAtLeast(1e-9)
                val frac = ((targetEnergy - cdf[k]) / delta).coerceIn(0.0, 1.0)
                return k + frac
            }
        }
        return 0.0
    }

    private fun interpolateCdfEndFrame(cdf: DoubleArray, targetEnergy: Double): Double {
        if (targetEnergy <= 0.0) return 0.0
        val lastIdx = cdf.lastIndex
        if (targetEnergy >= cdf[lastIdx]) return lastIdx.toDouble()
        for (i in 1..lastIdx) {
            if (cdf[i] >= targetEnergy) {
                val prev = cdf[i - 1]
                val delta = (cdf[i] - prev).coerceAtLeast(1e-9)
                val frac = ((targetEnergy - prev) / delta).coerceIn(0.0, 1.0)
                return (i - 1) + frac
            }
        }
        return lastIdx.toDouble()
    }

    private fun computeFrameRms(samples: FloatArray, frameSamples: Int, frameCount: Int): DoubleArray =
        DoubleArray(frameCount) { idx ->
            val start = idx * frameSamples
            val end = (start + frameSamples).coerceAtMost(samples.size)
            computeRms(samples, start, end)
        }

    private fun computeSpeechThreshold(frameRms: DoubleArray): Double {
        val sorted = frameRms.copyOf().apply { sort() }
        val p15 = sorted[((sorted.size - 1) * 15) / 100]
        val p90 = sorted[((sorted.size - 1) * 90) / 100]
        return maxOf(0.012, p15 * 1.8, p90 * 0.16)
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

    private fun extractTokens(text: String): List<RawToken> {
        val result = mutableListOf<RawToken>()
        var i = 0
        val length = text.length
        while (i < length) {
            while (i < length && text[i].isWhitespace()) i++
            if (i >= length) break
            val start = i
            while (i < length && !text[i].isWhitespace()) i++
            val end = i
            result += RawToken(
                text = text.substring(start, end),
                startIndex = start,
                endIndex = end,
            )
        }
        return result
    }

    private fun wordWeight(token: String): Double {
        val letters = token.filter { it.isLetterOrDigit() }
        val spokenChars = letters.length.coerceAtLeast(1)
        val syllableGroups = countSyllableGroups(letters).coerceAtLeast(1)
        val trailing = token.lastOrNull()
        val pauseBonus = when (trailing) {
            '.', '?', '!', '…' -> MAJOR_PAUSE_BONUS
            ',', ';', ':' -> MINOR_PAUSE_BONUS
            ')', '"', '\'' -> {
                val beforeQuote = token.dropLast(1).lastOrNull()
                when (beforeQuote) {
                    '.', '?', '!', '…' -> MAJOR_PAUSE_BONUS
                    ',', ';', ':' -> MINOR_PAUSE_BONUS
                    else -> 0.0
                }
            }
            else -> 0.0
        }
        // Blend syllable groups (great for Tagalog/Taglish & English) with character count.
        return (syllableGroups * 1.65) + (spokenChars * 0.42) + BASE_WORD_WEIGHT + pauseBonus
    }

    private fun countSyllableGroups(word: String): Int {
        var groups = 0
        var inVowel = false
        for (ch in word) {
            val isVowel = ch == 'a' || ch == 'e' || ch == 'i' || ch == 'o' || ch == 'u' || ch == 'y' ||
                ch == 'A' || ch == 'E' || ch == 'I' || ch == 'O' || ch == 'U' || ch == 'Y'
            if (isVowel && !inVowel) {
                groups++
                inVowel = true
            } else if (!isVowel) {
                inVowel = false
            }
        }
        return groups.coerceAtLeast(1)
    }

    private fun findInteriorSilentGaps(
        cdf: DoubleArray,
        totalEnergy: Double,
    ): List<SilentGap> {
        val gaps = mutableListOf<SilentGap>()
        var frame = 0
        val lastIdx = cdf.lastIndex
        while (frame < lastIdx) {
            if (cdf[frame + 1] <= cdf[frame] + 1e-12) {
                val runStart = frame
                while (frame < lastIdx && cdf[frame + 1] <= cdf[frame] + 1e-12) {
                    frame++
                }
                val runEnd = frame
                val gapEnergy = cdf[runStart]
                if (
                    runEnd - runStart >= MIN_PAUSE_FRAMES &&
                    gapEnergy > 1e-9 &&
                    gapEnergy < totalEnergy - 1e-9
                ) {
                    gaps += SilentGap(
                        startFrame = runStart,
                        endFrame = runEnd,
                        energy = gapEnergy,
                    )
                }
            } else {
                frame++
            }
        }
        return gaps
    }

    private data class SilentGap(
        val startFrame: Int,
        val endFrame: Int,
        val energy: Double,
    ) {
        val frameCount: Int get() = endFrame - startFrame
    }

    private data class RawToken(
        val text: String,
        val startIndex: Int,
        val endIndex: Int,
    )
}
