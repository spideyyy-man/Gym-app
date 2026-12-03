package com.example.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cohesive Cinematic Dark Athletic Header Banner used across internal destinations
 * (Progress, Plans, Workout Log, Explore, Profile).
 *
 * - Subtle Ken Burns breathing zoom on bespoke photography (honors reducedMotion)
 * - Directional obsidian scrim keeping steel/barbell art dramatic on the right and text crisp on the left
 * - Precision top acid-lime light hairline and animated accent pulse
 */
@Composable
fun EditorialScreenHeroBanner(
    @DrawableRes imageRes: Int,
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleTestTag: String? = null,
    minHeight: Dp = 148.dp,
    badgeContent: (@Composable () -> Unit)? = null,
    trailingActions: (@Composable RowScope.() -> Unit)? = null,
    bottomSlot: (@Composable () -> Unit)? = null,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion

    val kenBurnsScale = if (reducedMotion) {
        1.03f
    } else {
        val infinite = rememberInfiniteTransition(label = "hero_banner_kb")
        val value by infinite.animateFloat(
            initialValue = 1.01f,
            targetValue = 1.075f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "banner_zoom",
        )
        value
    }

    Surface(
        color = colors.secondarySurface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.72f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = minHeight),
        ) {
            // Bespoke dark athletic photography with subtle breathing zoom
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.CenterEnd,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        scaleX = kenBurnsScale
                        scaleY = kenBurnsScale
                    },
            )

            // Directional left-to-right obsidian veil so text pops effortlessly
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to colors.background.copy(alpha = 0.94f),
                            0.52f to colors.background.copy(alpha = 0.78f),
                            0.85f to colors.background.copy(alpha = 0.36f),
                            1.0f to colors.background.copy(alpha = 0.22f),
                        ),
                    ),
            )

            // Soft bottom fade grounding any embedded controls
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.65f to colors.background.copy(alpha = 0.18f),
                            1.0f to colors.background.copy(alpha = 0.82f),
                        ),
                    ),
            )

            // Top precision acid-lime hairline
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                colors.accent.copy(alpha = 0.85f),
                                colors.accent.copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(13.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.accent),
                        )
                        Text(
                            text = eyebrow.uppercase(),
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (trailingActions != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            content = trailingActions,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (titleTestTag != null) Modifier.testTag(titleTestTag) else Modifier,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (badgeContent != null) {
                        Spacer(modifier = Modifier.width(10.dp))
                        badgeContent()
                    }
                }

                if (bottomSlot != null) {
                    bottomSlot()
                }
            }
        }
    }
}

/**
 * Liquid Spring-Animated Sliding Pill Segmented Control.
 * Glides a glowing acid-lime pill smoothly beneath the active option with haptic feedback.
 */
@Composable
fun <T> KineticSlidingSegmentedBar(
    options: List<T>,
    selectedOption: T,
    labelOf: (T) -> String,
    testTagOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val selectedIndex = options.indexOf(selectedOption).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.secondarySurface.copy(alpha = 0.92f))
            .border(1.dp, colors.divider, RoundedCornerShape(14.dp))
            .padding(3.dp),
    ) {
        val count = options.size.coerceAtLeast(1)
        val segmentWidth = maxWidth / count
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = TrainingMotion.popSpring(reducedMotion),
            label = "kinetic_segment_offset",
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .drawBehind {
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.accent.copy(alpha = 0.30f), Color.Transparent),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.width * 0.7f,
                        ),
                        cornerRadius = CornerRadius(11.dp.toPx()),
                    )
                }
                .clip(RoundedCornerShape(11.dp))
                .background(colors.accent),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEach { item ->
                val isSelected = item == selectedOption
                val interaction = remember { MutableInteractionSource() }
                val fg by animateColorAsState(
                    targetValue = if (isSelected) colors.onAccent else colors.secondaryText,
                    animationSpec = TrainingMotion.microTween(reducedMotion),
                    label = "kinetic_seg_fg_${labelOf(item)}",
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pressableScale(interaction, pressedScale = 0.94f, pressDepthDp = 1.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .clickable(
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            role = Role.Tab,
                            onClick = {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(item)
                                }
                            },
                        )
                        .testTag(testTagOf(item)),
                ) {
                    Text(
                        text = labelOf(item),
                        style = TrainingMonoStyles.microCaption,
                        color = fg,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Celebratory floating Sign-In / Sign-Up Success Banner displayed cleanly over the app shell
 * immediately after authentication succeeds.
 */
@Composable
fun FloatingAuthSuccessBanner(
    visible: Boolean,
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion

    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) {
            fadeIn(tween(0))
        } else {
            slideInVertically(TrainingMotion.popSpring(false)) { it + 40 } +
                fadeIn(TrainingMotion.microTween(false)) +
                scaleIn(TrainingMotion.popSpring(false), initialScale = 0.94f)
        },
        exit = if (reducedMotion) {
            fadeOut(tween(0))
        } else {
            slideOutVertically(TrainingMotion.microTween(false)) { it + 40 } +
                fadeOut(TrainingMotion.microTween(false))
        },
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Surface(
            color = colors.elevatedSurface.copy(alpha = 0.97f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.2.dp, colors.accent.copy(alpha = 0.78f)),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onDismiss)
                .testTag("auth_welcome_toast_banner"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.accent),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Success",
                        tint = colors.onAccent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title.uppercase(),
                        style = TrainingMonoStyles.microCaption,
                        color = colors.accent,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Dismiss notification",
                    tint = colors.mutedText,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * Subtle screen-tuned ambient color palette for the living atmospheric studio canvas.
 */
enum class CanvasAtmosphereMood(
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val lowerGlow: Color,
) {
    FORGE(
        primaryGlow = Color(0xFFC8FF00),
        secondaryGlow = Color(0xFF3B82F6),
        lowerGlow = Color(0xFF22C55E),
    ),
    ARCHITECT(
        primaryGlow = Color(0xFF60A5FA),
        secondaryGlow = Color(0xFFC8FF00),
        lowerGlow = Color(0xFF6366F1),
    ),
    ARENA(
        primaryGlow = Color(0xFFC8FF00),
        secondaryGlow = Color(0xFFF59E0B),
        lowerGlow = Color(0xFF38BDF8),
    ),
    TELEMETRY(
        primaryGlow = Color(0xFF34D399),
        secondaryGlow = Color(0xFFC8FF00),
        lowerGlow = Color(0xFF3B82F6),
    ),
    STUDIO(
        primaryGlow = Color(0xFF38BDF8),
        secondaryGlow = Color(0xFFA3E635),
        lowerGlow = Color(0xFF818CF8),
    ),
    DOSSIER(
        primaryGlow = Color(0xFFE2E8F0),
        secondaryGlow = Color(0xFFC8FF00),
        lowerGlow = Color(0xFF475569),
    ),
}

/**
 * Living Architectural Studio Canvas rendered behind every screen in TRAINING.
 *
 * Replaces flat solid black gaps between cards with layered obsidian-slate tonal depth,
 * multi-zone drifting ambient light blooms (top, mid, and lower viewport), diagonal skylight
 * beams, a precision telemetry micro-dot matrix, and subtle rising chalk-dust motes.
 *
 * Strictly honors `TrainingTheme.reducedMotion` (zero running infinite animations when enabled).
 */
@Composable
fun EditorialLivingCanvasBackground(
    mood: CanvasAtmosphereMood = CanvasAtmosphereMood.FORGE,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = TrainingTheme.reducedMotion

    val primaryGlow by animateColorAsState(
        targetValue = mood.primaryGlow,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 900),
        label = "canvas_primary_glow",
    )
    val secondaryGlow by animateColorAsState(
        targetValue = mood.secondaryGlow,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 900),
        label = "canvas_secondary_glow",
    )
    val lowerGlow by animateColorAsState(
        targetValue = mood.lowerGlow,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 900),
        label = "canvas_lower_glow",
    )

    val driftA: Float
    val driftB: Float
    val motePhase: Float

    if (reducedMotion) {
        driftA = 0.25f
        driftB = 0.60f
        motePhase = 0.35f
    } else {
        val infinite = rememberInfiniteTransition(label = "living_canvas_atmosphere")
        val a by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "canvas_drift_a",
        )
        val b by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 26_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "canvas_drift_b",
        )
        val m by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "canvas_mote_phase",
        )
        driftA = a
        driftB = b
        motePhase = m
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("editorial_living_canvas_background"),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // 1. Rich obsidian-slate architectural depth gradient (replaces dead flat black)
        drawRect(
            brush = Brush.verticalGradient(
                0.00f to Color(0xFF0B0E14),
                0.35f to Color(0xFF10151F),
                0.70f to Color(0xFF0C1018),
                1.00f to Color(0xFF0A0D13),
            ),
        )

        val angleA = (driftA * 2.0 * PI)
        val angleB = (driftB * 2.0 * PI)

        // 2. Upper-right breathing studio accent bloom
        val topOrbCenter = Offset(
            x = w * (0.82f + 0.10f * cos(angleA).toFloat()),
            y = h * (0.14f + 0.06f * sin(angleA).toFloat()),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryGlow.copy(alpha = 0.14f),
                    primaryGlow.copy(alpha = 0.05f),
                    Color.Transparent,
                ),
                center = topOrbCenter,
                radius = w * 0.88f,
            ),
            center = topOrbCenter,
            radius = w * 0.88f,
        )

        // 3. Mid-left cool architectural steel-cobalt bloom (lights up card gaps mid-page)
        val midOrbCenter = Offset(
            x = w * (0.14f + 0.11f * sin(angleB).toFloat()),
            y = h * (0.52f + 0.08f * cos(angleB).toFloat()),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryGlow.copy(alpha = 0.14f),
                    secondaryGlow.copy(alpha = 0.05f),
                    Color.Transparent,
                ),
                center = midOrbCenter,
                radius = w * 0.92f,
            ),
            center = midOrbCenter,
            radius = w * 0.92f,
        )

        // 4. Lower-right studio floor rim bloom (keeps the bottom of long pages alive)
        val lowerOrbCenter = Offset(
            x = w * (0.84f - 0.12f * cos(angleB).toFloat()),
            y = h * (0.86f + 0.05f * sin(angleA).toFloat()),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    lowerGlow.copy(alpha = 0.13f),
                    lowerGlow.copy(alpha = 0.04f),
                    Color.Transparent,
                ),
                center = lowerOrbCenter,
                radius = w * 0.85f,
            ),
            center = lowerOrbCenter,
            radius = w * 0.85f,
        )

        // 5. Soft angled concrete-gym skylight shafts sweeping diagonally across the canvas
        val beamShift = sin(angleA).toFloat() * w * 0.04f
        val shaft1 = Path().apply {
            moveTo(w * 0.18f + beamShift, 0f)
            lineTo(w * 0.44f + beamShift, 0f)
            lineTo(w * 0.06f + beamShift, h)
            lineTo(-w * 0.18f + beamShift, h)
            close()
        }
        drawPath(
            path = shaft1,
            brush = Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = 0.032f),
                0.5f to primaryGlow.copy(alpha = 0.024f),
                1.0f to Color.Transparent,
            ),
        )

        val shaft2 = Path().apply {
            moveTo(w * 0.72f - beamShift, 0f)
            lineTo(w * 0.98f - beamShift, 0f)
            lineTo(w * 0.56f - beamShift, h)
            lineTo(w * 0.34f - beamShift, h)
            close()
        }
        drawPath(
            path = shaft2,
            brush = Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.45f to secondaryGlow.copy(alpha = 0.030f),
                1.0f to Color.White.copy(alpha = 0.018f),
            ),
        )

        // 6. Precision architectural telemetry micro-dot matrix (crisp, subtle tactile grid)
        val dotSpacing = 26.dp.toPx()
        val dotRadius = 1.05.dp.toPx()
        val dotColor = Color(0xFFE2E8F0).copy(alpha = 0.065f)
        var y = dotSpacing * 0.5f
        while (y < h) {
            var x = dotSpacing * 0.5f
            while (x < w) {
                drawCircle(
                    color = dotColor,
                    radius = dotRadius,
                    center = Offset(x, y),
                )
                x += dotSpacing
            }
            y += dotSpacing
        }

        // 7. Delicate rising atmospheric chalk-dust motes
        val moteSeeds = floatArrayOf(0.08f, 0.17f, 0.29f, 0.41f, 0.53f, 0.64f, 0.76f, 0.88f, 0.23f, 0.71f)
        moteSeeds.forEachIndexed { idx, xNorm ->
            val yNorm = ((idx * 0.137f + 1f - motePhase) % 1f + 1f) % 1f
            val swayX = sin((motePhase * 2.0 * PI) + idx * 1.3).toFloat() * 10.dp.toPx()
            val moteCenter = Offset(x = w * xNorm + swayX, y = h * yNorm)
            val edgeFade = sin(yNorm * PI).toFloat().coerceIn(0f, 1f)
            val tint = if (idx % 3 == 0) primaryGlow else Color.White
            drawCircle(
                color = tint.copy(alpha = 0.16f * edgeFade),
                radius = (1.3f + (idx % 3) * 0.55f).dp.toPx(),
                center = moteCenter,
            )
        }
    }
}

