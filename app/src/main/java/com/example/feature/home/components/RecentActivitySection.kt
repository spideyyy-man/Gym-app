package com.example.feature.home.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale
import com.example.R
import com.example.core.designsystem.EditorialDivider
import com.example.core.designsystem.EditorialSectionHeader
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.pressableScale
import com.example.data.local.SessionStatus
import com.example.domain.model.RecentActivityFilter
import com.example.domain.model.RecentActivityItem
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme

/**
 * SECTION E — RECENT ACTIVITY (Cardless Magazine Logbook Ledger)
 *
 * Sits directly on the obsidian canvas with zero outer wireframe box:
 * - Minimal animated underline filter tabs (ALL / COMPLETED / INCOMPLETE)
 * - Generously spaced hairline-separated logbook entries with oversized Anton day numerals,
 *   vertical status rails, immutable session snapshot metadata, and acid-lime PR pills.
 */
@Composable
fun RecentActivitySection(
    items: List<RecentActivityItem>,
    activeFilter: RecentActivityFilter,
    totalHistoryCount: Int,
    onSelectFilter: (RecentActivityFilter) -> Unit,
    onOpenSessionDetail: (Long) -> Unit,
    onViewAllHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TrainingTheme.spacing.screenHorizontal)
            .testTag("recent_activity_section"),
    ) {
        EditorialSectionHeader(
            eyebrow = stringResource(R.string.section_recent_eyebrow),
            actionLabel = if (totalHistoryCount > 0) stringResource(R.string.action_view_all_history) else null,
            actionTestTag = "recent_view_all_button",
            onActionClick = if (totalHistoryCount > 0) onViewAllHistory else null,
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Minimal editorial underline filter bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            UnderlineFilterTab(
                label = stringResource(R.string.filter_all),
                selected = activeFilter == RecentActivityFilter.ALL,
                onClick = { onSelectFilter(RecentActivityFilter.ALL) },
                testTag = "recent_filter_all",
            )
            UnderlineFilterTab(
                label = stringResource(R.string.filter_completed),
                selected = activeFilter == RecentActivityFilter.COMPLETED,
                onClick = { onSelectFilter(RecentActivityFilter.COMPLETED) },
                testTag = "recent_filter_completed",
            )
            UnderlineFilterTab(
                label = stringResource(R.string.filter_incomplete),
                selected = activeFilter == RecentActivityFilter.INCOMPLETE,
                onClick = { onSelectFilter(RecentActivityFilter.INCOMPLETE) },
                testTag = "recent_filter_incomplete",
            )
        }

        EditorialDivider()

        if (items.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp)
                    .testTag("recent_empty_state"),
            ) {
                Text(
                    text = if (totalHistoryCount == 0) {
                        stringResource(R.string.recent_empty_title)
                    } else {
                        "NO ${activeFilter.name} SESSIONS"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.primaryText,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (totalHistoryCount == 0) {
                        stringResource(R.string.recent_empty_subtitle)
                    } else {
                        "Switch filters to inspect other logged sessions."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                items.forEachIndexed { index, item ->
                    RecentActivityLogbookRow(
                        item = item,
                        onClick = { onOpenSessionDetail(item.sessionId) },
                    )
                    if (index < items.lastIndex) {
                        EditorialDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun UnderlineFilterTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val interactionSource = remember { MutableInteractionSource() }

    val haptic = LocalHapticFeedback.current
    val textColor by animateColorAsState(
        targetValue = if (selected) colors.primaryText else colors.mutedText,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "filter_text_color",
    )
    val underlineWidth by animateDpAsState(
        targetValue = if (selected) 28.dp else 0.dp,
        animationSpec = TrainingMotion.popSpring(reducedMotion),
        label = "filter_underline_width",
    )

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Bottom,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .pressableScale(interactionSource, pressedScale = 0.93f)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Tab,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .testTag(testTag),
    ) {
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = label,
            style = TrainingMonoStyles.microCaption,
            color = textColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .width(underlineWidth)
                .height(2.dp)
                .background(colors.accent),
        )
    }
}

@Composable
private fun RecentActivityLogbookRow(
    item: RecentActivityItem,
    onClick: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val chevronNudgePx by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) with(density) { 4.dp.toPx() } else 0f,
        animationSpec = TrainingMotion.tactileSpring(reducedMotion),
        label = "recent_row_chevron_nudge",
    )

    val statusRailColor = when (item.status) {
        SessionStatus.COMPLETED -> colors.accent
        SessionStatus.IN_PROGRESS -> colors.accent
        SessionStatus.CANCELLED -> colors.warning
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .defaultMinSize(minHeight = 84.dp)
            .clip(RoundedCornerShape(10.dp))
            .pressableScale(interactionSource, pressedScale = 0.98f)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(vertical = 16.dp)
            .testTag("recent_session_row_${item.sessionId}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Editorial date numeral + subtle vertical status hairline
        Column(
            horizontalAlignment = Alignment.Start,
            modifier = Modifier.width(44.dp),
        ) {
            Text(
                text = String.format(Locale.US, "%02d", item.scheduledDate.dayOfMonth),
                style = MaterialTheme.typography.headlineLarge,
                color = colors.primaryText.copy(alpha = 0.88f),
                maxLines = 1,
            )
            Text(
                text = item.scheduledDate.shortMonthLabel(),
                style = TrainingMonoStyles.microCaption,
                color = colors.mutedText,
                maxLines = 1,
            )
        }

        Box(
            modifier = Modifier
                .width(2.5.dp)
                .fillMaxHeight(0.75f)
                .clip(RoundedCornerShape(50))
                .background(statusRailColor.copy(alpha = 0.75f)),
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.title.uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.sameDateSessionOrdinal != null) {
                    Text(
                        text = "#${item.sameDateSessionOrdinal}",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.mutedText,
                    )
                }
            }

            if (item.muscleGroups.isNotEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = item.muscleGroups.joinToString("  /  ").uppercase(),
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val metaParts = buildList {
                add("${item.completedExercisesCount}/${item.totalExercisesCount} EX")
                add("${item.totalCompletedSets} SETS")
                item.durationSeconds?.let { add(formatDurationCompact(it)) }
            }
            Text(
                text = metaParts.joinToString("  ·  "),
                style = TrainingMonoStyles.microCaption,
                color = colors.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when {
                item.status == SessionStatus.IN_PROGRESS -> EditorialStatusTag(
                    label = stringResource(R.string.badge_in_progress),
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                )
                item.status == SessionStatus.CANCELLED -> EditorialStatusTag(
                    label = stringResource(R.string.badge_cancelled),
                    containerColor = colors.warningSubtle,
                    contentColor = colors.warning,
                )
                item.hasPersonalRecord -> EditorialStatusTag(
                    label = stringResource(R.string.badge_pr),
                    containerColor = colors.accentSubtle,
                    contentColor = colors.accent,
                    borderColor = colors.accent.copy(alpha = 0.4f),
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isPressed) colors.accent else colors.mutedText,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { translationX = chevronNudgePx },
            )
        }
    }
}
