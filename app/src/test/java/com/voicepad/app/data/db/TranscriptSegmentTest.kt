package com.voicepad.app.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptSegmentTest {
    @Test
    fun encodeAndDecodeSegments_roundTripsAccurately() {
        val segments = listOf(
            TranscriptSegment(startMs = 0L, endMs = 2_450L, text = "Magandang umaga.", languageCode = "tl"),
            TranscriptSegment(startMs = 2_450L, endMs = 6_100L, text = "Let's review the notes.", languageCode = "en"),
        )

        val encoded = encodeSegments(segments)
        val decoded = decodeSegments(encoded)

        assertEquals(segments, decoded)
    }

    @Test
    fun decodeSegments_defaultsMissingLanguageCodeToEmpty() {
        val legacyJson = """[{"startMs":0,"endMs":1500,"text":"Legacy note"}]"""
        val decoded = decodeSegments(legacyJson)

        assertEquals(
            listOf(TranscriptSegment(startMs = 0L, endMs = 1_500L, text = "Legacy note", languageCode = "")),
            decoded,
        )
    }

    @Test
    fun encodeAndDecodeSegments_handlesEmptyList() {
        val encoded = encodeSegments(emptyList())
        assertEquals("[]", encoded)
        assertTrue(decodeSegments(encoded).isEmpty())
    }

    @Test
    fun decodeSegments_returnsEmptyListForBlankOrMalformedJson() {
        assertTrue(decodeSegments("").isEmpty())
        assertTrue(decodeSegments("   \n\t  ").isEmpty())
        assertTrue(decodeSegments("{not valid json").isEmpty())
        assertTrue(decodeSegments("""[{"startMs": "wrong"}]""").isEmpty())
    }

    @Test
    fun decodeSegments_ignoresUnknownFields() {
        val raw = """[{"startMs":100,"endMs":500,"text":"Hello","confidence":0.95}]"""
        val decoded = decodeSegments(raw)

        assertEquals(
            listOf(TranscriptSegment(startMs = 100L, endMs = 500L, text = "Hello")),
            decoded,
        )
    }

    @Test
    fun buildFullTranscript_trimsAndSkipsBlankSegments() {
        val segments = listOf(
            TranscriptSegment(startMs = 0L, endMs = 1_000L, text = "  First paragraph.  "),
            TranscriptSegment(startMs = 1_000L, endMs = 2_000L, text = "   "),
            TranscriptSegment(startMs = 2_000L, endMs = 3_000L, text = ""),
            TranscriptSegment(startMs = 3_000L, endMs = 4_000L, text = "\nSecond paragraph.\t"),
        )

        assertEquals(
            "First paragraph.\n\nSecond paragraph.",
            buildFullTranscript(segments),
        )
    }

    @Test
    fun encodeAndDecodeWaveformPeaks_roundTripsAndHandlesInvalidJson() {
        val peaks = listOf(0.0f, 0.25f, 0.8f, 1.0f, 0.12f)
        val encoded = encodeWaveformPeaks(peaks)
        val decoded = decodeWaveformPeaks(encoded)

        assertEquals(peaks, decoded)
        assertTrue(decodeWaveformPeaks("").isEmpty())
        assertTrue(decodeWaveformPeaks("   ").isEmpty())
        assertTrue(decodeWaveformPeaks("[0.1, bad").isEmpty())
    }
}
