package com.voicepad.app.util

import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.data.db.TranscriptionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportUtilsTest {

    private val sampleRecording = RecordingEntity(
        id = "rec-1",
        title = "Team Sync",
        createdAtEpochMs = 1_700_000_000_000L,
        durationMs = 12_500L,
        filePath = "/tmp/team_sync.ogg",
        fileSizeBytes = 64_000L,
        languageCode = "en,tl",
        task = "transcribe",
        status = TranscriptionStatus.COMPLETED,
        fullTranscript = "Kamusta team? Ready na ba?",
    )

    @Test
    fun formatExportSrtProducesValidCuesWithSpeakerLabels() {
        val segments = listOf(
            TranscriptSegment(
                startMs = 1_250L,
                endMs = 4_800L,
                text = "Kamusta team?",
                speakerLabel = "Speaker 1",
            ),
            TranscriptSegment(
                startMs = 5_000L,
                endMs = 9_125L,
                text = "Ready na ba?",
                speakerLabel = "Speaker 2",
            ),
        )

        val srt = ExportUtils.formatExportSrt(sampleRecording, segments)
        assertTrue(srt.contains("1\n00:00:01,250 --> 00:00:04,800\n[Speaker 1] Kamusta team?"))
        assertTrue(srt.contains("2\n00:00:05,000 --> 00:00:09,125\n[Speaker 2] Ready na ba?"))
    }

    @Test
    fun formatExportMarkdownIncludesHeadingMetadataAndSpeakerSections() {
        val segments = listOf(
            TranscriptSegment(
                startMs = 0L,
                endMs = 3_000L,
                text = "Kamusta team?",
                speakerLabel = "Speaker 1",
            ),
        )

        val md = ExportUtils.formatExportMarkdown(sampleRecording, segments)
        assertTrue(md.startsWith("# Team Sync"))
        assertTrue(md.contains("**`00:00`** **Speaker 1:** Kamusta team?"))
        assertEquals("VoicePad_Team_Sync.srt", ExportUtils.defaultExportSrtFileName("Team Sync"))
        assertEquals("VoicePad_Team_Sync.md", ExportUtils.defaultExportMarkdownFileName("Team Sync"))
    }
}
