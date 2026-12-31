package com.voicepad.app.util

import java.util.Calendar
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleGeneratorTest {

    @Test
    fun formatFallbackTitleRespects12HourAnd24Hour() {
        val epoch = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31, 14, 13, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val t24 = TitleGenerator.formatFallbackTitle(epoch, is24Hour = true, locale = Locale.US)
        assertEquals("Recording · 14:13", t24)

        val t12 = TitleGenerator.formatFallbackTitle(epoch, is24Hour = false, locale = Locale.US)
        assertEquals("Recording · 2:13 PM", t12)
    }

    @Test
    fun isFallbackClockTitleRecognizesLegacyAndCurrentPrefixes() {
        assertTrue(TitleGenerator.isFallbackClockTitle("Recording · 2:13 PM"))
        assertTrue(TitleGenerator.isFallbackClockTitle("Note · 14:13"))
        assertTrue(TitleGenerator.isFallbackClockTitle("VoicePad Note · 2026"))
        assertFalse(TitleGenerator.isFallbackClockTitle("Sprint retrospective"))
    }

    @Test
    fun deriveHeadlineStripsFillersAndNoiseAndPreservesTaglish() {
        assertNull(TitleGenerator.deriveHeadlineFromTranscript("   "))
        assertNull(TitleGenerator.deriveHeadlineFromTranscript("[Music] (silence)"))

        val taglish = TitleGenerator.deriveHeadlineFromTranscript(
            "Um, okay, yung sprint review natin tomorrow is moved to 3pm. Let's prepare slides.",
        )
        assertNotNull(taglish)
        assertTrue("Expected Taglish headline, got '$taglish'", taglish!!.startsWith("Yung sprint review natin"))
        assertTrue("Expected <= 42 chars, got '${taglish.length}'", taglish.length <= 42)

        val short = TitleGenerator.deriveHeadlineFromTranscript("Buy coffee beans")
        assertEquals("Buy coffee beans", short)
    }

    @Test
    fun deriveHeadlineTrimsTrailingNoiseWordsAndTruncatesCleanly() {
        val headline = TitleGenerator.deriveHeadlineFromTranscript(
            "Quick discussion about architecture and deployment pipeline for the mobile release",
            maxChars = 36,
            maxWords = 7,
        )
        assertNotNull(headline)
        assertTrue(headline!!.length <= 36)
        assertTrue(headline.endsWith("…"))
    }
}
