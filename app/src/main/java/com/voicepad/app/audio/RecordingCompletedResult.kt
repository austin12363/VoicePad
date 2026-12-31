package com.voicepad.app.audio

data class RecordingCompletedResult(
    val filePath: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val waveformPeaks: List<Float>,
    val codec: AudioCodec = AudioCodec.OPUS,
    val bitrateKbps: Int = AudioCodec.OPUS.defaultBitrateKbps,
    val channelCount: Int = 1,
    val groupId: String? = null,
)
