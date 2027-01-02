package com.voicepad.app

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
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
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.audio.AudioImportCoordinator
import com.voicepad.app.data.prefs.ThemeMode
import com.voicepad.app.ui.navigation.Routes
import com.voicepad.app.ui.navigation.VoicePadNavHost
import com.voicepad.app.ui.theme.VoicePadTheme
import com.voicepad.app.util.VoicePadNotifications
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    @Volatile
    private var isInitialPrefsReady = false

    private val pendingNotificationDestination =
        MutableStateFlow<VoicePadNotifications.NotificationDestination?>(null)
    private val pendingSharedAudioUris = MutableStateFlow<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            pendingNotificationDestination.value = VoicePadNotifications.parseDestination(intent)
            val sharedUris = AudioImportCoordinator.extractSharedAudioUris(intent)
            if (sharedUris.isNotEmpty()) {
                pendingSharedAudioUris.value = sharedUris
            }
        }

        splashScreen.setKeepOnScreenCondition { !isInitialPrefsReady }
        splashScreen.setOnExitAnimationListener { splashViewProvider ->
            runCatching {
                splashViewProvider.view
                    .animate()
                    .alpha(0f)
                    .scaleX(1.04f)
                    .scaleY(1.04f)
                    .setDuration(220L)
                    .withEndAction { splashViewProvider.remove() }
                    .start()
            }.onFailure {
                splashViewProvider.remove()
            }
        }

        enableEdgeToEdge()

        val appContainer = (application as VoicePadApplication).appContainer

        setContent {
            val prefs by appContainer.userPreferencesRepository.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = null)
            val pendingDestination by pendingNotificationDestination.collectAsStateWithLifecycle()
            val sharedUris by pendingSharedAudioUris.collectAsStateWithLifecycle()

            val loadedPrefs = prefs
            if (loadedPrefs != null && !isInitialPrefsReady) {
                isInitialPrefsReady = true
            }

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
                reduceTransparency = loadedPrefs?.reduceTransparency ?: false,
            ) {
                val surfaceColor = MaterialTheme.colorScheme.surface
                SideEffect {
                    // Sync native window background with active Compose surface (incl. AMOLED #000000)
                    // so route transitions and system gestures never expose a white window flash.
                    window.decorView.setBackgroundColor(surfaceColor.toArgb())
                }

                if (loadedPrefs == null) {
                    // Hold an opaque themed surface until the first DataStore snapshot arrives.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(surfaceColor),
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

                    LaunchedEffect(sharedUris, startDestination) {
                        if (sharedUris.isEmpty()) return@LaunchedEffect
                        pendingSharedAudioUris.value = emptyList()
                        if (startDestination == Routes.ONBOARDING) {
                            Toast.makeText(
                                this@MainActivity,
                                "Finish VoicePad setup to import and transcribe audio.",
                                Toast.LENGTH_LONG,
                            ).show()
                        } else {
                            appContainer.audioImportCoordinator.importAudioUris(
                                uris = sharedUris,
                                targetGroupId = null,
                                languageCode = loadedPrefs.defaultLanguage,
                                task = loadedPrefs.defaultTask,
                                openDetailOnSingleSuccess = true,
                            )
                        }
                    }

                    VoicePadNavHost(
                        appContainer = appContainer,
                        startDestination = startDestination,
                        pendingDestination = pendingDestination,
                        onConsumePendingDestination = {
                            pendingNotificationDestination.value = null
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        VoicePadNotifications.parseDestination(intent)?.let { destination ->
            pendingNotificationDestination.value = destination
        }
        val sharedUris = AudioImportCoordinator.extractSharedAudioUris(intent)
        if (sharedUris.isNotEmpty()) {
            pendingSharedAudioUris.value = sharedUris
        }
    }
}
