package com.voicepad.app.audio

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlaybackUiState(
    val loadedRecordingId: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val skipSilenceEnabled: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * Media3 ExoPlayer wrapper providing lazy initialization, variable playback
 * speed (`0.75x..2.0x`), and a ~30 Hz position ticker for smooth scrubber UI.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackController(context: Context) {

    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    @Volatile
    private var player: ExoPlayer? = null
    private var positionTickerJob: Job? = null
    private var fallbackDurationMs: Long = 0L
    @Volatile
    private var isReleased: Boolean = false

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val activePlayer = player ?: return
            val duration = resolveDurationMs(activePlayer)
            val position = activePlayer.currentPosition.coerceAtLeast(0L)
            _state.update {
                it.copy(
                    isPlaying = isPlaying,
                    positionMs = if (duration > 0L) position.coerceAtMost(duration) else position,
                    durationMs = duration,
                )
            }
            if (isPlaying) startPositionTicker() else stopPositionTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val activePlayer = player ?: return
            val duration = resolveDurationMs(activePlayer)
            when (playbackState) {
                Player.STATE_READY -> {
                    val position = activePlayer.currentPosition.coerceAtLeast(0L)
                    _state.update {
                        it.copy(
                            positionMs = if (duration > 0L) position.coerceAtMost(duration) else position,
                            durationMs = duration,
                            errorMessage = null,
                        )
                    }
                }

                Player.STATE_ENDED -> {
                    stopPositionTicker()
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            positionMs = duration,
                            durationMs = duration,
                        )
                    }
                }

                else -> Unit
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            stopPositionTicker()
            _state.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = error.localizedMessage ?: "Unable to play this recording",
                )
            }
        }
    }

    fun load(recordingId: String, filePath: String, fallbackDurationMs: Long = 0L) {
        scope.launch {
            if (isReleased) return@launch

            val file = File(filePath)
            if (!file.exists() || !file.isFile || file.length() <= 0L) {
                stopPositionTicker()
                player?.stop()
                player?.clearMediaItems()
                _state.update {
                    it.copy(
                        loadedRecordingId = null,
                        isPlaying = false,
                        positionMs = 0L,
                        durationMs = 0L,
                        errorMessage = "Audio file not found on device",
                    )
                }
                return@launch
            }

            this@PlaybackController.fallbackDurationMs = fallbackDurationMs.coerceAtLeast(0L)
            val exoPlayer = ensurePlayer()
            val currentSpeed = _state.value.playbackSpeed

            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            exoPlayer.playbackParameters = PlaybackParameters(currentSpeed)
            exoPlayer.prepare()

            _state.value = PlaybackUiState(
                loadedRecordingId = recordingId,
                isPlaying = false,
                positionMs = 0L,
                durationMs = this@PlaybackController.fallbackDurationMs,
                playbackSpeed = currentSpeed,
                errorMessage = null,
            )
        }
    }

    fun togglePlayPause() {
        scope.launch {
            if (isReleased || _state.value.loadedRecordingId == null) return@launch
            val exoPlayer = ensurePlayer()
            if (exoPlayer.isPlaying) {
                exoPlayer.pause()
            } else {
                if (exoPlayer.playbackState == Player.STATE_ENDED) {
                    exoPlayer.seekTo(0L)
                }
                exoPlayer.play()
            }
        }
    }

    fun pause() {
        scope.launch {
            player?.pause()
        }
    }

    fun seekTo(positionMs: Long) {
        scope.launch {
            val exoPlayer = player ?: return@launch
            val duration = resolveDurationMs(exoPlayer)
            val clamped = if (duration > 0L) {
                positionMs.coerceIn(0L, duration)
            } else {
                positionMs.coerceAtLeast(0L)
            }
            exoPlayer.seekTo(clamped)
            _state.update { it.copy(positionMs = clamped, durationMs = duration) }
        }
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(MIN_SPEED, MAX_SPEED)
        scope.launch {
            player?.playbackParameters = PlaybackParameters(clamped)
            _state.update { it.copy(playbackSpeed = clamped) }
        }
    }

    fun setSkipSilenceEnabled(enabled: Boolean) {
        scope.launch {
            player?.skipSilenceEnabled = enabled
            _state.update { it.copy(skipSilenceEnabled = enabled) }
        }
    }

    fun toggleSkipSilence() {
        setSkipSilenceEnabled(!_state.value.skipSilenceEnabled)
    }

    fun stopAndUnload() {
        scope.launch {
            stopPositionTicker()
            player?.stop()
            player?.clearMediaItems()
            fallbackDurationMs = 0L
            _state.update { current ->
                PlaybackUiState(
                    playbackSpeed = current.playbackSpeed,
                    skipSilenceEnabled = current.skipSilenceEnabled,
                )
            }
        }
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        scope.launch {
            stopPositionTicker()
            val activePlayer = player
            player = null
            if (activePlayer != null) {
                activePlayer.removeListener(playerListener)
                activePlayer.release()
            }
            scope.cancel()
        }
    }

    private fun ensurePlayer(): ExoPlayer {
        return player ?: run {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .build()
            ExoPlayer.Builder(appContext)
                .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
                .build()
                .also { created ->
                    created.skipSilenceEnabled = _state.value.skipSilenceEnabled
                    created.addListener(playerListener)
                    player = created
                }
        }
    }

    private fun startPositionTicker() {
        stopPositionTicker()
        positionTickerJob = scope.launch {
            while (isActive) {
                val activePlayer = player ?: break
                val duration = resolveDurationMs(activePlayer)
                val position = activePlayer.currentPosition.coerceAtLeast(0L)
                _state.update {
                    it.copy(
                        positionMs = if (duration > 0L) position.coerceAtMost(duration) else position,
                        durationMs = duration,
                    )
                }
                delay(TICK_INTERVAL_MS)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun resolveDurationMs(activePlayer: ExoPlayer): Long {
        val playerDuration = activePlayer.duration
        return if (playerDuration != C.TIME_UNSET && playerDuration > 0L) {
            playerDuration
        } else {
            fallbackDurationMs
        }
    }

    companion object {
        const val MIN_SPEED = 0.75f
        const val MAX_SPEED = 2.0f
        private const val TICK_INTERVAL_MS = 25L

        val SPEED_OPTIONS: List<Float> = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    }
}
