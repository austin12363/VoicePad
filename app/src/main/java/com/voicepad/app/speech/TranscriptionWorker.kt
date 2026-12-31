package com.voicepad.app.speech

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.voicepad.app.R
import com.voicepad.app.audio.AudioChunk
import com.voicepad.app.audio.AudioChunker
import com.voicepad.app.audio.AudioResampler
import com.voicepad.app.audio.OpusToPcmDecoder
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.data.db.decodeSegments
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.DeviceTier
import com.voicepad.app.model.WhisperLanguages
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first

class TranscriptionWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    private val notificationManager: NotificationManager =
        appContext.getSystemService(NotificationManager::class.java)

    override suspend fun doWork(): Result {
        val recordingId = inputData.getString(KEY_RECORDING_ID)?.trim().orEmpty()
        if (recordingId.isEmpty()) {
            Log.w(TAG, "Missing recording id in TranscriptionWorker input data")
            return Result.failure()
        }
        val cleanupOnly = inputData.getBoolean(KEY_CLEANUP_ONLY, false)
        val requestedLanguage = WhisperEngine.normalizeLanguage(
            inputData.getString(KEY_LANGUAGE).orEmpty(),
        )
        val requestedSpec = WhisperLanguages.parseLanguageSpec(requestedLanguage)
        val requestedTask = WhisperEngine.normalizeTask(
            inputData.getString(KEY_TASK).orEmpty(),
        )

        SpeechRuntimeDependencies.ensureInitialized(applicationContext)
        val repository = SpeechRuntimeDependencies.recordingRepository
            ?: return Result.failure()
        val modelManager = SpeechRuntimeDependencies.modelManager
            ?: return Result.failure()
        val whisperEngine = SpeechRuntimeDependencies.whisperEngine
            ?: return Result.failure()
        val transcriptCleanerEngine = SpeechRuntimeDependencies.transcriptCleanerEngine
            ?: return Result.failure()

        val capabilities = modelManager.deviceCapabilities
        val prefs = runCatching {
            UserPreferencesRepository(applicationContext).preferencesFlow.first()
        }.getOrNull()
        val targetVariant = prefs?.resolvedWhisperVariant(capabilities)
            ?: modelManager.activeVariant
        val cleanupEnabled = prefs?.resolvedCleanupEnabled(capabilities) ?: false
        val cleanupModel = prefs?.resolvedCleanupModel(capabilities)
        modelManager.setActiveVariant(targetVariant)
        modelManager.setActiveCleanupModel(cleanupModel)

        val recording = repository.getById(recordingId) ?: return Result.success()

        ensureNotificationChannel()
        promoteToForeground(
            title = recording.title,
            contentText = if (cleanupOnly) {
                "Polishing transcript…"
            } else {
                "Preparing audio for transcription…"
            },
            progress = 0,
            max = 0,
            indeterminate = true,
        )

        return try {
            val segments: MutableList<TranscriptSegment>
            val resolvedLanguage: String
            val resolvedTask: String

            if (cleanupOnly) {
                segments = decodeSegments(recording.segmentsJson).toMutableList()
                resolvedLanguage = recording.languageCode
                resolvedTask = recording.task
                if (segments.isEmpty()) {
                    repository.saveTranscriptionResult(
                        id = recordingId,
                        segments = emptyList(),
                        languageCode = resolvedLanguage,
                        task = resolvedTask,
                    )
                    return Result.success()
                }
            } else {
                repository.updateTranscriptionProgress(
                    id = recordingId,
                    status = TranscriptionStatus.TRANSCRIBING,
                    progressChunk = 0,
                    totalChunks = 0,
                    errorMessage = null,
                )

                if (!modelManager.areModelsPresent(targetVariant)) {
                    repository.updateTranscriptionProgress(
                        id = recordingId,
                        status = TranscriptionStatus.FAILED,
                        progressChunk = 0,
                        totalChunks = 0,
                        errorMessage = "${targetVariant.displayName} is not downloaded. Please download it in Settings.",
                    )
                    return Result.failure()
                }

                val audioFile = File(recording.filePath)
                if (!audioFile.isFile) {
                    repository.updateTranscriptionProgress(
                        id = recordingId,
                        status = TranscriptionStatus.FAILED,
                        progressChunk = 0,
                        totalChunks = 0,
                        errorMessage = "Recording audio file could not be found.",
                    )
                    return Result.failure()
                }

                currentCoroutineContext().ensureActive()
                val isLowRamTier = capabilities.tier == DeviceTier.ENTRY_LOW_RAM
                val chunks = loadResampledChunks(audioFile)
                currentCoroutineContext().ensureActive()

                if (chunks.isEmpty()) {
                    resolvedLanguage = requestedLanguage.ifBlank { recording.languageCode }
                    repository.saveTranscriptionResult(
                        id = recordingId,
                        segments = emptyList(),
                        languageCode = resolvedLanguage,
                        task = requestedTask,
                    )
                    return Result.success()
                }

                segments = mutableListOf()
                val detectedLanguageCounts = linkedMapOf<String, Int>()
                val totalChunks = chunks.size

                for (i in chunks.indices) {
                    currentCoroutineContext().ensureActive()
                    val chunk = chunks[i] ?: continue
                    repository.updateTranscriptionProgress(
                        id = recordingId,
                        status = TranscriptionStatus.TRANSCRIBING,
                        progressChunk = chunk.index,
                        totalChunks = totalChunks,
                        errorMessage = null,
                    )
                    updateNotification(
                        title = recording.title,
                        contentText = "Transcribing part ${chunk.index + 1} of $totalChunks…",
                        progress = chunk.index,
                        max = totalChunks,
                        indeterminate = false,
                    )

                    val chunkResult = whisperEngine.transcribeChunk(
                        samples16k = chunk.samples,
                        language = requestedLanguage,
                        task = requestedTask,
                        variant = targetVariant,
                    )

                    // Release PCM chunk array immediately on low-RAM devices to keep heap flat.
                    if (isLowRamTier) {
                        chunks[i] = null
                    }

                    if (
                        chunkResult.text.isNotBlank() &&
                        !WhisperEngine.isLikelyHallucination(chunkResult.text)
                    ) {
                        segments += TranscriptSegment(
                            startMs = chunk.startMs,
                            endMs = chunk.endMs,
                            text = chunkResult.text,
                            languageCode = chunkResult.detectedLanguage,
                        )
                        if (chunkResult.detectedLanguage.isNotBlank()) {
                            detectedLanguageCounts[chunkResult.detectedLanguage] =
                                (detectedLanguageCounts[chunkResult.detectedLanguage] ?: 0) + 1
                        }
                    }
                }

                if (isLowRamTier) {
                    whisperEngine.release()
                }

                resolvedLanguage = when (requestedSpec) {
                    is WhisperLanguages.LanguageSpec.CodeSwitch -> requestedLanguage
                    is WhisperLanguages.LanguageSpec.Fixed -> requestedSpec.code
                    WhisperLanguages.LanguageSpec.Auto -> resolveAutoLanguageCode(detectedLanguageCounts)
                }
                resolvedTask = requestedTask
            }

            val finalSegments = if (
                cleanupEnabled &&
                cleanupModel != null &&
                modelManager.isCleanupModelPresent(cleanupModel) &&
                segments.isNotEmpty()
            ) {
                updateNotification(
                    title = recording.title,
                    contentText = "Polishing transcript with ${cleanupModel.shortLabel}…",
                    progress = 0,
                    max = segments.size,
                    indeterminate = true,
                )
                transcriptCleanerEngine.cleanSegments(
                    segments = segments,
                    model = cleanupModel,
                    onProgress = { completed, total ->
                        updateNotification(
                            title = recording.title,
                            contentText = "Polishing transcript with ${cleanupModel.shortLabel} ($completed/$total)…",
                            progress = completed,
                            max = total.coerceAtLeast(1),
                            indeterminate = false,
                        )
                    },
                )
            } else {
                segments
            }

            repository.saveTranscriptionResult(
                id = recordingId,
                segments = finalSegments,
                languageCode = resolvedLanguage,
                task = resolvedTask,
            )
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Transcription failed for recording $recordingId", t)
            val message = t.message?.takeIf { it.isNotBlank() }
                ?: "Transcription failed unexpectedly."
            runCatching {
                repository.updateTranscriptionProgress(
                    id = recordingId,
                    status = TranscriptionStatus.FAILED,
                    progressChunk = 0,
                    totalChunks = 0,
                    errorMessage = message,
                )
            }
            Result.failure()
        }
    }

    /**
     * Scopes the full decoded audio buffer and resampled 16 kHz buffer separately so
     * they can be reclaimed immediately once sliced into `<= 15s` utterance chunks.
     */
    private fun loadResampledChunks(audioFile: File): MutableList<AudioChunk?> {
        val samples16k = run {
            val decoded = OpusToPcmDecoder.decodeOggOpus(audioFile)
            AudioResampler.resampleTo16kHz(decoded.samples, decoded.sampleRate)
        }
        return AudioChunker.chunkByUtterances(samples16k).toMutableList()
    }

    private fun ensureNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            applicationContext.getString(R.string.channel_transcription_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = applicationContext.getString(R.string.channel_transcription_description)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private suspend fun promoteToForeground(
        title: String,
        contentText: String,
        progress: Int,
        max: Int,
        indeterminate: Boolean,
    ) {
        val notification = buildNotification(title, contentText, progress, max, indeterminate)
        val foregroundInfo = ForegroundInfo(
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        try {
            setForeground(foregroundInfo)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to promote transcription worker to foreground", t)
        }
    }

    private fun updateNotification(
        title: String,
        contentText: String,
        progress: Int,
        max: Int,
        indeterminate: Boolean,
    ) {
        runCatching {
            notificationManager.notify(
                NOTIFICATION_ID,
                buildNotification(title, contentText, progress, max, indeterminate),
            )
        }
    }

    private fun buildNotification(
        title: String,
        contentText: String,
        progress: Int,
        max: Int,
        indeterminate: Boolean,
    ): Notification {
        val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        return NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(title.ifBlank { applicationContext.getString(R.string.app_name) })
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(max, progress, indeterminate)
            .addAction(0, applicationContext.getString(R.string.notification_cancel), cancelIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "voicepad_transcription"
        const val NOTIFICATION_ID = 2002
        const val UNIQUE_WORK_NAME = "voicepad_transcription_queue"

        const val KEY_RECORDING_ID = "recording_id"
        const val KEY_LANGUAGE = "language"
        const val KEY_TASK = "task"
        const val KEY_CLEANUP_ONLY = "cleanup_only"

        private const val TAG = "TranscriptionWorker"

        internal fun resolveAutoLanguageCode(counts: Map<String, Int>): String {
            if (counts.isEmpty()) return ""
            val sorted = counts.entries.sortedByDescending { it.value }
            val total = counts.values.sum().coerceAtLeast(1)
            if (sorted.size >= 2 && (sorted[1].value.toFloat() / total.toFloat()) >= 0.25f) {
                return "${sorted[0].key},${sorted[1].key}"
            }
            return sorted[0].key
        }

        fun enqueue(
            context: Context,
            recordingId: String,
            language: String,
            task: String,
        ) {
            val request = OneTimeWorkRequestBuilder<TranscriptionWorker>()
                .setInputData(
                    workDataOf(
                        KEY_RECORDING_ID to recordingId,
                        KEY_LANGUAGE to WhisperEngine.normalizeLanguage(language),
                        KEY_TASK to WhisperEngine.normalizeTask(task),
                        KEY_CLEANUP_ONLY to false,
                    ),
                )
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }

        fun enqueueCleanupOnly(
            context: Context,
            recordingId: String,
        ) {
            val request = OneTimeWorkRequestBuilder<TranscriptionWorker>()
                .setInputData(
                    workDataOf(
                        KEY_RECORDING_ID to recordingId,
                        KEY_CLEANUP_ONLY to true,
                    ),
                )
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }
}
