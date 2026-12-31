package com.voicepad.app.speech

import kotlin.math.sqrt

/**
 * Pure-Kotlin energy-based Voice Activity Detector (VAD) that segments a live
 * 16 kHz mono PCM stream into draft snapshots for real-time captions and
 * committed utterances aligned to the recorded audio timeline.
 */
class LiveSpeechSegmenter(
    private val sampleRateHz: Int = 16_000,
    private val preRollMs: Long = 250L,
    private val minSpeechToCommitMs: Long = 700L,
    private val minSpeechToFlushMs: Long = 350L,
    private val silenceEndpointMs: Long = 650L,
    private val draftIntervalMs: Long = 2_400L,
    private val maxUtteranceMs: Long = 10_000L,
) {
    sealed interface SegmenterEvent {
        data class DraftSnapshot(
            val startMs: Long,
            val endMs: Long,
            val samples: FloatArray,
        ) : SegmenterEvent

        data class CommittedUtterance(
            val startMs: Long,
            val endMs: Long,
            val samples: FloatArray,
        ) : SegmenterEvent
    }

    private val preRollCapacity = ((sampleRateHz.toLong() * preRollMs) / 1_000L).toInt().coerceAtLeast(1)
    private val minCommitSamples = ((sampleRateHz.toLong() * minSpeechToCommitMs) / 1_000L).toInt().coerceAtLeast(1)
    private val minFlushSamples = ((sampleRateHz.toLong() * minSpeechToFlushMs) / 1_000L).toInt().coerceAtLeast(1)
    private val silenceEndpointSamples = ((sampleRateHz.toLong() * silenceEndpointMs) / 1_000L).toInt().coerceAtLeast(1)
    private val draftIntervalSamples = ((sampleRateHz.toLong() * draftIntervalMs) / 1_000L).toInt().coerceAtLeast(1)
    private val maxUtteranceSamples = ((sampleRateHz.toLong() * maxUtteranceMs) / 1_000L).toInt().coerceAtLeast(1)
    private val splitSearchTailSamples = ((sampleRateHz.toLong() * 1_500L) / 1_000L)
        .toInt()
        .coerceIn(1, maxUtteranceSamples / 2)

    private var preRollRing = FloatArray(preRollCapacity)
    private var preRollWritePos = 0
    private var preRollSize = 0

    private var utteranceBuffer = FloatArray(maxUtteranceSamples + sampleRateHz)
    private var utteranceSize = 0
    private var utteranceStartSample = 0L
    private var isSpeaking = false
    private var trailingSilenceSamples = 0
    private var activeSpeechSamples = 0
    private var lastDraftEmitSampleCount = 0

    private var noiseFloor = INITIAL_NOISE_FLOOR
    private var sessionSamplesRecorded = 0L

    fun feed(samples16k: FloatArray): List<SegmenterEvent> {
        if (samples16k.isEmpty()) return emptyList()
        val events = mutableListOf<SegmenterEvent>()

        var offset = 0
        val frameSize = ((sampleRateHz.toLong() * FRAME_MS) / 1_000L).toInt().coerceAtLeast(1)
        while (offset < samples16k.size) {
            val end = (offset + frameSize).coerceAtMost(samples16k.size)
            val len = end - offset
            val rms = computeRms(samples16k, offset, end)
            val speechThreshold = maxOf(MIN_SPEECH_THRESHOLD, noiseFloor * NOISE_MULTIPLIER)
            val isSpeechFrame = rms >= speechThreshold
            val frameStartSample = sessionSamplesRecorded
            sessionSamplesRecorded += len

            if (!isSpeaking) {
                if (isSpeechFrame) {
                    isSpeaking = true
                    utteranceSize = 0
                    trailingSilenceSamples = 0
                    activeSpeechSamples = len
                    lastDraftEmitSampleCount = 0

                    val preRollLen = preRollSize
                    utteranceStartSample = (frameStartSample - preRollLen).coerceAtLeast(0L)
                    copyPreRollIntoUtterance()
                    clearPreRoll()
                    appendToUtterance(samples16k, offset, len)
                } else {
                    updateNoiseFloor(rms)
                    appendPreRoll(samples16k, offset, len)
                }
            } else {
                appendToUtterance(samples16k, offset, len)
                if (isSpeechFrame) {
                    trailingSilenceSamples = 0
                    activeSpeechSamples += len
                } else {
                    trailingSilenceSamples += len
                    updateNoiseFloor(rms)
                }

                val hasNaturalPause = trailingSilenceSamples >= silenceEndpointSamples
                if (hasNaturalPause) {
                    if (activeSpeechSamples >= minCommitSamples) {
                        val trimmedSize = (utteranceSize - trailingSilenceSamples / 2)
                            .coerceAtLeast(minCommitSamples.coerceAtMost(utteranceSize))
                        val samples = utteranceBuffer.copyOfRange(0, trimmedSize)
                        val startMs = samplesToMs(utteranceStartSample)
                        val endMs = samplesToMs(utteranceStartSample + trimmedSize)
                        events += SegmenterEvent.CommittedUtterance(
                            startMs = startMs,
                            endMs = maxOf(startMs + 1L, endMs),
                            samples = samples,
                        )
                    }
                    resetUtteranceState()
                } else if (utteranceSize >= maxUtteranceSamples) {
                    val splitAt = findQuietestSplitIndex(utteranceBuffer, utteranceSize)
                    val chunkSamples = utteranceBuffer.copyOfRange(0, splitAt)
                    val startMs = samplesToMs(utteranceStartSample)
                    val endMs = samplesToMs(utteranceStartSample + splitAt)
                    events += SegmenterEvent.CommittedUtterance(
                        startMs = startMs,
                        endMs = maxOf(startMs + 1L, endMs),
                        samples = chunkSamples,
                    )
                    // Carry over the remainder into the next utterance seamlessly.
                    val remainderLen = utteranceSize - splitAt
                    if (remainderLen > 0) {
                        System.arraycopy(utteranceBuffer, splitAt, utteranceBuffer, 0, remainderLen)
                        utteranceSize = remainderLen
                        utteranceStartSample += splitAt
                        trailingSilenceSamples = 0
                        activeSpeechSamples = remainderLen
                        lastDraftEmitSampleCount = 0
                    } else {
                        resetUtteranceState()
                    }
                } else if (
                    activeSpeechSamples >= minCommitSamples &&
                    (utteranceSize - lastDraftEmitSampleCount) >= draftIntervalSamples
                ) {
                    lastDraftEmitSampleCount = utteranceSize
                    val snapshot = utteranceBuffer.copyOfRange(0, utteranceSize)
                    val startMs = samplesToMs(utteranceStartSample)
                    val endMs = samplesToMs(utteranceStartSample + utteranceSize)
                    events += SegmenterEvent.DraftSnapshot(
                        startMs = startMs,
                        endMs = maxOf(startMs + 1L, endMs),
                        samples = snapshot,
                    )
                }
            }

            offset = end
        }
        return events
    }

    /**
     * Flushes any in-progress utterance (e.g. on Pause or Stop & Save) if it
     * contains at least [minSpeechToFlushMs] of active speech.
     */
    fun flush(): SegmenterEvent.CommittedUtterance? {
        if (!isSpeaking || activeSpeechSamples < minFlushSamples || utteranceSize <= 0) {
            resetUtteranceState()
            clearPreRoll()
            return null
        }
        val samples = utteranceBuffer.copyOfRange(0, utteranceSize)
        val startMs = samplesToMs(utteranceStartSample)
        val endMs = samplesToMs(utteranceStartSample + utteranceSize)
        resetUtteranceState()
        clearPreRoll()
        return SegmenterEvent.CommittedUtterance(
            startMs = startMs,
            endMs = maxOf(startMs + 1L, endMs),
            samples = samples,
        )
    }

    fun reset() {
        resetUtteranceState()
        clearPreRoll()
        noiseFloor = INITIAL_NOISE_FLOOR
        sessionSamplesRecorded = 0L
    }

    private fun resetUtteranceState() {
        isSpeaking = false
        utteranceSize = 0
        trailingSilenceSamples = 0
        activeSpeechSamples = 0
        lastDraftEmitSampleCount = 0
    }

    private fun updateNoiseFloor(rms: Float) {
        val clampedRms = rms.coerceIn(MIN_NOISE_FLOOR, MAX_NOISE_FLOOR)
        noiseFloor = noiseFloor * 0.96f + clampedRms * 0.04f
    }

    private fun appendPreRoll(src: FloatArray, offset: Int, len: Int) {
        for (i in 0 until len) {
            preRollRing[preRollWritePos] = src[offset + i]
            preRollWritePos = (preRollWritePos + 1) % preRollCapacity
            if (preRollSize < preRollCapacity) {
                preRollSize++
            }
        }
    }

    private fun copyPreRollIntoUtterance() {
        if (preRollSize == 0) return
        ensureUtteranceCapacity(preRollSize)
        val startPos = (preRollWritePos - preRollSize + preRollCapacity) % preRollCapacity
        for (i in 0 until preRollSize) {
            utteranceBuffer[utteranceSize++] = preRollRing[(startPos + i) % preRollCapacity]
        }
    }

    private fun clearPreRoll() {
        preRollWritePos = 0
        preRollSize = 0
    }

    private fun appendToUtterance(src: FloatArray, offset: Int, len: Int) {
        ensureUtteranceCapacity(len)
        System.arraycopy(src, offset, utteranceBuffer, utteranceSize, len)
        utteranceSize += len
    }

    private fun ensureUtteranceCapacity(additional: Int) {
        val required = utteranceSize + additional
        if (required <= utteranceBuffer.size) return
        val newCap = maxOf(required, utteranceBuffer.size * 2)
        utteranceBuffer = utteranceBuffer.copyOf(newCap)
    }

    private fun findQuietestSplitIndex(buffer: FloatArray, size: Int): Int {
        val windowSamples = ((sampleRateHz.toLong() * 120L) / 1_000L).toInt().coerceAtLeast(1)
        val hopSamples = ((sampleRateHz.toLong() * 20L) / 1_000L).toInt().coerceAtLeast(1)
        val searchStart = (size - splitSearchTailSamples).coerceAtLeast(size / 2)
        val lastWindowStart = (size - windowSamples).coerceAtLeast(searchStart)

        var bestStart = size
        var bestRms = Float.POSITIVE_INFINITY
        var pos = searchStart
        while (pos <= lastWindowStart) {
            val end = (pos + windowSamples).coerceAtMost(size)
            val rms = computeRms(buffer, pos, end)
            if (rms < bestRms) {
                bestRms = rms
                bestStart = pos + (end - pos) / 2
            }
            pos += hopSamples
        }
        return bestStart.coerceIn(1, size)
    }

    private fun computeRms(samples: FloatArray, start: Int, end: Int): Float {
        var sumSq = 0.0
        for (i in start until end) {
            val s = samples[i]
            if (s.isFinite()) {
                val d = s.toDouble()
                sumSq += d * d
            }
        }
        return sqrt(sumSq / (end - start).coerceAtLeast(1)).toFloat()
    }

    private fun samplesToMs(sampleCount: Long): Long =
        (sampleCount * 1_000L) / sampleRateHz.coerceAtLeast(1)

    companion object {
        private const val FRAME_MS = 20L
        private const val INITIAL_NOISE_FLOOR = 0.008f
        private const val MIN_NOISE_FLOOR = 0.003f
        private const val MAX_NOISE_FLOOR = 0.04f
        private const val MIN_SPEECH_THRESHOLD = 0.015f
        private const val NOISE_MULTIPLIER = 2.6f
    }
}
