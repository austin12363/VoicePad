package com.voicepad.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.voicepad.app.audio.AudioCodec
import com.voicepad.app.model.CleanupLlmModel
import com.voicepad.app.model.WhisperModelVariant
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
            val modelVariantOverride = WhisperModelVariant.fromNameOrNull(
                prefs[Keys.WHISPER_MODEL_VARIANT],
            )
            val cleanupEnabledOverride = prefs[Keys.CLEANUP_LLM_ENABLED]
            val cleanupModelOverride = CleanupLlmModel.fromNameOrNull(
                prefs[Keys.CLEANUP_LLM_MODEL],
            )
            UserPreferences(
                isSetupComplete = prefs[Keys.IS_SETUP_COMPLETE] ?: false,
                defaultLanguage = prefs[Keys.DEFAULT_LANGUAGE] ?: "",
                defaultTask = normalizeTask(prefs[Keys.DEFAULT_TASK]),
                themeMode = themeMode,
                useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: true,
                useAmoledDark = prefs[Keys.USE_AMOLED_DARK] ?: false,
                audioCodec = codec,
                audioBitrateKbps = bitrateKbps,
                liveTranscriptionEnabled = prefs[Keys.LIVE_TRANSCRIPTION_ENABLED] ?: true,
                whisperModelVariantOverride = modelVariantOverride,
                cleanupLlmEnabledOverride = cleanupEnabledOverride,
                cleanupLlmModelOverride = cleanupModelOverride,
            )
        }

    suspend fun setSetupComplete(complete: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.IS_SETUP_COMPLETE] = complete
        }
    }

    suspend fun setDefaultLanguage(languageCode: String) {
        dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_LANGUAGE] = languageCode.trim()
        }
    }

    suspend fun setDefaultTask(task: String) {
        dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_TASK] = normalizeTask(task)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.USE_DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setUseAmoledDark(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.USE_AMOLED_DARK] = enabled
        }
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

    suspend fun setLiveTranscriptionEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.LIVE_TRANSCRIPTION_ENABLED] = enabled
        }
    }

    suspend fun setWhisperModelVariant(variant: WhisperModelVariant) {
        dataStore.edit { prefs ->
            prefs[Keys.WHISPER_MODEL_VARIANT] = variant.name
        }
    }

    suspend fun clearWhisperModelOverride() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.WHISPER_MODEL_VARIANT)
        }
    }

    suspend fun setCleanupLlmEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.CLEANUP_LLM_ENABLED] = enabled
        }
    }

    suspend fun setCleanupLlmModel(model: CleanupLlmModel) {
        dataStore.edit { prefs ->
            prefs[Keys.CLEANUP_LLM_MODEL] = model.name
        }
    }

    private object Keys {
        val IS_SETUP_COMPLETE = booleanPreferencesKey("is_setup_complete")
        val DEFAULT_LANGUAGE = stringPreferencesKey("default_language")
        val DEFAULT_TASK = stringPreferencesKey("default_task")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val USE_AMOLED_DARK = booleanPreferencesKey("use_amoled_dark")
        val AUDIO_CODEC = stringPreferencesKey("audio_codec")
        val AUDIO_BITRATE_KBPS = intPreferencesKey("audio_bitrate_kbps")
        val LIVE_TRANSCRIPTION_ENABLED = booleanPreferencesKey("live_transcription_enabled")
        val WHISPER_MODEL_VARIANT = stringPreferencesKey("whisper_model_variant")
        val CLEANUP_LLM_ENABLED = booleanPreferencesKey("cleanup_llm_enabled")
        val CLEANUP_LLM_MODEL = stringPreferencesKey("cleanup_llm_model")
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
