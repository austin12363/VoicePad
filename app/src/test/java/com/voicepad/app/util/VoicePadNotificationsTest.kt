package com.voicepad.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoicePadNotificationsTest {

    @Test
    fun formatCriticalPercent_returnsRoundedPercentWhenDeterminate() {
        assertEquals(
            "0%",
            VoicePadNotifications.formatCriticalPercent(progress = 0, max = 100, indeterminate = false, fallbackLabel = "Sync"),
        )
        assertEquals(
            "42%",
            VoicePadNotifications.formatCriticalPercent(progress = 42, max = 100, indeterminate = false, fallbackLabel = "Sync"),
        )
        assertEquals(
            "100%",
            VoicePadNotifications.formatCriticalPercent(progress = 150, max = 100, indeterminate = false, fallbackLabel = "Sync"),
        )
        assertEquals(
            "0%",
            VoicePadNotifications.formatCriticalPercent(progress = -5, max = 100, indeterminate = false, fallbackLabel = "Sync"),
        )
        assertEquals(
            "50%",
            VoicePadNotifications.formatCriticalPercent(progress = 500, max = 1_000, indeterminate = false, fallbackLabel = "Check"),
        )
    }

    @Test
    fun formatCriticalPercent_usesFallbackWhenIndeterminateOrZeroMax() {
        assertEquals(
            "Sync",
            VoicePadNotifications.formatCriticalPercent(progress = 50, max = 100, indeterminate = true, fallbackLabel = "Sync"),
        )
        assertEquals(
            "Check",
            VoicePadNotifications.formatCriticalPercent(progress = 50, max = 0, indeterminate = false, fallbackLabel = "Check"),
        )
        assertEquals(
            "Verifyi",
            VoicePadNotifications.formatCriticalPercent(progress = 0, max = 0, indeterminate = true, fallbackLabel = "Verifying"),
        )
    }

    @Test
    fun completionNotificationId_isDeterministicAndNonCollidingWithForegroundIds() {
        val idA = VoicePadNotifications.completionNotificationId("rec-alpha")
        val idA2 = VoicePadNotifications.completionNotificationId("rec-alpha")
        val idB = VoicePadNotifications.completionNotificationId("rec-beta")

        assertEquals(idA, idA2)
        assertNotEquals(idA, idB)
        assertTrue(idA >= 2100)
        assertTrue(idB >= 2100)
    }

    @Test
    fun channelIds_areDistinctAndMigratedFromLegacyIds() {
        val current = setOf(
            VoicePadNotifications.CHANNEL_RECORDING_LIVE,
            VoicePadNotifications.CHANNEL_TRANSCRIPTION_LIVE,
            VoicePadNotifications.CHANNEL_DOWNLOADS_LIVE,
            VoicePadNotifications.CHANNEL_TRANSCRIPTION_DONE,
        )
        val legacy = setOf(
            "voicepad_recording",
            "voicepad_transcription",
            "voicepad_downloads",
        )
        assertEquals(4, current.size)
        assertTrue(current.intersect(legacy).isEmpty())
    }
}
