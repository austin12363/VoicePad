package com.voicepad.app.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.voicepad.app.data.prefs.ThemeMode
import com.voicepad.app.ui.components.LiquidGlassRenderTier
import com.voicepad.app.ui.components.LocalLiquidGlassTier
import com.voicepad.app.ui.components.LocalUseAmoledDark
import com.voicepad.app.ui.components.resolveLiquidGlassTier
import dev.chrisbanes.haze.glass.GlassAccessibilitySettings
import dev.chrisbanes.haze.glass.LocalGlassAccessibilitySettings

val LocalIsDarkTheme = staticCompositionLocalOf { false }
val LocalReducedMotion = staticCompositionLocalOf { false }

private fun readReducedMotion(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f
}.getOrDefault(false)

private fun readIsLowRamDevice(context: Context): Boolean = runCatching {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    am?.isLowRamDevice == true
}.getOrDefault(false)

private fun readIsPowerSaveMode(context: Context): Boolean = runCatching {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    pm?.isPowerSaveMode == true
}.getOrDefault(false)

/**
 * Primary elevated opaque card fill: pure white lift on light grouped canvas,
 * or neutral-slate `surfaceContainer` on dark/AMOLED canvas for crisp separation.
 */
@Composable
fun expressiveCardContainerColor(): Color =
    if (LocalIsDarkTheme.current) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

@Composable
fun VoicePadTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    useDynamicColor: Boolean = true,
    useAmoledDark: Boolean = false,
    reduceTransparency: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    var reducedMotion by remember(context) {
        mutableStateOf(readReducedMotion(context))
    }
    var isPowerSaveMode by remember(context) {
        mutableStateOf(readIsPowerSaveMode(context))
    }
    val isLowRamDevice = remember(context) {
        readIsLowRamDevice(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        reducedMotion = readReducedMotion(context)
        isPowerSaveMode = readIsPowerSaveMode(context)
    }

    val baseScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkTheme) VoicePadDarkColorScheme else VoicePadLightColorScheme
    }

    val effectiveAmoled = darkTheme && useAmoledDark
    val colorScheme = if (effectiveAmoled) {
        baseScheme.toAmoledDark()
    } else {
        baseScheme
    }

    val liquidGlassTier = resolveLiquidGlassTier(
        sdkInt = Build.VERSION.SDK_INT,
        reduceTransparency = reduceTransparency,
        reducedMotion = reducedMotion,
        isLowRamDevice = isLowRamDevice,
        isPowerSaveMode = isPowerSaveMode,
    )

    val fallbackGlassColor = when {
        effectiveAmoled -> Color(0xFF1A1A20)
        darkTheme -> colorScheme.surfaceContainerHigh
        else -> Color.White
    }

    CompositionLocalProvider(
        LocalIsDarkTheme provides darkTheme,
        LocalReducedMotion provides reducedMotion,
        LocalUseAmoledDark provides effectiveAmoled,
        LocalLiquidGlassTier provides liquidGlassTier,
        LocalGlassAccessibilitySettings provides GlassAccessibilitySettings(
            reduceTransparency = (liquidGlassTier == LiquidGlassRenderTier.SOLID_FALLBACK),
            reducedTransparencyFallbackColor = fallbackGlassColor,
        ),
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = VoicePadShapes,
            typography = VoicePadTypography,
            content = content,
        )
    }
}
