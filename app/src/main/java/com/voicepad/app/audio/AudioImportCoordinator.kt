package com.voicepad.app.audio

import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.text.format.DateFormat
import androidx.core.content.IntentCompat
import com.voicepad.app.data.db.RecordingEntity
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.data.repository.RecordingRepository
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.speech.TranscriptionWorker
import com.voicepad.app.util.TitleGenerator
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class AudioImportUiState(
    val isImporting: Boolean = false,
    val currentIndex: Int = 0,
    val totalCount: Int = 0,
    val currentFileName: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

sealed interface AudioImportEvent {
    data class OpenRecording(val recordingId: String) : AudioImportEvent
}

/**
 * Application-scoped coordinator that copies user-selected or shared audio URIs
 * into private app storage, validates decodability and metadata, inserts Room
 * entries, and enqueues offline Whisper transcription via [TranscriptionWorker].
 */
class AudioImportCoordinator(
    private val appContext: Context,
    private val recordingRepository: RecordingRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val importMutex = Mutex()

    private val _state = MutableStateFlow(AudioImportUiState())
    val state: StateFlow<AudioImportUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<AudioImportEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<AudioImportEvent> = _events.asSharedFlow()

    fun clearMessages() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun importAudioUris(
        uris: List<Uri>,
        targetGroupId: String?,
        languageCode: String,
        task: String,
        openDetailOnSingleSuccess: Boolean = true,
    ) {
        if (uris.isEmpty()) return

        scope.launch {
            importMutex.withLock {
                _state.value = AudioImportUiState(
                    isImporting = true,
                    currentIndex = 0,
                    totalCount = uris.size,
                )

                val recordingsDir = File(appContext.filesDir, RECORDINGS_DIR_NAME)
                if (!recordingsDir.exists() && !recordingsDir.mkdirs()) {
                    _state.value = AudioImportUiState(
                        errorMessage = "Unable to access local recordings folder.",
                    )
                    return@withLock
                }

                val baseNowMs = System.currentTimeMillis()
                val is24Hour = DateFormat.is24HourFormat(appContext)
                val normalizedLanguage = WhisperLanguages.normalizeCode(languageCode)
                val normalizedTask = normalizeTask(task)
                val importedIds = mutableListOf<String>()
                var failedCount = 0
                var firstError: String? = null

                for ((index, uri) in uris.withIndex()) {
                    currentCoroutineContext().ensureActive()
                    val displayName = queryDisplayName(uri)
                    val mimeType = runCatching { appContext.contentResolver.getType(uri) }.getOrNull()
                    _state.update {
                        it.copy(
                            isImporting = true,
                            currentIndex = index + 1,
                            totalCount = uris.size,
                            currentFileName = displayName,
                        )
                    }

                    val extension = resolveFileExtension(displayName, mimeType)
                    val shortId = UUID.randomUUID().toString().take(8)
                    val destFile = File(recordingsDir, "import_${baseNowMs + index}_$shortId.$extension")

                    try {
                        val copiedBytes = copyUriToFile(uri, destFile)
                        val probe = probeAudioFile(destFile, displayName)

                        val derivedTitle = deriveTitleFromFileName(displayName)
                        val entity = RecordingEntity(
                            id = UUID.randomUUID().toString(),
                            title = derivedTitle ?: TitleGenerator.formatFallbackTitle(
                                epochMs = baseNowMs + index,
                                is24Hour = is24Hour,
                            ),
                            filePath = destFile.absolutePath,
                            createdAtEpochMs = baseNowMs + index,
                            durationMs = probe.durationMs.coerceAtLeast(0L),
                            fileSizeBytes = copiedBytes,
                            languageCode = normalizedLanguage,
                            task = normalizedTask,
                            status = TranscriptionStatus.QUEUED,
                            waveformPeaksJson = "[]",
                            groupId = targetGroupId,
                            isTitleUserEdited = derivedTitle != null,
                            channelCount = probe.channelCount,
                        )
                        recordingRepository.upsert(entity)
                        TranscriptionWorker.enqueue(
                            context = appContext,
                            recordingId = entity.id,
                            language = entity.languageCode,
                            task = entity.task,
                        )
                        importedIds += entity.id
                    } catch (e: CancellationException) {
                        runCatching { if (destFile.exists()) destFile.delete() }
                        throw e
                    } catch (t: Throwable) {
                        runCatching { if (destFile.exists()) destFile.delete() }
                        failedCount++
                        if (firstError == null) {
                            firstError = t.message?.takeIf { it.isNotBlank() }
                                ?: "Unable to import selected audio file."
                        }
                    }
                }

                when {
                    importedIds.size == 1 && failedCount == 0 -> {
                        _state.value = AudioImportUiState()
                        if (openDetailOnSingleSuccess) {
                            _events.emit(AudioImportEvent.OpenRecording(importedIds.first()))
                        }
                    }
                    importedIds.isNotEmpty() && failedCount == 0 -> {
                        _state.value = AudioImportUiState(
                            statusMessage = "Imported ${importedIds.size} audio files · Transcription queued",
                        )
                    }
                    importedIds.isNotEmpty() && failedCount > 0 -> {
                        _state.value = AudioImportUiState(
                            statusMessage = "Imported ${importedIds.size} of ${uris.size} files",
                            errorMessage = firstError,
                        )
                    }
                    else -> {
                        _state.value = AudioImportUiState(
                            errorMessage = firstError ?: "Unable to import selected audio file.",
                        )
                    }
                }
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private suspend fun copyUriToFile(uri: Uri, destFile: File): Long {
        val inputStream = appContext.contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to read the selected audio file.")
        var totalBytes = 0L
        inputStream.use { input ->
            destFile.outputStream().buffered(COPY_BUFFER_BYTES).use { output ->
                val buffer = ByteArray(COPY_BUFFER_BYTES)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    totalBytes += read
                }
                output.flush()
            }
        }
        if (totalBytes <= 0L) {
            throw IOException("Selected audio file is empty.")
        }
        return totalBytes
    }

    private fun probeAudioFile(file: File, displayName: String?): AudioProbeResult {
        val extractor = MediaExtractor()
        var retriever: MediaMetadataRetriever? = null
        try {
            extractor.setDataSource(file.absolutePath)
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioFormat = format
                    break
                }
            }
            val selectedFormat = audioFormat
                ?: throw IllegalStateException(
                    "No audio track found in \"${displayName ?: file.name}\".",
                )
            val mime = selectedFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("Audio file is missing format metadata.")

            if (mime != MediaFormat.MIMETYPE_AUDIO_RAW) {
                val hasDecoder = runCatching {
                    val codec = MediaCodec.createDecoderByType(mime)
                    codec.release()
                }.isSuccess
                if (!hasDecoder) {
                    throw IllegalStateException("Unsupported audio format ($mime).")
                }
            }

            val channelCount = if (selectedFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                selectedFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
            } else {
                1
            }

            var durationMs = if (selectedFormat.containsKey(MediaFormat.KEY_DURATION)) {
                (selectedFormat.getLong(MediaFormat.KEY_DURATION) / 1_000L).coerceAtLeast(0L)
            } else {
                0L
            }

            if (durationMs <= 0L) {
                durationMs = runCatching {
                    MediaMetadataRetriever().also { retriever = it }.run {
                        setDataSource(file.absolutePath)
                        extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    }
                }.getOrDefault(0L).coerceAtLeast(0L)
            }

            return AudioProbeResult(durationMs = durationMs, channelCount = channelCount)
        } finally {
            runCatching { extractor.release() }
            runCatching { retriever?.release() }
        }
    }

    private fun normalizeTask(task: String): String =
        if (task.trim().lowercase(Locale.ROOT) == "translate") "translate" else "transcribe"

    private data class AudioProbeResult(
        val durationMs: Long,
        val channelCount: Int,
    )

    companion object {
        private const val RECORDINGS_DIR_NAME = "recordings"
        private const val COPY_BUFFER_BYTES = 64 * 1024
        private const val MAX_DERIVED_TITLE_LENGTH = 80

        val PICKER_MIME_TYPES: Array<String> = arrayOf("audio/*", "application/ogg")

        private val KNOWN_AUDIO_EXTENSIONS = setOf(
            "ogg", "oga", "opus", "m4a", "aac", "mp3", "wav", "flac", "amr", "3gp", "3ga", "webm", "mp4", "mka",
        )

        private val MULTI_WHITESPACE_REGEX = Regex("\\s+")

        fun resolveFileExtension(displayName: String?, mimeType: String?): String {
            val cleanName = displayName?.trim()?.substringAfterLast('/')?.substringAfterLast('\\').orEmpty()
            val dotIndex = cleanName.lastIndexOf('.')
            if (dotIndex > 0 && dotIndex < cleanName.lastIndex) {
                val ext = cleanName.substring(dotIndex + 1).lowercase(Locale.ROOT)
                if (ext in KNOWN_AUDIO_EXTENSIONS) {
                    return ext
                }
            }
            val normalizedMime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return when (normalizedMime) {
                "audio/mpeg", "audio/mp3" -> "mp3"
                "audio/mp4", "audio/x-m4a", "audio/m4a" -> "m4a"
                "audio/aac", "audio/aacp" -> "aac"
                "audio/ogg", "application/ogg" -> "ogg"
                "audio/opus" -> "opus"
                "audio/wav", "audio/x-wav", "audio/wave" -> "wav"
                "audio/flac", "audio/x-flac" -> "flac"
                "audio/amr", "audio/3gpp-amr" -> "amr"
                "audio/3gpp" -> "3gp"
                "audio/webm" -> "webm"
                "audio/x-matroska" -> "mka"
                else -> "ogg"
            }
        }

        fun deriveTitleFromFileName(displayName: String?): String? {
            val rawName = displayName?.trim()?.substringAfterLast('/')?.substringAfterLast('\\').orEmpty()
            if (rawName.isEmpty()) return null
            val dotIndex = rawName.lastIndexOf('.')
            val stem = if (dotIndex >= 0) rawName.substring(0, dotIndex) else rawName
            val cleaned = stem
                .replace('_', ' ')
                .replace(MULTI_WHITESPACE_REGEX, " ")
                .trim()
            if (cleaned.isEmpty() || cleaned.none(Char::isLetterOrDigit)) return null
            return cleaned.take(MAX_DERIVED_TITLE_LENGTH).trimEnd()
        }

        fun extractSharedAudioUris(intent: Intent?): List<Uri> {
            val action = intent?.action ?: return emptyList()
            if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) {
                return emptyList()
            }
            val uris = LinkedHashSet<Uri>()
            when (action) {
                Intent.ACTION_SEND -> {
                    IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                        ?.let(uris::add)
                }
                Intent.ACTION_SEND_MULTIPLE -> {
                    IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                        ?.forEach { uris.add(it) }
                }
            }
            intent.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i)?.uri?.let(uris::add)
                }
            }
            return uris.toList()
        }
    }
}
