package com.voicepad.app.data.db

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

@Serializable
data class WordTiming(
    val startMs: Long,
    val endMs: Long,
)

@Serializable
data class TranscriptSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val languageCode: String = "",
    val speakerLabel: String? = null,
    val wordTimings: List<WordTiming> = emptyList(),
)

object TranscriptSegmentCodec {
    private val json = Json {
        ignoreUnknownKeys = true
    }

    private val segmentsSerializer = ListSerializer(TranscriptSegment.serializer())
    private val peaksSerializer = ListSerializer(Float.serializer())

    fun encodeSegments(segments: List<TranscriptSegment>): String =
        json.encodeToString(segmentsSerializer, segments)

    fun decodeSegments(rawJson: String): List<TranscriptSegment> {
        if (rawJson.isBlank()) return emptyList()
        return try {
            json.decodeFromString(segmentsSerializer, rawJson)
        } catch (_: SerializationException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    fun buildFullTranscript(segments: List<TranscriptSegment>): String {
        val nonBlank = segments.filter { it.text.trim().isNotEmpty() }
        if (nonBlank.isEmpty()) return ""
        val hasSpeakers = nonBlank.any { !it.speakerLabel.isNullOrBlank() }
        if (!hasSpeakers) {
            return nonBlank.joinToString(separator = "\n\n") { it.text.trim() }
        }
        var lastSpeaker: String? = null
        return nonBlank.joinToString(separator = "\n\n") { segment ->
            val cleanText = segment.text.trim()
            val label = segment.speakerLabel?.trim()?.takeIf { it.isNotEmpty() }
            if (label != null && label != lastSpeaker) {
                lastSpeaker = label
                "$label: $cleanText"
            } else {
                lastSpeaker = label ?: lastSpeaker
                cleanText
            }
        }
    }

    fun encodeWaveformPeaks(peaks: List<Float>): String =
        json.encodeToString(peaksSerializer, peaks)

    fun decodeWaveformPeaks(rawJson: String): List<Float> {
        if (rawJson.isBlank()) return emptyList()
        return try {
            json.decodeFromString(peaksSerializer, rawJson)
        } catch (_: SerializationException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }
}

fun encodeSegments(segments: List<TranscriptSegment>): String =
    TranscriptSegmentCodec.encodeSegments(segments)

fun decodeSegments(json: String): List<TranscriptSegment> =
    TranscriptSegmentCodec.decodeSegments(json)

fun buildFullTranscript(segments: List<TranscriptSegment>): String =
    TranscriptSegmentCodec.buildFullTranscript(segments)

fun encodeWaveformPeaks(peaks: List<Float>): String =
    TranscriptSegmentCodec.encodeWaveformPeaks(peaks)

fun decodeWaveformPeaks(json: String): List<Float> =
    TranscriptSegmentCodec.decodeWaveformPeaks(json)
