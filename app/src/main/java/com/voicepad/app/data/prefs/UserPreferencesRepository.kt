package com.voicepad.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
            UserPreferences(
                isSetupComplete = prefs[Keys.IS_SETUP_COMPLETE] ?: false,
                defaultLanguage = prefs[Keys.DEFAULT_LANGUAGE] ?: "",
                defaultTask = normalizeTask(prefs[Keys.DEFAULT_TASK]),
                themeMode = themeMode,
                useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: true,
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

    private object Keys {
        val IS_SETUP_COMPLETE = booleanPreferencesKey("is_setup_complete")
        val DEFAULT_LANGUAGE = stringPreferencesKey("default_language")
        val DEFAULT_TASK = stringPreferencesKey("default_task")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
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
