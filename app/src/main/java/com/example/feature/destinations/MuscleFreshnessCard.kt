package com.example.feature.destinations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EditorialStatusTag
import com.example.domain.usecase.MuscleFreshnessItem
import com.example.domain.usecase.MuscleFreshnessReport
import com.example.domain.usecase.MuscleRecoveryStatus
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme

/**
 * Compact, editorial Muscle Recovery & Freshness Map (Fitbod / RP style).
 * Displays 0–100% recovery readiness across all 6 major anatomical muscle groups
 * calculated strictly from real completed working sets over the past 96 hours.
 */
@Composable
internal fun MuscleFreshnessReadinessCard(
    report: MuscleFreshnessReport,
    cardTestTag: String,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    Surface(
        color = colors.secondarySurface.copy(alpha = 0.84f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MUSCLE FRESHNESS · LAST 96H",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.accent,
                    )
                    Text(
                        text = "RECOVERY READINESS",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primaryText,
                    )
                }
                EditorialStatusTag(
                    label = "${report.freshestMuscles.size}/6 READY",
                    containerColor = colors.recoveryGreen.copy(alpha = 0.14f),
                    contentColor = colors.recoveryGreen,
                )
            }

            // 3x2 compact anatomical recovery grid
            val rows = report.items.chunked(3)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEach { item ->
                            MuscleFreshnessTile(
                                item = item,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            Text(
                text = report.coachingSummary,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
            )
            Text(
                text = "Based on completed working sets (1.0× primary · 0.5× synergist) decaying over 96 hours.",
                style = TrainingMonoStyles.microCaption,
                color = colors.mutedText,
            )
        }
    }
}

@Composable
private fun MuscleFreshnessTile(
    item: MuscleFreshnessItem,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val barColor = when (item.status) {
        MuscleRecoveryStatus.FRESH -> colors.recoveryGreen
        MuscleRecoveryStatus.RECOVERING -> colors.accent
        MuscleRecoveryStatus.FATIGUED -> colors.warning
    }
    Surface(
        color = colors.elevatedSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.divider),
        modifier = modifier.testTag("muscle_freshness_tile_${item.muscleGroup.lowercase()}"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.muscleGroup.take(6),
                    style = TrainingMonoStyles.microCaption,
                    color = colors.primaryText,
                    maxLines = 1,
                )
                Text(
                    text = "${item.freshnessPercent}%",
                    style = TrainingMonoStyles.telemetrySmall,
                    color = barColor,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.divider.copy(alpha = 0.55f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = (item.freshnessPercent / 100f).coerceIn(0.08f, 1f))
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(barColor),
                )
            }
            Text(
                text = item.lastTrainedLabel,
                style = TrainingMonoStyles.microCaption,
                color = colors.mutedText,
                maxLines = 1,
            )
        }
    }
}
