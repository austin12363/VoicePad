package com.voicepad.app.util

import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.data.db.WordTiming
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordTimingEstimatorTest {

    @Test
    fun blankTextProducesEmptyListAndMinusOneActiveIndex() {
        assertTrue(WordTimingEstimator.estimateWords("", 0L, 1_000L).isEmpty())
        assertTrue(WordTimingEstimator.estimateWords("   \n ", 0L, 1_000L).isEmpty())
        assertEquals(-1, WordTimingEstimator.activeWordIndex(emptyList(), 500L))
    }

    @Test
    fun wordIndicesMatchOriginalSubstringAndTimestampsAreContiguous() {
        val text = "Magandang umaga, let's review yung notes!"
        val words = WordTimingEstimator.estimateWords(text, startMs = 1_000L, endMs = 6_000L)

        assertEquals(6, words.size)
        assertEquals(1_000L, words.first().startMs)
        assertEquals(6_000L, words.last().endMs)

        words.forEachIndexed { idx, word ->
            assertEquals(word.text, text.substring(word.startIndex, word.endIndex))
            assertTrue(word.endMs >= word.startMs)
            if (idx > 0) {
                assertEquals(words[idx - 1].endMs, word.startMs)
            }
        }
    }

    @Test
    fun punctuationAddsLongerDurationWeight() {
        val words = WordTimingEstimator.estimateWords("no. yes no", startMs = 0L, endMs = 3_000L)
        assertEquals(3, words.size)
        val punctuatedDuration = words[0].endMs - words[0].startMs
        val plainDuration = words[2].endMs - words[2].startMs
        assertTrue("Expected punctuated word to receive longer span", punctuatedDuration > plainDuration)
    }

    @Test
    fun activeWordIndexProgressesMonotonicallyAndHandlesZeroDuration() {
        val words = WordTimingEstimator.estimateWords("one two three", startMs = 2_000L, endMs = 5_000L)
        assertEquals(-1, WordTimingEstimator.activeWordIndex(words, 1_999L))
        assertEquals(0, WordTimingEstimator.activeWordIndex(words, 2_000L))
        assertEquals(words.lastIndex, WordTimingEstimator.activeWordIndex(words, 5_000L))
        assertEquals(words.lastIndex, WordTimingEstimator.activeWordIndex(words, 9_000L))

        val zeroWords = WordTimingEstimator.estimateWords("hi there", startMs = 500L, endMs = 500L)
        assertEquals(2, zeroWords.size)
        assertEquals(500L, zeroWords[0].startMs)
        assertEquals(500L, zeroWords[1].endMs)
    }

    @Test
    fun trimSpeechBoundsTightensLeadingAndTrailingSilence() {
        val sampleRate = 16_000
        // 3s clip: 1s silence, 1s speech burst, 1s silence
        val samples = FloatArray(sampleRate * 3)
        for (i in sampleRate until sampleRate * 2) {
            samples[i] = (0.35 * sin(2.0 * PI * 300.0 * i / sampleRate)).toFloat()
        }
        val (trimmedStart, trimmedEnd) = WordTimingEstimator.trimSpeechBounds(
            samples16k = samples,
            chunkStartMs = 0L,
            chunkEndMs = 3_000L,
            sampleRate = sampleRate,
        )
        assertTrue("Expected trimmedStart near 920ms, got $trimmedStart", trimmedStart in 800L..1_050L)
        assertTrue("Expected trimmedEnd near 2080ms, got $trimmedEnd", trimmedEnd in 1_950L..2_200L)
    }

    @Test
    fun alignWordsWithAudioTracksSpeechBurstsAcrossMidSentencePause() {
        val sampleRate = 16_000
        // 4s clip: burst 1 (0.5..1.5s), silence (1.5..2.5s), burst 2 (2.5..3.5s)
        val samples = FloatArray(sampleRate * 4)
        for (i in (sampleRate * 0.5).toInt() until (sampleRate * 1.5).toInt()) {
            samples[i] = (0.35 * sin(2.0 * PI * 280.0 * i / sampleRate)).toFloat()
        }
        for (i in (sampleRate * 2.5).toInt() until (sampleRate * 3.5).toInt()) {
            samples[i] = (0.35 * sin(2.0 * PI * 320.0 * i / sampleRate)).toFloat()
        }

        val aligned = WordTimingEstimator.alignWordsWithAudio(
            segmentText = "alpha beta gamma delta",
            samples16k = samples,
            chunkStartMs = 0L,
            chunkEndMs = 4_000L,
            sampleRate = sampleRate,
        )
        assertEquals(4, aligned.wordTimings.size)
        assertTrue(aligned.trimmedStartMs >= 350L)
        assertTrue(aligned.trimmedEndMs <= 3_650L)
        // Burst 2 starts at 2.5s, so "gamma" should land near or after the pause rather than linearly at ~2.0s.
        assertTrue(
            "Expected third word to start after/near silence, got ${aligned.wordTimings[2].startMs}",
            aligned.wordTimings[2].startMs >= 2_200L,
        )
        val timedWords = WordTimingEstimator.resolveTimedWords(
            TranscriptSegment(
                startMs = aligned.trimmedStartMs,
                endMs = aligned.trimmedEndMs,
                text = "alpha beta gamma delta",
                wordTimings = aligned.wordTimings,
            ),
        )
        assertEquals(1, WordTimingEstimator.activeWordIndex(timedWords, 2_000L))
        assertEquals(2, WordTimingEstimator.activeWordIndex(timedWords, 2_550L))
    }

    @Test
    fun resolveTimedWordsUsesStoredTimingsWhenCountMatchesElseFallsBack() {
        val stored = TranscriptSegment(
            startMs = 0L,
            endMs = 2_000L,
            text = "Hello world",
            wordTimings = listOf(WordTiming(120L, 650L), WordTiming(1_100L, 1_900L)),
        )
        val resolved = WordTimingEstimator.resolveTimedWords(stored)
        assertEquals(120L, resolved[0].startMs)
        assertEquals(1_100L, resolved[1].startMs)

        val mismatched = stored.copy(wordTimings = listOf(WordTiming(120L, 650L)))
        val fallback = WordTimingEstimator.resolveTimedWords(mismatched)
        assertEquals(0L, fallback[0].startMs)
        assertEquals(2_000L, fallback[1].endMs)
    }

    @Test
    fun alignWordsWithAudioSnapsPunctuationPauseDespiteRateChange() {
        val sampleRate = 16_000
        // Fast burst 1 (0.2s..0.9s), 0.5s silence, slower burst 2 (1.4s..3.2s).
        val samples = FloatArray(sampleRate * 4)
        for (i in (sampleRate * 0.2).toInt() until (sampleRate * 0.9).toInt()) {
            samples[i] = (0.30 * sin(2.0 * PI * 260.0 * i / sampleRate)).toFloat()
        }
        for (i in (sampleRate * 1.4).toInt() until (sampleRate * 3.2).toInt()) {
            samples[i] = (0.30 * sin(2.0 * PI * 310.0 * i / sampleRate)).toFloat()
        }

        val aligned = WordTimingEstimator.alignWordsWithAudio(
            segmentText = "fast one. slow second third",
            samples16k = samples,
            chunkStartMs = 0L,
            chunkEndMs = 4_000L,
            sampleRate = sampleRate,
        )
        assertEquals(5, aligned.wordTimings.size)
        // "one." must end near the 0.9s silence boundary rather than spilling into burst 2.
        assertTrue(
            "Expected 'one.' to end near 900ms, got ${aligned.wordTimings[1].endMs}",
            aligned.wordTimings[1].endMs in 850L..960L,
        )
        // "slow" must start at the 1.4s burst 2 onset.
        assertTrue(
            "Expected 'slow' to start near 1400ms, got ${aligned.wordTimings[2].startMs}",
            aligned.wordTimings[2].startMs in 1_340L..1_460L,
        )
    }

    @Test
    fun alignWordsWithAudioResistsLoudnessSpikesAcrossWords() {
        val sampleRate = 16_000
        // Burst 1 very loud (0.85) 0.2..1.2s, silence 1.2..1.5s, Burst 2 soft (0.12) 1.5..2.5s.
        val samples = FloatArray(sampleRate * 3)
        for (i in (sampleRate * 0.2).toInt() until (sampleRate * 1.2).toInt()) {
            samples[i] = (0.85 * sin(2.0 * PI * 240.0 * i / sampleRate)).toFloat()
        }
        for (i in (sampleRate * 1.5).toInt() until (sampleRate * 2.5).toInt()) {
            samples[i] = (0.12 * sin(2.0 * PI * 300.0 * i / sampleRate)).toFloat()
        }

        val aligned = WordTimingEstimator.alignWordsWithAudio(
            segmentText = "loud soft",
            samples16k = samples,
            chunkStartMs = 0L,
            chunkEndMs = 3_000L,
            sampleRate = sampleRate,
        )
        assertEquals(2, aligned.wordTimings.size)
        assertTrue(
            "Expected 'loud' to end near 1200ms, got ${aligned.wordTimings[0].endMs}",
            aligned.wordTimings[0].endMs in 1_140L..1_260L,
        )
        assertTrue(
            "Expected 'soft' to start near 1500ms, got ${aligned.wordTimings[1].startMs}",
            aligned.wordTimings[1].startMs in 1_440L..1_560L,
        )
    }

    @Test
    fun trimSpeechBoundsRejectsLowFrequency60HzHumDuringSilence() {
        val sampleRate = 16_000
        // 3s clip with constant 60Hz hum (amp 0.20) everywhere and speech-band 600Hz burst at 1.0..2.0s.
        val samples = FloatArray(sampleRate * 3) { i ->
            val hum = 0.20 * sin(2.0 * PI * 60.0 * i / sampleRate)
            val speech = if (i in sampleRate until sampleRate * 2) {
                0.35 * sin(2.0 * PI * 600.0 * i / sampleRate)
            } else {
                0.0
            }
            (hum + speech).toFloat()
        }

        val (trimmedStart, trimmedEnd) = WordTimingEstimator.trimSpeechBounds(
            samples16k = samples,
            chunkStartMs = 0L,
            chunkEndMs = 3_000L,
            sampleRate = sampleRate,
        )
        assertTrue("Expected trimmedStart near 950ms despite 60Hz hum, got $trimmedStart", trimmedStart in 850L..1_050L)
        assertTrue("Expected trimmedEnd near 2050ms despite 60Hz hum, got $trimmedEnd", trimmedEnd in 1_950L..2_150L)
    }

    @Test
    fun alignWordsWithAudioNeuralVadIgnoresConstantNoiseDuringMidSentencePause() {
        val sampleRate = 16_000
        val vadFrameMs = 32L
        val totalMs = 3_200L
        val totalSamples = ((totalMs * sampleRate) / 1000L).toInt()
        // Constant speech-band noise (amp 0.14) across entire clip so energy alone cannot tell pause from speech.
        val samples = FloatArray(totalSamples) { i ->
            (0.14 * sin(2.0 * PI * 520.0 * i / sampleRate)).toFloat()
        }
        val frameCount = (totalMs / vadFrameMs).toInt()
        val vadProbs = FloatArray(frameCount) { 0.05f }
        // Burst 1: 0.32s..1.28s (frames 10..40)
        for (f in 10 until 40) vadProbs[f] = 0.92f
        // Mid-sentence pause: 1.28s..1.92s (frames 40..60) -> VAD low despite noise
        // Burst 2: 1.92s..2.88s (frames 60..90)
        for (f in 60 until 90) vadProbs[f] = 0.90f

        val aligned = WordTimingEstimator.alignWordsWithAudio(
            segmentText = "first second",
            samples16k = samples,
            chunkStartMs = 0L,
            chunkEndMs = totalMs,
            sampleRate = sampleRate,
            vadProbabilities = vadProbs,
            vadFrameMs = vadFrameMs,
        )
        assertEquals(2, aligned.wordTimings.size)
        assertTrue(
            "Expected trimmedStart near 285ms from neural VAD, got ${aligned.trimmedStartMs}",
            aligned.trimmedStartMs in 220L..360L,
        )
        assertTrue(
            "Expected 'first' to end near 1280ms pause onset, got ${aligned.wordTimings[0].endMs}",
            aligned.wordTimings[0].endMs in 1_180L..1_360L,
        )
        assertTrue(
            "Expected 'second' to start near 1920ms burst onset, got ${aligned.wordTimings[1].startMs}",
            aligned.wordTimings[1].startMs in 1_820L..2_000L,
        )
        assertTrue(
            "Expected trimmedEnd near 2915ms from neural VAD, got ${aligned.trimmedEndMs}",
            aligned.trimmedEndMs in 2_820L..3_000L,
        )
    }
}
