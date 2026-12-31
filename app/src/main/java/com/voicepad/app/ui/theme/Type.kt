package com.voicepad.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.voicepad.app.R

val PlusJakartaSansFontFamily = FontFamily(
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
        resId = R.font.plus_jakarta_sans,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(800)),
    ),
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.jetbrains_mono,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
)

private val DisplayLargeBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 48.sp,
    lineHeight = 54.sp,
    letterSpacing = (-1.2).sp,
)
private val DisplayMediumBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 36.sp,
    lineHeight = 42.sp,
    letterSpacing = (-0.8).sp,
)
private val DisplaySmallBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 30.sp,
    lineHeight = 36.sp,
    letterSpacing = (-0.5).sp,
)
private val HeadlineLargeBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 28.sp,
    lineHeight = 34.sp,
    letterSpacing = (-0.4).sp,
)
private val HeadlineMediumBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 24.sp,
    lineHeight = 30.sp,
    letterSpacing = (-0.25).sp,
)
private val HeadlineSmallBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 20.sp,
    lineHeight = 26.sp,
    letterSpacing = (-0.15).sp,
)
private val TitleLargeBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 20.sp,
    lineHeight = 26.sp,
    letterSpacing = (-0.1).sp,
)
private val TitleMediumBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 16.sp,
    lineHeight = 22.sp,
    letterSpacing = 0.sp,
)
private val TitleSmallBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.05.sp,
)
private val BodyLargeBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    lineHeight = 25.sp,
    letterSpacing = 0.1.sp,
)
private val BodyMediumBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.15.sp,
)
private val BodySmallBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 17.sp,
    letterSpacing = 0.2.sp,
)
private val LabelLargeBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.1.sp,
)
private val LabelMediumBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.2.sp,
)
private val LabelSmallBase = TextStyle(
    fontFamily = PlusJakartaSansFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    letterSpacing = 0.25.sp,
)

val VoicePadTypography = Typography(
    displayLarge = DisplayLargeBase,
    displayMedium = DisplayMediumBase,
    displaySmall = DisplaySmallBase,
    headlineLarge = HeadlineLargeBase,
    headlineMedium = HeadlineMediumBase,
    headlineSmall = HeadlineSmallBase,
    titleLarge = TitleLargeBase,
    titleMedium = TitleMediumBase,
    titleSmall = TitleSmallBase,
    bodyLarge = BodyLargeBase,
    bodyMedium = BodyMediumBase,
    bodySmall = BodySmallBase,
    labelLarge = LabelLargeBase,
    labelMedium = LabelMediumBase,
    labelSmall = LabelSmallBase,
    displayLargeEmphasized = DisplayLargeBase.copy(fontWeight = FontWeight.ExtraBold),
    displayMediumEmphasized = DisplayMediumBase.copy(fontWeight = FontWeight.ExtraBold),
    displaySmallEmphasized = DisplaySmallBase.copy(fontWeight = FontWeight.Bold),
    headlineLargeEmphasized = HeadlineLargeBase.copy(fontWeight = FontWeight.ExtraBold),
    headlineMediumEmphasized = HeadlineMediumBase.copy(fontWeight = FontWeight.Bold),
    headlineSmallEmphasized = HeadlineSmallBase.copy(fontWeight = FontWeight.Bold),
    titleLargeEmphasized = TitleLargeBase.copy(fontWeight = FontWeight.Bold),
    titleMediumEmphasized = TitleMediumBase.copy(fontWeight = FontWeight.Bold),
    titleSmallEmphasized = TitleSmallBase.copy(fontWeight = FontWeight.Bold),
    bodyLargeEmphasized = BodyLargeBase.copy(fontWeight = FontWeight.Medium),
    bodyMediumEmphasized = BodyMediumBase.copy(fontWeight = FontWeight.Medium),
    bodySmallEmphasized = BodySmallBase.copy(fontWeight = FontWeight.Medium),
    labelLargeEmphasized = LabelLargeBase.copy(fontWeight = FontWeight.Bold),
    labelMediumEmphasized = LabelMediumBase.copy(fontWeight = FontWeight.SemiBold),
    labelSmallEmphasized = LabelSmallBase.copy(fontWeight = FontWeight.SemiBold),
)

/**
 * Tabular monospace text styles (`tnum`) reserved strictly for numeric readouts
 * (timers, scrubbers, counters) so digits never jitter horizontally.
 */
object VoicePadTabularStyles {
    val timerDisplay = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 56.sp,
        lineHeight = 60.sp,
        letterSpacing = (-2.0).sp,
        fontFeatureSettings = "tnum",
    )

    val timerMedium = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum",
    )

    val scrubberTime = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    )

    val counterLarge = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
    )

    val monoBadge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum",
    )
}
