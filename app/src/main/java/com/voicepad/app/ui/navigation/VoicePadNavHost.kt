package com.voicepad.app.ui.navigation

import android.net.Uri
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.voicepad.app.di.AppContainer
import com.voicepad.app.ui.detail.DetailScreen
import com.voicepad.app.ui.detail.DetailViewModel
import com.voicepad.app.ui.library.LibraryScreen
import com.voicepad.app.ui.library.LibraryViewModel
import com.voicepad.app.ui.onboarding.OnboardingScreen
import com.voicepad.app.ui.onboarding.OnboardingViewModel
import com.voicepad.app.ui.recorder.RecorderScreen
import com.voicepad.app.ui.recorder.RecorderViewModel
import com.voicepad.app.ui.settings.SettingsScreen
import com.voicepad.app.ui.settings.SettingsViewModel

object Routes {
    const val ONBOARDING = "onboarding"
    const val LIBRARY = "library"
    const val RECORDER = "recorder"
    const val DETAIL_ARG_RECORDING_ID = "recordingId"
    const val DETAIL_PATTERN = "detail/{$DETAIL_ARG_RECORDING_ID}"
    const val SETTINGS = "settings"

    fun detail(recordingId: String): String = "detail/${Uri.encode(recordingId)}"
}

private const val TRANSITION_DURATION_MS = 280

@Composable
fun VoicePadNavHost(
    appContainer: AppContainer,
    startDestination: String,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val appContext = LocalContext.current.applicationContext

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
                    if (targetState.destination.route == Routes.RECORDER) {
                        fadeIn(animationSpec = tween(260, easing = FastOutSlowInEasing))
                    } else {
                        slideInHorizontally(
                            animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                            initialOffsetX = { fullWidth -> fullWidth / 5 },
                        ) + fadeIn(animationSpec = tween(220), initialAlpha = 0.72f)
                    }
                },
                exitTransition = {
                    if (targetState.destination.route == Routes.RECORDER) {
                        fadeOut(animationSpec = tween(240), targetAlpha = 0.85f)
                    } else {
                        scaleOut(
                            animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                            targetScale = 0.94f,
                        ) + fadeOut(animationSpec = tween(TRANSITION_DURATION_MS), targetAlpha = 0.72f)
                    }
                },
                popEnterTransition = {
                    if (initialState.destination.route == Routes.RECORDER) {
                        fadeIn(animationSpec = tween(220), initialAlpha = 0.85f)
                    } else {
                        scaleIn(
                            animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                            initialScale = 0.94f,
                        ) + fadeIn(animationSpec = tween(220), initialAlpha = 0.72f)
                    }
                },
                popExitTransition = {
                    if (initialState.destination.route == Routes.RECORDER) {
                        fadeOut(animationSpec = tween(260))
                    } else {
                        scaleOut(
                            animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                            targetScale = 0.90f,
                        ) + slideOutHorizontally(
                            animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing),
                            targetOffsetX = { fullWidth -> fullWidth / 4 },
                        ) + fadeOut(animationSpec = tween(240))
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
                        onMinimizeOrBack = {
                            navController.popBackStack()
                        },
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
                        onNavigateBack = {
                            navController.popBackStack()
                        },
                    )
                }

                composable(route = Routes.SETTINGS) {
                    val viewModel: SettingsViewModel = viewModel(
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
                        ),
                    )
                    SettingsScreen(
                        viewModel = viewModel,
                        onNavigateBack = {
                            navController.popBackStack()
                        },
                    )
                }
            }
        }
    }
}
