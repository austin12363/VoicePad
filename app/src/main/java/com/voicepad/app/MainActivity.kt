package com.voicepad.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.data.prefs.ThemeMode
import com.voicepad.app.ui.navigation.Routes
import com.voicepad.app.ui.navigation.VoicePadNavHost
import com.voicepad.app.ui.theme.VoicePadTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as VoicePadApplication).appContainer

        setContent {
            val prefs by appContainer.userPreferencesRepository.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = null)

            val loadedPrefs = prefs
            val isDarkTheme = when (loadedPrefs?.themeMode ?: ThemeMode.SYSTEM) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            SideEffect {
                val barStyle = if (isDarkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }

            VoicePadTheme(
                themeMode = loadedPrefs?.themeMode ?: ThemeMode.SYSTEM,
                useDynamicColor = loadedPrefs?.useDynamicColor ?: true,
                useAmoledDark = loadedPrefs?.useAmoledDark ?: false,
            ) {
                if (loadedPrefs == null) {
                    // Hold a clean surface frame until the first DataStore snapshot arrives
                    // so returning users never see Onboarding flash.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface),
                    )
                } else {
                    LaunchedEffect(loadedPrefs.whisperModelVariantOverride) {
                        val resolved = loadedPrefs.resolvedWhisperVariant(
                            appContainer.deviceCapabilities,
                        )
                        appContainer.modelManager.setActiveVariant(resolved)
                    }

                    // Lock the initial route once resolved so deleting models in Settings
                    // doesn't unexpectedly tear down the active backstack mid-session.
                    val startDestination = remember {
                        val resolved = loadedPrefs.resolvedWhisperVariant(
                            appContainer.deviceCapabilities,
                        )
                        appContainer.modelManager.setActiveVariant(resolved)
                        val modelsPresent = appContainer.modelManager.areModelsPresent(resolved)
                        if (loadedPrefs.isSetupComplete && modelsPresent) {
                            Routes.LIBRARY
                        } else {
                            Routes.ONBOARDING
                        }
                    }

                    VoicePadNavHost(
                        appContainer = appContainer,
                        startDestination = startDestination,
                    )
                }
            }
        }
    }
}
