package com.voicepad.app.data.db

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

@Serializable
data class TranscriptSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val languageCode: String = "",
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

    fun buildFullTranscript(segments: List<TranscriptSegment>): String =
        segments
            .map { it.text.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(separator = "\n\n")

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
