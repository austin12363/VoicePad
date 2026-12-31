package com.voicepad.app.util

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
}
