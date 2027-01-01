package com.voicepad.app.util

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.model.WhisperLanguages
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Utilities for copying transcripts, exporting formatted plain-text notes, and
 * sharing `.ogg` / `.m4a` / `.mp3` recordings through [FileProvider].
 */
object ExportUtils {

    private const val FILE_PROVIDER_SUFFIX = ".fileprovider"
    private const val HEADER_DIVIDER = "------------------------------------------------"

    fun copyTranscriptToClipboard(
        context: Context,
        label: String,
        text: String,
    ) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
    }

    fun shareAudio(
        context: Context,
        recording: RecordingEntity,
    ): Result<Unit> = runCatching {
        val audioFile = File(recording.filePath)
        if (!audioFile.exists() || !audioFile.isFile) {
            error("Audio file not found on device.")
        }

        val authority = "${context.packageName}$FILE_PROVIDER_SUFFIX"
        val contentUri = FileProvider.getUriForFile(context, authority, audioFile)

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = AudioCodec.mimeTypeForPath(recording.filePath)
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, recording.title)
            clipData = ClipData.newRawUri(recording.title, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(shareIntent, "Share audio").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }

    fun shareAudioOgg(
        context: Context,
        recording: RecordingEntity,
    ): Result<Unit> = shareAudio(context, recording)

    fun shareMultipleAudio(
        context: Context,
        recordings: List<RecordingEntity>,
    ): Result<Unit> = runCatching {
        if (recordings.isEmpty()) error("No recordings selected to share.")
        if (recordings.size == 1) {
            return shareAudio(context, recordings.first())
        }

        val authority = "${context.packageName}$FILE_PROVIDER_SUFFIX"
        val uris = ArrayList<Uri>(recordings.size)
        recordings.forEach { recording ->
            val audioFile = File(recording.filePath)
            if (audioFile.exists() && audioFile.isFile) {
                uris.add(FileProvider.getUriForFile(context, authority, audioFile))
            }
        }
        if (uris.isEmpty()) error("Selected audio files could not be found on device.")

        val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "audio/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share ${uris.size} recordings").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }

    fun defaultExportTxtFileName(title: String): String =
        "VoicePad_${sanitizeFileName(title)}.txt"

    fun defaultExportSrtFileName(title: String): String =
        "VoicePad_${sanitizeFileName(title)}.srt"

    fun defaultExportMarkdownFileName(title: String): String =
        "VoicePad_${sanitizeFileName(title)}.md"

    fun formatExportTxt(
        recording: RecordingEntity,
        segments: List<TranscriptSegment>,
    ): String {
        val dateFormat = SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.getDefault())
        val formattedDate = dateFormat.format(Date(recording.createdAtEpochMs))
        val languageName = WhisperLanguages.displayNameFor(recording.languageCode)
        val taskLabel = if (recording.task.equals("translate", ignoreCase = true)) {
            "Translate to English"
        } else {
            "Transcribe"
        }
        val duration = formatDuration(recording.durationMs)

        val body = buildString {
            val nonBlankSegments = segments
                .map { it.copy(text = it.text.trim()) }
                .filter { it.text.isNotEmpty() }

            when {
                nonBlankSegments.isNotEmpty() -> {
                    nonBlankSegments.forEachIndexed { index, segment ->
                        if (index > 0) append("\n\n")
                        append('[')
                        append(formatDuration(segment.startMs))
                        append("] ")
                        if (!segment.speakerLabel.isNullOrBlank()) {
                            append(segment.speakerLabel.trim())
                            append(": ")
                        }
                        append(segment.text)
                    }
                }
                recording.fullTranscript.isNotBlank() -> {
                    append(recording.fullTranscript.trim())
                }
                else -> {
                    append("(No transcript available)")
                }
            }
        }

        return buildString {
            appendLine(recording.title.ifBlank { "Untitled recording" })
            appendLine("Recorded: $formattedDate")
            appendLine("Duration: $duration")
            appendLine("Language: $languageName ($taskLabel)")
            if (recording.isTranscriptEdited) {
                appendLine("Transcript: Edited")
            }
            appendLine(HEADER_DIVIDER)
            appendLine()
            append(body)
            appendLine()
        }
    }

    fun formatExportSrt(
        recording: RecordingEntity,
        segments: List<TranscriptSegment>,
    ): String {
        val nonBlankSegments = segments
            .map { it.copy(text = it.text.trim()) }
            .filter { it.text.isNotEmpty() }

        val cues = if (nonBlankSegments.isNotEmpty()) {
            nonBlankSegments
        } else if (recording.fullTranscript.isNotBlank()) {
            listOf(
                TranscriptSegment(
                    startMs = 0L,
                    endMs = recording.durationMs.coerceAtLeast(1_000L),
                    text = recording.fullTranscript.trim(),
                ),
            )
        } else {
            emptyList()
        }

        if (cues.isEmpty()) return ""

        return buildString {
            cues.forEachIndexed { index, segment ->
                val startMs = segment.startMs.coerceAtLeast(0L)
                val endMs = maxOf(startMs + 250L, segment.endMs)
                appendLine(index + 1)
                append(formatSrtTimestamp(startMs))
                append(" --> ")
                appendLine(formatSrtTimestamp(endMs))
                val speakerPrefix = segment.speakerLabel?.trim()?.takeIf { it.isNotEmpty() }
                if (speakerPrefix != null) {
                    append('[')
                    append(speakerPrefix)
                    append("] ")
                }
                appendLine(segment.text)
                appendLine()
            }
        }
    }

    fun formatExportMarkdown(
        recording: RecordingEntity,
        segments: List<TranscriptSegment>,
    ): String {
        val dateFormat = SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.getDefault())
        val formattedDate = dateFormat.format(Date(recording.createdAtEpochMs))
        val languageName = WhisperLanguages.displayNameFor(recording.languageCode)
        val taskLabel = if (recording.task.equals("translate", ignoreCase = true)) {
            "Translate to English"
        } else {
            "Transcribe"
        }
        val duration = formatDuration(recording.durationMs)
        val nonBlankSegments = segments
            .map { it.copy(text = it.text.trim()) }
            .filter { it.text.isNotEmpty() }

        return buildString {
            append("# ")
            appendLine(recording.title.ifBlank { "Untitled recording" })
            appendLine()
            appendLine("- **Recorded:** $formattedDate")
            appendLine("- **Duration:** $duration")
            appendLine("- **Language:** $languageName ($taskLabel)")
            if (recording.isTranscriptEdited) {
                appendLine("- **Transcript:** Edited")
            }
            appendLine()
            appendLine("---")
            appendLine()
            when {
                nonBlankSegments.isNotEmpty() -> {
                    nonBlankSegments.forEachIndexed { index, segment ->
                        if (index > 0) appendLine()
                        val speaker = segment.speakerLabel?.trim()?.takeIf { it.isNotEmpty() }
                        append("**`")
                        append(formatDuration(segment.startMs))
                        append("`**")
                        if (speaker != null) {
                            append(" **")
                            append(speaker)
                            append(":**")
                        }
                        append(' ')
                        appendLine(segment.text)
                    }
                }
                recording.fullTranscript.isNotBlank() -> {
                    appendLine(recording.fullTranscript.trim())
                }
                else -> {
                    appendLine("*(No transcript available)*")
                }
            }
        }
    }

    internal fun formatSrtTimestamp(ms: Long): String {
        val safeMs = ms.coerceAtLeast(0L)
        val hours = safeMs / 3_600_000L
        val minutes = (safeMs % 3_600_000L) / 60_000L
        val seconds = (safeMs % 60_000L) / 1_000L
        val millis = safeMs % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    fun writeTxtToUri(
        context: Context,
        uri: Uri,
        content: String,
    ): Result<Unit> = runCatching {
        val outputStream = context.contentResolver.openOutputStream(uri)
            ?: error("Unable to open destination file for export.")
        outputStream.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        }
    }
}
