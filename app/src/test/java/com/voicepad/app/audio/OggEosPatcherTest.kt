package com.voicepad.app.audio

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OggEosPatcherTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun patchesFinalPageEosFlagAndUpdatesRfc3533Crc() {
        val page1 = buildOggPage(headerType = 0x02, payload = byteArrayOf(1, 2, 3, 4))
        val page2 = buildOggPage(headerType = 0x00, payload = byteArrayOf(5, 6, 7, 8, 9))
        val file = tempFolder.newFile("sample.ogg")
        file.writeBytes(page1 + page2)

        assertTrue(OggEosPatcher.patchLastPageEos(file))

        val patched = file.readBytes()
        // First page must remain untouched.
        assertEquals(0x02, patched[5].toInt() and 0xFF)
        val p2Start = page1.size
        // Second page must now carry EOS bit (0x04).
        assertEquals(0x04, patched[p2Start + 5].toInt() and 0xFF)

        // Verify stored little-endian CRC matches recomputed CRC with zeroed CRC field.
        val storedCrc = ByteBuffer.wrap(patched, p2Start + 22, 4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .int
        val crcCopy = patched.copyOfRange(p2Start, patched.size)
        crcCopy[22] = 0
        crcCopy[23] = 0
        crcCopy[24] = 0
        crcCopy[25] = 0
        assertEquals(OggEosPatcher.computeCrc32(crcCopy), storedCrc)

        // Patching a second time is a safe no-op returning false.
        assertFalse(OggEosPatcher.patchLastPageEos(file))
    }

    @Test
    fun returnsFalseForMalformedOrMissingFiles() {
        val missing = File(tempFolder.root, "missing.ogg")
        assertFalse(OggEosPatcher.patchLastPageEos(missing))

        val truncated = tempFolder.newFile("bad.ogg")
        truncated.writeBytes(byteArrayOf('O'.code.toByte(), 'g'.code.toByte(), 'g'.code.toByte()))
        assertFalse(OggEosPatcher.patchLastPageEos(truncated))

        val randomBytes = tempFolder.newFile("random.ogg")
        randomBytes.writeBytes(ByteArray(128) { it.toByte() })
        assertFalse(OggEosPatcher.patchLastPageEos(randomBytes))
    }

    private fun buildOggPage(headerType: Int, payload: ByteArray): ByteArray {
        val page = ByteArray(27 + 1 + payload.size)
        page[0] = 'O'.code.toByte()
        page[1] = 'g'.code.toByte()
        page[2] = 'g'.code.toByte()
        page[3] = 'S'.code.toByte()
        page[4] = 0 // version 0
        page[5] = headerType.toByte()
        page[26] = 1 // 1 segment
        page[27] = payload.size.toByte()
        System.arraycopy(payload, 0, page, 28, payload.size)
        val crc = OggEosPatcher.computeCrc32(page)
        page[22] = (crc and 0xFF).toByte()
        page[23] = ((crc ushr 8) and 0xFF).toByte()
        page[24] = ((crc ushr 16) and 0xFF).toByte()
        page[25] = ((crc ushr 24) and 0xFF).toByte()
        return page
    }
}
