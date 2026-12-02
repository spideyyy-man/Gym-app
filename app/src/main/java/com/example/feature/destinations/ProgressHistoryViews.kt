package com.example.feature.destinations

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EditorialDivider
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.TrainingTactileIconButton
import com.example.core.designsystem.pressableScale
import com.example.core.time.TrainingDate
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.local.WeightUnit
import com.example.domain.model.WorkoutSessionRecord
import com.example.domain.usecase.CalendarDayCell
import com.example.domain.usecase.MonthlyHistoryGroup
import com.example.domain.usecase.ProgressiveOverloadAndHistoryCalculators
import com.example.domain.usecase.WeeklyHistoryGroup
import com.example.feature.home.components.formatDurationCompact
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme

enum class HistoryViewMode(val label: String) {
    WEEKLY("WEEKLY"),
    MONTHLY("MONTHLY"),
    CALENDAR("CALENDAR"),
}

@Composable
fun HistoryModeSwitcher(
    selectedMode: HistoryViewMode,
    onSelectMode: (HistoryViewMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.secondarySurface)
            .border(1.dp, colors.divider, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        HistoryViewMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val interactionSource = remember { MutableInteractionSource() }
            val bg by animateColorAsState(
                targetValue = if (selected) colors.accent else Color.Transparent,
                animationSpec = TrainingMotion.microTween(reducedMotion),
                label = "history_mode_bg_${mode.name}",
            )
            val textColor by animateColorAsState(
                targetValue = if (selected) colors.onAccent else colors.secondaryText,
                animationSpec = TrainingMotion.microTween(reducedMotion),
                label = "history_mode_text_${mode.name}",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .pressableScale(interactionSource, pressedScale = 0.94f, pressDepthDp = 1.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        role = Role.Tab,
                        onClick = {
                            if (!selected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectMode(mode)
                            }
                        },
                    )
                    .testTag("history_mode_${mode.name}"),
            ) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = textColor,
                )
            }
        }
    }
}

@Composable
fun WeeklyHistoryGroupCard(
    group: WeeklyHistoryGroup,
    initiallyExpanded: Boolean,
    onOpenSessionDetail: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    var expanded by rememberSaveable(group.weekStart.toIsoString()) { mutableStateOf(initiallyExpanded) }
    val interactionSource = remember { MutableInteractionSource() }
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = TrainingMotion.popSpring(reducedMotion),
        label = "week_chevron_${group.weekStart.toIsoString()}",
    )

    Surface(
        color = colors.secondarySurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (expanded) colors.accent.copy(alpha = 0.45f) else colors.divider),
        modifier = modifier
            .fillMaxWidth()
            .testTag("history_week_card_${group.weekStart.toIsoString()}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            expanded = !expanded
                        },
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = group.titleLabel,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryText,
                        )
                        Text(
                            text = group.rangeLabel,
                            style = TrainingMonoStyles.microCaption,
                            color = colors.secondaryText,
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse week" else "Expand week",
                        tint = if (expanded) colors.accent else colors.secondaryText,
                        modifier = Modifier.graphicsLayer { rotationZ = chevronRot },
                    )
                }

                HistoryPeriodStatsRow(
                    completedCount = group.completedCount,
                    totalSets = group.totalSets,
                    activeDays = group.activeDaysCount,
                    prCount = group.prCount,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    EditorialDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    group.sessions.forEachIndexed { idx, session ->
                        HistorySessionCompactRow(
                            session = session,
                            onClick = { onOpenSessionDetail(session.id) },
                        )
                        if (idx < group.sessions.lastIndex) {
                            EditorialDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyHistoryGroupCard(
    group: MonthlyHistoryGroup,
    initiallyExpanded: Boolean,
    onOpenSessionDetail: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    var expanded by rememberSaveable("${group.year}_${group.month}") { mutableStateOf(initiallyExpanded) }
    val interactionSource = remember { MutableInteractionSource() }
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = TrainingMotion.popSpring(reducedMotion),
        label = "month_chevron_${group.year}_${group.month}",
    )

    Surface(
        color = colors.secondarySurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (expanded) colors.accent.copy(alpha = 0.45f) else colors.divider),
        modifier = modifier
            .fillMaxWidth()
            .testTag("history_month_card_${group.year}_${group.month}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            expanded = !expanded
                        },
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = group.monthLabel,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryText,
                        )
                        Text(
                            text = "${group.sessions.size} LOGGED WORKOUT${if (group.sessions.size == 1) "" else "S"}",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.secondaryText,
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse month" else "Expand month",
                        tint = if (expanded) colors.accent else colors.secondaryText,
                        modifier = Modifier.graphicsLayer { rotationZ = chevronRot },
                    )
                }

                HistoryPeriodStatsRow(
                    completedCount = group.completedCount,
                    totalSets = group.totalSets,
                    activeDays = group.activeDaysCount,
                    prCount = group.prCount,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    EditorialDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    group.sessions.forEachIndexed { idx, session ->
                        HistorySessionCompactRow(
                            session = session,
                            onClick = { onOpenSessionDetail(session.id) },
                        )
                        if (idx < group.sessions.lastIndex) {
                            EditorialDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryCalendarPanel(
    displayedMonth: TrainingDate,
    selectedDate: TrainingDate,
    today: TrainingDate,
    allSessions: List<WorkoutSessionRecord>,
    preferredUnit: WeightUnit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (TrainingDate) -> Unit,
    onOpenSessionDetail: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current

    val calendarCells = remember(displayedMonth, today, allSessions) {
        ProgressiveOverloadAndHistoryCalculators.buildMonthCalendarCells(
            year = displayedMonth.year,
            month = displayedMonth.month,
            today = today,
            allSessions = allSessions,
        )
    }
    val selectedDateSessions = remember(allSessions, selectedDate) {
        ProgressiveOverloadAndHistoryCalculators.sessionsForDate(allSessions, selectedDate)
    }
    val weekHeaders = remember { listOf("M", "T", "W", "T", "F", "S", "S") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("history_calendar_panel"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Month Grid Surface
        Surface(
            color = colors.secondarySurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, colors.divider),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Month Navigation Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TrainingTactileIconButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous month",
                        onClick = onPreviousMonth,
                        horizontalNudgeDp = (-2).dp,
                        modifier = Modifier.testTag("calendar_prev_month_button"),
                    )
                    Text(
                        text = displayedMonth.monthYearLabel(),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primaryText,
                        modifier = Modifier.testTag("calendar_month_label"),
                    )
                    TrainingTactileIconButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next month",
                        onClick = onNextMonth,
                        horizontalNudgeDp = 2.dp,
                        modifier = Modifier.testTag("calendar_next_month_button"),
                    )
                }

                // Weekday Labels (MON .. SUN)
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekHeaders.forEach { letter ->
                        Text(
                            text = letter,
                            style = TrainingMonoStyles.microCaption,
                            color = colors.mutedText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Calendar Rows (6 or 5 rows of 7)
                calendarCells.chunked(7).forEach { weekRow ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        weekRow.forEach { cell ->
                            CalendarCellItem(
                                cell = cell,
                                isSelected = cell.date == selectedDate,
                                reducedMotion = reducedMotion,
                                onClick = {
                                    cell.date?.let { clickedDate ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectDate(clickedDate)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Compact Legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.accent),
                        )
                        Text("WORKOUT LOGGED", style = TrainingMonoStyles.microCaption, color = colors.mutedText)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.warning),
                        )
                        Text("INCOMPLETE", style = TrainingMonoStyles.microCaption, color = colors.mutedText)
                    }
                }
            }
        }

        // Selected Date Activity Breakdown Card
        Surface(
            color = colors.secondarySurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (selectedDateSessions.isNotEmpty()) colors.accent.copy(alpha = 0.55f) else colors.divider,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calendar_selected_date_panel"),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = selectedDate.fullEditorialDate(),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText,
                            modifier = Modifier.testTag("calendar_selected_date_title"),
                        )
                    }
                    EditorialStatusTag(
                        label = if (selectedDateSessions.isEmpty()) {
                            "REST / NO LOG"
                        } else {
                            "${selectedDateSessions.size} WORKOUT${if (selectedDateSessions.size == 1) "" else "S"}"
                        },
                        containerColor = if (selectedDateSessions.isEmpty()) colors.elevatedSurface else colors.accentSubtle,
                        contentColor = if (selectedDateSessions.isEmpty()) colors.secondaryText else colors.accent,
                    )
                }

                if (selectedDateSessions.isEmpty()) {
                    Text(
                        text = "No workouts logged on this date. Tap any highlighted day on the calendar above to inspect what you trained.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                        modifier = Modifier.testTag("calendar_selected_date_empty"),
                    )
                } else {
                    selectedDateSessions.forEachIndexed { idx, session ->
                        SelectedDateSessionDetailCard(
                            session = session,
                            preferredUnit = preferredUnit,
                            onOpenSessionDetail = { onOpenSessionDetail(session.id) },
                        )
                        if (idx < selectedDateSessions.lastIndex) {
                            EditorialDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarCellItem(
    cell: CalendarDayCell,
    isSelected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    if (cell.date == null) {
        Spacer(modifier = modifier.height(48.dp))
        return
    }

    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = when {
            isSelected -> colors.accent
            cell.completedCount > 0 -> colors.accentSubtle
            cell.incompleteCount > 0 -> colors.warningSubtle
            else -> Color.Transparent
        },
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "cal_cell_bg_${cell.date.toIsoString()}",
    )
    val borderColor = when {
        isSelected -> colors.accent
        cell.isToday -> colors.primaryText.copy(alpha = 0.7f)
        cell.completedCount > 0 -> colors.accent.copy(alpha = 0.35f)
        else -> Color.Transparent
    }
    val textColor = when {
        isSelected -> colors.onAccent
        cell.completedCount > 0 -> colors.primaryText
        cell.isToday -> colors.accent
        else -> colors.secondaryText
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .pressableScale(interactionSource, pressedScale = 0.88f, pressDepthDp = 1.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .testTag("calendar_day_${cell.date.toIsoString()}"),
    ) {
        Text(
            text = cell.date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
        )
        Spacer(modifier = Modifier.height(3.dp))
        if (cell.hasAnySession) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isSelected -> colors.onAccent
                            cell.completedCount > 0 -> colors.accent
                            else -> colors.warning
                        },
                    ),
            )
        } else {
            Spacer(modifier = Modifier.height(5.dp))
        }
    }
}

@Composable
private fun SelectedDateSessionDetailCard(
    session: WorkoutSessionRecord,
    preferredUnit: WeightUnit,
    onOpenSessionDetail: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val border by animateColorAsState(
        targetValue = if (isPressed) colors.accent else colors.divider,
        animationSpec = TrainingMotion.microTween(TrainingTheme.reducedMotion),
        label = "cal_session_border_${session.id}",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressableScale(interactionSource, pressedScale = 0.98f)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.elevatedSurface.copy(alpha = 0.7f))
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onOpenSessionDetail,
            )
            .padding(14.dp)
            .testTag("calendar_session_item_${session.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.title.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildList {
                    add("${session.completedExercisesCount}/${session.totalPlannedExercises} EX")
                    add("${session.totalCompletedSets} SETS")
                    session.durationSeconds?.let { add(formatDurationCompact(it)) }
                }.joinToString("  ·  ")
                Text(
                    text = meta,
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            EditorialStatusTag(
                label = if (session.hasPersonalRecord && session.status == SessionStatus.COMPLETED) {
                    "PR HIT"
                } else {
                    session.status.name.replace("_", " ")
                },
                containerColor = if (session.status == SessionStatus.COMPLETED) colors.accentSubtle else colors.warningSubtle,
                contentColor = if (session.status == SessionStatus.COMPLETED) colors.accent else colors.warning,
            )
        }

        // Show concrete exercises performed that day with best logged set!
        val performedExercises = session.exerciseSnapshots.filter { it.completedSets.isNotEmpty() }
        if (performedExercises.isNotEmpty()) {
            EditorialDivider()
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                performedExercises.forEach { ex ->
                    val bestSet = ex.completedSets.maxByOrNull { set ->
                        if (set.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && set.weight != null) {
                            ProgressiveOverloadAndHistoryCalculators.convertWeight(set.weight, set.weightUnit, preferredUnit)
                        } else {
                            set.reps.toDouble()
                        }
                    }
                    val bestText = when {
                        bestSet == null -> "${ex.completedSets.size} sets"
                        bestSet.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && bestSet.weight != null -> {
                            val w = ProgressiveOverloadAndHistoryCalculators.convertWeight(bestSet.weight, bestSet.weightUnit, preferredUnit)
                            "${ex.completedSets.size}×  ·  Top ${ProgressiveOverloadAndHistoryCalculators.formatWeight(w)} ${preferredUnit.label} × ${bestSet.reps}"
                        }
                        else -> "${ex.completedSets.size}×  ·  Top BW × ${bestSet.reps}"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = ex.exerciseName,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = bestText,
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                        )
                    }
                }
            }
        }

        Text(
            text = "TAP TO VIEW FULL REPORT →",
            style = TrainingMonoStyles.microCaption,
            color = colors.mutedText,
        )
    }
}

@Composable
private fun HistoryPeriodStatsRow(
    completedCount: Int,
    totalSets: Int,
    activeDays: Int,
    prCount: Int,
) {
    val colors = TrainingTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.elevatedSurface.copy(alpha = 0.65f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        PeriodStatPill("WORKOUTS", completedCount.toString(), accent = completedCount > 0)
        PeriodStatPill("SETS", totalSets.toString())
        PeriodStatPill("DAYS", activeDays.toString())
        PeriodStatPill("PRS", prCount.toString(), accent = prCount > 0)
    }
}

@Composable
private fun PeriodStatPill(
    label: String,
    value: String,
    accent: Boolean = false,
) {
    val colors = TrainingTheme.colors
    Column(horizontalAlignment = Alignment.Start) {
        Text(text = label, style = TrainingMonoStyles.microCaption, color = colors.mutedText)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = if (accent) colors.accent else colors.primaryText,
        )
    }
}

@Composable
private fun HistorySessionCompactRow(
    session: WorkoutSessionRecord,
    onClick: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val railColor = when (session.status) {
        SessionStatus.COMPLETED -> colors.accent
        SessionStatus.IN_PROGRESS -> colors.recoveryGreen
        SessionStatus.CANCELLED -> colors.warning
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .pressableScale(interactionSource, pressedScale = 0.985f, pressDepthDp = 1.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(railColor),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = session.scheduledDate.fullEditorialDate(),
                style = TrainingMonoStyles.microCaption,
                color = colors.secondaryText,
            )
            Text(
                text = session.title.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = buildList {
                add("${session.completedExercisesCount}/${session.totalPlannedExercises} EX")
                add("${session.totalCompletedSets} SETS")
                session.durationSeconds?.let { add(formatDurationCompact(it)) }
            }.joinToString("  ·  ")
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        EditorialStatusTag(
            label = if (session.hasPersonalRecord && session.status == SessionStatus.COMPLETED) {
                "PR"
            } else {
                session.status.name.replace("_", " ")
            },
            containerColor = if (session.status == SessionStatus.COMPLETED) colors.accentSubtle else colors.warningSubtle,
            contentColor = if (session.status == SessionStatus.COMPLETED) colors.accent else colors.warning,
        )
    }
}
