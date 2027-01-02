package com.voicepad.app.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.voicepad.app.ui.theme.LocalIsDarkTheme
import com.voicepad.app.ui.theme.LocalReducedMotion
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassReducedMotionPolicy
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.SurfaceProfile
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * Runtime rendering capability tier for Liquid Glass surfaces.
 */
enum class LiquidGlassRenderTier {
    /** Android 13+: live backdrop blur, AGSL edge refraction, and chromatic dispersion. */
    FULL_REFRACTION,
    /** Android 12: live backdrop blur without runtime-shader refraction. */
    BLUR_ONLY,
    /** Pre-API 31, reduce-transparency, reduced-motion, low-RAM, or battery saver fallback. */
    SOLID_FALLBACK,
}

/**
 * Resolves the safe Liquid Glass rendering tier from OS version and accessibility/device signals.
 */
fun resolveLiquidGlassTier(
    sdkInt: Int,
    reduceTransparency: Boolean,
    reducedMotion: Boolean,
    isLowRamDevice: Boolean,
    isPowerSaveMode: Boolean,
): LiquidGlassRenderTier = when {
    reduceTransparency || reducedMotion || isLowRamDevice || isPowerSaveMode -> LiquidGlassRenderTier.SOLID_FALLBACK
    sdkInt < Build.VERSION_CODES.S -> LiquidGlassRenderTier.SOLID_FALLBACK
    sdkInt < Build.VERSION_CODES.TIRAMISU -> LiquidGlassRenderTier.BLUR_ONLY
    else -> LiquidGlassRenderTier.FULL_REFRACTION
}

enum class LiquidGlassVariant {
    REGULAR,
    CLEAR,
    TINTED,
}

val LocalLiquidGlassTier = staticCompositionLocalOf { LiquidGlassRenderTier.SOLID_FALLBACK }
val LocalBackdropHazeState = compositionLocalOf<HazeState?> { null }
val LocalUseAmoledDark = staticCompositionLocalOf { false }

/**
 * Directional specular rim gradient: brightest upper-left, soft sides, secondary lower-right catchlight.
 */
fun liquidGlassRimBrush(isDark: Boolean, tinted: Boolean = false): Brush = when {
    tinted -> Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.62f),
        0.45f to Color.White.copy(alpha = 0.14f),
        1f to Color.White.copy(alpha = 0.34f),
    )
    isDark -> Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.32f),
        0.45f to Color.White.copy(alpha = 0.08f),
        1f to Color.White.copy(alpha = 0.18f),
    )
    else -> Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.88f),
        0.45f to Color.White.copy(alpha = 0.16f),
        1f to Color.White.copy(alpha = 0.52f),
    )
}

/**
 * Subtle top specular sheen overlay so floating glass controls read with gentle physical depth.
 */
private fun Modifier.liquidGlassSheen(isDark: Boolean, tinted: Boolean): Modifier = drawBehind {
    val topAlpha = when {
        tinted -> 0.18f
        isDark -> 0.08f
        else -> 0.22f
    }
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color.White.copy(alpha = topAlpha),
            0.46f to Color.Transparent,
        ),
    )
}

/**
 * Applies Liquid Glass material to functional floating chrome using Haze Glass refraction
 * and blur on supported devices, falling back cleanly to a tinted opaque surface with the
 * same directional specular rim when transparency/motion is reduced or resources are constrained.
 */
@Composable
fun Modifier.liquidGlass(
    shape: RoundedCornerShape = CircleShape,
    variant: LiquidGlassVariant = LiquidGlassVariant.REGULAR,
    tintColor: Color? = null,
    backdrop: HazeState? = LocalBackdropHazeState.current,
    interactionSource: InteractionSource? = null,
    elevation: Dp = 4.dp,
): Modifier {
    val tier = LocalLiquidGlassTier.current
    val isDark = LocalIsDarkTheme.current
    val isAmoled = LocalUseAmoledDark.current
    val reducedMotion = LocalReducedMotion.current
    val colorScheme = MaterialTheme.colorScheme

    val pageBackground = colorScheme.surface
    val resolvedTint = tintColor ?: colorScheme.primary
    val fallbackFill = when (variant) {
        LiquidGlassVariant.REGULAR -> when {
            isDark && isAmoled -> Color(0xFF1A1A20)
            isDark -> colorScheme.surfaceContainerHigh
            else -> Color.White.copy(alpha = 0.94f)
        }
        LiquidGlassVariant.CLEAR -> when {
            isDark && isAmoled -> Color(0xFF1A1A20).copy(alpha = 0.92f)
            isDark -> colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
            else -> Color.White.copy(alpha = 0.86f)
        }
        LiquidGlassVariant.TINTED -> resolvedTint
    }

    val shadowModifier = if (elevation > 0.dp) {
        this.shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.14f),
            spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.18f),
        )
    } else {
        this
    }

    val rimBrush = remember(isDark, variant) {
        liquidGlassRimBrush(isDark = isDark, tinted = variant == LiquidGlassVariant.TINTED)
    }

    if (backdrop != null && tier != LiquidGlassRenderTier.SOLID_FALLBACK) {
        val baseStyle = if (variant == LiquidGlassVariant.CLEAR) GlassStyle.clear else GlassStyle.regular
        val glassTint = when (variant) {
            LiquidGlassVariant.REGULAR -> if (isDark) {
                if (isAmoled) Color(0xFF1C1C22).copy(alpha = 0.48f) else Color(0xFF282830).copy(alpha = 0.36f)
            } else {
                Color.White.copy(alpha = 0.24f)
            }
            LiquidGlassVariant.CLEAR -> Color.White.copy(alpha = if (isDark) 0.08f else 0.10f)
            LiquidGlassVariant.TINTED -> resolvedTint.copy(alpha = if (isDark) 0.78f else 0.84f)
        }
        val blurRadius = if (variant == LiquidGlassVariant.CLEAR) 6.dp else 28.dp
        val refractionStrength = if (tier == LiquidGlassRenderTier.FULL_REFRACTION) 0.92f else 0f
        val refractionHeightFraction = if (variant == LiquidGlassVariant.CLEAR) 0.48f else 0.618f
        val refractionDisplacement = if (variant == LiquidGlassVariant.CLEAR) 12.dp else 22.dp
        val refractionFoldStrength = if (tier == LiquidGlassRenderTier.FULL_REFRACTION) 0.72f else 0f
        val aberration = if (tier == LiquidGlassRenderTier.FULL_REFRACTION) 0.10f else 0f
        val whitePointValue = if (variant == LiquidGlassVariant.CLEAR) 0f else if (isDark) 0.05f else 0.14f
        val chroma = if (variant == LiquidGlassVariant.CLEAR) 1.12f else 1.28f
        val specular = if (isDark) 0.55f else 0.72f

        val glassStyle = baseStyle.then {
            backgroundColor(pageBackground)
            fallbackColor(fallbackFill)
            tint(glassTint)
            whitePoint(whitePointValue)
            chromaMultiplier(chroma)
            optics {
                copy(
                    blurRadius = OpticalSizeValue.Fixed(blurRadius),
                    refractionStrength = refractionStrength,
                    refractionHeightFraction = refractionHeightFraction,
                    refractionDisplacement = refractionDisplacement,
                    refractionFoldStrength = refractionFoldStrength,
                    depth = OpticalSizeValue.Fixed(0.85f),
                )
            }
            specularIntensity(specular)
            ambientResponse(0.35f)
            edgeSoftness(1.dp)
            shape(shape)
            surfaceProfile(SurfaceProfile.Squircle)
            chromaticAberrationStrength(aberration)
        }

        return shadowModifier
            .clip(shape)
            .hazeGlass(
                input = HazeInput.Sources(backdrop),
                style = glassStyle,
                performanceMode = HazePerformanceMode.Quality,
                interactionSource = interactionSource,
                interactionReducedMotionPolicy = if (reducedMotion) {
                    GlassReducedMotionPolicy.Reduced
                } else {
                    GlassReducedMotionPolicy.System
                },
            )
            .liquidGlassSheen(isDark = isDark, tinted = variant == LiquidGlassVariant.TINTED)
            .border(width = 0.75.dp, brush = rimBrush, shape = shape)
    }

    return shadowModifier
        .clip(shape)
        .background(fallbackFill)
        .liquidGlassSheen(isDark = isDark, tinted = variant == LiquidGlassVariant.TINTED)
        .border(width = 0.75.dp, brush = rimBrush, shape = shape)
}

/**
 * Provides an opaque backdrop surface with subtle ambient radial washes as a Haze source,
 * and overlays floating Liquid Glass chrome above it.
 */
@Composable
fun LiquidGlassBackdropContainer(
    modifier: Modifier = Modifier,
    ambientTint: Color = MaterialTheme.colorScheme.primary,
    content: @Composable BoxScope.() -> Unit,
    overlay: @Composable BoxScope.() -> Unit,
) {
    val hazeState = rememberHazeState()
    val pageColor = MaterialTheme.colorScheme.surface
    val isDark = LocalIsDarkTheme.current
    val isAmoled = LocalUseAmoledDark.current
    val secondaryAmbient = MaterialTheme.colorScheme.secondary

    val primaryWashAlpha = when {
        isDark && isAmoled -> 0.03f
        isDark -> 0.08f
        else -> 0.07f
    }
    val secondaryWashAlpha = when {
        isDark && isAmoled -> 0.025f
        isDark -> 0.06f
        else -> 0.055f
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
                .background(pageColor)
                .drawBehind {
                    val maxDim = size.maxDimension.coerceAtLeast(1f)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ambientTint.copy(alpha = primaryWashAlpha),
                                Color.Transparent,
                            ),
                            center = Offset(x = size.width * 0.92f, y = size.height * 0.06f),
                            radius = maxDim * 0.62f,
                        ),
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                secondaryAmbient.copy(alpha = secondaryWashAlpha),
                                Color.Transparent,
                            ),
                            center = Offset(x = size.width * 0.08f, y = size.height * 0.90f),
                            radius = maxDim * 0.58f,
                        ),
                    )
                },
            content = content,
        )

        CompositionLocalProvider(LocalBackdropHazeState provides hazeState) {
            Box(
                modifier = Modifier.fillMaxSize(),
                content = overlay,
            )
        }
    }
}

/**
 * Soft scroll-edge dissolve placed behind floating top or bottom glass chrome so scrolling
 * content fades cleanly instead of clipping against a hard bar border.
 */
@Composable
fun LiquidGlassScrollEdge(
    isTop: Boolean,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val colors = if (isTop) {
        listOf(
            surfaceColor.copy(alpha = 0.94f),
            surfaceColor.copy(alpha = 0.62f),
            Color.Transparent,
        )
    } else {
        listOf(
            Color.Transparent,
            surfaceColor.copy(alpha = 0.62f),
            surfaceColor.copy(alpha = 0.94f),
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(colors = colors)),
    )
}

/**
 * Circular `48.dp` Liquid Glass icon button with tactile press-scale feedback.
 */
@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    enabled: Boolean = true,
    variant: LiquidGlassVariant = LiquidGlassVariant.REGULAR,
    tintColor: Color? = null,
    contentColor: Color = if (variant == LiquidGlassVariant.TINTED) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    },
    size: Dp = 48.dp,
    elevation: Dp = 3.dp,
    content: @Composable () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reducedMotion) 0.93f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "glass_icon_press_scale",
    )
    val effectiveContentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.42f)

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .liquidGlass(
                shape = CircleShape,
                variant = variant,
                tintColor = tintColor,
                interactionSource = interactionSource,
                elevation = elevation,
            )
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = effectiveContentColor),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides effectiveContentColor) {
            content()
        }
    }
}

/**
 * Capsule Liquid Glass action pill (`48.dp` minimum height) with tactile press-scale feedback.
 */
@Composable
fun LiquidGlassPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: LiquidGlassVariant = LiquidGlassVariant.REGULAR,
    tintColor: Color? = null,
    contentColor: Color = if (variant == LiquidGlassVariant.TINTED) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    },
    shape: RoundedCornerShape = CircleShape,
    elevation: Dp = 3.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reducedMotion) 0.96f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "glass_pill_press_scale",
    )
    val effectiveContentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.42f)

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .liquidGlass(
                shape = shape,
                variant = variant,
                tintColor = tintColor,
                interactionSource = interactionSource,
                elevation = elevation,
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = effectiveContentColor),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides effectiveContentColor) {
            Row(
                modifier = Modifier.padding(contentPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content,
            )
        }
    }
}

/**
 * Floating Liquid Glass capsule container for grouped toolbar actions, search bars, and docks.
 */
@Composable
fun LiquidGlassCapsuleBar(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = CircleShape,
    variant: LiquidGlassVariant = LiquidGlassVariant.REGULAR,
    tintColor: Color? = null,
    elevation: Dp = 4.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
    content: @Composable RowScope.() -> Unit,
) {
    Box(
        modifier = modifier.liquidGlass(
            shape = shape,
            variant = variant,
            tintColor = tintColor,
            elevation = elevation,
        ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Row(
                modifier = Modifier.padding(contentPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content,
            )
        }
    }
}

/**
 * Liquid Glass / iOS-style segmented control with a recessed capsule track and raised opaque
 * sliding thumb with directional top rim highlight.
 */
@Composable
fun <T> LiquidSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (options.isEmpty()) return
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val haptics = rememberVoicePadHaptics()
    val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)

    val trackColor = if (isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    }
    val thumbColor = if (isDark) Color(0xFF2D2D36) else Color.White
    val thumbRim = Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (isDark) 0.24f else 0.90f),
        1f to Color.White.copy(alpha = if (isDark) 0.04f else 0.15f),
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.52f }
            .clip(CircleShape)
            .background(trackColor)
            .padding(4.dp),
    ) {
        val segmentWidth = maxWidth / options.size
        val thumbOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = if (reducedMotion) {
                snap()
            } else {
                spring(dampingRatio = 0.80f, stiffness = 460f)
            },
            label = "segmented_thumb_offset",
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                .width(segmentWidth)
                .fillMaxHeight()
                .shadow(
                    elevation = if (isDark) 1.dp else 2.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.35f else 0.10f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.12f),
                )
                .clip(CircleShape)
                .background(thumbColor)
                .border(0.75.dp, thumbRim, CircleShape),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, (value, label) ->
                val isSelected = index == selectedIndex
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = if (reducedMotion) snap() else tween(140),
                    label = "segmented_label_color_$index",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            enabled = enabled,
                            role = Role.RadioButton,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (!isSelected) {
                                haptics.segmentTick()
                                onSelect(value)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            }
        }
    }
}
