package com.voicepad.app.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SpeakerClustererTest {

    @Test
    fun assignsConsistentSpeakersAndSplitsDistinctVoices() {
        val clusterer = SpeakerClusterer(similarityThreshold = 0.6f, maxSpeakers = 4)

        val voiceA1 = floatArrayOf(1f, 0f, 0f)
        val voiceA2 = floatArrayOf(0.95f, 0.25f, 0f)
        val voiceB1 = floatArrayOf(0f, 1f, 0f)
        val voiceB2 = floatArrayOf(0.15f, 0.98f, 0f)

        assertEquals(1, clusterer.assignSpeaker(voiceA1))
        assertEquals(1, clusterer.assignSpeaker(voiceA2))
        assertEquals(2, clusterer.assignSpeaker(voiceB1))
        assertEquals(2, clusterer.assignSpeaker(voiceB2))
        assertEquals("Speaker 1", SpeakerClusterer.speakerDisplayLabel(1))
        assertEquals("Speaker 2", SpeakerClusterer.speakerDisplayLabel(2))
    }

    @Test
    fun respectsMaxSpeakersCapAndHandlesDegenerateVectors() {
        val clusterer = SpeakerClusterer(similarityThreshold = 0.9f, maxSpeakers = 2)
        assertEquals(1, clusterer.assignSpeaker(floatArrayOf(1f, 0f, 0f)))
        assertEquals(2, clusterer.assignSpeaker(floatArrayOf(0f, 1f, 0f)))
        // Third orthogonal voice cannot create cluster 3 because maxSpeakers = 2.
        val assigned = clusterer.assignSpeaker(floatArrayOf(0f, 0f, 1f))
        assertEquals(true, assigned in 1..2)

        assertNull(SpeakerClusterer.l2Normalize(floatArrayOf()))
        assertNull(SpeakerClusterer.l2Normalize(floatArrayOf(0f, 0f)))
        assertNull(SpeakerClusterer.l2Normalize(floatArrayOf(Float.NaN, 1f)))
        val norm = SpeakerClusterer.l2Normalize(floatArrayOf(3f, 4f))
        assertNotNull(norm)
        assertEquals(1.0, (norm!![0] * norm[0] + norm[1] * norm[1]).toDouble(), 1e-5)

        clusterer.reset()
        assertEquals(1, clusterer.assignSpeaker(floatArrayOf(0f, 0f, 1f)))
    }
}
