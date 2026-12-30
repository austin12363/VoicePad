package com.voicepad.app.model

import android.content.Context
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class ModelManager(context: Context) {
    private val appContext = context.applicationContext

    private val _downloadState = MutableStateFlow<ModelDownloadState>(
        if (areModelsPresent()) ModelDownloadState.Ready else ModelDownloadState.Idle,
    )
    val downloadState: StateFlow<ModelDownloadState> = _downloadState.asStateFlow()

    internal fun updateDownloadState(state: ModelDownloadState) {
        _downloadState.value = state
    }

    fun areModelsPresent(): Boolean =
        ModelConfig.REQUIRED_FILES.all { spec ->
            val file = ModelConfig.modelFile(appContext, spec)
            file.isFile && file.length() == spec.expectedBytes
        }

    suspend fun verifyModelsIntegrity(): IntegrityReport = withContext(Dispatchers.IO) {
        val statuses = ModelConfig.REQUIRED_FILES.map { spec ->
            val file = ModelConfig.modelFile(appContext, spec)
            val exists = file.isFile
            val actualBytes = if (exists) file.length() else 0L
            val sizeMatches = exists && actualBytes == spec.expectedBytes
            val sha256Matches = if (sizeMatches) {
                computeSha256(file).equals(spec.expectedSha256, ignoreCase = true)
            } else {
                false
            }
            FileIntegrityStatus(
                fileName = spec.fileName,
                exists = exists,
                sizeMatches = sizeMatches,
                sha256Matches = sha256Matches,
                actualBytes = actualBytes,
            )
        }
        val report = IntegrityReport(statuses)
        val current = _downloadState.value
        if (current !is ModelDownloadState.Downloading && current !is ModelDownloadState.Verifying) {
            _downloadState.value = if (report.allValid) {
                ModelDownloadState.Ready
            } else if (current is ModelDownloadState.Ready) {
                ModelDownloadState.Idle
            } else {
                current
            }
        }
        report
    }

    fun currentStorageBytes(): Long {
        val dir = ModelConfig.modelDir(appContext)
        if (!dir.isDirectory) return 0L
        return dir.listFiles()
            ?.filter { it.isFile }
            ?.sumOf { it.length() }
            ?: 0L
    }

    suspend fun deleteModels() = withContext(Dispatchers.IO) {
        ModelDownloadWorker.cancel(appContext)
        val dir = ModelConfig.modelDir(appContext)
        ModelConfig.REQUIRED_FILES.forEach { spec ->
            ModelConfig.modelFile(appContext, spec).delete()
            ModelConfig.partFile(appContext, spec).delete()
        }
        dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".part") }
            ?.forEach { it.delete() }
        _downloadState.value = ModelDownloadState.Idle
    }

    fun enqueueDownload(forceRedownload: Boolean = false) {
        ModelDownloadWorker.enqueue(appContext, forceRedownload = forceRedownload)
    }

    fun cancelDownload() {
        ModelDownloadWorker.cancel(appContext)
        _downloadState.value = if (areModelsPresent()) {
            ModelDownloadState.Ready
        } else {
            ModelDownloadState.Idle
        }
    }

    fun computeSha256(file: File): String = sha256Hex(file)

    companion object {
        private const val HASH_BUFFER_BYTES = 64 * 1024

        internal fun sha256Hex(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered(HASH_BUFFER_BYTES).use { input ->
                val buffer = ByteArray(HASH_BUFFER_BYTES)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString(separator = "") { "%02x".format(it) }
        }
    }
}
