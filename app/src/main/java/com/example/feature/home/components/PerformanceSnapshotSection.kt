package com.example.feature.home.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ConsistencyRadialGauge
import com.example.core.designsystem.EditorialSectionHeader
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.WeeklyVolumeSparkBars
import com.example.core.designsystem.pressableScale
import com.example.core.designsystem.rememberAnimatedMetricFloat
import com.example.domain.model.PerformanceSnapshot
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * SECTION D — PERFORMANCE SNAPSHOT (WHOOP × Nike Telemetry Bento)
 *
 * Replaces flat wireframe boxes with atmospheric dark telemetry modules:
 * 1. Top Hero Volume Module: Massive Anton readout + live 7-day Canvas spark-bars
 *    computed strictly from persisted completed sets + bodyweight exclusion transparency.
 * 2. Lower Asymmetric Pair:
 *    - Sessions Module with 7-segment visual weekly completion pip bar.
 *    - Consistency Module with custom Canvas 240° glowing acid-lime radial arc gauge.
 */
@Composable
fun PerformanceSnapshotSection(
    snapshot: PerformanceSnapshot,
    onOpenAnalytics: (metricFocus: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion

    val animatedVolume = rememberAnimatedMetricFloat(
        targetValue = snapshot.externalLoadVolume.toFloat(),
        key = "perf_volume_${snapshot.volumeUnit.name}",
    )
    val animatedSessions = rememberAnimatedMetricFloat(
        targetValue = snapshot.completedSessionsThisWeek.toFloat(),
        key = "perf_sessions",
    )
    val animatedConsistency = rememberAnimatedMetricFloat(
        targetValue = (snapshot.consistencyPercent ?: 0).toFloat(),
        key = "perf_consistency",
    )

    val consistencyFraction by animateFloatAsState(
        targetValue = ((snapshot.consistencyPercent ?: 0) / 100f).coerceIn(0f, 1f),
        animationSpec = TrainingMotion.emphasisTween(reducedMotion),
        label = "consistency_radial_fraction",
    )

    val numberFormat = remember { NumberFormat.getIntegerInstance(Locale.US) }

    val haptic = LocalHapticFeedback.current
    val volumeInteraction = remember { MutableInteractionSource() }
    val sessionsInteraction = remember { MutableInteractionSource() }
    val consistencyInteraction = remember { MutableInteractionSource() }

    val volumePressed by volumeInteraction.collectIsPressedAsState()
    val sessionsPressed by sessionsInteraction.collectIsPressedAsState()
    val consistencyPressed by consistencyInteraction.collectIsPressedAsState()

    val volumeBorder by animateColorAsState(
        targetValue = if (volumePressed) colors.accent.copy(alpha = 0.65f) else colors.glassBorder.copy(alpha = 0.55f),
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "volume_tile_border",
    )
    val sessionsBorder by animateColorAsState(
        targetValue = if (sessionsPressed) colors.accent.copy(alpha = 0.65f) else colors.glassBorder.copy(alpha = 0.55f),
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "sessions_tile_border",
    )
    val consistencyBorder by animateColorAsState(
        targetValue = if (consistencyPressed) colors.accent.copy(alpha = 0.65f) else colors.glassBorder.copy(alpha = 0.55f),
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "consistency_tile_border",
    )

    val moduleGradient = remember(colors) {
        Brush.verticalGradient(
            colors = listOf(colors.elevatedSurface.copy(alpha = 0.72f), colors.secondarySurface),
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TrainingTheme.spacing.screenHorizontal)
            .testTag("performance_snapshot_section"),
    ) {
        EditorialSectionHeader(
            eyebrow = stringResource(R.string.section_performance_eyebrow),
            actionLabel = stringResource(R.string.action_open_analytics),
            actionTestTag = "performance_analytics_header_action",
            onActionClick = { onOpenAnalytics("overview") },
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Module 1 — Hero External Load Telemetry with 7-day Canvas Spark-Bars
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(moduleGradient)
                .border(1.dp, volumeBorder, RoundedCornerShape(18.dp))
                .pressableScale(volumeInteraction, pressedScale = 0.975f)
                .clickable(
                    interactionSource = volumeInteraction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenAnalytics("volume")
                    },
                )
                .padding(20.dp)
                .testTag("metric_volume_tile"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.metric_volume_label),
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                )
                Text(
                    text = "${snapshot.externalSetsCount} WEIGHTED SETS",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.mutedText,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = numberFormat.format(animatedVolume.roundToInt()),
                    style = MaterialTheme.typography.displayLarge,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("metric_volume_value"),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = snapshot.volumeUnit.label,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.accent,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }

            if (snapshot.dailyVolumes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                val todayIdx = snapshot.dailyVolumes.indexOfFirst { it.isToday }
                WeeklyVolumeSparkBars(
                    values = snapshot.dailyVolumes.map { it.externalVolume },
                    todayIndex = todayIdx,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    snapshot.dailyVolumes.forEach { pt ->
                        Text(
                            text = pt.dayLetter,
                            style = TrainingMonoStyles.microCaption,
                            color = if (pt.isToday) colors.accent else colors.mutedText,
                        )
                    }
                }
            }

            if (snapshot.excludedNonExternalSetsCount > 0) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(
                        R.string.metric_volume_excluded_note,
                        snapshot.excludedNonExternalSetsCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    modifier = Modifier.testTag("metric_volume_excluded_note"),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Lower Asymmetric Telemetry Pair: Sessions (44%) + Consistency Radial Gauge (56%)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Module 2 — Completed Sessions this week
            Column(
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight()
                    .defaultMinSize(minHeight = 152.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(moduleGradient)
                    .border(1.dp, sessionsBorder, RoundedCornerShape(18.dp))
                    .pressableScale(sessionsInteraction, pressedScale = 0.965f)
                    .clickable(
                        interactionSource = sessionsInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenAnalytics("sessions")
                        },
                    )
                    .padding(18.dp)
                    .testTag("metric_sessions_tile"),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.metric_sessions_label),
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = animatedSessions.roundToInt().toString(),
                    style = MaterialTheme.typography.displayLarge,
                    color = colors.primaryText,
                    modifier = Modifier.testTag("metric_sessions_value"),
                )

                Column {
                    // 7-segment visual weekly completion pip strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val litCount = snapshot.completedSessionsThisWeek.coerceIn(0, 7)
                        repeat(7) { idx ->
                            val pipColor by animateColorAsState(
                                targetValue = if (idx < litCount) colors.accent else colors.elevatedSurface,
                                animationSpec = TrainingMotion.standardTween(reducedMotion),
                                label = "session_pip_$idx",
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(pipColor),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.metric_sessions_sub),
                        style = TrainingMonoStyles.microCaption,
                        color = colors.mutedText,
                    )
                }
            }

            // Module 3 — Training Consistency with WHOOP-style 240° Canvas Radial Arc
            Column(
                modifier = Modifier
                    .weight(0.56f)
                    .fillMaxHeight()
                    .defaultMinSize(minHeight = 152.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(moduleGradient)
                    .border(1.dp, consistencyBorder, RoundedCornerShape(18.dp))
                    .pressableScale(consistencyInteraction, pressedScale = 0.965f)
                    .clickable(
                        interactionSource = consistencyInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenAnalytics("consistency")
                        },
                    )
                    .padding(18.dp)
                    .testTag("metric_consistency_tile"),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.metric_consistency_label),
                        style = TrainingMonoStyles.microCaption,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                ConsistencyRadialGauge(
                    fraction = if (snapshot.consistencyPercent != null) consistencyFraction else null,
                    size = 86.dp,
                ) {
                    val consistencyText = if (snapshot.consistencyPercent != null) {
                        "${animatedConsistency.roundToInt()}%"
                    } else {
                        "—"
                    }
                    Text(
                        text = consistencyText,
                        style = MaterialTheme.typography.headlineLarge,
                        color = if (snapshot.consistencyPercent != null) colors.accent else colors.mutedText,
                        modifier = Modifier.testTag("metric_consistency_value"),
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                val consistencySub = if (snapshot.elapsedScheduledOpportunities > 0) {
                    "${snapshot.completedScheduledCount} OF ${snapshot.elapsedScheduledOpportunities} SCHEDULED"
                } else {
                    stringResource(R.string.metric_consistency_na)
                }
                Text(
                    text = consistencySub,
                    style = TrainingMonoStyles.microCaption,
                    color = colors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("metric_consistency_sub"),
                )
            }
        }
    }
}
