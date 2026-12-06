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
import com.example.core.designsystem.CanvasAtmosphereMood
import com.example.core.designsystem.CanvasAtmospherePalette
import com.example.core.designsystem.TrainingMotion
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.delay

data class AthleticQuote(
    val text: String,
    val author: String?,
    @DrawableRes val backdropRes: Int = R.drawable.img_quote_gym_backdrop_1796199311622,
    val ambientTint: Color = Color(0xFFB8E600),
    val canvasPalette: CanvasAtmospherePalette = CanvasAtmosphereMood.FORGE.palette,
)

object CuratedAthleticQuotes {
    val items: List<AthleticQuote> = listOf(
        // 1. Kinetic Focus — Matte Carbon + Restrained Chartreuse Key Light
        AthleticQuote(
            text = "DISCIPLINE IS CHOOSING WHAT YOU WANT MOST OVER WHAT YOU WANT NOW.",
            author = "ABRAHAM LINCOLN",
            backdropRes = R.drawable.img_quote_gym_backdrop_1796199311622,
            ambientTint = Color(0xFFB8E600),
            canvasPalette = CanvasAtmospherePalette(
                baseTop = Color(0xFF090A08),
                baseMid = Color(0xFF0E110B),
                baseBottom = Color(0xFF080907),
                primaryGlow = Color(0xFFB8E600),
                secondaryGlow = Color(0xFF4D6614),
                lowerGlow = Color(0xFF7FA31A),
            ),
        ),
        // 2. Quiet Mastery — Smoked Espresso Obsidian + Brushed Champagne Bronze (warm, never crayon yellow)
        AthleticQuote(
            text = "WE ARE WHAT WE REPEATEDLY DO. EXCELLENCE IS NOT AN ACT, BUT A HABIT.",
            author = "ARISTOTLE",
            backdropRes = R.drawable.img_auth_hero_forge_1796211057746,
            ambientTint = Color(0xFFD4A359),
            canvasPalette = CanvasAtmospherePalette(
                baseTop = Color(0xFF0C0A08),
                baseMid = Color(0xFF14100C),
                baseBottom = Color(0xFF090806),
                primaryGlow = Color(0xFFD4A359),
                secondaryGlow = Color(0xFF7A5428),
                lowerGlow = Color(0xFF9C7139),
            ),
        ),
        // 3. Raw Grit — Charcoal Obsidian + Deep Oxblood & Smoked Garnet (heavy iron intensity, never pink)
        AthleticQuote(
            text = "THE IRON NEVER LIES. SHOW UP, ADD WEIGHT, EARN EVERY REP.",
            author = "TRAINING STANDARD",
            backdropRes = R.drawable.img_hero_completed,
            ambientTint = Color(0xFFC83E4D),
            canvasPalette = CanvasAtmospherePalette(
                baseTop = Color(0xFF0D0809),
                baseMid = Color(0xFF160C0E),
                baseBottom = Color(0xFF090708),
                primaryGlow = Color(0xFFC83E4D),
                secondaryGlow = Color(0xFF6E1F29),
                lowerGlow = Color(0xFF942B37),
            ),
        ),
        // 4. Ice-Cold Composure — Deep Slate Obsidian + Brushed Arctic Steel (calm clarity, never cartoon blue)
        AthleticQuote(
            text = "CONSISTENCY COMPOUNDS LONG BEFORE MOTIVATION EVER ARRIVES.",
            author = null,
            backdropRes = R.drawable.img_hero_empty_plan,
            ambientTint = Color(0xFF7EA8D6),
            canvasPalette = CanvasAtmospherePalette(
                baseTop = Color(0xFF080B10),
                baseMid = Color(0xFF0D131D),
                baseBottom = Color(0xFF07090D),
                primaryGlow = Color(0xFF7EA8D6),
                secondaryGlow = Color(0xFF2B4666),
                lowerGlow = Color(0xFF4A6F99),
            ),
        ),
        // 5. Restorative Stillness — Deep Mineral Obsidian + Smoked Eucalyptus & Pine (grounded calm)
        AthleticQuote(
            text = "TRAIN THE MUSCLE, RESPECT THE RECOVERY, TRUST THE LOG.",
            author = "TRAINING STANDARD",
            backdropRes = R.drawable.img_hero_recovery,
            ambientTint = Color(0xFF52B788),
            canvasPalette = CanvasAtmospherePalette(
                baseTop = Color(0xFF070D0B),
                baseMid = Color(0xFF0C1713),
                baseBottom = Color(0xFF060A09),
                primaryGlow = Color(0xFF52B788),
                secondaryGlow = Color(0xFF1E523D),
                lowerGlow = Color(0xFF367A5D),
            ),
        ),
        // 6. Quiet Confidence — Pure Graphite Obsidian + Brushed Platinum & Silver (architectural stillness)
        AthleticQuote(
            text = "SMALL DAILY VICTORIES BUILD AN UNBREAKABLE FOUNDATION.",
            author = null,
            backdropRes = R.drawable.img_auth_signup_pulse_1796211062661,
            ambientTint = Color(0xFFCBD5E1),
            canvasPalette = CanvasAtmospherePalette(
                baseTop = Color(0xFF0A0B0E),
                baseMid = Color(0xFF12141A),
                baseBottom = Color(0xFF08090B),
                primaryGlow = Color(0xFFCBD5E1),
                secondaryGlow = Color(0xFF475569),
                lowerGlow = Color(0xFF94A3B8),
            ),
        ),
    )

    fun paletteForIndex(index: Int): CanvasAtmospherePalette {
        val safeIdx = ((index % items.size) + items.size) % items.size
        return items[safeIdx].canvasPalette
    }
}

/**
 * Borderless, Full-Bleed Immersive Motivational Quote Canvas for Home Dashboard.
 *
 * - Each quote transitions to its own distinct dark athletic backdrop photograph via smooth Crossfade
 *   paired with a disciplined monochromatic emotional palette emitted via [onQuoteIndexChanged].
 * - Uses true offscreen alpha feathering (`BlendMode.DstIn`) so the photograph dissolves organically
 *   into the living architectural canvas underneath without any hard edge or dark box seam.
 * - Displays 1 curated athletic/discipline quote at a time, auto-advancing every 3 seconds with infinite looping.
 * - Tap anywhere on the canvas or any enlarged 40dp indicator bar touch target to jump directly to a quote.
 * - Strictly honors `TrainingTheme.reducedMotion`.
 */
@Composable
fun MotivationalQuoteCarousel(
    quotes: List<AthleticQuote> = CuratedAthleticQuotes.items,
    autoAdvanceMillis: Long = 3_000L,
    onQuoteIndexChanged: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (quotes.isEmpty()) return

    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    var currentIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(currentIndex) {
        onQuoteIndexChanged(currentIndex)
    }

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
    val animSpec = tween<Color>(durationMillis = if (reducedMotion) 0 else 850, easing = FastOutSlowInEasing)
    val animatedAmbientTint by animateColorAsState(
        targetValue = activeQuote.ambientTint,
        animationSpec = animSpec,
        label = "quote_ambient_tint",
    )
    val animatedVeilBase by animateColorAsState(
        targetValue = activeQuote.canvasPalette.baseTop,
        animationSpec = animSpec,
        label = "quote_veil_base",
    )
    val clickInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 252.dp)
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
                    durationMillis = if (reducedMotion) 0 else 750,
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
                            alpha = 0.60f
                        }
                        .testTag("home_quote_backdrop_image"),
                )
            }

            // Mood-matched directional tonal veil so photography and full-screen canvas share one temperature
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            0.00f to animatedVeilBase.copy(alpha = 0.80f),
                            0.55f to animatedVeilBase.copy(alpha = 0.50f),
                            1.00f to animatedVeilBase.copy(alpha = 0.24f),
                        ),
                    ),
            )
        }

        // Restrained monochrome studio key-light rim behind the quote typography
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            animatedAmbientTint.copy(alpha = 0.12f),
                            animatedAmbientTint.copy(alpha = 0.03f),
                            Color.Transparent,
                        ),
                        center = Offset(160f, 200f),
                        radius = 560f,
                    ),
                ),
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = TrainingTheme.spacing.screenHorizontal,
                    vertical = 24.dp,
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
                        .defaultMinSize(minHeight = 98.dp)
                        .padding(top = 6.dp),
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

            // Hairline floating progress indicator bars inside generous 40dp thumb-friendly tap targets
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
                    val dotInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(if (active) 2.2f else 1f)
                            .height(40.dp)
                            .clickable(
                                interactionSource = dotInteraction,
                                indication = null,
                                role = Role.Tab,
                                onClick = { currentIndex = idx },
                            )
                            .semantics {
                                contentDescription = "Show quote ${idx + 1} of ${quotes.size}"
                            }
                            .testTag("home_quote_dot_$idx"),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(barColor),
                        )
                    }
                }
            }
        }
    }
}
