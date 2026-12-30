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

    private fun zeroOutWindow(samples: FloatArray, startMs: Long, endMs: Long) {
        val start = ((startMs * sampleRate) / 1000L).toInt()
        val end = ((endMs * sampleRate) / 1000L).toInt().coerceAtMost(samples.size)
        for (i in start until end) {
            samples[i] = 0f
        }
    }

    private fun assertContiguousAndBounded(chunks: List<AudioChunk>, totalSamples: Int) {
        var totalCovered = 0
        for (i in chunks.indices) {
            val chunk = chunks[i]
            assertEquals(i, chunk.index)
            assertTrue("Chunk $i must be non-empty", chunk.samples.isNotEmpty())
            assertTrue(
                "Chunk $i exceeded max samples: ${chunk.samples.size} > $maxChunkSamples",
                chunk.samples.size <= maxChunkSamples,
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
}
