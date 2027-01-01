package com.voicepad.app.ui.detail

import com.voicepad.app.data.db.TranscriptSegment
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailUiStateTest {

    private val sampleSegments = listOf(
        TranscriptSegment(startMs = 0L, endMs = 2_000L, text = "Hello world"),
        TranscriptSegment(startMs = 2_000L, endMs = 4_000L, text = "Second line"),
    )

    @Test
    fun notEditingAlwaysReportsNoUnsavedChanges() {
        val state = DetailUiState(
            segments = sampleSegments,
            isEditingTranscript = false,
            editedSegmentTexts = listOf("Modified", "Text"),
        )
        assertFalse(state.hasUnsavedTranscriptChanges)
    }

    @Test
    fun identicalOrWhitespaceOnlyChangesReportClean() {
        val identical = DetailUiState(
            segments = sampleSegments,
            isEditingTranscript = true,
            editedSegmentTexts = listOf("Hello world", "Second line"),
        )
        val whitespaceOnly = DetailUiState(
            segments = sampleSegments,
            isEditingTranscript = true,
            editedSegmentTexts = listOf("  Hello world  ", "\nSecond line\t"),
        )
        assertFalse(identical.hasUnsavedTranscriptChanges)
        assertFalse(whitespaceOnly.hasUnsavedTranscriptChanges)
    }

    @Test
    fun modifiedTextOrSegmentCountMismatchReportsDirty() {
        val modified = DetailUiState(
            segments = sampleSegments,
            isEditingTranscript = true,
            editedSegmentTexts = listOf("Hello world!", "Second line"),
        )
        val countMismatch = DetailUiState(
            segments = sampleSegments,
            isEditingTranscript = true,
            editedSegmentTexts = listOf("Hello world"),
        )
        assertTrue(modified.hasUnsavedTranscriptChanges)
        assertTrue(countMismatch.hasUnsavedTranscriptChanges)
    }
}
