package com.voicepad.app.model

sealed interface ModelDownloadState {
    data object Idle : ModelDownloadState

    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val currentFileName: String,
        val currentFileIndex: Int,
        val totalFiles: Int,
        val usingFallback: Boolean,
        val variant: WhisperModelVariant = WhisperModelVariant.SMALL,
    ) : ModelDownloadState

    data class Verifying(
        val currentFileName: String,
        val variant: WhisperModelVariant = WhisperModelVariant.SMALL,
    ) : ModelDownloadState

    data object Ready : ModelDownloadState

    data class Error(
        val message: String,
    ) : ModelDownloadState
}

data class FileIntegrityStatus(
    val fileName: String,
    val exists: Boolean,
    val sizeMatches: Boolean,
    val sha256Matches: Boolean,
    val actualBytes: Long,
)

data class IntegrityReport(
    val files: List<FileIntegrityStatus>,
) {
    val allValid: Boolean
        get() = files.all { it.exists && it.sizeMatches && it.sha256Matches }
}
