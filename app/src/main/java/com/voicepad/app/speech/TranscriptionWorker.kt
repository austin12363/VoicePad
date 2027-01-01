package com.voicepad.app.speech

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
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
import com.voicepad.app.audio.WaveformNormalizer
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.data.db.TranscriptionStatus
import com.voicepad.app.data.db.buildFullTranscript
import com.voicepad.app.data.db.encodeWaveformPeaks
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.DeviceTier
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.util.TitleGenerator
import com.voicepad.app.util.VoicePadNotifications
import com.voicepad.app.util.WordTimingEstimator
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
        val speakerDiarizer = SpeechRuntimeDependencies.speakerDiarizerEngine
        val neuralVad = SpeechRuntimeDependencies.neuralVadEngine

        val capabilities = modelManager.deviceCapabilities
        val prefs = runCatching {
            UserPreferencesRepository(applicationContext).preferencesFlow.first()
        }.getOrNull()
        val tuning = prefs?.whisperTuning ?: WhisperTuningConfig()
        val targetVariant = prefs?.resolvedWhisperVariant(capabilities)
            ?: modelManager.activeVariant
        modelManager.setActiveVariant(targetVariant)

        val recording = repository.getById(recordingId) ?: return Result.success()

        VoicePadNotifications.ensureLiveChannels(applicationContext)
        promoteToForeground(
            recordingId = recordingId,
            title = recording.title,
            contentText = "Preparing audio…",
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

            if (!modelManager.areModelsPresent(targetVariant)) {
                val errorMessage = "${targetVariant.displayName} is not downloaded. Please download it in Settings."
                repository.updateTranscriptionProgress(
                    id = recordingId,
                    status = TranscriptionStatus.FAILED,
                    progressChunk = 0,
                    totalChunks = 0,
                    errorMessage = errorMessage,
                )
                postFailureNotification(
                    recordingId = recordingId,
                    title = recording.title,
                    errorMessage = errorMessage,
                )
                return Result.failure()
            }

            val audioFile = File(recording.filePath)
            if (!audioFile.isFile) {
                val errorMessage = "Recording audio file could not be found."
                repository.updateTranscriptionProgress(
                    id = recordingId,
                    status = TranscriptionStatus.FAILED,
                    progressChunk = 0,
                    totalChunks = 0,
                    errorMessage = errorMessage,
                )
                postFailureNotification(
                    recordingId = recordingId,
                    title = recording.title,
                    errorMessage = errorMessage,
                )
                return Result.failure()
            }

            currentCoroutineContext().ensureActive()
            val isLowRamTier = capabilities.tier == DeviceTier.ENTRY_LOW_RAM
            val needsWaveform = recording.waveformPeaksJson.isBlank() || recording.waveformPeaksJson == "[]"
            val loadedAudio = loadResampledChunksAndMetadata(
                audioFile = audioFile,
                tuning = tuning,
                computeWaveform = needsWaveform,
                neuralVad = neuralVad,
                releaseVadAfter = isLowRamTier,
            )
            currentCoroutineContext().ensureActive()

            if (recording.durationMs <= 0L || (needsWaveform && !loadedAudio.waveformPeaks.isNullOrEmpty())) {
                val resolvedDurationMs = if (recording.durationMs > 0L) {
                    recording.durationMs
                } else {
                    loadedAudio.decodedDurationMs
                }
                val resolvedPeaksJson = if (needsWaveform && !loadedAudio.waveformPeaks.isNullOrEmpty()) {
                    encodeWaveformPeaks(loadedAudio.waveformPeaks)
                } else {
                    recording.waveformPeaksJson
                }
                repository.updateAudioMetadata(
                    id = recordingId,
                    durationMs = resolvedDurationMs,
                    waveformPeaksJson = resolvedPeaksJson,
                )
            }

            val chunks = loadedAudio.chunks
            if (chunks.isEmpty()) {
                val resolvedLanguage = requestedLanguage.ifBlank { recording.languageCode }
                repository.saveTranscriptionResult(
                    id = recordingId,
                    segments = emptyList(),
                    languageCode = resolvedLanguage,
                    task = requestedTask,
                )
                postCompletionNotification(
                    recordingId = recordingId,
                    title = recording.title,
                    snippet = applicationContext.getString(R.string.notification_no_speech),
                )
                return Result.success()
            }

            val speakerClusterer = if (
                tuning.speakerIdentificationEnabled &&
                speakerDiarizer != null &&
                speakerDiarizer.isModelPresent()
            ) {
                SpeakerClusterer(similarityThreshold = tuning.speakerSensitivityThreshold)
            } else {
                null
            }

            val segments = mutableListOf<TranscriptSegment>()
            val detectedLanguageCounts = linkedMapOf<String, Int>()
            val totalChunks = chunks.size
            val totalAudioMs = chunks
                .sumOf { ((it?.endMs ?: 0L) - (it?.startMs ?: 0L)).coerceAtLeast(1L) }
                .coerceAtLeast(1L)
            var completedAudioMs = 0L

            repository.updateTranscriptionProgress(
                id = recordingId,
                status = TranscriptionStatus.TRANSCRIBING,
                progressChunk = 0,
                totalChunks = 100,
                errorMessage = null,
            )
            updateNotification(
                recordingId = recordingId,
                title = recording.title,
                contentText = "Transcribing… 0%",
                progress = 0,
                max = 100,
                indeterminate = false,
            )

            try {
                for (i in chunks.indices) {
                    currentCoroutineContext().ensureActive()
                    val chunk = chunks[i] ?: continue

                    val chunkResult = whisperEngine.transcribeChunk(
                        samples16k = chunk.samples,
                        language = requestedLanguage,
                        task = requestedTask,
                        variant = targetVariant,
                        tuning = tuning,
                    )

                    val keepText = chunkResult.text.isNotBlank() && (
                        !tuning.filterHallucinations ||
                            !WhisperEngine.isLikelyHallucination(chunkResult.text)
                        )

                    val speakerLabel = if (keepText && speakerClusterer != null && speakerDiarizer != null) {
                        val embedding = runCatching {
                            speakerDiarizer.extractEmbedding(chunk.samples)
                        }.getOrNull()
                        if (embedding != null && embedding.isNotEmpty()) {
                            SpeakerClusterer.speakerDisplayLabel(
                                speakerClusterer.assignSpeaker(embedding),
                            )
                        } else {
                            null
                        }
                    } else {
                        null
                    }

                    val alignedTiming = if (keepText) {
                        WordTimingEstimator.alignWordsWithAudio(
                            segmentText = chunkResult.text,
                            samples16k = chunk.samples,
                            chunkStartMs = chunk.startMs,
                            chunkEndMs = chunk.endMs,
                            vadProbabilities = chunk.vadProbabilities,
                            vadFrameMs = chunk.vadFrameMs,
                        )
                    } else {
                        null
                    }

                    // Release PCM chunk array immediately on low-RAM devices to keep heap flat.
                    if (isLowRamTier) {
                        chunks[i] = null
                    }

                    completedAudioMs += (chunk.endMs - chunk.startMs).coerceAtLeast(1L)
                    val percent = computeWeightedProgressPercent(
                        completedAudioMs = completedAudioMs,
                        totalAudioMs = totalAudioMs,
                        completedChunks = i + 1,
                        totalChunks = totalChunks,
                    )

                    if (keepText && alignedTiming != null) {
                        segments += TranscriptSegment(
                            startMs = alignedTiming.trimmedStartMs,
                            endMs = alignedTiming.trimmedEndMs,
                            text = chunkResult.text,
                            languageCode = chunkResult.detectedLanguage,
                            speakerLabel = speakerLabel,
                            wordTimings = alignedTiming.wordTimings,
                        )
                        if (chunkResult.detectedLanguage.isNotBlank()) {
                            detectedLanguageCounts[chunkResult.detectedLanguage] =
                                (detectedLanguageCounts[chunkResult.detectedLanguage] ?: 0) + 1
                        }
                        val partialLanguage = when (requestedSpec) {
                            is WhisperLanguages.LanguageSpec.CodeSwitch -> requestedLanguage
                            is WhisperLanguages.LanguageSpec.Fixed -> requestedSpec.code
                            WhisperLanguages.LanguageSpec.Auto -> resolveAutoLanguageCode(detectedLanguageCounts)
                        }
                        // Stream each completed chunk immediately to Room so DetailScreen reveals it live.
                        repository.updatePartialTranscript(
                            id = recordingId,
                            segments = segments.toList(),
                            languageCode = partialLanguage,
                            progressChunk = percent,
                            totalChunks = 100,
                        )
                    } else {
                        repository.updateTranscriptionProgress(
                            id = recordingId,
                            status = TranscriptionStatus.TRANSCRIBING,
                            progressChunk = percent,
                            totalChunks = 100,
                            errorMessage = null,
                        )
                    }

                    updateNotification(
                        recordingId = recordingId,
                        title = recording.title,
                        contentText = "Transcribing… $percent%",
                        progress = percent,
                        max = 100,
                        indeterminate = false,
                    )
                }
            } finally {
                if (speakerDiarizer != null && speakerClusterer != null) {
                    runCatching { speakerDiarizer.release() }
                }
            }

            if (isLowRamTier) {
                whisperEngine.release()
            }

            val resolvedLanguage = when (requestedSpec) {
                is WhisperLanguages.LanguageSpec.CodeSwitch -> requestedLanguage
                is WhisperLanguages.LanguageSpec.Fixed -> requestedSpec.code
                WhisperLanguages.LanguageSpec.Auto -> resolveAutoLanguageCode(detectedLanguageCounts)
            }

            repository.saveTranscriptionResult(
                id = recordingId,
                segments = segments,
                languageCode = resolvedLanguage,
                task = requestedTask,
            )

            if (prefs?.autoTitleFromTranscript != false && !recording.isTitleUserEdited) {
                val fullText = buildFullTranscript(segments)
                val headline = TitleGenerator.deriveHeadlineFromTranscript(fullText)
                if (!headline.isNullOrBlank()) {
                    repository.applyAutoTitleIfNotUserEdited(recordingId, headline)
                }
                if (prefs?.useAiTitleGenerator == true && fullText.isNotBlank()) {
                    val aiTitleEngine = SpeechRuntimeDependencies.aiTitleEngine
                    if (aiTitleEngine != null && aiTitleEngine.isModelPresent()) {
                        val aiTitle = runCatching {
                            aiTitleEngine.generateTitle(fullText, whisperEngine)
                        }.getOrNull()
                        if (!aiTitle.isNullOrBlank()) {
                            repository.applyAutoTitleIfNotUserEdited(recordingId, aiTitle)
                        }
                    }
                }
            }
            val finalTitle = runCatching { repository.getById(recordingId)?.title }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: recording.title
            val fullText = buildFullTranscript(segments).trim()
            val snippet = fullText.ifBlank {
                applicationContext.getString(R.string.notification_no_speech)
            }
            postCompletionNotification(
                recordingId = recordingId,
                title = finalTitle,
                snippet = snippet,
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
            postFailureNotification(
                recordingId = recordingId,
                title = recording.title,
                errorMessage = message,
            )
            Result.failure()
        }
    }

    /**
     * Decodes audio via streaming 16 kHz resampling, optionally computes waveform peaks
     * for imported files, and slices into utterance chunks so the full PCM buffer is
     * immediately eligible for GC on return.
     */
    private suspend fun loadResampledChunksAndMetadata(
        audioFile: File,
        tuning: WhisperTuningConfig,
        computeWaveform: Boolean,
        neuralVad: NeuralVadEngine?,
        releaseVadAfter: Boolean,
    ): LoadedAudioChunks {
        val samples16k = OpusToPcmDecoder.decodeTo16kHz(audioFile)
        val decodedDurationMs = ((samples16k.size.toLong() * 1_000L) / AudioResampler.WHISPER_SAMPLE_RATE.toLong())
            .coerceAtLeast(1L)
        val peaks = if (computeWaveform) {
            WaveformNormalizer.computePeaksFromPcm(samples16k, targetBars = 64)
        } else {
            null
        }

        val vadCurve = try {
            neuralVad?.computeFrameProbabilities(samples16k)
        } finally {
            if (releaseVadAfter) {
                runCatching { neuralVad?.release() }
            }
        }

        val vadChunks = if (vadCurve != null && vadCurve.probabilities.isNotEmpty()) {
            AudioChunker.chunkByNeuralVad(
                samples16k = samples16k,
                vadProbabilities = vadCurve.probabilities,
                vadFrameMs = vadCurve.frameDurationMs,
                targetChunkSeconds = tuning.targetChunkSeconds,
                maxChunkSeconds = tuning.maxChunkSeconds,
                pauseMs = tuning.pauseMs,
            )
        } else {
            emptyList()
        }

        val chunks: MutableList<AudioChunk?> = if (vadChunks.isNotEmpty()) {
            vadChunks.toMutableList()
        } else {
            AudioChunker.chunkByUtterances(
                samples16k = samples16k,
                targetChunkSeconds = tuning.targetChunkSeconds,
                maxChunkSeconds = tuning.maxChunkSeconds,
                pauseMs = tuning.pauseMs,
            ).toMutableList()
        }
        return LoadedAudioChunks(
            chunks = chunks,
            decodedDurationMs = decodedDurationMs,
            waveformPeaks = peaks,
        )
    }

    private data class LoadedAudioChunks(
        val chunks: MutableList<AudioChunk?>,
        val decodedDurationMs: Long,
        val waveformPeaks: List<Float>?,
    )

    private suspend fun promoteToForeground(
        recordingId: String,
        title: String,
        contentText: String,
        progress: Int,
        max: Int,
        indeterminate: Boolean,
    ) {
        val notification = buildNotification(recordingId, title, contentText, progress, max, indeterminate)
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
        recordingId: String,
        title: String,
        contentText: String,
        progress: Int,
        max: Int,
        indeterminate: Boolean,
    ) {
        runCatching {
            notificationManager.notify(
                NOTIFICATION_ID,
                buildNotification(recordingId, title, contentText, progress, max, indeterminate),
            )
        }
    }

    private fun buildNotification(
        recordingId: String,
        title: String,
        contentText: String,
        progress: Int,
        max: Int,
        indeterminate: Boolean,
    ): Notification {
        val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val contentIntent = VoicePadNotifications.createOpenPendingIntent(
            context = applicationContext,
            destination = VoicePadNotifications.NotificationDestination.Detail(recordingId),
            requestCode = VoicePadNotifications.completionNotificationId(recordingId),
        )
        val builder = NotificationCompat.Builder(
            applicationContext,
            VoicePadNotifications.CHANNEL_TRANSCRIPTION_LIVE,
        )
            .setSmallIcon(R.drawable.ic_notif_transcribe)
            .setContentTitle(title.ifBlank { applicationContext.getString(R.string.app_name) })
            .setContentText(contentText)
            .setContentIntent(contentIntent)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, applicationContext.getString(R.string.notification_cancel), cancelIntent)

        return VoicePadNotifications.applyLiveProgress(
            builder = builder,
            progress = progress,
            max = max,
            indeterminate = indeterminate,
            shortCriticalText = VoicePadNotifications.formatCriticalPercent(
                progress = progress,
                max = max,
                indeterminate = indeterminate,
                fallbackLabel = "Sync",
            ),
        ).build()
    }

    private fun postCompletionNotification(
        recordingId: String,
        title: String,
        snippet: String,
    ) {
        if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) return
        runCatching {
            val notificationId = VoicePadNotifications.completionNotificationId(recordingId)
            val contentIntent = VoicePadNotifications.createOpenPendingIntent(
                context = applicationContext,
                destination = VoicePadNotifications.NotificationDestination.Detail(recordingId),
                requestCode = notificationId,
            )
            val displayTitle = title.ifBlank { applicationContext.getString(R.string.app_name) }
            val trimmedSnippet = snippet.trim()
            val collapsed = trimmedSnippet.take(140)
            val notification = NotificationCompat.Builder(
                applicationContext,
                VoicePadNotifications.CHANNEL_TRANSCRIPTION_DONE,
            )
                .setSmallIcon(R.drawable.ic_notif_transcribe)
                .setColor(VoicePadNotifications.VOICEPAD_NOTIFICATION_COLOR)
                .setContentTitle(applicationContext.getString(R.string.notification_transcript_ready))
                .setSubText(displayTitle)
                .setContentText(collapsed)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .setBigContentTitle(displayTitle)
                        .bigText(trimmedSnippet.take(500)),
                )
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .build()
            notificationManager.notify(notificationId, notification)
        }
    }

    private fun postFailureNotification(
        recordingId: String,
        title: String,
        errorMessage: String,
    ) {
        if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) return
        runCatching {
            val notificationId = VoicePadNotifications.completionNotificationId(recordingId)
            val contentIntent = VoicePadNotifications.createOpenPendingIntent(
                context = applicationContext,
                destination = VoicePadNotifications.NotificationDestination.Detail(recordingId),
                requestCode = notificationId,
            )
            val displayTitle = title.ifBlank { applicationContext.getString(R.string.app_name) }
            val notification = NotificationCompat.Builder(
                applicationContext,
                VoicePadNotifications.CHANNEL_TRANSCRIPTION_DONE,
            )
                .setSmallIcon(R.drawable.ic_notif_transcribe)
                .setColor(VoicePadNotifications.VOICEPAD_NOTIFICATION_COLOR)
                .setContentTitle(applicationContext.getString(R.string.notification_transcript_failed))
                .setSubText(displayTitle)
                .setContentText(errorMessage)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .setBigContentTitle(displayTitle)
                        .bigText(errorMessage),
                )
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_ERROR)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .build()
            notificationManager.notify(notificationId, notification)
        }
    }

    companion object {
        const val CHANNEL_ID = VoicePadNotifications.CHANNEL_TRANSCRIPTION_LIVE
        const val NOTIFICATION_ID = 2002
        const val UNIQUE_WORK_NAME = "voicepad_transcription_queue"

        const val KEY_RECORDING_ID = "recording_id"
        const val KEY_LANGUAGE = "language"
        const val KEY_TASK = "task"

        private const val TAG = "TranscriptionWorker"

        internal fun computeWeightedProgressPercent(
            completedAudioMs: Long,
            totalAudioMs: Long,
            completedChunks: Int,
            totalChunks: Int,
        ): Int {
            if (totalChunks <= 0) return 0
            if (completedChunks >= totalChunks) return 100
            if (completedChunks <= 0) return 0
            val raw = if (totalAudioMs > 0L) {
                ((completedAudioMs.coerceIn(0L, totalAudioMs) * 100L) / totalAudioMs).toInt()
            } else {
                ((completedChunks.toLong() * 100L) / totalChunks.toLong()).toInt()
            }
            return raw.coerceIn(1, 99)
        }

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
                    ),
                )
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }
}
