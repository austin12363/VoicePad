package com.voicepad.app.model

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.voicepad.app.BuildConfig
import com.voicepad.app.R
import com.voicepad.app.speech.SpeechRuntimeDependencies
import com.voicepad.app.util.VoicePadNotifications
import com.voicepad.app.util.formatMbProgress
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class ModelDownloadWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    private val notificationManager: NotificationManager =
        appContext.getSystemService(NotificationManager::class.java)

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    override suspend fun doWork(): Result {
        SpeechRuntimeDependencies.ensureInitialized(applicationContext)
        val modelManager = SpeechRuntimeDependencies.modelManager ?: ModelManager(applicationContext)
        val forceRedownload = inputData.getBoolean(KEY_FORCE_REDOWNLOAD, false)
        val variant = WhisperModelVariant.fromName(inputData.getString(KEY_MODEL_VARIANT))

        VoicePadNotifications.ensureLiveChannels(applicationContext)
        promoteToForeground(
            variant = variant,
            contentText = "Preparing ${variant.shortLabel} model download…",
            progressBytes = 0L,
            totalBytes = variant.totalBytes,
            indeterminate = true,
        )

        return try {
            withContext(Dispatchers.IO) {
                val dir = ModelConfig.modelDir(applicationContext, variant)
                if (!dir.exists() && !dir.mkdirs()) {
                    throw IOException("Unable to create model storage directory.")
                }

                if (forceRedownload) {
                    variant.requiredFiles.forEach { spec ->
                        ModelConfig.modelFile(applicationContext, spec, variant).delete()
                        ModelConfig.partFile(applicationContext, spec, variant).delete()
                    }
                }

                val files = variant.requiredFiles
                var completedBytes = 0L
                var usingFallback = false

                files.forEachIndexed { index, spec ->
                    currentCoroutineContext().ensureActive()
                    val finalFile = ModelConfig.modelFile(applicationContext, spec, variant)
                    val partFile = ModelConfig.partFile(applicationContext, spec, variant)

                    if (!forceRedownload && finalFile.isFile && finalFile.length() == spec.expectedBytes) {
                        emitVerifying(modelManager, variant, spec.fileName)
                        val existingSha = modelManager.computeSha256(finalFile)
                        if (existingSha.equals(spec.expectedSha256, ignoreCase = true)) {
                            completedBytes += spec.expectedBytes
                            return@forEachIndexed
                        }
                        finalFile.delete()
                    }

                    usingFallback = downloadAndVerifySpec(
                        modelManager = modelManager,
                        variant = variant,
                        spec = spec,
                        partFile = partFile,
                        finalFile = finalFile,
                        fileIndex = index,
                        totalFiles = files.size,
                        completedBytesBefore = completedBytes,
                        alreadyUsingFallback = usingFallback,
                    )
                    completedBytes += spec.expectedBytes
                }

                modelManager.setActiveVariant(variant)
                modelManager.updateDownloadState(ModelDownloadState.Ready)
                Result.success()
            }
        } catch (e: CancellationException) {
            modelManager.updateDownloadState(
                if (modelManager.areModelsPresent(modelManager.activeVariant)) {
                    ModelDownloadState.Ready
                } else {
                    ModelDownloadState.Idle
                },
            )
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Model download failed for ${variant.displayName}", t)
            val message = t.message?.takeIf { it.isNotBlank() }
                ?: "Model download failed. Please check your connection and retry."
            modelManager.updateDownloadState(ModelDownloadState.Error(message))
            Result.failure()
        }
    }

    private suspend fun downloadAndVerifySpec(
        modelManager: ModelManager,
        variant: WhisperModelVariant,
        spec: ModelFileSpec,
        partFile: File,
        finalFile: File,
        fileIndex: Int,
        totalFiles: Int,
        completedBytesBefore: Long,
        alreadyUsingFallback: Boolean,
    ): Boolean {
        val sources = listOf(
            ModelConfig.primaryUrl(spec.fileName) to false,
            ModelConfig.fallbackUrl(variant, spec.fileName) to true,
        )

        var lastError: Throwable? = null
        var usingFallback = alreadyUsingFallback

        for ((url, isFallbackSource) in sources) {
            if (isFallbackSource) {
                usingFallback = true
            } else if (alreadyUsingFallback) {
                continue
            }

            try {
                downloadResumable(
                    modelManager = modelManager,
                    variant = variant,
                    url = url,
                    spec = spec,
                    partFile = partFile,
                    fileIndex = fileIndex,
                    totalFiles = totalFiles,
                    completedBytesBefore = completedBytesBefore,
                    usingFallback = usingFallback,
                )

                currentCoroutineContext().ensureActive()
                emitVerifying(modelManager, variant, spec.fileName)

                val actualSize = partFile.length()
                if (actualSize != spec.expectedBytes) {
                    partFile.delete()
                    throw IOException(
                        "Downloaded size mismatch for ${spec.fileName} " +
                            "(expected ${spec.expectedBytes} bytes, got $actualSize bytes).",
                    )
                }

                val actualSha = modelManager.computeSha256(partFile)
                if (!actualSha.equals(spec.expectedSha256, ignoreCase = true)) {
                    partFile.delete()
                    throw IOException(
                        "Checksum verification failed for ${spec.fileName}.",
                    )
                }

                atomicMove(partFile, finalFile)
                return usingFallback
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                lastError = t
                if (!isFallbackSource) {
                    Log.w(TAG, "Primary download failed for ${spec.fileName}, switching to fallback", t)
                } else {
                    Log.e(TAG, "Fallback download failed for ${spec.fileName}", t)
                }
            }
        }

        throw IOException(
            buildString {
                append("Unable to download ${spec.fileName}. ")
                append(lastError?.message?.takeIf { it.isNotBlank() } ?: "Please retry later.")
            },
            lastError,
        )
    }

    private suspend fun downloadResumable(
        modelManager: ModelManager,
        variant: WhisperModelVariant,
        url: String,
        spec: ModelFileSpec,
        partFile: File,
        fileIndex: Int,
        totalFiles: Int,
        completedBytesBefore: Long,
        usingFallback: Boolean,
        allowRangeRetry: Boolean = true,
    ) {
        if (partFile.exists() && partFile.length() > spec.expectedBytes) {
            partFile.delete()
        }

        val existingBytes = if (partFile.isFile) partFile.length() else 0L
        if (existingBytes == spec.expectedBytes) {
            return
        }

        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", "VoicePad/${BuildConfig.VERSION_NAME}")
        if (existingBytes > 0L) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
        }

        httpClient.newCall(requestBuilder.build()).execute().use { response ->
            val code = response.code
            when {
                code == HTTP_RANGE_NOT_SATISFIABLE -> {
                    if (partFile.isFile && partFile.length() == spec.expectedBytes) {
                        return
                    }
                    partFile.delete()
                    if (allowRangeRetry) {
                        downloadResumable(
                            modelManager = modelManager,
                            variant = variant,
                            url = url,
                            spec = spec,
                            partFile = partFile,
                            fileIndex = fileIndex,
                            totalFiles = totalFiles,
                            completedBytesBefore = completedBytesBefore,
                            usingFallback = usingFallback,
                            allowRangeRetry = false,
                        )
                        return
                    }
                    throw IOException("Server rejected resume request (HTTP 416) for ${spec.fileName}.")
                }

                code != HTTP_OK && code != HTTP_PARTIAL_CONTENT -> {
                    throw IOException("HTTP $code while downloading ${spec.fileName}.")
                }
            }

            val append = code == HTTP_PARTIAL_CONTENT && existingBytes > 0L &&
                isValidPartialRange(response.header("Content-Range"), existingBytes)

            if (code == HTTP_PARTIAL_CONTENT && existingBytes > 0L && !append) {
                partFile.delete()
                if (allowRangeRetry) {
                    downloadResumable(
                        modelManager = modelManager,
                        variant = variant,
                        url = url,
                        spec = spec,
                        partFile = partFile,
                        fileIndex = fileIndex,
                        totalFiles = totalFiles,
                        completedBytesBefore = completedBytesBefore,
                        usingFallback = usingFallback,
                        allowRangeRetry = false,
                    )
                    return
                }
                throw IOException("Invalid Content-Range header while resuming ${spec.fileName}.")
            }

            var fileBytes = if (append) existingBytes else 0L
            emitDownloading(
                modelManager = modelManager,
                variant = variant,
                downloadedBytes = (completedBytesBefore + fileBytes).coerceAtMost(variant.totalBytes),
                currentFileName = spec.fileName,
                fileIndex = fileIndex,
                totalFiles = totalFiles,
                usingFallback = usingFallback,
            )

            val body = response.body
            var lastEmitMs = SystemClock.elapsedRealtime()
            val buffer = ByteArray(STREAM_BUFFER_BYTES)

            body.byteStream().use { input ->
                FileOutputStream(partFile, append).buffered(STREAM_BUFFER_BYTES).use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        fileBytes += read

                        val nowMs = SystemClock.elapsedRealtime()
                        if (nowMs - lastEmitMs >= PROGRESS_THROTTLE_MS) {
                            lastEmitMs = nowMs
                            emitDownloading(
                                modelManager = modelManager,
                                variant = variant,
                                downloadedBytes = (completedBytesBefore + fileBytes)
                                    .coerceAtMost(variant.totalBytes),
                                currentFileName = spec.fileName,
                                fileIndex = fileIndex,
                                totalFiles = totalFiles,
                                usingFallback = usingFallback,
                            )
                        }
                    }
                    output.flush()
                }
            }

            emitDownloading(
                modelManager = modelManager,
                variant = variant,
                downloadedBytes = (completedBytesBefore + fileBytes).coerceAtMost(variant.totalBytes),
                currentFileName = spec.fileName,
                fileIndex = fileIndex,
                totalFiles = totalFiles,
                usingFallback = usingFallback,
            )
        }
    }

    private fun isValidPartialRange(contentRange: String?, expectedStart: Long): Boolean {
        if (contentRange.isNullOrBlank()) return true
        return contentRange.trim().startsWith("bytes $expectedStart-")
    }

    private fun emitDownloading(
        modelManager: ModelManager,
        variant: WhisperModelVariant,
        downloadedBytes: Long,
        currentFileName: String,
        fileIndex: Int,
        totalFiles: Int,
        usingFallback: Boolean,
    ) {
        modelManager.updateDownloadState(
            ModelDownloadState.Downloading(
                downloadedBytes = downloadedBytes,
                totalBytes = variant.totalBytes,
                currentFileName = currentFileName,
                currentFileIndex = fileIndex,
                totalFiles = totalFiles,
                usingFallback = usingFallback,
                variant = variant,
            ),
        )
        val progressText = buildString {
            append(formatMbProgress(downloadedBytes, variant.totalBytes))
            if (usingFallback) append(" (mirror)")
        }
        updateNotification(
            variant = variant,
            contentText = progressText,
            progressBytes = downloadedBytes,
            totalBytes = variant.totalBytes,
            indeterminate = false,
        )
    }

    private fun emitVerifying(
        modelManager: ModelManager,
        variant: WhisperModelVariant,
        fileName: String,
    ) {
        modelManager.updateDownloadState(ModelDownloadState.Verifying(fileName, variant = variant))
        updateNotification(
            variant = variant,
            contentText = "Verifying $fileName…",
            progressBytes = 0L,
            totalBytes = variant.totalBytes,
            indeterminate = true,
        )
    }

    private fun atomicMove(source: File, destination: File) {
        try {
            Files.move(
                source.toPath(),
                destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(
                source.toPath(),
                destination.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }

    private suspend fun promoteToForeground(
        variant: WhisperModelVariant,
        contentText: String,
        progressBytes: Long,
        totalBytes: Long,
        indeterminate: Boolean,
    ) {
        val notification = buildNotification(variant, contentText, progressBytes, totalBytes, indeterminate)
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
            Log.w(TAG, "Unable to promote download worker to foreground", t)
        }
    }

    private fun updateNotification(
        variant: WhisperModelVariant,
        contentText: String,
        progressBytes: Long,
        totalBytes: Long,
        indeterminate: Boolean,
    ) {
        runCatching {
            notificationManager.notify(
                NOTIFICATION_ID,
                buildNotification(variant, contentText, progressBytes, totalBytes, indeterminate),
            )
        }
    }

    private fun buildNotification(
        variant: WhisperModelVariant,
        contentText: String,
        progressBytes: Long,
        totalBytes: Long,
        indeterminate: Boolean,
    ): Notification {
        val max = 1_000
        val current = if (totalBytes > 0L) {
            ((progressBytes.toDouble() / totalBytes.toDouble()) * max).toInt().coerceIn(0, max)
        } else {
            0
        }
        val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val contentIntent = VoicePadNotifications.createOpenPendingIntent(
            context = applicationContext,
            destination = VoicePadNotifications.NotificationDestination.SettingsSpeech,
            requestCode = REQUEST_CODE_OPEN_SETTINGS,
        )
        val builder = NotificationCompat.Builder(
            applicationContext,
            VoicePadNotifications.CHANNEL_DOWNLOADS_LIVE,
        )
            .setSmallIcon(R.drawable.ic_notif_download)
            .setContentTitle("Downloading ${variant.shortLabel} model")
            .setContentText(contentText)
            .setContentIntent(contentIntent)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, applicationContext.getString(R.string.notification_cancel), cancelIntent)

        return VoicePadNotifications.applyLiveProgress(
            builder = builder,
            progress = current,
            max = max,
            indeterminate = indeterminate,
            shortCriticalText = VoicePadNotifications.formatCriticalPercent(
                progress = current,
                max = max,
                indeterminate = indeterminate,
                fallbackLabel = "Check",
            ),
        ).build()
    }

    companion object {
        const val CHANNEL_ID = VoicePadNotifications.CHANNEL_DOWNLOADS_LIVE
        const val NOTIFICATION_ID = 2001
        private const val REQUEST_CODE_OPEN_SETTINGS = 2001
        const val UNIQUE_WORK_NAME = "voicepad_model_download"
        const val KEY_FORCE_REDOWNLOAD = "force_redownload"
        const val KEY_MODEL_VARIANT = "model_variant"

        private const val TAG = "ModelDownloadWorker"
        private const val CONNECT_TIMEOUT_SECONDS = 30L
        private const val READ_TIMEOUT_SECONDS = 60L
        private const val STREAM_BUFFER_BYTES = 64 * 1024
        private const val PROGRESS_THROTTLE_MS = 150L
        private const val HTTP_OK = 200
        private const val HTTP_PARTIAL_CONTENT = 206
        private const val HTTP_RANGE_NOT_SATISFIABLE = 416

        fun enqueue(
            context: Context,
            variant: WhisperModelVariant = WhisperModelVariant.SMALL,
            forceRedownload: Boolean = false,
        ) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
                .setConstraints(constraints)
                .setInputData(
                    workDataOf(
                        KEY_FORCE_REDOWNLOAD to forceRedownload,
                        KEY_MODEL_VARIANT to variant.name,
                    ),
                )
                .build()
            val policy = if (forceRedownload) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, policy, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
