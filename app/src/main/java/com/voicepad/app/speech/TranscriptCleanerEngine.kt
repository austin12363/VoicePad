package com.voicepad.app.speech

import android.content.Context
import android.util.Log
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.model.CleanupLlmModel
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.DeviceTier
import com.voicepad.app.model.DeviceTierDetector
import com.voicepad.app.model.ModelConfig
import dev.ffmpegkit.llama.Llama
import dev.ffmpegkit.llama.LlamaConfig
import dev.ffmpegkit.llama.LlamaModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Optional Stage 2 on-device GGUF transcript cleanup engine powered by llama.cpp.
 * Applies Wispr-style punctuation, filler removal, and self-correction while
 * strictly preserving Tagalog, English, and Taglish code-switching.
 */
class TranscriptCleanerEngine(
    context: Context,
    private val deviceCapabilities: DeviceCapabilities = DeviceTierDetector.detect(context),
    private val whisperEngine: WhisperEngine? = null,
) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()

    @Volatile
    private var loadedModel: LlamaModel? = null
    private var loadedModelSpec: CleanupLlmModel? = null

    val isLoaded: Boolean
        get() = loadedModel != null

    suspend fun cleanSegments(
        segments: List<TranscriptSegment>,
        model: CleanupLlmModel,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
    ): List<TranscriptSegment> {
        if (segments.isEmpty()) return segments
        if (model !in deviceCapabilities.allowedCleanupModels) return segments

        val modelFile = ModelConfig.cleanupModelFile(appContext, model)
        if (!modelFile.isFile || modelFile.length() != model.fileSpec.expectedBytes) {
            return segments
        }

        return withContext(SpeechInferenceDispatcher.dispatcher) {
            mutex.withLock {
                val availBefore = DeviceTierDetector.currentAvailableMemBytes(appContext)
                if (shouldUnloadAsrBeforeCleanup(deviceCapabilities, availBefore)) {
                    // Release Whisper weights first so ASR + LLM never overlap on tight RAM.
                    whisperEngine?.releaseLocked()
                }

                val availAfter = DeviceTierDetector.currentAvailableMemBytes(appContext)
                if (!canRunCleanupOnDevice(deviceCapabilities, model, availAfter)) {
                    Log.w(
                        TAG,
                        "Skipping Stage 2 cleanup for ${model.shortLabel}: " +
                            "available RAM ${availAfter / 1_000_000L} MB is below safe headroom",
                    )
                    return@withLock segments
                }

                val llamaModel = try {
                    ensureModelLoadedLocked(model, modelFile.absolutePath)
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to load cleanup LLM ${model.displayName}", t)
                    releaseLocked()
                    return@withLock segments
                }

                val cleanedSegments = ArrayList<TranscriptSegment>(segments.size)
                try {
                    segments.forEachIndexed { index, segment ->
                        currentCoroutineContext().ensureActive()
                        onProgress(index, segments.size)

                        val originalText = segment.text
                        if (originalText.isBlank()) {
                            cleanedSegments += segment
                            return@forEachIndexed
                        }

                        val cleanedText = try {
                            val pieces = splitForContextWindow(originalText, MAX_INPUT_CHARS_PER_CALL)
                            val cleanedPieces = pieces.map { piece ->
                                currentCoroutineContext().ensureActive()
                                val userPrompt = if (model.isQwen3ThinkingModel) {
                                    "$piece\n/no_think"
                                } else {
                                    piece
                                }
                                val maxTokens = ((piece.length / 2) + 96).coerceIn(MIN_MAX_TOKENS, MAX_GEN_TOKENS)
                                val result = Llama.complete(
                                    model = llamaModel,
                                    prompt = userPrompt,
                                    systemPrompt = CLEANUP_SYSTEM_PROMPT,
                                    maxTokens = maxTokens,
                                )
                                sanitizeOutput(rawInput = piece, rawModelOutput = result.text)
                            }
                            cleanedPieces.joinToString(separator = " ").trim().ifBlank { originalText }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            Log.w(TAG, "Cleanup inference failed on segment $index; keeping raw text", t)
                            originalText
                        }

                        cleanedSegments += segment.copy(text = cleanedText)
                    }
                    onProgress(segments.size, segments.size)
                    cleanedSegments
                } finally {
                    val remainingMem = DeviceTierDetector.currentAvailableMemBytes(appContext)
                    if (
                        deviceCapabilities.tier != DeviceTier.ULTRA_FLAGSHIP ||
                        remainingMem < DeviceTierDetector.UNLOAD_ASR_THRESHOLD_AVAIL_MEM_BYTES
                    ) {
                        releaseLocked()
                    }
                }
            }
        }
    }

    suspend fun release() = withContext(SpeechInferenceDispatcher.dispatcher) {
        mutex.withLock {
            releaseLocked()
        }
    }

    private suspend fun ensureModelLoadedLocked(
        model: CleanupLlmModel,
        absolutePath: String,
    ): LlamaModel {
        val existing = loadedModel
        if (existing != null && loadedModelSpec == model && existing.isLoaded) {
            return existing
        }
        if (existing != null) {
            releaseLocked()
        }
        val threads = N_THREADS.coerceAtMost(deviceCapabilities.cpuCoreCount).coerceAtLeast(2)
        val created = Llama.loadModel(
            modelPath = absolutePath,
            config = LlamaConfig(
                contextSize = N_CTX,
                threads = threads,
                gpuLayers = 0,
                temperature = TEMPERATURE,
            ),
        )
        loadedModel = created
        loadedModelSpec = model
        return created
    }

    private fun releaseLocked() {
        val model = loadedModel
        loadedModel = null
        loadedModelSpec = null
        if (model != null) {
            runCatching { Llama.releaseModel(model) }
        }
    }

    companion object {
        const val N_CTX = 1024
        const val N_THREADS = 4
        const val TEMPERATURE = 0.1f
        const val MAX_INPUT_CHARS_PER_CALL = 1_100
        const val MIN_CRITICAL_AVAIL_MEM_BYTES: Long = 1_500_000_000L

        private const val MIN_MAX_TOKENS = 128
        private const val MAX_GEN_TOKENS = 448
        private const val TAG = "TranscriptCleanerEngine"

        const val CLEANUP_SYSTEM_PROMPT: String =
            "You are a speech-to-text transcript cleaner. Clean up the user's raw dictated transcript while preserving their exact meaning, tone, and language mix (including Tagalog, English, and Taglish code-switching).\n" +
                "Rules:\n" +
                "- Fix punctuation, capitalization, and sentence boundaries.\n" +
                "- Remove speech disfluencies and filler words (e.g., \"um\", \"uh\", \"er\", \"ano\", \"parang\", \"kuwan\") unless they carry grammatical meaning.\n" +
                "- Apply self-corrections (if the speaker corrects themselves mid-sentence, keep only the final intended phrase).\n" +
                "- NEVER translate Tagalog to English or English to Tagalog. Keep Taglish natural.\n" +
                "- Output ONLY the cleaned transcript with no preamble, quotes, or commentary."

        private val THINK_BLOCK_REGEX = Regex("""<think>.*?</think>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        private val UNCLOSED_THINK_REGEX = Regex("""<think>.*$""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        private val SENTENCE_BOUNDARY_REGEX = Regex("""(?<=[.!?])\s+""")

        internal fun shouldUnloadAsrBeforeCleanup(
            capabilities: DeviceCapabilities,
            availMemBytes: Long,
        ): Boolean =
            capabilities.tier == DeviceTier.MID_RANGE ||
                availMemBytes < DeviceTierDetector.UNLOAD_ASR_THRESHOLD_AVAIL_MEM_BYTES

        internal fun canRunCleanupOnDevice(
            capabilities: DeviceCapabilities,
            model: CleanupLlmModel,
            availMemBytes: Long,
        ): Boolean {
            if (model !in capabilities.allowedCleanupModels) return false
            return when (capabilities.tier) {
                DeviceTier.ENTRY_LOW_RAM -> false
                DeviceTier.MID_RANGE -> availMemBytes > DeviceTierDetector.TIER2_CLEANUP_MIN_AVAIL_MEM_BYTES
                DeviceTier.ULTRA_FLAGSHIP -> availMemBytes >= MIN_CRITICAL_AVAIL_MEM_BYTES
            }
        }

        internal fun splitForContextWindow(
            text: String,
            maxChars: Int = MAX_INPUT_CHARS_PER_CALL,
        ): List<String> {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return emptyList()
            if (trimmed.length <= maxChars || maxChars <= 0) return listOf(trimmed)

            val result = mutableListOf<String>()
            val sentences = trimmed.split(SENTENCE_BOUNDARY_REGEX)
            var current = StringBuilder()

            fun flushCurrent() {
                if (current.isNotEmpty()) {
                    result += current.toString().trim()
                    current = StringBuilder()
                }
            }

            fun appendLongToken(chunk: String) {
                val words = chunk.split(Regex("""\s+"""))
                words.forEach { word ->
                    if (word.isEmpty()) return@forEach
                    if (word.length > maxChars) {
                        flushCurrent()
                        var start = 0
                        while (start < word.length) {
                            val end = (start + maxChars).coerceAtMost(word.length)
                            result += word.substring(start, end)
                            start = end
                        }
                    } else if (current.isEmpty()) {
                        current.append(word)
                    } else if (current.length + 1 + word.length <= maxChars) {
                        current.append(' ').append(word)
                    } else {
                        flushCurrent()
                        current.append(word)
                    }
                }
            }

            sentences.forEach { sentence ->
                val cleanSentence = sentence.trim()
                if (cleanSentence.isEmpty()) return@forEach
                if (cleanSentence.length > maxChars) {
                    appendLongToken(cleanSentence)
                } else if (current.isEmpty()) {
                    current.append(cleanSentence)
                } else if (current.length + 1 + cleanSentence.length <= maxChars) {
                    current.append(' ').append(cleanSentence)
                } else {
                    flushCurrent()
                    current.append(cleanSentence)
                }
            }
            flushCurrent()
            return result
        }

        internal fun sanitizeOutput(
            rawInput: String,
            rawModelOutput: String,
        ): String {
            var cleaned = THINK_BLOCK_REGEX.replace(rawModelOutput, "")
            cleaned = UNCLOSED_THINK_REGEX.replace(cleaned, "")
            cleaned = cleaned.trim()
            if (cleaned.length >= 2 && cleaned.first() == '"' && cleaned.last() == '"') {
                cleaned = cleaned.substring(1, cleaned.length - 1).trim()
            }
            if (cleaned.isEmpty()) return rawInput
            val maxAllowedLength = maxOf(rawInput.length * 3, rawInput.length + 200)
            if (cleaned.length > maxAllowedLength) return rawInput
            return cleaned
        }
    }
}
