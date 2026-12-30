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
import com.voicepad.app.audio.AudioChunker
import com.voicepad.app.audio.AudioResampler
import com.voicepad.app.audio.OpusToPcmDecoder
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.data.db.TranscriptionStatus
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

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
        val requestedLanguage = WhisperEngine.normalizeLanguage(
            inputData.getString(KEY_LANGUAGE).orEmpty(),
        )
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

        val recording = repository.getById(recordingId) ?: return Result.success()

        ensureNotificationChannel()
        promoteToForeground(
            title = recording.title,
            contentText = "Preparing audio for transcription…",
            progress = 0,
            max = 0,
            indeterminate = true,
        )

        return try {
            repository.updateTranscriptionProgress(
                id = recordingId,
                status = TranscriptionStatus.TRANSCRIBING,
                progressChunk = 0,
                totalChunks = 0,
                errorMessage = null,
            )

            if (!modelManager.areModelsPresent()) {
                repository.updateTranscriptionProgress(
                    id = recordingId,
                    status = TranscriptionStatus.FAILED,
                    progressChunk = 0,
                    totalChunks = 0,
                    errorMessage = "Whisper speech model is not downloaded. Please download it in Settings.",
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
            val decoded = OpusToPcmDecoder.decodeOggOpus(audioFile)
            currentCoroutineContext().ensureActive()
            val samples16k = AudioResampler.resampleTo16kHz(decoded.samples, decoded.sampleRate)
            currentCoroutineContext().ensureActive()
            val chunks = AudioChunker.chunkForWhisper(samples16k)

            if (chunks.isEmpty()) {
                val resolvedLanguage = requestedLanguage.ifBlank { recording.languageCode }
                repository.saveTranscriptionResult(
                    id = recordingId,
                    segments = emptyList(),
                    languageCode = resolvedLanguage,
                    task = requestedTask,
                )
                return Result.success()
            }

            val segments = mutableListOf<TranscriptSegment>()
            val detectedLanguageCounts = linkedMapOf<String, Int>()

            chunks.forEach { chunk ->
                currentCoroutineContext().ensureActive()
                repository.updateTranscriptionProgress(
                    id = recordingId,
                    status = TranscriptionStatus.TRANSCRIBING,
                    progressChunk = chunk.index,
                    totalChunks = chunks.size,
                    errorMessage = null,
                )
                updateNotification(
                    title = recording.title,
                    contentText = "Transcribing part ${chunk.index + 1} of ${chunks.size}…",
                    progress = chunk.index,
                    max = chunks.size,
                    indeterminate = false,
                )

                val chunkResult = whisperEngine.transcribeChunk(
                    samples16k = chunk.samples,
                    language = requestedLanguage,
                    task = requestedTask,
                )

                if (chunkResult.text.isNotBlank()) {
                    segments += TranscriptSegment(
                        startMs = chunk.startMs,
                        endMs = chunk.endMs,
                        text = chunkResult.text,
                    )
                }

                if (requestedLanguage.isBlank() && chunkResult.detectedLanguage.isNotBlank()) {
                    detectedLanguageCounts[chunkResult.detectedLanguage] =
                        (detectedLanguageCounts[chunkResult.detectedLanguage] ?: 0) + 1
                }
            }

            val resolvedLanguage = if (requestedLanguage.isNotBlank()) {
                requestedLanguage
            } else {
                detectedLanguageCounts.maxByOrNull { it.value }?.key.orEmpty()
            }

            repository.saveTranscriptionResult(
                id = recordingId,
                segments = segments,
                languageCode = resolvedLanguage,
                task = requestedTask,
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

        private const val TAG = "TranscriptionWorker"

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
                    ),
                )
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }
}
