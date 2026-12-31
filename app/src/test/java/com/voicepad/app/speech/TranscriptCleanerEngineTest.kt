package com.voicepad.app.speech

import com.voicepad.app.model.CleanupLlmModel
import com.voicepad.app.model.DeviceTierDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptCleanerEngineTest {

    @Test
    fun systemPromptMatchesRequiredVerbatimText() {
        val expected = """
            You are a speech-to-text transcript cleaner. Clean up the user's raw dictated transcript while preserving their exact meaning, tone, and language mix (including Tagalog, English, and Taglish code-switching).
            Rules:
            - Fix punctuation, capitalization, and sentence boundaries.
            - Remove speech disfluencies and filler words (e.g., "um", "uh", "er", "ano", "parang", "kuwan") unless they carry grammatical meaning.
            - Apply self-corrections (if the speaker corrects themselves mid-sentence, keep only the final intended phrase).
            - NEVER translate Tagalog to English or English to Tagalog. Keep Taglish natural.
            - Output ONLY the cleaned transcript with no preamble, quotes, or commentary.
        """.trimIndent()

        assertEquals(expected, TranscriptCleanerEngine.CLEANUP_SYSTEM_PROMPT)
        assertEquals(1024, TranscriptCleanerEngine.N_CTX)
        assertEquals(4, TranscriptCleanerEngine.N_THREADS)
        assertEquals(0.1f, TranscriptCleanerEngine.TEMPERATURE, 0.0001f)
    }

    @Test
    fun sanitizeOutputStripsThinkBlocksQuotesAndGuardsBlankOrRunaway() {
        val raw = "um ano Pupunta na ako sa office tomorrow"

        assertEquals(
            "Pupunta na ako sa office tomorrow.",
            TranscriptCleanerEngine.sanitizeOutput(
                raw,
                "<think>Keep Taglish intact.</think>\n\"Pupunta na ako sa office tomorrow.\"",
            ),
        )
        assertEquals(
            "Pupunta na ako sa office tomorrow.",
            TranscriptCleanerEngine.sanitizeOutput(
                raw,
                "Pupunta na ako sa office tomorrow.<think>dangling reasoning",
            ),
        )
        assertEquals(raw, TranscriptCleanerEngine.sanitizeOutput(raw, "   \n<think>only thought</think>  "))

        val runaway = "word ".repeat(200)
        assertEquals(raw, TranscriptCleanerEngine.sanitizeOutput(raw, runaway))
    }

    @Test
    fun splitForContextWindowPreservesAllTextWithoutExceedingLimit() {
        assertTrue(TranscriptCleanerEngine.splitForContextWindow("   ").isEmpty())

        val shortText = "Magkita tayo sa cafe at 3 PM. Bring the laptop."
        assertEquals(listOf(shortText), TranscriptCleanerEngine.splitForContextWindow(shortText))

        val sentence = "Pupunta kami sa meeting bukas ng umaga para i-review yung architecture notes. "
        val longText = sentence.repeat(28).trim()
        assertTrue(longText.length > TranscriptCleanerEngine.MAX_INPUT_CHARS_PER_CALL)

        val chunks = TranscriptCleanerEngine.splitForContextWindow(longText)
        assertTrue(chunks.size >= 2)
        chunks.forEach { chunk ->
            assertTrue(chunk.length <= TranscriptCleanerEngine.MAX_INPUT_CHARS_PER_CALL)
        }
        assertEquals(longText, chunks.joinToString(" "))
    }

    @Test
    fun memoryGuardsMatchTier1Tier2AndTier3Rules() {
        val tier1 = DeviceTierDetector.classify(
            totalMemBytes = 11_400_000_000L,
            availMemBytes = 5_000_000_000L,
            isLowRamDevice = false,
            cpuCoreCount = 8,
            socModel = "MT6899",
            supportedAbis = listOf("arm64-v8a"),
        )
        val tier2 = DeviceTierDetector.classify(
            totalMemBytes = 7_500_000_000L,
            availMemBytes = 3_000_000_000L,
            isLowRamDevice = false,
            cpuCoreCount = 8,
            socModel = "SM7550",
            supportedAbis = listOf("arm64-v8a"),
        )
        val tier3 = DeviceTierDetector.classify(
            totalMemBytes = 4_000_000_000L,
            availMemBytes = 2_800_000_000L,
            isLowRamDevice = false,
            cpuCoreCount = 8,
            socModel = "MT6769",
            supportedAbis = listOf("arm64-v8a"),
        )

        assertTrue(
            TranscriptCleanerEngine.canRunCleanupOnDevice(
                tier1,
                CleanupLlmModel.QWEN25_3B_Q4_K_M,
                availMemBytes = 4_000_000_000L,
            ),
        )
        assertFalse(
            TranscriptCleanerEngine.shouldUnloadAsrBeforeCleanup(tier1, availMemBytes = 4_000_000_000L),
        )
        assertTrue(
            TranscriptCleanerEngine.shouldUnloadAsrBeforeCleanup(tier1, availMemBytes = 3_000_000_000L),
        )

        // Tier 2 allows only 1.5B/1.7B models when availMem > 2.5 GB, and always unloads ASR first.
        assertFalse(
            TranscriptCleanerEngine.canRunCleanupOnDevice(
                tier2,
                CleanupLlmModel.QWEN25_3B_Q4_K_M,
                availMemBytes = 4_000_000_000L,
            ),
        )
        assertFalse(
            TranscriptCleanerEngine.canRunCleanupOnDevice(
                tier2,
                CleanupLlmModel.QWEN3_1_7B_Q4_K_M,
                availMemBytes = 2_400_000_000L,
            ),
        )
        assertTrue(
            TranscriptCleanerEngine.canRunCleanupOnDevice(
                tier2,
                CleanupLlmModel.QWEN3_1_7B_Q4_K_M,
                availMemBytes = 2_600_000_000L,
            ),
        )
        assertTrue(
            TranscriptCleanerEngine.shouldUnloadAsrBeforeCleanup(tier2, availMemBytes = 4_500_000_000L),
        )

        // Tier 3 never runs Cleanup LLM.
        assertFalse(
            TranscriptCleanerEngine.canRunCleanupOnDevice(
                tier3,
                CleanupLlmModel.QWEN25_1_5B_Q4_K_M,
                availMemBytes = 3_000_000_000L,
            ),
        )
    }
}
