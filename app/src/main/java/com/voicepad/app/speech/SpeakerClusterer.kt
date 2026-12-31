package com.voicepad.app.speech

import kotlin.math.sqrt

/**
 * Pure-Kotlin online cosine-similarity speaker clusterer for grouping utterance
 * voiceprint embeddings into numbered speakers (`1..maxSpeakers`) with running
 * L2-normalized centroid refinement.
 */
class SpeakerClusterer(
    private val similarityThreshold: Float = WhisperTuningConfig.DEFAULT_SPEAKER_THRESHOLD,
    private val maxSpeakers: Int = 8,
) {
    private data class Cluster(
        val id: Int,
        var centroid: FloatArray,
        var count: Int,
    )

    private val clusters = mutableListOf<Cluster>()

    fun assignSpeaker(embedding: FloatArray): Int {
        val normalized = l2Normalize(embedding) ?: return 1
        if (clusters.isEmpty()) {
            clusters += Cluster(id = 1, centroid = normalized, count = 1)
            return 1
        }

        var bestCluster: Cluster? = null
        var bestSimilarity = Float.NEGATIVE_INFINITY
        for (cluster in clusters) {
            val sim = dot(cluster.centroid, normalized)
            if (sim > bestSimilarity) {
                bestSimilarity = sim
                bestCluster = cluster
            }
        }

        return if (bestCluster != null && (bestSimilarity >= similarityThreshold || clusters.size >= maxSpeakers)) {
            updateCentroid(bestCluster, normalized)
            bestCluster.id
        } else {
            val nextId = clusters.size + 1
            clusters += Cluster(id = nextId, centroid = normalized, count = 1)
            nextId
        }
    }

    fun reset() {
        clusters.clear()
    }

    private fun updateCentroid(cluster: Cluster, sample: FloatArray) {
        val prevWeight = cluster.count.toFloat()
        val nextCount = cluster.count + 1
        val merged = FloatArray(cluster.centroid.size) { i ->
            (cluster.centroid[i] * prevWeight + sample[i]) / nextCount
        }
        val normalized = l2Normalize(merged) ?: return
        cluster.centroid = normalized
        cluster.count = nextCount
    }

    companion object {
        fun speakerDisplayLabel(speakerIndex: Int): String = "Speaker ${speakerIndex.coerceAtLeast(1)}"

        fun l2Normalize(vector: FloatArray): FloatArray? {
            if (vector.isEmpty()) return null
            var sumSq = 0.0
            for (v in vector) {
                if (!v.isFinite()) return null
                sumSq += v.toDouble() * v.toDouble()
            }
            val norm = sqrt(sumSq)
            if (norm <= 1e-8) return null
            return FloatArray(vector.size) { i -> (vector[i] / norm).toFloat() }
        }

        fun dot(a: FloatArray, b: FloatArray): Float {
            val len = minOf(a.size, b.size)
            var sum = 0.0
            for (i in 0 until len) {
                sum += a[i].toDouble() * b[i].toDouble()
            }
            return sum.toFloat()
        }
    }
}
