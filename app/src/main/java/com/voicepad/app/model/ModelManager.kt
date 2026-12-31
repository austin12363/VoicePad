package com.voicepad.app.model

import android.content.Context
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class ModelManager internal constructor(
    context: Context,
    val deviceCapabilities: DeviceCapabilities,
) {
    constructor(context: Context) : this(
        context = context,
        deviceCapabilities = DeviceTierDetector.detect(context),
    )

    private val appContext = context.applicationContext

    private val _activeVariant = MutableStateFlow(deviceCapabilities.recommendedAsrModel)
    val activeVariantFlow: StateFlow<WhisperModelVariant> = _activeVariant.asStateFlow()
    val activeVariant: WhisperModelVariant
        get() = _activeVariant.value

    private val _downloadState = MutableStateFlow<ModelDownloadState>(
        if (areModelsPresent(deviceCapabilities.recommendedAsrModel)) {
            ModelDownloadState.Ready
        } else {
            ModelDownloadState.Idle
        },
    )
    val downloadState: StateFlow<ModelDownloadState> = _downloadState.asStateFlow()

    internal fun updateDownloadState(state: ModelDownloadState) {
        _downloadState.value = state
    }

    fun headroomFor(variant: WhisperModelVariant): ModelHeadroomStatus =
        deviceCapabilities.headroomFor(variant)

    fun warningMessageFor(variant: WhisperModelVariant): String? =
        deviceCapabilities.warningMessageFor(variant)

    fun setActiveVariant(variant: WhisperModelVariant) {
        val previous = _activeVariant.value
        _activeVariant.value = variant
        if (previous != variant) {
            val current = _downloadState.value
            if (current !is ModelDownloadState.Downloading && current !is ModelDownloadState.Verifying) {
                _downloadState.value = if (areModelsPresent(variant)) {
                    ModelDownloadState.Ready
                } else {
                    ModelDownloadState.Idle
                }
            }
        }
    }

    fun areModelsPresent(variant: WhisperModelVariant = activeVariant): Boolean =
        variant.requiredFiles.all { spec ->
            val file = ModelConfig.modelFile(appContext, spec, variant)
            file.isFile && file.length() == spec.expectedBytes
        }

    suspend fun verifyModelsIntegrity(
        variant: WhisperModelVariant = activeVariant,
    ): IntegrityReport = withContext(Dispatchers.IO) {
        val statuses = variant.requiredFiles.map { spec ->
            verifySingleFile(
                file = ModelConfig.modelFile(appContext, spec, variant),
                spec = spec,
            )
        }
        val report = IntegrityReport(statuses)
        val current = _downloadState.value
        if (
            variant == activeVariant &&
            current !is ModelDownloadState.Downloading &&
            current !is ModelDownloadState.Verifying
        ) {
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

    fun currentStorageBytes(variant: WhisperModelVariant = activeVariant): Long {
        val dir = ModelConfig.modelDir(appContext, variant)
        if (!dir.isDirectory) return 0L
        return dir.listFiles()
            ?.filter { it.isFile }
            ?.sumOf { it.length() }
            ?: 0L
    }

    fun unusedModelsStorageBytes(keepVariant: WhisperModelVariant = activeVariant): Long =
        WhisperModelVariant.entries
            .filter { it != keepVariant }
            .sumOf { currentStorageBytes(it) }

    suspend fun deleteModels(variant: WhisperModelVariant = activeVariant) =
        withContext(Dispatchers.IO) {
            if (variant == activeVariant) {
                ModelDownloadWorker.cancel(appContext)
            }
            deleteVariantFiles(variant)
            if (variant == activeVariant) {
                _downloadState.value = ModelDownloadState.Idle
            }
        }

    suspend fun deleteUnusedModels(keepVariant: WhisperModelVariant = activeVariant) =
        withContext(Dispatchers.IO) {
            WhisperModelVariant.entries
                .filter { it != keepVariant }
                .forEach { deleteVariantFiles(it) }
        }

    private fun deleteVariantFiles(variant: WhisperModelVariant) {
        val dir = ModelConfig.modelDir(appContext, variant)
        variant.requiredFiles.forEach { spec ->
            ModelConfig.modelFile(appContext, spec, variant).delete()
            ModelConfig.partFile(appContext, spec, variant).delete()
        }
        dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".part") }
            ?.forEach { it.delete() }
    }

    fun enqueueDownload(
        variant: WhisperModelVariant = activeVariant,
        forceRedownload: Boolean = false,
    ) {
        val switchingVariant = _activeVariant.value != variant
        _activeVariant.value = variant
        ModelDownloadWorker.enqueue(
            context = appContext,
            variant = variant,
            forceRedownload = forceRedownload || switchingVariant,
        )
    }

    fun cancelDownload() {
        ModelDownloadWorker.cancel(appContext)
        _downloadState.value = if (areModelsPresent(activeVariant)) {
            ModelDownloadState.Ready
        } else {
            ModelDownloadState.Idle
        }
    }

    fun computeSha256(file: File): String = sha256Hex(file)

    private fun verifySingleFile(file: File, spec: ModelFileSpec): FileIntegrityStatus {
        val exists = file.isFile
        val actualBytes = if (exists) file.length() else 0L
        val sizeMatches = exists && actualBytes == spec.expectedBytes
        val sha256Matches = if (sizeMatches) {
            computeSha256(file).equals(spec.expectedSha256, ignoreCase = true)
        } else {
            false
        }
        return FileIntegrityStatus(
            fileName = spec.fileName,
            exists = exists,
            sizeMatches = sizeMatches,
            sha256Matches = sha256Matches,
            actualBytes = actualBytes,
        )
    }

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
