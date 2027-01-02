package com.voicepad.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Warm editorial alabaster & stone light palette with refined terracotta primary accent
val LightPrimary = Color(0xFFB84327)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFFFDAD1)
val LightOnPrimaryContainer = Color(0xFF3E0A00)

val LightSecondary = Color(0xFF665B54)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFEFE0D7)
val LightOnSecondaryContainer = Color(0xFF261A14)

val LightTertiary = Color(0xFF9C5E14)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFFFDFBA)
val LightOnTertiaryContainer = Color(0xFF361D00)

val LightError = Color(0xFFB3261E)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFF9DEDC)
val LightOnErrorContainer = Color(0xFF410E0B)

val LightBackground = Color(0xFFF2F2F7)
val LightOnBackground = Color(0xFF18181B)
val LightSurface = Color(0xFFF2F2F7)
val LightOnSurface = Color(0xFF18181B)
val LightSurfaceVariant = Color(0xFFE5E5EA)
val LightOnSurfaceVariant = Color(0xFF5E5E68)

val LightOutline = Color(0xFF82828C)
val LightOutlineVariant = Color(0xFFD1D1D6)
val LightScrim = Color(0xFF000000)
val LightInverseSurface = Color(0xFF2B2B30)
val LightInverseOnSurface = Color(0xFFF4F4F6)
val LightInversePrimary = Color(0xFFFFB4A3)

val LightSurfaceBright = Color(0xFFFFFFFF)
val LightSurfaceDim = Color(0xFFD8D8DF)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFEBEBF0)
val LightSurfaceContainer = Color(0xFFE5E5EA)
val LightSurfaceContainerHigh = Color(0xFFDCDCE2)
val LightSurfaceContainerHighest = Color(0xFFD2D2DA)

// Neutral studio slate dark palette with warm terracotta & amber accents
val DarkPrimary = Color(0xFFF27B5E)
val DarkOnPrimary = Color(0xFF4D1306)
val DarkPrimaryContainer = Color(0xFF8B2E18)
val DarkOnPrimaryContainer = Color(0xFFFFDAD2)

val DarkSecondary = Color(0xFFD4C3BA)
val DarkOnSecondary = Color(0xFF392E28)
val DarkSecondaryContainer = Color(0xFF4F433C)
val DarkOnSecondaryContainer = Color(0xFFF1E0D6)

val DarkTertiary = Color(0xFFE8AE5B)
val DarkOnTertiary = Color(0xFF422800)
val DarkTertiaryContainer = Color(0xFF623D00)
val DarkOnTertiaryContainer = Color(0xFFFFDFBE)

val DarkError = Color(0xFFF2B8B5)
val DarkOnError = Color(0xFF601410)
val DarkErrorContainer = Color(0xFF8C1D18)
val DarkOnErrorContainer = Color(0xFFF9DEDC)

val DarkBackground = Color(0xFF0E0E12)
val DarkOnBackground = Color(0xFFF2F2F5)
val DarkSurface = Color(0xFF0E0E12)
val DarkOnSurface = Color(0xFFF2F2F5)
val DarkSurfaceVariant = Color(0xFF26262E)
val DarkOnSurfaceVariant = Color(0xFFA2A2AE)

val DarkOutline = Color(0xFF8A8A96)
val DarkOutlineVariant = Color(0xFF33333D)
val DarkScrim = Color(0xFF000000)
val DarkInverseSurface = Color(0xFFF2F2F5)
val DarkInverseOnSurface = Color(0xFF26262E)
val DarkInversePrimary = Color(0xFFB84327)

val DarkSurfaceBright = Color(0xFF3A3A44)
val DarkSurfaceDim = Color(0xFF0A0A0D)
val DarkSurfaceContainerLowest = Color(0xFF09090C)
val DarkSurfaceContainerLow = Color(0xFF16161B)
val DarkSurfaceContainer = Color(0xFF1C1C22)
val DarkSurfaceContainerHigh = Color(0xFF26262E)
val DarkSurfaceContainerHighest = Color(0xFF31313B)

val VoicePadLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    scrim = LightScrim,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    inversePrimary = LightInversePrimary,
    surfaceBright = LightSurfaceBright,
    surfaceDim = LightSurfaceDim,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
)

val VoicePadDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    scrim = DarkScrim,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    inversePrimary = DarkInversePrimary,
    surfaceBright = DarkSurfaceBright,
    surfaceDim = DarkSurfaceDim,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
)

/**
 * Maps dark surfaces to true `#000000` AMOLED black with subtle neutral-slate
 * container lifts while preserving active accent and container hues.
 */
fun ColorScheme.toAmoledDark(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0C0C10),
    surfaceContainer = Color(0xFF141418),
    surfaceContainerHigh = Color(0xFF1E1E24),
    surfaceContainerHighest = Color(0xFF292932),
    surfaceVariant = Color(0xFF1C1C22),
    outlineVariant = Color(0xFF2E2E36),
)
