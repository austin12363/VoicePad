package com.voicepad.app.speech

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.DeviceTier
import com.voicepad.app.model.DeviceTierDetector
import dev.ffmpegkit.llama.Llama
import dev.ffmpegkit.llama.LlamaConfig
import dev.ffmpegkit.llama.LlamaModel
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface AiTitleModelState {
    data object NotDownloaded : AiTitleModelState
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : AiTitleModelState
    data object Verifying : AiTitleModelState
    data object Ready : AiTitleModelState
    data class Error(val message: String) : AiTitleModelState
}

/**
 * Optional on-device AI title generator powered by Gemma 3 270M Instruct (`Q4_K_M`, 253 MB)
 * via `llama-android` (`llama.cpp`). Used solely to turn finished transcripts (English,
 * Tagalog, or Taglish) into concise 3–6 word titles, with instant unloading afterward.
 */
class AiTitleEngine(
    context: Context,
    private val deviceCapabilities: DeviceCapabilities = DeviceTierDetector.detect(context),
) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile
    private var activeCall: Call? = null

    @Volatile
    private var cancelRequested = false

    @Volatile
    private var activeModel: LlamaModel? = null

    private val _modelState = MutableStateFlow(
        if (isModelPresent()) AiTitleModelState.Ready else AiTitleModelState.NotDownloaded,
    )
    val modelState: StateFlow<AiTitleModelState> = _modelState.asStateFlow()

    val modelFile: File
        get() = File(File(appContext.filesDir, MODEL_DIR_NAME), MODEL_FILE_NAME)

    fun isModelPresent(): Boolean {
        val file = modelFile
        return file.isFile && file.length() == EXPECTED_BYTES
    }

    suspend fun downloadModel(): Result<Unit> = withContext(Dispatchers.IO) {
        val currentState = _modelState.value
        if (currentState is AiTitleModelState.Downloading || currentState is AiTitleModelState.Verifying) {
            return@withContext Result.success(Unit)
        }
        cancelRequested = false
        var localCall: Call? = null
        try {
            val target = modelFile
            target.parentFile?.mkdirs()
            val partFile = File(target.parentFile, "$MODEL_FILE_NAME.part")
            val existingBytes = if (partFile.isFile) partFile.length() else 0L
            val canResume = existingBytes in 1L until EXPECTED_BYTES
            if (!canResume && partFile.exists()) {
                partFile.delete()
            }

            val startBytes = if (canResume) existingBytes else 0L
            _modelState.value = AiTitleModelState.Downloading(startBytes, EXPECTED_BYTES)

            val requestBuilder = Request.Builder()
                .url(MODEL_URL)
                .header("User-Agent", "VoicePad")
            if (canResume) {
                requestBuilder.header("Range", "bytes=$startBytes-")
            }

            val call = httpClient.newCall(requestBuilder.build())
            localCall = call
            activeCall = call

            call.execute().use { response ->
                if (!response.isSuccessful && response.code != 416) {
                    throw IOException("Download failed (HTTP ${response.code})")
                }
                if (response.code == 416 && partFile.length() == EXPECTED_BYTES) {
                    // Already completely downloaded in .part; jump straight to verification.
                } else {
                    val isPartial = response.code == 206 && canResume
                    if (!isPartial && canResume && partFile.exists()) {
                        partFile.delete()
                    }
                    val body = response.body
                    var downloaded = if (isPartial) startBytes else 0L
                    _modelState.value = AiTitleModelState.Downloading(downloaded, EXPECTED_BYTES)

                    body.byteStream().use { input ->
                        FileOutputStream(partFile, isPartial).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var lastEmitMs = 0L
                            while (true) {
                                if (cancelRequested) {
                                    throw CancellationException("Download canceled by user")
                                }
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= 100L || downloaded >= EXPECTED_BYTES) {
                                    lastEmitMs = now
                                    _modelState.value = AiTitleModelState.Downloading(
                                        downloadedBytes = downloaded.coerceAtMost(EXPECTED_BYTES),
                                        totalBytes = EXPECTED_BYTES,
                                    )
                                }
                            }
                            output.flush()
                        }
                    }
                }
            }

            if (cancelRequested) {
                _modelState.value = if (isModelPresent()) {
                    AiTitleModelState.Ready
                } else {
                    AiTitleModelState.NotDownloaded
                }
                return@withContext Result.success(Unit)
            }

            _modelState.value = AiTitleModelState.Verifying
            if (partFile.length() != EXPECTED_BYTES) {
                partFile.delete()
                throw IOException("AI title model size mismatch")
            }
            val sha = computeSha256(partFile)
            if (!sha.equals(EXPECTED_SHA256, ignoreCase = true)) {
                partFile.delete()
                throw IOException("AI title model SHA-256 verification failed")
            }

            if (target.exists()) target.delete()
            if (!partFile.renameTo(target)) {
                partFile.copyTo(target, overwrite = true)
                partFile.delete()
            }
            _modelState.value = AiTitleModelState.Ready
            Result.success(Unit)
        } catch (_: CancellationException) {
            _modelState.value = if (isModelPresent()) {
                AiTitleModelState.Ready
            } else {
                AiTitleModelState.NotDownloaded
            }
            Result.success(Unit)
        } catch (err: Throwable) {
            if (cancelRequested) {
                _modelState.value = if (isModelPresent()) {
                    AiTitleModelState.Ready
                } else {
                    AiTitleModelState.NotDownloaded
                }
                Result.success(Unit)
            } else {
                _modelState.value = AiTitleModelState.Error(
                    err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Failed to download Gemma 3 270M title model",
                )
                Result.failure(err)
            }
        } finally {
            if (activeCall === localCall) {
                activeCall = null
            }
        }
    }

    fun cancelDownload() {
        cancelRequested = true
        activeCall?.cancel()
        activeCall = null
        if (_modelState.value is AiTitleModelState.Downloading) {
            _modelState.value = if (isModelPresent()) {
                AiTitleModelState.Ready
            } else {
                AiTitleModelState.NotDownloaded
            }
        }
    }

    suspend fun deleteModel() {
        cancelDownload()
        release()
        withContext(Dispatchers.IO) {
            runCatching { modelFile.delete() }
            runCatching { File(modelFile.parentFile, "$MODEL_FILE_NAME.part").delete() }
        }
        _modelState.value = AiTitleModelState.NotDownloaded
    }

    suspend fun generateTitle(
        transcript: String,
        whisperEngine: WhisperEngine? = null,
    ): String? {
        if (transcript.isBlank() || !isModelPresent()) return null
        return withContext(SpeechInferenceDispatcher.dispatcher) {
            mutex.withLock {
                val availBefore = currentAvailableMemBytes()
                if (
                    deviceCapabilities.tier != DeviceTier.ULTRA_FLAGSHIP ||
                    availBefore < UNLOAD_ASR_THRESHOLD_AVAIL_MEM_BYTES
                ) {
                    // Release Whisper weights first so ASR + Gemma 3 never overlap on tight RAM.
                    whisperEngine?.releaseLocked()
                }

                val availAfter = currentAvailableMemBytes()
                if (availAfter < MIN_AVAIL_MEM_BYTES) {
                    Log.w(
                        TAG,
                        "Skipping AI title generation: available RAM ${availAfter / 1_000_000L} MB is below floor",
                    )
                    return@withLock null
                }

                var model: LlamaModel? = null
                try {
                    val threads = deviceCapabilities.recommendedThreads.coerceIn(2, 4)
                    model = Llama.loadModel(
                        modelPath = modelFile.absolutePath,
                        config = LlamaConfig(
                            contextSize = N_CTX,
                            threads = threads,
                            gpuLayers = 0,
                            temperature = TEMPERATURE,
                        ),
                    )
                    activeModel = model
                    // Pass a single user turn with systemPrompt="" for Gemma 3 chat template compatibility.
                    val result = Llama.complete(
                        model = model,
                        prompt = buildTitlePrompt(transcript),
                        systemPrompt = "",
                        maxTokens = MAX_TITLE_TOKENS,
                    )
                    sanitizeAiTitle(result.text)
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.w(TAG, "AI title generation failed; keeping fallback title", t)
                    null
                } finally {
                    val toRelease = model ?: activeModel
                    activeModel = null
                    if (toRelease != null) {
                        runCatching { Llama.releaseModel(toRelease) }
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

    private fun releaseLocked() {
        val model = activeModel
        activeModel = null
        if (model != null) {
            runCatching { Llama.releaseModel(model) }
        }
    }

    private fun currentAvailableMemBytes(): Long {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
        val memInfo = ActivityManager.MemoryInfo()
        return runCatching {
            am.getMemoryInfo(memInfo)
            memInfo.availMem.coerceAtLeast(0L)
        }.getOrDefault(0L)
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(64 * 1024).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val MODEL_DIR_NAME = "title-llm"
        const val MODEL_FILE_NAME = "gemma-3-270M-it-Q4_K_M.gguf"
        const val MODEL_URL =
            "https://huggingface.co/lm-kit/gemma-3-270m-instruct-gguf/resolve/main/$MODEL_FILE_NAME"
        const val EXPECTED_BYTES = 253_114_976L
        const val EXPECTED_SHA256 =
            "e28b323bc75925d6edc8d3f030268830bf53c59c296d77278ac24653403d9d47"
        const val ESTIMATED_RAM_BYTES = 450_000_000L
        const val MIN_AVAIL_MEM_BYTES = 700_000_000L
        const val UNLOAD_ASR_THRESHOLD_AVAIL_MEM_BYTES = 1_800_000_000L

        const val N_CTX = 768
        const val MAX_TRANSCRIPT_EXCERPT_CHARS = 850
        const val MAX_TITLE_TOKENS = 24
        const val TEMPERATURE = 0.2f

        private const val TAG = "AiTitleEngine"

        private val WHITESPACE_REGEX = Regex("\\s+")
        private val THINK_BLOCK_REGEX = Regex("<think>.*?</think>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        private val UNCLOSED_THINK_REGEX = Regex("<think>.*$", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        private val LEADING_PREFIX_REGEX = Regex(
            "^(?:here\\s+(?:is|'s)\\s+(?:a\\s+|the\\s+)?(?:short\\s+)?title\\s*:?\\s*|sure[,!:.\\s]*|suggested\\s+title\\s*:?\\s*|title\\s*:\\s*|topic\\s*:\\s*|recording\\s*:\\s*|note\\s*:\\s*)",
            RegexOption.IGNORE_CASE,
        )
        private val MARKDOWN_CHARS_REGEX = Regex("[#*_`]+")
        private val REFUSAL_REGEX = Regex(
            "^(?:i\\s+(?:can't|cannot|am\\s+unable|don't\\s+have)|sorry[,!\\s]|as\\s+an\\s+ai\\b)",
            RegexOption.IGNORE_CASE,
        )

        internal fun buildTitlePrompt(transcript: String): String {
            val collapsed = transcript
                .replace(WHITESPACE_REGEX, " ")
                .trim()
            val excerpt = if (collapsed.length <= MAX_TRANSCRIPT_EXCERPT_CHARS) {
                collapsed
            } else {
                val slice = collapsed.take(MAX_TRANSCRIPT_EXCERPT_CHARS)
                val lastSpace = slice.lastIndexOf(' ')
                if (lastSpace >= MAX_TRANSCRIPT_EXCERPT_CHARS / 2) {
                    slice.substring(0, lastSpace).trimEnd()
                } else {
                    slice.trimEnd()
                }
            }
            return "Write a short, descriptive 3 to 6 word title for this voice note transcript. " +
                "Keep the original language or Taglish naturally without translating. " +
                "Output ONLY the title with no quotes, labels, or punctuation.\n\n" +
                "Transcript:\n$excerpt"
        }

        internal fun sanitizeAiTitle(
            rawOutput: String,
            maxChars: Int = 46,
        ): String? {
            if (rawOutput.isBlank()) return null
            var cleaned = THINK_BLOCK_REGEX.replace(rawOutput, "")
            cleaned = UNCLOSED_THINK_REGEX.replace(cleaned, "")
            cleaned = cleaned.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotEmpty() }
                ?: return null

            cleaned = MARKDOWN_CHARS_REGEX.replace(cleaned, "").trim()
            var strippedPrefix = true
            while (strippedPrefix) {
                val next = LEADING_PREFIX_REGEX.replace(cleaned, "").trim()
                strippedPrefix = next != cleaned
                cleaned = next
            }

            cleaned = cleaned
                .trim('"', '\'', '“', '”', '‘', '’')
                .trimEnd('.', ':', ';', ',', '!', '?')
                .trim('"', '\'', '“', '”', '‘', '’')
                .replace(WHITESPACE_REGEX, " ")
                .trim()

            if (cleaned.count(Char::isLetterOrDigit) < 2) return null
            if (REFUSAL_REGEX.containsMatchIn(cleaned)) return null

            val capped = if (cleaned.length <= maxChars) {
                cleaned
            } else {
                val budget = (maxChars - 1).coerceAtLeast(8)
                val cut = cleaned.take(budget)
                val lastSpace = cut.lastIndexOf(' ')
                val boundary = if (lastSpace >= budget / 2) cut.substring(0, lastSpace) else cut
                "${boundary.trimEnd(' ', ',', ';', ':', '-', '.')}…"
            }

            if (capped.count(Char::isLetterOrDigit) < 2) return null
            return capped.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
            }
        }
    }
}
