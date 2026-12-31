package com.voicepad.app.audio

import java.io.File

/**
 * Common streaming encoder interface accepting mono 16-bit PCM frames and
 * finalizing container headers cleanly on [finish].
 */
interface AudioFileWriter {
    val outputFile: File
    val sampleRateHz: Int
    val bitrateKbps: Int

    fun writePcm(samples: ShortArray, count: Int)
    fun finish()
    fun abort()
}

object AudioFileWriterFactory {
    fun create(
        codec: AudioCodec,
        outputFile: File,
        sampleRateHz: Int,
        bitrateKbps: Int,
    ): AudioFileWriter {
        val clampedBitrate = codec.clampBitrateKbps(bitrateKbps)
        return when (codec) {
            AudioCodec.OPUS -> MediaCodecAudioWriter(
                codec = AudioCodec.OPUS,
                outputFile = outputFile,
                sampleRateHz = sampleRateHz,
                bitrateKbps = clampedBitrate,
            )
            AudioCodec.AAC -> MediaCodecAudioWriter(
                codec = AudioCodec.AAC,
                outputFile = outputFile,
                sampleRateHz = sampleRateHz,
                bitrateKbps = clampedBitrate,
            )
            AudioCodec.MP3 -> Mp3LameWriter(
                outputFile = outputFile,
                sampleRateHz = sampleRateHz,
                bitrateKbps = clampedBitrate,
            )
        }
    }
}
