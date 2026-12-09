package com.example.domain.usecase

import com.example.core.time.TrainingDate
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.local.WeightUnit
import com.example.data.local.SetType
import com.example.domain.model.ExerciseReferenceCatalog
import com.example.domain.model.PresetMuscleGroup
import com.example.domain.model.PresetMuscleSubgroup
import com.example.domain.model.WorkoutSessionRecord
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

enum class ProgressTimeRange(val shortLabel: String, val daysBack: Int?) {
    WEEK("1W", 7),
    MONTH("1M", 30),
    THREE_MONTHS("3M", 90),
    SIX_MONTHS("6M", 180),
    ALL_TIME("ALL", null),
}

enum class OverloadStatus {
    PROGRESSED,
    HEAVIER_LOWER_REPS,
    STEADY,
    DELOAD,
    BASELINE,
}

data class ExerciseOverloadItem(
    val exerciseName: String,
    val muscleGroup: String,
    val isWeighted: Boolean,
    val previousSummary: String?,
    val latestSummary: String,
    val deltaLabel: String,
    val status: OverloadStatus,
    val sessionCount: Int,
    val latestDateLabel: String,
    val latestSessionId: Long,
    val weightDeltaLabel: String? = null,
    val repDeltaLabel: String? = null,
    val previousEstimated1Rm: Double? = null,
    val latestEstimated1Rm: Double? = null,
    val coachingFeedback: String = "",
    val threeSessionRisingTrend: Boolean = false,
)

data class ProgressiveOverloadSummary(
    val progressedCount: Int,
    val steadyCount: Int,
    val deloadCount: Int,
    val baselineCount: Int,
    val items: List<ExerciseOverloadItem>,
    val heavierLowerRepsCount: Int = 0,
)

data class StrengthChartPoint(
    val dateShort: String,
    val loggedWeightConverted: Double,
    val reps: Int,
    val estimated1RmConverted: Double,
    val sessionId: Long = 0L,
)

data class PersonalRecordComparisonItem(
    val exerciseName: String,
    val bestWeightLabel: String,
    val bestReps: Int,
    val bestDisplay: String,
    val dateLabel: String,
    val previousRecordDisplay: String?,
    val improvementLabel: String?,
    val sessionId: Long,
)

data class WeeklyHistoryGroup(
    val weekStart: TrainingDate,
    val weekEnd: TrainingDate,
    val titleLabel: String,
    val rangeLabel: String,
    val completedCount: Int,
    val totalSets: Int,
    val prCount: Int,
    val activeDaysCount: Int,
    val sessions: List<WorkoutSessionRecord>,
)

data class MonthlyHistoryGroup(
    val year: Int,
    val month: Int,
    val monthLabel: String,
    val completedCount: Int,
    val totalSets: Int,
    val prCount: Int,
    val activeDaysCount: Int,
    val sessions: List<WorkoutSessionRecord>,
)

data class CalendarDayCell(
    val date: TrainingDate?,
    val isToday: Boolean,
    val completedCount: Int,
    val incompleteCount: Int,
    val hasPersonalRecord: Boolean,
) {
    val hasAnySession: Boolean get() = completedCount > 0 || incompleteCount > 0
}

data class MuscleDistributionItem(
    val muscleGroup: String,
    val totalSets: Int,
    val sessionCount: Int,
    val shareFraction: Float,
    val weeklyFrequency: Double = 0.0,
    val directSets: Int = totalSets,
    val indirectWeightedSets: Double = 0.0,
    val effectiveSets: Double = totalSets.toDouble(),
)

data class IndirectMuscleCredit(
    val muscleGroup: String,
    val indirectWeightedSets: Double,
)

data class MuscleProgressionReport(
    val trainedMuscles: List<MuscleDistributionItem>,
    val neglectedMuscles: List<String>,
    val activeWeeksSpan: Int,
    val indirectOnlyCredits: List<IndirectMuscleCredit> = emptyList(),
    val weightingDisclosure: String = "Model: Direct primary = 1.0× working set · Secondary synergist = 0.5× credit",
)

data class TrainingFrequencySummary(
    val sessionsLast7Days: Int,
    val avgSessionsPerActiveWeek: Double,
    val totalCompletedSessions: Int,
)

enum class HistoryStatusFilter(val label: String) {
    ALL("ALL"),
    COMPLETED("COMPLETED"),
    INCOMPLETE("INCOMPLETE"),
}

enum class ProgressionActionBadge(val label: String) {
    ADD_WEIGHT("ADD WEIGHT"),
    ADD_REP("+1 REP TARGET"),
    CONSOLIDATE("CONSOLIDATE"),
}

/**
 * Alpha Progression / RP Hypertrophy style next-session target recommendation
 * derived strictly from real prior completed working sets and optional RPE.
 */
data class NextProgressionTarget(
    val suggestedWeight: Double?, // In caller's preferredUnit (null for bodyweight)
    val suggestedReps: Int,
    val unit: WeightUnit,
    val badge: ProgressionActionBadge,
    val targetDisplay: String,
    val rationale: String,
)

enum class MuscleRecoveryStatus(val label: String) {
    FRESH("READY"),
    RECOVERING("RECOVERING"),
    FATIGUED("FATIGUED"),
}

data class MuscleFreshnessItem(
    val muscleGroup: String,
    val freshnessPercent: Int, // 10..100
    val status: MuscleRecoveryStatus,
    val lastTrainedLabel: String, // "TODAY", "YESTERDAY", "2D AGO", "3D AGO", "FRESH"
    val recentWeightedSets: Double,
)

data class MuscleFreshnessReport(
    val items: List<MuscleFreshnessItem>,
    val freshestMuscles: List<String>,
    val fatiguedMuscles: List<String>,
    val coachingSummary: String,
    val hasRecentTraining: Boolean,
)

/**
 * Pure domain calculators for TRAINING 2.1 Progress, Honest Progressive Overload,
 * Personal Records comparison, Anatomical Muscle-Group Progression, and Workout History.
 *
 * Strictly grounded in persisted Room workout sessions — zero fabricated or zero-filled stats.
 */
object ProgressiveOverloadAndHistoryCalculators {

    private data class ExerciseSessionBest(
        val sessionId: Long,
        val date: TrainingDate,
        val timestampMillis: Long,
        val muscleGroup: String,
        val isWeighted: Boolean,
        val topWeightConverted: Double?,
        val repsAtTopSet: Int,
        val estimated1Rm: Double?,
        val hasExplicitPrFlag: Boolean = false,
    )

    fun filterSessionsByTimeRange(
        allSessions: List<WorkoutSessionRecord>,
        range: ProgressTimeRange,
        today: TrainingDate,
    ): List<WorkoutSessionRecord> {
        val daysBack = range.daysBack ?: return allSessions
        val cutoff = today.minusDays(daysBack - 1)
        return allSessions.filter { it.scheduledDate >= cutoff }
    }

    /**
     * Honest Progressive Overload evaluation:
     * - Compares latest completed session vs. previous completed session per exercise.
     * - NEVER falsely claims PROGRESSED when weight increases while repetitions collapse
     *   (e.g. 80 kg × 10 → 85 kg × 3 is explicitly flagged HEAVIER_LOWER_REPS, NOT PROGRESSED).
     * - Clearly separates actual logged performance from estimated 1RM (Epley).
     */
    fun calculateProgressiveOverload(
        allSessions: List<WorkoutSessionRecord>,
        preferredUnit: WeightUnit,
    ): ProgressiveOverloadSummary {
        val historyByExercise = collectExerciseSessionBests(allSessions, preferredUnit)

        val items = historyByExercise.entries.map { (exerciseName, entries) ->
            val latest = entries.last()
            val previous = if (entries.size >= 2) entries[entries.lastIndex - 1] else null

            val latestSummary = formatBestSummary(latest, preferredUnit)
            val previousSummary = previous?.let { formatBestSummary(it, preferredUnit) }

            val weightDeltaLabel: String?
            val repDeltaLabel: String?

            val (status, deltaLabel) = if (previous == null) {
                weightDeltaLabel = null
                repDeltaLabel = null
                OverloadStatus.BASELINE to "FIRST LOG"
            } else if (latest.isWeighted && previous.isWeighted) {
                val latestW = latest.topWeightConverted ?: 0.0
                val prevW = previous.topWeightConverted ?: 0.0
                val weightDiff = latestW - prevW
                val repDiff = latest.repsAtTopSet - previous.repsAtTopSet
                val e1rmDiff = (latest.estimated1Rm ?: 0.0) - (previous.estimated1Rm ?: 0.0)

                weightDeltaLabel = when {
                    weightDiff > 0.05 -> "+${formatWeight(weightDiff)} ${preferredUnit.label}"
                    weightDiff < -0.05 -> "-${formatWeight(abs(weightDiff))} ${preferredUnit.label}"
                    else -> "0 ${preferredUnit.label}"
                }
                repDeltaLabel = when {
                    repDiff > 0 -> "+$repDiff REP${if (repDiff == 1) "" else "S"}"
                    repDiff < 0 -> "$repDiff REP${if (repDiff == -1) "" else "S"}"
                    else -> "0 REPS"
                }

                when {
                    weightDiff > 0.05 -> {
                        when {
                            repDiff > 0 -> OverloadStatus.PROGRESSED to "+${formatWeight(weightDiff)} ${preferredUnit.label} · +$repDiff"
                            repDiff == 0 -> OverloadStatus.PROGRESSED to "+${formatWeight(weightDiff)} ${preferredUnit.label}"
                            repDiff == -1 && e1rmDiff >= 0.0 -> OverloadStatus.PROGRESSED to "+${formatWeight(weightDiff)} ${preferredUnit.label} · -1 REP"
                            else -> OverloadStatus.HEAVIER_LOWER_REPS to "+${formatWeight(weightDiff)} ${preferredUnit.label} · $repDiff REPS"
                        }
                    }
                    abs(weightDiff) <= 0.05 -> {
                        when {
                            repDiff > 0 -> OverloadStatus.PROGRESSED to "+$repDiff REP${if (repDiff == 1) "" else "S"}"
                            repDiff < 0 -> OverloadStatus.DELOAD to "$repDiff REP${if (repDiff == -1) "" else "S"}"
                            else -> OverloadStatus.STEADY to "MATCHED"
                        }
                    }
                    else -> {
                        // Weight decreased: only genuine progression if reps rose substantially and e1RM increased clearly
                        if (e1rmDiff > 0.5 && repDiff >= 3) {
                            OverloadStatus.PROGRESSED to "+${formatWeight(e1rmDiff)} ${preferredUnit.label} EST"
                        } else {
                            OverloadStatus.DELOAD to "-${formatWeight(abs(weightDiff))} ${preferredUnit.label}"
                        }
                    }
                }
            } else {
                val repDiff = latest.repsAtTopSet - previous.repsAtTopSet
                weightDeltaLabel = null
                repDeltaLabel = if (repDiff >= 0) "+$repDiff REPS" else "$repDiff REPS"
                when {
                    repDiff > 0 -> OverloadStatus.PROGRESSED to "+$repDiff REP${if (repDiff == 1) "" else "S"}"
                    repDiff < 0 -> OverloadStatus.DELOAD to "$repDiff REP${if (repDiff == -1) "" else "S"}"
                    else -> OverloadStatus.STEADY to "MATCHED"
                }
            }

            val threeSessionRising = if (entries.size >= 3) {
                val last3 = entries.takeLast(3)
                if (last3.all { it.isWeighted }) {
                    val e0 = last3[0].estimated1Rm ?: 0.0
                    val e1 = last3[1].estimated1Rm ?: 0.0
                    val e2 = last3[2].estimated1Rm ?: 0.0
                    e2 > e1 + 0.05 && e1 > e0 + 0.05
                } else {
                    last3[2].repsAtTopSet > last3[1].repsAtTopSet && last3[1].repsAtTopSet > last3[0].repsAtTopSet
                }
            } else {
                false
            }

            val coachingFeedback = when {
                previous == null -> "Baseline logged ($latestSummary) — repeat next workout to track overload."
                status == OverloadStatus.PROGRESSED && threeSessionRising ->
                    "Last 3 sessions trending up · $previousSummary → $latestSummary ($deltaLabel)."
                status == OverloadStatus.PROGRESSED ->
                    "Last time: $previousSummary · Latest: $latestSummary ($deltaLabel)."
                status == OverloadStatus.HEAVIER_LOWER_REPS ->
                    "Heavier load, fewer reps ($previousSummary → $latestSummary) — build reps back up to confirm overload."
                status == OverloadStatus.STEADY ->
                    "Performance steady at $latestSummary — aim for +1 rep or a small load step next session."
                else ->
                    "Lighter than prior session ($previousSummary → $latestSummary) — note recovery or fatigue."
            }

            ExerciseOverloadItem(
                exerciseName = exerciseName,
                muscleGroup = latest.muscleGroup,
                isWeighted = latest.isWeighted,
                previousSummary = previousSummary,
                latestSummary = latestSummary,
                deltaLabel = deltaLabel,
                status = status,
                sessionCount = entries.size,
                latestDateLabel = "${latest.date.shortMonthLabel()} ${latest.date.dayOfMonth}",
                latestSessionId = latest.sessionId,
                weightDeltaLabel = weightDeltaLabel,
                repDeltaLabel = repDeltaLabel,
                previousEstimated1Rm = previous?.estimated1Rm,
                latestEstimated1Rm = latest.estimated1Rm,
                coachingFeedback = coachingFeedback,
                threeSessionRisingTrend = threeSessionRising,
            )
        }.sortedWith(
            compareBy<ExerciseOverloadItem> { item ->
                when (item.status) {
                    OverloadStatus.PROGRESSED -> 0
                    OverloadStatus.HEAVIER_LOWER_REPS -> 1
                    OverloadStatus.STEADY -> 2
                    OverloadStatus.DELOAD -> 3
                    OverloadStatus.BASELINE -> 4
                }
            }.thenByDescending { it.threeSessionRisingTrend }.thenByDescending { it.sessionCount }.thenBy { it.exerciseName },
        )

        return ProgressiveOverloadSummary(
            progressedCount = items.count { it.status == OverloadStatus.PROGRESSED },
            steadyCount = items.count { it.status == OverloadStatus.STEADY },
            deloadCount = items.count { it.status == OverloadStatus.DELOAD },
            baselineCount = items.count { it.status == OverloadStatus.BASELINE },
            items = items,
            heavierLowerRepsCount = items.count { it.status == OverloadStatus.HEAVIER_LOWER_REPS },
        )
    }

    /**
     * Builds per-exercise strength progression points separating ACTUAL logged weight from
     * estimated 1RM (Epley formula). Never synthesizes or zero-fills missing dates.
     */
    fun buildStrengthProgressionSeries(
        allSessions: List<WorkoutSessionRecord>,
        preferredUnit: WeightUnit,
    ): Map<String, List<StrengthChartPoint>> {
        val completed = allSessions
            .filter { it.status == SessionStatus.COMPLETED }
            .sortedBy { it.completedAtMillis ?: it.startedAtMillis }

        val map = linkedMapOf<String, MutableList<StrengthChartPoint>>()
        completed.forEach { session ->
            session.exerciseSnapshots.forEach { ex ->
                if (ex.isSkipped) return@forEach
                val weightedSets = ex.completedSets.filter {
                    it.setType != SetType.WARMUP &&
                        it.loadType == ExerciseLoadType.EXTERNAL_WEIGHT &&
                        (it.weight ?: 0.0) > 0.0 &&
                        it.reps > 0
                }
                val topLoadedSet = weightedSets.maxWithOrNull(
                    compareBy<com.example.domain.model.CompletedSetRecord> {
                        convertWeight(it.weight ?: 0.0, it.weightUnit, preferredUnit)
                    }.thenBy { it.reps },
                )
                if (topLoadedSet != null && topLoadedSet.weight != null) {
                    val convertedW = convertWeight(topLoadedSet.weight, topLoadedSet.weightUnit, preferredUnit)
                    val bestE1rm = weightedSets.maxOf { set ->
                        val w = convertWeight(set.weight ?: 0.0, set.weightUnit, preferredUnit)
                        epley1Rm(w, set.reps)
                    }
                    map.getOrPut(ex.exerciseName) { mutableListOf() }.add(
                        StrengthChartPoint(
                            dateShort = "${session.scheduledDate.shortMonthLabel()} ${session.scheduledDate.dayOfMonth}",
                            loggedWeightConverted = convertedW,
                            reps = topLoadedSet.reps,
                            estimated1RmConverted = bestE1rm,
                            sessionId = session.id,
                        ),
                    )
                }
            }
        }

        return map.entries
            .sortedWith(compareByDescending<Map.Entry<String, MutableList<StrengthChartPoint>>> { it.value.size }.thenBy { it.key })
            .associate { it.key to it.value.toList() }
    }

    /**
     * Computes real Personal Records per exercise from COMPLETED sessions alongside
     * the previous record achieved before it so improvement is immediately clear.
     */
    fun calculatePersonalRecordsWithComparison(
        allSessions: List<WorkoutSessionRecord>,
        preferredUnit: WeightUnit,
    ): List<PersonalRecordComparisonItem> {
        val historyByExercise = collectExerciseSessionBests(allSessions, preferredUnit)
        val records = mutableListOf<PersonalRecordComparisonItem>()

        historyByExercise.forEach { (exerciseName, chronologicalEntries) ->
            var currentBest: ExerciseSessionBest? = null
            var priorBestBeforeCurrent: ExerciseSessionBest? = null

            chronologicalEntries.forEach { entry ->
                val prev = currentBest
                val isStrictlyBetter = when {
                    prev == null -> true
                    entry.isWeighted && prev.isWeighted -> {
                        val curW = entry.topWeightConverted ?: 0.0
                        val prevW = prev.topWeightConverted ?: 0.0
                        val curE1rm = entry.estimated1Rm ?: 0.0
                        val prevE1rm = prev.estimated1Rm ?: 0.0
                        (curW > prevW + 0.05 && entry.repsAtTopSet >= prev.repsAtTopSet) ||
                            (abs(curW - prevW) <= 0.05 && entry.repsAtTopSet > prev.repsAtTopSet) ||
                            curE1rm > prevE1rm + 0.5 ||
                            (entry.hasExplicitPrFlag && curW >= prevW - 0.05)
                    }
                    !entry.isWeighted && !prev.isWeighted -> entry.repsAtTopSet > prev.repsAtTopSet
                    else -> entry.isWeighted
                }
                if (isStrictlyBetter) {
                    if (prev != null) {
                        priorBestBeforeCurrent = prev
                    }
                    currentBest = entry
                }
            }

            val best = currentBest ?: return@forEach
            val prior = priorBestBeforeCurrent
            // Surface as a PR when either explicitly marked PR OR a genuine multi-session beat OR weighted top set
            if (prior != null || best.hasExplicitPrFlag || chronologicalEntries.size >= 2) {
                val improvement = if (prior != null) {
                    if (best.isWeighted && prior.isWeighted) {
                        val wDiff = (best.topWeightConverted ?: 0.0) - (prior.topWeightConverted ?: 0.0)
                        val rDiff = best.repsAtTopSet - prior.repsAtTopSet
                        when {
                            wDiff > 0.05 && rDiff >= 0 -> "+${formatWeight(wDiff)} ${preferredUnit.label}" + if (rDiff > 0) " · +$rDiff REPS" else ""
                            abs(wDiff) <= 0.05 && rDiff > 0 -> "+$rDiff REP${if (rDiff == 1) "" else "S"}"
                            wDiff > 0.05 -> "+${formatWeight(wDiff)} ${preferredUnit.label}"
                            else -> "+${formatWeight((best.estimated1Rm ?: 0.0) - (prior.estimated1Rm ?: 0.0))} ${preferredUnit.label} EST"
                        }
                    } else {
                        val rDiff = best.repsAtTopSet - prior.repsAtTopSet
                        if (rDiff > 0) "+$rDiff REPS" else null
                    }
                } else if (best.hasExplicitPrFlag) {
                    "NEW PR"
                } else {
                    null
                }

                records.add(
                    PersonalRecordComparisonItem(
                        exerciseName = exerciseName,
                        bestWeightLabel = if (best.isWeighted && best.topWeightConverted != null) {
                            "${formatWeight(best.topWeightConverted)} ${preferredUnit.label}"
                        } else {
                            "BW"
                        },
                        bestReps = best.repsAtTopSet,
                        bestDisplay = formatBestSummary(best, preferredUnit),
                        dateLabel = best.date.fullEditorialDate(),
                        previousRecordDisplay = prior?.let { formatBestSummary(it, preferredUnit) },
                        improvementLabel = improvement,
                        sessionId = best.sessionId,
                    ),
                )
            }
        }

        return records.sortedWith(
            compareByDescending<PersonalRecordComparisonItem> { it.previousRecordDisplay != null }
                .thenByDescending { it.sessionId }
                .thenBy { it.exerciseName },
        )
    }

    fun groupSessionsByWeek(
        allSessions: List<WorkoutSessionRecord>,
        today: TrainingDate,
    ): List<WeeklyHistoryGroup> {
        if (allSessions.isEmpty()) return emptyList()
        val thisWeekStart = today.startOfIsoWeek()
        val lastWeekStart = thisWeekStart.minusDays(7)

        return allSessions
            .groupBy { it.scheduledDate.startOfIsoWeek() }
            .entries
            .sortedByDescending { it.key }
            .map { (weekStart, sessions) ->
                val sortedSessions = sessions.sortedByDescending { it.completedAtMillis ?: it.startedAtMillis }
                val completed = sortedSessions.filter { it.status == SessionStatus.COMPLETED }
                val title = when (weekStart) {
                    thisWeekStart -> "THIS WEEK"
                    lastWeekStart -> "LAST WEEK"
                    else -> "WEEK OF ${weekStart.shortMonthLabel()} ${weekStart.dayOfMonth}"
                }
                WeeklyHistoryGroup(
                    weekStart = weekStart,
                    weekEnd = weekStart.endOfIsoWeek(),
                    titleLabel = title,
                    rangeLabel = weekStart.weekRangeLabel(),
                    completedCount = completed.size,
                    totalSets = completed.sumOf { it.totalCompletedSets },
                    prCount = completed.sumOf { it.personalRecordCount },
                    activeDaysCount = completed.map { it.scheduledDate }.distinct().size,
                    sessions = sortedSessions,
                )
            }
    }

    fun groupSessionsByMonth(
        allSessions: List<WorkoutSessionRecord>,
    ): List<MonthlyHistoryGroup> {
        if (allSessions.isEmpty()) return emptyList()

        return allSessions
            .groupBy { it.scheduledDate.year to it.scheduledDate.month }
            .entries
            .sortedWith(compareByDescending<Map.Entry<Pair<Int, Int>, List<WorkoutSessionRecord>>> { it.key.first }.thenByDescending { it.key.second })
            .map { (yearMonth, sessions) ->
                val (year, month) = yearMonth
                val sortedSessions = sessions.sortedByDescending { it.completedAtMillis ?: it.startedAtMillis }
                val completed = sortedSessions.filter { it.status == SessionStatus.COMPLETED }
                val anchor = TrainingDate(year, month, 1)
                MonthlyHistoryGroup(
                    year = year,
                    month = month,
                    monthLabel = anchor.monthYearLabel(),
                    completedCount = completed.size,
                    totalSets = completed.sumOf { it.totalCompletedSets },
                    prCount = completed.sumOf { it.personalRecordCount },
                    activeDaysCount = completed.map { it.scheduledDate }.distinct().size,
                    sessions = sortedSessions,
                )
            }
    }

    fun buildMonthCalendarCells(
        year: Int,
        month: Int,
        today: TrainingDate,
        allSessions: List<WorkoutSessionRecord>,
    ): List<CalendarDayCell> {
        val firstDay = TrainingDate(year, month, 1)
        val leadingBlanks = firstDay.dayOfWeek() - 1
        val daysInMonth = TrainingDate.daysInMonth(year, month)
        val sessionsByDate = allSessions
            .filter { it.scheduledDate.year == year && it.scheduledDate.month == month }
            .groupBy { it.scheduledDate }

        val cells = mutableListOf<CalendarDayCell>()
        repeat(leadingBlanks) {
            cells.add(CalendarDayCell(date = null, isToday = false, completedCount = 0, incompleteCount = 0, hasPersonalRecord = false))
        }
        for (day in 1..daysInMonth) {
            val date = TrainingDate(year, month, day)
            val daySessions = sessionsByDate[date].orEmpty()
            val completed = daySessions.count { it.status == SessionStatus.COMPLETED }
            val incomplete = daySessions.count { it.status != SessionStatus.COMPLETED }
            val hasPr = daySessions.any { it.status == SessionStatus.COMPLETED && it.hasPersonalRecord }
            cells.add(
                CalendarDayCell(
                    date = date,
                    isToday = date == today,
                    completedCount = completed,
                    incompleteCount = incomplete,
                    hasPersonalRecord = hasPr,
                ),
            )
        }
        while (cells.size % 7 != 0) {
            cells.add(CalendarDayCell(date = null, isToday = false, completedCount = 0, incompleteCount = 0, hasPersonalRecord = false))
        }
        return cells
    }

    fun sessionsForDate(
        allSessions: List<WorkoutSessionRecord>,
        date: TrainingDate,
    ): List<WorkoutSessionRecord> = allSessions
        .filter { it.scheduledDate == date }
        .sortedByDescending { it.completedAtMillis ?: it.startedAtMillis }

    fun filterSessionsByStatus(
        allSessions: List<WorkoutSessionRecord>,
        filter: HistoryStatusFilter,
    ): List<WorkoutSessionRecord> = when (filter) {
        HistoryStatusFilter.ALL -> allSessions
        HistoryStatusFilter.COMPLETED -> allSessions.filter { it.status == SessionStatus.COMPLETED }
        HistoryStatusFilter.INCOMPLETE -> allSessions.filter { it.status != SessionStatus.COMPLETED }
    }

    /**
     * Computes anatomical muscle-group training distribution from COMPLETED sessions only.
     * Ranked by total completed sets so athletes immediately see training balance across muscle groups.
     */
    fun calculateMuscleGroupDistribution(
        allSessions: List<WorkoutSessionRecord>,
    ): List<MuscleDistributionItem> =
        calculateMuscleGroupProgression(
            allSessions = allSessions,
            range = ProgressTimeRange.ALL_TIME,
            today = null,
        ).trainedMuscles

    /**
     * TRAINING 2.1 Anatomical Muscle-Group Progression & Neglected Muscles Report:
     * Computes weekly frequency, total working sets, and highlights major anatomical groups
     * (Chest, Back, Shoulders, Arms, Legs, Core) that received zero completed sets in the window.
     */
    fun calculateMuscleGroupProgression(
        allSessions: List<WorkoutSessionRecord>,
        range: ProgressTimeRange,
        today: TrainingDate?,
    ): MuscleProgressionReport {
        val scopedSessions = if (today != null) {
            filterSessionsByTimeRange(allSessions, range, today)
        } else {
            allSessions
        }
        val completed = scopedSessions.filter { it.status == SessionStatus.COMPLETED }
        if (completed.isEmpty()) {
            return MuscleProgressionReport(
                trainedMuscles = emptyList(),
                neglectedMuscles = PresetMuscleGroup.entries.map { it.name },
                activeWeeksSpan = 0,
            )
        }

        val activeWeeks = completed.map { it.scheduledDate.startOfIsoWeek() }.distinct().size.coerceAtLeast(1)
        val divisorWeeks = when (range) {
            ProgressTimeRange.WEEK -> 1.0
            ProgressTimeRange.MONTH -> 4.0.coerceAtMost(activeWeeks.toDouble().coerceAtLeast(1.0))
            else -> activeWeeks.toDouble()
        }

        val setsByMuscle = linkedMapOf<String, Int>()
        val indirectByMuscle = linkedMapOf<String, Double>()
        val sessionsByMuscle = linkedMapOf<String, MutableSet<Long>>()
        val coveredMajorGroups = linkedSetOf<String>()

        completed.forEach { session ->
            session.exerciseSnapshots.forEach { snap ->
                val primaryWorkingSets = snap.completedSets.count { it.setType != SetType.WARMUP && it.setType != SetType.DROP_SET }
                val workingSets = if (primaryWorkingSets > 0) {
                    primaryWorkingSets
                } else {
                    snap.completedSets.count { it.setType != SetType.WARMUP }
                }
                if (workingSets <= 0 || snap.isSkipped) return@forEach
                val key = snap.muscleGroup.trim().uppercase().ifBlank { "GENERAL" }
                setsByMuscle[key] = (setsByMuscle[key] ?: 0) + workingSets
                sessionsByMuscle.getOrPut(key) { linkedSetOf() }.add(session.id)
                val primaryMajor = resolveCanonicalMajorGroup(key)
                primaryMajor?.let { coveredMajorGroups.add(it) }

                // Resolve documented 0.5x indirect credit for secondary synergist muscles via exercise catalog
                val catalogMatch = snap.catalogExerciseId?.let { id ->
                    ExerciseReferenceCatalog.presetExercises.firstOrNull { it.id.equals(id, ignoreCase = true) }
                } ?: ExerciseReferenceCatalog.presetExercises.firstOrNull {
                    it.name.equals(snap.exerciseName, ignoreCase = true)
                }
                if (catalogMatch != null && catalogMatch.secondarySubgroups.isNotEmpty()) {
                    val secondaryMajors = catalogMatch.secondarySubgroups
                        .map { it.parent.name }
                        .distinct()
                        .filter { it != primaryMajor && it != key }
                    secondaryMajors.forEach { secGroup ->
                        indirectByMuscle[secGroup] = (indirectByMuscle[secGroup] ?: 0.0) + (workingSets * 0.5)
                    }
                }
            }
        }

        val totalSets = setsByMuscle.values.sum()
        if (totalSets <= 0) {
            return MuscleProgressionReport(
                trainedMuscles = emptyList(),
                neglectedMuscles = PresetMuscleGroup.entries.map { it.name },
                activeWeeksSpan = activeWeeks,
            )
        }

        val trained = setsByMuscle.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { (muscle, sets) ->
                val sessCount = sessionsByMuscle[muscle]?.size ?: 0
                val weeklyFreq = round((sessCount.toDouble() / divisorWeeks) * 10.0) / 10.0
                val majorKey = resolveCanonicalMajorGroup(muscle) ?: muscle
                val indirectCredit = round(((indirectByMuscle[muscle] ?: indirectByMuscle[majorKey] ?: 0.0) * 10.0)) / 10.0
                MuscleDistributionItem(
                    muscleGroup = muscle,
                    totalSets = sets,
                    sessionCount = sessCount,
                    shareFraction = (sets.toFloat() / totalSets.toFloat()).coerceIn(0f, 1f),
                    weeklyFrequency = weeklyFreq,
                    directSets = sets,
                    indirectWeightedSets = indirectCredit,
                    effectiveSets = round((sets + indirectCredit) * 10.0) / 10.0,
                )
            }

        val trainedMajorKeys = trained.map { resolveCanonicalMajorGroup(it.muscleGroup) ?: it.muscleGroup }.toSet()
        val indirectOnlyCredits = indirectByMuscle.entries
            .filter { (group, credit) -> credit > 0.0 && group !in trainedMajorKeys && group !in setsByMuscle.keys }
            .sortedByDescending { it.value }
            .map { (group, credit) ->
                IndirectMuscleCredit(
                    muscleGroup = group,
                    indirectWeightedSets = round(credit * 10.0) / 10.0,
                )
            }

        val neglected = PresetMuscleGroup.entries
            .map { it.name }
            .filter { it !in coveredMajorGroups }

        return MuscleProgressionReport(
            trainedMuscles = trained,
            neglectedMuscles = neglected,
            activeWeeksSpan = activeWeeks,
            indirectOnlyCredits = indirectOnlyCredits,
        )
    }

    /**
     * Generates a concise, grounded coaching insight answering:
     * "What is my next opportunity to improve?"
     */
    fun buildNextOpportunityInsight(
        overloadSummary: ProgressiveOverloadSummary,
        muscleReport: MuscleProgressionReport,
        preferredUnit: WeightUnit,
    ): String {
        if (overloadSummary.items.isEmpty()) {
            return "Complete your first workout to establish baselines and unlock targeted next-step guidance."
        }
        val consolidate = overloadSummary.items.firstOrNull { it.status == OverloadStatus.HEAVIER_LOWER_REPS }
        if (consolidate != null) {
            return "${consolidate.exerciseName}: you moved up in load (${consolidate.latestSummary}) — add 1–2 reps next session to lock in overload."
        }
        val steadyLift = overloadSummary.items.firstOrNull { it.status == OverloadStatus.STEADY }
        if (steadyLift != null) {
            val step = if (preferredUnit == WeightUnit.LB) "5 LBS" else "2.5 KG"
            return "${steadyLift.exerciseName} held steady at ${steadyLift.latestSummary} — push for +1 rep or +$step next session."
        }
        val neglected = muscleReport.neglectedMuscles.firstOrNull()
        if (neglected != null && muscleReport.trainedMuscles.isNotEmpty()) {
            return "$neglected has 0 direct working sets in this range — consider slotting it into your upcoming week."
        }
        val rising = overloadSummary.items.firstOrNull { it.threeSessionRisingTrend }
        if (rising != null) {
            return "${rising.exerciseName} is on a 3-session rising streak (${rising.latestSummary}) — keep your rep target consistent."
        }
        val baseline = overloadSummary.items.firstOrNull { it.status == OverloadStatus.BASELINE }
        if (baseline != null) {
            return "Repeat ${baseline.exerciseName} next week to compare against your ${baseline.latestSummary} baseline."
        }
        return "Balanced progression across your logged lifts — keep showing up and beating your previous set notes."
    }

    fun calculateTrainingFrequency(
        allSessions: List<WorkoutSessionRecord>,
        today: TrainingDate,
    ): TrainingFrequencySummary {
        val completed = allSessions.filter { it.status == SessionStatus.COMPLETED }
        if (completed.isEmpty()) {
            return TrainingFrequencySummary(
                sessionsLast7Days = 0,
                avgSessionsPerActiveWeek = 0.0,
                totalCompletedSessions = 0,
            )
        }
        val windowStart = today.minusDays(6)
        val last7 = completed.count { it.scheduledDate in windowStart..today }
        val activeWeeks = completed.map { it.scheduledDate.startOfIsoWeek() }.distinct().size.coerceAtLeast(1)
        val avg = completed.size.toDouble() / activeWeeks.toDouble()
        return TrainingFrequencySummary(
            sessionsLast7Days = last7,
            avgSessionsPerActiveWeek = round(avg * 10.0) / 10.0,
            totalCompletedSessions = completed.size,
        )
    }

    private fun collectExerciseSessionBests(
        allSessions: List<WorkoutSessionRecord>,
        preferredUnit: WeightUnit,
    ): Map<String, List<ExerciseSessionBest>> {
        val completed = allSessions
            .filter { it.status == SessionStatus.COMPLETED }
            .sortedBy { it.completedAtMillis ?: it.startedAtMillis }

        val historyByExercise = linkedMapOf<String, MutableList<ExerciseSessionBest>>()

        completed.forEach { session ->
            val ts = session.completedAtMillis ?: session.startedAtMillis
            session.exerciseSnapshots.forEach { snap ->
                val workingSets = snap.completedSets.filter { it.setType != SetType.WARMUP }
                if (workingSets.isEmpty() || snap.isSkipped) return@forEach

                val weightedSets = workingSets.filter {
                    it.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && (it.weight ?: 0.0) > 0.0 && it.reps > 0
                }
                if (weightedSets.isNotEmpty()) {
                    val bestSet = weightedSets.maxWith(
                        compareBy<com.example.domain.model.CompletedSetRecord> { set ->
                            val w = convertWeight(set.weight ?: 0.0, set.weightUnit, preferredUnit)
                            epley1Rm(w, set.reps)
                        }.thenBy { set ->
                            convertWeight(set.weight ?: 0.0, set.weightUnit, preferredUnit)
                        }.thenBy { it.reps },
                    )
                    val convertedW = convertWeight(bestSet.weight ?: 0.0, bestSet.weightUnit, preferredUnit)
                    historyByExercise.getOrPut(snap.exerciseName) { mutableListOf() }.add(
                        ExerciseSessionBest(
                            sessionId = session.id,
                            date = session.scheduledDate,
                            timestampMillis = ts,
                            muscleGroup = snap.muscleGroup,
                            isWeighted = true,
                            topWeightConverted = convertedW,
                            repsAtTopSet = bestSet.reps,
                            estimated1Rm = epley1Rm(convertedW, bestSet.reps),
                            hasExplicitPrFlag = workingSets.any { it.isPersonalRecord },
                        ),
                    )
                } else {
                    val bestBw = workingSets.maxByOrNull { it.reps } ?: return@forEach
                    historyByExercise.getOrPut(snap.exerciseName) { mutableListOf() }.add(
                        ExerciseSessionBest(
                            sessionId = session.id,
                            date = session.scheduledDate,
                            timestampMillis = ts,
                            muscleGroup = snap.muscleGroup,
                            isWeighted = false,
                            topWeightConverted = null,
                            repsAtTopSet = bestBw.reps,
                            estimated1Rm = null,
                            hasExplicitPrFlag = workingSets.any { it.isPersonalRecord },
                        ),
                    )
                }
            }
        }
        return historyByExercise
    }

    private fun resolveCanonicalMajorGroup(token: String): String? {
        val upper = token.trim().uppercase()
        PresetMuscleGroup.entries.firstOrNull { it.name == upper }?.let { return it.name }
        PresetMuscleSubgroup.entries.firstOrNull {
            it.displayName.equals(upper, ignoreCase = true) || it.name.equals(upper, ignoreCase = true)
        }?.let { return it.parent.name }
        return null
    }

    fun epley1Rm(weight: Double, reps: Int): Double =
        if (reps <= 1) weight else weight * (1.0 + reps / 30.0)

    private fun formatBestSummary(entry: ExerciseSessionBest, unit: WeightUnit): String =
        if (entry.isWeighted && entry.topWeightConverted != null) {
            "${formatWeight(entry.topWeightConverted)} ${unit.label} × ${entry.repsAtTopSet}"
        } else {
            "BW × ${entry.repsAtTopSet}"
        }

    fun convertWeight(weight: Double, from: WeightUnit, to: WeightUnit): Double {
        if (from == to) return weight
        val kg = if (from == WeightUnit.KG) weight else weight * 0.45359237
        return if (to == WeightUnit.KG) kg else kg / 0.45359237
    }

    fun formatWeight(value: Double): String {
        val rounded = round(value * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
    }

    /**
     * Auto-Progression Target Engine (Double Progression + RPE-aware micro-loading):
     * Computes today's concrete weight × rep target from the athlete's most recent completed
     * session for [exerciseName], excluding warm-up sets and cancelled sessions.
     */
    fun calculateNextProgressionTarget(
        exerciseName: String,
        targetSets: Int,
        targetReps: Int,
        loadType: ExerciseLoadType,
        preferredUnit: WeightUnit,
        priorCompletedSessions: List<WorkoutSessionRecord>,
        excludeSessionId: Long? = null,
    ): NextProgressionTarget? {
        val normalizedName = exerciseName.trim().lowercase()
        val mostRecentWorkingSets = priorCompletedSessions
            .asSequence()
            .filter { it.status == SessionStatus.COMPLETED && it.id != excludeSessionId }
            .sortedByDescending { it.completedAtMillis ?: it.startedAtMillis }
            .flatMap { session ->
                session.exerciseSnapshots
                    .asSequence()
                    .filter { it.exerciseName.trim().lowercase() == normalizedName }
                    .map { snap ->
                        val primaryWorking = snap.completedSets.filter { it.setType != SetType.WARMUP && it.setType != SetType.DROP_SET }
                        val allWorking = snap.completedSets.filter { it.setType != SetType.WARMUP }
                        primaryWorking.ifEmpty { allWorking }.ifEmpty { snap.completedSets }
                    }
                    .filter { it.isNotEmpty() }
            }
            .firstOrNull()
            ?: return null

        val safeTargetSets = targetSets.coerceAtLeast(1)
        val safeTargetReps = targetReps.coerceAtLeast(1)
        val rpeValues = mostRecentWorkingSets.mapNotNull { it.rpe }
        val avgRpe = if (rpeValues.isNotEmpty()) rpeValues.average() else null

        if (loadType != ExerciseLoadType.EXTERNAL_WEIGHT) {
            val bestReps = mostRecentWorkingSets.maxOf { it.reps }
            return if (avgRpe != null && avgRpe >= 9.5) {
                NextProgressionTarget(
                    suggestedWeight = null,
                    suggestedReps = bestReps,
                    unit = preferredUnit,
                    badge = ProgressionActionBadge.CONSOLIDATE,
                    targetDisplay = "BW × $bestReps",
                    rationale = "Last session averaged RPE ${formatWeight(avgRpe)} — lock in clean reps today",
                )
            } else {
                val nextReps = bestReps + 1
                NextProgressionTarget(
                    suggestedWeight = null,
                    suggestedReps = nextReps,
                    unit = preferredUnit,
                    badge = ProgressionActionBadge.ADD_REP,
                    targetDisplay = "BW × $nextReps",
                    rationale = "Beat your last best ($bestReps reps) by +1 clean rep",
                )
            }
        }

        val weightedSets = mostRecentWorkingSets.filter { it.weight != null && it.weight > 0.0 }
        if (weightedSets.isEmpty()) return null

        val topSet = weightedSets.maxByOrNull { set ->
            convertWeight(set.weight!!, set.weightUnit, preferredUnit) * set.reps
        } ?: weightedSets.last()

        val rawTopWeight = convertWeight(topSet.weight!!, topSet.weightUnit, preferredUnit)
        val step = if (preferredUnit == WeightUnit.KG) {
            if (rawTopWeight >= 40.0) 2.5 else 1.25
        } else {
            if (rawTopWeight >= 90.0) 5.0 else 2.5
        }
        val roundedCurrentWeight = roundToIncrement(rawTopWeight, if (preferredUnit == WeightUnit.KG) 0.5 else 2.5)
        val hitAllTargetReps = weightedSets.size >= safeTargetSets && weightedSets.all { it.reps >= safeTargetReps }
        val readyForWeightBump = (avgRpe != null && avgRpe <= 8.0 && topSet.reps >= safeTargetReps) ||
            (hitAllTargetReps && (avgRpe == null || avgRpe <= 9.0)) ||
            (topSet.reps >= safeTargetReps + 2 && (avgRpe == null || avgRpe <= 9.0))

        return when {
            avgRpe != null && avgRpe >= 9.5 -> {
                NextProgressionTarget(
                    suggestedWeight = roundedCurrentWeight,
                    suggestedReps = topSet.reps,
                    unit = preferredUnit,
                    badge = ProgressionActionBadge.CONSOLIDATE,
                    targetDisplay = "${formatWeight(roundedCurrentWeight)} ${preferredUnit.label} × ${topSet.reps}",
                    rationale = "High effort last time (RPE ${formatWeight(avgRpe)}) — repeat load with crisp form",
                )
            }
            readyForWeightBump -> {
                val bumped = roundToIncrement(roundedCurrentWeight + step, if (preferredUnit == WeightUnit.KG) 0.25 else 2.5)
                NextProgressionTarget(
                    suggestedWeight = bumped,
                    suggestedReps = safeTargetReps,
                    unit = preferredUnit,
                    badge = ProgressionActionBadge.ADD_WEIGHT,
                    targetDisplay = "${formatWeight(bumped)} ${preferredUnit.label} × $safeTargetReps",
                    rationale = "Owned ${formatWeight(roundedCurrentWeight)} ${preferredUnit.label} last time — step up +${formatWeight(step)} ${preferredUnit.label}",
                )
            }
            else -> {
                val nextReps = (topSet.reps + 1).coerceAtMost(safeTargetReps + 2)
                NextProgressionTarget(
                    suggestedWeight = roundedCurrentWeight,
                    suggestedReps = nextReps,
                    unit = preferredUnit,
                    badge = ProgressionActionBadge.ADD_REP,
                    targetDisplay = "${formatWeight(roundedCurrentWeight)} ${preferredUnit.label} × $nextReps",
                    rationale = "Hold ${formatWeight(roundedCurrentWeight)} ${preferredUnit.label} and push from ${topSet.reps} → $nextReps reps",
                )
            }
        }
    }

    /**
     * Muscle Recovery & Freshness Engine (Fitbod / RP style):
     * Evaluates all 6 major anatomical muscle groups over the last 96 hours (0..3 days ago)
     * using completed working sets (warm-ups & cancelled sessions excluded), weighting
     * primary muscles at 1.0× and secondary synergists at 0.5× with realistic time decay.
     */
    fun calculateMuscleFreshness(
        allSessions: List<WorkoutSessionRecord>,
        today: TrainingDate,
    ): MuscleFreshnessReport {
        val decayByDaysAgo = doubleArrayOf(1.0, 0.68, 0.36, 0.14)
        val fatigueByGroup = mutableMapOf<String, Double>()
        val rawWeightedSetsByGroup = mutableMapOf<String, Double>()
        val minDaysAgoByGroup = mutableMapOf<String, Int>()
        var anyRecentWork = false

        allSessions
            .asSequence()
            .filter { it.status == SessionStatus.COMPLETED }
            .forEach { session ->
                val daysAgo = (0..3).firstOrNull { d -> today.minusDays(d) == session.scheduledDate }
                    ?: return@forEach
                val decay = decayByDaysAgo[daysAgo]

                session.exerciseSnapshots.forEach { snap ->
                    val effectiveSetUnits = snap.completedSets.sumOf { set ->
                        when (set.setType) {
                            SetType.WARMUP -> 0.0
                            SetType.DROP_SET -> 0.5
                            SetType.WORKING, SetType.TOP_SET -> 1.0
                        }
                    }
                    if (effectiveSetUnits <= 0.0) return@forEach
                    anyRecentWork = true

                    val primaryMajor = resolveCanonicalMajorGroup(snap.muscleGroup)
                    if (primaryMajor != null) {
                        fatigueByGroup[primaryMajor] = (fatigueByGroup[primaryMajor] ?: 0.0) + effectiveSetUnits * decay
                        rawWeightedSetsByGroup[primaryMajor] = (rawWeightedSetsByGroup[primaryMajor] ?: 0.0) + effectiveSetUnits
                        val prevMin = minDaysAgoByGroup[primaryMajor]
                        if (prevMin == null || daysAgo < prevMin) minDaysAgoByGroup[primaryMajor] = daysAgo
                    }

                    val catalogMatch = snap.catalogExerciseId?.let { ExerciseReferenceCatalog.findPresetById(it) }
                        ?: ExerciseReferenceCatalog.findPresetByName(snap.exerciseName)
                    val secondaryMajors = catalogMatch?.secondarySubgroups
                        .orEmpty()
                        .map { it.parent.name }
                        .filter { it != primaryMajor }
                        .distinct()
                    secondaryMajors.forEach { sec ->
                        val credit = effectiveSetUnits * 0.5
                        fatigueByGroup[sec] = (fatigueByGroup[sec] ?: 0.0) + credit * decay
                        rawWeightedSetsByGroup[sec] = (rawWeightedSetsByGroup[sec] ?: 0.0) + credit
                        val prevMin = minDaysAgoByGroup[sec]
                        if (prevMin == null || daysAgo < prevMin) minDaysAgoByGroup[sec] = daysAgo
                    }
                }
            }

        val items = PresetMuscleGroup.entries.map { group ->
            val name = group.name
            val fatigue = fatigueByGroup[name] ?: 0.0
            val freshness = (100.0 - fatigue * 8.0).toInt().coerceIn(10, 100)
            val status = when {
                freshness >= 85 -> MuscleRecoveryStatus.FRESH
                freshness >= 55 -> MuscleRecoveryStatus.RECOVERING
                else -> MuscleRecoveryStatus.FATIGUED
            }
            val lastLabel = when (minDaysAgoByGroup[name]) {
                0 -> "TODAY"
                1 -> "YESTERDAY"
                2 -> "2D AGO"
                3 -> "3D AGO"
                else -> "FRESH"
            }
            MuscleFreshnessItem(
                muscleGroup = name,
                freshnessPercent = freshness,
                status = status,
                lastTrainedLabel = lastLabel,
                recentWeightedSets = round((rawWeightedSetsByGroup[name] ?: 0.0) * 10.0) / 10.0,
            )
        }

        val freshest = items.filter { it.freshnessPercent >= 85 }.map { it.muscleGroup }
        val fatigued = items.filter { it.freshnessPercent < 60 }.sortedBy { it.freshnessPercent }.map { it.muscleGroup }

        val summary = when {
            !anyRecentWork -> "All 6 muscle groups are 100% fresh and ready for hard training."
            fatigued.isNotEmpty() && freshest.isNotEmpty() ->
                "Ready today: ${freshest.take(3).joinToString(", ")} · Still recovering: ${fatigued.take(2).joinToString(", ")}"
            fatigued.isNotEmpty() ->
                "Heavy recent work on ${fatigued.take(3).joinToString(", ")} — ideal window for active recovery or lighter work."
            else ->
                "Recovery looks strong across the board — all major muscle groups are ready to train."
        }

        return MuscleFreshnessReport(
            items = items,
            freshestMuscles = freshest,
            fatiguedMuscles = fatigued,
            coachingSummary = summary,
            hasRecentTraining = anyRecentWork,
        )
    }

    private fun roundToIncrement(value: Double, increment: Double): Double {
        if (increment <= 0.0) return value
        return round(value / increment) * increment
    }
}
