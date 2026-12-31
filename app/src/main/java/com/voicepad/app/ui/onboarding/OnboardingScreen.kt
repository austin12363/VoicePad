package com.voicepad.app.ui.onboarding

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.ui.components.ExpressiveStepIndicator
import com.voicepad.app.ui.components.rememberVoicePadHaptics
import com.voicepad.app.ui.theme.LocalReducedMotion
import kotlinx.coroutines.CancellationException

@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onOnboardingComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = rememberVoicePadHaptics()
    val reducedMotion = LocalReducedMotion.current
    val activity = remember(context) { context.findActivity() }
    var hasRequestedMic by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var backProgress by remember { mutableFloatStateOf(0f) }

    val refreshPermissions = remember(context, activity, viewModel) {
        {
            val micGranted = context.isPermissionGranted(Manifest.permission.RECORD_AUDIO)
            val micPermanentlyDenied = if (!micGranted && hasRequestedMic && activity != null) {
                !ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.RECORD_AUDIO,
                )
            } else {
                false
            }
            viewModel.updateMicPermission(
                granted = micGranted,
                permanentlyDenied = micPermanentlyDenied,
            )

            val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.isPermissionGranted(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                true
            }
            viewModel.updateNotificationPermission(notifGranted)
        }
    }

    LaunchedEffect(Unit) {
        refreshPermissions()
        val micGranted = context.isPermissionGranted(Manifest.permission.RECORD_AUDIO)
        viewModel.jumpToModelsIfNeeded(micGranted = micGranted)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshPermissions()
        viewModel.refreshMicrophoneCapabilities()
    }

    PredictiveBackHandler(enabled = uiState.currentStep > OnboardingViewModel.FIRST_STEP) { events ->
        try {
            events.collect { event ->
                backProgress = if (reducedMotion) 0f else event.progress
            }
            backProgress = 0f
            viewModel.goBack()
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }

    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .graphicsLayer {
                    val scale = 1f - (backProgress * 0.04f)
                    scaleX = scale
                    scaleY = scale
                    translationX = backProgress * 48f
                },
        ) {
            OnboardingHeader(
                currentStep = uiState.currentStep,
                totalSteps = OnboardingViewModel.TOTAL_STEPS,
                onBack = {
                    haptics.tap()
                    viewModel.goBack()
                },
            )

            AnimatedContent(
                targetState = uiState.currentStep,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        val forward = uiState.movingForward
                        val enterOffset: (Int) -> Int = { width -> if (forward) width / 4 else -width / 4 }
                        val exitOffset: (Int) -> Int = { width -> if (forward) -width / 5 else width / 5 }
                        (slideInHorizontally(spatialSpec, enterOffset) + fadeIn(effectsSpec)) togetherWith
                            (slideOutHorizontally(spatialSpec, exitOffset) + fadeOut(effectsSpec))
                    }
                },
                label = "onboarding_step_transition",
            ) { step ->
                when (step) {
                    OnboardingViewModel.STEP_WELCOME -> WelcomeStep(
                        onGetStarted = viewModel::goNext,
                    )

                    OnboardingViewModel.STEP_PERMISSIONS -> PermissionsAndHardwareStep(
                        isMicGranted = uiState.isMicGranted,
                        isNotificationGranted = uiState.isNotificationGranted,
                        micPermanentlyDenied = uiState.micPermanentlyDenied,
                        deviceCapabilities = uiState.deviceCapabilities,
                        microphoneCapabilities = uiState.microphoneCapabilities,
                        stereoEnabled = uiState.stereoEnabled,
                        onMicPermissionResult = {
                            hasRequestedMic = true
                            refreshPermissions()
                            viewModel.refreshMicrophoneCapabilities()
                        },
                        onNotificationPermissionResult = {
                            refreshPermissions()
                        },
                        onMicRequested = { hasRequestedMic = true },
                        onOpenAppSettings = { context.openAppSettings() },
                        onRefreshMics = viewModel::refreshMicrophoneCapabilities,
                        onToggleStereo = viewModel::setStereoEnabled,
                        onContinue = viewModel::goNext,
                    )

                    OnboardingViewModel.STEP_MODEL_LANGUAGE -> SpeechEngineAndLanguageStep(
                        selectedModelVariant = uiState.selectedModelVariant,
                        deviceCapabilities = uiState.deviceCapabilities,
                        selectedLanguage = uiState.defaultLanguage,
                        selectedTask = uiState.defaultTask,
                        downloadState = uiState.downloadState,
                        isModelReady = uiState.isModelReady,
                        useAiTitleGenerator = uiState.useAiTitleGenerator,
                        aiTitleModelState = uiState.aiTitleModelState,
                        onSelectVariant = viewModel::selectModelVariant,
                        onSelectLanguageAndTask = viewModel::selectLanguageAndTask,
                        onSelectInstantTitles = viewModel::selectInstantTitles,
                        onSelectAiTitles = viewModel::selectAiTitles,
                        onDownloadAiTitleModel = viewModel::downloadAiTitleModel,
                        onCancelAiTitleDownload = viewModel::cancelAiTitleDownload,
                        onRetryOrStart = { viewModel.startOrRetryDownload(forceRedownload = false) },
                        onCancel = viewModel::cancelDownload,
                        onContinue = viewModel::goNext,
                    )

                    else -> ReadyStep(
                        selfCheckState = uiState.selfCheckState,
                        selectedModelVariant = uiState.selectedModelVariant,
                        selectedLanguage = uiState.defaultLanguage,
                        selectedTask = uiState.defaultTask,
                        stereoEnabled = uiState.stereoEnabled,
                        deviceCapabilities = uiState.deviceCapabilities,
                        useAiTitleGenerator = uiState.useAiTitleGenerator,
                        aiTitleModelState = uiState.aiTitleModelState,
                        onRetry = viewModel::runSelfCheck,
                        onFinish = { viewModel.completeOnboarding(onOnboardingComplete) },
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingHeader(
    currentStep: Int,
    totalSteps: Int,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (currentStep > 0) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        } else {
            Spacer(modifier = Modifier.size(48.dp))
        }

        ExpressiveStepIndicator(
            currentStep = currentStep,
            totalSteps = totalSteps,
            modifier = Modifier.weight(1f),
        )

        Text(
            text = "Step ${currentStep + 1} of $totalSteps",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(end = 10.dp),
        )
    }
}

private fun Context.isPermissionGranted(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun Context.openAppSettings() {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    startActivity(intent)
}
