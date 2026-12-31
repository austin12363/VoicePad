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

    private val _activeCleanupModel = MutableStateFlow(deviceCapabilities.defaultCleanupModel)
    val activeCleanupModelFlow: StateFlow<CleanupLlmModel?> = _activeCleanupModel.asStateFlow()
    val activeCleanupModel: CleanupLlmModel?
        get() = _activeCleanupModel.value

    private val _cleanupDownloadState = MutableStateFlow<CleanupModelDownloadState>(
        initialCleanupDownloadState(deviceCapabilities.defaultCleanupModel),
    )
    val cleanupDownloadState: StateFlow<CleanupModelDownloadState> =
        _cleanupDownloadState.asStateFlow()

    internal fun updateDownloadState(state: ModelDownloadState) {
        _downloadState.value = state
    }

    internal fun updateCleanupDownloadState(state: CleanupModelDownloadState) {
        _cleanupDownloadState.value = state
    }

    fun headroomFor(variant: WhisperModelVariant): ModelHeadroomStatus =
        deviceCapabilities.headroomFor(variant)

    fun warningMessageFor(variant: WhisperModelVariant): String? =
        deviceCapabilities.warningMessageFor(variant)

    fun isCleanupModelAllowed(model: CleanupLlmModel): Boolean =
        model in deviceCapabilities.allowedCleanupModels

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

    fun setActiveCleanupModel(model: CleanupLlmModel?): Boolean {
        if (model != null && !isCleanupModelAllowed(model)) {
            return false
        }
        val previous = _activeCleanupModel.value
        _activeCleanupModel.value = model
        if (previous != model) {
            val current = _cleanupDownloadState.value
            if (
                current !is CleanupModelDownloadState.Downloading &&
                current !is CleanupModelDownloadState.Verifying
            ) {
                _cleanupDownloadState.value = initialCleanupDownloadState(model)
            }
        }
        return true
    }

    fun areModelsPresent(variant: WhisperModelVariant = activeVariant): Boolean =
        variant.requiredFiles.all { spec ->
            val file = ModelConfig.modelFile(appContext, spec, variant)
            file.isFile && file.length() == spec.expectedBytes
        }

    fun isCleanupModelPresent(model: CleanupLlmModel): Boolean {
        val file = ModelConfig.cleanupModelFile(appContext, model)
        return file.isFile && file.length() == model.fileSpec.expectedBytes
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

    suspend fun verifyCleanupModelIntegrity(model: CleanupLlmModel): IntegrityReport =
        withContext(Dispatchers.IO) {
            val status = verifySingleFile(
                file = ModelConfig.cleanupModelFile(appContext, model),
                spec = model.fileSpec,
            )
            val report = IntegrityReport(listOf(status))
            val current = _cleanupDownloadState.value
            if (
                model == activeCleanupModel &&
                current !is CleanupModelDownloadState.Downloading &&
                current !is CleanupModelDownloadState.Verifying
            ) {
                _cleanupDownloadState.value = if (report.allValid) {
                    CleanupModelDownloadState.Ready(model)
                } else if (current is CleanupModelDownloadState.Ready) {
                    CleanupModelDownloadState.Idle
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

    fun cleanupModelStorageBytes(model: CleanupLlmModel): Long {
        val file = ModelConfig.cleanupModelFile(appContext, model)
        val part = ModelConfig.cleanupPartFile(appContext, model)
        val fileLen = if (file.isFile) file.length() else 0L
        val partLen = if (part.isFile) part.length() else 0L
        return fileLen + partLen
    }

    fun totalCleanupStorageBytes(): Long =
        CleanupLlmModel.entries.sumOf { cleanupModelStorageBytes(it) }

    fun unusedCleanupModelsStorageBytes(keepModel: CleanupLlmModel? = activeCleanupModel): Long =
        CleanupLlmModel.entries
            .filter { it != keepModel }
            .sumOf { cleanupModelStorageBytes(it) }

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

    suspend fun deleteCleanupModel(model: CleanupLlmModel) =
        withContext(Dispatchers.IO) {
            if (model == activeCleanupModel) {
                CleanupModelDownloadWorker.cancel(appContext)
            }
            ModelConfig.cleanupModelFile(appContext, model).delete()
            ModelConfig.cleanupPartFile(appContext, model).delete()
            if (model == activeCleanupModel) {
                _cleanupDownloadState.value = CleanupModelDownloadState.Idle
            }
        }

    suspend fun deleteUnusedCleanupModels(keepModel: CleanupLlmModel? = activeCleanupModel) =
        withContext(Dispatchers.IO) {
            CleanupLlmModel.entries
                .filter { it != keepModel }
                .forEach { model ->
                    ModelConfig.cleanupModelFile(appContext, model).delete()
                    ModelConfig.cleanupPartFile(appContext, model).delete()
                }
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

    fun enqueueCleanupModelDownload(
        model: CleanupLlmModel,
        forceRedownload: Boolean = false,
    ) {
        if (!isCleanupModelAllowed(model)) {
            _cleanupDownloadState.value = CleanupModelDownloadState.Error(
                "${model.displayName} is not supported on ${deviceCapabilities.tier.displayName} devices " +
                    "(${deviceCapabilities.formattedRamLabel()}).",
            )
            return
        }
        val switchingModel = _activeCleanupModel.value != model
        _activeCleanupModel.value = model
        CleanupModelDownloadWorker.enqueue(
            context = appContext,
            model = model,
            forceRedownload = forceRedownload || switchingModel,
        )
    }

    fun cancelCleanupModelDownload() {
        CleanupModelDownloadWorker.cancel(appContext)
        _cleanupDownloadState.value = initialCleanupDownloadState(activeCleanupModel)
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

    private fun initialCleanupDownloadState(model: CleanupLlmModel?): CleanupModelDownloadState =
        if (model != null && isCleanupModelPresent(model)) {
            CleanupModelDownloadState.Ready(model)
        } else {
            CleanupModelDownloadState.Idle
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
