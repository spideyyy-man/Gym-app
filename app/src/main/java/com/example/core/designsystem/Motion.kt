package com.example.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.delay

/**
 * Reusable Editorial Athletic Motion System (3.0 — Machined Spring Physics).
 *
 * Calibrated physics & durations:
 * - Tactile press springs: underdamped spring (dampingRatio 0.56f, stiffness 650f)
 * - Selection pop springs: snappy spring (dampingRatio 0.62f, stiffness 520f)
 * - Standard transitions: 220ms EditorialEaseOut
 * - Larger page transitions: 300ms EditorialEaseOut
 * - Deliberate telemetry emphasis: 440ms
 *
 * Strictly honors Android reduced-motion accessibility settings via [TrainingTheme.reducedMotion].
 */
object TrainingMotion {
    const val MicroDurationMs = 130
    const val StandardDurationMs = 220
    const val PageDurationMs = 300
    const val EmphasisDurationMs = 440
    const val StaggerStepMs = 45

    val EditorialEaseOut: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val SnappyEase: Easing = CubicBezierEasing(0.25f, 0.9f, 0.35f, 1f)

    fun <T> microTween(reducedMotion: Boolean): TweenSpec<T> =
        tween(durationMillis = if (reducedMotion) 0 else MicroDurationMs, easing = SnappyEase)

    fun <T> standardTween(reducedMotion: Boolean): TweenSpec<T> =
        tween(durationMillis = if (reducedMotion) 0 else StandardDurationMs, easing = EditorialEaseOut)

    fun <T> pageTween(reducedMotion: Boolean): TweenSpec<T> =
        tween(durationMillis = if (reducedMotion) 0 else PageDurationMs, easing = EditorialEaseOut)

    fun <T> emphasisTween(reducedMotion: Boolean): TweenSpec<T> =
        tween(durationMillis = if (reducedMotion) 0 else EmphasisDurationMs, easing = EditorialEaseOut)

    fun <T> tactileSpring(reducedMotion: Boolean) =
        if (reducedMotion) {
            spring<T>(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
        } else {
            spring<T>(stiffness = 650f, dampingRatio = 0.56f)
        }

    fun <T> popSpring(reducedMotion: Boolean) =
        if (reducedMotion) {
            spring<T>(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
        } else {
            spring<T>(stiffness = 520f, dampingRatio = 0.60f)
        }

    fun <T> selectiveSpring(reducedMotion: Boolean) =
        if (reducedMotion) {
            spring<T>(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
        } else {
            spring<T>(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.78f)
        }
}

/**
 * Machined tactile spring press micro-interaction.
 * Combines spring scale-down with subtle 3D physical press-depth translation and optional
 * horizontal directional nudge, never delaying or blocking click dispatch.
 */
fun Modifier.pressableScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
    pressDepthDp: Dp = 1.5.dp,
    horizontalNudgeDp: Dp = 0.dp,
): Modifier = composed {
    val reducedMotion = TrainingTheme.reducedMotion
    val density = LocalDensity.current
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) pressedScale else 1f,
        animationSpec = TrainingMotion.tactileSpring(reducedMotion),
        label = "pressable_spring_scale",
    )
    val depthPx by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) with(density) { pressDepthDp.toPx() } else 0f,
        animationSpec = TrainingMotion.tactileSpring(reducedMotion),
        label = "pressable_depth",
    )
    val nudgePx by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) with(density) { horizontalNudgeDp.toPx() } else 0f,
        animationSpec = TrainingMotion.tactileSpring(reducedMotion),
        label = "pressable_nudge",
    )

    graphicsLayer {
        scaleX = scale
        scaleY = scale
        translationY = depthPx
        translationX = nudgePx
    }
}

/**
 * Live breathing radar-pulse status indicator for active workouts, unread notifications,
 * and running timers. Renders crisp static core when [TrainingTheme.reducedMotion] is enabled.
 */
@Composable
fun PulsingStatusDot(
    color: Color,
    modifier: Modifier = Modifier,
    dotSize: Dp = 7.dp,
    pulseScale: Float = 2.4f,
) {
    val reducedMotion = TrainingTheme.reducedMotion
    val progress = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "pulsing_status_dot")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "pulse_ring_progress",
        )
        value
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(dotSize * pulseScale),
    ) {
        Canvas(modifier = Modifier.size(dotSize * pulseScale)) {
            val coreRadius = dotSize.toPx() / 2f
            if (!reducedMotion) {
                val ringRadius = coreRadius + (size.minDimension / 2f - coreRadius) * progress
                val ringAlpha = (1f - progress) * 0.55f
                drawCircle(
                    color = color.copy(alpha = ringAlpha),
                    radius = ringRadius,
                    center = center,
                )
            }
            drawCircle(
                color = color,
                radius = coreRadius,
                center = center,
            )
        }
    }
}

/**
 * Reusable ambient periodic sheen progress [0f..1f] for hero primary buttons.
 * Stays idle at -1f when reduced motion is enabled so zero infinite work runs in accessibility/tests.
 */
@Composable
fun rememberMetallicSheenProgress(enabled: Boolean): Float {
    val reducedMotion = TrainingTheme.reducedMotion
    if (reducedMotion || !enabled) return -1f
    val transition = rememberInfiniteTransition(label = "metallic_sheen")
    val raw by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 2.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sheen_sweep",
    )
    return raw
}

/**
 * Controlled one-shot staggered reveal.
 * Uses [rememberSaveable] keyed to [revealKey] so returning to Home or recomposing
 * NEVER replays entrance animations unnecessarily.
 */
@Composable
fun EditorialStaggerReveal(
    staggerIndex: Int,
    revealKey: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reducedMotion = TrainingTheme.reducedMotion
    var revealed by rememberSaveable(revealKey) { mutableStateOf(reducedMotion) }

    LaunchedEffect(revealKey, reducedMotion) {
        if (!revealed) {
            if (!reducedMotion && staggerIndex > 0) {
                delay((staggerIndex * TrainingMotion.StaggerStepMs).toLong())
            }
            revealed = true
        }
    }

    AnimatedVisibility(
        visible = revealed,
        modifier = modifier,
        enter = if (reducedMotion) {
            fadeIn(tween(0))
        } else {
            fadeIn(TrainingMotion.standardTween(false)) +
                slideInVertically(
                    animationSpec = TrainingMotion.standardTween(false),
                    initialOffsetY = { (it * 0.08f).toInt().coerceAtMost(24) },
                )
        },
        exit = fadeOut(TrainingMotion.microTween(reducedMotion)) +
            slideOutVertically(TrainingMotion.microTween(reducedMotion)),
    ) {
        content()
    }
}

/**
 * Smooth numeric count-up for metrics that animates only when [targetValue] actually changes,
 * avoiding replay on routine dashboard recompositions.
 */
@Composable
fun rememberAnimatedMetricFloat(
    targetValue: Float,
    key: Any = Unit,
): Float {
    val reducedMotion = TrainingTheme.reducedMotion
    val lastAnimatedTarget = rememberSaveable(key) { mutableStateOf<Float?>(null) }
    val animatable = remember {
        val initial = lastAnimatedTarget.value ?: if (reducedMotion) targetValue else 0f
        Animatable(initial)
    }

    LaunchedEffect(targetValue, reducedMotion) {
        if (reducedMotion || lastAnimatedTarget.value == targetValue) {
            animatable.snapTo(targetValue)
        } else {
            animatable.animateTo(
                targetValue = targetValue,
                animationSpec = TrainingMotion.emphasisTween(false),
            )
            lastAnimatedTarget.value = targetValue
        }
    }
    return animatable.value
}
