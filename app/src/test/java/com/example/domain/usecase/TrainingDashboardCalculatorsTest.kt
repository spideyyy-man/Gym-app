package com.example.domain.usecase

import com.example.core.time.TrainingDate
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.local.WeightUnit
import com.example.domain.model.CompletedSetRecord
import com.example.domain.model.PlannedExercise
import com.example.domain.model.RecentActivityFilter
import com.example.domain.model.SessionExerciseSnapshot
import com.example.domain.model.TimelineDayStatus
import com.example.domain.model.TodayHeroState
import com.example.domain.model.WorkoutDayPlan
import com.example.domain.model.WorkoutPlan
import com.example.domain.model.WorkoutSessionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingDashboardCalculatorsTest {

    private val monday = TrainingDate(2026, 11, 30) // Monday
    private val tuesday = TrainingDate(2026, 12, 1) // Tuesday (month boundary!)
    private val wednesday = TrainingDate(2026, 12, 2) // Wednesday
    private val thursday = TrainingDate(2026, 12, 3) // Thursday

    private fun samplePlan(createdDate: TrainingDate = TrainingDate(2026, 11, 23)): WorkoutPlan =
        WorkoutPlan(
            id = 1L,
            name = "HYPERTROPHY",
            description = "Test plan",
            isActive = true,
            createdDate = createdDate,
            isSampleData = false,
            days = listOf(
                workoutDay(1L, 1, "UPPER PUSH", listOf("CHEST", "DELTS"), isRest = false, exCount = 4),
                workoutDay(2L, 2, "LOWER STRENGTH", listOf("QUADS", "GLUTES"), isRest = false, exCount = 3),
                workoutDay(3L, 3, "ACTIVE RECOVERY", emptyList(), isRest = true, exCount = 0),
                workoutDay(4L, 4, "BACK PULL", listOf("BACK", "BICEPS"), isRest = false, exCount = 4),
            ),
        )

    private fun workoutDay(
        id: Long,
        dow: Int,
        title: String,
        muscles: List<String>,
        isRest: Boolean,
        exCount: Int,
    ): WorkoutDayPlan = WorkoutDayPlan(
        id = id,
        planId = 1L,
        dayOfWeek = dow,
        title = title,
        muscleGroups = muscles,
        isRestDay = isRest,
        estimatedDurationMinutes = if (isRest) null else 50,
        heroImageKey = if (isRest) "recovery" else "strength",
        exercises = List(exCount) { idx ->
            PlannedExercise(
                id = id * 10 + idx,
                workoutDayId = id,
                name = "Exercise $idx",
                muscleGroup = muscles.firstOrNull() ?: "General",
                targetSets = 3,
                targetReps = 8,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 60.0,
                weightUnit = WeightUnit.KG,
                sortOrder = idx,
            )
        },
    )

    private fun completedSession(
        id: Long,
        date: TrainingDate,
        title: String = "UPPER PUSH",
        sets: List<CompletedSetRecord> = emptyList(),
        status: SessionStatus = SessionStatus.COMPLETED,
        startedAt: Long = 1000L,
        durationSeconds: Long? = 2700L,
    ): WorkoutSessionRecord = WorkoutSessionRecord(
        id = id,
        sourcePlanId = 1L,
        sourceWorkoutDayId = 1L,
        scheduledDate = date,
        title = title,
        muscleGroups = listOf("CHEST"),
        heroImageKey = "strength",
        status = status,
        startedAtMillis = startedAt,
        completedAtMillis = if (status == SessionStatus.COMPLETED) startedAt + 2700_000L else null,
        durationSeconds = durationSeconds,
        currentExerciseIndex = 0,
        isSampleData = false,
        exerciseSnapshots = listOf(
            SessionExerciseSnapshot(
                id = id * 100,
                sessionId = id,
                exerciseName = "Bench Press",
                muscleGroup = "Chest",
                targetSets = 3,
                targetReps = 8,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 80.0,
                weightUnit = WeightUnit.KG,
                sortOrder = 0,
                completedSets = sets,
            ),
        ),
    )

    // --- PHASE 3: ALL 6 HERO STATES ---

    @Test
    fun `hero resolves State 1 Scheduled when training day has no session`() {
        val state = TrainingDashboardCalculators.resolveTodayHeroState(
            today = monday,
            activePlan = samplePlan(),
            allSessions = emptyList(),
        )
        assertTrue(state is TodayHeroState.Scheduled)
        val scheduled = state as TodayHeroState.Scheduled
        assertEquals("UPPER PUSH", scheduled.workoutDay.title)
        assertEquals(4, scheduled.exerciseCount)
    }

    @Test
    fun `hero resolves State 2 RestDay with next scheduled session`() {
        val state = TrainingDashboardCalculators.resolveTodayHeroState(
            today = wednesday,
            activePlan = samplePlan(),
            allSessions = emptyList(),
        )
        assertTrue(state is TodayHeroState.RestDay)
        val rest = state as TodayHeroState.RestDay
        assertEquals("BACK PULL", rest.nextScheduledDay?.title)
        assertEquals(thursday, rest.nextScheduledDate)
    }

    @Test
    fun `hero resolves State 3 Completed when session finished today`() {
        val session = completedSession(
            id = 10L,
            date = monday,
            sets = listOf(
                CompletedSetRecord(1, 10L, 1000L, 1, 8, 80.0, WeightUnit.KG, ExerciseLoadType.EXTERNAL_WEIGHT, true, 1500L),
            ),
        )
        val state = TrainingDashboardCalculators.resolveTodayHeroState(
            today = monday,
            activePlan = samplePlan(),
            allSessions = listOf(session),
        )
        assertTrue(state is TodayHeroState.Completed)
        val completed = state as TodayHeroState.Completed
        assertEquals(1, completed.personalRecordCount)
        assertEquals(2700L, completed.durationSeconds)
    }

    @Test
    fun `hero resolves State 4 NoPlan when no active plan exists`() {
        val state = TrainingDashboardCalculators.resolveTodayHeroState(
            today = monday,
            activePlan = null,
            allSessions = emptyList(),
        )
        assertEquals(TodayHeroState.NoPlan, state)
    }

    @Test
    fun `hero resolves State 5 Missed when scheduled day cancelled without completion`() {
        val cancelled = completedSession(
            id = 12L,
            date = monday,
            status = SessionStatus.CANCELLED,
        )
        val state = TrainingDashboardCalculators.resolveTodayHeroState(
            today = monday,
            activePlan = samplePlan(),
            allSessions = listOf(cancelled),
        )
        assertTrue(state is TodayHeroState.Missed)
        val missed = state as TodayHeroState.Missed
        assertEquals("UPPER PUSH", missed.missedWorkoutDay.title)
        assertEquals("LOWER STRENGTH", missed.nextScheduledDay?.title)
    }

    @Test
    fun `hero resolves State 6 InProgress with highest priority`() {
        val active = completedSession(
            id = 99L,
            date = monday,
            status = SessionStatus.IN_PROGRESS,
            sets = listOf(
                CompletedSetRecord(1, 99L, 9900L, 1, 6, 85.0, WeightUnit.KG, ExerciseLoadType.EXTERNAL_WEIGHT, false, 1500L),
            ),
        )
        val state = TrainingDashboardCalculators.resolveTodayHeroState(
            today = wednesday, // even on a rest day, an unclosed active session is recovered!
            activePlan = samplePlan(),
            allSessions = listOf(active),
        )
        assertTrue(state is TodayHeroState.InProgress)
        val inProgress = state as TodayHeroState.InProgress
        assertEquals("Bench Press", inProgress.currentExerciseName)
        assertEquals(1, inProgress.totalSetsLogged)
    }

    // --- PHASE 4: WEEKLY TIMELINE ---

    @Test
    fun `timeline handles month boundary, missed past day, rest day, and never fabricates future completion`() {
        val monDone = completedSession(id = 1L, date = monday, title = "HISTORICAL SNAPSHOT TITLE")
        // Plan was renamed later to "UPPER PUSH" — timeline Monday MUST still show immutable snapshot title!
        val timeline = TrainingDashboardCalculators.buildWeeklyTimeline(
            today = thursday,
            weekAnchorDate = thursday,
            selectedDate = thursday,
            activePlan = samplePlan(),
            allSessions = listOf(monDone),
        )

        assertEquals("NOV 30 – DEC 6", timeline.weekRangeLabel)
        val byDate = timeline.days.associateBy { it.date }

        assertEquals(TimelineDayStatus.COMPLETED, byDate[monday]?.status)
        assertEquals("HISTORICAL SNAPSHOT TITLE", byDate[monday]?.title)
        assertEquals(TimelineDayStatus.MISSED, byDate[tuesday]?.status)
        assertEquals(TimelineDayStatus.REST, byDate[wednesday]?.status)
        assertEquals(TimelineDayStatus.TODAY_SCHEDULED, byDate[thursday]?.status)

        // Future day in next week MUST NEVER show completed status even if a bogus future row existed
        val nextWeekMon = monday.plusDays(7)
        val nextWeekTimeline = TrainingDashboardCalculators.buildWeeklyTimeline(
            today = thursday,
            weekAnchorDate = nextWeekMon,
            selectedDate = nextWeekMon,
            activePlan = samplePlan(),
            allSessions = listOf(completedSession(id = 77L, date = nextWeekMon)),
        )
        assertEquals(TimelineDayStatus.UPCOMING, nextWeekTimeline.days.first().status)
    }

    // --- PHASE 5: PERFORMANCE SNAPSHOT ---

    @Test
    fun `volume converts mixed units and strictly excludes bodyweight, assisted, unweighted, and missing weight`() {
        val sets = listOf(
            // External KG: 100 * 5 = 500 KG
            CompletedSetRecord(1, 1, 100, 1, 5, 100.0, WeightUnit.KG, ExerciseLoadType.EXTERNAL_WEIGHT, false, 1),
            // External LB: 220.462262185 lb == 100 KG * 5 = 500 KG
            CompletedSetRecord(2, 1, 100, 2, 5, 220.462262185, WeightUnit.LB, ExerciseLoadType.EXTERNAL_WEIGHT, false, 2),
            // Bodyweight -> excluded
            CompletedSetRecord(3, 1, 100, 3, 12, null, WeightUnit.KG, ExerciseLoadType.BODYWEIGHT, false, 3),
            // Assisted -> excluded
            CompletedSetRecord(4, 1, 100, 4, 10, 20.0, WeightUnit.KG, ExerciseLoadType.ASSISTED, false, 4),
            // Unweighted -> excluded
            CompletedSetRecord(5, 1, 100, 5, 15, null, WeightUnit.KG, ExerciseLoadType.UNWEIGHTED, false, 5),
            // Missing weight on external -> excluded
            CompletedSetRecord(6, 1, 100, 6, 8, null, WeightUnit.KG, ExerciseLoadType.EXTERNAL_WEIGHT, false, 6),
        )
        val session = completedSession(id = 1L, date = monday, sets = sets)
        val lastWeekSession = completedSession(id = 2L, date = monday.minusDays(7), sets = sets)

        val perf = TrainingDashboardCalculators.calculatePerformanceSnapshot(
            today = tuesday,
            activePlan = samplePlan(),
            allSessions = listOf(session, session, lastWeekSession), // includes duplicate ref + last week
            preferredUnit = WeightUnit.KG,
        )

        assertEquals(1, perf.completedSessionsThisWeek)
        assertEquals(1000.0, perf.externalLoadVolume, 0.5)
        assertEquals(2, perf.externalSetsCount)
        assertEquals(4, perf.excludedNonExternalSetsCount)
        assertEquals(50, perf.consistencyPercent) // Mon done, Tue elapsed = 1/2 = 50%
        assertEquals(7, perf.dailyVolumes.size)
        assertEquals(1000.0, perf.dailyVolumes[0].externalVolume, 0.5)
        assertEquals(0.0, perf.dailyVolumes[1].externalVolume, 0.01)
        assertTrue(perf.dailyVolumes[1].isToday)
    }

    @Test
    fun `consistency returns null instead of arbitrary 100 percent when zero opportunities elapsed`() {
        // Plan created on Wednesday (which is a Rest Day!) -> 0 elapsed scheduled training opportunities
        val perf = TrainingDashboardCalculators.calculatePerformanceSnapshot(
            today = wednesday,
            activePlan = samplePlan(createdDate = wednesday),
            allSessions = emptyList(),
            preferredUnit = WeightUnit.KG,
        )
        assertNull(perf.consistencyPercent)
        assertEquals(0, perf.elapsedScheduledOpportunities)
        assertEquals(0, perf.completedSessionsThisWeek)
    }

    // --- PHASE 6: RECENT ACTIVITY ---

    @Test
    fun `recent activity handles same-date multiple sessions and status filtering`() {
        val morning = completedSession(id = 1L, date = monday, title = "AM STRENGTH", startedAt = 1_000L)
        val evening = completedSession(id = 2L, date = monday, title = "PM CONDITIONING", startedAt = 5_000L)
        val cancelled = completedSession(id = 3L, date = tuesday, title = "ABORTED", status = SessionStatus.CANCELLED, startedAt = 9_000L)

        val all = TrainingDashboardCalculators.buildRecentActivity(
            allSessions = listOf(morning, evening, cancelled),
            filter = RecentActivityFilter.ALL,
            limit = 10,
        )
        assertEquals(3, all.size)
        assertEquals(3L, all[0].sessionId) // Tuesday newest first
        assertEquals(2L, all[1].sessionId) // Monday PM before Monday AM
        assertEquals(2, all[1].sameDateSessionOrdinal)
        assertEquals(1, all[2].sameDateSessionOrdinal)

        val completedOnly = TrainingDashboardCalculators.buildRecentActivity(
            allSessions = listOf(morning, evening, cancelled),
            filter = RecentActivityFilter.COMPLETED,
            limit = 10,
        )
        assertEquals(2, completedOnly.size)

        val incompleteOnly = TrainingDashboardCalculators.buildRecentActivity(
            allSessions = listOf(morning, evening, cancelled),
            filter = RecentActivityFilter.INCOMPLETE,
            limit = 10,
        )
        assertEquals(1, incompleteOnly.size)
        assertEquals(SessionStatus.CANCELLED, incompleteOnly.first().status)
    }

    // --- TRAINING 2.0 BUG FIXES & ANALYTICS ---

    @Test
    fun `Bug 1 & 6 - hero resolves IncompleteDay when scheduled training day has zero exercises`() {
        val planWithEmptyDay = samplePlan().copy(
            days = listOf(
                workoutDay(1L, 1, "EMPTY CHEST DAY", listOf("CHEST"), isRest = false, exCount = 0),
                workoutDay(2L, 2, "LOWER STRENGTH", listOf("QUADS"), isRest = false, exCount = 3),
            ),
        )
        val state = TrainingDashboardCalculators.resolveTodayHeroState(
            today = monday,
            activePlan = planWithEmptyDay,
            allSessions = emptyList(),
        )
        assertTrue("Expected IncompleteDay guard for 0-exercise training day", state is TodayHeroState.IncompleteDay)
        val incomplete = state as TodayHeroState.IncompleteDay
        assertEquals("EMPTY CHEST DAY", incomplete.workoutDay.title)

        val timeline = TrainingDashboardCalculators.buildWeeklyTimeline(
            today = monday,
            weekAnchorDate = monday,
            selectedDate = monday,
            activePlan = planWithEmptyDay,
            allSessions = emptyList(),
        )
        assertTrue(timeline.days.first { it.date == monday }.isIncompleteTrainingDay)
    }

    @Test
    fun `Bug 2 - completed session this week never displays 0 percent consistency even on rest or bonus day`() {
        // Wednesday is a Rest Day in samplePlan; user completed a bonus workout on Wednesday
        // Plan was created on Wednesday so zero scheduled days elapsed before today.
        val bonusSession = completedSession(id = 44L, date = wednesday, title = "BONUS PULL")
        val perf = TrainingDashboardCalculators.calculatePerformanceSnapshot(
            today = wednesday,
            activePlan = samplePlan(createdDate = wednesday),
            allSessions = listOf(bonusSession),
            preferredUnit = WeightUnit.KG,
        )
        assertEquals(1, perf.completedSessionsThisWeek)
        assertEquals(100, perf.consistencyPercent)

        // Also verify completing a session on Wednesday when Monday & Tuesday were scheduled still gives > 0%
        val perfWithScheduled = TrainingDashboardCalculators.calculatePerformanceSnapshot(
            today = wednesday,
            activePlan = samplePlan(createdDate = monday),
            allSessions = listOf(bonusSession),
            preferredUnit = WeightUnit.KG,
        )
        assertEquals(1, perfWithScheduled.completedSessionsThisWeek)
        assertEquals(50, perfWithScheduled.consistencyPercent) // 1 completed / 2 scheduled = 50%, NEVER 0%
    }

    @Test
    fun `Muscle-group distribution and weekly training frequency count only completed sessions`() {
        val chestSets = List(3) { i ->
            CompletedSetRecord(i + 1L, 1L, 100L, i + 1, 8, 80.0, WeightUnit.KG, ExerciseLoadType.EXTERNAL_WEIGHT, false, 1000L + i)
        }
        val legsSets = List(2) { i ->
            CompletedSetRecord(i + 10L, 2L, 200L, i + 1, 6, 100.0, WeightUnit.KG, ExerciseLoadType.EXTERNAL_WEIGHT, false, 2000L + i)
        }
        val s1 = completedSession(id = 1L, date = monday, sets = chestSets)
        val s2 = completedSession(id = 2L, date = tuesday, sets = legsSets).let { rec ->
            rec.copy(
                exerciseSnapshots = listOf(
                    rec.exerciseSnapshots.first().copy(exerciseName = "Back Squat", muscleGroup = "LEGS"),
                ),
            )
        }
        val cancelled = completedSession(id = 3L, date = wednesday, sets = chestSets, status = SessionStatus.CANCELLED)

        val dist = ProgressiveOverloadAndHistoryCalculators.calculateMuscleGroupDistribution(listOf(s1, s2, cancelled))
        assertEquals(2, dist.size)
        assertEquals("CHEST", dist[0].muscleGroup)
        assertEquals(3, dist[0].totalSets)
        assertEquals(0.6f, dist[0].shareFraction, 0.01f)
        assertEquals("LEGS", dist[1].muscleGroup)
        assertEquals(2, dist[1].totalSets)

        val freq = ProgressiveOverloadAndHistoryCalculators.calculateTrainingFrequency(listOf(s1, s2, cancelled), today = thursday)
        assertEquals(2, freq.sessionsLast7Days)
        assertEquals(2, freq.totalCompletedSessions)
        assertEquals(2.0, freq.avgSessionsPerActiveWeek, 0.01)

        val onlyIncomplete = ProgressiveOverloadAndHistoryCalculators.filterSessionsByStatus(
            allSessions = listOf(s1, s2, cancelled),
            filter = HistoryStatusFilter.INCOMPLETE,
        )
        assertEquals(1, onlyIncomplete.size)
        assertEquals(3L, onlyIncomplete.first().id)
    }
}
