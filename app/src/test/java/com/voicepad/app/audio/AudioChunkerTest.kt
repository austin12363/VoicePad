package com.voicepad.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class AudioChunkerTest {

    private val sampleRate = 16_000
    private val maxChunkSamples = 30 * sampleRate

    @Test
    fun emptyInputReturnsEmptyList() {
        assertTrue(AudioChunker.chunkForWhisper(FloatArray(0)).isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonPositiveSampleRateThrows() {
        AudioChunker.chunkForWhisper(FloatArray(100), sampleRate = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonPositiveMaxChunkSecondsThrows() {
        AudioChunker.chunkForWhisper(FloatArray(100), maxChunkSeconds = 0)
    }

    @Test
    fun shortAudioReturnsSingleChunk() {
        val samples = FloatArray(10 * sampleRate) { 0.2f }
        val chunks = AudioChunker.chunkForWhisper(samples, sampleRate, maxChunkSeconds = 30)

        assertEquals(1, chunks.size)
        assertEquals(0, chunks[0].index)
        assertEquals(0L, chunks[0].startMs)
        assertEquals(10_000L, chunks[0].endMs)
        assertEquals(samples.size, chunks[0].samples.size)
    }

    @Test
    fun exactMaxDurationReturnsSingleChunk() {
        val samples = FloatArray(maxChunkSamples) { 0.1f }
        val chunks = AudioChunker.chunkForWhisper(samples, sampleRate, maxChunkSeconds = 30)

        assertEquals(1, chunks.size)
        assertEquals(0L, chunks[0].startMs)
        assertEquals(30_000L, chunks[0].endMs)
    }

    @Test
    fun splitsNearSilentValleysWithContiguousTimestamps() {
        val totalSeconds = 75
        val totalSamples = totalSeconds * sampleRate
        val audio = FloatArray(totalSamples) { i ->
            (0.6 * sin(2.0 * PI * 440.0 * i / sampleRate)).toFloat()
        }

        // Insert 400 ms silent valleys at 26.5s and 54.5s (center of each valley).
        val firstValleyCenterMs = 26_500L
        val secondValleyCenterMs = 54_500L
        zeroOutWindow(audio, startMs = 26_300L, endMs = 26_700L)
        zeroOutWindow(audio, startMs = 54_300L, endMs = 54_700L)

        val chunks = AudioChunker.chunkForWhisper(audio, sampleRate, maxChunkSeconds = 30)

        assertEquals(3, chunks.size)
        assertContiguousAndBounded(chunks, totalSamples)

        assertTrue(
            "Expected first split near ${firstValleyCenterMs}ms, got ${chunks[0].endMs}ms",
            abs(chunks[0].endMs - firstValleyCenterMs) <= 250L,
        )
        assertTrue(
            "Expected second split near ${secondValleyCenterMs}ms, got ${chunks[1].endMs}ms",
            abs(chunks[1].endMs - secondValleyCenterMs) <= 250L,
        )
    }

    @Test
    fun continuousLoudToneSplitsSafelyWithinLimit() {
        val totalSamples = 75 * sampleRate
        val audio = FloatArray(totalSamples) { i ->
            (0.8 * sin(2.0 * PI * 300.0 * i / sampleRate)).toFloat()
        }

        val chunks = AudioChunker.chunkForWhisper(audio, sampleRate, maxChunkSeconds = 30)

        assertTrue("Expected >= 3 chunks for 75s audio", chunks.size >= 3)
        assertContiguousAndBounded(chunks, totalSamples)
    }

    @Test
    fun chunkByUtterances_splitsAtNaturalPauseAndCoversAllSamples() {
        val totalSeconds = 24
        val totalSamples = totalSeconds * sampleRate
        val audio = FloatArray(totalSamples) { i ->
            (0.5 * sin(2.0 * PI * 320.0 * i / sampleRate)).toFloat()
        }
        zeroOutWindow(audio, startMs = 5_000L, endMs = 5_600L)
        zeroOutWindow(audio, startMs = 11_200L, endMs = 11_800L)
        zeroOutWindow(audio, startMs = 17_400L, endMs = 18_000L)

        val chunks = AudioChunker.chunkByUtterances(audio, sampleRate)
        assertTrue("Expected at least 3 utterance chunks, got ${chunks.size}", chunks.size >= 3)
        assertContiguousAndBounded(chunks, totalSamples, maxSamplesOverride = 15 * sampleRate)
        assertTrue(
            "Expected first split near 5.3s pause, got ${chunks[0].endMs}ms",
            chunks[0].endMs in 4_900L..5_700L,
        )
    }

    @Test
    fun chunkByUtterances_respectsMaxDurationOnContinuousAudio() {
        val totalSamples = 40 * sampleRate
        val audio = FloatArray(totalSamples) { i ->
            (0.7 * sin(2.0 * PI * 280.0 * i / sampleRate)).toFloat()
        }

        val chunks = AudioChunker.chunkByUtterances(audio, sampleRate, maxChunkSeconds = 12.0f)
        assertTrue("Expected >= 4 chunks for 40s continuous audio", chunks.size >= 4)
        assertContiguousAndBounded(chunks, totalSamples, maxSamplesOverride = 12 * sampleRate)
    }

    private fun zeroOutWindow(samples: FloatArray, startMs: Long, endMs: Long) {
        val start = ((startMs * sampleRate) / 1000L).toInt()
        val end = ((endMs * sampleRate) / 1000L).toInt().coerceAtMost(samples.size)
        for (i in start until end) {
            samples[i] = 0f
        }
    }

    private fun assertContiguousAndBounded(
        chunks: List<AudioChunk>,
        totalSamples: Int,
        maxSamplesOverride: Int = maxChunkSamples,
    ) {
        var totalCovered = 0
        for (i in chunks.indices) {
            val chunk = chunks[i]
            assertEquals(i, chunk.index)
            assertTrue("Chunk $i must be non-empty", chunk.samples.isNotEmpty())
            assertTrue(
                "Chunk $i exceeded max samples: ${chunk.samples.size} > $maxSamplesOverride",
                chunk.samples.size <= maxSamplesOverride,
            )
            if (i == 0) {
                assertEquals(0L, chunk.startMs)
            } else {
                assertEquals(
                    "Gap/overlap between chunk ${i - 1} and $i",
                    chunks[i - 1].endMs,
                    chunk.startMs,
                )
            }
            assertTrue("Chunk $i endMs must exceed startMs", chunk.endMs > chunk.startMs)
            totalCovered += chunk.samples.size
        }
        assertEquals(totalSamples, totalCovered)
        assertEquals((totalSamples.toLong() * 1000L) / sampleRate, chunks.last().endMs)
    }

    @Test
    fun chunkByNeuralVadSplitsPhrasesDropsOuterSilenceAndSlicesVadCurve() {
        val sampleRate = 16_000
        val vadFrameMs = 32L
        // 8 seconds = 250 frames of 32ms
        val totalFrames = 250
        val samples = FloatArray((totalFrames * vadFrameMs * sampleRate / 1000L).toInt()) { i ->
            (0.25 * kotlin.math.sin(2.0 * kotlin.math.PI * 300.0 * i / sampleRate)).toFloat()
        }
        val probs = FloatArray(totalFrames) { 0.05f }
        // Phrase 1: frames 30..90 (~0.96s .. 2.88s, duration ~1.92s)
        for (f in 30 until 90) probs[f] = 0.90f
        // Brief consonant dip inside Phrase 1: frames 55..56 (64ms < 120ms bridge)
        probs[55] = 0.10f
        probs[56] = 0.10f
        // Phrase 2: frames 120..190 (~3.84s .. 6.08s, gap ~0.96s >= pauseMs 350ms)
        for (f in 120 until 190) probs[f] = 0.88f

        val chunks = AudioChunker.chunkByNeuralVad(
            samples16k = samples,
            vadProbabilities = probs,
            vadFrameMs = vadFrameMs,
            sampleRate = sampleRate,
            minChunkSeconds = 1.5f,
            targetChunkSeconds = 8.0f,
            maxChunkSeconds = 15.0f,
            pauseMs = 350L,
        )

        assertEquals(2, chunks.size)
        // Outer leading silence before ~960ms should be dropped (with 100ms pad -> ~860ms)
        assertTrue("Expected first chunk start near 860ms, got ${chunks[0].startMs}", chunks[0].startMs in 800L..960L)
        assertTrue("Expected first chunk end near 2980ms, got ${chunks[0].endMs}", chunks[0].endMs in 2_880L..3_100L)
        // Second chunk should start near 3740ms and drop trailing silence after ~6080ms
        assertTrue("Expected second chunk start near 3740ms, got ${chunks[1].startMs}", chunks[1].startMs in 3_640L..3_840L)
        assertTrue("Expected second chunk end near 6180ms, got ${chunks[1].endMs}", chunks[1].endMs in 6_080L..6_300L)
        // Each chunk should carry a non-empty sliced VAD curve matching its duration
        chunks.forEachIndexed { idx, chunk ->
            assertEquals(idx, chunk.index)
            val vad = chunk.vadProbabilities
            assertTrue("Expected non-null VAD slice for chunk $idx", vad != null && vad.isNotEmpty())
            assertEquals(vadFrameMs, chunk.vadFrameMs)
            val durationMs = chunk.endMs - chunk.startMs
            val sliceCoverageMs = vad!!.size * vadFrameMs
            assertTrue(
                "Expected VAD slice ($sliceCoverageMs ms) to cover chunk ($durationMs ms)",
                sliceCoverageMs >= durationMs - vadFrameMs,
            )
        }
    }

    @Test
    fun chunkByNeuralVadSplitsLongUnbrokenSpanWithinMaxDuration() {
        val sampleRate = 16_000
        val vadFrameMs = 32L
        // 12 seconds unbroken speech (375 frames), maxChunkSeconds = 5.0s
        val totalFrames = 375
        val samples = FloatArray((totalFrames * vadFrameMs * sampleRate / 1000L).toInt()) { i ->
            (0.30 * kotlin.math.sin(2.0 * kotlin.math.PI * 320.0 * i / sampleRate)).toFloat()
        }
        val probs = FloatArray(totalFrames) { 0.92f }
        // Place low-probability valleys near ~4s (frame 125) and ~8s (frame 250)
        probs[125] = 0.30f
        probs[250] = 0.30f

        val chunks = AudioChunker.chunkByNeuralVad(
            samples16k = samples,
            vadProbabilities = probs,
            vadFrameMs = vadFrameMs,
            sampleRate = sampleRate,
            minChunkSeconds = 1.5f,
            targetChunkSeconds = 3.5f,
            maxChunkSeconds = 5.0f,
            pauseMs = 350L,
        )

        assertTrue("Expected >= 3 chunks for 12s speech with 5s max, got ${chunks.size}", chunks.size >= 3)
        chunks.forEachIndexed { idx, chunk ->
            val durationMs = chunk.endMs - chunk.startMs
            assertTrue(
                "Chunk $idx exceeded max duration (${durationMs}ms > 5100ms)",
                durationMs <= 5_100L,
            )
            assertTrue(
                "Expected non-empty VAD slice on chunk $idx",
                chunk.vadProbabilities != null && chunk.vadProbabilities.isNotEmpty(),
            )
        }
    }
}
