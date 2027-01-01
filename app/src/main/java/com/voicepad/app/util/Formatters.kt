package com.voicepad.app.util

import java.util.Locale
import kotlin.math.roundToLong

private const val BYTES_PER_KB = 1_000L
private const val BYTES_PER_MB = 1_000_000L
private const val BYTES_PER_GB = 1_000_000_000L

private val ILLEGAL_FILENAME_CHARS = Regex("[<>:\"/\\\\|?*\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]+")
private val WHITESPACE_OR_UNDERSCORES = Regex("[\\s_]+")

/**
 * Formats an elapsed recording time with tenths of a second (`MM:SS.t` or `H:MM:SS.t`).
 * Negative values are clamped to `0`.
 */
fun formatTimerTenths(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalTenths = safeMs / 100L
    val tenths = totalTenths % 10L
    val totalSeconds = totalTenths / 10L
    val seconds = totalSeconds % 60L
    val minutes = (totalSeconds / 60L) % 60L
    val hours = totalSeconds / 3600L

    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d.%d", hours, minutes, seconds, tenths)
    } else {
        String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
    }
}

/**
 * Formats a media duration in whole seconds (`MM:SS` or `H:MM:SS`).
 * Negative values are clamped to `0`.
 */
fun formatDuration(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val seconds = totalSeconds % 60L
    val minutes = (totalSeconds / 60L) % 60L
    val hours = totalSeconds / 3600L

    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * Formats a byte count using decimal (1000-based) units so model sizes match
 * published release metadata (for example, `375_485_327` bytes -> `"375.5 MB"`).
 * Negative values are clamped to `0`.
 */
fun formatFileSize(bytes: Long): String {
    val safeBytes = bytes.coerceAtLeast(0L)
    return when {
        safeBytes < BYTES_PER_KB -> "$safeBytes B"
        safeBytes < BYTES_PER_MB -> {
            val kb = (safeBytes / BYTES_PER_KB.toDouble()).roundToLong()
            if (kb >= BYTES_PER_KB) "1.0 MB" else "$kb KB"
        }
        safeBytes < BYTES_PER_GB -> {
            val mbTenths = (safeBytes / 100_000.0).roundToLong()
            if (mbTenths >= 10_000L) {
                "1.00 GB"
            } else {
                String.format(Locale.US, "%.1f MB", safeBytes / BYTES_PER_MB.toDouble())
            }
        }
        else -> String.format(Locale.US, "%.2f GB", safeBytes / BYTES_PER_GB.toDouble())
    }
}

/**
 * Formats download progress in decimal megabytes with one decimal place
 * (for example, `"142.5 / 375.5 MB"`). Negative values are clamped to `0`.
 */
fun formatMbProgress(downloadedBytes: Long, totalBytes: Long): String {
    val downloadedMb = downloadedBytes.coerceAtLeast(0L) / BYTES_PER_MB.toDouble()
    val totalMb = totalBytes.coerceAtLeast(0L) / BYTES_PER_MB.toDouble()
    return String.format(Locale.US, "%.1f / %.1f MB", downloadedMb, totalMb)
}

/**
 * Sanitizes a user-provided recording title for safe use as a filename stem.
 * Strips illegal filename characters, trims whitespace and edge punctuation,
 * collapses whitespace/underscores to `_`, enforces [maxLength], and falls back
 * to `"recording"` if empty.
 */
fun sanitizeFileName(title: String, maxLength: Int = 60): String {
    val limit = maxLength.coerceAtLeast(1)
    val cleaned = title
        .replace(ILLEGAL_FILENAME_CHARS, "")
        .trim()
        .replace(WHITESPACE_OR_UNDERSCORES, "_")
        .trim('.', '_', ' ')
    val truncated = if (cleaned.length > limit) {
        cleaned.take(limit).trimEnd('.', '_', ' ')
    } else {
        cleaned
    }
    return truncated.ifEmpty { "recording" }
}

/**
 * Computes a `0..100` transcription completion percentage from stored progress/total
 * counters, returning `null` while audio is still being prepared (`total <= 0`).
 */
fun computeTranscriptionPercent(progress: Int, total: Int): Int? {
    if (total <= 0) return null
    return ((progress.toLong().coerceIn(0L, total.toLong()) * 100L) / total.toLong()).toInt()
}
