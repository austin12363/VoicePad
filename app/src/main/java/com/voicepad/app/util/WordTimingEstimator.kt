package com.voicepad.app.util

/**
 * Character-offset and estimated timestamp span for a single spoken word inside
 * a [com.voicepad.app.data.db.TranscriptSegment].
 */
data class TimedWord(
    val text: String,
    val startIndex: Int,
    val endIndex: Int,
    val startMs: Long,
    val endMs: Long,
)

/**
 * Estimates word-level playback timing within a segment using phonetic/character
 * lengths plus natural punctuation pause weights. Works 100% offline with zero
 * model cross-attention outputs required.
 */
object WordTimingEstimator {

    private const val BASE_WORD_WEIGHT = 0.8
    private const val MINOR_PAUSE_BONUS = 1.8
    private const val MAJOR_PAUSE_BONUS = 3.0

    fun estimateWords(
        segmentText: String,
        startMs: Long,
        endMs: Long,
    ): List<TimedWord> {
        if (segmentText.isBlank()) return emptyList()

        val tokens = extractTokens(segmentText)
        if (tokens.isEmpty()) return emptyList()

        val safeStart = startMs.coerceAtLeast(0L)
        val safeEnd = maxOf(safeStart, endMs)
        val totalDuration = safeEnd - safeStart

        if (totalDuration == 0L) {
            return tokens.map { token ->
                TimedWord(
                    text = token.text,
                    startIndex = token.startIndex,
                    endIndex = token.endIndex,
                    startMs = safeStart,
                    endMs = safeStart,
                )
            }
        }

        val weights = DoubleArray(tokens.size) { idx -> wordWeight(tokens[idx].text) }
        val totalWeight = weights.sum().coerceAtLeast(1.0)

        var cumulativeWeight = 0.0
        var previousEndMs = safeStart
        return tokens.mapIndexed { idx, token ->
            val wordStart = previousEndMs
            cumulativeWeight += weights[idx]
            val wordEnd = if (idx == tokens.lastIndex) {
                safeEnd
            } else {
                val proportional = safeStart + ((cumulativeWeight / totalWeight) * totalDuration).toLong()
                proportional.coerceIn(wordStart, safeEnd)
            }
            previousEndMs = wordEnd
            TimedWord(
                text = token.text,
                startIndex = token.startIndex,
                endIndex = token.endIndex,
                startMs = wordStart,
                endMs = wordEnd,
            )
        }
    }

    /**
     * Returns the index of the active word at [positionMs], or `-1` when [words]
     * is empty or playback has not yet reached the first word.
     */
    fun activeWordIndex(
        words: List<TimedWord>,
        positionMs: Long,
    ): Int {
        if (words.isEmpty()) return -1
        if (positionMs < words.first().startMs) return -1
        if (positionMs >= words.last().startMs) return words.lastIndex

        var low = 0
        var high = words.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val word = words[mid]
            when {
                positionMs < word.startMs -> high = mid - 1
                positionMs >= word.endMs && mid < words.lastIndex -> low = mid + 1
                else -> return mid
            }
        }
        return low.coerceIn(0, words.lastIndex)
    }

    private fun extractTokens(text: String): List<RawToken> {
        val result = mutableListOf<RawToken>()
        var i = 0
        val length = text.length
        while (i < length) {
            while (i < length && text[i].isWhitespace()) i++
            if (i >= length) break
            val start = i
            while (i < length && !text[i].isWhitespace()) i++
            val end = i
            result += RawToken(
                text = text.substring(start, end),
                startIndex = start,
                endIndex = end,
            )
        }
        return result
    }

    private fun wordWeight(token: String): Double {
        val spokenChars = token.count { it.isLetterOrDigit() }.coerceAtLeast(1)
        val trailing = token.lastOrNull()
        val pauseBonus = when (trailing) {
            '.', '?', '!', '…' -> MAJOR_PAUSE_BONUS
            ',', ';', ':' -> MINOR_PAUSE_BONUS
            ')', '"', '\'' -> {
                val beforeQuote = token.dropLast(1).lastOrNull()
                when (beforeQuote) {
                    '.', '?', '!', '…' -> MAJOR_PAUSE_BONUS
                    ',', ';', ':' -> MINOR_PAUSE_BONUS
                    else -> 0.0
                }
            }
            else -> 0.0
        }
        return spokenChars + BASE_WORD_WEIGHT + pauseBonus
    }

    private data class RawToken(
        val text: String,
        val startIndex: Int,
        val endIndex: Int,
    )
}
