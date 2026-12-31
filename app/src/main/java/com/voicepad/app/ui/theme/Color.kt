package com.voicepad.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Warm editorial alabaster & stone light palette with terracotta primary accent
val LightPrimary = Color(0xFFC4492D)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFFFDAD2)
val LightOnPrimaryContainer = Color(0xFF410B00)

val LightSecondary = Color(0xFF6B5C54)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFF3E2D9)
val LightOnSecondaryContainer = Color(0xFF261A14)

val LightTertiary = Color(0xFFA86416)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFFFDFBE)
val LightOnTertiaryContainer = Color(0xFF361D00)

val LightError = Color(0xFFB3261E)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFF9DEDC)
val LightOnErrorContainer = Color(0xFF410E0B)

val LightBackground = Color(0xFFF9F7F2)
val LightOnBackground = Color(0xFF1C1B18)
val LightSurface = Color(0xFFF9F7F2)
val LightOnSurface = Color(0xFF1C1B18)
val LightSurfaceVariant = Color(0xFFEBE6DC)
val LightOnSurfaceVariant = Color(0xFF524D45)

val LightOutline = Color(0xFF847E73)
val LightOutlineVariant = Color(0xFFD5CFC4)
val LightScrim = Color(0xFF000000)
val LightInverseSurface = Color(0xFF31302C)
val LightInverseOnSurface = Color(0xFFF4F0E8)
val LightInversePrimary = Color(0xFFFFB4A3)

val LightSurfaceBright = Color(0xFFFDFCF8)
val LightSurfaceDim = Color(0xFFDDD8CD)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF4F0E9)
val LightSurfaceContainer = Color(0xFFEEE9DF)
val LightSurfaceContainerHigh = Color(0xFFE8E2D7)
val LightSurfaceContainerHighest = Color(0xFFE1DBCF)

// Deep studio charcoal dark palette with warm terracotta & amber accents
val DarkPrimary = Color(0xFFF27B5E)
val DarkOnPrimary = Color(0xFF4D1306)
val DarkPrimaryContainer = Color(0xFF8B2E18)
val DarkOnPrimaryContainer = Color(0xFFFFDAD2)

val DarkSecondary = Color(0xFFD4C3BA)
val DarkOnSecondary = Color(0xFF392E28)
val DarkSecondaryContainer = Color(0xFF51443D)
val DarkOnSecondaryContainer = Color(0xFFF1E0D6)

val DarkTertiary = Color(0xFFE8AE5B)
val DarkOnTertiary = Color(0xFF422800)
val DarkTertiaryContainer = Color(0xFF623D00)
val DarkOnTertiaryContainer = Color(0xFFFFDFBE)

val DarkError = Color(0xFFF2B8B5)
val DarkOnError = Color(0xFF601410)
val DarkErrorContainer = Color(0xFF8C1D18)
val DarkOnErrorContainer = Color(0xFFF9DEDC)

val DarkBackground = Color(0xFF131311)
val DarkOnBackground = Color(0xFFECEAE3)
val DarkSurface = Color(0xFF131311)
val DarkOnSurface = Color(0xFFECEAE3)
val DarkSurfaceVariant = Color(0xFF2B2A26)
val DarkOnSurfaceVariant = Color(0xFFC2BDB2)

val DarkOutline = Color(0xFF8C877C)
val DarkOutlineVariant = Color(0xFF3A3833)
val DarkScrim = Color(0xFF000000)
val DarkInverseSurface = Color(0xFFECEAE3)
val DarkInverseOnSurface = Color(0xFF31302C)
val DarkInversePrimary = Color(0xFFC4492D)

val DarkSurfaceBright = Color(0xFF393834)
val DarkSurfaceDim = Color(0xFF10100E)
val DarkSurfaceContainerLowest = Color(0xFF0D0D0B)
val DarkSurfaceContainerLow = Color(0xFF191916)
val DarkSurfaceContainer = Color(0xFF1F1F1B)
val DarkSurfaceContainerHigh = Color(0xFF282723)
val DarkSurfaceContainerHighest = Color(0xFF33312C)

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
 * Maps dark surfaces to true `#000000` AMOLED black with subtle pure-neutral
 * container lifts while preserving active accent and container hues.
 */
fun ColorScheme.toAmoledDark(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerHigh = Color(0xFF1B1B1B),
    surfaceContainerHighest = Color(0xFF242424),
    surfaceVariant = Color(0xFF1A1A1A),
    outlineVariant = Color(0xFF262626),
)
