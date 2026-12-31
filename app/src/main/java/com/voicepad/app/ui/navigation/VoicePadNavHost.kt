package com.voicepad.app.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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

private const val TRANSITION_DURATION_MS = 300

@Composable
fun VoicePadNavHost(
    appContainer: AppContainer,
    startDestination: String,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val appContext = LocalContext.current.applicationContext

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(TRANSITION_DURATION_MS),
                initialOffset = { fullWidth -> fullWidth / 4 },
            ) + fadeIn(animationSpec = tween(TRANSITION_DURATION_MS))
        },
        exitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(TRANSITION_DURATION_MS),
                targetOffset = { fullWidth -> fullWidth / 6 },
            ) + fadeOut(animationSpec = tween(TRANSITION_DURATION_MS / 2))
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(TRANSITION_DURATION_MS),
                initialOffset = { fullWidth -> fullWidth / 6 },
            ) + fadeIn(animationSpec = tween(TRANSITION_DURATION_MS))
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(TRANSITION_DURATION_MS),
                targetOffset = { fullWidth -> fullWidth / 4 },
            ) + fadeOut(animationSpec = tween(TRANSITION_DURATION_MS / 2))
        },
    ) {
        composable(route = Routes.ONBOARDING) {
            val viewModel: OnboardingViewModel = viewModel(
                factory = OnboardingViewModel.factory(
                    appContainer.userPreferencesRepository,
                    appContainer.modelManager,
                    appContainer.whisperEngine,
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
            )
        }

        composable(route = Routes.RECORDER) {
            val viewModel: RecorderViewModel = viewModel(
                factory = RecorderViewModel.factory(
                    recorderController = appContainer.recorderController,
                    recordingSaveCoordinator = appContainer.recordingSaveCoordinator,
                    userPreferencesRepository = appContainer.userPreferencesRepository,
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
