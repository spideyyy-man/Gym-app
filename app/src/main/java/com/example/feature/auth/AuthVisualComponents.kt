package com.example.feature.auth

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.PulsingStatusDot
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.pressableScale
import com.example.data.local.SampleDataSeeder
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class AuthMode {
    SIGN_UP,
    SIGN_IN,
    RECOVERY,
}

/**
 * Full-bleed living dark athletic backdrop for AuthScreen:
 * - Crossfades bespoke high-contrast photography per auth mode
 * - Subtle Ken Burns breathing zoom + scroll parallax
 * - Floating chalk-dust embers & glowing acid-lime ambient aura canvas
 * - Deep editorial gradient scrim preserving upper photography while guaranteeing crisp form legibility
 */
@Composable
internal fun AuthCinematicBackdrop(
    @DrawableRes backdropRes: Int,
    scrollOffsetPx: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors

    val kenBurnsScale: Float
    val kenBurnsPanX: Float
    val particlePhase: Float
    val auraPulse: Float

    if (reducedMotion) {
        kenBurnsScale = 1.03f
        kenBurnsPanX = 0f
        particlePhase = 0f
        auraPulse = 0.65f
    } else {
        val infinite = rememberInfiniteTransition(label = "auth_cinematic_stage")
        val scaleAnim by infinite.animateFloat(
            initialValue = 1.02f,
            targetValue = 1.11f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 15_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "auth_kb_scale",
        )
        val panAnim by infinite.animateFloat(
            initialValue = -14f,
            targetValue = 14f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 19_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "auth_kb_pan",
        )
        val particlesAnim by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9_500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "auth_chalk_particles",
        )
        val auraAnim by infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4_200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "auth_aura_pulse",
        )
        kenBurnsScale = scaleAnim
        kenBurnsPanX = panAnim
        particlePhase = particlesAnim
        auraPulse = auraAnim
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Crossfade(
            targetState = backdropRes,
            animationSpec = tween(durationMillis = if (reducedMotion) 0 else 650),
            label = "auth_backdrop_crossfade",
        ) { resId ->
            Image(
                painter = painterResource(id = resId),
                contentDescription = "Dark editorial athletic training studio backdrop",
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = kenBurnsScale
                        scaleY = kenBurnsScale
                        translationX = kenBurnsPanX
                        translationY = -(scrollOffsetPx * 0.24f).coerceAtMost(140f)
                    }
                    .testTag("auth_hero_artwork"),
            )
        }

        // Layered obsidian vignette: crystal-clear photography at top, velvety dark readability below
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to colors.background.copy(alpha = 0.42f),
                        0.20f to colors.background.copy(alpha = 0.18f),
                        0.44f to colors.background.copy(alpha = 0.72f),
                        0.66f to colors.background.copy(alpha = 0.94f),
                        1.0f to colors.background,
                    ),
                ),
        )

        // Subtle atmospheric acid-lime rim aura + drifting chalk embers + tactical reticle ticks
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Breathing volt-lime ambient glow halo near the upper-center seam
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.accent.copy(alpha = 0.13f * auraPulse),
                        colors.accent.copy(alpha = 0.03f * auraPulse),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.24f),
                    radius = size.width * 0.78f,
                ),
                radius = size.width * 0.78f,
                center = Offset(size.width * 0.82f, size.height * 0.24f),
            )

            // Secondary subtle steel-lime floor bloom behind CTA zone
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.accent.copy(alpha = 0.07f * auraPulse),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.76f),
                    radius = size.width * 0.65f,
                ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.18f, size.height * 0.76f),
            )

            // Delicate floating chalk dust embers rising through the overhead light shaft
            if (!reducedMotion) {
                val particleSeeds = listOf(
                    Triple(0.24f, 0.12f, 2.2f),
                    Triple(0.37f, 0.45f, 1.8f),
                    Triple(0.46f, 0.78f, 2.6f),
                    Triple(0.51f, 0.28f, 1.5f),
                    Triple(0.58f, 0.61f, 2.3f),
                    Triple(0.64f, 0.19f, 1.7f),
                    Triple(0.71f, 0.85f, 2.0f),
                    Triple(0.31f, 0.67f, 1.4f),
                    Triple(0.42f, 0.92f, 2.1f),
                    Triple(0.55f, 0.05f, 1.9f),
                    Triple(0.68f, 0.48f, 1.6f),
                    Triple(0.77f, 0.34f, 2.4f),
                )
                val activeBandHeight = size.height * 0.56f
                particleSeeds.forEachIndexed { idx, (xRatio, yOffset, radiusDp) ->
                    val yProgress = (yOffset - particlePhase + 1f) % 1f
                    val yPos = yProgress * activeBandHeight
                    val driftX = sin((particlePhase * 2f * PI + idx * 0.9).toFloat()) * 12.dp.toPx()
                    val xPos = size.width * xRatio + driftX
                    val verticalFade = sin(yProgress * PI).toFloat().coerceIn(0f, 1f)
                    val isAccentEmber = idx % 4 == 0
                    val particleColor = if (isAccentEmber) colors.accent else colors.primaryText
                    drawCircle(
                        color = particleColor.copy(alpha = (if (isAccentEmber) 0.42f else 0.26f) * verticalFade),
                        radius = radiusDp.dp.toPx(),
                        center = Offset(xPos, yPos),
                    )
                }
            }
        }
    }
}

/**
 * Animated Kinetic Crest + Live Telemetry Equalizer + Brand Wordmark.
 * Inspired by WHOOP precision rings and Dribbble pulse-stroke intros.
 */
@Composable
internal fun AuthKineticBrandHeader(
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors

    val orbitalRotation: Float
    val eqPhase: Float
    if (reducedMotion) {
        orbitalRotation = 25f
        eqPhase = 0.5f
    } else {
        val infinite = rememberInfiniteTransition(label = "auth_kinetic_crest")
        val rot by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8_500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "crest_orbit",
        )
        val eq by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "crest_eq",
        )
        orbitalRotation = rot
        eqPhase = eq
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Custom animated machined kinetic barbell crest
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.secondarySurface.copy(alpha = 0.85f))
                    .testTag("auth_kinetic_crest"),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 2.dp.toPx()
                    val inset = strokePx + 2.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)

                    // Subtle machined base track
                    drawArc(
                        color = colors.glassBorder,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = 1.2.dp.toPx()),
                    )

                    // Rotating high-voltage acid-lime orbital energy arc
                    rotate(degrees = orbitalRotation) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to Color.Transparent,
                                0.25f to colors.accent.copy(alpha = 0.25f),
                                0.52f to colors.accent,
                                0.62f to Color.Transparent,
                                1.0f to Color.Transparent,
                            ),
                            startAngle = -90f,
                            sweepAngle = 215f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }

                    // Minimalist geometric barbell monogram in center
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val barHalf = size.width * 0.22f
                    drawLine(
                        color = colors.primaryText,
                        start = Offset(cx - barHalf, cy),
                        end = Offset(cx + barHalf, cy),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    // Left & right machined bumper plates
                    drawLine(
                        color = colors.accent,
                        start = Offset(cx - barHalf * 0.72f, cy - 6.dp.toPx()),
                        end = Offset(cx - barHalf * 0.72f, cy + 6.dp.toPx()),
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = colors.accent,
                        start = Offset(cx + barHalf * 0.72f, cy - 6.dp.toPx()),
                        end = Offset(cx + barHalf * 0.72f, cy + 6.dp.toPx()),
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "TRAINING",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.primaryText,
                )
                Text(
                    text = "ATHLETIC PERFORMANCE VAULT",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.accent.copy(alpha = 0.9f),
                )
            }
        }

        // Live Kinetic Telemetry Pill (Animated equalizer bars + status)
        Surface(
            color = colors.glassSurface,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.32f)),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            ) {
                Canvas(modifier = Modifier.size(width = 16.dp, height = 12.dp)) {
                    val barCount = 4
                    val gap = 2.dp.toPx()
                    val barW = (size.width - gap * (barCount - 1)) / barCount
                    for (i in 0 until barCount) {
                        val hFrac = if (reducedMotion) {
                            listOf(0.45f, 0.85f, 0.65f, 0.95f)[i]
                        } else {
                            0.32f + 0.68f * ((sin(eqPhase + i * 1.15f) + 1f) / 2f)
                        }
                        val barH = size.height * hFrac
                        drawRoundRect(
                            color = colors.accent,
                            topLeft = Offset(i * (barW + gap), size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                        )
                    }
                }
                Text(
                    text = "LOCAL VAULT",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.primaryText,
                )
            }
        }
    }
}

/**
 * Liquid Sliding-Pill Mode Switcher between NEW ATHLETE (Sign Up) and EXISTING (Sign In).
 * Uses spring-animated pill offset gliding cleanly underneath the active segment.
 */
@Composable
internal fun AuthSlidingModeSwitcher(
    mode: AuthMode,
    onSelectMode: (AuthMode) -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val isSignUp = mode == AuthMode.SIGN_UP

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.secondarySurface.copy(alpha = 0.84f))
            .border(1.dp, colors.glassBorder, RoundedCornerShape(16.dp))
            .padding(4.dp),
    ) {
        val segmentWidth = maxWidth / 2f
        val pillOffset by animateDpAsState(
            targetValue = if (isSignUp) 0.dp else segmentWidth,
            animationSpec = TrainingMotion.popSpring(reducedMotion),
            label = "auth_sliding_pill_offset",
        )

        // Sliding glowing acid-lime active pill
        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .drawBehind {
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.accent.copy(alpha = 0.35f), Color.Transparent),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.width * 0.72f,
                        ),
                        cornerRadius = CornerRadius(14.dp.toPx()),
                    )
                }
                .clip(RoundedCornerShape(12.dp))
                .background(colors.accent),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            SlidingSegmentLabel(
                icon = Icons.Filled.PersonAdd,
                title = "NEW ATHLETE",
                subtitle = "Create Account",
                selected = isSignUp,
                reducedMotion = reducedMotion,
                onClick = { onSelectMode(AuthMode.SIGN_UP) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auth_mode_signup"),
            )
            SlidingSegmentLabel(
                icon = Icons.AutoMirrored.Filled.Login,
                title = "EXISTING",
                subtitle = "Sign In",
                selected = !isSignUp,
                reducedMotion = reducedMotion,
                onClick = { onSelectMode(AuthMode.SIGN_IN) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auth_mode_signin"),
            )
        }
    }
}

@Composable
private fun SlidingSegmentLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val titleColor by animateColorAsState(
        targetValue = if (selected) colors.onAccent else colors.primaryText,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "seg_title_$title",
    )
    val subColor by animateColorAsState(
        targetValue = if (selected) colors.onAccent.copy(alpha = 0.78f) else colors.mutedText,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "seg_sub_$title",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected && !reducedMotion) 1.12f else 0.94f,
        animationSpec = TrainingMotion.popSpring(reducedMotion),
        label = "seg_icon_$title",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .pressableScale(interactionSource, pressedScale = 0.95f, pressDepthDp = 1.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = titleColor,
            modifier = Modifier
                .size(17.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        Spacer(modifier = Modifier.width(7.dp))
        Column(horizontalAlignment = Alignment.Start) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = TrainingMonoStyles.microCaption,
                color = subColor,
                maxLines = 1,
            )
        }
    }
}

/**
 * Frosted obsidian glassmorphic form container with:
 * - Animated rotating specular rim shimmer
 * - Crisp horizontal micro-shake on validation/authentication errors
 */
@Composable
internal fun AuthGlassContainer(
    shakeTrigger: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = TrainingTheme.colors
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0 && !reducedMotion) {
            shakeOffset.snapTo(0f)
            shakeOffset.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 360
                    -10f at 45
                    10f at 105
                    -7f at 170
                    7f at 235
                    -3f at 295
                    0f at 360
                },
            )
        }
    }

    val sheenAngle = if (reducedMotion) {
        45f
    } else {
        val infinite = rememberInfiniteTransition(label = "glass_rim_sheen")
        val deg by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "rim_angle",
        )
        deg
    }

    val rimBrush = remember(sheenAngle, colors) {
        val rad = sheenAngle * PI / 180.0
        val dx = cos(rad).toFloat()
        val dy = sin(rad).toFloat()
        Brush.linearGradient(
            colors = listOf(
                colors.accent.copy(alpha = 0.55f),
                colors.glassBorder.copy(alpha = 0.45f),
                colors.divider.copy(alpha = 0.65f),
                colors.accent.copy(alpha = 0.20f),
            ),
            start = Offset(400f * (0.5f - dx * 0.5f), 400f * (0.5f - dy * 0.5f)),
            end = Offset(400f * (0.5f + dx * 0.5f), 400f * (0.5f + dy * 0.5f)),
        )
    }

    Surface(
        color = colors.secondarySurface.copy(alpha = 0.84f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.1.dp, rimBrush),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationX = shakeOffset.value },
    ) {
        Column {
            // Signature precision accent crown bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                colors.accent.copy(alpha = 0.85f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            content()
        }
    }
}

/**
 * Animated 4-segment kinetic Password Strength Gauge with real-time requirement check badges.
 */
@Composable
internal fun AuthPasswordStrengthMeter(
    password: String,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val hasMinLength = password.length >= 8
    val hasLetter = password.any { it.isLetter() }
    val hasDigit = password.any { it.isDigit() }
    val hasBonus = password.length >= 11 || password.any { !it.isLetterOrDigit() }

    val score = listOf(hasMinLength, hasLetter, hasDigit, hasBonus && hasMinLength).count { it }
    val (label, activeColor) = when {
        password.isEmpty() -> "SECURITY METER" to colors.mutedText
        score <= 1 -> "WEAK" to colors.destructive
        score == 2 -> "BUILDING" to colors.warning
        score == 3 -> "STRONG" to colors.recoveryGreen
        else -> "IRONCLAD" to colors.accent
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("auth_password_strength_meter"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f),
            ) {
                for (segment in 1..4) {
                    val lit = password.isNotEmpty() && score >= segment
                    val segColor by animateColorAsState(
                        targetValue = if (lit) activeColor else colors.divider,
                        animationSpec = TrainingMotion.microTween(reducedMotion),
                        label = "pw_seg_$segment",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(segColor),
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = TrainingMonoStyles.microCaption,
                color = activeColor,
                fontWeight = FontWeight.Bold,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RequirementChip("8+ CHARS", hasMinLength, reducedMotion)
            RequirementChip("LETTER", hasLetter, reducedMotion)
            RequirementChip("NUMBER", hasDigit, reducedMotion)
        }
    }
}

@Composable
private fun RequirementChip(
    text: String,
    met: Boolean,
    reducedMotion: Boolean,
) {
    val colors = TrainingTheme.colors
    val tint by animateColorAsState(
        targetValue = if (met) colors.accent else colors.mutedText,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "req_$text",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(13.dp)
                .clip(CircleShape)
                .background(if (met) colors.accentSubtle else colors.elevatedSurface)
                .border(1.dp, tint.copy(alpha = 0.6f), CircleShape),
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = met,
                enter = scaleIn(TrainingMotion.popSpring(reducedMotion)) + fadeIn(TrainingMotion.microTween(reducedMotion)),
                exit = scaleOut(TrainingMotion.microTween(reducedMotion)) + fadeOut(TrainingMotion.microTween(reducedMotion)),
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(9.dp),
                )
            }
        }
        Text(
            text = text,
            style = TrainingMonoStyles.microCaption,
            color = tint,
        )
    }
}

/**
 * Interactive VIP Test Athlete Pass Card directly on the Auth screen.
 * Allows instant 1-tap launch into `demo.athlete@gmail.com` / `Train2026` loaded with 5 weeks
 * of randomized workouts, PRs, progressive overload history, and a week-specific schedule override,
 * OR one-tap credential autofill into the Sign In form so the user can test manual login too.
 */
@Composable
internal fun AuthDemoAthletePassCard(
    isLaunchingDemo: Boolean,
    onInstantEnterDemo: () -> Unit,
    onFillDemoCredentials: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val instantInteraction = remember { MutableInteractionSource() }
    val fillInteraction = remember { MutableInteractionSource() }

    Surface(
        color = colors.elevatedSurface.copy(alpha = 0.86f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.36f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("auth_demo_account_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PulsingStatusDot(color = colors.accent, dotSize = 6.dp)
                    Text(
                        text = "READY-TO-TEST DEMO ACCOUNT",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.accent,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Surface(
                    color = colors.accentSubtle,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = "5 WKS RANDOM DATA",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                        )
                    }
                }
            }

            // Test Account Credential Badge
            Surface(
                color = colors.background.copy(alpha = 0.68f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.divider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "GMAIL",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.mutedText,
                        )
                        Text(
                            text = SampleDataSeeder.TEST_ACCOUNT_EMAIL,
                            style = TrainingMonoStyles.microCaption,
                            color = colors.primaryText,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "PASSWORD",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.mutedText,
                        )
                        Text(
                            text = SampleDataSeeder.TEST_ACCOUNT_PASSWORD,
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = "Includes 2 plans, 5 weeks of randomized sessions, PRs, overload trends & week overrides.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // One-tap Instant Launch into Test Account
                Surface(
                    color = colors.accent,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .defaultMinSize(minHeight = 48.dp)
                        .pressableScale(instantInteraction, pressedScale = 0.95f, pressDepthDp = 1.5.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            enabled = !isLaunchingDemo,
                            interactionSource = instantInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = onInstantEnterDemo,
                        )
                        .testTag("auth_demo_instant_enter_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        if (isLaunchingDemo) {
                            CircularProgressIndicator(
                                color = colors.onAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "SEEDING...",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onAccent,
                                maxLines = 1,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "INSTANT ENTER",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onAccent,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Autofill into Sign In form so user can also test manual login
                Surface(
                    color = colors.secondarySurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.glassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .pressableScale(fillInteraction, pressedScale = 0.95f, pressDepthDp = 1.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            enabled = !isLaunchingDemo,
                            interactionSource = fillInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = onFillDemoCredentials,
                        )
                        .testTag("auth_demo_fill_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            tint = colors.primaryText,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "AUTOFILL",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primaryText,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
