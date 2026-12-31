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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicepad.app.data.prefs.UserPreferencesRepository
import com.voicepad.app.model.DeviceCapabilities
import com.voicepad.app.model.DeviceTier
import com.voicepad.app.model.ModelDownloadState
import com.voicepad.app.model.ModelHeadroomStatus
import com.voicepad.app.model.WhisperLanguages
import com.voicepad.app.model.WhisperModelVariant
import com.voicepad.app.ui.components.ExpressiveStepIndicator
import com.voicepad.app.ui.components.LanguageBadge
import com.voicepad.app.ui.components.LanguageSelectorBottomSheet
import com.voicepad.app.ui.theme.VoicePadTabularStyles
import com.voicepad.app.util.formatFileSize
import com.voicepad.app.util.formatMbProgress

@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onOnboardingComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var hasRequestedMic by rememberSaveable { mutableStateOf(false) }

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
    }

    BackHandler(enabled = uiState.currentStep > OnboardingViewModel.FIRST_STEP) {
        viewModel.goBack()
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
                .padding(innerPadding),
        ) {
            OnboardingHeader(
                currentStep = uiState.currentStep,
                totalSteps = OnboardingViewModel.TOTAL_STEPS,
                onBack = viewModel::goBack,
            )

            AnimatedContent(
                targetState = uiState.currentStep,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                transitionSpec = {
                    val forward = uiState.movingForward
                    val enterOffset: (Int) -> Int = { width -> if (forward) width / 4 else -width / 4 }
                    val exitOffset: (Int) -> Int = { width -> if (forward) -width / 5 else width / 5 }
                    (slideInHorizontally(spatialSpec, enterOffset) + fadeIn(effectsSpec)) togetherWith
                        (slideOutHorizontally(spatialSpec, exitOffset) + fadeOut(effectsSpec))
                },
                label = "onboarding_step_transition",
            ) { step ->
                when (step) {
                    OnboardingViewModel.STEP_WELCOME -> WelcomeStep(
                        onGetStarted = viewModel::goNext,
                    )

                    OnboardingViewModel.STEP_PERMISSIONS -> PermissionsStep(
                        isMicGranted = uiState.isMicGranted,
                        isNotificationGranted = uiState.isNotificationGranted,
                        micPermanentlyDenied = uiState.micPermanentlyDenied,
                        onMicPermissionResult = {
                            hasRequestedMic = true
                            refreshPermissions()
                        },
                        onNotificationPermissionResult = {
                            refreshPermissions()
                        },
                        onMicRequested = { hasRequestedMic = true },
                        onOpenAppSettings = { context.openAppSettings() },
                        onContinue = viewModel::goNext,
                    )

                    OnboardingViewModel.STEP_LANGUAGE -> LanguageStep(
                        selectedLanguage = uiState.defaultLanguage,
                        selectedTask = uiState.defaultTask,
                        onSelectLanguageAndTask = viewModel::selectLanguageAndTask,
                        onContinue = viewModel::goNext,
                    )

                    OnboardingViewModel.STEP_MODEL_DOWNLOAD -> ModelDownloadStep(
                        selectedModelVariant = uiState.selectedModelVariant,
                        deviceCapabilities = uiState.deviceCapabilities,
                        downloadState = uiState.downloadState,
                        isModelReady = uiState.isModelReady,
                        onSelectVariant = viewModel::selectModelVariant,
                        onRetryOrStart = { viewModel.startOrRetryDownload(forceRedownload = false) },
                        onCancel = viewModel::cancelDownload,
                        onContinue = viewModel::goNext,
                    )

                    else -> SelfCheckStep(
                        selfCheckState = uiState.selfCheckState,
                        selectedModelVariant = uiState.selectedModelVariant,
                        selectedLanguage = uiState.defaultLanguage,
                        selectedTask = uiState.defaultTask,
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (currentStep > 0) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        } else {
            Spacer(modifier = Modifier.size(40.dp))
        }

        ExpressiveStepIndicator(
            currentStep = currentStep,
            totalSteps = totalSteps,
            modifier = Modifier.weight(1f),
        )

        Text(
            text = "STEP ${currentStep + 1} / $totalSteps",
            style = VoicePadTabularStyles.monoBadge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(end = 8.dp),
        )
    }
}

@Composable
private fun WelcomeStep(
    onGetStarted: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            StudioBrandGlyph(modifier = Modifier.size(72.dp))

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "VoicePad",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Private voice notes that transcribe right on your device. Zero accounts, zero cloud uploads after setup.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(36.dp))

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            PrivacyCalloutRow(
                icon = Icons.Rounded.CloudOff,
                title = "100% offline transcription",
                description = "Your voice and transcripts never leave this phone after the model downloads.",
            )
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            PrivacyCalloutRow(
                icon = Icons.Rounded.Storage,
                title = "Compact Opus storage",
                description = "Saves voice memos as crisp .ogg audio so minutes occupy only kilobytes.",
            )
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            PrivacyCalloutRow(
                icon = Icons.Rounded.Translate,
                title = "Adaptive Whisper + AI cleanup",
                description = "Auto-tunes Whisper Base, Small, or Large-v3-Turbo for your RAM with optional Taglish cleanup.",
            )
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            Spacer(modifier = Modifier.height(24.dp))
        }

        PrimaryPillButton(
            label = "Get Started",
            onClick = onGetStarted,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
        )
    }
}

@Composable
private fun StudioBrandGlyph(
    modifier: Modifier = Modifier,
) {
    val containerColor = MaterialTheme.colorScheme.primaryContainer
    val barColor = MaterialTheme.colorScheme.primary
    val accentColor = MaterialTheme.colorScheme.onPrimaryContainer

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
        ) {
            val fractions = floatArrayOf(0.36f, 0.72f, 1.0f, 0.62f, 0.30f)
            val count = fractions.size
            val gap = size.width * 0.09f
            val barWidth = (size.width - gap * (count - 1)) / count
            val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

            fractions.forEachIndexed { index, fraction ->
                val barHeight = size.height * fraction
                val x = index * (barWidth + gap)
                val y = (size.height - barHeight) / 2f
                drawRoundRect(
                    color = if (index == 2) barColor else accentColor.copy(alpha = 0.78f),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = radius,
                )
            }
        }
    }
}

@Composable
private fun PrivacyCalloutRow(
    icon: ImageVector,
    title: String,
    description: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PermissionsStep(
    isMicGranted: Boolean,
    isNotificationGranted: Boolean,
    micPermanentlyDenied: Boolean,
    onMicPermissionResult: () -> Unit,
    onNotificationPermissionResult: () -> Unit,
    onMicRequested: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onContinue: () -> Unit,
) {
    val supportsPostNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val multipleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        if (results.containsKey(Manifest.permission.RECORD_AUDIO)) {
            onMicPermissionResult()
        } else {
            onNotificationPermissionResult()
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        onMicPermissionResult()
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        onNotificationPermissionResult()
    }

    val requestMissing = {
        val missing = buildList {
            if (!isMicGranted) {
                onMicRequested()
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (supportsPostNotifications && !isNotificationGranted) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        when (missing.size) {
            0 -> Unit
            1 -> if (missing.first() == Manifest.permission.RECORD_AUDIO) {
                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            else -> multipleLauncher.launch(missing.toTypedArray())
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Permissions",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "VoicePad needs microphone access to capture audio locally. Notifications keep recording and transcription controls reachable in the background.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(28.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PermissionItemRow(
                        icon = Icons.Rounded.Mic,
                        title = "Microphone",
                        badgeLabel = "REQUIRED",
                        description = "Capture voice notes to compact on-device .ogg files.",
                        isGranted = isMicGranted,
                        onAction = {
                            if (micPermanentlyDenied) {
                                onOpenAppSettings()
                            } else {
                                onMicRequested()
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        actionLabel = if (micPermanentlyDenied) "Settings" else "Allow",
                    )

                    if (supportsPostNotifications) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        PermissionItemRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Notifications",
                            badgeLabel = "OPTIONAL",
                            description = "Show pause/stop controls during background recording and model downloads.",
                            isGranted = isNotificationGranted,
                            onAction = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            actionLabel = "Allow",
                        )
                    }
                }
            }

            if (micPermanentlyDenied && !isMicGranted) {
                Spacer(modifier = Modifier.height(20.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Microphone access is turned off",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                        Text(
                            text = "Open App Settings, enable Microphone permission, and return here to continue.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        OutlinedButton(
                            onClick = onOpenAppSettings,
                            shape = CircleShape,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.45f),
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Open App Settings")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!isMicGranted) {
                if (micPermanentlyDenied) {
                    PrimaryPillButton(
                        label = "Open App Settings",
                        onClick = onOpenAppSettings,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    PrimaryPillButton(
                        label = if (supportsPostNotifications && !isNotificationGranted) {
                            "Grant Permissions"
                        } else {
                            "Allow Microphone"
                        },
                        onClick = requestMissing,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                PrimaryPillButton(
                    label = "Continue",
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun PermissionItemRow(
    icon: ImageVector,
    title: String,
    badgeLabel: String,
    description: String,
    isGranted: Boolean,
    onAction: () -> Unit,
    actionLabel: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (isGranted) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isGranted) Icons.Rounded.Check else icon,
                contentDescription = null,
                tint = if (isGranted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = badgeLabel,
                        style = VoicePadTabularStyles.monoBadge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (isGranted) {
                Text(
                    text = "Granted",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                OutlinedButton(
                    onClick = onAction,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}

@Composable
private fun LanguageStep(
    selectedLanguage: String,
    selectedTask: String,
    onSelectLanguageAndTask: (languageCode: String, task: String) -> Unit,
    onContinue: () -> Unit,
) {
    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }
    val normalizedCode = selectedLanguage.trim().lowercase()
    val pinnedLanguages = remember { WhisperLanguages.PINNED_LANGUAGES }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Default language",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Choose how Whisper should transcribe new recordings. You can change this anytime in Settings or per recording.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "QUICK SELECT",
                style = VoicePadTabularStyles.monoBadge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pinnedLanguages.forEach { language ->
                    val isSelected = language.code.lowercase() == normalizedCode
                    val label = when {
                        language.code.isEmpty() -> language.displayName
                        language.code.contains(',') -> language.displayName
                        else -> "${language.displayName} (${language.code})"
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectLanguageAndTask(language.code, selectedTask) },
                        shape = CircleShape,
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            borderWidth = 1.dp,
                            selectedBorderWidth = 1.dp,
                        ),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showLanguageSheet = true }
                    .padding(vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LanguageBadge(languageCode = selectedLanguage)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = WhisperLanguages.displayNameFor(selectedLanguage),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Browse all 99+ Whisper languages",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Choose language",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "DEFAULT TASK",
                style = VoicePadTabularStyles.monoBadge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ONBOARDING_TASK_OPTIONS.forEachIndexed { index, (taskValue, label) ->
                    val selected = selectedTask == taskValue
                    SegmentedButton(
                        selected = selected,
                        onClick = { onSelectLanguageAndTask(selectedLanguage, taskValue) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ONBOARDING_TASK_OPTIONS.size,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            activeBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        icon = {},
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (selectedTask == UserPreferencesRepository.TASK_TRANSLATE) {
                    "Spoken audio in any supported language will be translated into English text."
                } else {
                    "Keeps transcripts in the same language as your recording, including mixed Taglish."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(24.dp))
        }

        PrimaryPillButton(
            label = "Continue",
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
        )
    }

    if (showLanguageSheet) {
        LanguageSelectorBottomSheet(
            selectedLanguageCode = selectedLanguage,
            selectedTask = selectedTask,
            onSelect = { code, task ->
                onSelectLanguageAndTask(code, task)
                showLanguageSheet = false
            },
            onDismiss = { showLanguageSheet = false },
            showTaskToggle = true,
        )
    }
}

@Composable
private fun ModelDownloadStep(
    selectedModelVariant: WhisperModelVariant,
    deviceCapabilities: DeviceCapabilities?,
    downloadState: ModelDownloadState,
    isModelReady: Boolean,
    onSelectVariant: (WhisperModelVariant) -> Unit,
    onRetryOrStart: () -> Unit,
    onCancel: () -> Unit,
    onContinue: () -> Unit,
) {
    val isDownloadingOrVerifying =
        downloadState is ModelDownloadState.Downloading || downloadState is ModelDownloadState.Verifying

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Offline AI model",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "VoicePad auto-recommends a Whisper tier for your hardware. You can override it anytime with SHA-256 verified offline downloads.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(18.dp))

            if (deviceCapabilities != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Memory,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = deviceCapabilities.tier.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = when (deviceCapabilities.tier) {
                                    DeviceTier.ULTRA_FLAGSHIP -> MaterialTheme.colorScheme.primaryContainer
                                    DeviceTier.MID_RANGE -> MaterialTheme.colorScheme.secondaryContainer
                                    DeviceTier.ENTRY_LOW_RAM -> MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                shadowElevation = 0.dp,
                                tonalElevation = 0.dp,
                            ) {
                                Text(
                                    text = deviceCapabilities.tier.badgeLabel,
                                    style = VoicePadTabularStyles.monoBadge,
                                    color = when (deviceCapabilities.tier) {
                                        DeviceTier.ULTRA_FLAGSHIP -> MaterialTheme.colorScheme.onPrimaryContainer
                                        DeviceTier.MID_RANGE -> MaterialTheme.colorScheme.onSecondaryContainer
                                        DeviceTier.ENTRY_LOW_RAM -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Text(
                            text = deviceCapabilities.formattedSummary(),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (deviceCapabilities.isCleanupLlmSupported) {
                            Text(
                                text = "Optional Stage 2 AI Cleanup (Wispr-style Taglish formatting) can be managed in Settings after setup.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            Text(
                text = "CHOOSE ASR MODEL",
                style = VoicePadTabularStyles.monoBadge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WhisperModelVariant.entries.forEach { variant ->
                    val headroom = deviceCapabilities?.headroomFor(variant) ?: ModelHeadroomStatus.SAFE
                    val warning = deviceCapabilities?.warningMessageFor(variant)
                    val isSelected = selectedModelVariant == variant
                    OnboardingModelChoiceCard(
                        variant = variant,
                        headroom = headroom,
                        warningMessage = warning,
                        isSelected = isSelected,
                        enabled = !isDownloadingOrVerifying,
                        onClick = { onSelectVariant(variant) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = selectedModelVariant.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                        ) {
                            Text(
                                text = formatFileSize(selectedModelVariant.totalBytes),
                                style = VoicePadTabularStyles.monoBadge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )

                    selectedModelVariant.requiredFiles.forEachIndexed { index, spec ->
                        val isCurrentFile = when (downloadState) {
                            is ModelDownloadState.Downloading -> downloadState.currentFileName == spec.fileName
                            is ModelDownloadState.Verifying -> downloadState.currentFileName == spec.fileName
                            else -> false
                        }
                        val isCompletedFile = isModelReady || (
                            downloadState is ModelDownloadState.Downloading &&
                                downloadState.variant == selectedModelVariant &&
                                index < downloadState.currentFileIndex
                            )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (isCompletedFile) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Downloaded",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else if (isCurrentFile) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Downloading",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 5.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.outlineVariant),
                                )
                            }

                            Text(
                                text = spec.fileName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isCurrentFile) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )

                            Text(
                                text = formatFileSize(spec.expectedBytes),
                                style = VoicePadTabularStyles.scrubberTime,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }

                        if (index < selectedModelVariant.requiredFiles.lastIndex) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            when {
                downloadState is ModelDownloadState.Downloading -> {
                    val safeTotal = downloadState.totalBytes.coerceAtLeast(1L)
                    val fraction = (downloadState.downloadedBytes.toFloat() / safeTotal.toFloat())
                        .coerceIn(0f, 1f)
                    val percent = (fraction * 100f).toInt().coerceIn(0, 100)
                    val displayIndex = (downloadState.currentFileIndex + 1)
                        .coerceIn(1, downloadState.totalFiles.coerceAtLeast(1))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatMbProgress(
                                downloadedBytes = downloadState.downloadedBytes,
                                totalBytes = downloadState.totalBytes,
                            ),
                            style = VoicePadTabularStyles.counterLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                        ) {
                            Text(
                                text = "$percent%",
                                style = VoicePadTabularStyles.monoBadge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    LinearWavyProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "File $displayIndex of ${downloadState.totalFiles} · ${downloadState.currentFileName}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (downloadState.usingFallback) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Using Hugging Face mirror for this download.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(onClick = onCancel) {
                        Text(text = "Cancel download")
                    }
                }

                downloadState is ModelDownloadState.Verifying -> {
                    Text(
                        text = "Verifying checksum",
                        style = VoicePadTabularStyles.counterLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    LinearWavyProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Checking SHA-256 · ${downloadState.currentFileName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                isModelReady -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Ready",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Model ready on device",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${formatFileSize(selectedModelVariant.totalBytes)} downloaded and verified.",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                downloadState is ModelDownloadState.Error -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Download paused",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                            Text(
                                text = downloadState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Button(
                                onClick = onRetryOrStart,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = "Retry Download")
                            }
                        }
                    }
                }

                else -> {
                    Text(
                        text = "Ready to download ${formatFileSize(selectedModelVariant.totalBytes)} over Wi-Fi or mobile data. Progress resumes safely if interrupted.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onRetryOrStart,
                        shape = CircleShape,
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 0.dp,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Download ${selectedModelVariant.shortLabel} (${formatFileSize(selectedModelVariant.totalBytes)})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        PrimaryPillButton(
            label = "Continue",
            onClick = onContinue,
            enabled = isModelReady,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingModelChoiceCard(
    variant: WhisperModelVariant,
    headroom: ModelHeadroomStatus,
    warningMessage: String?,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val hasWarning = headroom == ModelHeadroomStatus.EXCEEDS_HEADROOM ||
        headroom == ModelHeadroomStatus.HIGH_OOM_RISK
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        headroom == ModelHeadroomStatus.HIGH_OOM_RISK -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    } else if (hasWarning) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Memory warning",
                            tint = if (headroom == ModelHeadroomStatus.HIGH_OOM_RISK) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            },
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Text(
                        text = variant.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatFileSize(variant.totalBytes),
                    style = VoicePadTabularStyles.monoBadge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            Text(
                text = variant.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = "~${formatFileSize(variant.estimatedRamBytes)} RAM",
                        style = VoicePadTabularStyles.monoBadge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }

                val badgeSpec = when (headroom) {
                    ModelHeadroomStatus.RECOMMENDED -> Triple(
                        "RECOMMENDED",
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    ModelHeadroomStatus.SAFE -> Triple(
                        "SAFE",
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ModelHeadroomStatus.EXCEEDS_HEADROOM -> Triple(
                        "EXCEEDS HEADROOM",
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    ModelHeadroomStatus.HIGH_OOM_RISK -> Triple(
                        "HIGH OOM RISK",
                        MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = badgeSpec.second,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Text(
                        text = badgeSpec.first,
                        style = VoicePadTabularStyles.monoBadge,
                        color = badgeSpec.third,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            if (warningMessage != null && isSelected) {
                Text(
                    text = warningMessage,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = if (headroom == ModelHeadroomStatus.HIGH_OOM_RISK) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    },
                )
            }
        }
    }
}

@Composable
private fun SelfCheckStep(
    selfCheckState: SelfCheckState,
    selectedModelVariant: WhisperModelVariant,
    selectedLanguage: String,
    selectedTask: String,
    onRetry: () -> Unit,
    onFinish: () -> Unit,
) {
    val taskLabel = if (selectedTask == UserPreferencesRepository.TASK_TRANSLATE) {
        "Translate to EN"
    } else {
        "Transcribe"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (selfCheckState) {
                SelfCheckState.Idle,
                SelfCheckState.Running,
                -> {
                    LoadingIndicator(
                        modifier = Modifier.size(72.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(28.dp))
                    Text(
                        text = "Running self-check",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Loading ${selectedModelVariant.displayName} into memory to confirm offline transcription works on this device.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                SelfCheckState.Passed -> {
                    Surface(
                        modifier = Modifier.size(80.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Text(
                        text = "Engine ready",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "${selectedModelVariant.displayName} loaded cleanly in memory. Ready to record and transcribe 100% offline.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LanguageBadge(languageCode = selectedLanguage)
                            Text(
                                text = "$taskLabel · ${selectedModelVariant.shortLabel} · ${formatFileSize(selectedModelVariant.totalBytes)}",
                                style = VoicePadTabularStyles.monoBadge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }

                is SelfCheckState.Failed -> {
                    Surface(
                        modifier = Modifier.size(80.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Self-check failed",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Text(
                        text = "Self-check failed",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = selfCheckState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    OutlinedButton(
                        onClick = onRetry,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Retry Self-Check")
                    }
                }
            }
        }

        PrimaryPillButton(
            label = "Start Using VoicePad",
            onClick = onFinish,
            enabled = selfCheckState is SelfCheckState.Passed,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
        )
    }
}

@Composable
private fun PrimaryPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(56.dp),
        shape = CircleShape,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp,
            hoveredElevation = 0.dp,
            focusedElevation = 0.dp,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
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

private val ONBOARDING_TASK_OPTIONS = listOf(
    UserPreferencesRepository.TASK_TRANSCRIBE to "Transcribe",
    UserPreferencesRepository.TASK_TRANSLATE to "Translate to English",
)
