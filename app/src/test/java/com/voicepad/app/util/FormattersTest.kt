package com.voicepad.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun formatTimerTenths_handlesZeroNegativeMinutesAndHours() {
        assertEquals("00:00.0", formatTimerTenths(0L))
        assertEquals("00:00.0", formatTimerTenths(-5_000L))
        assertEquals("00:00.0", formatTimerTenths(99L))
        assertEquals("00:00.1", formatTimerTenths(100L))
        assertEquals("01:05.7", formatTimerTenths(65_780L))
        assertEquals("59:59.9", formatTimerTenths(3_599_999L))
        assertEquals("1:02:03.4", formatTimerTenths(3_723_450L))
        assertEquals("12:00:00.0", formatTimerTenths(43_200_000L))
    }

    @Test
    fun formatDuration_handlesZeroNegativeMinutesAndHours() {
        assertEquals("00:00", formatDuration(0L))
        assertEquals("00:00", formatDuration(-1_200L))
        assertEquals("00:00", formatDuration(999L))
        assertEquals("00:01", formatDuration(1_000L))
        assertEquals("02:15", formatDuration(135_900L))
        assertEquals("59:59", formatDuration(3_599_999L))
        assertEquals("1:02:03", formatDuration(3_723_000L))
        assertEquals("10:05:09", formatDuration(36_309_000L))
    }

    @Test
    fun formatFileSize_handlesDecimalBoundariesAndNegative() {
        assertEquals("0 B", formatFileSize(0L))
        assertEquals("0 B", formatFileSize(-42L))
        assertEquals("817 B", formatFileSize(817L))
        assertEquals("999 B", formatFileSize(999L))
        assertEquals("1 KB", formatFileSize(1_000L))
        assertEquals("124 KB", formatFileSize(124_000L))
        assertEquals("999 KB", formatFileSize(999_499L))
        assertEquals("1.0 MB", formatFileSize(999_500L))
        assertEquals("1.0 MB", formatFileSize(1_000_000L))
        assertEquals("142.5 MB", formatFileSize(142_500_000L))
        assertEquals("375.5 MB", formatFileSize(375_485_327L))
        assertEquals("1.00 GB", formatFileSize(999_950_000L))
        assertEquals("1.25 GB", formatFileSize(1_250_000_000L))
    }

    @Test
    fun formatMbProgress_formatsDecimalMegabytesAndClampsNegatives() {
        assertEquals("0.0 / 0.0 MB", formatMbProgress(0L, 0L))
        assertEquals("0.0 / 375.5 MB", formatMbProgress(-100L, 375_485_327L))
        assertEquals("142.5 / 375.5 MB", formatMbProgress(142_500_000L, 375_485_327L))
        assertEquals("375.5 / 375.5 MB", formatMbProgress(375_485_327L, 375_485_327L))
    }

    @Test
    fun sanitizeFileName_stripsIllegalCharsCollapsesAndFallsBack() {
        assertEquals("recording", sanitizeFileName(""))
        assertEquals("recording", sanitizeFileName("   "))
        assertEquals("recording", sanitizeFileName("<>:\"/\\|?*"))
        assertEquals("recording", sanitizeFileName("...___..."))
        assertEquals("My_Voice_Note_1", sanitizeFileName("  My  /  Voice: Note___1  "))
        assertEquals("etcpasswd", sanitizeFileName("../../etc/passwd"))
        assertEquals("Tab_Newline", sanitizeFileName("Tab\t\u0000\nNewline"))
        assertEquals("Kamusta_ka_2026", sanitizeFileName("Kamusta ka? 2026!").replace("!", ""))
        assertEquals("ab", sanitizeFileName("abcdef", maxLength = 2))
        assertEquals("abc", sanitizeFileName("abc_def", maxLength = 4))
        assertEquals("a", sanitizeFileName("abcdef", maxLength = 0))
    }
}
