package com.example.domain.usecase

import com.example.core.time.TrainingDate
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.local.WeightUnit
import com.example.domain.model.DailyVolumePoint
import com.example.domain.model.PerformanceSnapshot
import com.example.domain.model.RecentActivityFilter
import com.example.domain.model.RecentActivityItem
import com.example.domain.model.TimelineDayStatus
import com.example.domain.model.TodayHeroState
import com.example.domain.model.WeeklyDayOverride
import com.example.domain.model.WeeklyTimelineDay
import com.example.domain.model.WeeklyTimelineState
import com.example.domain.model.WorkoutDayPlan
import com.example.domain.model.WorkoutPlan
import com.example.domain.model.WorkoutSessionRecord
import kotlin.math.roundToInt

/**
 * Pure, deterministic domain calculators for TRAINING Home Dashboard.
 * Every metric and UI state is derived directly from persisted data with zero hardcoded stats.
 */
object TrainingDashboardCalculators {

    private const val KG_TO_LB = 2.20462262185

    fun convertWeight(value: Double, from: WeightUnit, to: WeightUnit): Double {
        if (from == to) return value
        return when {
            from == WeightUnit.KG && to == WeightUnit.LB -> value * KG_TO_LB
            from == WeightUnit.LB && to == WeightUnit.KG -> value / KG_TO_LB
            else -> value
        }
    }

    /**
     * Resolves the effective scheduled day for [date] by overlaying any week-specific override
     * for [plan.id] and [date.startOfIsoWeek()] onto the reusable template day.
     * Editing one week NEVER affects other weeks or the reusable template.
     */
    fun resolveEffectiveDay(
        plan: WorkoutPlan?,
        date: TrainingDate,
        weeklyOverrides: List<WeeklyDayOverride> = emptyList(),
    ): WorkoutDayPlan? {
        if (plan == null) return null
        val weekStart = date.startOfIsoWeek()
        val dow = date.dayOfWeek()
        val baseDay = plan.days.firstOrNull { it.dayOfWeek == dow }
        val override = weeklyOverrides.firstOrNull {
            it.planId == plan.id && it.weekStart == weekStart && it.dayOfWeek == dow
        } ?: return baseDay

        return WorkoutDayPlan(
            id = baseDay?.id ?: -override.id,
            planId = plan.id,
            dayOfWeek = dow,
            title = override.title,
            muscleGroups = override.muscleGroups,
            isRestDay = override.isRestDay,
            estimatedDurationMinutes = override.estimatedDurationMinutes,
            heroImageKey = override.heroImageKey,
            exercises = override.exercises,
            isWeekCustomized = true,
            weekOverrideId = override.id,
        )
    }

    /**
     * Resolves all 7 days (Mon..Sun) for [weekStart] with any week-specific overrides applied.
     */
    fun resolveEffectiveWeekDays(
        plan: WorkoutPlan,
        weekStart: TrainingDate,
        weeklyOverrides: List<WeeklyDayOverride> = emptyList(),
    ): List<WorkoutDayPlan> {
        val monday = weekStart.startOfIsoWeek()
        return monday.weekDates().mapNotNull { date ->
            resolveEffectiveDay(plan, date, weeklyOverrides)
        }
    }

    /**
     * Resolves Today's Workout Hero state across all required states, respecting week-specific overrides.
     */
    fun resolveTodayHeroState(
        today: TrainingDate,
        activePlan: WorkoutPlan?,
        allSessions: List<WorkoutSessionRecord>,
        weeklyOverrides: List<WeeklyDayOverride> = emptyList(),
    ): TodayHeroState {
        // Priority 1 (State 6): Any active IN_PROGRESS session must always be recoverable
        val activeSession = allSessions
            .filter { it.status == SessionStatus.IN_PROGRESS }
            .maxByOrNull { it.startedAtMillis }

        if (activeSession != null) {
            val totalExercises = activeSession.exerciseSnapshots.size
            val completedExercises = activeSession.completedExercisesCount
            val currentIdx = activeSession.currentExerciseIndex
                .coerceIn(0, (totalExercises - 1).coerceAtLeast(0))
            val currentExerciseName = activeSession.exerciseSnapshots
                .getOrNull(currentIdx)
                ?.exerciseName
                ?: activeSession.title
            val totalTargetSets = activeSession.exerciseSnapshots.sumOf { it.targetSets.coerceAtLeast(1) }
            val loggedSets = activeSession.totalCompletedSets
            val progress = when {
                totalTargetSets > 0 -> (loggedSets.toFloat() / totalTargetSets.toFloat()).coerceIn(0f, 1f)
                totalExercises > 0 -> (completedExercises.toFloat() / totalExercises.toFloat()).coerceIn(0f, 1f)
                else -> 0f
            }
            return TodayHeroState.InProgress(
                session = activeSession,
                currentExerciseName = currentExerciseName,
                completedExercisesCount = completedExercises,
                totalExercisesCount = totalExercises,
                totalSetsLogged = loggedSets,
                progressFraction = progress,
                startedAtMillis = activeSession.startedAtMillis,
            )
        }

        // Priority 2 (State 3): Completed session today
        val todayCompleted = allSessions
            .filter { it.status == SessionStatus.COMPLETED && it.scheduledDate == today }
            .maxByOrNull { it.completedAtMillis ?: it.startedAtMillis }

        if (todayCompleted != null) {
            return TodayHeroState.Completed(
                session = todayCompleted,
                completedExercisesCount = todayCompleted.completedExercisesCount,
                totalExercisesCount = todayCompleted.totalPlannedExercises,
                totalSetsCount = todayCompleted.totalCompletedSets,
                durationSeconds = todayCompleted.durationSeconds?.takeIf { it > 0L },
                personalRecordCount = todayCompleted.personalRecordCount,
            )
        }

        // Priority 3 (State 4): No active workout plan
        if (activePlan == null || activePlan.days.isEmpty()) {
            return TodayHeroState.NoPlan
        }

        val todayPlanDay = resolveEffectiveDay(activePlan, today, weeklyOverrides)
        val nextScheduled = findNextScheduledTrainingDay(today, activePlan, weeklyOverrides)

        // Priority 4 (State 2): Scheduled Rest Day (never pressure user to train)
        if (todayPlanDay != null && todayPlanDay.isRestDay) {
            return TodayHeroState.RestDay(
                date = today,
                nextScheduledDay = nextScheduled?.first,
                nextScheduledDate = nextScheduled?.second,
            )
        }

        // Priority 5: Today is a scheduled training day
        if (todayPlanDay != null && !todayPlanDay.isRestDay) {
            // Empty Workout Guard: never allow starting a scheduled day with 0 exercises
            if (todayPlanDay.exercises.isEmpty()) {
                return TodayHeroState.IncompleteDay(
                    date = today,
                    workoutDay = todayPlanDay,
                )
            }
            val todayCancelled = allSessions.any {
                it.status == SessionStatus.CANCELLED && it.scheduledDate == today
            }
            // If today's session was cancelled/skipped without completion -> State 5 (Missed)
            if (todayCancelled) {
                return TodayHeroState.Missed(
                    missedWorkoutDay = todayPlanDay,
                    missedDate = today,
                    nextScheduledDay = nextScheduled?.first,
                    nextScheduledDate = nextScheduled?.second,
                )
            }
            // State 1: Scheduled workout ready
            return TodayHeroState.Scheduled(
                date = today,
                workoutDay = todayPlanDay,
                exerciseCount = todayPlanDay.exercises.size,
                estimatedDurationMinutes = todayPlanDay.estimatedDurationMinutes?.takeIf { it > 0 },
            )
        }

        // Priority 6: Open/unscheduled day in an active plan -> check for most recent missed day this week
        val missedEarlier = findMostRecentMissedDayInWeek(today, activePlan, allSessions, weeklyOverrides)
        if (missedEarlier != null) {
            return TodayHeroState.Missed(
                missedWorkoutDay = missedEarlier.first,
                missedDate = missedEarlier.second,
                nextScheduledDay = nextScheduled?.first,
                nextScheduledDate = nextScheduled?.second,
            )
        }

        return TodayHeroState.RestDay(
            date = today,
            nextScheduledDay = nextScheduled?.first,
            nextScheduledDate = nextScheduled?.second,
        )
    }

    fun findNextScheduledTrainingDay(
        fromDate: TrainingDate,
        plan: WorkoutPlan,
        weeklyOverrides: List<WeeklyDayOverride> = emptyList(),
    ): Pair<WorkoutDayPlan, TrainingDate>? {
        for (offset in 1..7) {
            val candidateDate = fromDate.plusDays(offset)
            val candidateDay = resolveEffectiveDay(plan, candidateDate, weeklyOverrides)
            if (candidateDay != null && !candidateDay.isRestDay && (candidateDay.exercises.isNotEmpty() || candidateDay.muscleGroups.isNotEmpty())) {
                return candidateDay to candidateDate
            }
        }
        return null
    }

    /**
     * Returns all missed training days earlier in the current ISO week (Mon..yesterday)
     * that have exercises and have NOT yet been completed either on their scheduled date
     * or via catch-up/rotation later in the same week.
     */
    fun findMissedWorkoutsInCurrentWeek(
        today: TrainingDate,
        plan: WorkoutPlan?,
        sessions: List<WorkoutSessionRecord>,
        weeklyOverrides: List<WeeklyDayOverride> = emptyList(),
    ): List<Pair<WorkoutDayPlan, TrainingDate>> {
        if (plan == null) return emptyList()
        val weekStart = today.startOfIsoWeek()
        val completedThisWeek = sessions.filter {
            it.status == SessionStatus.COMPLETED && it.scheduledDate >= weekStart && it.scheduledDate <= today
        }
        val completedDates = completedThisWeek.map { it.scheduledDate }.toSet()
        val completedDayIdsThisWeek = completedThisWeek.mapNotNull { it.sourceWorkoutDayId }.toSet()

        val missed = mutableListOf<Pair<WorkoutDayPlan, TrainingDate>>()
        var cursor = today.minusDays(1)
        while (cursor >= weekStart) {
            if (cursor >= plan.createdDate) {
                val planned = resolveEffectiveDay(plan, cursor, weeklyOverrides)
                val alreadyCaughtUp = planned != null && (cursor in completedDates || planned.id in completedDayIdsThisWeek)
                if (planned != null && !planned.isRestDay && planned.exercises.isNotEmpty() && !alreadyCaughtUp) {
                    missed.add(planned to cursor)
                }
            }
            cursor = cursor.minusDays(1)
        }
        return missed
    }

    private fun findMostRecentMissedDayInWeek(
        today: TrainingDate,
        plan: WorkoutPlan,
        sessions: List<WorkoutSessionRecord>,
        weeklyOverrides: List<WeeklyDayOverride> = emptyList(),
    ): Pair<WorkoutDayPlan, TrainingDate>? =
        findMissedWorkoutsInCurrentWeek(today, plan, sessions, weeklyOverrides).firstOrNull()

    /**
     * Builds the 7-day Monday..Sunday training timeline around [weekAnchorDate].
     * - Future dates NEVER fabricate completion data.
     * - Past completed sessions reflect their immutable historical snapshots even if the plan changed.
     * - Dates prior to plan creation are never falsely marked missed.
     */
    fun buildWeeklyTimeline(
        today: TrainingDate,
        weekAnchorDate: TrainingDate,
        selectedDate: TrainingDate,
        activePlan: WorkoutPlan?,
        allSessions: List<WorkoutSessionRecord>,
        weeklyOverrides: List<WeeklyDayOverride> = emptyList(),
    ): WeeklyTimelineState {
        val weekStart = weekAnchorDate.startOfIsoWeek()
        val weekDates = weekStart.weekDates()
        val sessionsByDate = allSessions.groupBy { it.scheduledDate }

        val timelineDays = weekDates.map { date ->
            val daySessions = sessionsByDate[date].orEmpty()
            val plannedDay = resolveEffectiveDay(activePlan, date, weeklyOverrides)
            val isToday = date == today
            val isFuture = date > today

            val inProgressSession = if (!isFuture) {
                daySessions.firstOrNull { it.status == SessionStatus.IN_PROGRESS }
            } else null

            val completedSession = if (!isFuture) {
                daySessions
                    .filter { it.status == SessionStatus.COMPLETED }
                    .maxByOrNull { it.completedAtMillis ?: it.startedAtMillis }
            } else null

            val cancelledOnly = !isFuture &&
                inProgressSession == null &&
                completedSession == null &&
                daySessions.any { it.status == SessionStatus.CANCELLED }

            when {
                inProgressSession != null -> WeeklyTimelineDay(
                    date = date,
                    status = TimelineDayStatus.IN_PROGRESS,
                    isToday = isToday,
                    isSelected = date == selectedDate,
                    isFuture = false,
                    title = inProgressSession.title,
                    muscleGroups = inProgressSession.muscleGroups,
                    exerciseCount = inProgressSession.totalPlannedExercises,
                    estimatedDurationMinutes = null,
                    workoutDayId = inProgressSession.sourceWorkoutDayId,
                    sessionId = inProgressSession.id,
                    completedExercisesCount = inProgressSession.completedExercisesCount,
                    durationSeconds = null,
                )

                completedSession != null -> WeeklyTimelineDay(
                    date = date,
                    status = TimelineDayStatus.COMPLETED,
                    isToday = isToday,
                    isSelected = date == selectedDate,
                    isFuture = false,
                    title = completedSession.title,
                    muscleGroups = completedSession.muscleGroups,
                    exerciseCount = completedSession.totalPlannedExercises,
                    estimatedDurationMinutes = null,
                    workoutDayId = completedSession.sourceWorkoutDayId,
                    sessionId = completedSession.id,
                    completedExercisesCount = completedSession.completedExercisesCount,
                    durationSeconds = completedSession.durationSeconds?.takeIf { it > 0L },
                )

                plannedDay != null && plannedDay.isRestDay -> WeeklyTimelineDay(
                    date = date,
                    status = TimelineDayStatus.REST,
                    isToday = isToday,
                    isSelected = date == selectedDate,
                    isFuture = isFuture,
                    title = plannedDay.title.ifBlank { "Rest & Recovery" },
                    muscleGroups = emptyList(),
                    exerciseCount = 0,
                    estimatedDurationMinutes = null,
                    workoutDayId = plannedDay.id,
                    sessionId = null,
                    completedExercisesCount = null,
                    durationSeconds = null,
                )

                plannedDay != null && !plannedDay.isRestDay -> {
                    val isIncomplete = plannedDay.exercises.isEmpty()
                    val status = when {
                        isFuture -> TimelineDayStatus.UPCOMING
                        isIncomplete -> TimelineDayStatus.UNSCHEDULED
                        isToday && cancelledOnly -> TimelineDayStatus.MISSED
                        isToday -> TimelineDayStatus.TODAY_SCHEDULED
                        activePlan != null && date >= activePlan.createdDate -> TimelineDayStatus.MISSED
                        else -> TimelineDayStatus.UNSCHEDULED
                    }
                    WeeklyTimelineDay(
                        date = date,
                        status = status,
                        isToday = isToday,
                        isSelected = date == selectedDate,
                        isFuture = isFuture,
                        title = plannedDay.title,
                        muscleGroups = plannedDay.muscleGroups,
                        exerciseCount = plannedDay.exercises.size,
                        estimatedDurationMinutes = plannedDay.estimatedDurationMinutes?.takeIf { it > 0 },
                        workoutDayId = plannedDay.id,
                        sessionId = null,
                        completedExercisesCount = null,
                        durationSeconds = null,
                        isIncompleteTrainingDay = isIncomplete,
                    )
                }

                else -> WeeklyTimelineDay(
                    date = date,
                    status = TimelineDayStatus.UNSCHEDULED,
                    isToday = isToday,
                    isSelected = date == selectedDate,
                    isFuture = isFuture,
                    title = "Open Day",
                    muscleGroups = emptyList(),
                    exerciseCount = null,
                    estimatedDurationMinutes = null,
                    workoutDayId = null,
                    sessionId = null,
                    completedExercisesCount = null,
                    durationSeconds = null,
                )
            }
        }

        return WeeklyTimelineState(
            weekStart = weekStart,
            weekRangeLabel = weekStart.weekRangeLabel(),
            isCurrentWeek = weekStart == today.startOfIsoWeek(),
            selectedDate = selectedDate,
            days = timelineDays,
        )
    }

    /**
     * Calculates the 3 Performance Snapshot metrics strictly from persisted sessions & sets.
     *
     * 1. Completed sessions: unique COMPLETED sessions in current local ISO calendar week.
     * 2. External-load volume: Sum(convertedWeight * reps) for EXTERNAL_WEIGHT sets with valid weight & reps.
     *    Bodyweight, assisted, unweighted, and missing-weight sets are NEVER mixed in and are counted separately.
     * 3. Consistency: completedScheduled / elapsedScheduledOpportunities in current week (up through today),
     *    respecting plan creation date and rest days. Returns null (never 100%) when 0 opportunities exist.
     */
    fun calculatePerformanceSnapshot(
        today: TrainingDate,
        activePlan: WorkoutPlan?,
        allSessions: List<WorkoutSessionRecord>,
        preferredUnit: WeightUnit,
        weeklyOverrides: List<WeeklyDayOverride> = emptyList(),
    ): PerformanceSnapshot {
        val weekStart = today.startOfIsoWeek()
        val weekEnd = today.endOfIsoWeek()

        val completedWeekSessions = allSessions
            .filter {
                it.status == SessionStatus.COMPLETED &&
                    it.scheduledDate >= weekStart &&
                    it.scheduledDate <= weekEnd
            }
            .distinctBy { it.id }

        var externalVolume = 0.0
        var externalSetsCount = 0
        var excludedNonExternalSets = 0

        val volumeByDate = mutableMapOf<TrainingDate, Double>()

        for (session in completedWeekSessions) {
            var sessionExternalVol = 0.0
            for (exercise in session.exerciseSnapshots) {
                for (set in exercise.completedSets) {
                    if (set.reps <= 0) continue
                    val weight = set.weight
                    if (set.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && weight != null && weight > 0.0) {
                        val normalizedWeight = convertWeight(
                            value = weight,
                            from = set.weightUnit,
                            to = preferredUnit,
                        )
                        val setVol = normalizedWeight * set.reps
                        externalVolume += setVol
                        sessionExternalVol += setVol
                        externalSetsCount++
                    } else {
                        excludedNonExternalSets++
                    }
                }
            }
            if (sessionExternalVol > 0.0) {
                volumeByDate[session.scheduledDate] =
                    (volumeByDate[session.scheduledDate] ?: 0.0) + sessionExternalVol
            }
        }

        val dailyVolumes = weekStart.weekDates().map { d ->
            DailyVolumePoint(
                date = d,
                dayLetter = d.singleLetterDayLabel(),
                externalVolume = volumeByDate[d] ?: 0.0,
                isToday = d == today,
            )
        }

        // Training consistency:
        // Only count configured training days (non-rest with >= 1 exercise) as scheduled opportunities.
        // Credit completed training dates cleanly so completing a session on a rescheduled/bonus day
        // or before a plan update NEVER displays "1 session, 0% consistency".
        var elapsedOpportunities = 0
        var completedOnScheduledDays = 0
        val completedDatesThisWeek = completedWeekSessions.map { it.scheduledDate }.toSet()

        if (activePlan != null) {
            var cursor = weekStart
            while (cursor <= today) {
                if (cursor >= activePlan.createdDate) {
                    val plannedDay = resolveEffectiveDay(activePlan, cursor, weeklyOverrides)
                    if (plannedDay != null && !plannedDay.isRestDay && plannedDay.exercises.isNotEmpty()) {
                        elapsedOpportunities++
                        if (cursor in completedDatesThisWeek) {
                            completedOnScheduledDays++
                        }
                    }
                }
                cursor = cursor.plusDays(1)
            }
        }

        val effectiveCompletedCount = maxOf(
            completedOnScheduledDays,
            completedDatesThisWeek.size.coerceAtMost(elapsedOpportunities.coerceAtLeast(completedDatesThisWeek.size)),
        )
        val effectiveOpportunities = maxOf(elapsedOpportunities, completedDatesThisWeek.size)

        val consistencyPercent: Int? = if (effectiveOpportunities > 0) {
            ((effectiveCompletedCount.toDouble() / effectiveOpportunities.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            null
        }

        return PerformanceSnapshot(
            completedSessionsThisWeek = completedWeekSessions.size,
            externalLoadVolume = externalVolume,
            volumeUnit = preferredUnit,
            externalSetsCount = externalSetsCount,
            excludedNonExternalSetsCount = excludedNonExternalSets,
            consistencyPercent = consistencyPercent,
            completedScheduledCount = effectiveCompletedCount,
            elapsedScheduledOpportunities = effectiveOpportunities,
            dailyVolumes = dailyVolumes,
        )
    }

    /**
     * Maps chronological workout history strictly from immutable session snapshots.
     * Supports filtering and annotates multiple sessions performed on the same calendar date.
     */
    fun buildRecentActivity(
        allSessions: List<WorkoutSessionRecord>,
        filter: RecentActivityFilter,
        limit: Int? = 5,
    ): List<RecentActivityItem> {
        val filtered = allSessions
            .filter { session ->
                when (filter) {
                    RecentActivityFilter.ALL -> true
                    RecentActivityFilter.COMPLETED -> session.status == SessionStatus.COMPLETED
                    RecentActivityFilter.INCOMPLETE -> session.status != SessionStatus.COMPLETED
                }
            }
            .sortedWith(
                compareByDescending<WorkoutSessionRecord> { it.scheduledDate }
                    .thenByDescending { it.startedAtMillis },
            )

        val countsPerDate = filtered.groupingBy { it.scheduledDate }.eachCount()
        val runningOrdinalPerDate = mutableMapOf<TrainingDate, Int>()

        // Assign ascending chronological ordinals (Session 1, Session 2) for same-date sessions
        val chronologicalOrdinals = mutableMapOf<Long, Int>()
        filtered
            .groupBy { it.scheduledDate }
            .forEach { (date, sameDaySessions) ->
                if ((countsPerDate[date] ?: 0) > 1) {
                    sameDaySessions
                        .sortedBy { it.startedAtMillis }
                        .forEachIndexed { idx, session ->
                            chronologicalOrdinals[session.id] = idx + 1
                        }
                }
            }

        val mapped = filtered.map { session ->
            runningOrdinalPerDate[session.scheduledDate] =
                (runningOrdinalPerDate[session.scheduledDate] ?: 0) + 1
            RecentActivityItem(
                sessionId = session.id,
                title = session.title,
                scheduledDate = session.scheduledDate,
                muscleGroups = session.muscleGroups,
                completedExercisesCount = session.completedExercisesCount,
                totalExercisesCount = session.totalPlannedExercises,
                totalCompletedSets = session.totalCompletedSets,
                durationSeconds = session.durationSeconds?.takeIf { it > 0L },
                status = session.status,
                hasPersonalRecord = session.hasPersonalRecord,
                personalRecordCount = session.personalRecordCount,
                startedAtMillis = session.startedAtMillis,
                sameDateSessionOrdinal = chronologicalOrdinals[session.id],
            )
        }

        return if (limit != null) mapped.take(limit) else mapped
    }
}
