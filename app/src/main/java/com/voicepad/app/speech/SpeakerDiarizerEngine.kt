package com.voicepad.app.speech

import android.content.Context
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.DeviceTierDetector
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface SpeakerModelState {
    data object NotDownloaded : SpeakerModelState
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : SpeakerModelState
    data object Verifying : SpeakerModelState
    data object Ready : SpeakerModelState
    data class Error(val message: String) : SpeakerModelState
}

/**
 * On-device multi-voice speaker embedding extractor powered by sherpa-onnx's
 * official verified `3dspeaker_speech_eres2net_sv_en_voxceleb_16k.onnx` model.
 */
class SpeakerDiarizerEngine(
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
    private var extractor: SpeakerEmbeddingExtractor? = null

    private val _modelState = MutableStateFlow(
        if (isModelPresent()) SpeakerModelState.Ready else SpeakerModelState.NotDownloaded,
    )
    val modelState: StateFlow<SpeakerModelState> = _modelState.asStateFlow()

    val modelFile: File
        get() = File(File(appContext.filesDir, MODEL_DIR_NAME), MODEL_FILE_NAME)

    fun isModelPresent(): Boolean {
        val file = modelFile
        return file.isFile && file.length() == EXPECTED_BYTES
    }

    suspend fun downloadModel(): Result<Unit> = withContext(Dispatchers.IO) {
        val currentState = _modelState.value
        if (currentState is SpeakerModelState.Downloading || currentState is SpeakerModelState.Verifying) {
            return@withContext Result.success(Unit)
        }
        runCatching {
            val target = modelFile
            target.parentFile?.mkdirs()
            val partFile = File(target.parentFile, "$MODEL_FILE_NAME.part")
            if (partFile.exists()) partFile.delete()

            _modelState.value = SpeakerModelState.Downloading(0L, EXPECTED_BYTES)
            val request = Request.Builder()
                .url(MODEL_URL)
                .header("User-Agent", "VoicePad")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Download failed (HTTP ${response.code})")
                }
                val body = response.body
                var downloaded = 0L
                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var lastEmitMs = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 100L || downloaded >= EXPECTED_BYTES) {
                                lastEmitMs = now
                                _modelState.value = SpeakerModelState.Downloading(downloaded, EXPECTED_BYTES)
                            }
                        }
                        output.flush()
                    }
                }
            }

            _modelState.value = SpeakerModelState.Verifying
            if (partFile.length() != EXPECTED_BYTES) {
                partFile.delete()
                throw IOException("Speaker model size mismatch")
            }
            val sha = computeSha256(partFile)
            if (!sha.equals(EXPECTED_SHA256, ignoreCase = true)) {
                partFile.delete()
                throw IOException("Speaker model SHA-256 verification failed")
            }

            if (target.exists()) target.delete()
            if (!partFile.renameTo(target)) {
                partFile.copyTo(target, overwrite = true)
                partFile.delete()
            }
            _modelState.value = SpeakerModelState.Ready
        }.onFailure { err ->
            _modelState.value = SpeakerModelState.Error(
                err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Failed to download voiceprint model",
            )
        }
    }

    suspend fun deleteModel() {
        release()
        withContext(Dispatchers.IO) {
            runCatching { modelFile.delete() }
            runCatching { File(modelFile.parentFile, "$MODEL_FILE_NAME.part").delete() }
        }
        _modelState.value = SpeakerModelState.NotDownloaded
    }

    suspend fun extractEmbedding(samples16k: FloatArray): FloatArray? {
        if (samples16k.size < MIN_SAMPLES_FOR_EMBEDDING || !isModelPresent()) return null
        return withContext(SpeechInferenceDispatcher.dispatcher) {
            mutex.withLock {
                val activeExtractor = ensureExtractorLocked() ?: return@withLock null
                val stream = activeExtractor.createStream()
                try {
                    stream.acceptWaveform(samples16k, WhisperEngine.SAMPLE_RATE_HZ)
                    stream.inputFinished()
                    if (!activeExtractor.isReady(stream)) return@withLock null
                    activeExtractor.compute(stream)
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
        runCatching { extractor?.release() }
        extractor = null
    }

    private fun ensureExtractorLocked(): SpeakerEmbeddingExtractor? {
        extractor?.let { return it }
        if (!isModelPresent()) return null
        return runCatching {
            SpeakerEmbeddingExtractor(
                assetManager = null,
                config = SpeakerEmbeddingExtractorConfig(
                    model = modelFile.absolutePath,
                    numThreads = deviceCapabilities.recommendedThreads.coerceIn(1, 4),
                    debug = false,
                    provider = "cpu",
                ),
            ).also { extractor = it }
        }.getOrNull()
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
        const val MODEL_DIR_NAME = "speaker-id"
        const val MODEL_FILE_NAME = "3dspeaker_speech_eres2net_sv_en_voxceleb_16k.onnx"
        const val MODEL_URL =
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/speaker-recongition-models/$MODEL_FILE_NAME"
        const val EXPECTED_BYTES = 26_485_264L
        const val EXPECTED_SHA256 =
            "c4947caf150b8502fdd75bbe4089b971ab1ec42e90ee3ba547faca2cde44d9ee"

        private const val MIN_SAMPLES_FOR_EMBEDDING = 9_600 // 0.6s at 16 kHz
    }
}
