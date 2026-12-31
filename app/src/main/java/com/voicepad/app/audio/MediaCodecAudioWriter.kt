package com.voicepad.app.audio

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteOrder

/**
 * Hardware/platform [MediaCodec] + [MediaMuxer] streaming encoder supporting
 * Ogg/Opus (`.ogg`) and MP4/AAC-LC (`.m4a`) from mono or interleaved stereo 16-bit PCM input.
 */
class MediaCodecAudioWriter(
    private val codec: AudioCodec,
    override val outputFile: File,
    override val sampleRateHz: Int,
    override val bitrateKbps: Int,
    channelCount: Int = 1,
) : AudioFileWriter {

    override val channelCount: Int = channelCount.coerceIn(1, 2)
    private val bytesPerFrame: Int = this.channelCount * 2

    private val mediaCodec: MediaCodec
    private val muxer: MediaMuxer
    private val randomAccessFile: RandomAccessFile?
    private val bufferInfo = MediaCodec.BufferInfo()

    private var trackIndex: Int = -1
    private var muxerStarted: Boolean = false
    private var totalFramesSubmitted: Long = 0L
    private var pcmByteScratch = ByteArray(0)
    private var closed: Boolean = false

    init {
        require(codec == AudioCodec.OPUS || codec == AudioCodec.AAC) {
            "MediaCodecAudioWriter only supports OPUS and AAC (got $codec)"
        }
        outputFile.parentFile?.mkdirs()

        val mime = when (codec) {
            AudioCodec.OPUS -> MediaFormat.MIMETYPE_AUDIO_OPUS
            AudioCodec.AAC -> MediaFormat.MIMETYPE_AUDIO_AAC
            AudioCodec.MP3 -> error("Unsupported codec: $codec")
        }

        val maxInputBytes = maxOf(16_384, (sampleRateHz / 5) * bytesPerFrame)
        val format = MediaFormat.createAudioFormat(mime, sampleRateHz, this.channelCount).apply {
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateKbps * 1_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, maxInputBytes)
            if (codec == AudioCodec.AAC) {
                // AAC-LC avoids Android 9-14 HE-AAC encoder bugs flagged by ffmpeg/VLC.
                setInteger(
                    MediaFormat.KEY_AAC_PROFILE,
                    MediaCodecInfo.CodecProfileLevel.AACObjectLC,
                )
            }
        }

        var createdCodec: MediaCodec? = null
        var createdRaf: RandomAccessFile? = null
        var createdMuxer: MediaMuxer? = null
        try {
            val encoder = MediaCodec.createEncoderByType(mime)
            createdCodec = encoder
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            if (codec == AudioCodec.OPUS) {
                val raf = RandomAccessFile(outputFile, "rw")
                createdRaf = raf
                createdMuxer = MediaMuxer(raf.fd, MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG)
            } else {
                createdMuxer = MediaMuxer(
                    outputFile.absolutePath,
                    MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
                )
            }

            mediaCodec = encoder
            randomAccessFile = createdRaf
            muxer = createdMuxer
        } catch (t: Throwable) {
            runCatching { createdCodec?.stop() }
            runCatching { createdCodec?.release() }
            runCatching { createdMuxer?.release() }
            runCatching { createdRaf?.close() }
            outputFile.delete()
            throw t
        }
    }

    override fun writePcm(samples: ShortArray, count: Int) {
        if (closed || count <= 0) return
        val alignedCount = (count.coerceAtMost(samples.size) / channelCount) * channelCount
        if (alignedCount <= 0) return
        val totalBytes = alignedCount * 2
        if (pcmByteScratch.size < totalBytes) {
            pcmByteScratch = ByteArray(totalBytes)
        }
        // Encode 16-bit PCM shorts in little-endian order.
        for (i in 0 until alignedCount) {
            val s = samples[i].toInt()
            pcmByteScratch[i * 2] = (s and 0xFF).toByte()
            pcmByteScratch[i * 2 + 1] = ((s ushr 8) and 0xFF).toByte()
        }

        var byteOffset = 0
        while (byteOffset < totalBytes && !closed) {
            drainOutput(timeoutUs = 0L, stopOnEos = false)

            val inputIndex = mediaCodec.dequeueInputBuffer(TIMEOUT_US)
            if (inputIndex < 0) continue

            val inputBuffer = mediaCodec.getInputBuffer(inputIndex)
            if (inputBuffer == null) {
                mediaCodec.queueInputBuffer(inputIndex, 0, 0, currentPtsUs(), 0)
                continue
            }

            inputBuffer.clear()
            inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
            // Always align down to whole PCM frames (2 bytes mono, 4 bytes stereo) so L/R never split.
            val remainingBytes = totalBytes - byteOffset
            val chunkBytes = (minOf(remainingBytes, inputBuffer.remaining()) / bytesPerFrame) * bytesPerFrame
            if (chunkBytes <= 0) {
                mediaCodec.queueInputBuffer(inputIndex, 0, 0, currentPtsUs(), 0)
                continue
            }

            val ptsUs = currentPtsUs()
            inputBuffer.put(pcmByteScratch, byteOffset, chunkBytes)
            mediaCodec.queueInputBuffer(inputIndex, 0, chunkBytes, ptsUs, 0)
            byteOffset += chunkBytes
            totalFramesSubmitted += (chunkBytes / bytesPerFrame).toLong()
        }
        drainOutput(timeoutUs = 0L, stopOnEos = false)
    }

    override fun finish() {
        if (closed) return
        closed = true
        var finishError: Throwable? = null
        try {
            queueEndOfStream()
            drainOutput(timeoutUs = TIMEOUT_US, stopOnEos = true)
        } catch (t: Throwable) {
            finishError = t
        } finally {
            runCatching { mediaCodec.stop() }
            runCatching { mediaCodec.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }.onFailure { if (finishError == null) finishError = it }
            }
            runCatching { muxer.release() }
            runCatching { randomAccessFile?.close() }
        }

        if (finishError == null && codec == AudioCodec.OPUS) {
            runCatching { OggEosPatcher.patchLastPageEos(outputFile) }
        }
        if (finishError != null) {
            throw finishError
        }
    }

    override fun abort() {
        if (closed) return
        closed = true
        runCatching { mediaCodec.stop() }
        runCatching { mediaCodec.release() }
        if (muxerStarted) {
            runCatching { muxer.stop() }
        }
        runCatching { muxer.release() }
        runCatching { randomAccessFile?.close() }
        outputFile.delete()
    }

    private fun queueEndOfStream() {
        repeat(MAX_EOS_QUEUE_RETRIES) {
            val inputIndex = mediaCodec.dequeueInputBuffer(TIMEOUT_US)
            if (inputIndex >= 0) {
                mediaCodec.queueInputBuffer(
                    inputIndex,
                    0,
                    0,
                    currentPtsUs(),
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                )
                return
            }
            drainOutput(timeoutUs = 0L, stopOnEos = false)
        }
    }

    private fun drainOutput(timeoutUs: Long, stopOnEos: Boolean) {
        var idlePolls = 0
        while (true) {
            val outputIndex = mediaCodec.dequeueOutputBuffer(bufferInfo, timeoutUs)
            when {
                outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    idlePolls = 0
                    if (!muxerStarted) {
                        trackIndex = muxer.addTrack(mediaCodec.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                }

                outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!stopOnEos) return
                    idlePolls++
                    if (idlePolls >= MAX_EOS_DRAIN_POLLS) return
                }

                outputIndex >= 0 -> {
                    idlePolls = 0
                    val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                    val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    try {
                        if (!isConfig && bufferInfo.size > 0 && muxerStarted && trackIndex >= 0) {
                            val outputBuffer = mediaCodec.getOutputBuffer(outputIndex)
                            if (outputBuffer != null) {
                                outputBuffer.position(bufferInfo.offset)
                                outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(trackIndex, outputBuffer, bufferInfo)
                            }
                        }
                    } finally {
                        mediaCodec.releaseOutputBuffer(outputIndex, false)
                    }
                    if (isEos) return
                }
            }
        }
    }

    private fun currentPtsUs(): Long =
        (totalFramesSubmitted * 1_000_000L) / sampleRateHz.coerceAtLeast(1)

    companion object {
        private const val TIMEOUT_US = 10_000L
        private const val MAX_EOS_QUEUE_RETRIES = 200
        private const val MAX_EOS_DRAIN_POLLS = 500
    }
}
