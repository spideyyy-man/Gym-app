package com.example.feature.home.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.TrainingMotion
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.delay

data class AthleticQuote(
    val text: String,
    val author: String?,
    @DrawableRes val backdropRes: Int = R.drawable.img_quote_gym_backdrop_1796199311622,
    val ambientTint: Color = Color(0xFFC8FF00),
)

object CuratedAthleticQuotes {
    val items: List<AthleticQuote> = listOf(
        AthleticQuote(
            text = "DISCIPLINE IS CHOOSING WHAT YOU WANT MOST OVER WHAT YOU WANT NOW.",
            author = "ABRAHAM LINCOLN",
            backdropRes = R.drawable.img_quote_gym_backdrop_1796199311622,
            ambientTint = Color(0xFFC8FF00),
        ),
        AthleticQuote(
            text = "WE ARE WHAT WE REPEATEDLY DO. EXCELLENCE IS NOT AN ACT, BUT A HABIT.",
            author = "ARISTOTLE",
            backdropRes = R.drawable.img_auth_hero_forge_1796211057746,
            ambientTint = Color(0xFFFFB84D),
        ),
        AthleticQuote(
            text = "THE IRON NEVER LIES. SHOW UP, ADD WEIGHT, EARN EVERY REP.",
            author = "TRAINING STANDARD",
            backdropRes = R.drawable.img_hero_completed,
            ambientTint = Color(0xFFC8FF00),
        ),
        AthleticQuote(
            text = "CONSISTENCY COMPOUNDS LONG BEFORE MOTIVATION EVER ARRIVES.",
            author = null,
            backdropRes = R.drawable.img_hero_empty_plan,
            ambientTint = Color(0xFF60A5FA),
        ),
        AthleticQuote(
            text = "TRAIN THE MUSCLE, RESPECT THE RECOVERY, TRUST THE LOG.",
            author = "TRAINING STANDARD",
            backdropRes = R.drawable.img_hero_recovery,
            ambientTint = Color(0xFF34D399),
        ),
        AthleticQuote(
            text = "SMALL DAILY VICTORIES BUILD AN UNBREAKABLE FOUNDATION.",
            author = null,
            backdropRes = R.drawable.img_auth_signup_pulse_1796211062661,
            ambientTint = Color(0xFFD9FF4D),
        ),
    )
}

/**
 * Borderless, Full-Bleed Immersive Motivational Quote Canvas for Home Dashboard.
 *
 * - Each quote transitions to its own distinct dark athletic backdrop photograph via smooth Crossfade
 *   paired with a subtly shifting ambient rim glow.
 * - Uses true offscreen alpha feathering (`BlendMode.DstIn`) so the photograph dissolves organically
 *   into the living atmospheric canvas underneath without any hard edge or dark box seam.
 * - Displays 1 curated athletic/discipline quote at a time, auto-advancing every 3 seconds with infinite looping.
 * - Tap anywhere on the canvas or an indicator bar to advance manually.
 * - Strictly honors `TrainingTheme.reducedMotion`.
 */
@Composable
fun MotivationalQuoteCarousel(
    quotes: List<AthleticQuote> = CuratedAthleticQuotes.items,
    autoAdvanceMillis: Long = 3_000L,
    modifier: Modifier = Modifier,
) {
    if (quotes.isEmpty()) return

    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    var currentIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(quotes.size, autoAdvanceMillis, reducedMotion) {
        if (!reducedMotion && quotes.size > 1) {
            while (true) {
                delay(autoAdvanceMillis)
                currentIndex = (currentIndex + 1) % quotes.size
            }
        }
    }

    val kenBurnsScale = if (reducedMotion) {
        1.03f
    } else {
        val infinite = rememberInfiniteTransition(label = "quote_canvas_kb")
        val value by infinite.animateFloat(
            initialValue = 1.01f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "quote_canvas_zoom",
        )
        value
    }

    val activeQuote = quotes[currentIndex % quotes.size]
    val animatedAmbientTint by animateColorAsState(
        targetValue = activeQuote.ambientTint,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 700),
        label = "quote_ambient_tint",
    )
    val clickInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 248.dp)
            .clipToBounds()
            .clickable(
                interactionSource = clickInteraction,
                indication = null,
                role = Role.Button,
                onClick = { currentIndex = (currentIndex + 1) % quotes.size },
            )
            .semantics {
                contentDescription = "Motivational quote ${currentIndex + 1} of ${quotes.size}: ${activeQuote.text}"
            }
            .testTag("home_quote_carousel"),
    ) {
        // Alpha-feathered full-bleed crossfading backdrop that melts directly into the living background canvas
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    // Feather alpha vertically to 0 at top & bottom so the image merges with ANY living background
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.20f to Color.Black.copy(alpha = 0.78f),
                            0.48f to Color.Black,
                            0.78f to Color.Black.copy(alpha = 0.75f),
                            1.00f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                    // Soft horizontal edge feathering
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.00f to Color.Black.copy(alpha = 0.35f),
                            0.14f to Color.Black,
                            0.86f to Color.Black,
                            1.00f to Color.Black.copy(alpha = 0.35f),
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            Crossfade(
                targetState = activeQuote.backdropRes,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 0 else 720,
                    easing = FastOutSlowInEasing,
                ),
                label = "quote_backdrop_crossfade",
                modifier = Modifier.fillMaxSize(),
            ) { backdropResId ->
                Image(
                    painter = painterResource(id = backdropResId),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = kenBurnsScale
                            scaleY = kenBurnsScale
                            alpha = 0.64f
                        }
                        .testTag("home_quote_backdrop_image"),
                )
            }

            // Directional tonal veil for crisp typography readability without creating an opaque box
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            0.00f to Color(0xFF0A0D13).copy(alpha = 0.78f),
                            0.55f to Color(0xFF0A0D13).copy(alpha = 0.50f),
                            1.00f to Color(0xFF0A0D13).copy(alpha = 0.24f),
                        ),
                    ),
            )
        }

        // Per-quote shifting atmospheric mood glow behind the quote typography
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            animatedAmbientTint.copy(alpha = 0.14f),
                            animatedAmbientTint.copy(alpha = 0.04f),
                            Color.Transparent,
                        ),
                        center = Offset(160f, 210f),
                        radius = 580f,
                    ),
                ),
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = TrainingTheme.spacing.screenHorizontal,
                    vertical = 30.dp,
                ),
        ) {
            // Minimal floating editorial header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(20.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(animatedAmbientTint),
                    )
                    Text(
                        text = "DAILY STANDARD",
                        style = TrainingMonoStyles.microCaption,
                        color = animatedAmbientTint,
                    )
                }

                Text(
                    text = "0${(currentIndex % quotes.size) + 1} / 0${quotes.size}",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                    modifier = Modifier.testTag("home_quote_index"),
                )
            }

            // Floating animated quote typography
            AnimatedContent(
                targetState = activeQuote,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(TrainingMotion.microTween(true)) togetherWith
                            fadeOut(TrainingMotion.microTween(true))
                    } else {
                        (fadeIn(TrainingMotion.standardTween(false)) +
                            slideInVertically(TrainingMotion.standardTween(false)) { it / 6 }) togetherWith
                            (fadeOut(TrainingMotion.microTween(false)) +
                                slideOutVertically(TrainingMotion.microTween(false)) { -it / 6 })
                    }
                },
                label = "home_quote_transition",
            ) { quote ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 98.dp),
                ) {
                    Text(
                        text = "“${quote.text}”",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.primaryText,
                        modifier = Modifier.testTag("home_quote_text"),
                    )
                    if (!quote.author.isNullOrBlank()) {
                        Text(
                            text = "— ${quote.author}",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.secondaryText,
                            modifier = Modifier.testTag("home_quote_author"),
                        )
                    }
                }
            }

            // Hairline floating progress indicator bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                quotes.indices.forEach { idx ->
                    val active = idx == currentIndex
                    val barColor by animateColorAsState(
                        targetValue = if (active) animatedAmbientTint else colors.primaryText.copy(alpha = 0.22f),
                        animationSpec = TrainingMotion.microTween(reducedMotion),
                        label = "quote_dot_$idx",
                    )
                    Box(
                        modifier = Modifier
                            .weight(if (active) 2.2f else 1f)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(barColor)
                            .clickable { currentIndex = idx }
                            .testTag("home_quote_dot_$idx"),
                    )
                }
            }
        }
    }
}
