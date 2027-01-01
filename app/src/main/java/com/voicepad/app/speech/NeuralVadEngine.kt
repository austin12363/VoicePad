package com.voicepad.app.speech

import android.content.Context
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Per-frame speech probabilities produced by the bundled Silero VAD ONNX model.
 */
data class VadProbabilityCurve(
    val probabilities: FloatArray,
    val frameDurationMs: Long = NeuralVadEngine.FRAME_DURATION_MS,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VadProbabilityCurve) return false
        return frameDurationMs == other.frameDurationMs &&
            probabilities.contentEquals(other.probabilities)
    }

    override fun hashCode(): Int {
        var result = probabilities.contentHashCode()
        result = 31 * result + frameDurationMs.hashCode()
        return result
    }
}

/**
 * On-device neural Voice Activity Detector backed by `sherpa-onnx` and the bundled
 * `silero_vad.int8.onnx` asset (~213 KB). Computes 32 ms speech probability curves
 * for noise-robust phrase chunking and word-level alignment gating.
 */
class NeuralVadEngine(context: Context) {
    private val appContext: Context = context.applicationContext
    private val mutex = Mutex()

    @Volatile
    private var vad: Vad? = null

    suspend fun computeFrameProbabilities(samples16k: FloatArray): VadProbabilityCurve? {
        if (samples16k.isEmpty()) return null
        return withContext(SpeechInferenceDispatcher.dispatcher) {
            mutex.withLock {
                try {
                    val detector = ensureVadLocked()
                    detector.reset()

                    val fullFrames = samples16k.size / WINDOW_SAMPLES
                    val remainder = samples16k.size % WINDOW_SAMPLES
                    val includeTail = remainder >= MIN_TAIL_SAMPLES
                    val totalFrames = fullFrames + if (includeTail) 1 else 0
                    if (totalFrames <= 0) return@withLock null

                    val probabilities = FloatArray(totalFrames)
                    val window = FloatArray(WINDOW_SAMPLES)

                    for (frame in 0 until fullFrames) {
                        val srcOffset = frame * WINDOW_SAMPLES
                        samples16k.copyInto(
                            destination = window,
                            destinationOffset = 0,
                            startIndex = srcOffset,
                            endIndex = srcOffset + WINDOW_SAMPLES,
                        )
                        probabilities[frame] = detector.compute(window).coerceIn(0f, 1f)
                    }

                    if (includeTail) {
                        window.fill(0f)
                        val srcOffset = fullFrames * WINDOW_SAMPLES
                        samples16k.copyInto(
                            destination = window,
                            destinationOffset = 0,
                            startIndex = srcOffset,
                            endIndex = samples16k.size,
                        )
                        probabilities[fullFrames] = detector.compute(window).coerceIn(0f, 1f)
                    }

                    VadProbabilityCurve(
                        probabilities = probabilities,
                        frameDurationMs = FRAME_DURATION_MS,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    releaseLocked()
                    null
                }
            }
        }
    }

    suspend fun release() = withContext(SpeechInferenceDispatcher.dispatcher) {
        mutex.withLock {
            releaseLocked()
        }
    }

    private fun ensureVadLocked(): Vad {
        return vad ?: Vad(
            assetManager = appContext.assets,
            config = VadModelConfig(
                sileroVadModelConfig = SileroVadModelConfig(
                    model = ASSET_NAME,
                    threshold = 0.45f,
                    minSilenceDuration = 0.25f,
                    minSpeechDuration = 0.15f,
                    windowSize = WINDOW_SAMPLES,
                    maxSpeechDuration = 15f,
                ),
                sampleRate = SAMPLE_RATE_HZ,
                numThreads = 1,
                provider = "cpu",
                debug = false,
            ),
        ).also { created ->
            vad = created
        }
    }

    private fun releaseLocked() {
        vad?.release()
        vad = null
    }

    companion object {
        const val ASSET_NAME = "silero_vad.int8.onnx"
        const val SAMPLE_RATE_HZ = 16_000
        const val WINDOW_SAMPLES = 512
        const val FRAME_DURATION_MS = 32L
        private const val MIN_TAIL_SAMPLES = 160
    }
}
