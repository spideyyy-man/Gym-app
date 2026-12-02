package com.example.feature.destinations

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.ConsistencyRadialGauge
import com.example.core.designsystem.EditorialSectionHeader
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.pressableScale
import com.example.core.time.ClockProvider
import com.example.core.time.TrainingDate
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.local.WeightUnit
import com.example.data.repository.DashboardRawData
import com.example.data.repository.TrainingRepository
import com.example.domain.usecase.ExerciseOverloadItem
import com.example.domain.usecase.HistoryStatusFilter
import com.example.domain.usecase.MuscleDistributionItem
import com.example.domain.usecase.OverloadStatus
import com.example.domain.usecase.ProgressiveOverloadAndHistoryCalculators
import com.example.domain.usecase.TrainingDashboardCalculators
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import java.util.Locale
import kotlin.math.roundToInt

private data class PersonalRecordShowcaseItem(
    val exerciseName: String,
    val detail: String,
    val dateLabel: String,
    val sessionId: Long,
)

private data class StrengthTrendPoint(
    val dateShort: String,
    val topWeightConverted: Double,
    val reps: Int,
)

/**
 * Clean, easy-to-understand Progress & Analytics Destination:
 * 1. Quick Weekly Sessions + Consistency snapshot (no confusing External Tonnage jargon).
 * 2. Progressive Overload tracker comparing latest vs. previous session per exercise.
 * 3. Exercise-specific Strength Progression curve linked directly to Overload rows.
 * 4. Personal Records showcase.
 * 5. Complete History with Week-wise analysis, Month-wise analysis, and Interactive Calendar date view.
 */
@Composable
fun ProgressDestinationScreen(
    repository: TrainingRepository,
    clock: ClockProvider,
    metricFocus: String,
    onOpenSessionDetail: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val rawData by repository.dashboardDataFlow.collectAsStateWithLifecycle(initialValue = null)

    val today = remember(clock) { clock.today() }
    var selectedChartExercise by rememberSaveable { mutableStateOf<String?>(null) }
    var historyMode by rememberSaveable { mutableStateOf(HistoryViewMode.WEEKLY) }
    var historyStatusFilter by rememberSaveable { mutableStateOf(HistoryStatusFilter.ALL) }
    var calendarMonthIso by rememberSaveable { mutableStateOf(today.firstOfMonth().toIsoString()) }
    var calendarSelectedDateIso by rememberSaveable { mutableStateOf(today.toIsoString()) }

    val displayedCalendarMonth = remember(calendarMonthIso) {
        TrainingDate.fromIsoStringOrNull(calendarMonthIso) ?: today.firstOfMonth()
    }
    val selectedCalendarDate = remember(calendarSelectedDateIso) {
        TrainingDate.fromIsoStringOrNull(calendarSelectedDateIso) ?: today
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("progress_destination_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        val data: DashboardRawData = rawData ?: return@Box
        val preferredUnit = data.userProfile.preferredUnit

        val perf = remember(data) {
            TrainingDashboardCalculators.calculatePerformanceSnapshot(
                today = today,
                activePlan = data.activePlan,
                allSessions = data.allSessions,
                preferredUnit = preferredUnit,
            )
        }
        val completedSessions = remember(data.allSessions) {
            data.allSessions.filter { it.status == SessionStatus.COMPLETED }
        }
        val frequencySummary = remember(data.allSessions, today) {
            ProgressiveOverloadAndHistoryCalculators.calculateTrainingFrequency(
                allSessions = data.allSessions,
                today = today,
            )
        }
        val muscleDistribution = remember(data.allSessions) {
            ProgressiveOverloadAndHistoryCalculators.calculateMuscleGroupDistribution(
                allSessions = data.allSessions,
            )
        }
        val overloadSummary = remember(data.allSessions, preferredUnit) {
            ProgressiveOverloadAndHistoryCalculators.calculateProgressiveOverload(
                allSessions = data.allSessions,
                preferredUnit = preferredUnit,
            )
        }
        val filteredHistorySessions = remember(data.allSessions, historyStatusFilter) {
            ProgressiveOverloadAndHistoryCalculators.filterSessionsByStatus(
                allSessions = data.allSessions,
                filter = historyStatusFilter,
            )
        }
        val weeklyGroups = remember(filteredHistorySessions, today) {
            ProgressiveOverloadAndHistoryCalculators.groupSessionsByWeek(
                allSessions = filteredHistorySessions,
                today = today,
            )
        }
        val monthlyGroups = remember(filteredHistorySessions) {
            ProgressiveOverloadAndHistoryCalculators.groupSessionsByMonth(
                allSessions = filteredHistorySessions,
            )
        }

        // Exercise-specific strength progression series from real completed Room sessions
        val strengthSeriesByExercise = remember(completedSessions, preferredUnit) {
            val map = linkedMapOf<String, MutableList<StrengthTrendPoint>>()
            completedSessions
                .sortedBy { it.completedAtMillis ?: it.startedAtMillis }
                .forEach { session ->
                    session.exerciseSnapshots.forEach { ex ->
                        val topLoadedSet = ex.completedSets
                            .filter { it.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && (it.weight ?: 0.0) > 0.0 }
                            .maxByOrNull {
                                ProgressiveOverloadAndHistoryCalculators.convertWeight(it.weight ?: 0.0, it.weightUnit, preferredUnit)
                            }
                        if (topLoadedSet != null && topLoadedSet.weight != null) {
                            val list = map.getOrPut(ex.exerciseName) { mutableListOf() }
                            list.add(
                                StrengthTrendPoint(
                                    dateShort = "${session.scheduledDate.shortMonthLabel()} ${session.scheduledDate.dayOfMonth}",
                                    topWeightConverted = ProgressiveOverloadAndHistoryCalculators.convertWeight(
                                        topLoadedSet.weight,
                                        topLoadedSet.weightUnit,
                                        preferredUnit,
                                    ),
                                    reps = topLoadedSet.reps,
                                ),
                            )
                        }
                    }
                }
            map.entries
                .sortedWith(compareByDescending<Map.Entry<String, MutableList<StrengthTrendPoint>>> { it.value.size }.thenBy { it.key })
                .associate { it.key to it.value.toList() }
        }

        val activeChartExerciseName = remember(selectedChartExercise, strengthSeriesByExercise) {
            selectedChartExercise?.takeIf { it in strengthSeriesByExercise }
                ?: strengthSeriesByExercise.keys.firstOrNull()
        }
        val activeChartPoints = activeChartExerciseName?.let { strengthSeriesByExercise[it] }.orEmpty()

        val personalRecords = remember(completedSessions) {
            completedSessions
                .sortedByDescending { it.completedAtMillis ?: it.startedAtMillis }
                .flatMap { session ->
                    session.exerciseSnapshots.flatMap { ex ->
                        ex.completedSets
                            .filter { it.isPersonalRecord }
                            .map { set ->
                                val detail = if (set.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && set.weight != null) {
                                    "${formatWeightTrimmed(set.weight)} ${set.weightUnit.label} × ${set.reps}"
                                } else {
                                    "BW × ${set.reps}"
                                }
                                PersonalRecordShowcaseItem(
                                    exerciseName = ex.exerciseName,
                                    detail = detail,
                                    dateLabel = session.scheduledDate.fullEditorialDate(),
                                    sessionId = session.id,
                                )
                            }
                    }
                }
                .distinctBy { it.exerciseName }
                .take(6)
        }

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .testTag("progress_list"),
            contentPadding = PaddingValues(top = 20.dp, bottom = 36.dp),
        ) {
            // 1. Clean Masthead
            item(key = "progress_header") {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    EditorialSectionHeader(eyebrow = "PROGRESS & ANALYTICS")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when (metricFocus) {
                            "volume", "overload" -> "PROGRESSIVE OVERLOAD"
                            "sessions" -> "WEEKLY OUTPUT"
                            "consistency" -> "TRAINING CONSISTENCY"
                            "history" -> "WORKOUT HISTORY"
                            else -> "STRENGTH & PROGRESS"
                        },
                        style = MaterialTheme.typography.displayMedium,
                        color = colors.primaryText,
                        modifier = Modifier.testTag("progress_focus_headline"),
                    )
                }
            }

            // 2. Simple Glanceable Weekly Snapshot (Sessions + Consistency)
            item(key = "progress_weekly_duo") {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.secondarySurface)
                            .border(
                                width = 1.dp,
                                color = if (metricFocus == "sessions") colors.accent.copy(alpha = 0.6f) else colors.divider,
                                shape = RoundedCornerShape(20.dp),
                            )
                            .padding(18.dp),
                    ) {
                        Text(
                            text = "THIS WEEK",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${perf.completedSessionsThisWeek}",
                            style = MaterialTheme.typography.displayMedium,
                            color = colors.primaryText,
                        )
                        val avgLabel = if (frequencySummary.totalCompletedSessions > 0) {
                            String.format(Locale.US, "avg %.1f/wk · %d total", frequencySummary.avgSessionsPerActiveWeek, completedSessions.size)
                        } else {
                            "workouts · 0 total"
                        }
                        Text(
                            text = avgLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.secondarySurface)
                            .border(
                                width = 1.dp,
                                color = if (metricFocus == "consistency") colors.accent.copy(alpha = 0.6f) else colors.divider,
                                shape = RoundedCornerShape(20.dp),
                            )
                            .padding(18.dp),
                    ) {
                        Text(
                            text = "CONSISTENCY",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        ConsistencyRadialGauge(
                            fraction = perf.consistencyPercent?.div(100f),
                            size = 76.dp,
                        ) {
                            Text(
                                text = perf.consistencyPercent?.let { "$it%" } ?: "—",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.primaryText,
                            )
                        }
                    }
                }
            }

            // 3. PROGRESSIVE OVERLOAD HERO & PER-EXERCISE BREAKDOWN
            item(key = "progress_overload_section") {
                Spacer(modifier = Modifier.height(26.dp))
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .testTag("progress_overload_section"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    EditorialSectionHeader(eyebrow = "PROGRESSIVE OVERLOAD")

                    // Plain-language summary banner
                    Surface(
                        color = colors.secondarySurface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (overloadSummary.progressedCount > 0) colors.accent.copy(alpha = 0.55f) else colors.divider,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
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
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = "SESSION-OVER-SESSION GAINS",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.primaryText,
                                    )
                                }
                                EditorialStatusTag(
                                    label = preferredUnit.label,
                                    containerColor = colors.elevatedSurface,
                                    contentColor = colors.accent,
                                )
                            }

                            if (overloadSummary.items.isEmpty()) {
                                Text(
                                    text = "Complete your first workout to start tracking progressive overload. Each time you repeat an exercise, we compare your latest best set against your previous session automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                    modifier = Modifier.testTag("progress_overload_empty"),
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    OverloadSummaryCounter(
                                        label = "PROGRESSED",
                                        value = overloadSummary.progressedCount,
                                        valueColor = colors.accent,
                                    )
                                    OverloadSummaryCounter(
                                        label = "STEADY",
                                        value = overloadSummary.steadyCount,
                                        valueColor = colors.primaryText,
                                    )
                                    OverloadSummaryCounter(
                                        label = "LIGHTER",
                                        value = overloadSummary.deloadCount,
                                        valueColor = colors.warning,
                                    )
                                    OverloadSummaryCounter(
                                        label = "FIRST LOG",
                                        value = overloadSummary.baselineCount,
                                        valueColor = colors.secondaryText,
                                    )
                                }
                            }
                        }
                    }

                    // Top exercise overload comparison cards
                    overloadSummary.items.take(8).forEach { item ->
                        ProgressiveOverloadExerciseRow(
                            item = item,
                            isSelectedForChart = item.exerciseName == activeChartExerciseName,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (item.exerciseName in strengthSeriesByExercise) {
                                    selectedChartExercise = item.exerciseName
                                } else {
                                    onOpenSessionDetail(item.latestSessionId)
                                }
                            },
                        )
                    }
                }
            }

            // 4. EXERCISE-SPECIFIC STRENGTH PROGRESSION CHART
            item(key = "progress_strength_chart") {
                Spacer(modifier = Modifier.height(26.dp))
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .testTag("progress_strength_chart_section"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    EditorialSectionHeader(eyebrow = "LIFT TREND CURVE")

                    if (strengthSeriesByExercise.isEmpty()) {
                        Surface(
                            color = colors.secondarySurface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, colors.divider),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Log weighted sets in 2 or more workouts to see your strength curve grow over time.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.secondaryText,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            strengthSeriesByExercise.keys.forEach { exName ->
                                val selected = exName == activeChartExerciseName
                                val chipInteraction = remember { MutableInteractionSource() }
                                val chipBg by animateColorAsState(
                                    targetValue = if (selected) colors.accent else colors.secondarySurface,
                                    animationSpec = TrainingMotion.microTween(reducedMotion),
                                    label = "chart_chip_bg_$exName",
                                )
                                val chipBorder by animateColorAsState(
                                    targetValue = if (selected) colors.accent else colors.divider,
                                    animationSpec = TrainingMotion.microTween(reducedMotion),
                                    label = "chart_chip_border_$exName",
                                )
                                val chipText by animateColorAsState(
                                    targetValue = if (selected) colors.onAccent else colors.primaryText,
                                    animationSpec = TrainingMotion.microTween(reducedMotion),
                                    label = "chart_chip_text_$exName",
                                )
                                Surface(
                                    color = chipBg,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, chipBorder),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .pressableScale(chipInteraction, pressedScale = 0.92f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(
                                            interactionSource = chipInteraction,
                                            indication = LocalIndication.current,
                                            role = Role.Tab,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedChartExercise = exName
                                            },
                                        )
                                        .testTag("strength_chart_chip_${exName.lowercase().replace(" ", "_")}"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    ) {
                                        Text(
                                            text = exName.uppercase(),
                                            style = TrainingMonoStyles.microCaption,
                                            color = chipText,
                                        )
                                    }
                                }
                            }
                        }

                        StrengthProgressionChartCard(
                            exerciseName = activeChartExerciseName.orEmpty(),
                            points = activeChartPoints,
                            unit = preferredUnit,
                        )
                    }
                }
            }

            // 4B. ANATOMICAL MUSCLE-GROUP TRAINING DISTRIBUTION
            item(key = "progress_muscle_distribution") {
                Spacer(modifier = Modifier.height(26.dp))
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .testTag("progress_muscle_distribution_section"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    EditorialSectionHeader(eyebrow = "MUSCLE-GROUP DISTRIBUTION")
                    MuscleGroupDistributionCard(items = muscleDistribution)
                }
            }

            // 5. Personal Records Showcase
            if (personalRecords.isNotEmpty()) {
                item(key = "progress_pr_showcase") {
                    Spacer(modifier = Modifier.height(26.dp))
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        EditorialSectionHeader(eyebrow = "PERSONAL RECORDS (${personalRecords.size})")
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            personalRecords.forEach { pr ->
                                val prInteraction = remember { MutableInteractionSource() }
                                val isPrPressed by prInteraction.collectIsPressedAsState()
                                val prBorder by animateColorAsState(
                                    targetValue = if (isPrPressed) colors.accent.copy(alpha = 0.65f) else colors.divider,
                                    animationSpec = TrainingMotion.microTween(reducedMotion),
                                    label = "pr_row_border_${pr.exerciseName}",
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pressableScale(prInteraction, pressedScale = 0.975f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.secondarySurface)
                                        .border(1.dp, prBorder, RoundedCornerShape(14.dp))
                                        .clickable(
                                            interactionSource = prInteraction,
                                            indication = LocalIndication.current,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onOpenSessionDetail(pr.sessionId)
                                            },
                                        )
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.EmojiEvents,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = pr.exerciseName.uppercase(),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = pr.dateLabel,
                                                style = TrainingMonoStyles.microCaption,
                                                color = colors.mutedText,
                                            )
                                        }
                                    }
                                    Text(
                                        text = pr.detail,
                                        style = TrainingMonoStyles.telemetryLarge,
                                        color = colors.accent,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. COMPLETE HISTORY — WEEK-WISE, MONTH-WISE & INTERACTIVE CALENDAR
            item(key = "progress_history_header") {
                Spacer(modifier = Modifier.height(28.dp))
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .testTag("progress_complete_history_section"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EditorialSectionHeader(eyebrow = "COMPLETE HISTORY (${filteredHistorySessions.size})")
                    HistoryModeSwitcher(
                        selectedMode = historyMode,
                        onSelectMode = { historyMode = it },
                    )
                    // Status filter chips: ALL | COMPLETED | INCOMPLETE
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HistoryStatusFilter.entries.forEach { statusOption ->
                            val selected = historyStatusFilter == statusOption
                            val filterInteraction = remember { MutableInteractionSource() }
                            val bg by animateColorAsState(
                                targetValue = if (selected) colors.accentSubtle else colors.secondarySurface,
                                animationSpec = TrainingMotion.microTween(reducedMotion),
                                label = "history_filter_bg_${statusOption.name}",
                            )
                            val border by animateColorAsState(
                                targetValue = if (selected) colors.accent else colors.divider,
                                animationSpec = TrainingMotion.microTween(reducedMotion),
                                label = "history_filter_border_${statusOption.name}",
                            )
                            val textCol by animateColorAsState(
                                targetValue = if (selected) colors.accent else colors.secondaryText,
                                animationSpec = TrainingMotion.microTween(reducedMotion),
                                label = "history_filter_text_${statusOption.name}",
                            )
                            Surface(
                                color = bg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, border),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 40.dp)
                                    .pressableScale(filterInteraction, pressedScale = 0.94f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(
                                        interactionSource = filterInteraction,
                                        indication = LocalIndication.current,
                                        role = Role.Tab,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            historyStatusFilter = statusOption
                                        },
                                    )
                                    .testTag("history_status_filter_${statusOption.name.lowercase()}"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = statusOption.label,
                                        style = TrainingMonoStyles.microCaption,
                                        color = textCol,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            when (historyMode) {
                HistoryViewMode.WEEKLY -> {
                    if (weeklyGroups.isEmpty()) {
                        item(key = "history_weekly_empty") {
                            HistoryEmptyCard(
                                message = when (historyStatusFilter) {
                                    HistoryStatusFilter.INCOMPLETE -> "No incomplete or cancelled sessions recorded."
                                    else -> "No matching workouts yet. Once you finish a session, your week-by-week breakdown will appear here."
                                },
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = weeklyGroups,
                            key = { _, grp -> "week_${historyStatusFilter.name}_${grp.weekStart.toIsoString()}" },
                        ) { index, group ->
                            WeeklyHistoryGroupCard(
                                group = group,
                                initiallyExpanded = index == 0,
                                onOpenSessionDetail = onOpenSessionDetail,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                HistoryViewMode.MONTHLY -> {
                    if (monthlyGroups.isEmpty()) {
                        item(key = "history_monthly_empty") {
                            HistoryEmptyCard(
                                message = when (historyStatusFilter) {
                                    HistoryStatusFilter.INCOMPLETE -> "No incomplete or cancelled sessions recorded."
                                    else -> "No matching monthly history yet. Finish workouts to see your month-by-month totals and session logs."
                                },
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = monthlyGroups,
                            key = { _, grp -> "month_${historyStatusFilter.name}_${grp.year}_${grp.month}" },
                        ) { index, group ->
                            MonthlyHistoryGroupCard(
                                group = group,
                                initiallyExpanded = index == 0,
                                onOpenSessionDetail = onOpenSessionDetail,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                HistoryViewMode.CALENDAR -> {
                    item(key = "history_calendar_view") {
                        HistoryCalendarPanel(
                            displayedMonth = displayedCalendarMonth,
                            selectedDate = selectedCalendarDate,
                            today = today,
                            allSessions = filteredHistorySessions,
                            preferredUnit = preferredUnit,
                            onPreviousMonth = {
                                calendarMonthIso = displayedCalendarMonth.previousMonthFirstDay().toIsoString()
                            },
                            onNextMonth = {
                                calendarMonthIso = displayedCalendarMonth.nextMonthFirstDay().toIsoString()
                            },
                            onSelectDate = { picked ->
                                calendarSelectedDateIso = picked.toIsoString()
                            },
                            onOpenSessionDetail = onOpenSessionDetail,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverloadSummaryCounter(
    label: String,
    value: Int,
    valueColor: Color,
) {
    val colors = TrainingTheme.colors
    Column {
        Text(text = label, style = TrainingMonoStyles.microCaption, color = colors.mutedText)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineMedium,
            color = valueColor,
        )
    }
}

@Composable
private fun ProgressiveOverloadExerciseRow(
    item: ExerciseOverloadItem,
    isSelectedForChart: Boolean,
    onClick: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val (tagBg, tagColor) = when (item.status) {
        OverloadStatus.PROGRESSED -> colors.accentSubtle to colors.accent
        OverloadStatus.STEADY -> colors.elevatedSurface to colors.primaryText
        OverloadStatus.DELOAD -> colors.warningSubtle to colors.warning
        OverloadStatus.BASELINE -> colors.elevatedSurface to colors.secondaryText
    }
    val border by animateColorAsState(
        targetValue = when {
            isPressed || isSelectedForChart -> colors.accent.copy(alpha = 0.65f)
            else -> colors.divider
        },
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "overload_border_${item.exerciseName}",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .pressableScale(interactionSource, pressedScale = 0.98f)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.secondarySurface)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("overload_row_${item.exerciseName.lowercase().replace(" ", "_")}"),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = item.exerciseName.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val comparisonText = if (item.previousSummary != null) {
                "${item.previousSummary}  →  ${item.latestSummary}"
            } else {
                "Baseline: ${item.latestSummary}"
            }
            Text(
                text = comparisonText,
                style = TrainingMonoStyles.microCaption,
                color = colors.secondaryText,
            )
            Text(
                text = "${item.muscleGroup}  ·  ${item.sessionCount} session${if (item.sessionCount == 1) "" else "s"}  ·  Last ${item.latestDateLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        EditorialStatusTag(
            label = if (item.status == OverloadStatus.PROGRESSED) "${item.deltaLabel} ↑" else item.deltaLabel,
            containerColor = tagBg,
            contentColor = tagColor,
        )
    }
}

@Composable
private fun MuscleGroupDistributionCard(
    items: List<MuscleDistributionItem>,
) {
    val colors = TrainingTheme.colors
    Surface(
        color = colors.secondarySurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, colors.divider),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (items.isEmpty()) {
            Text(
                text = "Complete workouts to see your anatomical muscle-group set balance across Chest, Back, Shoulders, Arms, Legs, and Core.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                modifier = Modifier.padding(18.dp),
            )
        } else {
            val topSets = items.maxOf { it.totalSets }.coerceAtLeast(1)
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "COMPLETED WORKING SETS BY ANATOMICAL GROUP",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.mutedText,
                )
                items.take(8).forEachIndexed { idx, item ->
                    val pct = (item.shareFraction * 100f).roundToInt()
                    val relativeBar = (item.totalSets.toFloat() / topSets.toFloat()).coerceIn(0.08f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.muscleGroup,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.primaryText,
                            )
                            Text(
                                text = "${item.totalSets} SETS · $pct% (${item.sessionCount}x)",
                                style = TrainingMonoStyles.microCaption,
                                color = if (idx == 0) colors.accent else colors.secondaryText,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.elevatedSurface),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(relativeBar)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (idx == 0) colors.accent else colors.accent.copy(alpha = 0.55f)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryEmptyCard(
    message: String,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    Surface(
        color = colors.secondarySurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.divider),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryText,
            modifier = Modifier.padding(18.dp),
        )
    }
}

@Composable
private fun StrengthProgressionChartCard(
    exerciseName: String,
    points: List<StrengthTrendPoint>,
    unit: WeightUnit,
) {
    val colors = TrainingTheme.colors
    Surface(
        color = colors.secondarySurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, colors.divider),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("strength_progression_chart_card"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            val latest = points.lastOrNull()
            val first = points.firstOrNull()
            val delta = if (latest != null && first != null && points.size >= 2) {
                latest.topWeightConverted - first.topWeightConverted
            } else {
                null
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exerciseName.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = latest?.let {
                            "LATEST TOP SET: ${formatWeightTrimmed(it.topWeightConverted)} ${unit.label} × ${it.reps}"
                        } ?: "NO SESSIONS YET",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.secondaryText,
                    )
                }
                if (delta != null) {
                    val sign = if (delta >= 0.0) "+" else ""
                    EditorialStatusTag(
                        label = "$sign${formatWeightTrimmed(delta)} ${unit.label}",
                        containerColor = if (delta >= 0.0) colors.accentSubtle else colors.warningSubtle,
                        contentColor = if (delta >= 0.0) colors.accent else colors.warning,
                    )
                } else {
                    EditorialStatusTag(
                        label = "BASELINE",
                        containerColor = colors.elevatedSurface,
                        contentColor = colors.secondaryText,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (points.size < 2) {
                Text(
                    text = "Log at least 2 completed sessions with $exerciseName to draw your progression curve.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                )
            } else {
                val minW = points.minOf { it.topWeightConverted }
                val maxW = points.maxOf { it.topWeightConverted }
                val span = (maxW - minW).coerceAtLeast(5.0)
                val paddedMin = (minW - span * 0.15).coerceAtLeast(0.0)
                val paddedMax = maxW + span * 0.15

                val reducedMotion = TrainingTheme.reducedMotion
                val sweepProgress = remember(exerciseName, points) {
                    Animatable(if (reducedMotion) 1f else 0f)
                }
                LaunchedEffect(exerciseName, points, reducedMotion) {
                    if (reducedMotion) {
                        sweepProgress.snapTo(1f)
                    } else {
                        sweepProgress.snapTo(0f)
                        sweepProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = TrainingMotion.emphasisTween(false),
                        )
                    }
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp),
                ) {
                    val padX = 14.dp.toPx()
                    val padTop = 14.dp.toPx()
                    val padBottom = 14.dp.toPx()
                    val plotW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                    for (g in 0..2) {
                        val gy = padTop + (plotH * g / 2f)
                        drawLine(
                            color = colors.divider,
                            start = Offset(padX, gy),
                            end = Offset(size.width - padX, gy),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }

                    val coords = points.mapIndexed { idx, pt ->
                        val x = padX + (plotW * idx / (points.size - 1).coerceAtLeast(1))
                        val normY = ((pt.topWeightConverted - paddedMin) / (paddedMax - paddedMin).coerceAtLeast(1.0)).toFloat()
                        val y = padTop + plotH * (1f - normY.coerceIn(0f, 1f))
                        Offset(x, y)
                    }

                    val fillPath = Path().apply {
                        moveTo(coords.first().x, size.height - padBottom)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, size.height - padBottom)
                        close()
                    }
                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        coords.drop(1).forEach { lineTo(it.x, it.y) }
                    }

                    val revealRight = padX + plotW * sweepProgress.value + 10.dp.toPx()
                    clipRect(left = 0f, top = 0f, right = revealRight.coerceAtMost(size.width), bottom = size.height) {
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(colors.accent.copy(alpha = 0.26f), Color.Transparent),
                                startY = padTop,
                                endY = size.height - padBottom,
                            ),
                        )
                        drawPath(
                            path = linePath,
                            color = colors.accent,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )

                        coords.forEachIndexed { idx, pt ->
                            if (idx == coords.lastIndex) {
                                drawCircle(
                                    color = colors.accent.copy(alpha = 0.28f),
                                    radius = 9.5.dp.toPx(),
                                    center = pt,
                                )
                            }
                            drawCircle(colors.background, radius = 5.5.dp.toPx(), center = pt)
                            drawCircle(
                                color = if (idx == coords.lastIndex) colors.accent else colors.primaryText,
                                radius = 3.8.dp.toPx(),
                                center = pt,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    points.forEach { pt ->
                        Text(
                            text = pt.dateShort,
                            style = TrainingMonoStyles.microCaption,
                            color = colors.mutedText,
                        )
                    }
                }
            }
        }
    }
}
