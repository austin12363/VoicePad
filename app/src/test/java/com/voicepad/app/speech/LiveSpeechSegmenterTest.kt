package com.voicepad.app.speech

import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveSpeechSegmenterTest {

    private val sampleRate = 16_000

    @Test
    fun emitsDraftAndCommitsUtteranceWithPreRollAndAccurateTimestamps() {
        val segmenter = LiveSpeechSegmenter(sampleRateHz = sampleRate)

        val leadingSilence = FloatArray(1_000 * sampleRate / 1_000)
        val speech = sineWave(durationMs = 3_200L, amplitude = 0.35f)
        val trailingSilence = FloatArray(900 * sampleRate / 1_000)

        val events = mutableListOf<LiveSpeechSegmenter.SegmenterEvent>()
        events += segmenter.feed(leadingSilence)
        events += segmenter.feed(speech)
        events += segmenter.feed(trailingSilence)

        val drafts = events.filterIsInstance<LiveSpeechSegmenter.SegmenterEvent.DraftSnapshot>()
        val committed = events.filterIsInstance<LiveSpeechSegmenter.SegmenterEvent.CommittedUtterance>()

        assertTrue("Expected at least one draft snapshot during 3.2s speech", drafts.isNotEmpty())
        assertEquals(1, committed.size)

        val utterance = committed[0]
        // Leading 1000ms silence minus 250ms pre-roll starts near 750ms.
        assertTrue("Expected startMs near 750ms, got ${utterance.startMs}ms", utterance.startMs in 650L..850L)
        assertTrue("Expected endMs after 4000ms, got ${utterance.endMs}ms", utterance.endMs >= 4_100L)
    }

    @Test
    fun splitsContinuousSpeechAtMaxUtteranceDuration() {
        val segmenter = LiveSpeechSegmenter(sampleRateHz = sampleRate, maxUtteranceMs = 5_000L)
        val longSpeech = sineWave(durationMs = 6_200L, amplitude = 0.4f)

        val events = segmenter.feed(longSpeech)
        val committed = events.filterIsInstance<LiveSpeechSegmenter.SegmenterEvent.CommittedUtterance>()
        assertEquals(1, committed.size)
        assertTrue(committed[0].endMs - committed[0].startMs <= 5_000L)
    }

    @Test
    fun flushReturnsTrailingSpeechAndIgnoresVeryShortBursts() {
        val segmenter = LiveSpeechSegmenter(sampleRateHz = sampleRate)
        segmenter.feed(sineWave(durationMs = 500L, amplitude = 0.3f))
        val flushed = segmenter.flush()
        assertNotNull(flushed)
        assertTrue(flushed!!.samples.isNotEmpty())

        // Very short noise (< minSpeechToFlushMs = 350ms) should be ignored.
        segmenter.feed(sineWave(durationMs = 120L, amplitude = 0.3f))
        assertNull(segmenter.flush())
    }

    @Test
    fun hallucinationFilterDetectsNonSpeechMarkers() {
        assertTrue(WhisperEngine.isLikelyHallucination(""))
        assertTrue(WhisperEngine.isLikelyHallucination("[BLANK_AUDIO]"))
        assertTrue(WhisperEngine.isLikelyHallucination("(music)"))
        assertTrue(WhisperEngine.isLikelyHallucination("..."))
        assertTrue(!WhisperEngine.isLikelyHallucination("Kumusta, let's start."))
    }

    private fun sineWave(durationMs: Long, amplitude: Float): FloatArray {
        val n = ((sampleRate.toLong() * durationMs) / 1_000L).toInt()
        return FloatArray(n) { i ->
            (amplitude * sin(2.0 * PI * 300.0 * i / sampleRate)).toFloat()
        }
    }
}
