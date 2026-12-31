package com.voicepad.app.audio

import com.voicepad.app.data.db.TranscriptSegment

data class RecordingCompletedResult(
    val filePath: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val waveformPeaks: List<Float>,
    val liveSegments: List<TranscriptSegment> = emptyList(),
    val liveTranscriptionComplete: Boolean = false,
    val codec: AudioCodec = AudioCodec.OPUS,
    val bitrateKbps: Int = AudioCodec.OPUS.defaultBitrateKbps,
)
