package com.voicepad.app.audio

import java.io.File

/**
 * Common streaming encoder interface accepting mono or interleaved stereo 16-bit PCM frames
 * and finalizing container headers cleanly on [finish].
 */
interface AudioFileWriter {
    val outputFile: File
    val sampleRateHz: Int
    val bitrateKbps: Int
    val channelCount: Int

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
        channelCount: Int = 1,
        encodingOptions: AudioEncodingOptions = AudioEncodingOptions(),
        encoderCapabilities: AudioEncoderCapabilities = AudioEncoderCapabilities(),
    ): AudioFileWriter {
        val clampedBitrate = codec.clampBitrateKbps(bitrateKbps)
        val safeChannels = channelCount.coerceIn(1, 2)
        return when (codec) {
            AudioCodec.OPUS -> MediaCodecAudioWriter(
                codec = AudioCodec.OPUS,
                outputFile = outputFile,
                sampleRateHz = sampleRateHz,
                bitrateKbps = clampedBitrate,
                channelCount = safeChannels,
                encodingOptions = encodingOptions,
                encoderCapabilities = encoderCapabilities,
            )
            AudioCodec.AAC -> MediaCodecAudioWriter(
                codec = AudioCodec.AAC,
                outputFile = outputFile,
                sampleRateHz = sampleRateHz,
                bitrateKbps = clampedBitrate,
                channelCount = safeChannels,
                encodingOptions = encodingOptions,
                encoderCapabilities = encoderCapabilities,
            )
            AudioCodec.MP3 -> Mp3LameWriter(
                outputFile = outputFile,
                sampleRateHz = sampleRateHz,
                bitrateKbps = clampedBitrate,
                channelCount = safeChannels,
                encodingOptions = encodingOptions,
            )
        }
    }
}
