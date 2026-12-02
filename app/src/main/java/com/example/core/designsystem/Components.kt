package com.example.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TrainingTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ActionButtonState {
    IDLE,
    LOADING,
    SUCCESS,
}

/**
 * Signature Editorial Athletic Primary CTA (3.0).
 * - High-voltage acid-lime (#D9FF57) machined pill with breathing ambient bloom
 * - Subtle diagonal metallic sheen sweep (respects reducedMotion)
 * - Underdamped spring press + tactile haptic feedback + animated trailing emblem nudge
 * - Smooth scale+fade state choreography across IDLE / LOADING / SUCCESS
 */
@Composable
fun TrainingPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonState: ActionButtonState = ActionButtonState.IDLE,
    loadingText: String = text,
    successText: String = text,
    trailingIcon: ImageVector? = Icons.AutoMirrored.Filled.ArrowForward,
    enabled: Boolean = true,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isClickable = enabled && buttonState == ActionButtonState.IDLE

    val sheenProgress = rememberMetallicSheenProgress(enabled = enabled && buttonState == ActionButtonState.IDLE)

    val glowAlpha = if (reducedMotion || !enabled) {
        0.72f
    } else {
        val infinite = rememberInfiniteTransition(label = "primary_cta_glow")
        val value by infinite.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "cta_glow_pulse",
        )
        value
    }

    val iconNudgePx by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) with(density) { 4.dp.toPx() } else 0f,
        animationSpec = TrainingMotion.tactileSpring(reducedMotion),
        label = "primary_icon_nudge",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 1.14f else 1f,
        animationSpec = TrainingMotion.tactileSpring(reducedMotion),
        label = "primary_icon_scale",
    )

    Button(
        onClick = {
            if (isClickable) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            disabledContainerColor = colors.elevatedSurface,
            disabledContentColor = colors.mutedText,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .drawBehind {
                if (enabled) {
                    val boostedAlpha = if (isPressed) 1f else glowAlpha
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.accentGlow.copy(alpha = colors.accentGlow.alpha * boostedAlpha), Color.Transparent),
                            center = Offset(size.width / 2f, size.height * 0.65f),
                            radius = size.width * 0.72f,
                        ),
                        topLeft = Offset(-8.dp.toPx(), 4.dp.toPx()),
                        size = Size(size.width + 16.dp.toPx(), size.height + 12.dp.toPx()),
                        cornerRadius = CornerRadius(22.dp.toPx()),
                    )
                }
            }
            .pressableScale(interactionSource, pressedScale = 0.955f, pressDepthDp = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .drawWithContent {
                drawContent()
                if (sheenProgress in -0.25f..1.25f) {
                    val bandWidth = size.width * 0.28f
                    val startX = sheenProgress * (size.width + bandWidth * 2f) - bandWidth
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.24f),
                                Color.Transparent,
                            ),
                            start = Offset(startX, 0f),
                            end = Offset(startX + bandWidth, size.height),
                        ),
                    )
                }
            },
    ) {
        AnimatedContent(
            targetState = buttonState,
            transitionSpec = {
                (fadeIn(TrainingMotion.microTween(reducedMotion)) +
                    scaleIn(TrainingMotion.popSpring(reducedMotion), initialScale = 0.9f)) togetherWith
                    (fadeOut(TrainingMotion.microTween(reducedMotion)) +
                        scaleOut(TrainingMotion.microTween(reducedMotion), targetScale = 0.92f))
            },
            label = "primary_cta_state",
        ) { state ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                when (state) {
                    ActionButtonState.LOADING -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.2.dp,
                            color = colors.onAccent,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = loadingText.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    ActionButtonState.SUCCESS -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(colors.onAccent.copy(alpha = 0.16f)),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = successText.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    ActionButtonState.IDLE -> {
                        Text(
                            text = text.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (trailingIcon != null) {
                            Spacer(modifier = Modifier.width(12.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(26.dp)
                                    .graphicsLayer {
                                        translationX = iconNudgePx
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                                    .clip(CircleShape)
                                    .background(colors.onAccent.copy(alpha = 0.14f)),
                            ) {
                                Icon(
                                    imageVector = trailingIcon,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Secondary editorial action button (3.0) — machined dark glass pill with luminous
 * accent border bloom on press, spring scale physics, animated leading icon, and haptics.
 */
@Composable
fun TrainingSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled -> colors.divider
            isPressed -> colors.accent.copy(alpha = 0.72f)
            else -> colors.glassBorder
        },
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "secondary_btn_border",
    )
    val containerColor by animateColorAsState(
        targetValue = if (isPressed && enabled) colors.elevatedSurface else colors.glassSurface,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "secondary_btn_container",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 1.14f else 1f,
        animationSpec = TrainingMotion.tactileSpring(reducedMotion),
        label = "secondary_btn_icon_scale",
    )

    OutlinedButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = colors.primaryText,
            disabledContentColor = colors.mutedText,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .pressableScale(interactionSource, pressedScale = 0.96f, pressDepthDp = 1.5.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (isPressed && enabled) colors.accent else colors.primaryText,
                modifier = Modifier
                    .size(17.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Reusable 48dp machined tactile icon button with spring press bounce, optional directional
 * nudge, glowing border feedback on press, and haptic tick.
 */
@Composable
fun TrainingTactileIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = TrainingTheme.colors.secondarySurface,
    iconTint: Color = TrainingTheme.colors.primaryText,
    pressedTint: Color = TrainingTheme.colors.accent,
    buttonSize: Dp = 38.dp,
    iconSize: Dp = 19.dp,
    horizontalNudgeDp: Dp = 0.dp,
    showBorder: Boolean = true,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val animatedTint by animateColorAsState(
        targetValue = if (isPressed) pressedTint else iconTint,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "tactile_icon_tint",
    )
    val animatedBorder by animateColorAsState(
        targetValue = if (isPressed) pressedTint.copy(alpha = 0.55f) else colors.divider,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "tactile_icon_border",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .pressableScale(
                interactionSource = interactionSource,
                pressedScale = 0.88f,
                pressDepthDp = 1.dp,
                horizontalNudgeDp = horizontalNudgeDp,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(buttonSize)
                .clip(CircleShape)
                .background(containerColor)
                .then(
                    if (showBorder) Modifier.border(1.dp, animatedBorder, CircleShape) else Modifier,
                ),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = animatedTint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * Editorial section header: minimal tracked overline with animated right-aligned hairline action.
 */
@Composable
fun EditorialSectionHeader(
    eyebrow: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionTestTag: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val arrowNudgePx by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) with(density) { 4.dp.toPx() } else 0f,
        animationSpec = TrainingMotion.tactileSpring(reducedMotion),
        label = "section_action_arrow_nudge",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
            )
            Spacer(modifier = Modifier.width(9.dp))
            Text(
                text = eyebrow.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (actionLabel != null && onActionClick != null) {
            val tagModifier = if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = tagModifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .pressableScale(interactionSource, pressedScale = 0.94f, pressDepthDp = 1.dp)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onActionClick()
                        },
                    )
                    .padding(horizontal = 8.dp),
            ) {
                Text(
                    text = actionLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isPressed) colors.accent else colors.primaryText,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier
                        .size(14.dp)
                        .graphicsLayer { translationX = arrowNudgePx },
                )
            }
        }
    }
}

/**
 * Crisp glass/pill status badge with optional live pulsing radar dot.
 */
@Composable
fun EditorialStatusTag(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingDotColor: Color? = null,
    borderColor: Color? = null,
    pulseDot: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .then(
                if (borderColor != null) {
                    Modifier.border(1.dp, borderColor, RoundedCornerShape(50))
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        if (leadingDotColor != null) {
            if (pulseDot) {
                PulsingStatusDot(color = leadingDotColor, dotSize = 6.dp, pulseScale = 2.1f)
                Spacer(modifier = Modifier.width(4.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(leadingDotColor),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
        }
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Crystal-clear magazine-cover photographic backdrop.
 * Keeps the upper/center photographic subject unobstructed and luminous while smoothly
 * melting the baseline into the #10110F obsidian canvas.
 */
@Composable
fun EditorialImageBackdrop(
    @DrawableRes imageResId: Int?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    accentOverlayTint: Color = Color.Transparent,
) {
    val colors = TrainingTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        colors.elevatedSurface,
                        colors.secondarySurface,
                        colors.background,
                    ),
                ),
            ),
    ) {
        if (imageResId != null && imageResId != 0) {
            Image(
                painter = painterResource(id = imageResId),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (accentOverlayTint != Color.Transparent) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(accentOverlayTint),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to colors.background.copy(alpha = 0.68f),
                        0.18f to colors.background.copy(alpha = 0.22f),
                        0.38f to Color.Transparent,
                        0.58f to colors.background.copy(alpha = 0.35f),
                        0.80f to colors.background.copy(alpha = 0.88f),
                        1.00f to colors.background,
                    ),
                ),
        )
    }
}

/**
 * Custom Canvas WHOOP-inspired precision radial arc gauge (240° sweep) with luminous
 * leading telemetry beacon dot at the tip of the active arc.
 */
@Composable
fun ConsistencyRadialGauge(
    fraction: Float?, // null when zero elapsed opportunities
    size: Dp = 84.dp,
    modifier: Modifier = Modifier,
    centerContent: @Composable () -> Unit,
) {
    val colors = TrainingTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 6.5.dp.toPx()
            val inset = strokePx / 2f + 2.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            val startAngle = 150f
            val sweepTotal = 240f

            // Base dark track
            drawArc(
                color = colors.elevatedSurface,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Active luminous acid-lime arc + luminous leading tip beacon
            if (fraction != null && fraction > 0f) {
                val clamped = fraction.coerceIn(0.03f, 1f)
                val activeSweep = sweepTotal * clamped
                drawArc(
                    color = colors.accentGlow,
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx + 5.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    color = colors.accent,
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )

                val endAngleRad = (startAngle + activeSweep) * (PI / 180.0)
                val radius = arcSize.width / 2f
                val tipX = center.x + (radius * cos(endAngleRad)).toFloat()
                val tipY = center.y + (radius * sin(endAngleRad)).toFloat()
                drawCircle(
                    color = colors.primaryText,
                    radius = strokePx * 0.34f,
                    center = Offset(tipX, tipY),
                )
            }
        }
        centerContent()
    }
}

/**
 * Custom Canvas 7-day external tonnage spark-bar telemetry strip with staggered
 * rise-in animation on load/update and luminous accent glow on Today's bar.
 */
@Composable
fun WeeklyVolumeSparkBars(
    values: List<Double>,
    todayIndex: Int,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val maxVal = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)

    val revealProgress = remember(values) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(values, reducedMotion) {
        if (reducedMotion) {
            revealProgress.snapTo(1f)
        } else {
            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = TrainingMotion.emphasisTween(false),
            )
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp),
    ) {
        if (values.isEmpty()) return@Canvas
        val count = values.size
        val gap = 6.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4.dp.toPx())
        val corner = CornerRadius(3.5.dp.toPx())
        val globalT = revealProgress.value

        values.forEachIndexed { idx, v ->
            val left = idx * (barWidth + gap)
            drawRoundRect(
                color = colors.elevatedSurface.copy(alpha = 0.7f),
                topLeft = Offset(left, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = corner,
            )
            if (v > 0.0) {
                val staggerStart = (idx * 0.06f).coerceAtMost(0.36f)
                val localT = ((globalT - staggerStart) / (1f - staggerStart)).coerceIn(0f, 1f)
                val targetHeight = ((v / maxVal).toFloat().coerceIn(0.18f, 1f)) * size.height
                val barHeight = (targetHeight * localT).coerceAtLeast(2.dp.toPx())
                val isToday = idx == todayIndex

                if (isToday) {
                    drawRoundRect(
                        color = colors.accentGlow,
                        topLeft = Offset(left - 1.5.dp.toPx(), size.height - barHeight - 1.5.dp.toPx()),
                        size = Size(barWidth + 3.dp.toPx(), barHeight + 3.dp.toPx()),
                        cornerRadius = CornerRadius(4.5.dp.toPx()),
                    )
                }

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = if (isToday) {
                            listOf(colors.accent, colors.accent.copy(alpha = 0.82f))
                        } else {
                            listOf(colors.accent.copy(alpha = 0.78f), colors.accent.copy(alpha = 0.42f))
                        },
                        startY = size.height - barHeight,
                        endY = size.height,
                    ),
                    topLeft = Offset(left, size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = corner,
                )
            }
        }
    }
}

@Composable
fun EditorialDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = TrainingTheme.colors.divider,
    )
}
