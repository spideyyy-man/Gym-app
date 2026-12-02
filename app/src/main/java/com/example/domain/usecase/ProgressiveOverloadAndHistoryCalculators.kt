package com.example.domain.usecase

import com.example.core.time.TrainingDate
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.local.WeightUnit
import com.example.domain.model.WorkoutSessionRecord
import java.util.Locale
import kotlin.math.abs

enum class OverloadStatus {
    PROGRESSED,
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
)

data class ProgressiveOverloadSummary(
    val progressedCount: Int,
    val steadyCount: Int,
    val deloadCount: Int,
    val baselineCount: Int,
    val items: List<ExerciseOverloadItem>,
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

/**
 * Pure domain calculators for Progressive Overload tracking and Week/Month/Calendar workout history.
 * Strictly grounded in persisted Room workout sessions — zero fabricated or hardcoded stats.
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
    )

    fun calculateProgressiveOverload(
        allSessions: List<WorkoutSessionRecord>,
        preferredUnit: WeightUnit,
    ): ProgressiveOverloadSummary {
        val completed = allSessions
            .filter { it.status == SessionStatus.COMPLETED }
            .sortedBy { it.completedAtMillis ?: it.startedAtMillis }

        val historyByExercise = linkedMapOf<String, MutableList<ExerciseSessionBest>>()

        completed.forEach { session ->
            val ts = session.completedAtMillis ?: session.startedAtMillis
            session.exerciseSnapshots.forEach { snap ->
                if (snap.completedSets.isEmpty()) return@forEach

                val weightedSets = snap.completedSets.filter {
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
                        ),
                    )
                } else {
                    val bestBw = snap.completedSets.maxByOrNull { it.reps } ?: return@forEach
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
                        ),
                    )
                }
            }
        }

        val items = historyByExercise.entries.map { (exerciseName, entries) ->
            val latest = entries.last()
            val previous = if (entries.size >= 2) entries[entries.lastIndex - 1] else null

            val latestSummary = formatBestSummary(latest, preferredUnit)
            val previousSummary = previous?.let { formatBestSummary(it, preferredUnit) }

            val (status, deltaLabel) = if (previous == null) {
                OverloadStatus.BASELINE to "FIRST LOG"
            } else if (latest.isWeighted && previous.isWeighted) {
                val latestW = latest.topWeightConverted ?: 0.0
                val prevW = previous.topWeightConverted ?: 0.0
                val weightDiff = latestW - prevW
                val repDiff = latest.repsAtTopSet - previous.repsAtTopSet
                val e1rmDiff = (latest.estimated1Rm ?: 0.0) - (previous.estimated1Rm ?: 0.0)

                when {
                    weightDiff > 0.05 -> OverloadStatus.PROGRESSED to "+${formatWeight(weightDiff)} ${preferredUnit.label}"
                    abs(weightDiff) <= 0.05 && repDiff > 0 -> OverloadStatus.PROGRESSED to "+$repDiff REPS"
                    e1rmDiff > 0.5 -> OverloadStatus.PROGRESSED to "+${formatWeight(e1rmDiff)} ${preferredUnit.label} EST"
                    e1rmDiff < -0.5 -> {
                        val drop = if (weightDiff < -0.05) {
                            "-${formatWeight(abs(weightDiff))} ${preferredUnit.label}"
                        } else {
                            "$repDiff REPS"
                        }
                        OverloadStatus.DELOAD to drop
                    }
                    else -> OverloadStatus.STEADY to "MATCHED"
                }
            } else {
                val repDiff = latest.repsAtTopSet - previous.repsAtTopSet
                when {
                    repDiff > 0 -> OverloadStatus.PROGRESSED to "+$repDiff REPS"
                    repDiff < 0 -> OverloadStatus.DELOAD to "$repDiff REPS"
                    else -> OverloadStatus.STEADY to "MATCHED"
                }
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
            )
        }.sortedWith(
            compareBy<ExerciseOverloadItem> { item ->
                when (item.status) {
                    OverloadStatus.PROGRESSED -> 0
                    OverloadStatus.STEADY -> 1
                    OverloadStatus.DELOAD -> 2
                    OverloadStatus.BASELINE -> 3
                }
            }.thenByDescending { it.sessionCount }.thenBy { it.exerciseName },
        )

        return ProgressiveOverloadSummary(
            progressedCount = items.count { it.status == OverloadStatus.PROGRESSED },
            steadyCount = items.count { it.status == OverloadStatus.STEADY },
            deloadCount = items.count { it.status == OverloadStatus.DELOAD },
            baselineCount = items.count { it.status == OverloadStatus.BASELINE },
            items = items,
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
        val leadingBlanks = firstDay.dayOfWeek() - 1 // Monday=1 -> 0 blanks, Sunday=7 -> 6 blanks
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
    ): List<MuscleDistributionItem> {
        val completed = allSessions.filter { it.status == SessionStatus.COMPLETED }
        if (completed.isEmpty()) return emptyList()

        val setsByMuscle = linkedMapOf<String, Int>()
        val sessionsByMuscle = linkedMapOf<String, MutableSet<Long>>()

        completed.forEach { session ->
            session.exerciseSnapshots.forEach { snap ->
                val loggedSets = snap.completedSets.size
                if (loggedSets <= 0 || snap.isSkipped) return@forEach
                val key = snap.muscleGroup.trim().uppercase().ifBlank { "GENERAL" }
                setsByMuscle[key] = (setsByMuscle[key] ?: 0) + loggedSets
                sessionsByMuscle.getOrPut(key) { linkedSetOf() }.add(session.id)
            }
        }

        val totalSets = setsByMuscle.values.sum()
        if (totalSets <= 0) return emptyList()

        return setsByMuscle.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { (muscle, sets) ->
                MuscleDistributionItem(
                    muscleGroup = muscle,
                    totalSets = sets,
                    sessionCount = sessionsByMuscle[muscle]?.size ?: 0,
                    shareFraction = (sets.toFloat() / totalSets.toFloat()).coerceIn(0f, 1f),
                )
            }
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
            avgSessionsPerActiveWeek = kotlin.math.round(avg * 10.0) / 10.0,
            totalCompletedSessions = completed.size,
        )
    }

    private fun epley1Rm(weight: Double, reps: Int): Double =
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
        val rounded = kotlin.math.round(value * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
    }
}
