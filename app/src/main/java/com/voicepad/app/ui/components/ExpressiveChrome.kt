package com.voicepad.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voicepad.app.ui.theme.LocalIsDarkTheme
import com.voicepad.app.ui.theme.expressiveCardContainerColor
import com.voicepad.app.ui.theme.expressiveGroupedShape

/**
 * Tactile haptic feedback wrapper honoring system haptic settings via Android View constants.
 */
class VoicePadHaptics(
    private val perform: (Int) -> Unit,
) {
    fun tap() = perform(HapticFeedbackConstants.CLOCK_TICK)

    fun segmentTick() = perform(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        },
    )

    fun toggle() = perform(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        },
    )

    fun longPress() = perform(HapticFeedbackConstants.LONG_PRESS)

    fun reject() = perform(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        },
    )

    fun primaryAction() = perform(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            HapticFeedbackConstants.CONTEXT_CLICK
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        },
    )
}

@Composable
fun rememberVoicePadHaptics(): VoicePadHaptics {
    val view = LocalView.current
    return remember(view) {
        VoicePadHaptics { constant ->
            runCatching { view.performHapticFeedback(constant) }
        }
    }
}

/**
 * Quiet `0.5.dp` hairline separator aligned to Liquid Glass inset-grouped list rules.
 */
@Composable
fun LiquidGlassHairline(
    modifier: Modifier = Modifier,
    startInset: Dp = 0.dp,
) {
    val isDark = LocalIsDarkTheme.current
    HorizontalDivider(
        modifier = modifier.padding(start = startInset),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.11f else 0.09f),
    )
}

/**
 * Quiet sentence-case section header reserving primary accent strictly for interactive actions.
 */
@Composable
fun ExpressiveSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * Seamless inset-grouped opaque container with subtle outer hairline in dark/AMOLED mode.
 */
@Composable
fun ExpressiveGroupedColumn(
    modifier: Modifier = Modifier,
    verticalGap: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(22.dp)
    val outerModifier = if (isDark && verticalGap == 0.dp) {
        modifier
            .fillMaxWidth()
            .clip(shape)
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), shape)
    } else {
        modifier
            .fillMaxWidth()
            .let { if (verticalGap == 0.dp) it.clip(shape) else it }
    }
    Column(
        modifier = outerModifier,
        verticalArrangement = Arrangement.spacedBy(verticalGap),
        content = content,
    )
}

/**
 * Opaque grouped card segment inside an [ExpressiveGroupedColumn] with optional `0.5.dp` inset hairline.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpressiveGroupItem(
    position: Int,
    total: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = expressiveCardContainerColor(),
    shape: Shape = expressiveGroupedShape(position = position, total = total),
    enabled: Boolean = true,
    showDivider: Boolean = position < total - 1,
    dividerStartInset: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val clickModifier = when {
        onLongClick != null && onClick != null -> Modifier.combinedClickable(
            enabled = enabled,
            onClick = onClick,
            onLongClick = onLongClick,
        )
        onClick != null -> Modifier.clickable(
            enabled = enabled,
            onClick = onClick,
        )
        else -> Modifier
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(clickModifier),
        shape = shape,
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content,
            )
            if (showDivider) {
                LiquidGlassHairline(startInset = dividerStartInset)
            }
        }
    }
}

/**
 * Compact `36.dp` squircle leading icon container for inset-grouped Settings rows and summary lists.
 */
@Composable
fun ExpressiveIconContainer(
    icon: ImageVector,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    size: Dp = 36.dp,
    cornerRadius: Dp = 10.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(19.dp),
        )
    }
}

/**
 * Borderless tonal status or metadata pill using clean Plus Jakarta Sans labels.
 */
@Composable
fun ExpressiveTonalPill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    icon: ImageVector? = null,
    dotColor: Color? = null,
    onClick: (() -> Unit)? = null,
) {
    val shape = CircleShape
    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Standard Settings navigation row with generous `60.dp` min height, compact squircle leading icon,
 * dynamic summary text, optional badge, inset `0.5.dp` hairline, and trailing disclosure chevron.
 */
@Composable
fun ExpressiveNavRow(
    position: Int,
    total: Int,
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    badgeText: String? = null,
    badgeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    badgeContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trailing: (@Composable () -> Unit)? = null,
    showChevron: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberVoicePadHaptics()
    val dividerInset = if (icon != null) 66.dp else 16.dp
    ExpressiveGroupItem(
        position = position,
        total = total,
        enabled = enabled,
        dividerStartInset = dividerInset,
        onClick = {
            haptics.tap()
            onClick()
        },
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 60.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (icon != null) {
                ExpressiveIconContainer(
                    icon = icon,
                    containerColor = if (enabled) iconContainerColor else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (enabled) iconTint else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!badgeText.isNullOrBlank()) {
                ExpressiveTonalPill(
                    text = badgeText,
                    containerColor = badgeContainerColor,
                    contentColor = badgeContentColor,
                )
            }
            if (trailing != null) {
                trailing()
            } else if (showChevron) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * Full-row toggle item with `60.dp` minimum hit height, `0.5.dp` inset hairline, and tactile haptics.
 */
@Composable
fun ExpressiveSwitchRow(
    position: Int,
    total: Int,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    iconContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberVoicePadHaptics()
    val shape = expressiveGroupedShape(position = position, total = total)
    val dividerInset = if (icon != null) 66.dp else 16.dp
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(
                enabled = enabled,
                role = Role.Switch,
            ) {
                haptics.toggle()
                onCheckedChange(!checked)
            },
        shape = shape,
        color = expressiveCardContainerColor(),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 60.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (icon != null) {
                    ExpressiveIconContainer(
                        icon = icon,
                        containerColor = if (enabled && checked) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            iconContainerColor
                        },
                        contentColor = if (enabled && checked) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            iconTint
                        },
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Switch(
                    checked = checked,
                    onCheckedChange = null,
                    enabled = enabled,
                )
            }
            if (position < total - 1) {
                LiquidGlassHairline(startInset = dividerInset)
            }
        }
    }
}

/**
 * Non-deprecated Material 3 1.5.0 slider wrapper backed by [SliderState].
 */
@Composable
fun ExpressiveSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
) {
    val sliderState = remember(valueRange, steps) {
        SliderState(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            steps = steps,
            trackRange = valueRange,
        )
    }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(value, valueRange) {
        if (!isDragging) {
            val coerced = value.coerceIn(valueRange.start, valueRange.endInclusive)
            if (sliderState.value != coerced) {
                sliderState.value = coerced
            }
        }
    }

    Slider(
        state = sliderState,
        onValueChange = { next ->
            isDragging = true
            sliderState.value = next
            onValueChange(next)
        },
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = {
            isDragging = false
            onValueChangeFinished?.invoke()
        },
        colors = colors,
    )
}
