package com.example.feature.home.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.EditorialSectionHeader
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.TrainingTactileIconButton
import com.example.core.designsystem.pressableScale
import com.example.core.time.TrainingDate
import com.example.domain.model.TimelineDayStatus
import com.example.domain.model.WeeklyTimelineDay
import com.example.domain.model.WeeklyTimelineState
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme

/**
 * SECTION C — WEEKLY TRAINING TIMELINE (Cardless Editorial Calendar)
 *
 * Sits directly on the obsidian canvas with zero enclosing wireframe box:
 * - Sculptural 7-day floating pills where Selected turns solid warm-paper (#F5F2EB)
 *   for instant high-contrast focus, Today wears an acid-lime ring, Completed displays
 *   a glowing lime indicator, Missed shows restrained amber, and Rest shows a quiet dash.
 * - Directly underneath: a cardless left-accent-rail editorial day brief.
 */
@Composable
fun WeeklyTimelineSection(
    timeline: WeeklyTimelineState,
    onSelectDate: (TrainingDate) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpToToday: () -> Unit,
    onStartWorkout: (workoutDayId: Long, date: TrainingDate) -> Unit,
    onOpenSession: (sessionId: Long, isInProgress: Boolean) -> Unit,
    onConfigurePlans: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val showTodayJump = !timeline.isCurrentWeek || timeline.selectedDay?.isToday == false

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TrainingTheme.spacing.screenHorizontal)
            .testTag("weekly_timeline_section"),
    ) {
        EditorialSectionHeader(
            eyebrow = stringResource(R.string.section_week_eyebrow),
            actionLabel = if (showTodayJump) stringResource(R.string.action_today) else null,
            actionTestTag = "timeline_jump_today_button",
            onActionClick = if (showTodayJump) onJumpToToday else null,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = timeline.weekRangeLabel,
                style = MaterialTheme.typography.headlineMedium,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag("timeline_week_range_label"),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                TrainingTactileIconButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_previous_week),
                    onClick = onPreviousWeek,
                    buttonSize = 36.dp,
                    iconSize = 18.dp,
                    horizontalNudgeDp = (-3).dp,
                    modifier = Modifier.testTag("timeline_prev_week_button"),
                )
                TrainingTactileIconButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.cd_next_week),
                    onClick = onNextWeek,
                    buttonSize = 36.dp,
                    iconSize = 18.dp,
                    horizontalNudgeDp = 3.dp,
                    modifier = Modifier.testTag("timeline_next_week_button"),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Cardless sculptural 7-day strip floating directly on obsidian canvas
        AnimatedContent(
            targetState = timeline.days,
            transitionSpec = {
                val prevStart = initialState.firstOrNull()?.date
                val nextStart = targetState.firstOrNull()?.date
                val goingForward = prevStart != null && nextStart != null && nextStart > prevStart
                if (reducedMotion || prevStart == nextStart) {
                    fadeIn(TrainingMotion.microTween(reducedMotion)) togetherWith
                        fadeOut(TrainingMotion.microTween(reducedMotion))
                } else {
                    val dir = if (goingForward) 1 else -1
                    (slideInHorizontally(TrainingMotion.standardTween(false)) { it / 5 * dir } +
                        fadeIn(TrainingMotion.standardTween(false))) togetherWith
                        (slideOutHorizontally(TrainingMotion.microTween(false)) { -it / 5 * dir } +
                            fadeOut(TrainingMotion.microTween(false)))
                }
            },
            label = "weekly_strip_transition",
        ) { days ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                days.forEach { day ->
                    TimelineDayPill(
                        day = day,
                        onClick = { onSelectDate(day.date) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Cardless left-accent editorial day brief
        val selectedDay = timeline.selectedDay
        if (selectedDay != null) {
            AnimatedContent(
                targetState = selectedDay,
                transitionSpec = {
                    val forward = targetState.date >= initialState.date
                    if (reducedMotion) {
                        fadeIn(TrainingMotion.microTween(true)) togetherWith
                            fadeOut(TrainingMotion.microTween(true))
                    } else {
                        val dir = if (forward) 1 else -1
                        (slideInHorizontally(TrainingMotion.standardTween(false)) { (it * 0.08f * dir).toInt() } +
                            fadeIn(TrainingMotion.standardTween(false))) togetherWith
                            (slideOutHorizontally(TrainingMotion.microTween(false)) { (-it * 0.08f * dir).toInt() } +
                                fadeOut(TrainingMotion.microTween(false)))
                    }
                },
                label = "selected_day_detail_transition",
            ) { day ->
                SelectedDayEditorialBrief(
                    day = day,
                    onStartWorkout = onStartWorkout,
                    onOpenSession = onOpenSession,
                    onConfigurePlans = onConfigurePlans,
                )
            }
        }
    }
}

@Composable
private fun TimelineDayPill(
    day: WeeklyTimelineDay,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val interactionSource = remember { MutableInteractionSource() }

    val bgColor by animateColorAsState(
        targetValue = when {
            day.isSelected -> colors.primaryText
            day.status == TimelineDayStatus.COMPLETED -> colors.secondarySurface
            else -> Color.Transparent
        },
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "day_pill_bg",
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            day.isSelected -> colors.primaryText
            day.isToday -> colors.accent
            day.status == TimelineDayStatus.COMPLETED -> colors.divider
            else -> Color.Transparent
        },
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "day_pill_border",
    )

    val dayLetterColor = when {
        day.isSelected -> colors.background.copy(alpha = 0.72f)
        day.isToday -> colors.accent
        else -> colors.mutedText
    }

    val numberColor = when {
        day.isSelected -> colors.background
        day.isToday -> colors.accent
        day.status == TimelineDayStatus.REST || day.status == TimelineDayStatus.UNSCHEDULED -> colors.mutedText
        day.status == TimelineDayStatus.UPCOMING -> colors.secondaryText
        else -> colors.primaryText
    }

    val a11yLabel = "${day.date.fullEditorialDate()}, ${day.status.name.lowercase()}, ${day.title}"

    val haptic = LocalHapticFeedback.current
    val selectedScale by animateFloatAsState(
        targetValue = if (day.isSelected && !reducedMotion) 1.04f else 1f,
        animationSpec = TrainingMotion.popSpring(reducedMotion),
        label = "day_pill_selected_scale",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 76.dp)
            .graphicsLayer {
                scaleX = selectedScale
                scaleY = selectedScale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(
                width = if (day.isToday || day.isSelected || day.status == TimelineDayStatus.COMPLETED) 1.dp else 0.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp),
            )
            .pressableScale(interactionSource, pressedScale = 0.91f)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Tab,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .semantics {
                selected = day.isSelected
                contentDescription = a11yLabel
            }
            .padding(vertical = 10.dp, horizontal = 2.dp)
            .testTag("timeline_day_${day.date.toIsoString()}"),
    ) {
        Text(
            text = day.date.singleLetterDayLabel(),
            style = TrainingMonoStyles.microCaption,
            color = dayLetterColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = day.date.dayOfMonth.toString(),
            style = MaterialTheme.typography.titleLarge,
            color = numberColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(8.dp))

        when (day.status) {
            TimelineDayStatus.COMPLETED -> Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (day.isSelected) colors.background else colors.accent),
            )
            TimelineDayStatus.IN_PROGRESS -> Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (day.isSelected) colors.background else colors.accent),
                )
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (day.isSelected) colors.background.copy(alpha = 0.45f) else colors.accent.copy(alpha = 0.45f)),
                )
            }
            TimelineDayStatus.TODAY_SCHEDULED -> Box(
                modifier = Modifier
                    .width(12.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (day.isSelected) colors.background else colors.accent),
            )
            TimelineDayStatus.UPCOMING -> Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(if (day.isSelected) colors.background.copy(alpha = 0.55f) else colors.mutedText),
            )
            TimelineDayStatus.REST -> Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(1.5.dp)
                    .background(if (day.isSelected) colors.background.copy(alpha = 0.45f) else colors.mutedText),
            )
            TimelineDayStatus.MISSED -> Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(colors.warning),
            )
            TimelineDayStatus.UNSCHEDULED -> Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SelectedDayEditorialBrief(
    day: WeeklyTimelineDay,
    onStartWorkout: (workoutDayId: Long, date: TrainingDate) -> Unit,
    onOpenSession: (sessionId: Long, isInProgress: Boolean) -> Unit,
    onConfigurePlans: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val railColor = when {
        day.isIncompleteTrainingDay -> colors.warning
        day.status == TimelineDayStatus.COMPLETED || day.status == TimelineDayStatus.IN_PROGRESS || day.status == TimelineDayStatus.TODAY_SCHEDULED -> colors.accent
        day.status == TimelineDayStatus.MISSED -> colors.warning
        else -> colors.divider
    }

    val statusBadge = when {
        day.isIncompleteTrainingDay -> "INCOMPLETE" to (colors.warningSubtle to colors.warning)
        day.status == TimelineDayStatus.COMPLETED -> stringResource(R.string.timeline_state_completed) to (colors.accentSubtle to colors.accent)
        day.status == TimelineDayStatus.IN_PROGRESS -> stringResource(R.string.timeline_state_in_progress) to (colors.accent to colors.onAccent)
        day.status == TimelineDayStatus.TODAY_SCHEDULED -> stringResource(R.string.timeline_state_today) to (colors.elevatedSurface to colors.primaryText)
        day.status == TimelineDayStatus.UPCOMING -> stringResource(R.string.timeline_state_upcoming) to (colors.secondarySurface to colors.secondaryText)
        day.status == TimelineDayStatus.REST -> stringResource(R.string.timeline_state_rest) to (colors.secondarySurface to colors.mutedText)
        day.status == TimelineDayStatus.MISSED -> stringResource(R.string.timeline_state_missed) to (colors.warningSubtle to colors.warning)
        else -> stringResource(R.string.timeline_state_unscheduled) to (colors.secondarySurface to colors.mutedText)
    }

    val actionPair: Pair<String, () -> Unit>? = when {
        day.isIncompleteTrainingDay ->
            "ADD EXERCISES IN PLANS" to onConfigurePlans
        day.status == TimelineDayStatus.COMPLETED && day.sessionId != null ->
            stringResource(R.string.cta_view_summary) to { onOpenSession(day.sessionId, false) }
        day.status == TimelineDayStatus.IN_PROGRESS && day.sessionId != null ->
            stringResource(R.string.cta_resume_workout) to { onOpenSession(day.sessionId, true) }
        day.status == TimelineDayStatus.TODAY_SCHEDULED && day.workoutDayId != null && (day.exerciseCount ?: 0) > 0 ->
            stringResource(R.string.cta_start_workout) to { onStartWorkout(day.workoutDayId, day.date) }
        else -> null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(vertical = 2.dp)
            .testTag("timeline_selected_day_detail"),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(railColor),
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = day.date.fullEditorialDate(),
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                    modifier = Modifier.testTag("timeline_detail_date"),
                )
                EditorialStatusTag(
                    label = statusBadge.first,
                    containerColor = statusBadge.second.first,
                    contentColor = statusBadge.second.second,
                    modifier = Modifier.testTag("timeline_detail_status"),
                )
            }

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = day.title.uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("timeline_detail_title"),
            )

            if (day.muscleGroups.isNotEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = day.muscleGroups.joinToString("  /  ").uppercase(),
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val detailFootnote = when {
                day.isIncompleteTrainingDay -> "0 exercises assigned — add exercises in Plans before training"
                day.isFuture && day.status == TimelineDayStatus.UPCOMING -> {
                    val exText = day.exerciseCount?.let { "$it planned exercises · " } ?: ""
                    "$exText${stringResource(R.string.timeline_future_notice)}"
                }
                day.status == TimelineDayStatus.COMPLETED -> buildList {
                    if (day.completedExercisesCount != null && day.exerciseCount != null) {
                        add("${day.completedExercisesCount}/${day.exerciseCount} exercises logged")
                    }
                    day.durationSeconds?.let { add(formatDurationCompact(it)) }
                }.joinToString(" · ")
                day.status == TimelineDayStatus.REST -> "Scheduled recovery day"
                day.status == TimelineDayStatus.MISSED -> "Scheduled session was not logged"
                day.exerciseCount != null && day.exerciseCount > 0 -> buildList {
                    add("${day.exerciseCount} planned exercises")
                    day.estimatedDurationMinutes?.let { add("~${it} min") }
                }.joinToString(" · ")
                else -> null
            }

            if (!detailFootnote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = detailFootnote,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    modifier = Modifier.testTag("timeline_detail_footnote"),
                )
            }

            if (actionPair != null) {
                Spacer(modifier = Modifier.height(8.dp))
                val reducedMotion = TrainingTheme.reducedMotion
                val haptic = LocalHapticFeedback.current
                val density = LocalDensity.current
                val interactionSource = remember { MutableInteractionSource() }
                val isActionPressed by interactionSource.collectIsPressedAsState()
                val arrowNudgePx by animateFloatAsState(
                    targetValue = if (isActionPressed && !reducedMotion) with(density) { 4.dp.toPx() } else 0f,
                    animationSpec = TrainingMotion.tactileSpring(reducedMotion),
                    label = "timeline_action_nudge",
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .pressableScale(interactionSource, pressedScale = 0.95f)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                actionPair.second()
                            },
                        )
                        .padding(end = 10.dp)
                        .testTag("timeline_detail_action"),
                ) {
                    Text(
                        text = actionPair.first,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accent,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { translationX = arrowNudgePx },
                    )
                }
            }
        }
    }
}
