package com.voicepad.app.audio

import com.voicepad.app.data.db.TranscriptSegment

enum class RecorderPhase {
    IDLE,
    RECORDING,
    PAUSED,
}

data class RecordingSessionState(
    val phase: RecorderPhase = RecorderPhase.IDLE,
    val elapsedMs: Long = 0L,
    val estimatedFileSizeBytes: Long = 0L,
    val currentAmplitude: Float = 0f,
    val liveWaveformBars: List<Float> = emptyList(),
    val activeFilePath: String? = null,
    val errorMessage: String? = null,
    val audioCodec: AudioCodec = AudioCodec.OPUS,
    val bitrateKbps: Int = AudioCodec.OPUS.defaultBitrateKbps,
    val liveTranscriptionEnabled: Boolean = true,
    val liveSegments: List<TranscriptSegment> = emptyList(),
    val liveDraftText: String = "",
    val liveDraftLanguage: String = "",
    val isLiveProcessing: Boolean = false,
    val activeLanguageCode: String = "",
    val activeTask: String = "transcribe",
    val lastDetectedLanguage: String = "",
)
