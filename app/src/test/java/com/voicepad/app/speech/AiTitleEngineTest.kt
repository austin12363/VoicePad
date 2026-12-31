package com.voicepad.app.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiTitleEngineTest {

    @Test
    fun buildTitlePromptPreservesShortTranscript() {
        val prompt = AiTitleEngine.buildTitlePrompt("  Nag-meeting kami  about Q1 launch.  ")
        assertTrue(prompt.contains("Nag-meeting kami about Q1 launch."))
        assertTrue(prompt.contains("Taglish"))
    }

    @Test
    fun buildTitlePromptTruncatesLongTranscriptAtWordBoundary() {
        val repeated = "sprint planning update tomorrow morning ".repeat(140)
        assertTrue(repeated.length > 5_000)

        val prompt = AiTitleEngine.buildTitlePrompt(repeated)
        val transcriptSection = prompt.substringAfter("Transcript:\n")

        assertTrue(
            "Expected excerpt <= ${AiTitleEngine.MAX_TRANSCRIPT_EXCERPT_CHARS}, got ${transcriptSection.length}",
            transcriptSection.length <= AiTitleEngine.MAX_TRANSCRIPT_EXCERPT_CHARS,
        )
        assertTrue(transcriptSection.endsWith("morning") || transcriptSection.endsWith("sprint") || transcriptSection.endsWith("planning") || transcriptSection.endsWith("update") || transcriptSection.endsWith("tomorrow"))
    }

    @Test
    fun sanitizeAiTitleStripsMarkdownQuotesPrefixesAndChatter() {
        assertEquals(
            "Q1 Sprint Planning Update",
            AiTitleEngine.sanitizeAiTitle("**Title:** \"Q1 Sprint Planning Update.\"\nHope this helps!"),
        )
        assertEquals(
            "Weekend Grocery List",
            AiTitleEngine.sanitizeAiTitle("Sure, here is a short title: “Weekend Grocery List?”"),
        )
        assertEquals(
            "Budget Review Notes",
            AiTitleEngine.sanitizeAiTitle("<think>Let me summarize this carefully.</think>\n`Budget Review Notes:`"),
        )
        assertNull(AiTitleEngine.sanitizeAiTitle("<think>unclosed reasoning trace"))
    }

    @Test
    fun sanitizeAiTitlePreservesTaglishAndCapitalizesFirstLetter() {
        val result = AiTitleEngine.sanitizeAiTitle("pagpaplano ng budget sa bahay.")
        assertEquals("Pagpaplano ng budget sa bahay", result)
    }

    @Test
    fun sanitizeAiTitleTruncatesLongTitlesAndRejectsRefusalsOrNoise() {
        val longTitle = AiTitleEngine.sanitizeAiTitle(
            "Detailed discussion about mobile release architecture and testing workflow",
            maxChars = 42,
        )
        assertNotNull(longTitle)
        assertTrue(longTitle!!.length <= 42)
        assertTrue(longTitle.endsWith("…"))

        assertNull(AiTitleEngine.sanitizeAiTitle(""))
        assertNull(AiTitleEngine.sanitizeAiTitle("   ... ---   "))
        assertNull(AiTitleEngine.sanitizeAiTitle("A"))
        assertNull(AiTitleEngine.sanitizeAiTitle("I cannot generate a title from this audio."))
        assertNull(AiTitleEngine.sanitizeAiTitle("Sorry, there is not enough context."))
        assertNull(AiTitleEngine.sanitizeAiTitle("As an AI, I need more details."))
    }
}
