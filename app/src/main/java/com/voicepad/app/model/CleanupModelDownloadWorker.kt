package com.voicepad.app.model

import android.app.Notification
import android.app.NotificationChannel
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

class CleanupModelDownloadWorker(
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
        val model = CleanupLlmModel.fromNameOrNull(inputData.getString(KEY_CLEANUP_MODEL))
            ?: return Result.failure()

        if (!modelManager.isCleanupModelAllowed(model)) {
            modelManager.updateCleanupDownloadState(
                CleanupModelDownloadState.Error(
                    "${model.displayName} is not supported on " +
                        "${modelManager.deviceCapabilities.tier.displayName} devices " +
                        "(${modelManager.deviceCapabilities.formattedRamLabel()}).",
                ),
            )
            return Result.failure()
        }

        ensureNotificationChannel()
        promoteToForeground(
            model = model,
            contentText = "Preparing ${model.shortLabel} download…",
            progressBytes = 0L,
            totalBytes = model.fileSpec.expectedBytes,
            indeterminate = true,
        )

        return try {
            withContext(Dispatchers.IO) {
                val dir = ModelConfig.cleanupModelDir(applicationContext)
                if (!dir.exists() && !dir.mkdirs()) {
                    throw IOException("Unable to create cleanup model storage directory.")
                }

                val spec = model.fileSpec
                val finalFile = ModelConfig.cleanupModelFile(applicationContext, model)
                val partFile = ModelConfig.cleanupPartFile(applicationContext, model)

                if (forceRedownload) {
                    finalFile.delete()
                    partFile.delete()
                } else if (finalFile.isFile && finalFile.length() == spec.expectedBytes) {
                    emitVerifying(modelManager, model)
                    val existingSha = modelManager.computeSha256(finalFile)
                    if (existingSha.equals(spec.expectedSha256, ignoreCase = true)) {
                        modelManager.setActiveCleanupModel(model)
                        modelManager.updateCleanupDownloadState(CleanupModelDownloadState.Ready(model))
                        return@withContext Result.success()
                    }
                    finalFile.delete()
                }

                downloadAndVerify(
                    modelManager = modelManager,
                    model = model,
                    partFile = partFile,
                    finalFile = finalFile,
                )

                modelManager.setActiveCleanupModel(model)
                modelManager.updateCleanupDownloadState(CleanupModelDownloadState.Ready(model))
                Result.success()
            }
        } catch (e: CancellationException) {
            val active = modelManager.activeCleanupModel
            modelManager.updateCleanupDownloadState(
                if (active != null && modelManager.isCleanupModelPresent(active)) {
                    CleanupModelDownloadState.Ready(active)
                } else {
                    CleanupModelDownloadState.Idle
                },
            )
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Cleanup model download failed for ${model.displayName}", t)
            val message = t.message?.takeIf { it.isNotBlank() }
                ?: "Cleanup model download failed. Please check your connection and retry."
            modelManager.updateCleanupDownloadState(CleanupModelDownloadState.Error(message))
            Result.failure()
        }
    }

    private suspend fun downloadAndVerify(
        modelManager: ModelManager,
        model: CleanupLlmModel,
        partFile: File,
        finalFile: File,
    ) {
        val spec = model.fileSpec
        val sources = listOf(
            ModelConfig.primaryUrl(spec.fileName) to false,
            ModelConfig.cleanupFallbackUrl(model) to true,
        )

        var lastError: Throwable? = null
        for ((url, isFallbackSource) in sources) {
            try {
                downloadResumable(
                    modelManager = modelManager,
                    model = model,
                    url = url,
                    partFile = partFile,
                    usingFallback = isFallbackSource,
                )

                currentCoroutineContext().ensureActive()
                emitVerifying(modelManager, model)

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
                    throw IOException("Checksum verification failed for ${spec.fileName}.")
                }

                atomicMove(partFile, finalFile)
                return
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
        model: CleanupLlmModel,
        url: String,
        partFile: File,
        usingFallback: Boolean,
        allowRangeRetry: Boolean = true,
    ) {
        val spec = model.fileSpec
        if (partFile.exists() && partFile.length() > spec.expectedBytes) {
            partFile.delete()
        }

        val existingBytes = if (partFile.isFile) partFile.length() else 0L
        if (existingBytes == spec.expectedBytes) return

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
                    if (partFile.isFile && partFile.length() == spec.expectedBytes) return
                    partFile.delete()
                    if (allowRangeRetry) {
                        downloadResumable(
                            modelManager = modelManager,
                            model = model,
                            url = url,
                            partFile = partFile,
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
                        model = model,
                        url = url,
                        partFile = partFile,
                        usingFallback = usingFallback,
                        allowRangeRetry = false,
                    )
                    return
                }
                throw IOException("Invalid Content-Range header while resuming ${spec.fileName}.")
            }

            var fileBytes = if (append) existingBytes else 0L
            emitDownloading(modelManager, model, fileBytes, usingFallback)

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
                            emitDownloading(modelManager, model, fileBytes, usingFallback)
                        }
                    }
                    output.flush()
                }
            }

            emitDownloading(modelManager, model, fileBytes, usingFallback)
        }
    }

    private fun isValidPartialRange(contentRange: String?, expectedStart: Long): Boolean {
        if (contentRange.isNullOrBlank()) return true
        return contentRange.trim().startsWith("bytes $expectedStart-")
    }

    private fun emitDownloading(
        modelManager: ModelManager,
        model: CleanupLlmModel,
        downloadedBytes: Long,
        usingFallback: Boolean,
    ) {
        val total = model.fileSpec.expectedBytes
        val clamped = downloadedBytes.coerceAtMost(total)
        modelManager.updateCleanupDownloadState(
            CleanupModelDownloadState.Downloading(
                downloadedBytes = clamped,
                totalBytes = total,
                model = model,
                usingFallback = usingFallback,
            ),
        )
        val progressText = buildString {
            append(formatMbProgress(clamped, total))
            if (usingFallback) append(" (mirror)")
        }
        updateNotification(
            model = model,
            contentText = progressText,
            progressBytes = clamped,
            totalBytes = total,
            indeterminate = false,
        )
    }

    private fun emitVerifying(modelManager: ModelManager, model: CleanupLlmModel) {
        modelManager.updateCleanupDownloadState(CleanupModelDownloadState.Verifying(model))
        updateNotification(
            model = model,
            contentText = "Verifying ${model.fileSpec.fileName}…",
            progressBytes = 0L,
            totalBytes = model.fileSpec.expectedBytes,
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

    private fun ensureNotificationChannel() {
        val channel = NotificationChannel(
            ModelDownloadWorker.CHANNEL_ID,
            applicationContext.getString(R.string.channel_downloads_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = applicationContext.getString(R.string.channel_downloads_description)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private suspend fun promoteToForeground(
        model: CleanupLlmModel,
        contentText: String,
        progressBytes: Long,
        totalBytes: Long,
        indeterminate: Boolean,
    ) {
        val notification = buildNotification(model, contentText, progressBytes, totalBytes, indeterminate)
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
            Log.w(TAG, "Unable to promote cleanup download worker to foreground", t)
        }
    }

    private fun updateNotification(
        model: CleanupLlmModel,
        contentText: String,
        progressBytes: Long,
        totalBytes: Long,
        indeterminate: Boolean,
    ) {
        runCatching {
            notificationManager.notify(
                NOTIFICATION_ID,
                buildNotification(model, contentText, progressBytes, totalBytes, indeterminate),
            )
        }
    }

    private fun buildNotification(
        model: CleanupLlmModel,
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
        return NotificationCompat.Builder(applicationContext, ModelDownloadWorker.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading ${model.shortLabel} cleanup model")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(max, current, indeterminate)
            .addAction(0, applicationContext.getString(R.string.notification_cancel), cancelIntent)
            .build()
    }

    companion object {
        const val NOTIFICATION_ID = 2003
        const val UNIQUE_WORK_NAME = "voicepad_cleanup_model_download"
        const val KEY_FORCE_REDOWNLOAD = "force_redownload"
        const val KEY_CLEANUP_MODEL = "cleanup_model"

        private const val TAG = "CleanupModelDownloadWorker"
        private const val CONNECT_TIMEOUT_SECONDS = 30L
        private const val READ_TIMEOUT_SECONDS = 120L
        private const val STREAM_BUFFER_BYTES = 64 * 1024
        private const val PROGRESS_THROTTLE_MS = 150L
        private const val HTTP_OK = 200
        private const val HTTP_PARTIAL_CONTENT = 206
        private const val HTTP_RANGE_NOT_SATISFIABLE = 416

        fun enqueue(
            context: Context,
            model: CleanupLlmModel,
            forceRedownload: Boolean = false,
        ) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<CleanupModelDownloadWorker>()
                .setConstraints(constraints)
                .setInputData(
                    workDataOf(
                        KEY_FORCE_REDOWNLOAD to forceRedownload,
                        KEY_CLEANUP_MODEL to model.name,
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
