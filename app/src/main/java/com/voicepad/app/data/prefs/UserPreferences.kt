package com.voicepad.app.data.prefs

data class UserPreferences(
    val isSetupComplete: Boolean = false,
    val defaultLanguage: String = "",
    val defaultTask: String = "transcribe",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = true,
)
