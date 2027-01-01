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

    private const val FRAME_MS = 10L
    private const val MARGIN_MS = 50L
    private const val VAD_MARGIN_MS = 35L
    private const val VAD_STRONG_PROB = 0.38
    private const val VAD_SOFT_PROB = 0.24
    private const val VAD_TRIM_SOFT_PROB = 0.25
    private const val VAD_MIN_BAND_RMS = 0.004
    private const val SPEECH_HP_CUTOFF_HZ = 260.0
    private const val SPEECH_LP_CUTOFF_HZ = 3_400.0
    private const val BASE_WORD_WEIGHT = 0.6
    private const val MINOR_PAUSE_BONUS = 1.6
    private const val MAJOR_PAUSE_BONUS = 2.8
    private const val MIN_PAUSE_FRAMES = 6
    private const val MAX_ALIGN_GAPS = 16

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
     * inside [samples16k] (using speech-band filtering and optional neural VAD gating)
     * so highlights don't start prematurely during leading silence or rumble.
     */
    fun trimSpeechBounds(
        samples16k: FloatArray,
        chunkStartMs: Long,
        chunkEndMs: Long,
        sampleRate: Int = 16_000,
        vadProbabilities: FloatArray? = null,
        vadFrameMs: Long = 32L,
    ): Pair<Long, Long> {
        val safeStart = chunkStartMs.coerceAtLeast(0L)
        val safeEnd = maxOf(safeStart, chunkEndMs)
        if (samples16k.isEmpty() || sampleRate <= 0 || safeEnd <= safeStart) {
            return safeStart to safeEnd
        }

        val frameSamples = ((sampleRate.toLong() * FRAME_MS) / 1000L).toInt().coerceAtLeast(1)
        val frameCount = samples16k.size / frameSamples
        if (frameCount < 3) return safeStart to safeEnd

        val frameRms = computeBandPassedFrameRms(
            samples = samples16k,
            startOffset = 0,
            endOffset = samples16k.size,
            frameSamples = frameSamples,
            frameCount = frameCount,
            sampleRate = sampleRate,
        )
        val threshold = computeSpeechThreshold(frameRms)
        val hasVad = vadProbabilities != null && vadProbabilities.isNotEmpty() && vadFrameMs > 0L

        var firstActive = -1
        var lastActive = -1
        var usedVad = false
        if (hasVad) {
            for (i in 0 until frameCount) {
                val p = sampleVadProbability(vadProbabilities, vadFrameMs, i, FRAME_MS) ?: continue
                val active = (p >= VAD_STRONG_PROB && frameRms[i] > VAD_MIN_BAND_RMS) ||
                    (p >= VAD_TRIM_SOFT_PROB && frameRms[i] > threshold)
                if (active) {
                    if (firstActive < 0) firstActive = i
                    lastActive = i
                }
            }
            usedVad = firstActive >= 0
        }

        if (!usedVad) {
            firstActive = frameRms.indexOfFirst { it > threshold }
            lastActive = frameRms.indexOfLast { it > threshold }
        }
        if (firstActive < 0 || lastActive < firstActive) {
            return safeStart to safeEnd
        }

        val guardMs = if (usedVad) VAD_MARGIN_MS else MARGIN_MS
        val trimmedStart = (safeStart + firstActive * FRAME_MS - guardMs).coerceIn(safeStart, safeEnd)
        val trimmedEnd = (safeStart + (lastActive + 1) * FRAME_MS + guardMs).coerceIn(trimmedStart, safeEnd)
        return trimmedStart to trimmedEnd
    }

    /**
     * Aligns spoken words to chunk audio using a 10ms speech-band log-compressed
     * voiced-activity CDF with optional neural VAD gating, syllable-onset flux, and
     * dynamic-programming silent-gap matching.
     */
    fun alignWordsWithAudio(
        segmentText: String,
        samples16k: FloatArray,
        chunkStartMs: Long,
        chunkEndMs: Long,
        sampleRate: Int = 16_000,
        vadProbabilities: FloatArray? = null,
        vadFrameMs: Long = 32L,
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
            vadProbabilities = vadProbabilities,
            vadFrameMs = vadFrameMs,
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
        val trimOffsetMs = (trimmedStart - safeStart).coerceAtLeast(0L)
        val startOffsetSamples = ((trimOffsetMs * sampleRate) / 1000L).toInt()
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

        val frameRms = computeBandPassedFrameRms(
            samples = samples16k,
            startOffset = startOffsetSamples,
            endOffset = endOffsetSamples,
            frameSamples = frameSamples,
            frameCount = frameCount,
            sampleRate = sampleRate,
        )
        val threshold = computeSpeechThreshold(frameRms)
        val hasVad = vadProbabilities != null && vadProbabilities.isNotEmpty() && vadFrameMs > 0L

        val onsetFlux = DoubleArray(frameCount) { i ->
            if (i == 0) {
                0.0
            } else {
                val delta = (frameRms[i] - frameRms[i - 1]).coerceAtLeast(0.0)
                (delta / maxOf(frameRms[i], threshold, 1e-4)).coerceIn(0.0, 1.0)
            }
        }
        val sortedFlux = onsetFlux.copyOf().apply { sort() }
        val fluxNorm = sortedFlux[((sortedFlux.size - 1) * 90) / 100].coerceAtLeast(0.05)

        val vadProbs = if (hasVad) {
            DoubleArray(frameCount) { i ->
                sampleVadProbability(
                    vadProbabilities = vadProbabilities,
                    vadFrameMs = vadFrameMs,
                    frameIndex = i,
                    frameMs = FRAME_MS,
                    offsetMs = trimOffsetMs,
                ) ?: 0.0
            }
        } else {
            null
        }

        val rawActive = BooleanArray(frameCount) { i ->
            if (vadProbs != null) {
                (vadProbs[i] >= VAD_STRONG_PROB && frameRms[i] > VAD_MIN_BAND_RMS) ||
                    (vadProbs[i] >= VAD_SOFT_PROB && frameRms[i] > threshold)
            } else {
                frameRms[i] > threshold
            }
        }

        // Cumulative speech-band log-compressed voiced activity CDF (10ms frames, bridging 1-frame dips).
        val cdf = DoubleArray(frameCount + 1)
        var totalEnergy = 0.0
        for (i in 0 until frameCount) {
            val active = rawActive[i] || (i > 0 && i < frameCount - 1 && rawActive[i - 1] && rawActive[i + 1])
            val voicedWeight = if (active) {
                val ratio = (frameRms[i] / threshold.coerceAtLeast(1e-6)).coerceAtLeast(1.0)
                val normalizedFlux = (onsetFlux[i] / fluxNorm).coerceIn(0.0, 2.0)
                val baseWeight = 0.50 +
                    0.35 * kotlin.math.ln(1.0 + (ratio - 1.0).coerceIn(0.0, 8.0)) +
                    0.22 * normalizedFlux
                if (vadProbs != null) {
                    (0.40 + 0.60 * vadProbs[i].coerceIn(0.0, 1.0)) * baseWeight
                } else {
                    baseWeight
                }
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

        // Acoustic alignment uses spoken duration weight only (pauses are already 0.0 in the CDF).
        val spokenWeights = DoubleArray(tokens.size) { idx -> spokenWordWeight(tokens[idx].text) }
        val totalWeight = spokenWeights.sum().coerceAtLeast(1.0)
        val boundaryFractions = DoubleArray(tokens.size + 1)
        var cumulativeWeight = 0.0
        for (i in tokens.indices) {
            cumulativeWeight += spokenWeights[i]
            boundaryFractions[i + 1] = if (i == tokens.lastIndex) {
                1.0
            } else {
                cumulativeWeight / totalWeight
            }
        }

        val interiorGaps = findInteriorSilentGaps(cdf, totalEnergy)
            .let { rawGaps ->
                if (rawGaps.size <= MAX_ALIGN_GAPS) {
                    rawGaps
                } else {
                    rawGaps.sortedByDescending { it.frameCount }
                        .take(MAX_ALIGN_GAPS)
                        .sortedBy { it.startFrame }
                }
            }

        val snappedGaps = if (tokens.size > 1 && interiorGaps.isNotEmpty()) {
            alignGapsToBoundaries(
                gaps = interiorGaps,
                tokens = tokens,
                boundaryFractions = boundaryFractions,
                totalEnergy = totalEnergy,
            )
        } else {
            arrayOfNulls(tokens.size)
        }

        // Partition words into speech bursts bounded by matched silent gaps and align each burst locally.
        val timings = ArrayList<WordTiming>(tokens.size)
        var burstWordStart = 0
        var burstStartFrame = 0
        var prevEndMs = trimmedStart

        while (burstWordStart < tokens.size) {
            var burstWordEnd = burstWordStart
            while (burstWordEnd < tokens.lastIndex && snappedGaps[burstWordEnd + 1] == null) {
                burstWordEnd++
            }
            val nextGap = if (burstWordEnd < tokens.lastIndex) snappedGaps[burstWordEnd + 1] else null
            val burstEndFrame = nextGap?.startFrame ?: frameCount

            val burstStartMs = if (burstWordStart == 0) {
                trimmedStart
            } else {
                (trimmedStart + burstStartFrame * FRAME_MS).coerceIn(prevEndMs, trimmedEnd)
            }
            val burstEndMs = if (burstWordEnd == tokens.lastIndex) {
                trimmedEnd
            } else {
                (trimmedStart + burstEndFrame * FRAME_MS).coerceIn(burstStartMs, trimmedEnd)
            }

            val burstStartEnergy = cdf[burstStartFrame.coerceIn(0, frameCount)]
            val burstEndEnergy = cdf[burstEndFrame.coerceIn(0, frameCount)]
            val burstEnergySpan = burstEndEnergy - burstStartEnergy

            var burstSpokenWeight = 0.0
            for (w in burstWordStart..burstWordEnd) {
                burstSpokenWeight += spokenWeights[w]
            }
            burstSpokenWeight = burstSpokenWeight.coerceAtLeast(1.0)

            var localWordStartMs = burstStartMs
            var localCumWeight = 0.0
            for (w in burstWordStart..burstWordEnd) {
                val wordStart = if (w == burstWordStart) burstStartMs else localWordStartMs
                localCumWeight += spokenWeights[w]
                val wordEnd = if (w == burstWordEnd) {
                    burstEndMs
                } else if (burstEnergySpan > 1e-6) {
                    val targetEnergy = burstStartEnergy + (localCumWeight / burstSpokenWeight) * burstEnergySpan
                    val endFramePos = interpolateCdfEndFrame(cdf, targetEnergy, burstStartFrame, burstEndFrame)
                    (trimmedStart + (endFramePos * FRAME_MS).toLong()).coerceIn(wordStart, burstEndMs)
                } else {
                    val frac = localCumWeight / burstSpokenWeight
                    (burstStartMs + ((burstEndMs - burstStartMs) * frac).toLong()).coerceIn(wordStart, burstEndMs)
                }
                timings += WordTiming(startMs = wordStart, endMs = wordEnd)
                localWordStartMs = wordEnd
                prevEndMs = wordEnd
            }

            burstWordStart = burstWordEnd + 1
            burstStartFrame = nextGap?.endFrame ?: frameCount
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

    private fun alignGapsToBoundaries(
        gaps: List<SilentGap>,
        tokens: List<RawToken>,
        boundaryFractions: DoubleArray,
        totalEnergy: Double,
    ): Array<SilentGap?> {
        val gCount = gaps.size
        val bCount = tokens.size - 1
        val result = arrayOfNulls<SilentGap>(tokens.size)
        if (gCount == 0 || bCount <= 0 || totalEnergy <= 1e-9) return result

        val inf = 1e9
        val dp = Array(gCount + 1) { DoubleArray(bCount + 1) { inf } }
        // prevBoundary[i][b] >= 0 means gap (i - 1) was matched to boundary b, coming from prevBoundary[i][b].
        // prevBoundary[i][b] == -1 means gap (i - 1) was skipped at state b.
        val prevBoundary = Array(gCount + 1) { IntArray(bCount + 1) { -1 } }
        dp[0][0] = 0.0

        for (i in 1..gCount) {
            val gap = gaps[i - 1]
            val gapFrac = (gap.energy / totalEnergy).coerceIn(0.0, 1.0)
            val gapMs = (gap.frameCount * FRAME_MS).toDouble()
            val skipCost = 0.08 + 0.16 * (gapMs / 400.0).coerceAtMost(1.0)

            // Option 1: skip this gap.
            for (b in 0..bCount) {
                if (dp[i - 1][b] < inf) {
                    dp[i][b] = dp[i - 1][b] + skipCost
                    prevBoundary[i][b] = -1
                }
            }

            // Option 2: match this gap to boundary b (> previous matched boundary).
            var bestPrevCost = dp[i - 1][0]
            var bestPrevB = 0
            for (b in 1..bCount) {
                val fracDiff = kotlin.math.abs(boundaryFractions[b] - gapFrac)
                if (fracDiff <= 0.35 && bestPrevCost < inf) {
                    val affinity = pauseAffinity(tokens[b - 1].text)
                    val punctReward = affinity * (0.10 + 0.06 * (gapMs / 400.0).coerceAtMost(1.0))
                    val matchCost = (fracDiff * 1.4) - punctReward
                    val candidate = bestPrevCost + matchCost
                    if (candidate < dp[i][b]) {
                        dp[i][b] = candidate
                        prevBoundary[i][b] = bestPrevB
                    }
                }
                if (dp[i - 1][b] < bestPrevCost) {
                    bestPrevCost = dp[i - 1][b]
                    bestPrevB = b
                }
            }
        }

        var bestEndB = 0
        var bestEndCost = dp[gCount][0]
        for (b in 1..bCount) {
            if (dp[gCount][b] < bestEndCost) {
                bestEndCost = dp[gCount][b]
                bestEndB = b
            }
        }

        var currB = bestEndB
        for (i in gCount downTo 1) {
            val prevB = prevBoundary[i][currB]
            if (prevB >= 0 && currB in 1..bCount) {
                result[currB] = gaps[i - 1]
                currB = prevB
            }
        }
        return result
    }

    private fun interpolateCdfEndFrame(
        cdf: DoubleArray,
        targetEnergy: Double,
        startFrame: Int = 0,
        endFrame: Int = cdf.lastIndex,
    ): Double {
        val safeStart = startFrame.coerceIn(0, cdf.lastIndex)
        val safeEnd = endFrame.coerceIn(safeStart, cdf.lastIndex)
        if (targetEnergy <= cdf[safeStart]) return safeStart.toDouble()
        if (targetEnergy >= cdf[safeEnd]) return safeEnd.toDouble()
        for (i in (safeStart + 1)..safeEnd) {
            if (cdf[i] >= targetEnergy) {
                val prev = cdf[i - 1]
                val delta = (cdf[i] - prev).coerceAtLeast(1e-9)
                val frac = ((targetEnergy - prev) / delta).coerceIn(0.0, 1.0)
                return (i - 1) + frac
            }
        }
        return safeEnd.toDouble()
    }

    private fun computeBandPassedFrameRms(
        samples: FloatArray,
        startOffset: Int,
        endOffset: Int,
        frameSamples: Int,
        frameCount: Int,
        sampleRate: Int,
    ): DoubleArray {
        val result = DoubleArray(frameCount)
        if (frameCount <= 0 || frameSamples <= 0 || sampleRate <= 0 || endOffset <= startOffset) {
            return result
        }
        val dt = 1.0 / sampleRate.toDouble()
        val rcHp = 1.0 / (2.0 * kotlin.math.PI * SPEECH_HP_CUTOFF_HZ)
        val alphaHp = rcHp / (rcHp + dt)
        val rcLp = 1.0 / (2.0 * kotlin.math.PI * SPEECH_LP_CUTOFF_HZ)
        val alphaLp = dt / (rcLp + dt)

        var prevX = 0.0
        var hpOut = 0.0
        var lpOut = 0.0

        for (frameIdx in 0 until frameCount) {
            val fStart = startOffset + frameIdx * frameSamples
            val fEnd = (fStart + frameSamples).coerceAtMost(endOffset)
            var sumSq = 0.0
            var count = 0
            for (i in fStart until fEnd) {
                val raw = samples[i]
                val x = if (raw.isFinite()) raw.toDouble() else 0.0
                hpOut = alphaHp * (hpOut + x - prevX)
                prevX = x
                lpOut += alphaLp * (hpOut - lpOut)
                sumSq += lpOut * lpOut
                count++
            }
            result[frameIdx] = sqrt(sumSq / count.coerceAtLeast(1))
        }
        return result
    }

    private fun sampleVadProbability(
        vadProbabilities: FloatArray?,
        vadFrameMs: Long,
        frameIndex: Int,
        frameMs: Long = FRAME_MS,
        offsetMs: Long = 0L,
    ): Double? {
        if (vadProbabilities == null || vadProbabilities.isEmpty() || vadFrameMs <= 0L) {
            return null
        }
        val timeMs = offsetMs.toDouble() + frameIndex * frameMs.toDouble() + frameMs.toDouble() * 0.5
        val pos = (timeMs / vadFrameMs.toDouble()) - 0.5
        val lastIdx = vadProbabilities.lastIndex
        if (pos <= 0.0) {
            return (vadProbabilities[0].takeIf { it.isFinite() } ?: 0f).toDouble().coerceIn(0.0, 1.0)
        }
        if (pos >= lastIdx.toDouble()) {
            return (vadProbabilities[lastIdx].takeIf { it.isFinite() } ?: 0f).toDouble().coerceIn(0.0, 1.0)
        }
        val i0 = pos.toInt().coerceIn(0, lastIdx)
        val i1 = (i0 + 1).coerceAtMost(lastIdx)
        val frac = (pos - i0).coerceIn(0.0, 1.0)
        val v0 = (vadProbabilities[i0].takeIf { it.isFinite() } ?: 0f).toDouble().coerceIn(0.0, 1.0)
        val v1 = (vadProbabilities[i1].takeIf { it.isFinite() } ?: 0f).toDouble().coerceIn(0.0, 1.0)
        return (v0 + (v1 - v0) * frac).coerceIn(0.0, 1.0)
    }

    private fun computeSpeechThreshold(frameRms: DoubleArray): Double {
        val sorted = frameRms.copyOf().apply { sort() }
        val p15 = sorted[((sorted.size - 1) * 15) / 100]
        val p90 = sorted[((sorted.size - 1) * 90) / 100]
        return maxOf(0.010, p15 * 2.0, p90 * 0.07)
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

    private fun spokenWordWeight(token: String): Double {
        val letters = token.filter { it.isLetterOrDigit() }
        val spokenChars = letters.length.coerceAtLeast(1)
        val syllableGroups = countSyllableGroups(letters).coerceAtLeast(1)
        // Blend syllable groups (great for Tagalog/Taglish & English) with character count.
        return (syllableGroups * 1.65) + (spokenChars * 0.42) + BASE_WORD_WEIGHT
    }

    private fun pauseAffinity(token: String): Double {
        val trailing = token.lastOrNull()
        return when (trailing) {
            '.', '?', '!', '…' -> 1.0
            ',', ';', ':' -> 0.65
            ')', '"', '\'' -> {
                when (token.dropLast(1).lastOrNull()) {
                    '.', '?', '!', '…' -> 1.0
                    ',', ';', ':' -> 0.65
                    else -> 0.0
                }
            }
            else -> 0.0
        }
    }

    private fun wordWeight(token: String): Double {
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
        return spokenWordWeight(token) + pauseBonus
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
