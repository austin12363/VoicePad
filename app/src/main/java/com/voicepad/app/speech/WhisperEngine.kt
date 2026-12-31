package com.voicepad.app.speech

import android.content.Context
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.DeviceTierDetector
import com.voicepad.app.model.ModelConfig
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.model.WhisperModelVariant
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class ChunkTranscriptionResult(
    val text: String,
    val detectedLanguage: String,
)

class WhisperEngine(
    context: Context,
    private val deviceCapabilities: DeviceCapabilities = DeviceTierDetector.detect(context),
) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()

    @Volatile
    private var recognizer: OfflineRecognizer? = null
    private var loadedVariant: WhisperModelVariant? = null
    private var currentTask: String = TASK_TRANSCRIBE
    private var loadedTailPaddings: Int = DEFAULT_TAIL_PADDINGS
    private var loadedNumThreads: Int = deviceCapabilities.recommendedThreads

    val numThreads: Int = deviceCapabilities.recommendedThreads

    val isLoaded: Boolean
        get() = recognizer != null

    suspend fun selfCheck(
        variant: WhisperModelVariant? = null,
    ): Result<Unit> = withContext(SpeechInferenceDispatcher.dispatcher) {
        try {
            mutex.withLock {
                val targetVariant = resolveActiveVariant(variant)
                ensureModelFilesPresent(targetVariant)
                ensureRecognizerLocked(
                    variant = targetVariant,
                    task = TASK_TRANSCRIBE,
                    tuning = WhisperTuningConfig(),
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun transcribeChunk(
        samples16k: FloatArray,
        language: String,
        task: String,
        variant: WhisperModelVariant? = null,
        tuning: WhisperTuningConfig = WhisperTuningConfig(),
    ): ChunkTranscriptionResult {
        val spec = WhisperLanguages.parseLanguageSpec(language)
        val normalizedTask = normalizeTask(task)
        if (samples16k.isEmpty()) {
            return ChunkTranscriptionResult(
                text = "",
                detectedLanguage = (spec as? WhisperLanguages.LanguageSpec.Fixed)?.code.orEmpty(),
            )
        }

        return withContext(SpeechInferenceDispatcher.dispatcher) {
            mutex.withLock {
                val targetVariant = resolveActiveVariant(variant)
                ensureModelFilesPresent(targetVariant)
                val rec = ensureRecognizerLocked(
                    variant = targetVariant,
                    task = normalizedTask,
                    tuning = tuning,
                )
                val stream = rec.createStream()
                try {
                    // sherpa-onnx v2.0.4: never pass non-empty 'language' together with 'language_candidates'.
                    when (spec) {
                        WhisperLanguages.LanguageSpec.Auto -> {
                            stream.setOption(OPTION_LANGUAGE, "")
                        }
                        is WhisperLanguages.LanguageSpec.Fixed -> {
                            stream.setOption(OPTION_LANGUAGE, spec.code)
                        }
                        is WhisperLanguages.LanguageSpec.CodeSwitch -> {
                            stream.setOption(OPTION_LANGUAGE, "")
                            stream.setOption(
                                OPTION_LANGUAGE_CANDIDATES,
                                spec.candidates.joinToString(","),
                            )
                        }
                    }

                    stream.acceptWaveform(samples16k, SAMPLE_RATE_HZ)
                    rec.decode(stream)
                    val result = rec.getResult(stream)
                    val cleanedText = result.text.trim()
                    val detected = normalizeDetectedLanguage(result.lang)
                        .ifEmpty { (spec as? WhisperLanguages.LanguageSpec.Fixed)?.code.orEmpty() }
                    ChunkTranscriptionResult(
                        text = cleanedText,
                        detectedLanguage = detected,
                    )
                } finally {
                    stream.release()
                }
            }
        }
    }

    suspend fun release() = withContext(SpeechInferenceDispatcher.dispatcher) {
        mutex.withLock {
            releaseLocked()
        }
    }

    internal fun releaseLocked() {
        recognizer?.release()
        recognizer = null
        loadedVariant = null
        currentTask = TASK_TRANSCRIBE
        loadedTailPaddings = DEFAULT_TAIL_PADDINGS
        loadedNumThreads = deviceCapabilities.recommendedThreads
    }

    private fun resolveActiveVariant(explicit: WhisperModelVariant?): WhisperModelVariant =
        explicit ?: SpeechRuntimeDependencies.modelManager?.activeVariant
            ?: deviceCapabilities.recommendedAsrModel

    private fun ensureRecognizerLocked(
        variant: WhisperModelVariant,
        task: String,
        tuning: WhisperTuningConfig,
    ): OfflineRecognizer {
        val targetThreads = tuning.effectiveThreads(deviceCapabilities)
        val targetTailPaddings = tuning.tailPaddings.coerceIn(200, 3_000)

        val existing = recognizer
        if (existing != null && (loadedVariant != variant || loadedNumThreads != targetThreads)) {
            // Release old model before allocating the new one so both never overlap in RAM.
            existing.release()
            recognizer = null
            loadedVariant = null
        }

        val current = recognizer
        if (current == null) {
            val created = OfflineRecognizer(
                assetManager = null,
                config = buildConfig(
                    variant = variant,
                    language = "",
                    task = task,
                    tailPaddings = targetTailPaddings,
                    threads = targetThreads,
                ),
            )
            recognizer = created
            loadedVariant = variant
            currentTask = task
            loadedTailPaddings = targetTailPaddings
            loadedNumThreads = targetThreads
            return created
        }

        if (task != currentTask || targetTailPaddings != loadedTailPaddings) {
            // Update task/tailPaddings in place without reloading the ONNX model.
            current.setConfig(
                buildConfig(
                    variant = variant,
                    language = "",
                    task = task,
                    tailPaddings = targetTailPaddings,
                    threads = targetThreads,
                ),
            )
            currentTask = task
            loadedTailPaddings = targetTailPaddings
        }
        return current
    }

    private fun ensureModelFilesPresent(variant: WhisperModelVariant) {
        val missingOrIncomplete = variant.requiredFiles.filter { spec ->
            val file = ModelConfig.modelFile(appContext, spec, variant)
            !file.isFile || file.length() != spec.expectedBytes
        }
        if (missingOrIncomplete.isNotEmpty()) {
            val names = missingOrIncomplete.joinToString(", ") { it.fileName }
            throw IllegalStateException(
                "${variant.displayName} files are missing or incomplete ($names). Download the model in Settings.",
            )
        }
    }

    private fun buildConfig(
        variant: WhisperModelVariant,
        language: String,
        task: String,
        tailPaddings: Int,
        threads: Int,
    ): OfflineRecognizerConfig = OfflineRecognizerConfig(
        featConfig = FeatureConfig(
            sampleRate = SAMPLE_RATE_HZ,
            featureDim = variant.featureDim,
        ),
        modelConfig = OfflineModelConfig(
            whisper = OfflineWhisperModelConfig(
                encoder = ModelConfig.modelFile(appContext, variant.encoderSpec, variant).absolutePath,
                decoder = ModelConfig.modelFile(appContext, variant.decoderSpec, variant).absolutePath,
                language = language,
                task = task,
                tailPaddings = tailPaddings,
            ),
            tokens = ModelConfig.modelFile(appContext, variant.tokensSpec, variant).absolutePath,
            numThreads = threads,
            provider = "cpu",
        ),
    )

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val TASK_TRANSCRIBE = "transcribe"
        const val TASK_TRANSLATE = "translate"

        private const val OPTION_LANGUAGE = "language"
        private const val OPTION_LANGUAGE_CANDIDATES = "language_candidates"
        private const val DEFAULT_TAIL_PADDINGS = 1000

        private val NON_SPEECH_MARKER_REGEX = Regex(
            """^(\[[^\]]*]|\([^)]*\)|\*[^*]*\*|♪+)$""",
            RegexOption.IGNORE_CASE,
        )

        internal fun normalizeLanguage(language: String): String =
            WhisperLanguages.normalizeCode(language)

        internal fun normalizeTask(task: String): String =
            if (task.trim().lowercase(Locale.ROOT) == TASK_TRANSLATE) {
                TASK_TRANSLATE
            } else {
                TASK_TRANSCRIBE
            }

        /**
         * Filters blank outputs, pure punctuation, and common Whisper non-speech
         * markers emitted on silence or ambient noise (e.g. `[BLANK_AUDIO]`, `(music)`).
         */
        fun isLikelyHallucination(text: String): Boolean {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return true
            if (NON_SPEECH_MARKER_REGEX.matches(trimmed)) return true
            if (trimmed.none { it.isLetterOrDigit() }) return true
            return false
        }

        private fun normalizeDetectedLanguage(rawLang: String): String =
            rawLang
                .trim()
                .removePrefix("<|")
                .removeSuffix("|>")
                .trim()
                .lowercase(Locale.ROOT)
    }
}
