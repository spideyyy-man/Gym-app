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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.AnatomicalBodyMap
import com.example.core.designsystem.AthleteProfilePillButton
import com.example.core.designsystem.ConsistencyRadialGauge
import com.example.core.designsystem.EditorialDivider
import com.example.core.designsystem.EditorialScreenHeroBanner
import com.example.core.designsystem.EditorialSectionHeader
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.KineticSlidingSegmentedBar
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.pressableScale
import com.example.core.designsystem.rememberAnimatedMetricFloat
import com.example.core.time.ClockProvider
import com.example.core.time.TrainingDate
import com.example.data.local.SessionStatus
import com.example.data.local.WeightUnit
import com.example.data.repository.DashboardRawData
import com.example.data.repository.TrainingRepository
import com.example.domain.model.PresetMuscleGroup
import com.example.domain.model.PresetMuscleSubgroup
import com.example.domain.usecase.ExerciseOverloadItem
import com.example.domain.usecase.HistoryStatusFilter
import com.example.domain.usecase.MuscleProgressionReport
import com.example.domain.usecase.OverloadStatus
import com.example.domain.usecase.ProgressTimeRange
import com.example.domain.usecase.ProgressiveOverloadAndHistoryCalculators
import com.example.domain.usecase.StrengthChartPoint
import com.example.domain.usecase.TrainingDashboardCalculators
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private enum class StrengthChartMetric(val label: String) {
    LOGGED_WEIGHT("LOGGED WEIGHT"),
    ESTIMATED_1RM("EST. 1RM (EPLEY)"),
}

private enum class ProgressSectionTab(val label: String) {
    ALL("ALL"),
    STRENGTH("STRENGTH"),
    BODY("BODY"),
    HISTORY("HISTORY"),
}

/**
 * TRAINING 2.2 — Clean, High-Signal Progress & Analytics Experience.
 *
 * Streamlined to eliminate clutter and answer at a glance:
 * "Am I getting stronger? Which lifts moved up? Which muscles need attention?"
 *
 * - Cinematic dark-plates hero banner with liquid sliding range selector (1W | 1M | 3M | 6M | ALL).
 * - Unified Strength Snapshot Hero Card consolidating verdict, sessions, gains, and consistency gauge.
 * - Clean, scannable Progressive Overload rows (top 5 by default + expandable reveal) preserving honest trade-offs.
 * - Interactive Strength Progression Curve with liquid LOGGED WEIGHT vs. EST. 1RM switcher.
 * - Animated Anatomical Muscle Balance bars + compact Neglected Muscle alert strip.
 * - Personal Records showcase (top 5 + expand) and Complete History (Weekly, Monthly, Interactive Calendar).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProgressDestinationScreen(
    repository: TrainingRepository,
    clock: ClockProvider,
    metricFocus: String,
    onOpenSessionDetail: (Long) -> Unit,
    onOpenProfile: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val rawData by repository.dashboardDataFlow.collectAsStateWithLifecycle(initialValue = null)
    val bodyMeasurements by repository.observeBodyMeasurements().collectAsStateWithLifecycle(initialValue = emptyList())

    val today = remember(clock) { clock.today() }
    var selectedRange by rememberSaveable { mutableStateOf(ProgressTimeRange.ALL_TIME) }
    var selectedSectionTab by rememberSaveable { mutableStateOf(ProgressSectionTab.ALL) }
    var selectedChartExercise by rememberSaveable { mutableStateOf<String?>(null) }
    var chartMetric by rememberSaveable { mutableStateOf(StrengthChartMetric.LOGGED_WEIGHT) }
    var historyMode by rememberSaveable { mutableStateOf(HistoryViewMode.WEEKLY) }
    var historyStatusFilter by rememberSaveable { mutableStateOf(HistoryStatusFilter.ALL) }
    var calendarMonthIso by rememberSaveable { mutableStateOf(today.firstOfMonth().toIsoString()) }
    var calendarSelectedDateIso by rememberSaveable { mutableStateOf(today.toIsoString()) }

    var showAllOverload by rememberSaveable { mutableStateOf(false) }
    var showAllMuscles by rememberSaveable { mutableStateOf(false) }
    var showAllPrs by rememberSaveable { mutableStateOf(false) }

    val displayedCalendarMonth = remember(calendarMonthIso) {
        TrainingDate.fromIsoStringOrNull(calendarMonthIso) ?: today.firstOfMonth()
    }
    val selectedCalendarDate = remember(calendarSelectedDateIso) {
        TrainingDate.fromIsoStringOrNull(calendarSelectedDateIso) ?: today
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("progress_destination_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        val data: DashboardRawData = rawData ?: return@Box
        val preferredUnit = data.userProfile.preferredUnit

        val scopedSessions = remember(data.allSessions, selectedRange, today) {
            ProgressiveOverloadAndHistoryCalculators.filterSessionsByTimeRange(
                allSessions = data.allSessions,
                range = selectedRange,
                today = today,
            )
        }
        val completedInRange = remember(scopedSessions) {
            scopedSessions.filter { it.status == SessionStatus.COMPLETED }
        }
        val perf = remember(data) {
            TrainingDashboardCalculators.calculatePerformanceSnapshot(
                today = today,
                activePlan = data.activePlan,
                allSessions = data.allSessions,
                preferredUnit = preferredUnit,
                weeklyOverrides = data.weeklyOverrides,
            )
        }
        val frequencySummary = remember(scopedSessions, today) {
            ProgressiveOverloadAndHistoryCalculators.calculateTrainingFrequency(
                allSessions = scopedSessions,
                today = today,
            )
        }
        val muscleReport = remember(data.allSessions, selectedRange, today) {
            ProgressiveOverloadAndHistoryCalculators.calculateMuscleGroupProgression(
                allSessions = data.allSessions,
                range = selectedRange,
                today = today,
            )
        }
        val muscleFreshnessReport = remember(data.allSessions, today) {
            ProgressiveOverloadAndHistoryCalculators.calculateMuscleFreshness(
                allSessions = data.allSessions,
                today = today,
            )
        }
        val overloadSummary = remember(scopedSessions, preferredUnit) {
            ProgressiveOverloadAndHistoryCalculators.calculateProgressiveOverload(
                allSessions = scopedSessions,
                preferredUnit = preferredUnit,
            )
        }
        val strengthSeriesByExercise = remember(scopedSessions, preferredUnit) {
            ProgressiveOverloadAndHistoryCalculators.buildStrengthProgressionSeries(
                allSessions = scopedSessions,
                preferredUnit = preferredUnit,
            )
        }
        val personalRecords = remember(scopedSessions, preferredUnit) {
            ProgressiveOverloadAndHistoryCalculators.calculatePersonalRecordsWithComparison(
                allSessions = scopedSessions,
                preferredUnit = preferredUnit,
            )
        }
        val filteredHistorySessions = remember(scopedSessions, historyStatusFilter) {
            ProgressiveOverloadAndHistoryCalculators.filterSessionsByStatus(
                allSessions = scopedSessions,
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

        val activeChartExerciseName = remember(selectedChartExercise, strengthSeriesByExercise) {
            selectedChartExercise?.takeIf { it in strengthSeriesByExercise }
                ?: strengthSeriesByExercise.keys.firstOrNull()
        }
        val activeChartPoints = activeChartExerciseName?.let { strengthSeriesByExercise[it] }.orEmpty()

        val focusTitle = when (metricFocus) {
            "volume", "overload" -> "PROGRESSIVE OVERLOAD"
            "sessions" -> "WEEKLY OUTPUT"
            "consistency" -> "CONSISTENCY"
            "history" -> "WORKOUT HISTORY"
            else -> "STRENGTH & PROGRESS"
        }

        val verdictHeadline = when {
            completedInRange.isEmpty() -> "READY FOR YOUR FIRST LOG"
            overloadSummary.progressedCount > 0 ->
                "${overloadSummary.progressedCount} LIFT${if (overloadSummary.progressedCount == 1) "" else "S"} PROGRESSED"
            overloadSummary.heavierLowerRepsCount > 0 ->
                "HEAVIER LOAD · FEWER REPS"
            overloadSummary.steadyCount > 0 ->
                "STRENGTH HOLDING STEADY"
            overloadSummary.deloadCount > 0 ->
                "LIGHTER THAN PRIOR SESSION"
            else -> "BASELINE ESTABLISHED"
        }
        val verdictSubtitle = when {
            completedInRange.isEmpty() ->
                "Finish a workout in Log to track weight, rep, and muscle progression automatically."
            overloadSummary.progressedCount > 0 && overloadSummary.heavierLowerRepsCount > 0 ->
                "${overloadSummary.progressedCount} clean gains · ${overloadSummary.heavierLowerRepsCount} heavier at fewer reps."
            overloadSummary.progressedCount > 0 ->
                "Verified gains across ${completedInRange.size} completed session${if (completedInRange.size == 1) "" else "s"} (${preferredUnit.label})."
            overloadSummary.heavierLowerRepsCount > 0 ->
                "Weight rose while reps dipped — match prior reps to confirm full overload."
            overloadSummary.baselineCount == overloadSummary.items.size ->
                "Repeat these lifts next session to unlock side-by-side overload comparison."
            else ->
                "${completedInRange.size} session${if (completedInRange.size == 1) "" else "s"} analyzed in ${selectedRange.shortLabel}."
        }

        val nextOpportunity = remember(overloadSummary, muscleReport, preferredUnit) {
            ProgressiveOverloadAndHistoryCalculators.buildNextOpportunityInsight(
                overloadSummary = overloadSummary,
                muscleReport = muscleReport,
                preferredUnit = preferredUnit,
            )
        }

        val animatedSessionsThisWeek = rememberAnimatedMetricFloat(
            targetValue = perf.completedSessionsThisWeek.toFloat(),
            key = "prog_sessions_${selectedRange.name}",
        ).roundToInt()
        val animatedProgressed = rememberAnimatedMetricFloat(
            targetValue = overloadSummary.progressedCount.toFloat(),
            key = "prog_gained_${selectedRange.name}",
        ).roundToInt()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .testTag("progress_list"),
            contentPadding = PaddingValues(top = 16.dp, bottom = 36.dp),
        ) {
            // 1. Cinematic Dark Plates Hero Banner + Liquid Sliding Time-Range Bar
            item(key = "progress_header") {
                EditorialScreenHeroBanner(
                    imageRes = R.drawable.img_auth_signup_pulse_1796211062661,
                    eyebrow = "PROGRESS & ANALYTICS",
                    title = focusTitle,
                    subtitle = "${completedInRange.size} completed session${if (completedInRange.size == 1) "" else "s"} · Unit ${preferredUnit.label}",
                    titleTestTag = "progress_focus_headline",
                    minHeight = 136.dp,
                    trailingActions = {
                        AthleteProfilePillButton(
                            displayName = data.userProfile.displayName,
                            unitLabel = preferredUnit.label,
                            onClick = onOpenProfile,
                            modifier = Modifier.testTag("progress_profile_button"),
                        )
                    },
                    bottomSlot = {
                        KineticSlidingSegmentedBar(
                            options = ProgressTimeRange.entries,
                            selectedOption = selectedRange,
                            labelOf = { it.shortLabel },
                            testTagOf = { "progress_range_${it.name.lowercase()}" },
                            onSelect = { selectedRange = it },
                            height = 40.dp,
                        )
                    },
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }

            // 1b. Clean Sub-Tab Switcher (ALL | STRENGTH | BODY | HISTORY) — eliminates endless scrolling!
            item(key = "progress_section_tabs") {
                Spacer(modifier = Modifier.height(10.dp))
                KineticSlidingSegmentedBar(
                    options = ProgressSectionTab.entries,
                    selectedOption = selectedSectionTab,
                    labelOf = { it.label },
                    testTagOf = { "progress_tab_${it.name.lowercase()}" },
                    onSelect = { selectedSectionTab = it },
                    height = 42.dp,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }

            val showStrengthSections = selectedSectionTab == ProgressSectionTab.ALL || selectedSectionTab == ProgressSectionTab.STRENGTH
            val showBodySection = selectedSectionTab == ProgressSectionTab.ALL || selectedSectionTab == ProgressSectionTab.BODY
            val showHistorySection = selectedSectionTab == ProgressSectionTab.ALL || selectedSectionTab == ProgressSectionTab.HISTORY

            // 2. Unified Strength Snapshot Card (Verdict + 3 Clean KPIs in one uncluttered card)
            if (showStrengthSections) {
                item(key = "progress_verdict_hero") {
                Spacer(modifier = Modifier.height(14.dp))
                val accentBorder = when {
                    overloadSummary.progressedCount > 0 -> colors.accent.copy(alpha = 0.50f)
                    overloadSummary.heavierLowerRepsCount > 0 -> colors.warning.copy(alpha = 0.50f)
                    else -> colors.divider
                }
                Surface(
                    color = colors.secondarySurface.copy(alpha = 0.80f),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, accentBorder),
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .testTag("progress_verdict_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "STRENGTH VERDICT · ${selectedRange.shortLabel}",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.accent,
                                )
                                EditorialStatusTag(
                                    label = preferredUnit.label,
                                    containerColor = colors.elevatedSurface,
                                    contentColor = colors.accent,
                                )
                            }
                            Text(
                                text = verdictHeadline,
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.primaryText,
                            )
                            Text(
                                text = verdictSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        EditorialDivider()

                        // 3-Column Scannable KPI Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "THIS WEEK",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.mutedText,
                                )
                                Text(
                                    text = "$animatedSessionsThisWeek",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = colors.primaryText,
                                )
                                val avgText = if (frequencySummary.totalCompletedSessions > 0) {
                                    String.format(Locale.US, "avg %.1f/wk", frequencySummary.avgSessionsPerActiveWeek)
                                } else {
                                    "${completedInRange.size} in ${selectedRange.shortLabel}"
                                }
                                Text(
                                    text = avgText,
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(52.dp)
                                    .background(colors.divider),
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "PROGRESSED",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.mutedText,
                                )
                                Text(
                                    text = "$animatedProgressed",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = if (overloadSummary.progressedCount > 0) colors.accent else colors.primaryText,
                                )
                                Text(
                                    text = when {
                                        overloadSummary.heavierLowerRepsCount > 0 ->
                                            "${overloadSummary.heavierLowerRepsCount} heavier/low"
                                        overloadSummary.items.isNotEmpty() ->
                                            "of ${overloadSummary.items.size} lifts"
                                        else -> "no lifts yet"
                                    },
                                    style = TrainingMonoStyles.microCaption,
                                    color = if (overloadSummary.heavierLowerRepsCount > 0) colors.warning else colors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(52.dp)
                                    .background(colors.divider),
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "CONSISTENCY",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.mutedText,
                                )
                                ConsistencyRadialGauge(
                                    fraction = perf.consistencyPercent?.div(100f),
                                    size = 56.dp,
                                ) {
                                    Text(
                                        text = perf.consistencyPercent?.let { "$it%" } ?: "—",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.primaryText,
                                    )
                                }
                            }
                        }

                        // Next Opportunity Coaching Strip (Section 7.1)
                        Surface(
                            color = colors.elevatedSurface.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("progress_next_opportunity_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = "NEXT OPPORTUNITY",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.accent,
                                )
                                Text(
                                    text = nextOpportunity,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.primaryText,
                                )
                            }
                        }
                    }
                }
            }

            // 3. PROGRESSIVE OVERLOAD — CLEAN, SCANNABLE LIFT COMPARISONS
            item(key = "progress_overload_section") {
                Spacer(modifier = Modifier.height(24.dp))
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .testTag("progress_overload_section"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EditorialSectionHeader(eyebrow = "PROGRESSIVE OVERLOAD")
                        if (overloadSummary.items.isNotEmpty()) {
                            Text(
                                text = "TAP LIFT TO CHART",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.mutedText,
                            )
                        }
                    }

                    if (overloadSummary.items.isEmpty()) {
                        Surface(
                            color = colors.secondarySurface.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .padding(16.dp)
                                    .testTag("progress_overload_empty"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = "Complete 2 sessions of the same lift to automatically measure real weight and rep progression.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                )
                            }
                        }
                    } else {
                        // Clean single-row status summary strip
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OverloadPillMetric(
                                label = "PROGRESSED",
                                count = overloadSummary.progressedCount,
                                tint = colors.accent,
                                container = colors.accentSubtle,
                            )
                            if (overloadSummary.heavierLowerRepsCount > 0) {
                                OverloadPillMetric(
                                    label = "HEAVIER · LOW REPS",
                                    count = overloadSummary.heavierLowerRepsCount,
                                    tint = colors.warning,
                                    container = colors.warningSubtle,
                                )
                            }
                            if (overloadSummary.steadyCount > 0) {
                                OverloadPillMetric(
                                    label = "STEADY",
                                    count = overloadSummary.steadyCount,
                                    tint = colors.primaryText,
                                    container = colors.elevatedSurface,
                                )
                            }
                            if (overloadSummary.deloadCount > 0) {
                                OverloadPillMetric(
                                    label = "LIGHTER",
                                    count = overloadSummary.deloadCount,
                                    tint = colors.destructive,
                                    container = colors.warningSubtle,
                                )
                            }
                            if (overloadSummary.baselineCount > 0) {
                                OverloadPillMetric(
                                    label = "BASELINE",
                                    count = overloadSummary.baselineCount,
                                    tint = colors.secondaryText,
                                    container = colors.elevatedSurface,
                                )
                            }
                        }

                        val visibleOverloadItems = if (showAllOverload) {
                            overloadSummary.items
                        } else {
                            overloadSummary.items.take(5)
                        }

                        visibleOverloadItems.forEach { item ->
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

                        if (overloadSummary.items.size > 5) {
                            CleanExpandToggleRow(
                                expanded = showAllOverload,
                                expandLabel = "SHOW ALL ${overloadSummary.items.size} LIFTS",
                                collapseLabel = "SHOW TOP 5",
                                onToggle = { showAllOverload = !showAllOverload },
                            )
                        }
                    }
                }
            }

            // 4. STRENGTH PROGRESSION CURVE (LOGGED WEIGHT vs. EST. 1RM)
            item(key = "progress_strength_chart") {
                Spacer(modifier = Modifier.height(26.dp))
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .testTag("progress_strength_chart_section"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EditorialSectionHeader(eyebrow = "STRENGTH CURVE")

                    if (strengthSeriesByExercise.isEmpty()) {
                        Surface(
                            color = colors.secondarySurface.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Log weighted sets in 2 or more completed workouts to plot your logged weight and estimated 1RM curve.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                                modifier = Modifier.padding(16.dp),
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
                                        .defaultMinSize(minHeight = 42.dp)
                                        .pressableScale(chipInteraction, pressedScale = 0.93f)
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
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    ) {
                                        Text(
                                            text = exName.uppercase(),
                                            style = TrainingMonoStyles.microCaption,
                                            color = chipText,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }

                        // Liquid sliding switcher for LOGGED WEIGHT vs. EST. 1RM
                        KineticSlidingSegmentedBar(
                            options = StrengthChartMetric.entries,
                            selectedOption = chartMetric,
                            labelOf = { it.label },
                            testTagOf = {
                                if (it == StrengthChartMetric.LOGGED_WEIGHT) "chart_metric_logged" else "chart_metric_e1rm"
                            },
                            onSelect = { chartMetric = it },
                            height = 42.dp,
                        )

                        StrengthProgressionChartCard(
                            exerciseName = activeChartExerciseName.orEmpty(),
                            points = activeChartPoints,
                            unit = preferredUnit,
                            metric = chartMetric,
                            onOpenSessionDetail = onOpenSessionDetail,
                        )
                    }
                }
            }

            // 5. ANATOMICAL MUSCLE BALANCE + NEGLECTED MUSCLES
            item(key = "progress_muscle_distribution") {
                Spacer(modifier = Modifier.height(26.dp))
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .testTag("progress_muscle_distribution_section"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EditorialSectionHeader(eyebrow = "MUSCLE BALANCE & RECOVERY")
                    MuscleFreshnessReadinessCard(
                        report = muscleFreshnessReport,
                        cardTestTag = "progress_muscle_freshness_card",
                    )
                    MuscleGroupProgressionCard(
                        report = muscleReport,
                        showAll = showAllMuscles,
                        onToggleShowAll = { showAllMuscles = !showAllMuscles },
                    )
                }
            }

            // 6. PERSONAL RECORDS (TOP 5 CLEAN CARDS + EXPAND)
            if (personalRecords.isNotEmpty()) {
                item(key = "progress_pr_showcase") {
                    Spacer(modifier = Modifier.height(26.dp))
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .testTag("progress_pr_section"),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        EditorialSectionHeader(eyebrow = "PERSONAL RECORDS (${personalRecords.size})")

                        val visiblePrs = if (showAllPrs) personalRecords else personalRecords.take(5)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            visiblePrs.forEach { pr ->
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
                                        .pressableScale(prInteraction, pressedScale = 0.98f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.secondarySurface)
                                        .border(1.dp, prBorder, RoundedCornerShape(16.dp))
                                        .clickable(
                                            interactionSource = prInteraction,
                                            indication = LocalIndication.current,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onOpenSessionDetail(pr.sessionId)
                                            },
                                        )
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("pr_row_${pr.exerciseName.lowercase().replace(" ", "_")}"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.accentSubtle),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.EmojiEvents,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = pr.exerciseName.uppercase(),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val metaText = if (pr.previousRecordDisplay != null) {
                                                "${pr.dateLabel} · prev ${pr.previousRecordDisplay}"
                                            } else {
                                                pr.dateLabel
                                            }
                                            Text(
                                                text = metaText,
                                                style = TrainingMonoStyles.microCaption,
                                                color = colors.mutedText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = pr.bestDisplay,
                                            style = TrainingMonoStyles.telemetryLarge,
                                            color = colors.accent,
                                        )
                                        if (pr.improvementLabel != null) {
                                            EditorialStatusTag(
                                                label = pr.improvementLabel,
                                                containerColor = colors.accentSubtle,
                                                contentColor = colors.accent,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (personalRecords.size > 5) {
                            CleanExpandToggleRow(
                                expanded = showAllPrs,
                                expandLabel = "VIEW ALL ${personalRecords.size} RECORDS",
                                collapseLabel = "SHOW TOP 5",
                                onToggle = { showAllPrs = !showAllPrs },
                            )
                        }
                    }
                }
            }
            }

            // 6b. BODYWEIGHT & MEASUREMENTS TRACKER (LOCAL ROOM PERSISTENCE)
            if (showBodySection) {
                item(key = "progress_body_measurements") {
                    Spacer(modifier = Modifier.height(if (selectedSectionTab == ProgressSectionTab.BODY) 14.dp else 26.dp))
                    BodyMeasurementsSection(
                        measurements = bodyMeasurements,
                        preferredUnit = preferredUnit,
                        onLogMeasurement = { weightKg, heightCm, bf, waist, chest, arms, notes ->
                            scope.launch {
                                repository.logBodyMeasurement(
                                    recordedDate = today,
                                    weightKg = weightKg,
                                    heightCm = heightCm,
                                    bodyFatPercent = bf,
                                    waistCm = waist,
                                    chestCm = chest,
                                    armsCm = arms,
                                    notes = notes,
                                )
                            }
                        },
                        onDeleteMeasurement = { id ->
                            scope.launch { repository.deleteBodyMeasurement(id) }
                        },
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }

            // 7. COMPLETE HISTORY — WEEKLY, MONTHLY & INTERACTIVE CALENDAR
            if (showHistorySection) {
                item(key = "progress_history_header") {
                Spacer(modifier = Modifier.height(if (selectedSectionTab == ProgressSectionTab.HISTORY) 14.dp else 26.dp))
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
                Spacer(modifier = Modifier.height(12.dp))
            }

            when (historyMode) {
                HistoryViewMode.WEEKLY -> {
                    if (weeklyGroups.isEmpty()) {
                        item(key = "history_weekly_empty") {
                            HistoryEmptyCard(
                                message = when (historyStatusFilter) {
                                    HistoryStatusFilter.INCOMPLETE -> "No incomplete or cancelled sessions in ${selectedRange.shortLabel}."
                                    else -> "No matching workouts in ${selectedRange.shortLabel}. Finish a session to see your weekly breakdown."
                                },
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = weeklyGroups,
                            key = { _, grp -> "week_${selectedRange.name}_${historyStatusFilter.name}_${grp.weekStart.toIsoString()}" },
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
                                    HistoryStatusFilter.INCOMPLETE -> "No incomplete or cancelled sessions in ${selectedRange.shortLabel}."
                                    else -> "No matching monthly history in ${selectedRange.shortLabel}."
                                },
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = monthlyGroups,
                            key = { _, grp -> "month_${selectedRange.name}_${historyStatusFilter.name}_${grp.year}_${grp.month}" },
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
}

@Composable
private fun OverloadPillMetric(
    label: String,
    count: Int,
    tint: Color,
    container: Color,
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.30f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                text = count.toString(),
                style = TrainingMonoStyles.microCaption,
                color = tint,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = TrainingMonoStyles.microCaption,
                color = tint.copy(alpha = 0.88f),
            )
        }
    }
}

@Composable
private fun CleanExpandToggleRow(
    expanded: Boolean,
    expandLabel: String,
    collapseLabel: String,
    onToggle: () -> Unit,
) {
    val colors = TrainingTheme.colors
    Surface(
        color = colors.secondarySurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.divider),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (expanded) collapseLabel else expandLabel,
                style = TrainingMonoStyles.microCaption,
                color = colors.accent,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(16.dp),
            )
        }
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

    val (tagBg, tagColor, badgeText) = when (item.status) {
        OverloadStatus.PROGRESSED -> Triple(colors.accentSubtle, colors.accent, "${item.deltaLabel} ↑")
        OverloadStatus.HEAVIER_LOWER_REPS -> Triple(colors.warningSubtle, colors.warning, "HEAVIER · LOW REPS")
        OverloadStatus.STEADY -> Triple(colors.elevatedSurface, colors.primaryText, item.deltaLabel)
        OverloadStatus.DELOAD -> Triple(colors.warningSubtle, colors.destructive, item.deltaLabel)
        OverloadStatus.BASELINE -> Triple(colors.elevatedSurface, colors.secondaryText, item.deltaLabel)
    }
    val border by animateColorAsState(
        targetValue = when {
            isPressed || isSelectedForChart -> colors.accent.copy(alpha = 0.65f)
            item.status == OverloadStatus.HEAVIER_LOWER_REPS -> colors.warning.copy(alpha = 0.40f)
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
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("overload_row_${item.exerciseName.lowercase().replace(" ", "_")}"),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = item.exerciseName.uppercase(),
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val comparisonText = if (item.previousSummary != null) {
                "${item.previousSummary}  →  ${item.latestSummary}"
            } else {
                "First log · ${item.latestSummary}"
            }
            Text(
                text = comparisonText,
                style = TrainingMonoStyles.microCaption,
                color = colors.primaryText.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.coachingFeedback.isNotBlank()) {
                Text(
                    text = item.coachingFeedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "${item.muscleGroup} · ${item.sessionCount}x · ${item.latestDateLabel}",
                style = TrainingMonoStyles.microCaption,
                color = colors.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            EditorialStatusTag(
                label = badgeText,
                containerColor = tagBg,
                contentColor = tagColor,
            )
            if (item.threeSessionRisingTrend) {
                EditorialStatusTag(
                    label = "3X TREND ↑",
                    containerColor = colors.accentSubtle,
                    contentColor = colors.accent,
                )
            }
            if (item.status == OverloadStatus.HEAVIER_LOWER_REPS) {
                Text(
                    text = item.deltaLabel,
                    style = TrainingMonoStyles.microCaption,
                    color = colors.warning,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MuscleGroupProgressionCard(
    report: MuscleProgressionReport,
    showAll: Boolean,
    onToggleShowAll: () -> Unit,
) {
    val colors = TrainingTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (report.trainedMuscles.isNotEmpty()) {
            val (topVolumeSubgroups, trainedSubgroups) = remember(report.trainedMuscles) {
                val primaryList = mutableListOf<PresetMuscleSubgroup>()
                val secondaryList = mutableListOf<PresetMuscleSubgroup>()
                report.trainedMuscles.forEachIndexed { idx, item ->
                    val mapped = mapMuscleNameToSubgroups(item.muscleGroup)
                    if (idx < 2 || item.shareFraction >= 0.18f) {
                        primaryList += mapped
                    } else {
                        secondaryList += mapped
                    }
                }
                primaryList.distinct() to secondaryList.distinct().filterNot { it in primaryList }
            }

            Surface(
                color = colors.secondarySurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, colors.divider),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("progress_muscle_heatmap_card"),
            ) {
                Column(modifier = Modifier.padding(top = 14.dp)) {
                    Text(
                        text = "ANATOMICAL VOLUME HEATMAP",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.mutedText,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    AnatomicalBodyMap(
                        primarySubgroups = topVolumeSubgroups,
                        secondarySubgroups = trainedSubgroups,
                        primaryLabel = "TOP VOLUME",
                        secondaryLabel = "TRAINED",
                    )
                }
            }
        }

        Surface(
            color = colors.secondarySurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, colors.divider),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (report.trainedMuscles.isEmpty()) {
                Text(
                    text = "Complete workouts to view anatomical set distribution, weekly frequency, and under-trained muscles.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                val topSets = report.trainedMuscles.maxOf { it.totalSets }.coerceAtLeast(1)
                val visibleMuscles = if (showAll) report.trainedMuscles else report.trainedMuscles.take(6)

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Text(
                        text = "WORKING SETS & WEEKLY FREQUENCY",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.mutedText,
                    )
                    visibleMuscles.forEachIndexed { idx, item ->
                        val pct = (item.shareFraction * 100f).roundToInt()
                        val targetBar = (item.totalSets.toFloat() / topSets.toFloat()).coerceIn(0.08f, 1f)
                        val animatedBar = rememberAnimatedMetricFloat(
                            targetValue = targetBar,
                            key = "muscle_bar_${item.muscleGroup}_${item.totalSets}",
                        )
                        val freqText = String.format(Locale.US, "%.1f/wk", item.weeklyFrequency)
                        val indirectSuffix = if (item.indirectWeightedSets > 0.0) {
                            " (+${formatWeightTrimmed(item.indirectWeightedSets)} ind)"
                        } else {
                            ""
                        }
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
                                    text = "${item.directSets} direct$indirectSuffix · $freqText · $pct%",
                                    style = TrainingMonoStyles.microCaption,
                                    color = if (idx == 0) colors.accent else colors.secondaryText,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colors.elevatedSurface),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedBar.coerceIn(0.04f, 1f))
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            if (idx == 0) {
                                                Brush.horizontalGradient(
                                                    colors = listOf(colors.accent.copy(alpha = 0.72f), colors.accent),
                                                )
                                            } else {
                                                Brush.horizontalGradient(
                                                    colors = listOf(
                                                        colors.accent.copy(alpha = 0.35f),
                                                        colors.accent.copy(alpha = 0.62f),
                                                    ),
                                                )
                                            },
                                        ),
                                )
                            }
                        }
                    }

                    if (report.indirectOnlyCredits.isNotEmpty()) {
                        EditorialDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "SECONDARY / INDIRECT STIMULUS ONLY (0.5× CREDIT)",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.mutedText,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                report.indirectOnlyCredits.forEach { credit ->
                                    EditorialStatusTag(
                                        label = "${credit.muscleGroup} +${formatWeightTrimmed(credit.indirectWeightedSets)}",
                                        containerColor = colors.elevatedSurface,
                                        contentColor = colors.secondaryText,
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = report.weightingDisclosure,
                        style = TrainingMonoStyles.microCaption,
                        color = colors.mutedText,
                        modifier = Modifier.testTag("progress_muscle_model_disclosure"),
                    )

                    if (report.trainedMuscles.size > 6) {
                        Spacer(modifier = Modifier.height(2.dp))
                        CleanExpandToggleRow(
                            expanded = showAll,
                            expandLabel = "SHOW ALL ${report.trainedMuscles.size} MUSCLE GROUPS",
                            collapseLabel = "SHOW TOP 6",
                            onToggle = onToggleShowAll,
                        )
                    }
                }
            }
        }

        if (report.neglectedMuscles.isNotEmpty() && report.trainedMuscles.isNotEmpty()) {
            Surface(
                color = colors.secondarySurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.42f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("progress_neglected_muscles_card"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = "Neglected muscle groups",
                            tint = colors.warning,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "UNDER-TRAINED IN RANGE (0 SETS)",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.warning,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        report.neglectedMuscles.forEach { muscle ->
                            EditorialStatusTag(
                                label = muscle,
                                containerColor = colors.warningSubtle,
                                contentColor = colors.warning,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun mapMuscleNameToSubgroups(muscleLabel: String): List<PresetMuscleSubgroup> {
    val norm = muscleLabel.trim().uppercase()
    // Exact or partial subgroup match first
    val directSub = PresetMuscleSubgroup.entries.filter { sub ->
        sub.displayName.equals(norm, ignoreCase = true) ||
            sub.name.equals(norm, ignoreCase = true) ||
            norm.contains(sub.displayName, ignoreCase = true)
    }
    if (directSub.isNotEmpty()) return directSub

    // Major anatomical group fallback
    val matchedGroup = when {
        norm.contains("CHEST") || norm.contains("PEC") -> PresetMuscleGroup.CHEST
        norm.contains("BACK") || norm.contains("LAT") || norm.contains("TRAP") -> PresetMuscleGroup.BACK
        norm.contains("SHOULDER") || norm.contains("DELT") -> PresetMuscleGroup.SHOULDERS
        norm.contains("ARM") -> PresetMuscleGroup.ARMS
        norm.contains("LEG") || norm.contains("LOWER") -> PresetMuscleGroup.LEGS
        norm.contains("CORE") || norm.contains("AB") -> PresetMuscleGroup.CORE
        else -> PresetMuscleGroup.entries.firstOrNull { it.name.equals(norm, ignoreCase = true) }
    }
    if (matchedGroup != null) {
        return PresetMuscleSubgroup.entries.filter { it.parent == matchedGroup }
    }
    return when {
        norm.contains("BICEP") -> listOf(PresetMuscleSubgroup.BICEPS)
        norm.contains("TRICEP") -> listOf(PresetMuscleSubgroup.TRICEPS)
        norm.contains("FOREARM") -> listOf(PresetMuscleSubgroup.FOREARMS)
        norm.contains("QUAD") -> listOf(PresetMuscleSubgroup.QUADRICEPS)
        norm.contains("HAM") -> listOf(PresetMuscleSubgroup.HAMSTRINGS)
        norm.contains("GLUTE") -> listOf(PresetMuscleSubgroup.GLUTES)
        norm.contains("CALF") || norm.contains("CALV") -> listOf(PresetMuscleSubgroup.CALVES)
        else -> emptyList()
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
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun StrengthProgressionChartCard(
    exerciseName: String,
    points: List<StrengthChartPoint>,
    unit: WeightUnit,
    metric: StrengthChartMetric,
    onOpenSessionDetail: (Long) -> Unit = {},
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    val isEstimate = metric == StrengthChartMetric.ESTIMATED_1RM
    val values = remember(points, metric) {
        points.map { pt ->
            if (isEstimate) pt.estimated1RmConverted else pt.loggedWeightConverted
        }
    }
    var selectedIndex by remember(exerciseName, points.size) {
        mutableStateOf((points.lastIndex).coerceAtLeast(0))
    }
    val safeIndex = selectedIndex.coerceIn(0, (points.lastIndex).coerceAtLeast(0))
    val inspectedPoint = points.getOrNull(safeIndex)

    Surface(
        color = colors.secondarySurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, colors.divider),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("strength_progression_chart_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val latest = points.lastOrNull()
            val first = points.firstOrNull()
            val delta = if (values.size >= 2) values.last() - values.first() else null
            val repDelta = if (latest != null && first != null && points.size >= 2) {
                latest.reps - first.reps
            } else {
                null
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = exerciseName.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isEstimate) {
                            EditorialStatusTag(
                                label = "ESTIMATE",
                                containerColor = colors.elevatedSurface,
                                contentColor = colors.secondaryText,
                            )
                        }
                    }
                    Text(
                        text = latest?.let {
                            if (isEstimate) {
                                "Est. 1RM ${formatWeightTrimmed(it.estimated1RmConverted)} ${unit.label} (${formatWeightTrimmed(it.loggedWeightConverted)} × ${it.reps})"
                            } else {
                                "Latest ${formatWeightTrimmed(it.loggedWeightConverted)} ${unit.label} × ${it.reps}"
                            }
                        } ?: "No sessions yet",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.secondaryText,
                    )
                }
                if (delta != null) {
                    val sign = if (delta >= 0.0) "+" else ""
                    val repNote = if (!isEstimate && repDelta != null && repDelta != 0) {
                        val rSign = if (repDelta > 0) "+" else ""
                        " · ${rSign}$repDelta R"
                    } else {
                        ""
                    }
                    val positiveTone = if (isEstimate) {
                        delta >= 0.0
                    } else {
                        (delta > 0.0 && (repDelta ?: 0) >= -1) || (delta == 0.0 && (repDelta ?: 0) >= 0)
                    }
                    EditorialStatusTag(
                        label = "$sign${formatWeightTrimmed(delta)} ${unit.label}$repNote",
                        containerColor = if (positiveTone) colors.accentSubtle else colors.warningSubtle,
                        contentColor = if (positiveTone) colors.accent else colors.warning,
                    )
                } else {
                    EditorialStatusTag(
                        label = "BASELINE",
                        containerColor = colors.elevatedSurface,
                        contentColor = colors.secondaryText,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (points.size < 2) {
                Text(
                    text = "Log at least 2 completed sessions with $exerciseName to chart your ${if (isEstimate) "estimated 1RM" else "logged weight"} curve.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                )
            } else {
                val minW = values.minOrNull() ?: 0.0
                val maxW = values.maxOrNull() ?: 10.0
                val span = (maxW - minW).coerceAtLeast(5.0)
                val paddedMin = (minW - span * 0.15).coerceAtLeast(0.0)
                val paddedMax = maxW + span * 0.15

                val reducedMotion = TrainingTheme.reducedMotion
                val sweepProgress = remember(exerciseName, points, metric) {
                    Animatable(if (reducedMotion) 1f else 0f)
                }
                LaunchedEffect(exerciseName, points, metric, reducedMotion) {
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

                val curveColor = if (isEstimate) colors.recoveryGreen else colors.accent

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(124.dp),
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

                    val coords = values.mapIndexed { idx, value ->
                        val x = padX + (plotW * idx / (values.size - 1).coerceAtLeast(1))
                        val normY = ((value - paddedMin) / (paddedMax - paddedMin).coerceAtLeast(1.0)).toFloat()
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
                                colors = listOf(curveColor.copy(alpha = 0.24f), Color.Transparent),
                                startY = padTop,
                                endY = size.height - padBottom,
                            ),
                        )
                        drawPath(
                            path = linePath,
                            color = curveColor,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )

                        coords.getOrNull(safeIndex)?.let { sel ->
                            drawLine(
                                color = curveColor.copy(alpha = 0.45f),
                                start = Offset(sel.x, padTop),
                                end = Offset(sel.x, size.height - padBottom),
                                strokeWidth = 1.2.dp.toPx(),
                            )
                        }

                        coords.forEachIndexed { idx, pt ->
                            val isSelectedPt = idx == safeIndex
                            if (isSelectedPt) {
                                drawCircle(
                                    color = curveColor.copy(alpha = 0.30f),
                                    radius = 9.5.dp.toPx(),
                                    center = pt,
                                )
                            }
                            drawCircle(colors.background, radius = 5.5.dp.toPx(), center = pt)
                            drawCircle(
                                color = if (isSelectedPt) curveColor else colors.primaryText,
                                radius = 3.8.dp.toPx(),
                                center = pt,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Interactive Session Point Selector Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    points.forEachIndexed { idx, pt ->
                        val isSelectedPt = idx == safeIndex
                        Surface(
                            color = if (isSelectedPt) colors.accentSubtle else colors.elevatedSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isSelectedPt) colors.accent else colors.divider),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedIndex = idx
                                }
                                .testTag("chart_point_$idx"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = pt.dateShort,
                                    style = TrainingMonoStyles.microCaption,
                                    color = if (isSelectedPt) colors.accent else colors.mutedText,
                                )
                            }
                        }
                    }
                }

                // Inspected Point Telemetry + Direct Source Workout Link
                if (inspectedPoint != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = colors.elevatedSurface.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "${inspectedPoint.dateShort} · ${formatWeightTrimmed(inspectedPoint.loggedWeightConverted)} ${unit.label} × ${inspectedPoint.reps}",
                                    style = TrainingMonoStyles.telemetrySmall,
                                    color = colors.primaryText,
                                )
                                Text(
                                    text = "Est. 1RM (Epley): ${formatWeightTrimmed(inspectedPoint.estimated1RmConverted)} ${unit.label}",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.mutedText,
                                )
                            }
                            if (inspectedPoint.sessionId > 0L) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = colors.accentSubtle,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onOpenSessionDetail(inspectedPoint.sessionId)
                                        }
                                        .testTag("progress_chart_open_workout_button"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = "OPEN WORKOUT",
                                            style = TrainingMonoStyles.microCaption,
                                            color = colors.accent,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
