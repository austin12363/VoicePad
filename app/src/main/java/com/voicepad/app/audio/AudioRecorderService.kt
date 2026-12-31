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
import com.voicepad.app.util.formatDuration
import com.voicepad.app.util.formatFileSize
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground microphone recording service powered by a single [AudioRecord]
 * PCM capture stream encoding directly to Opus `.ogg`, AAC `.m4a`, or MP3 `.mp3`
 * with smooth 20 Hz waveform sampling and saved peak history.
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

    private var tickerJob: Job? = null
    private var captureJob: Job? = null
    private var stopJob: Job? = null

    private val isCapturing = AtomicBoolean(false)
    private val isStopping = AtomicBoolean(false)

    @Volatile
    private var latestMaxAmplitude: Int = 0

    private var accumulatedElapsedMs: Long = 0L
    private var segmentStartRealtimeMs: Long = 0L
    private var lastNotifiedSecond: Long = -1L

    private val liveBars = ArrayDeque<Float>(MAX_LIVE_BARS)
    private val peakHistory = mutableListOf<Float>()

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
        val languageCode = intent.getStringExtra(EXTRA_LANGUAGE_CODE).orEmpty().trim()
        val task = intent.getStringExtra(EXTRA_TASK).orEmpty().ifBlank { "transcribe" }
        val sampleRateHz = codec.captureSampleRateHz(bitrateKbps)

        activeCodec = codec
        activeBitrateKbps = bitrateKbps
        controller.setLanguageAndTask(languageCode, task)

        val file = try {
            createOutputFile(codec)
        } catch (t: Throwable) {
            failAndStop(t.localizedMessage ?: "Unable to create recording file")
            return
        }
        outputFile = file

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
                activeLanguageCode = languageCode,
                activeTask = task,
            )
        }

        startCaptureLoop(record, writer, sampleRateHz)
        startTicker()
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
                        mainHandler.post {
                            if (phase != RecorderPhase.IDLE && !isStopping.get()) {
                                discardWithError(t.localizedMessage ?: "Audio encoder error")
                            }
                        }
                        break
                    }
                } else if (readCount < 0) {
                    delay(10L)
                }
            }
        }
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

            val fileSize = file.takeIf { it.exists() }?.length() ?: 0L
            if (finishError != null || fileSize <= 0L) {
                file.delete()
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
            peakHistory.clear()
            liveBars.clear()

            isStopping.set(false)
            controller.emitCompleted(
                RecordingCompletedResult(
                    filePath = file.absolutePath,
                    durationMs = finalElapsedMs.coerceAtLeast(1L),
                    fileSizeBytes = fileSize,
                    waveformPeaks = waveformPeaks,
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
                activeLanguageCode = controller.activeLanguageCode.value,
                activeTask = controller.activeTask.value,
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

        private const val REQUEST_CODE_OPEN_APP = 100
        private const val REQUEST_CODE_TOGGLE = 101
        private const val REQUEST_CODE_STOP = 102
    }
}
