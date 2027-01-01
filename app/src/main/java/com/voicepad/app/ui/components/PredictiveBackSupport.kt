package com.voicepad.app.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.voicepad.app.ui.theme.LocalReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Pure math helpers for directional predictive back physics and edge-aware pivots.
 */
object PredictiveBackPhysics {
    const val EDGE_LEFT: Int = BackEventCompat.EDGE_LEFT
    const val EDGE_RIGHT: Int = BackEventCompat.EDGE_RIGHT
    const val EDGE_NONE: Int = BackEventCompat.EDGE_NONE

    fun directionSign(swipeEdge: Int): Float =
        if (swipeEdge == EDGE_RIGHT) -1f else 1f

    fun oppositePivotX(swipeEdge: Int): Float =
        if (swipeEdge == EDGE_RIGHT) 0.15f else 0.85f

    fun scaleForProgress(progress: Float, maxShrink: Float = 0.08f): Float =
        1f - progress.coerceIn(0f, 1f) * maxShrink

    fun translationXForProgress(
        progress: Float,
        swipeEdge: Int,
        maxDistancePx: Float,
    ): Float = directionSign(swipeEdge) * progress.coerceIn(0f, 1f) * maxDistancePx

    fun blockedResistancePx(
        progress: Float,
        swipeEdge: Int,
        maxResistancePx: Float,
    ): Float {
        val p = progress.coerceIn(0f, 1f)
        val damped = 1f - (1f - p) * (1f - p)
        return directionSign(swipeEdge) * damped * maxResistancePx
    }
}

/**
 * Shared state holding live predictive back gesture progress and swipe edge,
 * with smooth spring-back cancellation and reduced-motion support.
 */
@Stable
class PredictiveBackState {
    private val progressAnim = Animatable(0f)

    var swipeEdge: Int by mutableIntStateOf(PredictiveBackPhysics.EDGE_LEFT)
        private set

    val progress: Float
        get() = progressAnim.value

    suspend fun update(event: BackEventCompat, reducedMotion: Boolean) {
        swipeEdge = event.swipeEdge
        progressAnim.snapTo(if (reducedMotion) 0f else event.progress.coerceIn(0f, 1f))
    }

    fun snapReset(scope: CoroutineScope) {
        scope.launch {
            progressAnim.snapTo(0f)
        }
    }

    fun animateCancel(scope: CoroutineScope, reducedMotion: Boolean) {
        scope.launch {
            if (reducedMotion) {
                progressAnim.snapTo(0f)
            } else {
                progressAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f),
                )
            }
        }
    }
}

@Composable
fun rememberPredictiveBackState(): PredictiveBackState =
    remember { PredictiveBackState() }

@Composable
fun VoicePadPredictiveBackHandler(
    enabled: Boolean,
    state: PredictiveBackState,
    onBackCommit: () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val latestOnCommit by rememberUpdatedState(onBackCommit)

    LaunchedEffect(enabled) {
        if (!enabled) {
            state.snapReset(scope)
        }
    }

    PredictiveBackHandler(enabled = enabled) { events ->
        try {
            events.collect { event ->
                state.update(event, reducedMotion)
            }
            state.snapReset(scope)
            latestOnCommit()
        } catch (_: CancellationException) {
            state.animateCancel(scope, reducedMotion)
        }
    }
}

fun Modifier.predictiveBackSurface(
    state: PredictiveBackState,
    maxShrink: Float = 0.06f,
    maxShiftDp: Dp = 24.dp,
    maxFade: Float = 0.14f,
): Modifier = graphicsLayer {
    val p = state.progress
    if (p <= 0f) return@graphicsLayer
    val scale = PredictiveBackPhysics.scaleForProgress(p, maxShrink)
    transformOrigin = TransformOrigin(PredictiveBackPhysics.oppositePivotX(state.swipeEdge), 0.5f)
    scaleX = scale
    scaleY = scale
    translationX = PredictiveBackPhysics.translationXForProgress(p, state.swipeEdge, maxShiftDp.toPx())
    alpha = (1f - p * maxFade).coerceIn(0f, 1f)
}

fun Modifier.predictiveBackDismissBar(
    state: PredictiveBackState,
    maxShrink: Float = 0.04f,
    maxShiftDp: Dp = 18.dp,
    slideDownDp: Dp = 0.dp,
    maxFade: Float = 0.35f,
): Modifier = graphicsLayer {
    val p = state.progress
    if (p <= 0f) return@graphicsLayer
    val scale = PredictiveBackPhysics.scaleForProgress(p, maxShrink)
    transformOrigin = TransformOrigin(PredictiveBackPhysics.oppositePivotX(state.swipeEdge), 0.5f)
    scaleX = scale
    scaleY = scale
    translationX = PredictiveBackPhysics.translationXForProgress(p, state.swipeEdge, maxShiftDp.toPx())
    if (slideDownDp.value != 0f) {
        translationY = p * slideDownDp.toPx()
    }
    alpha = (1f - p * maxFade).coerceIn(0f, 1f)
}

fun Modifier.predictiveBackBlockedResistance(
    state: PredictiveBackState,
    maxResistanceDp: Dp = 10.dp,
): Modifier = graphicsLayer {
    val p = state.progress
    if (p <= 0f) return@graphicsLayer
    translationX = PredictiveBackPhysics.blockedResistancePx(p, state.swipeEdge, maxResistanceDp.toPx())
}
