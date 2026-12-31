package com.voicepad.app.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates clean non-redundant fallback titles for new recordings and
 * concise transcript headlines once offline Whisper finishes decoding.
 */
object TitleGenerator {

    private val BRACKETED_NOISE_REGEX = Regex("\\[[^\\]]*]|\\([^)]*\\)|♪+")
    private val MULTI_WHITESPACE_REGEX = Regex("\\s+")
    private val SENTENCE_SPLIT_REGEX = Regex("[.!?\\n]+")
    private val TRAILING_NOISE_WORDS = setOf(
        "and", "or", "but", "the", "a", "an", "to", "of", "in", "on", "at",
        "for", "with", "so", "na", "ng", "sa", "at", "yung", "ung", "mga",
    )
    private val LEADING_FILLERS = setOf(
        "um", "uh", "er", "ah", "hmm", "so", "okay", "ok", "well", "ano", "uhm",
    )

    fun formatFallbackTitle(
        epochMs: Long,
        is24Hour: Boolean = false,
        locale: Locale = Locale.getDefault(),
    ): String {
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        val formatted = SimpleDateFormat(pattern, locale).format(Date(epochMs))
        return "Recording · $formatted"
    }

    /**
     * Checks whether a title is still one of the clock-stamped default fallback titles
     * (`"Recording · 2:13 PM"` or legacy `"Note · 14:13"` / `"VoicePad Note · ..."`).
     */
    fun isFallbackClockTitle(title: String): Boolean {
        val trimmed = title.trim()
        return trimmed.startsWith("Recording · ") ||
            trimmed.startsWith("Note · ") ||
            trimmed.startsWith("VoicePad Note · ")
    }

    /**
     * Derives a concise 4–7 word headline (at most [maxChars] characters) from the
     * opening meaningful phrase of a transcript while preserving Tagalog/English/Taglish.
     */
    fun deriveHeadlineFromTranscript(
        transcript: String,
        maxChars: Int = 42,
        maxWords: Int = 7,
    ): String? {
        if (transcript.isBlank()) return null

        val stripped = transcript
            .replace(BRACKETED_NOISE_REGEX, " ")
            .replace(MULTI_WHITESPACE_REGEX, " ")
            .trim()
        if (stripped.length < 2) return null

        val firstClause = SENTENCE_SPLIT_REGEX.split(stripped)
            .firstOrNull { it.trim().count(Char::isLetterOrDigit) >= 2 }
            ?.trim()
            ?: stripped

        val rawWords = firstClause.split(' ')
            .map { it.trim(',', ';', ':', '"', '\'', '“', '”', '‘', '’', '-') }
            .filter { it.isNotEmpty() }

        val cleanedWords = rawWords.dropWhile { token ->
            val lower = token.lowercase(Locale.ROOT)
            lower in LEADING_FILLERS
        }
        val wordsToUse = if (cleanedWords.isNotEmpty()) cleanedWords else rawWords
        if (wordsToUse.isEmpty()) return null

        val wasTruncatedByWordCount = wordsToUse.size > maxWords
        val cappedWords = wordsToUse.take(maxWords).toMutableList()
        while (cappedWords.size > 2 && cappedWords.last().lowercase(Locale.ROOT) in TRAILING_NOISE_WORDS) {
            cappedWords.removeAt(cappedWords.lastIndex)
        }

        val joined = cappedWords.joinToString(" ")
        val needsEllipsis = wasTruncatedByWordCount && !joined.endsWith("…")
        val headline = if (joined.length + (if (needsEllipsis) 1 else 0) <= maxChars) {
            if (needsEllipsis) "$joined…" else joined
        } else {
            val budget = (maxChars - 1).coerceAtLeast(8)
            val cut = joined.take(budget)
            val lastSpace = cut.lastIndexOf(' ')
            val boundary = if (lastSpace >= budget / 2) cut.substring(0, lastSpace) else cut
            val trimmedBoundary = boundary.trimEnd(' ', ',', ';', ':', '-', '.')
            "$trimmedBoundary…"
        }

        if (headline.count(Char::isLetterOrDigit) < 2) return null

        return headline.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
        }
    }
}
