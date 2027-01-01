package com.voicepad.app.ui.navigation

import android.net.Uri
import androidx.activity.BackEventCompat
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import com.voicepad.app.ui.components.PredictiveBackPhysics
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.voicepad.app.audio.AudioImportEvent
import com.voicepad.app.di.AppContainer
import com.voicepad.app.ui.detail.DetailScreen
import com.voicepad.app.ui.detail.DetailViewModel
import com.voicepad.app.ui.library.LibraryScreen
import com.voicepad.app.ui.library.LibraryViewModel
import com.voicepad.app.ui.onboarding.OnboardingScreen
import com.voicepad.app.ui.onboarding.OnboardingViewModel
import com.voicepad.app.ui.recorder.RecorderScreen
import com.voicepad.app.ui.recorder.RecorderViewModel
import com.voicepad.app.ui.settings.AiVoiceSettingsScreen
import com.voicepad.app.ui.settings.AppearanceSettingsScreen
import com.voicepad.app.ui.settings.GroupsSettingsScreen
import com.voicepad.app.ui.settings.RecordingSettingsScreen
import com.voicepad.app.ui.settings.SettingsHubScreen
import com.voicepad.app.ui.settings.SettingsViewModel
import com.voicepad.app.ui.settings.SpeechModelsSettingsScreen
import com.voicepad.app.ui.settings.UpdatesAboutSettingsScreen
import com.voicepad.app.ui.theme.LocalReducedMotion
import com.voicepad.app.util.VoicePadNotifications.NotificationDestination

object Routes {
    const val ONBOARDING = "onboarding"
    const val LIBRARY = "library"
    const val RECORDER = "recorder"
    const val DETAIL_ARG_RECORDING_ID = "recordingId"
    const val DETAIL_PATTERN = "detail/{$DETAIL_ARG_RECORDING_ID}"
    const val SETTINGS = "settings"
    const val SETTINGS_HUB = "settings/hub"
    const val SETTINGS_APPEARANCE = "settings/appearance"
    const val SETTINGS_RECORDING = "settings/recording"
    const val SETTINGS_SPEECH = "settings/speech"
    const val SETTINGS_AI_VOICE = "settings/ai_voice"
    const val SETTINGS_GROUPS = "settings/groups"
    const val SETTINGS_UPDATES = "settings/updates"

    fun detail(recordingId: String): String = "detail/${Uri.encode(recordingId)}"
}

private const val TRANSITION_DURATION_MS = 280
private const val PREDICTIVE_BACK_DURATION_MS = 300

@Composable
private fun sharedSettingsViewModel(
    navController: NavController,
    entry: NavBackStackEntry,
    appContainer: AppContainer,
): SettingsViewModel {
    val parentEntry = remember(entry) {
        navController.getBackStackEntry(Routes.SETTINGS)
    }
    return viewModel(
        viewModelStoreOwner = parentEntry,
        factory = SettingsViewModel.factory(
            userPreferencesRepository = appContainer.userPreferencesRepository,
            modelManager = appContainer.modelManager,
            whisperEngine = appContainer.whisperEngine,
            recordingRepository = appContainer.recordingRepository,
            microphoneCapabilities = appContainer.microphoneCapabilities,
            onRefreshMicrophoneCapabilities = appContainer::refreshMicrophoneCapabilities,
            appUpdateManager = appContainer.appUpdateManager,
            speakerDiarizerEngine = appContainer.speakerDiarizerEngine,
            aiTitleEngine = appContainer.aiTitleEngine,
            audioEncoderCapabilities = appContainer.audioEncoderCapabilities,
        ),
    )
}

@Composable
fun VoicePadNavHost(
    appContainer: AppContainer,
    startDestination: String,
    modifier: Modifier = Modifier,
    pendingDestination: NotificationDestination? = null,
    onConsumePendingDestination: () -> Unit = {},
) {
    val navController = rememberNavController()
    val appContext = LocalContext.current.applicationContext
    val reducedMotion = LocalReducedMotion.current
    val safePopBack: () -> Unit = {
        if (navController.previousBackStackEntry != null) {
            navController.popBackStack()
        }
    }

    LaunchedEffect(appContainer.audioImportCoordinator, startDestination) {
        if (startDestination == Routes.ONBOARDING) return@LaunchedEffect
        appContainer.audioImportCoordinator.events.collect { event ->
            when (event) {
                is AudioImportEvent.OpenRecording -> {
                    navController.navigate(Routes.detail(event.recordingId)) {
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    LaunchedEffect(pendingDestination, startDestination) {
        val destination = pendingDestination ?: return@LaunchedEffect
        if (startDestination == Routes.ONBOARDING) return@LaunchedEffect
        onConsumePendingDestination()
        when (destination) {
            NotificationDestination.Recorder -> {
                navController.navigate(Routes.RECORDER) {
                    launchSingleTop = true
                }
            }
            is NotificationDestination.Detail -> {
                navController.navigate(Routes.detail(destination.recordingId)) {
                    launchSingleTop = true
                }
            }
            NotificationDestination.SettingsSpeech -> {
                val hasSettingsGraph = runCatching {
                    navController.getBackStackEntry(Routes.SETTINGS)
                }.isSuccess
                if (!hasSettingsGraph) {
                    navController.navigate(Routes.SETTINGS) {
                        launchSingleTop = true
                    }
                }
                navController.navigate(Routes.SETTINGS_SPEECH) {
                    launchSingleTop = true
                }
            }
        }
    }

    // Opaque themed Surface prevents any white/window flash between route frames.
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        SharedTransitionLayout {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                enterTransition = {
                    when {
                        reducedMotion -> EnterTransition.None
                        targetState.destination.route == Routes.RECORDER -> {
                            fadeIn(animationSpec = tween(260, easing = FastOutSlowInEasing))
                        }
                        else -> {
                            slideInHorizontally(
                                animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                                initialOffsetX = { fullWidth -> fullWidth / 5 },
                            ) + fadeIn(animationSpec = tween(220), initialAlpha = 0.72f)
                        }
                    }
                },
                exitTransition = {
                    when {
                        reducedMotion -> ExitTransition.None
                        targetState.destination.route == Routes.RECORDER -> {
                            fadeOut(animationSpec = tween(240), targetAlpha = 0.85f)
                        }
                        else -> {
                            scaleOut(
                                animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                                targetScale = 0.94f,
                            ) + fadeOut(animationSpec = tween(TRANSITION_DURATION_MS), targetAlpha = 0.72f)
                        }
                    }
                },
                popEnterTransition = {
                    when {
                        reducedMotion -> EnterTransition.None
                        initialState.destination.route == Routes.RECORDER -> {
                            fadeIn(animationSpec = tween(220), initialAlpha = 0.85f)
                        }
                        else -> {
                            scaleIn(
                                animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                                initialScale = 0.94f,
                            ) + fadeIn(animationSpec = tween(220), initialAlpha = 0.72f)
                        }
                    }
                },
                popExitTransition = {
                    when {
                        reducedMotion -> ExitTransition.None
                        initialState.destination.route == Routes.RECORDER -> {
                            fadeOut(animationSpec = tween(260))
                        }
                        else -> {
                            scaleOut(
                                animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                                targetScale = 0.90f,
                            ) + slideOutHorizontally(
                                animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                                targetOffsetX = { fullWidth -> fullWidth / 4 },
                            ) + fadeOut(animationSpec = tween(240))
                        }
                    }
                },
                predictivePopEnterTransition = { swipeEdge ->
                    when {
                        reducedMotion -> {
                            fadeIn(animationSpec = tween(150, easing = LinearEasing))
                        }
                        initialState.destination.route == Routes.RECORDER -> {
                            fadeIn(
                                animationSpec = tween(PREDICTIVE_BACK_DURATION_MS, easing = LinearEasing),
                                initialAlpha = 0.80f,
                            )
                        }
                        else -> {
                            val isRightEdge = swipeEdge == BackEventCompat.EDGE_RIGHT
                            scaleIn(
                                animationSpec = tween(PREDICTIVE_BACK_DURATION_MS, easing = LinearEasing),
                                initialScale = 0.94f,
                            ) + slideInHorizontally(
                                animationSpec = tween(PREDICTIVE_BACK_DURATION_MS, easing = LinearEasing),
                                initialOffsetX = { w -> if (isRightEdge) w / 14 else -(w / 14) },
                            ) + fadeIn(
                                animationSpec = tween(PREDICTIVE_BACK_DURATION_MS, easing = LinearEasing),
                                initialAlpha = 0.65f,
                            )
                        }
                    }
                },
                predictivePopExitTransition = { swipeEdge ->
                    when {
                        reducedMotion -> {
                            fadeOut(animationSpec = tween(150, easing = LinearEasing))
                        }
                        initialState.destination.route == Routes.RECORDER -> {
                            val isRightEdge = swipeEdge == BackEventCompat.EDGE_RIGHT
                            scaleOut(
                                animationSpec = tween(PREDICTIVE_BACK_DURATION_MS, easing = LinearEasing),
                                targetScale = 0.92f,
                                transformOrigin = TransformOrigin(if (isRightEdge) 0.25f else 0.75f, 0.80f),
                            ) + fadeOut(
                                animationSpec = tween(
                                    PREDICTIVE_BACK_DURATION_MS,
                                    easing = CubicBezierEasing(0.6f, 0f, 1f, 1f),
                                ),
                            )
                        }
                        else -> {
                            val isRightEdge = swipeEdge == BackEventCompat.EDGE_RIGHT
                            scaleOut(
                                animationSpec = tween(PREDICTIVE_BACK_DURATION_MS, easing = LinearEasing),
                                targetScale = 0.90f,
                                transformOrigin = TransformOrigin(
                                    PredictiveBackPhysics.oppositePivotX(swipeEdge),
                                    0.5f,
                                ),
                            ) + slideOutHorizontally(
                                animationSpec = tween(PREDICTIVE_BACK_DURATION_MS, easing = LinearEasing),
                                targetOffsetX = { w -> if (isRightEdge) -(w / 10) else (w / 10) },
                            ) + fadeOut(
                                animationSpec = tween(
                                    PREDICTIVE_BACK_DURATION_MS,
                                    easing = CubicBezierEasing(0.65f, 0f, 1f, 1f),
                                ),
                            )
                        }
                    }
                },
            ) {
                composable(route = Routes.ONBOARDING) {
                    val viewModel: OnboardingViewModel = viewModel(
                        factory = OnboardingViewModel.factory(
                            userPreferencesRepository = appContainer.userPreferencesRepository,
                            modelManager = appContainer.modelManager,
                            whisperEngine = appContainer.whisperEngine,
                            microphoneCapabilities = appContainer.microphoneCapabilities,
                            onRefreshMicrophoneCapabilities = appContainer::refreshMicrophoneCapabilities,
                            aiTitleEngine = appContainer.aiTitleEngine,
                        ),
                    )
                    OnboardingScreen(
                        viewModel = viewModel,
                        onOnboardingComplete = {
                            navController.navigate(Routes.LIBRARY) {
                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                    )
                }

                composable(route = Routes.LIBRARY) {
                    val viewModel: LibraryViewModel = viewModel(
                        factory = LibraryViewModel.factory(
                            recordingRepository = appContainer.recordingRepository,
                            recorderController = appContainer.recorderController,
                            recordingSaveCoordinator = appContainer.recordingSaveCoordinator,
                            audioImportCoordinator = appContainer.audioImportCoordinator,
                            userPreferencesRepository = appContainer.userPreferencesRepository,
                            microphoneCapabilities = appContainer.microphoneCapabilities,
                        ),
                    )
                    LibraryScreen(
                        viewModel = viewModel,
                        onExpandRecorder = {
                            navController.navigate(Routes.RECORDER) {
                                launchSingleTop = true
                            }
                        },
                        onOpenDetail = { recordingId ->
                            navController.navigate(Routes.detail(recordingId))
                        },
                        onOpenSettings = {
                            navController.navigate(Routes.SETTINGS) {
                                launchSingleTop = true
                            }
                        },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@composable,
                    )
                }

                composable(route = Routes.RECORDER) {
                    val viewModel: RecorderViewModel = viewModel(
                        factory = RecorderViewModel.factory(
                            recorderController = appContainer.recorderController,
                            recordingSaveCoordinator = appContainer.recordingSaveCoordinator,
                            userPreferencesRepository = appContainer.userPreferencesRepository,
                            microphoneCapabilities = appContainer.microphoneCapabilities,
                        ),
                    )
                    RecorderScreen(
                        viewModel = viewModel,
                        onMinimizeOrBack = safePopBack,
                        onSaved = { recordingId ->
                            navController.navigate(Routes.detail(recordingId)) {
                                popUpTo(Routes.RECORDER) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@composable,
                    )
                }

                composable(
                    route = Routes.DETAIL_PATTERN,
                    arguments = listOf(
                        navArgument(Routes.DETAIL_ARG_RECORDING_ID) {
                            type = NavType.StringType
                        },
                    ),
                ) { backStackEntry ->
                    val rawId = backStackEntry.arguments
                        ?.getString(Routes.DETAIL_ARG_RECORDING_ID)
                        .orEmpty()
                    val recordingId = Uri.decode(rawId)
                    val viewModel: DetailViewModel = viewModel(
                        factory = DetailViewModel.factory(
                            recordingId = recordingId,
                            appContext = appContext,
                            recordingRepository = appContainer.recordingRepository,
                            playbackController = appContainer.playbackController,
                        ),
                    )
                    DetailScreen(
                        viewModel = viewModel,
                        onNavigateBack = safePopBack,
                    )
                }

                navigation(
                    startDestination = Routes.SETTINGS_HUB,
                    route = Routes.SETTINGS,
                ) {
                    composable(route = Routes.SETTINGS_HUB) { entry ->
                        val viewModel = sharedSettingsViewModel(navController, entry, appContainer)
                        SettingsHubScreen(
                            viewModel = viewModel,
                            onNavigateBack = safePopBack,
                            onOpenAppearance = { navController.navigate(Routes.SETTINGS_APPEARANCE) },
                            onOpenRecording = { navController.navigate(Routes.SETTINGS_RECORDING) },
                            onOpenGroups = { navController.navigate(Routes.SETTINGS_GROUPS) },
                            onOpenSpeech = { navController.navigate(Routes.SETTINGS_SPEECH) },
                            onOpenAiVoice = { navController.navigate(Routes.SETTINGS_AI_VOICE) },
                            onOpenUpdates = { navController.navigate(Routes.SETTINGS_UPDATES) },
                        )
                    }

                    composable(route = Routes.SETTINGS_APPEARANCE) { entry ->
                        val viewModel = sharedSettingsViewModel(navController, entry, appContainer)
                        AppearanceSettingsScreen(
                            viewModel = viewModel,
                            onNavigateBack = safePopBack,
                        )
                    }

                    composable(route = Routes.SETTINGS_RECORDING) { entry ->
                        val viewModel = sharedSettingsViewModel(navController, entry, appContainer)
                        RecordingSettingsScreen(
                            viewModel = viewModel,
                            onNavigateBack = safePopBack,
                        )
                    }

                    composable(route = Routes.SETTINGS_SPEECH) { entry ->
                        val viewModel = sharedSettingsViewModel(navController, entry, appContainer)
                        SpeechModelsSettingsScreen(
                            viewModel = viewModel,
                            onNavigateBack = safePopBack,
                        )
                    }

                    composable(route = Routes.SETTINGS_AI_VOICE) { entry ->
                        val viewModel = sharedSettingsViewModel(navController, entry, appContainer)
                        AiVoiceSettingsScreen(
                            viewModel = viewModel,
                            onNavigateBack = safePopBack,
                        )
                    }

                    composable(route = Routes.SETTINGS_GROUPS) { entry ->
                        val viewModel = sharedSettingsViewModel(navController, entry, appContainer)
                        GroupsSettingsScreen(
                            viewModel = viewModel,
                            onNavigateBack = safePopBack,
                        )
                    }

                    composable(route = Routes.SETTINGS_UPDATES) { entry ->
                        val viewModel = sharedSettingsViewModel(navController, entry, appContainer)
                        UpdatesAboutSettingsScreen(
                            viewModel = viewModel,
                            onNavigateBack = safePopBack,
                        )
                    }
                }
            }
        }
    }
}
