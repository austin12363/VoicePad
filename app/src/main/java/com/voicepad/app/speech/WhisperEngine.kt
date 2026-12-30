package com.voicepad.app.speech

import android.content.Context
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.voicepad.app.model.ModelConfig
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class ChunkTranscriptionResult(
    val text: String,
    val detectedLanguage: String,
)

class WhisperEngine(context: Context) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()

    @Volatile
    private var recognizer: OfflineRecognizer? = null
    private var currentLanguage: String = ""
    private var currentTask: String = TASK_TRANSCRIBE

    private val numThreads: Int =
        (Runtime.getRuntime().availableProcessors() / 2).coerceIn(MIN_THREADS, MAX_THREADS)

    suspend fun selfCheck(): Result<Unit> = withContext(Dispatchers.Default) {
        try {
            mutex.withLock {
                ensureModelFilesPresent()
                if (recognizer == null) {
                    val config = buildConfig(language = "", task = TASK_TRANSCRIBE)
                    recognizer = OfflineRecognizer(assetManager = null, config = config)
                    currentLanguage = ""
                    currentTask = TASK_TRANSCRIBE
                }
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
    ): ChunkTranscriptionResult {
        val normalizedLanguage = normalizeLanguage(language)
        val normalizedTask = normalizeTask(task)
        if (samples16k.isEmpty()) {
            return ChunkTranscriptionResult(
                text = "",
                detectedLanguage = normalizedLanguage,
            )
        }

        return withContext(Dispatchers.Default) {
            mutex.withLock {
                ensureModelFilesPresent()
                val rec = ensureRecognizerLocked(normalizedLanguage, normalizedTask)
                val stream = rec.createStream()
                try {
                    stream.acceptWaveform(samples16k, SAMPLE_RATE_HZ)
                    rec.decode(stream)
                    val result = rec.getResult(stream)
                    val cleanedText = result.text.trim()
                    val detected = normalizeDetectedLanguage(result.lang)
                        .ifEmpty { normalizedLanguage }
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

    suspend fun release() = withContext(Dispatchers.Default) {
        mutex.withLock {
            recognizer?.release()
            recognizer = null
            currentLanguage = ""
            currentTask = TASK_TRANSCRIBE
        }
    }

    private fun ensureRecognizerLocked(
        language: String,
        task: String,
    ): OfflineRecognizer {
        val existing = recognizer
        if (existing == null) {
            val created = OfflineRecognizer(
                assetManager = null,
                config = buildConfig(language = language, task = task),
            )
            recognizer = created
            currentLanguage = language
            currentTask = task
            return created
        }

        if (language != currentLanguage || task != currentTask) {
            // Update language/task in place without reloading the 375 MB ONNX model.
            existing.setConfig(buildConfig(language = language, task = task))
            currentLanguage = language
            currentTask = task
        }
        return existing
    }

    private fun ensureModelFilesPresent() {
        val missingOrIncomplete = ModelConfig.REQUIRED_FILES.filter { spec ->
            val file = ModelConfig.modelFile(appContext, spec)
            !file.isFile || file.length() != spec.expectedBytes
        }
        if (missingOrIncomplete.isNotEmpty()) {
            val names = missingOrIncomplete.joinToString(", ") { it.fileName }
            throw IllegalStateException(
                "Whisper model files are missing or incomplete ($names). Download the model in Settings.",
            )
        }
    }

    private fun buildConfig(
        language: String,
        task: String,
    ): OfflineRecognizerConfig = OfflineRecognizerConfig(
        featConfig = FeatureConfig(
            sampleRate = SAMPLE_RATE_HZ,
            featureDim = WHISPER_FEATURE_DIM,
        ),
        modelConfig = OfflineModelConfig(
            whisper = OfflineWhisperModelConfig(
                encoder = ModelConfig.modelFile(appContext, ModelConfig.ENCODER_SPEC).absolutePath,
                decoder = ModelConfig.modelFile(appContext, ModelConfig.DECODER_SPEC).absolutePath,
                language = language,
                task = task,
                tailPaddings = TAIL_PADDINGS,
            ),
            tokens = ModelConfig.modelFile(appContext, ModelConfig.TOKENS_SPEC).absolutePath,
            numThreads = numThreads,
            provider = "cpu",
        ),
    )

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val TASK_TRANSCRIBE = "transcribe"
        const val TASK_TRANSLATE = "translate"

        private const val WHISPER_FEATURE_DIM = 80
        private const val TAIL_PADDINGS = 1000
        private const val MIN_THREADS = 2
        private const val MAX_THREADS = 4

        internal fun normalizeLanguage(language: String): String =
            language.trim().lowercase(Locale.ROOT)

        internal fun normalizeTask(task: String): String =
            if (task.trim().lowercase(Locale.ROOT) == TASK_TRANSLATE) {
                TASK_TRANSLATE
            } else {
                TASK_TRANSCRIBE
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
