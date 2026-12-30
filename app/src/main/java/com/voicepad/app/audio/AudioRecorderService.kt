package com.voicepad.app.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.voicepad.app.R
import com.voicepad.app.util.formatDuration
import com.voicepad.app.util.formatFileSize
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Foreground microphone recording service producing 16 kHz mono Ogg/Opus (24 kbps)
 * files with live waveform sampling, audio-focus handling, and ongoing controls.
 */
class AudioRecorderService : LifecycleService() {

    private val controller: RecorderController by lazy { RecorderController.getInstance(applicationContext) }
    private val audioManager: AudioManager by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val notificationManager: NotificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaRecorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var phase: RecorderPhase = RecorderPhase.IDLE
    private var audioFocusRequest: AudioFocusRequest? = null

    private var tickerJob: Job? = null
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
            ACTION_START -> startRecording()
            ACTION_PAUSE -> pauseRecording()
            ACTION_RESUME -> resumeRecording()
            ACTION_STOP_AND_SAVE -> stopAndSave()
            ACTION_DISCARD -> discardRecording()
        }
        return START_NOT_STICKY
    }

    private fun startRecording() {
        if (phase != RecorderPhase.IDLE) return

        val file = try {
            createOutputFile()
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

        val recorder = createMediaRecorder()
        try {
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.OGG)
                setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
                setAudioSamplingRate(SAMPLE_RATE_HZ)
                setAudioChannels(CHANNEL_COUNT)
                setAudioEncodingBitRate(BITRATE_BPS)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
        } catch (t: Throwable) {
            runCatching { recorder.release() }
            abandonAudioFocus()
            file.delete()
            outputFile = null
            failAndStop(t.localizedMessage ?: "Could not start audio recorder")
            return
        }

        mediaRecorder = recorder
        phase = RecorderPhase.RECORDING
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
            )
        }

        startTicker()
    }

    private fun pauseRecording() {
        val recorder = mediaRecorder ?: return
        if (phase != RecorderPhase.RECORDING) return

        val paused = runCatching { recorder.pause() }.isSuccess
        if (!paused) return

        accumulatedElapsedMs += (SystemClock.elapsedRealtime() - segmentStartRealtimeMs).coerceAtLeast(0L)
        phase = RecorderPhase.PAUSED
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
        val recorder = mediaRecorder ?: return
        if (phase != RecorderPhase.PAUSED) return

        requestAudioFocus()
        val resumed = runCatching { recorder.resume() }.isSuccess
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
        val recorder = mediaRecorder
        val file = outputFile
        if (recorder == null || file == null) {
            cleanupAndStopSelf(resetToIdle = true)
            return
        }

        val finalElapsedMs = currentElapsedMs()
        stopTicker()

        var stopError: RuntimeException? = null
        try {
            recorder.stop()
        } catch (e: RuntimeException) {
            stopError = e
        } finally {
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
        }

        mediaRecorder = null
        outputFile = null
        phase = RecorderPhase.IDLE
        abandonAudioFocus()

        val fileSize = file.takeIf { it.exists() }?.length() ?: 0L
        if (stopError != null || fileSize <= 0L) {
            file.delete()
            failAndStop("Recording was too short or empty to save.")
            return
        }

        val waveformPeaks = WaveformNormalizer.downsamplePeaks(
            samples = peakHistory.toList(),
            targetBars = SAVED_WAVEFORM_BARS,
        )
        peakHistory.clear()
        liveBars.clear()

        controller.emitCompleted(
            RecordingCompletedResult(
                filePath = file.absolutePath,
                durationMs = finalElapsedMs.coerceAtLeast(1L),
                fileSizeBytes = fileSize,
                waveformPeaks = waveformPeaks,
            ),
        )
        cleanupAndStopSelf(resetToIdle = true)
    }

    private fun discardRecording() {
        stopTicker()
        val recorder = mediaRecorder
        val file = outputFile

        mediaRecorder = null
        outputFile = null
        phase = RecorderPhase.IDLE

        if (recorder != null) {
            runCatching { recorder.stop() }
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
        }
        if (file != null && file.exists()) {
            file.delete()
        }

        peakHistory.clear()
        liveBars.clear()
        abandonAudioFocus()
        cleanupAndStopSelf(resetToIdle = true)
    }

    private fun startTicker() {
        stopTicker()
        tickerJob = lifecycleScope.launch {
            while (isActive && phase == RecorderPhase.RECORDING) {
                val recorder = mediaRecorder ?: break
                val rawAmplitude = runCatching { recorder.maxAmplitude }.getOrDefault(0)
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
        return if (diskBytes > 0L) diskBytes else elapsedMs.coerceAtLeast(0L) * BYTES_PER_MS_ESTIMATE
    }

    private fun createOutputFile(): File {
        val recordingsDir = File(filesDir, RECORDINGS_DIR_NAME)
        if (!recordingsDir.exists() && !recordingsDir.mkdirs()) {
            throw IllegalStateException("Could not create recordings directory")
        }
        return File(recordingsDir, "voicepad_${System.currentTimeMillis()}.ogg")
    }

    private fun createMediaRecorder(): MediaRecorder {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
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
        val contentText = "${formatDuration(elapsedMs)} • ${formatFileSize(estimatedBytes)}"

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
        val recorder = mediaRecorder
        val file = outputFile
        mediaRecorder = null
        outputFile = null

        if (recorder != null) {
            runCatching { recorder.stop() }
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
        }
        if (phase != RecorderPhase.IDLE && file != null && file.exists()) {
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

        const val CHANNEL_ID = "voicepad_recording"
        const val NOTIFICATION_ID = 1001

        private const val RECORDINGS_DIR_NAME = "recordings"
        private const val SAMPLE_RATE_HZ = 16_000
        private const val CHANNEL_COUNT = 1
        private const val BITRATE_BPS = 24_000
        private const val BYTES_PER_MS_ESTIMATE = 3L // 24 kbps = 3 bytes/ms
        private const val TICK_INTERVAL_MS = 50L
        private const val MAX_LIVE_BARS = 80
        private const val MAX_PEAK_HISTORY = 2_048
        private const val SAVED_WAVEFORM_BARS = 64

        private const val REQUEST_CODE_OPEN_APP = 100
        private const val REQUEST_CODE_TOGGLE = 101
        private const val REQUEST_CODE_STOP = 102
    }
}
