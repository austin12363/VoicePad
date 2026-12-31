package com.voicepad.app.audio

import java.io.File
import java.io.RandomAccessFile

/**
 * Marks the final Ogg page in a muxed `.ogg` file with the RFC 3533 EOS flag
 * (`0x04`) and recomputes its page CRC-32.
 *
 * AOSP's `MediaMuxer(MUXER_OUTPUT_OGG)` sets `mReachedEOS` after writing the
 * final packet, leaving the last page without the terminating EOS bit. Some
 * desktop/browser demuxers reject files missing that bit.
 */
object OggEosPatcher {

    private const val OGG_MAGIC_0: Byte = 'O'.code.toByte()
    private const val OGG_MAGIC_1: Byte = 'g'.code.toByte()
    private const val OGG_MAGIC_2: Byte = 'g'.code.toByte()
    private const val OGG_MAGIC_3: Byte = 'S'.code.toByte()

    private const val HEADER_FIXED_SIZE = 27
    private const val HEADER_TYPE_OFFSET = 5
    private const val CRC_OFFSET = 22
    private const val PAGE_SEGMENTS_OFFSET = 26
    private const val EOS_FLAG = 0x04
    private const val MAX_SCAN_TAIL_BYTES = 65_536

    private val crcTable: IntArray = IntArray(256) { index ->
        var r = index shl 24
        repeat(8) {
            r = if ((r and Int.MIN_VALUE) != 0) {
                (r shl 1) xor 0x04C11DB7
            } else {
                r shl 1
            }
        }
        r
    }

    /**
     * Computes RFC 3533 Ogg CRC-32 (polynomial `0x04C11DB7`, MSB-first, no final XOR).
     */
    fun computeCrc32(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Int {
        var crc = 0
        val end = offset + length
        for (i in offset until end) {
            val idx = ((crc ushr 24) xor (data[i].toInt() and 0xFF)) and 0xFF
            crc = (crc shl 8) xor crcTable[idx]
        }
        return crc
    }

    /**
     * Sets the EOS flag on the final Ogg page in [file] and updates its CRC-32.
     * Returns `true` if the file was modified, or `false` if already patched or malformed.
     */
    fun patchLastPageEos(file: File): Boolean {
        if (!file.exists() || !file.isFile) return false
        return runCatching {
            RandomAccessFile(file, "rw").use { raf ->
                val fileLength = raf.length()
                if (fileLength < HEADER_FIXED_SIZE) return@use false

                val scanLen = minOf(fileLength, MAX_SCAN_TAIL_BYTES.toLong()).toInt()
                val tailStart = fileLength - scanLen
                val tail = ByteArray(scanLen)
                raf.seek(tailStart)
                raf.readFully(tail)

                val pageOffset = findLastValidPageOffset(tail) ?: return@use false
                val headerType = tail[pageOffset + HEADER_TYPE_OFFSET].toInt() and 0xFF
                if ((headerType and EOS_FLAG) != 0) {
                    return@use false
                }

                tail[pageOffset + HEADER_TYPE_OFFSET] = (headerType or EOS_FLAG).toByte()
                // Zero the CRC field before recomputing over the entire page.
                tail[pageOffset + CRC_OFFSET] = 0
                tail[pageOffset + CRC_OFFSET + 1] = 0
                tail[pageOffset + CRC_OFFSET + 2] = 0
                tail[pageOffset + CRC_OFFSET + 3] = 0

                val pageLen = tail.size - pageOffset
                val crc = computeCrc32(tail, pageOffset, pageLen)
                tail[pageOffset + CRC_OFFSET] = (crc and 0xFF).toByte()
                tail[pageOffset + CRC_OFFSET + 1] = ((crc ushr 8) and 0xFF).toByte()
                tail[pageOffset + CRC_OFFSET + 2] = ((crc ushr 16) and 0xFF).toByte()
                tail[pageOffset + CRC_OFFSET + 3] = ((crc ushr 24) and 0xFF).toByte()

                // Only the header type byte and 4-byte CRC need to be written back.
                raf.seek(tailStart + pageOffset + HEADER_TYPE_OFFSET)
                raf.write(tail[pageOffset + HEADER_TYPE_OFFSET].toInt())
                raf.seek(tailStart + pageOffset + CRC_OFFSET)
                raf.write(tail, pageOffset + CRC_OFFSET, 4)
                true
            }
        }.getOrDefault(false)
    }

    private fun findLastValidPageOffset(tail: ByteArray): Int? {
        for (i in (tail.size - HEADER_FIXED_SIZE) downTo 0) {
            if (
                tail[i] != OGG_MAGIC_0 ||
                tail[i + 1] != OGG_MAGIC_1 ||
                tail[i + 2] != OGG_MAGIC_2 ||
                tail[i + 3] != OGG_MAGIC_3
            ) {
                continue
            }
            if (tail[i + 4].toInt() != 0) continue // Ogg stream structure version must be 0
            val pageSegments = tail[i + PAGE_SEGMENTS_OFFSET].toInt() and 0xFF
            val segmentTableEnd = i + HEADER_FIXED_SIZE + pageSegments
            if (segmentTableEnd > tail.size) continue

            var bodyLength = 0
            for (s in (i + HEADER_FIXED_SIZE) until segmentTableEnd) {
                bodyLength += tail[s].toInt() and 0xFF
            }
            if (segmentTableEnd + bodyLength == tail.size) {
                return i
            }
        }
        return null
    }
}
