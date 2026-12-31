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

val LightBackground = Color(0xFFF4F2EE)
val LightOnBackground = Color(0xFF1C1B18)
val LightSurface = Color(0xFFF4F2EE)
val LightOnSurface = Color(0xFF1C1B18)
val LightSurfaceVariant = Color(0xFFE6E1D9)
val LightOnSurfaceVariant = Color(0xFF524D45)

val LightOutline = Color(0xFF827C72)
val LightOutlineVariant = Color(0xFFD2CCC1)
val LightScrim = Color(0xFF000000)
val LightInverseSurface = Color(0xFF31302C)
val LightInverseOnSurface = Color(0xFFF4F0E8)
val LightInversePrimary = Color(0xFFFFB4A3)

val LightSurfaceBright = Color(0xFFFAF8F5)
val LightSurfaceDim = Color(0xFFD8D2C8)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFEFECE6)
val LightSurfaceContainer = Color(0xFFEAE6DF)
val LightSurfaceContainerHigh = Color(0xFFE3DED6)
val LightSurfaceContainerHighest = Color(0xFFDCD6CC)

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

val DarkBackground = Color(0xFF111114)
val DarkOnBackground = Color(0xFFECEAE6)
val DarkSurface = Color(0xFF111114)
val DarkOnSurface = Color(0xFFECEAE6)
val DarkSurfaceVariant = Color(0xFF28282F)
val DarkOnSurfaceVariant = Color(0xFFBDBAB2)

val DarkOutline = Color(0xFF8B8880)
val DarkOutlineVariant = Color(0xFF383842)
val DarkScrim = Color(0xFF000000)
val DarkInverseSurface = Color(0xFFECEAE6)
val DarkInverseOnSurface = Color(0xFF2E2E34)
val DarkInversePrimary = Color(0xFFB84327)

val DarkSurfaceBright = Color(0xFF373740)
val DarkSurfaceDim = Color(0xFF0E0E11)
val DarkSurfaceContainerLowest = Color(0xFF0C0C0E)
val DarkSurfaceContainerLow = Color(0xFF19191D)
val DarkSurfaceContainer = Color(0xFF202025)
val DarkSurfaceContainerHigh = Color(0xFF2A2A31)
val DarkSurfaceContainerHighest = Color(0xFF35353E)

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
    surfaceContainerLow = Color(0xFF0E0E11),
    surfaceContainer = Color(0xFF16161B),
    surfaceContainerHigh = Color(0xFF1F1F26),
    surfaceContainerHighest = Color(0xFF292932),
    surfaceVariant = Color(0xFF1C1C22),
    outlineVariant = Color(0xFF2E2E36),
)
