package com.voicepad.app.audio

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
    val channelCount: Int = 1,
    val inputPreset: AudioInputPreset = AudioInputPreset.STANDARD,
    val targetGroupId: String? = null,
    val activeLanguageCode: String = "",
    val activeTask: String = "transcribe",
)
