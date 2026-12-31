package com.voicepad.app.audio

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.voicepad.app.R
import com.voicepad.app.data.db.TranscriptSegment
import com.voicepad.app.speech.LiveSpeechSegmenter
import com.voicepad.app.speech.SpeechRuntimeDependencies
import com.voicepad.app.speech.WhisperEngine
import com.voicepad.app.util.formatDuration
import com.voicepad.app.util.formatFileSize
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Foreground microphone recording service powered by a single [AudioRecord]
 * PCM capture stream that fans out simultaneously to:
 * 1. The selected [AudioFileWriter] (Opus `.ogg`, AAC `.m4a`, or MP3 `.mp3`),
 * 2. Smooth 20 Hz waveform sampling + peak history for saved previews,
 * 3. Optional real-time on-device Whisper transcription with per-utterance
 *    language switching (e.g. Taglish `tl,en`).
 */
class AudioRecorderService : LifecycleService() {

    private val controller: RecorderController by lazy { RecorderController.getInstance(applicationContext) }
    private val audioManager: AudioManager by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val notificationManager: NotificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioRecordLock = Any()

    private var audioRecord: AudioRecord? = null
    private var audioFileWriter: AudioFileWriter? = null
    private var outputFile: File? = null
    @Volatile
    private var phase: RecorderPhase = RecorderPhase.IDLE
    private var audioFocusRequest: AudioFocusRequest? = null

    private var activeCodec: AudioCodec = AudioCodec.OPUS
    private var activeBitrateKbps: Int = AudioCodec.OPUS.defaultBitrateKbps
    private var activeSampleRateHz: Int = 16_000

    private var tickerJob: Job? = null
    private var captureJob: Job? = null
    private var liveTranscriberJob: Job? = null
    private var liveSettingsObserverJob: Job? = null
    private var stopJob: Job? = null

    private var livePcmChannel: Channel<LivePcmMessage>? = null
    private val isCapturing = AtomicBoolean(false)
    private val isStopping = AtomicBoolean(false)
    private val isWhisperBusy = AtomicBoolean(false)

    @Volatile
    private var latestMaxAmplitude: Int = 0
    @Volatile
    private var liveWasEnabledForWholeSession: Boolean = false
    @Volatile
    private var liveModelsAvailable: Boolean = false
    @Volatile
    private var hadLiveError: Boolean = false

    private var accumulatedElapsedMs: Long = 0L
    private var segmentStartRealtimeMs: Long = 0L
    private var lastNotifiedSecond: Long = -1L

    private val liveBars = ArrayDeque<Float>(MAX_LIVE_BARS)
    private val peakHistory = mutableListOf<Float>()
    private val liveSegments = mutableListOf<TranscriptSegment>()
    private val liveSegmentsLock = Any()

    // Carryover buffer for exact 3:1 downsampling when capturing at 48 kHz.
    private var downsampleCarry = FloatArray(0)

    private sealed interface LivePcmMessage {
        class Samples(val data16k: FloatArray) : LivePcmMessage
        data object Flush : LivePcmMessage
    }

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
            -> {
                if (phase == RecorderPhase.RECORDING) {
                    pauseRecording()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> startRecording(intent)
            ACTION_PAUSE -> pauseRecording()
            ACTION_RESUME -> resumeRecording()
            ACTION_STOP_AND_SAVE -> stopAndSave()
            ACTION_DISCARD -> discardRecording()
        }
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startRecording(intent: Intent) {
        if (phase != RecorderPhase.IDLE || isStopping.get()) return

        if (
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            failAndStop("Microphone permission is required to record")
            return
        }

        val codec = AudioCodec.fromName(intent.getStringExtra(EXTRA_CODEC))
        val bitrateKbps = codec.clampBitrateKbps(
            intent.getIntExtra(EXTRA_BITRATE_KBPS, codec.defaultBitrateKbps),
        )
        val liveEnabled = intent.getBooleanExtra(EXTRA_LIVE_TRANSCRIPTION, true)
        val languageCode = intent.getStringExtra(EXTRA_LANGUAGE_CODE).orEmpty().trim()
        val task = intent.getStringExtra(EXTRA_TASK).orEmpty().ifBlank { "transcribe" }
        val sampleRateHz = codec.captureSampleRateHz(bitrateKbps)

        activeCodec = codec
        activeBitrateKbps = bitrateKbps
        activeSampleRateHz = sampleRateHz
        downsampleCarry = FloatArray(0)

        controller.setLiveLanguageAndTask(languageCode, task)
        controller.setLiveTranscriptionEnabled(liveEnabled)

        val file = try {
            createOutputFile(codec)
        } catch (t: Throwable) {
            failAndStop(t.localizedMessage ?: "Unable to create recording file")
            return
        }
        outputFile = file

        // Promote to foreground immediately before activating the microphone.
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(elapsedMs = 0L, estimatedBytes = 0L, isPaused = false),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } catch (t: Throwable) {
            outputFile?.delete()
            outputFile = null
            failAndStop(t.localizedMessage ?: "Microphone permission is required to record")
            return
        }

        requestAudioFocus()

        val writer: AudioFileWriter
        val record: AudioRecord
        try {
            writer = AudioFileWriterFactory.create(
                codec = codec,
                outputFile = file,
                sampleRateHz = sampleRateHz,
                bitrateKbps = bitrateKbps,
            )
            val minBufferBytes = AudioRecord.getMinBufferSize(
                sampleRateHz,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBufferBytes <= 0) {
                writer.abort()
                error("Microphone does not support ${sampleRateHz / 1000} kHz mono capture")
            }
            val frameBytes = ((sampleRateHz * CAPTURE_FRAME_MS) / 1_000) * 2
            val bufferBytes = maxOf(minBufferBytes * 2, frameBytes * 4)
            record = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRateHz,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes,
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                writer.abort()
                error("Could not initialize microphone recorder")
            }
            record.startRecording()
        } catch (t: Throwable) {
            abandonAudioFocus()
            file.delete()
            outputFile = null
            failAndStop(t.localizedMessage ?: "Could not start audio recorder")
            return
        }

        SpeechRuntimeDependencies.ensureInitialized(applicationContext)
        liveModelsAvailable = SpeechRuntimeDependencies.modelManager?.areModelsPresent() == true
        liveWasEnabledForWholeSession = liveEnabled && liveModelsAvailable
        hadLiveError = false
        synchronized(liveSegmentsLock) { liveSegments.clear() }

        audioFileWriter = writer
        audioRecord = record
        phase = RecorderPhase.RECORDING
        isCapturing.set(true)
        isStopping.set(false)
        latestMaxAmplitude = 0
        accumulatedElapsedMs = 0L
        segmentStartRealtimeMs = SystemClock.elapsedRealtime()
        lastNotifiedSecond = 0L
        liveBars.clear()
        peakHistory.clear()

        controller.updateState {
            RecordingSessionState(
                phase = RecorderPhase.RECORDING,
                elapsedMs = 0L,
                estimatedFileSizeBytes = 0L,
                currentAmplitude = WaveformNormalizer.MIN_BAR_HEIGHT,
                liveWaveformBars = emptyList(),
                activeFilePath = file.absolutePath,
                errorMessage = null,
                audioCodec = codec,
                bitrateKbps = bitrateKbps,
                liveTranscriptionEnabled = liveEnabled,
                liveSegments = emptyList(),
                liveDraftText = "",
                liveDraftLanguage = "",
                isLiveProcessing = false,
                activeLanguageCode = languageCode,
                activeTask = task,
                lastDetectedLanguage = "",
            )
        }

        startLiveSettingsObserver()
        startLiveTranscriber()
        startCaptureLoop(record, writer, sampleRateHz)
        startTicker()
    }

    private fun startLiveSettingsObserver() {
        liveSettingsObserverJob?.cancel()
        liveSettingsObserverJob = lifecycleScope.launch {
            controller.liveTranscriptionEnabled.collect { enabled ->
                if (!enabled && phase != RecorderPhase.IDLE) {
                    liveWasEnabledForWholeSession = false
                }
            }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun startLiveTranscriber() {
        liveTranscriberJob?.cancel()
        val channel = Channel<LivePcmMessage>(
            capacity = LIVE_CHANNEL_CAPACITY,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
        livePcmChannel = channel
        val segmenter = LiveSpeechSegmenter(sampleRateHz = WhisperEngine.SAMPLE_RATE_HZ)

        liveTranscriberJob = lifecycleScope.launch(Dispatchers.Default) {
            val whisperEngine = SpeechRuntimeDependencies.whisperEngine
            val modelManager = SpeechRuntimeDependencies.modelManager

            suspend fun handleCommitted(utterance: LiveSpeechSegmenter.SegmenterEvent.CommittedUtterance) {
                if (!controller.liveTranscriptionEnabled.value) return
                if (whisperEngine == null || modelManager == null || !modelManager.areModelsPresent()) {
                    liveModelsAvailable = false
                    return
                }
                isWhisperBusy.set(true)
                controller.updateState { it.copy(isLiveProcessing = true) }
                try {
                    val result = whisperEngine.transcribeChunk(
                        samples16k = utterance.samples,
                        language = controller.liveLanguageCode.value,
                        task = controller.liveTask.value,
                    )
                    if (result.text.isNotBlank() && !WhisperEngine.isLikelyHallucination(result.text)) {
                        val segment = TranscriptSegment(
                            startMs = utterance.startMs,
                            endMs = utterance.endMs,
                            text = result.text,
                            languageCode = result.detectedLanguage,
                        )
                        val snapshot = synchronized(liveSegmentsLock) {
                            liveSegments.add(segment)
                            liveSegments.toList()
                        }
                        controller.updateState {
                            it.copy(
                                liveSegments = snapshot,
                                liveDraftText = "",
                                liveDraftLanguage = "",
                                lastDetectedLanguage = result.detectedLanguage.ifBlank { it.lastDetectedLanguage },
                            )
                        }
                    } else {
                        controller.updateState {
                            it.copy(liveDraftText = "", liveDraftLanguage = "")
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    hadLiveError = true
                    Log.w(TAG, "Live utterance transcription failed", t)
                } finally {
                    isWhisperBusy.set(false)
                    controller.updateState { it.copy(isLiveProcessing = false) }
                }
            }

            suspend fun handleDraft(snapshot: LiveSpeechSegmenter.SegmenterEvent.DraftSnapshot) {
                if (!controller.liveTranscriptionEnabled.value) return
                if (whisperEngine == null || modelManager == null || !modelManager.areModelsPresent()) return
                if (!isWhisperBusy.compareAndSet(false, true)) return
                controller.updateState { it.copy(isLiveProcessing = true) }
                try {
                    val result = whisperEngine.transcribeChunk(
                        samples16k = snapshot.samples,
                        language = controller.liveLanguageCode.value,
                        task = controller.liveTask.value,
                    )
                    if (result.text.isNotBlank() && !WhisperEngine.isLikelyHallucination(result.text)) {
                        controller.updateState {
                            it.copy(
                                liveDraftText = result.text,
                                liveDraftLanguage = result.detectedLanguage,
                                lastDetectedLanguage = result.detectedLanguage.ifBlank { it.lastDetectedLanguage },
                            )
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.w(TAG, "Live draft transcription skipped", t)
                } finally {
                    isWhisperBusy.set(false)
                    controller.updateState { it.copy(isLiveProcessing = false) }
                }
            }

            try {
                for (msg in channel) {
                    when (msg) {
                        is LivePcmMessage.Samples -> {
                            val events = segmenter.feed(msg.data16k)
                            // Process committed utterances first so draft previews never delay them.
                            var latestDraft: LiveSpeechSegmenter.SegmenterEvent.DraftSnapshot? = null
                            events.forEach { event ->
                                when (event) {
                                    is LiveSpeechSegmenter.SegmenterEvent.CommittedUtterance -> {
                                        latestDraft = null
                                        handleCommitted(event)
                                    }
                                    is LiveSpeechSegmenter.SegmenterEvent.DraftSnapshot -> {
                                        latestDraft = event
                                    }
                                }
                            }
                            val draft = latestDraft
                            if (draft != null && channel.isEmpty) {
                                handleDraft(draft)
                            }
                        }
                        LivePcmMessage.Flush -> {
                            segmenter.flush()?.let { handleCommitted(it) }
                        }
                    }
                }
                segmenter.flush()?.let { handleCommitted(it) }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    private fun startCaptureLoop(
        record: AudioRecord,
        writer: AudioFileWriter,
        sampleRateHz: Int,
    ) {
        captureJob?.cancel()
        captureJob = lifecycleScope.launch(Dispatchers.IO) {
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
            val frameSamples = ((sampleRateHz * CAPTURE_FRAME_MS) / 1_000).coerceAtLeast(320)
            val pcmBuffer = ShortArray(frameSamples)

            while (isActive && isCapturing.get()) {
                if (phase != RecorderPhase.RECORDING) {
                    delay(15L)
                    continue
                }

                val readCount = synchronized(audioRecordLock) {
                    if (!isCapturing.get() || phase != RecorderPhase.RECORDING) {
                        0
                    } else {
                        runCatching { record.read(pcmBuffer, 0, pcmBuffer.size) }.getOrDefault(-1)
                    }
                }

                if (readCount > 0) {
                    var maxAbs = 0
                    for (i in 0 until readCount) {
                        val absVal = abs(pcmBuffer[i].toInt())
                        if (absVal > maxAbs) maxAbs = absVal
                    }
                    latestMaxAmplitude = maxAbs

                    try {
                        writer.writePcm(pcmBuffer, readCount)
                    } catch (t: Throwable) {
                        Log.e(TAG, "Audio encoding failed", t)
                        hadLiveError = true
                        mainHandler.post {
                            if (phase != RecorderPhase.IDLE && !isStopping.get()) {
                                discardWithError(t.localizedMessage ?: "Audio encoder error")
                            }
                        }
                        break
                    }

                    if (controller.liveTranscriptionEnabled.value && liveModelsAvailable) {
                        val samples16k = convertTo16kFloat(pcmBuffer, readCount, sampleRateHz)
                        if (samples16k.isNotEmpty()) {
                            livePcmChannel?.trySend(LivePcmMessage.Samples(samples16k))
                        }
                    }
                } else if (readCount < 0) {
                    delay(10L)
                }
            }
        }
    }

    private fun convertTo16kFloat(
        pcm: ShortArray,
        count: Int,
        sampleRateHz: Int,
    ): FloatArray {
        if (sampleRateHz == WhisperEngine.SAMPLE_RATE_HZ) {
            return FloatArray(count) { i -> (pcm[i].toFloat() / 32_768f).coerceIn(-1f, 1f) }
        }
        if (sampleRateHz == 48_000) {
            val total = downsampleCarry.size + count
            val outLen = total / 3
            val remLen = total % 3
            if (outLen == 0) {
                val nextCarry = FloatArray(total)
                System.arraycopy(downsampleCarry, 0, nextCarry, 0, downsampleCarry.size)
                for (i in 0 until count) {
                    nextCarry[downsampleCarry.size + i] = pcm[i].toFloat() / 32_768f
                }
                downsampleCarry = nextCarry
                return FloatArray(0)
            }

            fun sampleAt(idx: Int): Float =
                if (idx < downsampleCarry.size) {
                    downsampleCarry[idx]
                } else {
                    pcm[idx - downsampleCarry.size].toFloat() / 32_768f
                }

            val output = FloatArray(outLen)
            for (o in 0 until outLen) {
                val base = o * 3
                val avg = (sampleAt(base) + sampleAt(base + 1) + sampleAt(base + 2)) / 3f
                output[o] = avg.coerceIn(-1f, 1f)
            }
            val nextCarry = FloatArray(remLen)
            val remStart = outLen * 3
            for (r in 0 until remLen) {
                nextCarry[r] = sampleAt(remStart + r)
            }
            downsampleCarry = nextCarry
            return output
        }

        val floatInput = FloatArray(count) { i -> (pcm[i].toFloat() / 32_768f).coerceIn(-1f, 1f) }
        return AudioResampler.resampleTo16kHz(floatInput, sampleRateHz)
    }

    private fun pauseRecording() {
        val record = audioRecord ?: return
        if (phase != RecorderPhase.RECORDING || isStopping.get()) return

        accumulatedElapsedMs += (SystemClock.elapsedRealtime() - segmentStartRealtimeMs).coerceAtLeast(0L)
        phase = RecorderPhase.PAUSED
        synchronized(audioRecordLock) {
            runCatching { record.stop() }
        }
        latestMaxAmplitude = 0
        stopTicker()

        // Flush any completed utterance right before the pause.
        livePcmChannel?.trySend(LivePcmMessage.Flush)

        val estimatedBytes = estimateFileSizeBytes(accumulatedElapsedMs)
        controller.updateState {
            it.copy(
                phase = RecorderPhase.PAUSED,
                elapsedMs = accumulatedElapsedMs,
                estimatedFileSizeBytes = estimatedBytes,
                currentAmplitude = 0f,
            )
        }
        updateNotification(elapsedMs = accumulatedElapsedMs, estimatedBytes = estimatedBytes, isPaused = true)
    }

    private fun resumeRecording() {
        val record = audioRecord ?: return
        if (phase != RecorderPhase.PAUSED || isStopping.get()) return

        requestAudioFocus()
        val resumed = synchronized(audioRecordLock) {
            runCatching { record.startRecording() }.isSuccess
        }
        if (!resumed) return

        segmentStartRealtimeMs = SystemClock.elapsedRealtime()
        phase = RecorderPhase.RECORDING

        val estimatedBytes = estimateFileSizeBytes(accumulatedElapsedMs)
        controller.updateState {
            it.copy(
                phase = RecorderPhase.RECORDING,
                errorMessage = null,
            )
        }
        updateNotification(elapsedMs = accumulatedElapsedMs, estimatedBytes = estimatedBytes, isPaused = false)
        startTicker()
    }

    private fun stopAndSave() {
        if (!isStopping.compareAndSet(false, true)) return
        val record = audioRecord
        val writer = audioFileWriter
        val file = outputFile
        if (record == null || writer == null || file == null) {
            cleanupAndStopSelf(resetToIdle = true)
            return
        }

        val finalElapsedMs = currentElapsedMs()
        val sessionCodec = activeCodec
        val sessionBitrate = activeBitrateKbps
        val currentCaptureJob = captureJob
        val currentLiveJob = liveTranscriberJob
        val currentLiveChannel = livePcmChannel

        stopTicker()
        isCapturing.set(false)
        phase = RecorderPhase.IDLE
        latestMaxAmplitude = 0

        synchronized(audioRecordLock) {
            runCatching { record.stop() }
        }

        stopJob?.cancel()
        stopJob = lifecycleScope.launch {
            var finishError: Throwable? = null
            try {
                currentCaptureJob?.join()
                synchronized(audioRecordLock) {
                    runCatching { record.release() }
                }
                audioRecord = null

                withContext(Dispatchers.IO) {
                    writer.finish()
                }
                audioFileWriter = null
            } catch (t: Throwable) {
                finishError = t
            } finally {
                outputFile = null
                abandonAudioFocus()
            }

            // Close live channel so the consumer flushes the final buffered speech.
            currentLiveChannel?.trySend(LivePcmMessage.Flush)
            currentLiveChannel?.close()
            val liveFinishedCleanly = if (currentLiveJob != null) {
                withTimeoutOrNull(LIVE_FLUSH_TIMEOUT_MS) {
                    currentLiveJob.join()
                    true
                } ?: run {
                    currentLiveJob.cancel()
                    false
                }
            } else {
                false
            }
            livePcmChannel = null
            liveTranscriberJob = null
            liveSettingsObserverJob?.cancel()
            liveSettingsObserverJob = null

            val fileSize = file.takeIf { it.exists() }?.length() ?: 0L
            if (finishError != null || fileSize <= 0L) {
                file.delete()
                synchronized(liveSegmentsLock) { liveSegments.clear() }
                isStopping.set(false)
                failAndStop(
                    finishError?.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Recording was too short or empty to save.",
                )
                return@launch
            }

            val waveformPeaks = WaveformNormalizer.downsamplePeaks(
                samples = peakHistory.toList(),
                targetBars = SAVED_WAVEFORM_BARS,
            )
            val capturedSegments = synchronized(liveSegmentsLock) {
                val copy = liveSegments.toList()
                liveSegments.clear()
                copy
            }
            peakHistory.clear()
            liveBars.clear()

            val liveComplete = liveWasEnabledForWholeSession &&
                liveModelsAvailable &&
                liveFinishedCleanly &&
                !hadLiveError

            isStopping.set(false)
            controller.emitCompleted(
                RecordingCompletedResult(
                    filePath = file.absolutePath,
                    durationMs = finalElapsedMs.coerceAtLeast(1L),
                    fileSizeBytes = fileSize,
                    waveformPeaks = waveformPeaks,
                    liveSegments = capturedSegments,
                    liveTranscriptionComplete = liveComplete,
                    codec = sessionCodec,
                    bitrateKbps = sessionBitrate,
                ),
            )
            cleanupAndStopSelf(resetToIdle = true)
        }
    }

    private fun discardRecording() {
        discardInternal(errorMessage = null)
    }

    private fun discardWithError(message: String) {
        discardInternal(errorMessage = message)
    }

    private fun discardInternal(errorMessage: String?) {
        stopTicker()
        isCapturing.set(false)
        isStopping.set(false)

        val record = audioRecord
        val writer = audioFileWriter
        val file = outputFile
        val currentCaptureJob = captureJob

        audioRecord = null
        audioFileWriter = null
        outputFile = null
        phase = RecorderPhase.IDLE
        latestMaxAmplitude = 0

        captureJob?.cancel()
        captureJob = null
        livePcmChannel?.close()
        livePcmChannel = null
        liveTranscriberJob?.cancel()
        liveTranscriberJob = null
        liveSettingsObserverJob?.cancel()
        liveSettingsObserverJob = null

        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { currentCaptureJob?.join() }
            if (record != null) {
                synchronized(audioRecordLock) {
                    runCatching { record.stop() }
                    runCatching { record.release() }
                }
            }
            writer?.abort()
            if (file != null && file.exists()) {
                file.delete()
            }
        }

        synchronized(liveSegmentsLock) { liveSegments.clear() }
        peakHistory.clear()
        liveBars.clear()
        abandonAudioFocus()

        if (errorMessage != null) {
            failAndStop(errorMessage)
        } else {
            cleanupAndStopSelf(resetToIdle = true)
        }
    }

    private fun startTicker() {
        stopTicker()
        tickerJob = lifecycleScope.launch {
            while (isActive && phase == RecorderPhase.RECORDING) {
                val rawAmplitude = latestMaxAmplitude
                val normalized = WaveformNormalizer.normalizeAmplitude(rawAmplitude)
                val elapsedMs = currentElapsedMs()
                val estimatedBytes = estimateFileSizeBytes(elapsedMs)

                if (liveBars.size >= MAX_LIVE_BARS) {
                    liveBars.removeFirst()
                }
                liveBars.addLast(normalized)
                recordPeakSample(normalized)

                controller.updateState {
                    it.copy(
                        phase = RecorderPhase.RECORDING,
                        elapsedMs = elapsedMs,
                        estimatedFileSizeBytes = estimatedBytes,
                        currentAmplitude = normalized,
                        liveWaveformBars = liveBars.toList(),
                    )
                }

                val currentSecond = elapsedMs / 1_000L
                if (currentSecond != lastNotifiedSecond) {
                    lastNotifiedSecond = currentSecond
                    updateNotification(elapsedMs = elapsedMs, estimatedBytes = estimatedBytes, isPaused = false)
                }

                delay(TICK_INTERVAL_MS)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun recordPeakSample(sample: Float) {
        peakHistory.add(sample)
        // Thin history in place by pairwise max to bound memory on multi-hour recordings.
        if (peakHistory.size >= MAX_PEAK_HISTORY) {
            val compacted = ArrayList<Float>(peakHistory.size / 2 + 1)
            var i = 0
            while (i < peakHistory.size) {
                val first = peakHistory[i]
                val second = if (i + 1 < peakHistory.size) peakHistory[i + 1] else first
                compacted.add(maxOf(first, second))
                i += 2
            }
            peakHistory.clear()
            peakHistory.addAll(compacted)
        }
    }

    private fun currentElapsedMs(): Long {
        return if (phase == RecorderPhase.RECORDING) {
            accumulatedElapsedMs + (SystemClock.elapsedRealtime() - segmentStartRealtimeMs).coerceAtLeast(0L)
        } else {
            accumulatedElapsedMs
        }
    }

    private fun estimateFileSizeBytes(elapsedMs: Long): Long {
        val diskBytes = outputFile?.takeIf { it.exists() }?.length() ?: 0L
        return if (diskBytes > 0L) {
            diskBytes
        } else {
            activeCodec.estimatedBytesForDuration(activeBitrateKbps, elapsedMs)
        }
    }

    private fun createOutputFile(codec: AudioCodec): File {
        val recordingsDir = File(filesDir, RECORDINGS_DIR_NAME)
        if (!recordingsDir.exists() && !recordingsDir.mkdirs()) {
            throw IllegalStateException("Could not create recordings directory")
        }
        return File(recordingsDir, "voicepad_${System.currentTimeMillis()}.${codec.fileExtension}")
    }

    private fun requestAudioFocus() {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener(focusChangeListener, mainHandler)
            .build()
        audioFocusRequest = request
        runCatching { audioManager.requestAudioFocus(request) }
    }

    private fun abandonAudioFocus() {
        audioFocusRequest?.let { request ->
            runCatching { audioManager.abandonAudioFocusRequest(request) }
        }
        audioFocusRequest = null
    }

    private fun ensureNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_recording_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.channel_recording_description)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun updateNotification(elapsedMs: Long, estimatedBytes: Long, isPaused: Boolean) {
        runCatching {
            notificationManager.notify(
                NOTIFICATION_ID,
                buildNotification(elapsedMs = elapsedMs, estimatedBytes = estimatedBytes, isPaused = isPaused),
            )
        }
    }

    private fun buildNotification(
        elapsedMs: Long,
        estimatedBytes: Long,
        isPaused: Boolean,
    ): Notification {
        val title = getString(
            if (isPaused) R.string.notification_recording_paused else R.string.notification_recording_title,
        )
        val contentText = "${formatDuration(elapsedMs)} • ${activeCodec.shortLabel} ${activeBitrateKbps}k • ${formatFileSize(estimatedBytes)}"

        val openAppIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = openAppIntent?.let {
            PendingIntent.getActivity(
                this,
                REQUEST_CODE_OPEN_APP,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        val toggleAction = if (isPaused) {
            NotificationCompat.Action.Builder(
                android.R.drawable.ic_media_play,
                getString(R.string.notification_resume),
                servicePendingIntent(ACTION_RESUME, REQUEST_CODE_TOGGLE),
            ).build()
        } else {
            NotificationCompat.Action.Builder(
                android.R.drawable.ic_media_pause,
                getString(R.string.notification_pause),
                servicePendingIntent(ACTION_PAUSE, REQUEST_CODE_TOGGLE),
            ).build()
        }

        val stopAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_save,
            getString(R.string.notification_stop),
            servicePendingIntent(ACTION_STOP_AND_SAVE, REQUEST_CODE_STOP),
        ).build()

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(toggleAction)
            .addAction(stopAction)
            .build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, AudioRecorderService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun failAndStop(message: String) {
        controller.updateState {
            RecordingSessionState(
                phase = RecorderPhase.IDLE,
                errorMessage = message,
                audioCodec = activeCodec,
                bitrateKbps = activeBitrateKbps,
                liveTranscriptionEnabled = controller.liveTranscriptionEnabled.value,
                activeLanguageCode = controller.liveLanguageCode.value,
                activeTask = controller.liveTask.value,
            )
        }
        cleanupAndStopSelf(resetToIdle = false)
    }

    private fun cleanupAndStopSelf(resetToIdle: Boolean) {
        if (resetToIdle) {
            controller.resetState()
        }
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    override fun onDestroy() {
        stopTicker()
        isCapturing.set(false)
        captureJob?.cancel()
        livePcmChannel?.close()
        liveTranscriberJob?.cancel()
        liveSettingsObserverJob?.cancel()

        val record = audioRecord
        val writer = audioFileWriter
        val file = outputFile
        audioRecord = null
        audioFileWriter = null
        outputFile = null

        if (record != null) {
            synchronized(audioRecordLock) {
                runCatching { record.stop() }
                runCatching { record.release() }
            }
        }
        if (writer != null) {
            writer.abort()
        } else if (phase != RecorderPhase.IDLE && file != null && file.exists()) {
            file.delete()
        }
        phase = RecorderPhase.IDLE
        abandonAudioFocus()
        if (controller.state.value.phase != RecorderPhase.IDLE) {
            controller.resetState()
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.voicepad.app.audio.action.START"
        const val ACTION_PAUSE = "com.voicepad.app.audio.action.PAUSE"
        const val ACTION_RESUME = "com.voicepad.app.audio.action.RESUME"
        const val ACTION_STOP_AND_SAVE = "com.voicepad.app.audio.action.STOP_AND_SAVE"
        const val ACTION_DISCARD = "com.voicepad.app.audio.action.DISCARD"

        const val EXTRA_CODEC = "extra_codec"
        const val EXTRA_BITRATE_KBPS = "extra_bitrate_kbps"
        const val EXTRA_LIVE_TRANSCRIPTION = "extra_live_transcription"
        const val EXTRA_LANGUAGE_CODE = "extra_language_code"
        const val EXTRA_TASK = "extra_task"

        const val CHANNEL_ID = "voicepad_recording"
        const val NOTIFICATION_ID = 1001

        private const val TAG = "AudioRecorderService"
        private const val RECORDINGS_DIR_NAME = "recordings"
        private const val CAPTURE_FRAME_MS = 40
        private const val TICK_INTERVAL_MS = 50L
        private const val MAX_LIVE_BARS = 80
        private const val MAX_PEAK_HISTORY = 2_048
        private const val SAVED_WAVEFORM_BARS = 64
        private const val LIVE_CHANNEL_CAPACITY = 128
        private const val LIVE_FLUSH_TIMEOUT_MS = 4_000L

        private const val REQUEST_CODE_OPEN_APP = 100
        private const val REQUEST_CODE_TOGGLE = 101
        private const val REQUEST_CODE_STOP = 102
    }
}
