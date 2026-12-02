package com.example.feature.home.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.TrainingMotion
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.delay

data class AthleticQuote(
    val text: String,
    val author: String?,
)

object CuratedAthleticQuotes {
    val items: List<AthleticQuote> = listOf(
        AthleticQuote(
            text = "DISCIPLINE IS CHOOSING WHAT YOU WANT MOST OVER WHAT YOU WANT NOW.",
            author = "ABRAHAM LINCOLN",
        ),
        AthleticQuote(
            text = "WE ARE WHAT WE REPEATEDLY DO. EXCELLENCE IS NOT AN ACT, BUT A HABIT.",
            author = "ARISTOTLE",
        ),
        AthleticQuote(
            text = "THE IRON NEVER LIES. SHOW UP, ADD WEIGHT, EARN EVERY REP.",
            author = "TRAINING STANDARD",
        ),
        AthleticQuote(
            text = "CONSISTENCY COMPOUNDS LONG BEFORE MOTIVATION EVER ARRIVES.",
            author = null,
        ),
        AthleticQuote(
            text = "TRAIN THE MUSCLE, RESPECT THE RECOVERY, TRUST THE LOG.",
            author = "TRAINING STANDARD",
        ),
        AthleticQuote(
            text = "SMALL DAILY VICTORIES BUILD AN UNBREAKABLE FOUNDATION.",
            author = null,
        ),
    )
}

/**
 * Editorial Motivational Quote Carousel for Home Dashboard.
 *
 * - Displays 1 curated athletic/discipline quote at a time with zero background photograph clutter.
 * - Automatically advances every 3 seconds with infinite looping and smooth crossfade/slide transitions.
 * - Tap the card or any indicator dot to advance manually.
 * - Respects `TrainingTheme.reducedMotion` (pauses automatic infinite timer when reduced motion is active).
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

    val activeQuote = quotes[currentIndex % quotes.size]

    Surface(
        color = colors.secondarySurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.divider),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TrainingTheme.spacing.screenHorizontal)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                role = Role.Button,
                onClick = { currentIndex = (currentIndex + 1) % quotes.size },
            )
            .semantics {
                contentDescription = "Motivational quote ${currentIndex + 1} of ${quotes.size}: ${activeQuote.text}"
            }
            .testTag("home_quote_carousel"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            colors.elevatedSurface.copy(alpha = 0.85f),
                            colors.secondarySurface,
                            colors.background.copy(alpha = 0.92f),
                        ),
                    ),
                )
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Top editorial index row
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
                                .width(18.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.accent),
                        )
                        Text(
                            text = "DAILY STANDARD",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                        )
                    }

                    Text(
                        text = "0${(currentIndex % quotes.size) + 1} / 0${quotes.size}",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.mutedText,
                        modifier = Modifier.testTag("home_quote_index"),
                    )
                }

                // Animated quote body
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
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 82.dp),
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

                // Minimal interactive carousel progress bars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    quotes.indices.forEach { idx ->
                        val active = idx == currentIndex
                        val barColor by animateColorAsState(
                            targetValue = if (active) colors.accent else colors.divider,
                            animationSpec = TrainingMotion.microTween(reducedMotion),
                            label = "quote_dot_$idx",
                        )
                        Box(
                            modifier = Modifier
                                .weight(if (active) 2f else 1f)
                                .height(3.dp)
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
}
