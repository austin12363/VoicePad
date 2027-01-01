package com.voicepad.app.audio

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Build
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class DecodedPcm(
    val samples: FloatArray,
    val sampleRate: Int,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DecodedPcm) return false
        return sampleRate == other.sampleRate && samples.contentEquals(other.samples)
    }

    override fun hashCode(): Int {
        var result = samples.contentHashCode()
        result = 31 * result + sampleRate
        return result
    }
}

/**
 * Decodes local recordings and imported audio files (`.ogg`, `.opus`, `.m4a`, `.aac`,
 * `.mp3`, `.wav`, `.flac`, `.amr`, `.3gp`, `.webm`, `.mp4`, `.mka`) into mono normalized
 * float PCM (`-1f..1f`) using Android's `MediaExtractor` and `MediaCodec`, with a direct
 * raw-PCM path for `.wav` and block-streaming resampling to 16 kHz for low peak RAM.
 */
object OpusToPcmDecoder {

    private const val TIMEOUT_US = 10_000L
    private const val DEFAULT_SAMPLE_RATE = 48_000
    private const val MAX_IDLE_POLLS_AFTER_EOS = 500
    private const val MAX_IDLE_POLLS_TOTAL = 2_000
    private const val INITIAL_CAPACITY_SAMPLES = 48_000
    private const val RESAMPLE_BLOCK_SECONDS = 10
    private const val RAW_BUFFER_BYTES = 64 * 1024

    fun decodeOggOpus(file: File): DecodedPcm {
        val pcmAccumulator = FloatArrayAccumulator(INITIAL_CAPACITY_SAMPLES)
        var detectedSampleRate = DEFAULT_SAMPLE_RATE

        decodeInternal(
            file = file,
            accumulator = pcmAccumulator,
            onSampleRateChanged = { newRate -> detectedSampleRate = newRate },
            onBufferAppended = {},
            onComplete = {},
        )

        if (pcmAccumulator.isEmpty()) {
            throw IllegalStateException("Decoded audio contains no PCM samples: ${file.name}")
        }

        return DecodedPcm(
            samples = pcmAccumulator.toFloatArray(),
            sampleRate = detectedSampleRate.coerceAtLeast(1),
        )
    }

    /**
     * Decodes any Android-supported audio file directly to mono 16 kHz float PCM,
     * flushing and resampling in ~10-second blocks so long 44.1/48 kHz imports avoid
     * holding the entire high-rate waveform alongside the resampled buffer in memory.
     */
    fun decodeTo16kHz(file: File): FloatArray {
        val blockAccumulator = FloatArrayAccumulator(DEFAULT_SAMPLE_RATE * RESAMPLE_BLOCK_SECONDS)
        val output16k = FloatArrayAccumulator(AudioResampler.WHISPER_SAMPLE_RATE * 30)
        var currentSampleRate = DEFAULT_SAMPLE_RATE

        fun flushBlock(force: Boolean) {
            if (blockAccumulator.isEmpty()) return
            val rate = currentSampleRate.coerceAtLeast(1)
            val minBlockSamples = rate * RESAMPLE_BLOCK_SECONDS
            if (!force && blockAccumulator.currentSize < minBlockSamples) return
            val block = blockAccumulator.drainToFloatArray()
            val resampled = AudioResampler.resampleTo16kHz(block, rate)
            output16k.addAll(resampled)
        }

        decodeInternal(
            file = file,
            accumulator = blockAccumulator,
            onSampleRateChanged = { newRate ->
                if (newRate != currentSampleRate) {
                    flushBlock(force = true)
                    currentSampleRate = newRate
                }
            },
            onBufferAppended = { flushBlock(force = false) },
            onComplete = { flushBlock(force = true) },
        )

        if (output16k.isEmpty()) {
            throw IllegalStateException("Decoded audio contains no PCM samples: ${file.name}")
        }
        return output16k.toFloatArray()
    }

    private fun decodeInternal(
        file: File,
        accumulator: FloatArrayAccumulator,
        onSampleRateChanged: (Int) -> Unit,
        onBufferAppended: () -> Unit,
        onComplete: () -> Unit,
    ) {
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            throw IOException("Audio file does not exist or is empty: ${file.absolutePath}")
        }

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(file.absolutePath)

            val trackInfo = findAudioTrack(extractor)
                ?: throw IllegalStateException("No audio track found in ${file.name}")
            extractor.selectTrack(trackInfo.index)

            val inputFormat = trackInfo.format
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("Audio track missing MIME type in ${file.name}")

            var sampleRate = inputFormat.getIntOrDefault(MediaFormat.KEY_SAMPLE_RATE, DEFAULT_SAMPLE_RATE)
                .coerceAtLeast(1)
            var channelCount = inputFormat.getIntOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 1).coerceAtLeast(1)
            var pcmEncoding = inputFormat.getIntOrDefault(
                MediaFormat.KEY_PCM_ENCODING,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            onSampleRateChanged(sampleRate)

            if (mime == MediaFormat.MIMETYPE_AUDIO_RAW) {
                val rawBuffer = ByteBuffer.allocateDirect(RAW_BUFFER_BYTES).order(ByteOrder.LITTLE_ENDIAN)
                while (true) {
                    rawBuffer.clear()
                    val sampleSize = extractor.readSampleData(rawBuffer, 0)
                    if (sampleSize < 0) break
                    if (sampleSize > 0) {
                        rawBuffer.position(0)
                        rawBuffer.limit(sampleSize)
                        appendMonoSamples(
                            source = rawBuffer,
                            encoding = pcmEncoding,
                            channelCount = channelCount,
                            accumulator = accumulator,
                        )
                        onBufferAppended()
                    }
                    extractor.advance()
                }
                onComplete()
                return
            }

            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var remainingEncoderDelayFrames = inputFormat
                .getIntOrDefault(MediaFormat.KEY_ENCODER_DELAY, 0)
                .coerceIn(0, sampleRate / 2)
            var inputDone = false
            var outputDone = false
            var idlePollsAfterEos = 0
            var idlePollsTotal = 0

            while (!outputDone) {
                var madeProgress = false

                if (!inputDone) {
                    val inputIndex = decoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inputIndex >= 0) {
                        madeProgress = true
                        val inputBuffer = decoder.getInputBuffer(inputIndex)
                        if (inputBuffer == null) {
                            decoder.queueInputBuffer(inputIndex, 0, 0, 0L, 0)
                        } else {
                            inputBuffer.clear()
                            val sampleSize = extractor.readSampleData(inputBuffer, 0)
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(
                                    inputIndex,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                )
                                inputDone = true
                            } else {
                                val presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                                decoder.queueInputBuffer(inputIndex, 0, sampleSize, presentationTimeUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outputIndex = decoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                when {
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        madeProgress = true
                        val outFormat = decoder.outputFormat
                        sampleRate = outFormat.getIntOrDefault(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                            .coerceAtLeast(1)
                        channelCount = outFormat.getIntOrDefault(MediaFormat.KEY_CHANNEL_COUNT, channelCount)
                            .coerceAtLeast(1)
                        pcmEncoding = outFormat.getIntOrDefault(
                            MediaFormat.KEY_PCM_ENCODING,
                            AudioFormat.ENCODING_PCM_16BIT,
                        )
                        onSampleRateChanged(sampleRate)
                    }

                    outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> Unit

                    outputIndex >= 0 -> {
                        madeProgress = true
                        try {
                            if (bufferInfo.size > 0) {
                                val outputBuffer = decoder.getOutputBuffer(outputIndex)
                                if (outputBuffer != null) {
                                    val chunk = outputBuffer.duplicate().apply {
                                        position(bufferInfo.offset)
                                        limit(bufferInfo.offset + bufferInfo.size)
                                        order(ByteOrder.LITTLE_ENDIAN)
                                    }
                                    val skipped = appendMonoSamples(
                                        source = chunk,
                                        encoding = pcmEncoding,
                                        channelCount = channelCount,
                                        accumulator = accumulator,
                                        skipFrames = remainingEncoderDelayFrames,
                                    )
                                    remainingEncoderDelayFrames =
                                        (remainingEncoderDelayFrames - skipped).coerceAtLeast(0)
                                    onBufferAppended()
                                }
                            }
                        } finally {
                            decoder.releaseOutputBuffer(outputIndex, false)
                        }

                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }

                if (madeProgress) {
                    idlePollsAfterEos = 0
                    idlePollsTotal = 0
                } else {
                    idlePollsTotal++
                    if (inputDone) {
                        idlePollsAfterEos++
                        if (idlePollsAfterEos >= MAX_IDLE_POLLS_AFTER_EOS) {
                            throw IllegalStateException(
                                "Audio decoder stalled waiting for EOS on ${file.name}",
                            )
                        }
                    } else if (idlePollsTotal >= MAX_IDLE_POLLS_TOTAL) {
                        throw IllegalStateException("Audio decoder stalled while reading ${file.name}")
                    }
                }
            }
            onComplete()
        } finally {
            if (codec != null) {
                runCatching { codec.stop() }
                runCatching { codec.release() }
            }
            runCatching { extractor.release() }
        }
    }

    private fun findAudioTrack(extractor: MediaExtractor): AudioTrackInfo? {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) {
                return AudioTrackInfo(index = i, format = format)
            }
        }
        return null
    }

    private fun appendMonoSamples(
        source: ByteBuffer,
        encoding: Int,
        channelCount: Int,
        accumulator: FloatArrayAccumulator,
        skipFrames: Int = 0,
    ): Int {
        var skipped = 0
        when {
            encoding == AudioFormat.ENCODING_PCM_FLOAT -> {
                val floatBuffer = source.asFloatBuffer()
                val frames = floatBuffer.remaining() / channelCount
                if (frames <= 0) return 0

                val toSkip = skipFrames.coerceIn(0, frames)
                if (toSkip > 0) {
                    floatBuffer.position(floatBuffer.position() + toSkip * channelCount)
                    skipped = toSkip
                }
                val keepFrames = frames - toSkip
                if (keepFrames <= 0) return skipped

                accumulator.ensureAdditionalCapacity(keepFrames)
                for (frame in 0 until keepFrames) {
                    var sum = 0f
                    for (ch in 0 until channelCount) {
                        sum += floatBuffer.get()
                    }
                    val mono = sum / channelCount
                    accumulator.add(if (mono.isFinite()) mono.coerceIn(-1f, 1f) else 0f)
                }
            }

            encoding == AudioFormat.ENCODING_PCM_8BIT -> {
                val frames = source.remaining() / channelCount
                if (frames <= 0) return 0

                val toSkip = skipFrames.coerceIn(0, frames)
                if (toSkip > 0) {
                    source.position(source.position() + toSkip * channelCount)
                    skipped = toSkip
                }
                val keepFrames = frames - toSkip
                if (keepFrames <= 0) return skipped

                accumulator.ensureAdditionalCapacity(keepFrames)
                for (frame in 0 until keepFrames) {
                    var sum = 0f
                    for (ch in 0 until channelCount) {
                        val unsigned = source.get().toInt() and 0xFF
                        sum += (unsigned - 128) / 128f
                    }
                    accumulator.add((sum / channelCount).coerceIn(-1f, 1f))
                }
            }

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                encoding == AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
                val frames = source.remaining() / (channelCount * 3)
                if (frames <= 0) return 0

                val toSkip = skipFrames.coerceIn(0, frames)
                if (toSkip > 0) {
                    source.position(source.position() + toSkip * channelCount * 3)
                    skipped = toSkip
                }
                val keepFrames = frames - toSkip
                if (keepFrames <= 0) return skipped

                accumulator.ensureAdditionalCapacity(keepFrames)
                for (frame in 0 until keepFrames) {
                    var sum = 0f
                    for (ch in 0 until channelCount) {
                        val b0 = source.get().toInt() and 0xFF
                        val b1 = source.get().toInt() and 0xFF
                        val b2 = source.get().toInt() // sign-extended MSB
                        val sample24 = b0 or (b1 shl 8) or (b2 shl 16)
                        sum += sample24.toFloat() / 8_388_608f
                    }
                    accumulator.add((sum / channelCount).coerceIn(-1f, 1f))
                }
            }

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                encoding == AudioFormat.ENCODING_PCM_32BIT -> {
                val intBuffer = source.asIntBuffer()
                val frames = intBuffer.remaining() / channelCount
                if (frames <= 0) return 0

                val toSkip = skipFrames.coerceIn(0, frames)
                if (toSkip > 0) {
                    intBuffer.position(intBuffer.position() + toSkip * channelCount)
                    skipped = toSkip
                }
                val keepFrames = frames - toSkip
                if (keepFrames <= 0) return skipped

                accumulator.ensureAdditionalCapacity(keepFrames)
                for (frame in 0 until keepFrames) {
                    var sum = 0.0
                    for (ch in 0 until channelCount) {
                        sum += intBuffer.get().toDouble() / 2_147_483_648.0
                    }
                    accumulator.add((sum / channelCount).toFloat().coerceIn(-1f, 1f))
                }
            }

            else -> {
                val shortBuffer = source.asShortBuffer()
                val frames = shortBuffer.remaining() / channelCount
                if (frames <= 0) return 0

                val toSkip = skipFrames.coerceIn(0, frames)
                if (toSkip > 0) {
                    shortBuffer.position(shortBuffer.position() + toSkip * channelCount)
                    skipped = toSkip
                }
                val keepFrames = frames - toSkip
                if (keepFrames <= 0) return skipped

                accumulator.ensureAdditionalCapacity(keepFrames)
                for (frame in 0 until keepFrames) {
                    var sum = 0f
                    for (ch in 0 until channelCount) {
                        sum += shortBuffer.get().toFloat() / 32_768f
                    }
                    accumulator.add((sum / channelCount).coerceIn(-1f, 1f))
                }
            }
        }
        return skipped
    }

    private fun MediaFormat.getIntOrDefault(key: String, default: Int): Int {
        return if (containsKey(key)) getInteger(key) else default
    }

    private data class AudioTrackInfo(
        val index: Int,
        val format: MediaFormat,
    )

    /** Primitive growable float array avoiding boxing overhead for long audio decodes. */
    private class FloatArrayAccumulator(initialCapacity: Int) {
        private var data = FloatArray(initialCapacity.coerceAtLeast(16))
        private var size = 0

        val currentSize: Int get() = size

        fun isEmpty(): Boolean = size == 0

        fun ensureAdditionalCapacity(additional: Int) {
            val required = size + additional
            if (required <= data.size) return
            var newCapacity = data.size
            while (newCapacity < required) {
                newCapacity = (newCapacity * 2).coerceAtLeast(required)
            }
            data = data.copyOf(newCapacity)
        }

        fun add(value: Float) {
            if (size >= data.size) {
                data = data.copyOf(data.size * 2)
            }
            data[size++] = value
        }

        fun addAll(values: FloatArray) {
            if (values.isEmpty()) return
            ensureAdditionalCapacity(values.size)
            values.copyInto(destination = data, destinationOffset = size)
            size += values.size
        }

        fun drainToFloatArray(): FloatArray {
            val copy = data.copyOf(size)
            size = 0
            return copy
        }

        fun toFloatArray(): FloatArray = data.copyOf(size)
    }
}
