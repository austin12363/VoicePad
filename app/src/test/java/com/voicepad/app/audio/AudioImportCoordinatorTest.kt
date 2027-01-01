package com.voicepad.app.audio

import com.voicepad.app.speech.TranscriptionWorker
import com.voicepad.app.util.computeTranscriptionPercent
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioImportCoordinatorTest {

    @Test
    fun resolveFileExtension_prefersKnownExtensionsAndFallsBackToMime() {
        assertEquals("mp3", AudioImportCoordinator.resolveFileExtension("interview.mp3", null))
        assertEquals("m4a", AudioImportCoordinator.resolveFileExtension("VOICE.M4A", "application/octet-stream"))
        assertEquals("wav", AudioImportCoordinator.resolveFileExtension("clip.wav", null))
        assertEquals("flac", AudioImportCoordinator.resolveFileExtension("studio.flac", null))
        assertEquals("opus", AudioImportCoordinator.resolveFileExtension("note.opus", null))
        assertEquals("ogg", AudioImportCoordinator.resolveFileExtension("note.ogg", null))
        assertEquals("amr", AudioImportCoordinator.resolveFileExtension("memo.amr", null))
        assertEquals("webm", AudioImportCoordinator.resolveFileExtension("meeting.webm", null))
        assertEquals("3gp", AudioImportCoordinator.resolveFileExtension("call.3gp", null))

        assertEquals("mp3", AudioImportCoordinator.resolveFileExtension("noext", "audio/mpeg"))
        assertEquals("m4a", AudioImportCoordinator.resolveFileExtension("noext", "audio/mp4; codecs=mp4a.40.2"))
        assertEquals("ogg", AudioImportCoordinator.resolveFileExtension(null, "application/ogg"))
        assertEquals("wav", AudioImportCoordinator.resolveFileExtension("note.bin", "audio/x-wav"))
        assertEquals("flac", AudioImportCoordinator.resolveFileExtension("track", "audio/flac"))
        assertEquals("ogg", AudioImportCoordinator.resolveFileExtension("unknown.xyz", "application/octet-stream"))
        assertEquals("ogg", AudioImportCoordinator.resolveFileExtension(null, null))
    }

    @Test
    fun deriveTitleFromFileName_cleansSeparatorsAndGuardsBlankNames() {
        assertEquals("Meeting notes", AudioImportCoordinator.deriveTitleFromFileName("Meeting_notes.mp3"))
        assertEquals("Taglish call 2026", AudioImportCoordinator.deriveTitleFromFileName("dir/Taglish___call   2026.m4a"))
        assertNull(AudioImportCoordinator.deriveTitleFromFileName(""))
        assertNull(AudioImportCoordinator.deriveTitleFromFileName("   .mp3"))
        assertNull(AudioImportCoordinator.deriveTitleFromFileName("___---.wav"))
        assertNull(AudioImportCoordinator.deriveTitleFromFileName(null))

        val longName = "a".repeat(120) + ".mp3"
        val derived = AudioImportCoordinator.deriveTitleFromFileName(longName)
        assertEquals(80, derived?.length)
    }

    @Test
    fun audioCodecPathHelpers_returnAccurateExtensionsLabelsAndMimeTypes() {
        assertEquals("ogg", AudioCodec.fileExtensionForPath("/recordings/a.ogg"))
        assertEquals("opus", AudioCodec.fileExtensionForPath("/recordings/a.opus"))
        assertEquals("m4a", AudioCodec.fileExtensionForPath("/recordings/a.m4a"))
        assertEquals("aac", AudioCodec.fileExtensionForPath("/recordings/a.AAC"))
        assertEquals("mp3", AudioCodec.fileExtensionForPath("/recordings/a.mp3"))
        assertEquals("wav", AudioCodec.fileExtensionForPath("/recordings/a.wav"))
        assertEquals("flac", AudioCodec.fileExtensionForPath("/recordings/a.flac"))
        assertEquals("amr", AudioCodec.fileExtensionForPath("/recordings/a.amr"))
        assertEquals("3gp", AudioCodec.fileExtensionForPath("/recordings/a.3gp"))
        assertEquals("webm", AudioCodec.fileExtensionForPath("/recordings/a.webm"))
        assertEquals("ogg", AudioCodec.fileExtensionForPath("/recordings/noext"))

        assertEquals("OPUS", AudioCodec.shortFormatLabelForPath("a.opus"))
        assertEquals("OPUS", AudioCodec.shortFormatLabelForPath("a.ogg"))
        assertEquals("AAC", AudioCodec.shortFormatLabelForPath("a.m4a"))
        assertEquals("MP3", AudioCodec.shortFormatLabelForPath("a.mp3"))
        assertEquals("WAV", AudioCodec.shortFormatLabelForPath("a.wav"))
        assertEquals("FLAC", AudioCodec.shortFormatLabelForPath("a.flac"))
        assertEquals("AMR", AudioCodec.shortFormatLabelForPath("a.amr"))
        assertEquals("3GP", AudioCodec.shortFormatLabelForPath("a.3gp"))
        assertEquals("WEBM", AudioCodec.shortFormatLabelForPath("a.webm"))

        assertEquals("audio/ogg", AudioCodec.mimeTypeForPath("a.ogg"))
        assertEquals("audio/opus", AudioCodec.mimeTypeForPath("a.opus"))
        assertEquals("audio/mp4", AudioCodec.mimeTypeForPath("a.m4a"))
        assertEquals("audio/aac", AudioCodec.mimeTypeForPath("a.aac"))
        assertEquals("audio/mpeg", AudioCodec.mimeTypeForPath("a.mp3"))
        assertEquals("audio/wav", AudioCodec.mimeTypeForPath("a.wav"))
        assertEquals("audio/flac", AudioCodec.mimeTypeForPath("a.flac"))
        assertEquals("audio/amr", AudioCodec.mimeTypeForPath("a.amr"))
        assertEquals("audio/3gpp", AudioCodec.mimeTypeForPath("a.3gp"))
        assertEquals("audio/webm", AudioCodec.mimeTypeForPath("a.webm"))
        assertEquals("audio/*", AudioCodec.mimeTypeForPath("a.xyz"))
    }

    @Test
    fun computePeaksFromPcm_handlesEmptySilenceAndLoudSignals() {
        assertTrue(WaveformNormalizer.computePeaksFromPcm(FloatArray(0)).isEmpty())
        assertTrue(WaveformNormalizer.computePeaksFromPcm(FloatArray(100), targetBars = 0).isEmpty())

        val silence = FloatArray(16_000) { 0f }
        val silenceBars = WaveformNormalizer.computePeaksFromPcm(silence, targetBars = 32)
        assertEquals(32, silenceBars.size)
        assertTrue(silenceBars.all { it == WaveformNormalizer.MIN_BAR_HEIGHT })

        val sine = FloatArray(16_000) { i ->
            (0.6 * sin(2.0 * PI * 440.0 * i / 16_000.0)).toFloat()
        }
        val sineBars = WaveformNormalizer.computePeaksFromPcm(sine, targetBars = 32)
        assertEquals(32, sineBars.size)
        assertTrue(sineBars.all { it in WaveformNormalizer.MIN_BAR_HEIGHT..WaveformNormalizer.MAX_BAR_HEIGHT })
        assertTrue(sineBars.average() > silenceBars.average() + 0.3)

        val shortSignal = FloatArray(10) { 0.5f }
        assertEquals(10, WaveformNormalizer.computePeaksFromPcm(shortSignal, targetBars = 64).size)
    }

    @Test
    fun computeTranscriptionPercent_clampsAndReturnsNullWhenTotalUnset() {
        assertNull(computeTranscriptionPercent(progress = 0, total = 0))
        assertNull(computeTranscriptionPercent(progress = 3, total = -1))
        assertEquals(0, computeTranscriptionPercent(progress = 0, total = 100))
        assertEquals(42, computeTranscriptionPercent(progress = 42, total = 100))
        assertEquals(40, computeTranscriptionPercent(progress = 2, total = 5))
        assertEquals(0, computeTranscriptionPercent(progress = -10, total = 100))
        assertEquals(100, computeTranscriptionPercent(progress = 150, total = 100))
    }

    @Test
    fun computeWeightedProgressPercent_weightsByDurationAndReachesHundred() {
        assertEquals(0, TranscriptionWorker.computeWeightedProgressPercent(0L, 10_000L, 0, 0))
        assertEquals(0, TranscriptionWorker.computeWeightedProgressPercent(0L, 10_000L, 0, 3))
        assertEquals(25, TranscriptionWorker.computeWeightedProgressPercent(2_500L, 10_000L, 1, 3))
        assertEquals(75, TranscriptionWorker.computeWeightedProgressPercent(7_500L, 10_000L, 2, 3))
        assertEquals(99, TranscriptionWorker.computeWeightedProgressPercent(10_000L, 10_000L, 2, 3))
        assertEquals(100, TranscriptionWorker.computeWeightedProgressPercent(10_000L, 10_000L, 3, 3))
        assertEquals(100, TranscriptionWorker.computeWeightedProgressPercent(4_000L, 4_000L, 1, 1))
        assertEquals(50, TranscriptionWorker.computeWeightedProgressPercent(0L, 0L, 1, 2))
    }
}
