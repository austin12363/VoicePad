package com.voicepad.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.voicepad.app.audio.AudioBitrateMode
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.audio.AudioEncodingEffort
import com.voicepad.app.audio.AudioEncodingOptions
import com.voicepad.app.audio.AudioInputPreset
import com.voicepad.app.audio.AudioSampleRateMode
import com.voicepad.app.model.WhisperModelVariant
import com.voicepad.app.speech.WhisperTuningConfig
import com.voicepad.app.speech.WhisperTuningPreset
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "voicepad_prefs",
)

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.dataStore)

    val preferencesFlow: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeMode = prefs[Keys.THEME_MODE]
                ?.let { raw -> runCatching { ThemeMode.valueOf(raw) }.getOrNull() }
                ?: ThemeMode.SYSTEM
            val codec = AudioCodec.fromName(prefs[Keys.AUDIO_CODEC])
            val bitrateKbps = codec.clampBitrateKbps(
                prefs[Keys.AUDIO_BITRATE_KBPS] ?: codec.defaultBitrateKbps,
            )
            val encodingOptions = AudioEncodingOptions(
                bitrateMode = AudioBitrateMode.fromName(prefs[Keys.AUDIO_BITRATE_MODE]),
                effort = AudioEncodingEffort.fromName(prefs[Keys.AUDIO_ENCODING_EFFORT]),
                sampleRateMode = AudioSampleRateMode.fromName(prefs[Keys.AUDIO_SAMPLE_RATE_MODE]),
            )
            val modelVariantOverride = WhisperModelVariant.fromNameOrNull(
                prefs[Keys.WHISPER_MODEL_VARIANT],
            )
            val inputPreset = AudioInputPreset.fromName(prefs[Keys.AUDIO_INPUT_PRESET])
            val tuningPreset = WhisperTuningPreset.fromName(prefs[Keys.WHISPER_TUNING_PRESET])
            val maxChunk = (prefs[Keys.WHISPER_MAX_CHUNK_SECONDS] ?: tuningPreset.maxChunkSeconds)
                .coerceIn(6f, 30f)
            val targetChunk = (prefs[Keys.WHISPER_TARGET_CHUNK_SECONDS] ?: tuningPreset.targetChunkSeconds)
                .coerceIn(4f, maxChunk)
            val tuning = WhisperTuningConfig(
                preset = tuningPreset,
                maxChunkSeconds = maxChunk,
                targetChunkSeconds = targetChunk,
                pauseMs = (prefs[Keys.WHISPER_PAUSE_MS] ?: tuningPreset.pauseMs).coerceIn(150L, 1_500L),
                tailPaddings = (prefs[Keys.WHISPER_TAIL_PADDINGS] ?: tuningPreset.tailPaddings)
                    .coerceIn(200, 3_000),
                threadCountOverride = prefs[Keys.WHISPER_THREAD_COUNT]?.takeIf { it in 1..8 },
                filterHallucinations = prefs[Keys.WHISPER_FILTER_HALLUCINATIONS] ?: true,
                speakerIdentificationEnabled = prefs[Keys.SPEAKER_ID_ENABLED] ?: false,
                speakerSensitivityThreshold = (prefs[Keys.SPEAKER_SENSITIVITY_THRESHOLD]
                    ?: WhisperTuningConfig.DEFAULT_SPEAKER_THRESHOLD)
                    .coerceIn(0.35f, 0.85f),
            )
            UserPreferences(
                isSetupComplete = prefs[Keys.IS_SETUP_COMPLETE] ?: false,
                defaultLanguage = prefs[Keys.DEFAULT_LANGUAGE] ?: "",
                defaultTask = normalizeTask(prefs[Keys.DEFAULT_TASK]),
                themeMode = themeMode,
                useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: true,
                useAmoledDark = prefs[Keys.USE_AMOLED_DARK] ?: false,
                reduceTransparency = prefs[Keys.REDUCE_TRANSPARENCY] ?: false,
                audioCodec = codec,
                audioBitrateKbps = bitrateKbps,
                audioEncodingOptions = encodingOptions,
                whisperModelVariantOverride = modelVariantOverride,
                stereoRecordingOverride = prefs[Keys.STEREO_RECORDING_ENABLED],
                audioInputPreset = inputPreset,
                autoTitleFromTranscript = prefs[Keys.AUTO_TITLE_FROM_TRANSCRIPT] ?: true,
                useAiTitleGenerator = prefs[Keys.AI_TITLE_GENERATOR_ENABLED] ?: false,
                whisperTuning = tuning,
            )
        }

    suspend fun setSetupComplete(complete: Boolean) {
        dataStore.edit { it[Keys.IS_SETUP_COMPLETE] = complete }
    }

    suspend fun setDefaultLanguage(languageCode: String) {
        dataStore.edit { it[Keys.DEFAULT_LANGUAGE] = languageCode.trim() }
    }

    suspend fun setDefaultTask(task: String) {
        dataStore.edit { it[Keys.DEFAULT_TASK] = normalizeTask(task) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        dataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setUseAmoledDark(enabled: Boolean) {
        dataStore.edit { it[Keys.USE_AMOLED_DARK] = enabled }
    }

    suspend fun setReduceTransparency(enabled: Boolean) {
        dataStore.edit { it[Keys.REDUCE_TRANSPARENCY] = enabled }
    }

    suspend fun setAudioCodec(
        codec: AudioCodec,
        bitrateKbps: Int = codec.defaultBitrateKbps,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.AUDIO_CODEC] = codec.name
            prefs[Keys.AUDIO_BITRATE_KBPS] = codec.clampBitrateKbps(bitrateKbps)
        }
    }

    suspend fun setAudioBitrateKbps(bitrateKbps: Int) {
        dataStore.edit { prefs ->
            val codec = AudioCodec.fromName(prefs[Keys.AUDIO_CODEC])
            prefs[Keys.AUDIO_BITRATE_KBPS] = codec.clampBitrateKbps(bitrateKbps)
        }
    }

    suspend fun setAudioBitrateMode(mode: AudioBitrateMode) {
        dataStore.edit { it[Keys.AUDIO_BITRATE_MODE] = mode.name }
    }

    suspend fun setAudioEncodingEffort(effort: AudioEncodingEffort) {
        dataStore.edit { it[Keys.AUDIO_ENCODING_EFFORT] = effort.name }
    }

    suspend fun setAudioSampleRateMode(mode: AudioSampleRateMode) {
        dataStore.edit { it[Keys.AUDIO_SAMPLE_RATE_MODE] = mode.name }
    }

    suspend fun resetAudioEncodingOptions() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.AUDIO_BITRATE_MODE)
            prefs.remove(Keys.AUDIO_ENCODING_EFFORT)
            prefs.remove(Keys.AUDIO_SAMPLE_RATE_MODE)
        }
    }

    suspend fun setWhisperModelVariant(variant: WhisperModelVariant) {
        dataStore.edit { it[Keys.WHISPER_MODEL_VARIANT] = variant.name }
    }

    suspend fun clearWhisperModelOverride() {
        dataStore.edit { it.remove(Keys.WHISPER_MODEL_VARIANT) }
    }

    suspend fun setStereoRecordingEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.STEREO_RECORDING_ENABLED] = enabled }
    }

    suspend fun setAudioInputPreset(preset: AudioInputPreset) {
        dataStore.edit { it[Keys.AUDIO_INPUT_PRESET] = preset.name }
    }

    suspend fun setAutoTitleFromTranscript(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_TITLE_FROM_TRANSCRIPT] = enabled }
    }

    suspend fun setUseAiTitleGenerator(enabled: Boolean) {
        dataStore.edit { it[Keys.AI_TITLE_GENERATOR_ENABLED] = enabled }
    }

    suspend fun applyWhisperTuningPreset(preset: WhisperTuningPreset) {
        if (preset == WhisperTuningPreset.CUSTOM) {
            dataStore.edit { it[Keys.WHISPER_TUNING_PRESET] = preset.name }
            return
        }
        dataStore.edit { prefs ->
            prefs[Keys.WHISPER_TUNING_PRESET] = preset.name
            prefs[Keys.WHISPER_MAX_CHUNK_SECONDS] = preset.maxChunkSeconds
            prefs[Keys.WHISPER_TARGET_CHUNK_SECONDS] = preset.targetChunkSeconds
            prefs[Keys.WHISPER_PAUSE_MS] = preset.pauseMs
            prefs[Keys.WHISPER_TAIL_PADDINGS] = preset.tailPaddings
        }
    }

    suspend fun setWhisperChunkWindow(maxSeconds: Float, targetSeconds: Float) {
        val safeMax = maxSeconds.coerceIn(6f, 30f)
        val safeTarget = targetSeconds.coerceIn(4f, safeMax)
        dataStore.edit { prefs ->
            prefs[Keys.WHISPER_TUNING_PRESET] = WhisperTuningPreset.CUSTOM.name
            prefs[Keys.WHISPER_MAX_CHUNK_SECONDS] = safeMax
            prefs[Keys.WHISPER_TARGET_CHUNK_SECONDS] = safeTarget
        }
    }

    suspend fun setWhisperPauseMs(pauseMs: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.WHISPER_TUNING_PRESET] = WhisperTuningPreset.CUSTOM.name
            prefs[Keys.WHISPER_PAUSE_MS] = pauseMs.coerceIn(150L, 1_500L)
        }
    }

    suspend fun setWhisperTailPaddings(tailPaddings: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.WHISPER_TUNING_PRESET] = WhisperTuningPreset.CUSTOM.name
            prefs[Keys.WHISPER_TAIL_PADDINGS] = tailPaddings.coerceIn(200, 3_000)
        }
    }

    suspend fun setWhisperThreadCountOverride(threads: Int?) {
        dataStore.edit { prefs ->
            if (threads == null) {
                prefs.remove(Keys.WHISPER_THREAD_COUNT)
            } else {
                prefs[Keys.WHISPER_THREAD_COUNT] = threads.coerceIn(1, 8)
            }
        }
    }

    suspend fun setWhisperFilterHallucinations(enabled: Boolean) {
        dataStore.edit { it[Keys.WHISPER_FILTER_HALLUCINATIONS] = enabled }
    }

    suspend fun setSpeakerIdentificationEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SPEAKER_ID_ENABLED] = enabled }
    }

    suspend fun setSpeakerSensitivityThreshold(threshold: Float) {
        dataStore.edit { it[Keys.SPEAKER_SENSITIVITY_THRESHOLD] = threshold.coerceIn(0.35f, 0.85f) }
    }

    suspend fun resetWhisperTuning() {
        val balanced = WhisperTuningPreset.BALANCED
        dataStore.edit { prefs ->
            prefs[Keys.WHISPER_TUNING_PRESET] = balanced.name
            prefs[Keys.WHISPER_MAX_CHUNK_SECONDS] = balanced.maxChunkSeconds
            prefs[Keys.WHISPER_TARGET_CHUNK_SECONDS] = balanced.targetChunkSeconds
            prefs[Keys.WHISPER_PAUSE_MS] = balanced.pauseMs
            prefs[Keys.WHISPER_TAIL_PADDINGS] = balanced.tailPaddings
            prefs.remove(Keys.WHISPER_THREAD_COUNT)
            prefs[Keys.WHISPER_FILTER_HALLUCINATIONS] = true
        }
    }

    private object Keys {
        val IS_SETUP_COMPLETE = booleanPreferencesKey("is_setup_complete")
        val DEFAULT_LANGUAGE = stringPreferencesKey("default_language")
        val DEFAULT_TASK = stringPreferencesKey("default_task")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val USE_AMOLED_DARK = booleanPreferencesKey("use_amoled_dark")
        val REDUCE_TRANSPARENCY = booleanPreferencesKey("reduce_transparency")
        val AUDIO_CODEC = stringPreferencesKey("audio_codec")
        val AUDIO_BITRATE_KBPS = intPreferencesKey("audio_bitrate_kbps")
        val AUDIO_BITRATE_MODE = stringPreferencesKey("audio_bitrate_mode")
        val AUDIO_ENCODING_EFFORT = stringPreferencesKey("audio_encoding_effort")
        val AUDIO_SAMPLE_RATE_MODE = stringPreferencesKey("audio_sample_rate_mode")
        val WHISPER_MODEL_VARIANT = stringPreferencesKey("whisper_model_variant")
        val STEREO_RECORDING_ENABLED = booleanPreferencesKey("stereo_recording_enabled")
        val AUDIO_INPUT_PRESET = stringPreferencesKey("audio_input_preset")
        val AUTO_TITLE_FROM_TRANSCRIPT = booleanPreferencesKey("auto_title_from_transcript")
        val AI_TITLE_GENERATOR_ENABLED = booleanPreferencesKey("ai_title_generator_enabled")

        val WHISPER_TUNING_PRESET = stringPreferencesKey("whisper_tuning_preset")
        val WHISPER_MAX_CHUNK_SECONDS = floatPreferencesKey("whisper_max_chunk_seconds")
        val WHISPER_TARGET_CHUNK_SECONDS = floatPreferencesKey("whisper_target_chunk_seconds")
        val WHISPER_PAUSE_MS = longPreferencesKey("whisper_pause_ms")
        val WHISPER_TAIL_PADDINGS = intPreferencesKey("whisper_tail_paddings")
        val WHISPER_THREAD_COUNT = intPreferencesKey("whisper_thread_count")
        val WHISPER_FILTER_HALLUCINATIONS = booleanPreferencesKey("whisper_filter_hallucinations")
        val SPEAKER_ID_ENABLED = booleanPreferencesKey("speaker_id_enabled")
        val SPEAKER_SENSITIVITY_THRESHOLD = floatPreferencesKey("speaker_sensitivity_threshold")
    }

    companion object {
        const val TASK_TRANSCRIBE = "transcribe"
        const val TASK_TRANSLATE = "translate"

        private fun normalizeTask(task: String?): String =
            if (task?.trim()?.lowercase(Locale.ROOT) == TASK_TRANSLATE) {
                TASK_TRANSLATE
            } else {
                TASK_TRANSCRIBE
            }
    }
}
