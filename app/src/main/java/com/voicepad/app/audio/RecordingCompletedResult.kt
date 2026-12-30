package com.voicepad.app.audio

data class RecordingCompletedResult(
    val filePath: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val waveformPeaks: List<Float>,
)
