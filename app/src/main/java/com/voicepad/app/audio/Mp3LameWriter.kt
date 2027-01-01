package com.voicepad.app.audio

import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.LameGlobalFlags
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.VbrMode
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.MPGLib
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

/**
 * Pure-Java LAME (`de.sciss:jump3r`) streaming MP3 encoder for mono or interleaved
 * stereo 16-bit PCM. Uses `de.sciss.jump3r.mp3.*` directly to avoid `lowlevel.LameEncoder`'s
 * desktop-only `javax.sound.sampled` dependency.
 */
class Mp3LameWriter(
    override val outputFile: File,
    override val sampleRateHz: Int,
    override val bitrateKbps: Int,
    channelCount: Int = 1,
    encodingOptions: AudioEncodingOptions = AudioEncodingOptions(),
) : AudioFileWriter {

    override val channelCount: Int = channelCount.coerceIn(1, 2)

    private val lame = Lame()
    private val gfp: LameGlobalFlags
    private val outputStream: BufferedOutputStream

    private var left = IntArray(0)
    private var right = IntArray(0)
    private var outBuf = ByteArray(MIN_OUT_BUFFER_BYTES)
    private var closed = false

    init {
        require(sampleRateHz > 0) { "sampleRateHz must be positive, was $sampleRateHz" }
        val clampedBitrate = AudioCodec.MP3.clampBitrateKbps(bitrateKbps)
        val outSampleRate = selectOutputSampleRate(sampleRateHz, clampedBitrate)

        outputFile.parentFile?.mkdirs()

        val ga = GainAnalysis()
        val bs = BitStream()
        val presets = Presets()
        val qupvt = QuantizePVT()
        val qu = Quantize()
        val vbr = VBRTag()
        val ver = Version()
        val id3 = ID3Tag()
        val mpg = MPGLib()
        val rv = Reservoir()
        val tak = Takehiro()

        lame.setModules(ga, bs, presets, qupvt, qu, vbr, ver, id3, mpg)
        bs.setModules(ga, mpg, ver, vbr)
        id3.setModules(bs, ver)
        presets.setModules(lame)
        qu.setModules(bs, rv, qupvt, tak)
        qupvt.setModules(tak, rv, lame.enc.psy)
        rv.setModules(bs)
        tak.setModules(qupvt)
        vbr.setModules(lame, bs, ver)

        gfp = lame.lame_init()
        gfp.num_channels = this.channelCount
        gfp.in_samplerate = sampleRateHz
        gfp.out_samplerate = outSampleRate
        gfp.mode = if (this.channelCount == 2) MPEGMode.JOINT_STEREO else MPEGMode.MONO
        gfp.quality = encodingOptions.effort.lameQuality
        gfp.bWriteVbrTag = false
        gfp.write_id3tag_automatic = false

        val standardRates = if (outSampleRate >= 32_000) MPEG1_BITRATES else MPEG2_BITRATES
        val useCbr = encodingOptions.bitrateMode == AudioBitrateMode.CBR && clampedBitrate in standardRates
        if (useCbr) {
            gfp.VBR = VbrMode.vbr_off
            gfp.brate = clampedBitrate
        } else {
            // Use ABR for Smart VBR and for non-standard rates like 168 kbps that aren't exact MPEG frame steps.
            val minRate = standardRates.first()
            val maxRate = standardRates.last()
            val targetAbr = clampedBitrate.coerceIn(minRate, maxRate)
            gfp.VBR = VbrMode.vbr_abr
            gfp.VBR_mean_bitrate_kbps = targetAbr
            gfp.VBR_min_bitrate_kbps = minRate
            gfp.VBR_max_bitrate_kbps = maxRate
        }

        val initRes = lame.lame_init_params(gfp)
        check(initRes >= 0) { "lame_init_params failed with code $initRes (rate=$sampleRateHz, ch=${this.channelCount}, out=$outSampleRate, brate=$clampedBitrate)" }

        outputStream = BufferedOutputStream(FileOutputStream(outputFile), STREAM_BUFFER_BYTES)
    }

    override fun writePcm(samples: ShortArray, count: Int) {
        if (closed || count <= 0) return
        val safeCount = minOf(count, samples.size)
        val frames = safeCount / channelCount
        if (frames <= 0) return

        if (left.size < frames) {
            left = IntArray(frames)
        }
        if (channelCount == 2 && right.size < frames) {
            right = IntArray(frames)
        }
        val requiredOut = maxOf(MIN_OUT_BUFFER_BYTES, (frames * 5) / 4 + 7_200)
        if (outBuf.size < requiredOut) {
            outBuf = ByteArray(requiredOut)
        }

        val rightBuffer = if (channelCount == 2) {
            for (i in 0 until frames) {
                left[i] = samples[i * 2].toInt() shl 16
                right[i] = samples[i * 2 + 1].toInt() shl 16
            }
            right
        } else {
            for (i in 0 until frames) {
                left[i] = samples[i].toInt() shl 16
            }
            left
        }

        val bytesEncoded = lame.lame_encode_buffer_int(gfp, left, rightBuffer, frames, outBuf, 0, outBuf.size)
        if (bytesEncoded > 0) {
            outputStream.write(outBuf, 0, bytesEncoded)
        } else if (bytesEncoded < 0) {
            error("LAME encode failed with error code $bytesEncoded")
        }
    }

    override fun finish() {
        if (closed) return
        closed = true
        var finishError: Throwable? = null
        try {
            val flushed = lame.lame_encode_flush(gfp, outBuf, 0, outBuf.size)
            if (flushed > 0) {
                outputStream.write(outBuf, 0, flushed)
            }
            outputStream.flush()
        } catch (t: Throwable) {
            finishError = t
        } finally {
            runCatching { outputStream.close() }
            runCatching { lame.lame_close(gfp) }
        }
        if (finishError != null) {
            throw finishError
        }
    }

    override fun abort() {
        if (closed) return
        closed = true
        runCatching { outputStream.close() }
        runCatching { lame.lame_close(gfp) }
        outputFile.delete()
    }

    private fun selectOutputSampleRate(inputRate: Int, bitrateKbps: Int): Int {
        val candidates = if (bitrateKbps < 32) {
            intArrayOf(16_000, 22_050, 24_000)
        } else if (bitrateKbps > 160) {
            intArrayOf(32_000, 44_100, 48_000)
        } else {
            intArrayOf(16_000, 22_050, 24_000, 32_000, 44_100, 48_000)
        }
        return candidates.minByOrNull { abs(it - inputRate) } ?: 48_000
    }

    companion object {
        private const val MIN_OUT_BUFFER_BYTES = 16_384
        private const val STREAM_BUFFER_BYTES = 32_768

        private val MPEG1_BITRATES = setOf(
            32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320,
        )
        private val MPEG2_BITRATES = setOf(
            16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160,
        )
    }
}
