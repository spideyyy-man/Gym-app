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
    leadingAction: (@Composable () -> Unit)? = null,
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
                        if (leadingAction != null) {
                            leadingAction()
                        }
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
 * Disciplined monochromatic / analogous atmospheric palette for studio lighting.
 * Every color belongs to ONE unified emotional temperature — never competing crayon hues.
 */
data class CanvasAtmospherePalette(
    val baseTop: Color,
    val baseMid: Color,
    val baseBottom: Color,
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val lowerGlow: Color,
)

/**
 * Refined screen-tuned monochromatic studio moods.
 */
enum class CanvasAtmosphereMood(
    val palette: CanvasAtmospherePalette,
) {
    /** Sharp pre-dawn focus — matte carbon + restrained chartreuse key light. */
    FORGE(
        CanvasAtmospherePalette(
            baseTop = Color(0xFF090A08),
            baseMid = Color(0xFF0E110B),
            baseBottom = Color(0xFF080907),
            primaryGlow = Color(0xFFB8E600),
            secondaryGlow = Color(0xFF4D6614),
            lowerGlow = Color(0xFF7FA31A),
        ),
    ),
    /** Methodical planning — deep architectural slate + brushed arctic steel. */
    ARCHITECT(
        CanvasAtmospherePalette(
            baseTop = Color(0xFF080B10),
            baseMid = Color(0xFF0D131D),
            baseBottom = Color(0xFF07090D),
            primaryGlow = Color(0xFF7EA8D6),
            secondaryGlow = Color(0xFF2B4666),
            lowerGlow = Color(0xFF4A6F99),
        ),
    ),
    /** Warm tungsten gym iron — smoked espresso-obsidian + brushed bronze. */
    ARENA(
        CanvasAtmospherePalette(
            baseTop = Color(0xFF0C0A08),
            baseMid = Color(0xFF14100C),
            baseBottom = Color(0xFF090806),
            primaryGlow = Color(0xFFD4A359),
            secondaryGlow = Color(0xFF7A5428),
            lowerGlow = Color(0xFF9C7139),
        ),
    ),
    /** Analytical clarity & recovery — deep mineral pine + smoked eucalyptus. */
    TELEMETRY(
        CanvasAtmospherePalette(
            baseTop = Color(0xFF070D0B),
            baseMid = Color(0xFF0C1713),
            baseBottom = Color(0xFF060A09),
            primaryGlow = Color(0xFF52B788),
            secondaryGlow = Color(0xFF1E523D),
            lowerGlow = Color(0xFF367A5D),
        ),
    ),
    /** Anatomical reference studio — neutral graphite + cool titanium moonlight. */
    STUDIO(
        CanvasAtmospherePalette(
            baseTop = Color(0xFF0A0B0E),
            baseMid = Color(0xFF12141A),
            baseBottom = Color(0xFF08090B),
            primaryGlow = Color(0xFFCBD5E1),
            secondaryGlow = Color(0xFF475569),
            lowerGlow = Color(0xFF94A3B8),
        ),
    ),
    /** Athlete dossier — smoked charcoal + warm platinum sheen. */
    DOSSIER(
        CanvasAtmospherePalette(
            baseTop = Color(0xFF0B0B0C),
            baseMid = Color(0xFF131316),
            baseBottom = Color(0xFF08080A),
            primaryGlow = Color(0xFFD6D3CE),
            secondaryGlow = Color(0xFF52525B),
            lowerGlow = Color(0xFF8C8984),
        ),
    ),
}

/**
 * Architectural Studio Canvas rendered behind every screen in TRAINING.
 *
 * Uses disciplined, gallery-grade monochromatic lighting rather than scattered multi-color blobs:
 * - Deep velvety mood-tinted obsidian wash
 * - Cohesive overhead directional studio key-light dome
 * - Calm analogous shadow-fill wash for card-gap depth
 * - Restrained horizon floor reflection at the base
 * - Single subtle skylight shaft, ultra-fine milled micro-dot grid, and sparse drifting dust motes
 *
 * Smoothly transitions all tones in sync with the active Home quote via [overridePalette].
 * Strictly honors `TrainingTheme.reducedMotion` (zero running infinite animations when enabled).
 */
@Composable
fun EditorialLivingCanvasBackground(
    mood: CanvasAtmosphereMood = CanvasAtmosphereMood.FORGE,
    overridePalette: CanvasAtmospherePalette? = null,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = TrainingTheme.reducedMotion
    val targetPalette = overridePalette ?: mood.palette
    val colorAnimSpec = tween<Color>(durationMillis = if (reducedMotion) 0 else 950, easing = FastOutSlowInEasing)

    val baseTop by animateColorAsState(targetValue = targetPalette.baseTop, animationSpec = colorAnimSpec, label = "canvas_base_top")
    val baseMid by animateColorAsState(targetValue = targetPalette.baseMid, animationSpec = colorAnimSpec, label = "canvas_base_mid")
    val baseBottom by animateColorAsState(targetValue = targetPalette.baseBottom, animationSpec = colorAnimSpec, label = "canvas_base_bottom")
    val primaryGlow by animateColorAsState(targetValue = targetPalette.primaryGlow, animationSpec = colorAnimSpec, label = "canvas_primary_glow")
    val secondaryGlow by animateColorAsState(targetValue = targetPalette.secondaryGlow, animationSpec = colorAnimSpec, label = "canvas_secondary_glow")
    val lowerGlow by animateColorAsState(targetValue = targetPalette.lowerGlow, animationSpec = colorAnimSpec, label = "canvas_lower_glow")

    val breathPhase: Float
    val motePhase: Float

    if (reducedMotion) {
        breathPhase = 0.25f
        motePhase = 0.35f
    } else {
        val infinite = rememberInfiniteTransition(label = "living_canvas_atmosphere")
        val breath by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 20_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "canvas_studio_breath",
        )
        val m by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 26_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "canvas_mote_phase",
        )
        breathPhase = breath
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

        // 1. Unified velvety obsidian base tinted subtly to the active emotional temperature
        drawRect(
            brush = Brush.verticalGradient(
                0.00f to baseTop,
                0.42f to baseMid,
                0.78f to baseTop,
                1.00f to baseBottom,
            ),
        )

        val angle = breathPhase * 2.0 * PI
        val gentleShiftX = cos(angle).toFloat() * w * 0.035f
        val gentleBreath = 0.94f + 0.06f * sin(angle).toFloat()

        // 2. Architectural overhead key-light dome (broad, cohesive top-right studio illumination)
        val keyLightCenter = Offset(
            x = w * 0.72f + gentleShiftX,
            y = h * 0.06f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryGlow.copy(alpha = 0.16f * gentleBreath),
                    secondaryGlow.copy(alpha = 0.11f),
                    Color.Transparent,
                ),
                center = keyLightCenter,
                radius = w * 1.15f,
            ),
            center = keyLightCenter,
            radius = w * 1.15f,
        )

        // 3. Calm mid-canvas shadow-fill wash (strictly same monochromatic family for smooth card-gap depth)
        val fillLightCenter = Offset(
            x = w * 0.18f - gentleShiftX * 0.7f,
            y = h * 0.54f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryGlow.copy(alpha = 0.16f),
                    secondaryGlow.copy(alpha = 0.06f),
                    Color.Transparent,
                ),
                center = fillLightCenter,
                radius = w * 1.05f,
            ),
            center = fillLightCenter,
            radius = w * 1.05f,
        )

        // 4. Restrained horizon floor bounce anchored cleanly along the lower viewport edge
        val floorCenter = Offset(
            x = w * 0.56f + gentleShiftX * 0.5f,
            y = h * 0.98f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    lowerGlow.copy(alpha = 0.14f),
                    secondaryGlow.copy(alpha = 0.06f),
                    Color.Transparent,
                ),
                center = floorCenter,
                radius = w * 0.95f,
            ),
            center = floorCenter,
            radius = w * 0.95f,
        )

        // 5. Single restrained diagonal skylight wash (purely monochrome key-light tint)
        val shaftShift = sin(angle).toFloat() * w * 0.025f
        val skylight = Path().apply {
            moveTo(w * 0.42f + shaftShift, 0f)
            lineTo(w * 0.82f + shaftShift, 0f)
            lineTo(w * 0.34f + shaftShift, h)
            lineTo(-w * 0.04f + shaftShift, h)
            close()
        }
        drawPath(
            path = skylight,
            brush = Brush.verticalGradient(
                0.0f to primaryGlow.copy(alpha = 0.036f),
                0.55f to secondaryGlow.copy(alpha = 0.022f),
                1.0f to Color.Transparent,
            ),
        )

        // 6. Ultra-fine milled micro-dot grid (subtle anodized architectural texture)
        val dotSpacing = 28.dp.toPx()
        val dotRadius = 0.95.dp.toPx()
        val dotColor = primaryGlow.copy(alpha = 0.042f)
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

        // 7. Sparse, calm drifting dust motes tinted strictly to the active key light
        val moteSeeds = floatArrayOf(0.14f, 0.31f, 0.48f, 0.66f, 0.83f, 0.24f, 0.74f)
        moteSeeds.forEachIndexed { idx, xNorm ->
            val yNorm = ((idx * 0.163f + 1f - motePhase) % 1f + 1f) % 1f
            val swayX = sin((motePhase * 2.0 * PI) + idx * 1.4).toFloat() * 8.dp.toPx()
            val moteCenter = Offset(x = w * xNorm + swayX, y = h * yNorm)
            val edgeFade = sin(yNorm * PI).toFloat().coerceIn(0f, 1f)
            val tint = if (idx % 2 == 0) primaryGlow else Color.White
            drawCircle(
                color = tint.copy(alpha = 0.12f * edgeFade),
                radius = (1.15f + (idx % 2) * 0.45f).dp.toPx(),
                center = moteCenter,
            )
        }
    }
}

/**
 * Cohesive athlete identity & unit pill for top-level screen headers, replacing anonymous person icons.
 * Displays initials + active weight unit (e.g. `MV · KG`) inside a 48dp accessible frosted-glass touch target.
 */
@Composable
fun AthleteProfilePillButton(
    displayName: String,
    unitLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val initials = remember(displayName) {
        displayName
            .trim()
            .split(" ")
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "TR" }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .pressableScale(interactionSource, pressedScale = 0.90f, pressDepthDp = 1.dp)
            .clip(RoundedCornerShape(50))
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(colors.glassSurface)
                .border(1.dp, colors.accent.copy(alpha = 0.55f), RoundedCornerShape(50))
                .padding(start = 5.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(colors.accentSubtle)
                    .border(1.dp, colors.accent.copy(alpha = 0.7f), CircleShape),
            ) {
                Text(
                    text = initials,
                    style = TrainingMonoStyles.microCaption,
                    color = colors.accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Text(
                text = unitLabel.uppercase(),
                style = TrainingMonoStyles.microCaption,
                color = colors.primaryText,
                maxLines = 1,
            )
        }
    }
}


