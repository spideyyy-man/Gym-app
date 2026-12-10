package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.time.ClockProvider
import com.example.core.time.TrainingDate
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SetType
import com.example.data.local.TrainingDatabase
import com.example.data.local.WeightUnit
import com.example.data.repository.TrainingRepository
import com.example.domain.model.BackupRestoreResult
import com.example.domain.model.DayMuscleAssignmentSpec
import com.example.domain.model.DropSetStageInput
import com.example.domain.model.EquipmentPreference
import com.example.domain.model.ExperienceLevelPreference
import com.example.domain.model.StartWorkoutResult
import com.example.domain.model.TrainingFrequencyPreference
import com.example.domain.model.TrainingGoalPreference
import com.example.domain.usecase.MuscleRecoveryStatus
import com.example.domain.usecase.OverloadStatus
import com.example.domain.usecase.ProgressTimeRange
import com.example.domain.usecase.ProgressionActionBadge
import com.example.domain.usecase.ProgressiveOverloadAndHistoryCalculators
import com.example.domain.usecase.RoutineGenerator
import com.example.domain.usecase.TrainingDashboardCalculators
import com.example.feature.destinations.suggestDropWeight
import com.example.navigation.TrainingApp
import com.example.ui.theme.TrainingAppTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * TRAINING 3.0 — Comprehensive Product Evolution Acceptance Suite (Section 14).
 *
 * Verifies:
 * 1. Real SQLite Room v6 -> v7 non-destructive migration preserving all existing data.
 * 2. Skip-friendly adaptive RoutineGenerator (all-skipped conservative default vs tailored preferences).
 * 3. Flexible week-by-week Plans (isolated overrides, reset week to template, blank week).
 * 4. Dedicated workout logging with Warm-up/Drop Set/RPE, warmup exclusion from overload/PRs,
 *    cancelled session exclusion, and auditable post-completion set edits (`editedAtMillis`).
 * 5. Progress analytics: 3-session rising trend, coaching sentences, StrengthChartPoint source sessionId,
 *    Direct (1.0x) vs Indirect/Secondary (0.5x) muscle contribution model, Next Opportunity insight.
 * 6. Backup v6 atomic round-trip (body measurements + heightCm, setType, rpe, editedAtMillis,
 *    weeklyOverrides, profile preferences) with strict exclusion of password hashes/salts/recovery.
 * 7. End-to-end Compose UI flows across Onboarding, Home, Plans, Active Workout, and Progress.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Training30AcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class MutableClock(
        var currentDate: TrainingDate = TrainingDate(2026, 12, 7), // Monday
        var currentMillis: Long = 1_796_654_400_000L,
    ) : ClockProvider {
        override fun today(): TrainingDate = currentDate
        override fun currentHourOfDay(): Int = 9
        override fun currentTimeMillis(): Long = currentMillis
        override fun timeZoneId(): String = "UTC"
    }

    private fun waitForTag(tag: String, timeoutMs: Long = 8_000L) {
        composeRule.waitUntil(timeoutMillis = timeoutMs) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `Room MIGRATION_6_7 upgrades real SQLite v6 database without data loss and activates v7 fields`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_v6_to_v7_migration_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // 1. Construct a genuine SQLite v6 database matching TRAINING 2.2 schema
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            sqlite.execSQL(
                """
                CREATE TABLE user_profile (
                    id INTEGER NOT NULL PRIMARY KEY,
                    displayName TEXT NOT NULL,
                    preferredUnit TEXT NOT NULL,
                    hasUnreadNotifications INTEGER NOT NULL,
                    isSampleDataActive INTEGER NOT NULL,
                    email TEXT NOT NULL,
                    isLoggedIn INTEGER NOT NULL,
                    onboardingCompleted INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            sqlite.execSQL(
                """
                CREATE TABLE user_accounts (
                    email TEXT NOT NULL PRIMARY KEY,
                    displayName TEXT NOT NULL,
                    passwordHash TEXT NOT NULL,
                    passwordSalt TEXT NOT NULL,
                    createdAtMillis INTEGER NOT NULL,
                    recoveryHash TEXT NOT NULL,
                    recoverySalt TEXT NOT NULL
                )
                """.trimIndent(),
            )
            sqlite.execSQL(
                """
                CREATE TABLE workout_plans (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    description TEXT NOT NULL,
                    isActive INTEGER NOT NULL,
                    createdDateIso TEXT NOT NULL,
                    updatedAtMillis INTEGER NOT NULL,
                    isSampleData INTEGER NOT NULL,
                    isArchived INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            sqlite.execSQL(
                """
                CREATE TABLE workout_days (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    planId INTEGER NOT NULL,
                    dayOfWeek INTEGER NOT NULL,
                    title TEXT NOT NULL,
                    muscleGroupsCsv TEXT NOT NULL,
                    isRestDay INTEGER NOT NULL,
                    estimatedDurationMinutes INTEGER,
                    heroImageKey TEXT NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    FOREIGN KEY(planId) REFERENCES workout_plans(id) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            sqlite.execSQL("CREATE UNIQUE INDEX index_workout_days_planId_dayOfWeek ON workout_days (planId, dayOfWeek)")
            sqlite.execSQL(
                """
                CREATE TABLE planned_exercises (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    workoutDayId INTEGER NOT NULL,
                    name TEXT NOT NULL,
                    muscleGroup TEXT NOT NULL,
                    targetSets INTEGER NOT NULL,
                    targetReps INTEGER NOT NULL,
                    loadType TEXT NOT NULL,
                    defaultWeight REAL,
                    weightUnit TEXT NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    restSeconds INTEGER NOT NULL,
                    catalogExerciseId TEXT,
                    notes TEXT NOT NULL,
                    FOREIGN KEY(workoutDayId) REFERENCES workout_days(id) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            sqlite.execSQL("CREATE INDEX index_planned_exercises_workoutDayId ON planned_exercises (workoutDayId)")
            sqlite.execSQL(
                """
                CREATE TABLE workout_sessions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    sourcePlanId INTEGER,
                    sourceWorkoutDayId INTEGER,
                    scheduledDateIso TEXT NOT NULL,
                    snapshotTitle TEXT NOT NULL,
                    snapshotMuscleGroupsCsv TEXT NOT NULL,
                    snapshotHeroImageKey TEXT NOT NULL,
                    status TEXT NOT NULL,
                    startedAtMillis INTEGER NOT NULL,
                    completedAtMillis INTEGER,
                    durationSeconds INTEGER,
                    currentExerciseIndex INTEGER NOT NULL,
                    isSampleData INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            sqlite.execSQL("CREATE INDEX index_workout_sessions_scheduledDateIso ON workout_sessions (scheduledDateIso)")
            sqlite.execSQL("CREATE INDEX index_workout_sessions_status ON workout_sessions (status)")
            sqlite.execSQL(
                """
                CREATE TABLE session_exercise_snapshots (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    sessionId INTEGER NOT NULL,
                    sourcePlannedExerciseId INTEGER,
                    exerciseName TEXT NOT NULL,
                    muscleGroup TEXT NOT NULL,
                    targetSets INTEGER NOT NULL,
                    targetReps INTEGER NOT NULL,
                    loadType TEXT NOT NULL,
                    defaultWeight REAL,
                    weightUnit TEXT NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    restSeconds INTEGER NOT NULL,
                    catalogExerciseId TEXT,
                    isSkipped INTEGER NOT NULL,
                    FOREIGN KEY(sessionId) REFERENCES workout_sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            sqlite.execSQL("CREATE INDEX index_session_exercise_snapshots_sessionId ON session_exercise_snapshots (sessionId)")
            sqlite.execSQL(
                """
                CREATE TABLE completed_sets (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    sessionId INTEGER NOT NULL,
                    sessionExerciseId INTEGER NOT NULL,
                    setNumber INTEGER NOT NULL,
                    reps INTEGER NOT NULL,
                    weight REAL,
                    weightUnit TEXT NOT NULL,
                    loadType TEXT NOT NULL,
                    isPersonalRecord INTEGER NOT NULL,
                    completedAtMillis INTEGER NOT NULL,
                    setType TEXT NOT NULL DEFAULT 'WORKING',
                    rpe REAL,
                    FOREIGN KEY(sessionId) REFERENCES workout_sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(sessionExerciseId) REFERENCES session_exercise_snapshots(id) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            sqlite.execSQL("CREATE INDEX index_completed_sets_sessionId ON completed_sets (sessionId)")
            sqlite.execSQL("CREATE INDEX index_completed_sets_sessionExerciseId ON completed_sets (sessionExerciseId)")
            sqlite.execSQL(
                """
                CREATE TABLE custom_muscle_groups (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    parentGroup TEXT
                )
                """.trimIndent(),
            )
            sqlite.execSQL(
                """
                CREATE TABLE custom_exercises (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    primaryGroup TEXT NOT NULL,
                    secondaryGroupsCsv TEXT NOT NULL,
                    equipment TEXT NOT NULL,
                    movementType TEXT NOT NULL,
                    difficulty TEXT NOT NULL,
                    loadType TEXT NOT NULL,
                    defaultSets INTEGER NOT NULL,
                    defaultReps INTEGER NOT NULL,
                    defaultRestSeconds INTEGER NOT NULL,
                    defaultWeightKg REAL,
                    notes TEXT NOT NULL,
                    animationPose TEXT NOT NULL
                )
                """.trimIndent(),
            )
            sqlite.execSQL(
                """
                CREATE TABLE weekly_schedule_overrides (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    planId INTEGER NOT NULL,
                    weekStartIso TEXT NOT NULL,
                    dayOfWeek INTEGER NOT NULL,
                    title TEXT NOT NULL,
                    muscleGroupsCsv TEXT NOT NULL,
                    isRestDay INTEGER NOT NULL,
                    estimatedDurationMinutes INTEGER,
                    heroImageKey TEXT NOT NULL,
                    updatedAtMillis INTEGER NOT NULL,
                    FOREIGN KEY(planId) REFERENCES workout_plans(id) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            sqlite.execSQL("CREATE UNIQUE INDEX index_weekly_schedule_overrides_planId_weekStartIso_dayOfWeek ON weekly_schedule_overrides (planId, weekStartIso, dayOfWeek)")
            sqlite.execSQL("CREATE INDEX index_weekly_schedule_overrides_planId_weekStartIso ON weekly_schedule_overrides (planId, weekStartIso)")
            sqlite.execSQL(
                """
                CREATE TABLE weekly_override_exercises (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    overrideId INTEGER NOT NULL,
                    name TEXT NOT NULL,
                    muscleGroup TEXT NOT NULL,
                    targetSets INTEGER NOT NULL,
                    targetReps INTEGER NOT NULL,
                    loadType TEXT NOT NULL,
                    defaultWeight REAL,
                    weightUnit TEXT NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    restSeconds INTEGER NOT NULL,
                    catalogExerciseId TEXT,
                    notes TEXT NOT NULL,
                    FOREIGN KEY(overrideId) REFERENCES weekly_schedule_overrides(id) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            sqlite.execSQL("CREATE INDEX index_weekly_override_exercises_overrideId ON weekly_override_exercises (overrideId)")
            sqlite.execSQL(
                """
                CREATE TABLE body_measurements (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    recordedDateIso TEXT NOT NULL,
                    weightKg REAL,
                    bodyFatPercent REAL,
                    waistCm REAL,
                    chestCm REAL,
                    armsCm REAL,
                    notes TEXT NOT NULL,
                    recordedAtMillis INTEGER NOT NULL,
                    isSampleData INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            sqlite.execSQL("CREATE INDEX index_body_measurements_recordedDateIso ON body_measurements (recordedDateIso)")

            // Seed existing v6 data
            sqlite.execSQL("INSERT INTO user_profile VALUES (1, 'MAYA', 'KG', 0, 0, 'maya@local.app', 1, 1)")
            sqlite.execSQL("INSERT INTO body_measurements VALUES (1, '2026-12-01', 68.5, 18.0, 74.0, NULL, NULL, 'Morning', 1796000000000, 0)")
            sqlite.execSQL("INSERT INTO workout_plans VALUES (10, 'V6 BLOCK', 'Preserved', 1, '2026-11-15', 1000, 0, 0)")
            sqlite.execSQL("INSERT INTO workout_days VALUES (100, 10, 1, 'CHEST & BACK', 'CHEST,BACK', 0, 45, 'strength', 0)")
            sqlite.execSQL("INSERT INTO workout_sessions VALUES (500, 10, 100, '2026-12-01', 'CHEST & BACK', 'CHEST,BACK', 'strength', 'COMPLETED', 1000, 2000, 1000, 0, 0)")
            sqlite.execSQL("INSERT INTO session_exercise_snapshots VALUES (600, 500, NULL, 'Barbell Bench Press', 'CHEST', 3, 8, 'EXTERNAL_WEIGHT', 60.0, 'KG', 0, 90, 'ex_barbell_bench', 0)")
            sqlite.execSQL("INSERT INTO completed_sets VALUES (700, 500, 600, 1, 8, 60.0, 'KG', 'EXTERNAL_WEIGHT', 0, 1500, 'WORKING', 8.0)")
            sqlite.version = 6
        } finally {
            sqlite.close()
        }

        val migratedDb = Room.databaseBuilder(context, TrainingDatabase::class.java, dbName)
            .addMigrations(TrainingDatabase.MIGRATION_6_7)
            .allowMainThreadQueries()
            .build()
        try {
            val clock = MutableClock()
            val repo = TrainingRepository(dao = migratedDb.trainingDao(), clock = clock)
            val data = repo.dashboardDataFlow.first()
            val measurements = repo.observeBodyMeasurements().first()

            assertEquals("MAYA", data.userProfile.displayName)
            assertEquals("", data.userProfile.trainingGoal)
            assertEquals(1, measurements.size)
            assertEquals(68.5, measurements.first().weightKg!!, 0.01)
            assertNull(measurements.first().heightCm)

            // Verify new v7 columns work: log heightCm + post-completion auditable set edit
            repo.logBodyMeasurement(
                recordedDate = clock.today(),
                weightKg = 68.2,
                heightCm = 172.0,
                bodyFatPercent = null,
                waistCm = null,
                chestCm = null,
                armsCm = null,
            )
            repo.updateCompletedSet(setId = 700L, reps = 9, weight = 62.5, weightUnit = WeightUnit.KG, isPersonalRecord = false)

            val updatedMeasurements = repo.observeBodyMeasurements().first()
            assertEquals(2, updatedMeasurements.size)
            assertEquals(172.0, updatedMeasurements.first().heightCm!!, 0.01)

            val updatedSession = repo.observeSessionRecord(500L).first()!!
            val editedSet = updatedSession.exerciseSnapshots.first().completedSets.first()
            assertEquals(9, editedSet.reps)
            assertNotNull("Editing a COMPLETED session set must stamp editedAtMillis", editedSet.editedAtMillis)
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `RoutineGenerator produces safe conservative default when all optional fields skipped and adapts when preferences provided`() {
        val skipped = RoutineGenerator.generate(
            frequency = null,
            goal = null,
            experience = null,
            equipment = null,
        )
        assertTrue(skipped.isConservativeDefault)
        assertEquals(7, skipped.days.size)
        val skippedTrainingDays = skipped.days.filterNot { it.isRestDay }
        assertEquals("Conservative default must be 3 balanced training days", 3, skippedTrainingDays.size)
        assertTrue(skippedTrainingDays.all { it.muscleGroups.isNotEmpty() && it.suggestedExercises.isNotEmpty() })

        val tailored = RoutineGenerator.generate(
            frequency = TrainingFrequencyPreference.DAYS_5,
            goal = TrainingGoalPreference.STRENGTH,
            experience = ExperienceLevelPreference.ADVANCED,
            equipment = EquipmentPreference.HOME_BODYWEIGHT,
        )
        assertFalse(tailored.isConservativeDefault)
        assertEquals(7, tailored.days.size)
        val tailoredTrainingDays = tailored.days.filterNot { it.isRestDay }
        assertEquals(5, tailoredTrainingDays.size)
        // Verify strictly anatomical muscle groups (no Push/Pull/Upper/Lower tokens)
        val forbidden = setOf("PUSH", "PULL", "UPPER", "LOWER", "RECOVERY")
        tailoredTrainingDays.forEach { day ->
            assertTrue(day.muscleGroups.none { it.uppercase() in forbidden })
            assertTrue(day.suggestedExercises.isNotEmpty())
        }
    }

    @Test
    fun `TRAINING 3_0 Core Loop - Weekly Reset & Blank Week, Warmup Isolation, 3-Session Rising Trend, Direct vs Indirect 0_5x, Backup v6 Round-Trip`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val week1Mon = TrainingDate(2026, 11, 23)
        val week2Mon = TrainingDate(2026, 11, 30)
        val week3Mon = TrainingDate(2026, 12, 7)
        val clock = MutableClock(currentDate = week1Mon, currentMillis = 1_795_444_800_000L)
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)

        try {
            repo.initializeIfNeeded()

            // 1. Complete skip-friendly onboarding with optional height/bodyweight & generated routine
            val generated = RoutineGenerator.generate(
                frequency = TrainingFrequencyPreference.DAYS_3,
                goal = TrainingGoalPreference.HYPERTROPHY,
                experience = ExperienceLevelPreference.INTERMEDIATE,
                equipment = EquipmentPreference.FULL_GYM,
            )
            repo.completeOnboarding(
                displayName = "DEV",
                preferredUnit = WeightUnit.KG,
                selectedTemplate = null,
                buildFromScratch = false,
                heightCm = 178.0,
                bodyWeightKg = 76.5,
                trainingFrequency = TrainingFrequencyPreference.DAYS_3.name,
                trainingGoal = TrainingGoalPreference.HYPERTROPHY.name,
                experienceLevel = ExperienceLevelPreference.INTERMEDIATE.name,
                equipmentPreference = EquipmentPreference.FULL_GYM.name,
                generatedRoutine = generated,
            )

            val afterOnboarding = repo.dashboardDataFlow.first()
            assertEquals("DEV", afterOnboarding.userProfile.displayName)
            assertEquals(TrainingGoalPreference.HYPERTROPHY.name, afterOnboarding.userProfile.trainingGoal)
            val initialMeasurements = repo.observeBodyMeasurements().first()
            assertEquals(1, initialMeasurements.size)
            assertEquals(178.0, initialMeasurements.first().heightCm!!, 0.01)
            assertEquals(76.5, initialMeasurements.first().weightKg!!, 0.01)

            val planId = afterOnboarding.activePlan!!.id

            // 2. Test Week-Specific Isolation, Reset to Template, and Blank Week
            repo.saveWeekDayOverride(
                planId = planId,
                weekStart = week2Mon,
                dayOfWeek = 1,
                title = "ARMS SPECIALIZATION",
                muscleGroups = listOf("BICEPS", "TRICEPS"),
                isRestDay = false,
            )
            val w2Custom = TrainingDashboardCalculators.resolveEffectiveDay(
                repo.dashboardDataFlow.first().activePlan,
                week2Mon,
                repo.dashboardDataFlow.first().weeklyOverrides,
            )!!
            assertEquals(listOf("BICEPS", "TRICEPS"), w2Custom.muscleGroups)

            // Reset Week 2 back to template
            repo.resetWeekFromTemplate(planId, week2Mon)
            val w2AfterReset = TrainingDashboardCalculators.resolveEffectiveDay(
                repo.dashboardDataFlow.first().activePlan,
                week2Mon,
                repo.dashboardDataFlow.first().weeklyOverrides,
            )!!
            assertEquals(afterOnboarding.activePlan.days.first { it.dayOfWeek == 1 }.muscleGroups, w2AfterReset.muscleGroups)

            // Blank Week 2 -> all 7 days become Rest/unassigned without touching Template or Week 1
            repo.clearWeekToBlank(planId, week2Mon)
            val dataAfterBlank = repo.dashboardDataFlow.first()
            val w2BlankDays = (0..6).map { offset ->
                TrainingDashboardCalculators.resolveEffectiveDay(dataAfterBlank.activePlan, week2Mon.plusDays(offset), dataAfterBlank.weeklyOverrides)!!
            }
            assertTrue("All 7 days of blank week must be Rest with empty muscles", w2BlankDays.all { it.isRestDay && it.muscleGroups.isEmpty() })
            val templateMonStillIntact = dataAfterBlank.activePlan!!.days.first { it.dayOfWeek == 1 }
            assertFalse("Template Monday must remain untouched after blanking Week 2", templateMonStillIntact.isRestDay)

            // 3. Log 3 consecutive completed workouts with Barbell Bench Press rising each week
            //    PLUS a Warm-up set (must NOT distort PR/working sets) AND a cancelled session (must be excluded)
            val sessionsLogged = mutableListOf<Long>()
            val weeklyLoads = listOf(
                Triple(week1Mon, 60.0, 8),
                Triple(week2Mon, 62.5, 8),
                Triple(week3Mon, 65.0, 9),
            )
            weeklyLoads.forEachIndexed { idx, (date, weight, reps) ->
                clock.currentDate = date
                clock.currentMillis = 1_795_444_800_000L + idx * 7 * 86_400_000L
                val sid = (repo.startEmptyWorkout(title = "BENCH SESSION ${idx + 1}", scheduledDate = date) as StartWorkoutResult.OpenSession).sessionId
                sessionsLogged.add(sid)
                val snapId = repo.addExerciseToActiveSession(
                    sessionId = sid,
                    name = "Barbell Bench Press",
                    muscleGroup = "CHEST",
                    targetSets = 3,
                    targetReps = 8,
                    loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                    defaultWeight = weight,
                    weightUnit = WeightUnit.KG,
                    catalogExerciseId = "ex_barbell_bench",
                )
                // Log a warm-up set first (should NOT be counted as working set or PR!)
                repo.logSet(
                    sessionId = sid,
                    sessionExerciseId = snapId,
                    reps = 12,
                    weight = 30.0,
                    weightUnit = WeightUnit.KG,
                    loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                    setType = SetType.WARMUP,
                )
                // Log working set with RPE
                repo.logSet(
                    sessionId = sid,
                    sessionExerciseId = snapId,
                    reps = reps,
                    weight = weight,
                    weightUnit = WeightUnit.KG,
                    loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                    setType = SetType.WORKING,
                    rpe = 8.5,
                    markAsPr = idx == 2,
                )
                clock.currentMillis += 2_400_000L
                repo.completeSession(sid)
            }

            // Log a CANCELLED session with a bogus 200 KG lift — MUST be ignored by PRs, chart & overload!
            clock.currentMillis += 3_600_000L
            val cancelledSid = (repo.startEmptyWorkout(title = "ABORTED SESSION", scheduledDate = week3Mon) as StartWorkoutResult.OpenSession).sessionId
            val cancelledSnap = repo.addExerciseToActiveSession(
                sessionId = cancelledSid,
                name = "Barbell Bench Press",
                muscleGroup = "CHEST",
                targetSets = 1,
                targetReps = 5,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 200.0,
                weightUnit = WeightUnit.KG,
                catalogExerciseId = "ex_barbell_bench",
            )
            repo.logSet(cancelledSid, cancelledSnap, reps = 5, weight = 200.0, weightUnit = WeightUnit.KG, loadType = ExerciseLoadType.EXTERNAL_WEIGHT)
            repo.cancelSession(cancelledSid)

            // 4. Verify Progress Analytics (3-session rising trend, source sessionId, Direct vs Indirect 0.5x, Next Opportunity)
            val allSessions = repo.dashboardDataFlow.first().allSessions
            val overload = ProgressiveOverloadAndHistoryCalculators.calculateProgressiveOverload(allSessions, WeightUnit.KG)
            val benchOverload = overload.items.first { it.exerciseName == "Barbell Bench Press" }
            assertEquals(OverloadStatus.PROGRESSED, benchOverload.status)
            assertTrue("3 consecutively rising sessions must set threeSessionRisingTrend = true", benchOverload.threeSessionRisingTrend)
            assertTrue("Coaching sentence must reflect 3-session upward trend", benchOverload.coachingFeedback.contains("3 sessions trending up"))
            assertEquals("Cancelled 200 KG session must NEVER appear as latest", "65 KG × 9", benchOverload.latestSummary)

            val chartSeries = ProgressiveOverloadAndHistoryCalculators.buildStrengthProgressionSeries(allSessions, WeightUnit.KG)
            val benchPoints = chartSeries["Barbell Bench Press"]!!
            assertEquals(3, benchPoints.size)
            assertEquals(sessionsLogged[0], benchPoints[0].sessionId)
            assertEquals(sessionsLogged[2], benchPoints[2].sessionId)

            val muscleReport = ProgressiveOverloadAndHistoryCalculators.calculateMuscleGroupProgression(
                allSessions = allSessions,
                range = ProgressTimeRange.ALL_TIME,
                today = week3Mon,
            )
            val chestDirect = muscleReport.trainedMuscles.first { it.muscleGroup == "CHEST" }
            assertEquals("Warm-up sets must be excluded: 3 working sets across 3 sessions", 3, chestDirect.directSets)
            assertTrue(
                "Bench press secondary synergists (SHOULDERS / ARMS) must receive 0.5x indirect credit",
                muscleReport.indirectOnlyCredits.any { (it.muscleGroup == "ARMS" || it.muscleGroup == "SHOULDERS") && it.indirectWeightedSets == 1.5 },
            )
            assertTrue(muscleReport.weightingDisclosure.contains("0.5×"))

            val opportunity = ProgressiveOverloadAndHistoryCalculators.buildNextOpportunityInsight(overload, muscleReport, WeightUnit.KG)
            assertTrue(opportunity.isNotBlank())

            // 5. Verify post-completion auditable set edit stamps editedAtMillis
            val latestCompleted = repo.observeSessionRecord(sessionsLogged.last()).first()!!
            val workingSet = latestCompleted.exerciseSnapshots.first().completedSets.first { it.setType == SetType.WORKING }
            assertNull("Unedited set must have null editedAtMillis", workingSet.editedAtMillis)
            repo.updateCompletedSet(workingSet.id, reps = 10, weight = 65.0, weightUnit = WeightUnit.KG, isPersonalRecord = true)
            val afterEdit = repo.observeSessionRecord(sessionsLogged.last()).first()!!
            val editedWorkingSet = afterEdit.exerciseSnapshots.first().completedSets.first { it.id == workingSet.id }
            assertNotNull("Edited completed set must record editedAtMillis", editedWorkingSet.editedAtMillis)

            // 6. Verify Backup v6 Export & Atomic Restore (includes bodyMeasurements + heightCm + setType + rpe + editedAtMillis, excludes secrets!)
            val backupJson = repo.exportLocalBackupJson()
            assertTrue(backupJson.contains("\"schemaVersion\": 6"))
            assertTrue(backupJson.contains("bodyMeasurements"))
            assertTrue(backupJson.contains("\"heightCm\": 178"))
            assertTrue(backupJson.contains("\"editedAtMillis\""))
            assertTrue(backupJson.contains("\"setType\": \"WARMUP\""))
            assertFalse("Backup MUST NEVER export passwordHash", backupJson.contains("passwordHash"))
            assertFalse("Backup MUST NEVER export passwordSalt", backupJson.contains("passwordSalt"))
            assertFalse("Backup MUST NEVER export recoveryHash", backupJson.contains("recoveryHash"))

            // Wipe & restore into clean state
            repo.clearAllData()
            assertEquals(0, repo.observeBodyMeasurements().first().size)
            val restoreResult = repo.importLocalBackupJson(backupJson)
            assertTrue(restoreResult is BackupRestoreResult.Success)
            val success = restoreResult as BackupRestoreResult.Success
            assertEquals(1, success.bodyMeasurementsRestored)

            val restoredMeasurements = repo.observeBodyMeasurements().first()
            assertEquals(1, restoredMeasurements.size)
            assertEquals(178.0, restoredMeasurements.first().heightCm!!, 0.01)
            val restoredProfile = repo.dashboardDataFlow.first().userProfile
            assertEquals(TrainingGoalPreference.HYPERTROPHY.name, restoredProfile.trainingGoal)
        } finally {
            db.close()
        }
    }

    @Test
    fun `TRAINING 3_0 UI - Skip-friendly Onboarding, Plans Reset & Blank controls, Progress Next Opportunity & Open Source Workout`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = MutableClock()
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)
        runBlocking { repo.resetSampleData() }

        try {
            composeRule.setContent {
                TrainingAppTheme(forceReducedMotion = true) {
                    TrainingApp(repository = repo, clock = clock)
                }
            }

            // 1. Verify Progress screen renders Next Opportunity, Muscle Disclosure, and Open Source Workout button on chart
            waitForTag("nav_tab_progress")
            composeRule.onNodeWithTag("nav_tab_progress").performClick()
            waitForTag("progress_destination_screen")
            composeRule.onNodeWithTag("progress_list")
                .performScrollToNode(hasTestTag("progress_verdict_card"))
            composeRule.onNodeWithTag("progress_next_opportunity_card").assertExists()

            composeRule.onNodeWithTag("progress_list")
                .performScrollToNode(hasTestTag("progress_strength_chart_section"))
            composeRule.onNodeWithTag("progress_chart_open_workout_button").performScrollTo().performClick()
            waitForTag("session_detail_screen")
            composeRule.onNodeWithTag("session_detail_back_button").performClick()
            waitForTag("progress_destination_screen")

            // 2. Navigate to Plans screen -> expand WEEK options drawer to verify Reset Template & Blank Week utilities
            composeRule.onNodeWithTag("nav_tab_plans").performClick()
            waitForTag("plans_destination_screen")
            composeRule.onNodeWithTag("plans_week_options_toggle").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("plans_reset_week_template_button").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("plans_blank_week_button").performScrollTo().assertIsDisplayed()

            // 3. Navigate to Active Workout via Log Hub -> start workout & verify Rest Timer Pause/Resume when logging a set
            composeRule.onNodeWithTag("nav_tab_log").performClick()
            waitForTag("workout_log_hub_screen")
            composeRule.onNodeWithTag("workout_log_hub_list")
                .performScrollToNode(hasTestTag("log_hub_start_workout_button"))
            composeRule.onNodeWithTag("log_hub_start_workout_button").performClick()
            waitForTag("active_workout_screen")
            waitForTag("log_set_button_0")
            composeRule.onNodeWithTag("log_set_button_0").performScrollTo().performClick()
            composeRule.waitForIdle()
            waitForTag("rest_timer_pause_resume")
            composeRule.onNodeWithTag("rest_timer_pause_resume").assertIsDisplayed()
        } finally {
            db.close()
        }
    }

    @Test
    fun `Quick Plan Creation - autoFillExercises populates custom schedules and 1-tap autoFillExercisesForDay fills empty days`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val week1Mon = TrainingDate(2026, 12, 7)
        val clock = MutableClock(currentDate = week1Mon)
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)

        try {
            repo.initializeIfNeeded()

            // 1. Custom muscle schedule with autoFillExercises = true populates exercises on training days & skips Rest days
            val specs = listOf(
                DayMuscleAssignmentSpec(dayOfWeek = 1, muscleGroups = listOf("CHEST", "TRICEPS"), isRestDay = false),
                DayMuscleAssignmentSpec(dayOfWeek = 2, muscleGroups = listOf("BACK", "BICEPS"), isRestDay = false),
                DayMuscleAssignmentSpec(dayOfWeek = 3, muscleGroups = emptyList(), isRestDay = true),
                DayMuscleAssignmentSpec(dayOfWeek = 4, muscleGroups = listOf("LEGS"), isRestDay = false),
                DayMuscleAssignmentSpec(dayOfWeek = 5, muscleGroups = listOf("SHOULDERS", "CORE"), isRestDay = false),
                DayMuscleAssignmentSpec(dayOfWeek = 6, muscleGroups = emptyList(), isRestDay = true),
                DayMuscleAssignmentSpec(dayOfWeek = 7, muscleGroups = emptyList(), isRestDay = true),
            )
            repo.createMuscleSchedulePlan(
                planName = "MY 4-DAY SPLIT",
                description = "Auto-filled",
                daySpecs = specs,
                autoFillExercises = true,
            )
            val autoPlan = repo.dashboardDataFlow.first().activePlan!!
            assertEquals("MY 4-DAY SPLIT", autoPlan.name)
            val trainingDays = autoPlan.days.filterNot { it.isRestDay }
            val restDays = autoPlan.days.filter { it.isRestDay }
            assertEquals(4, trainingDays.size)
            assertTrue("Every training day must be auto-filled with exercises", trainingDays.all { it.exercises.isNotEmpty() })
            assertTrue("Rest days must remain empty", restDays.all { it.exercises.isEmpty() })

            // 2. Custom schedule with autoFillExercises = false -> then 1-tap autoFillExercisesForDay in template + week override modes
            repo.createMuscleSchedulePlan(
                planName = "MANUAL THEN AUTOFILL",
                description = "Starts with muscles only",
                daySpecs = specs,
                autoFillExercises = false,
            )
            val emptyPlan = repo.dashboardDataFlow.first().activePlan!!
            val monTemplate = emptyPlan.days.first { it.dayOfWeek == 1 }
            assertTrue("Should start empty when autoFillExercises = false", monTemplate.exercises.isEmpty())

            // Template mode auto-fill
            val addedTemplate = repo.autoFillExercisesForDay(
                planId = emptyPlan.id,
                day = monTemplate,
                weekStart = week1Mon,
                isSpecificWeek = false,
                preferredUnit = WeightUnit.KG,
            )
            assertTrue("Template auto-fill should add matched exercises", addedTemplate > 0)
            val updatedMonTemplate = repo.dashboardDataFlow.first().activePlan!!.days.first { it.dayOfWeek == 1 }
            assertEquals(addedTemplate, updatedMonTemplate.exercises.size)

            // Specific week override mode auto-fill on Tuesday (leaves template Tuesday untouched)
            val tueTemplate = repo.dashboardDataFlow.first().activePlan!!.days.first { it.dayOfWeek == 2 }
            val addedWeek = repo.autoFillExercisesForDay(
                planId = emptyPlan.id,
                day = tueTemplate,
                weekStart = week1Mon,
                isSpecificWeek = true,
                preferredUnit = WeightUnit.KG,
            )
            assertTrue("Week override auto-fill should add matched exercises", addedWeek > 0)
            val afterWeekFill = repo.dashboardDataFlow.first()
            val effectiveTue = TrainingDashboardCalculators.resolveEffectiveDay(
                afterWeekFill.activePlan,
                week1Mon.plusDays(1),
                afterWeekFill.weeklyOverrides,
            )!!
            assertEquals(addedWeek, effectiveTue.exercises.size)
            assertTrue(
                "Template Tuesday must remain untouched when auto-filling a specific week",
                afterWeekFill.activePlan!!.days.first { it.dayOfWeek == 2 }.exercises.isEmpty(),
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun `Quick Plan Builder UI - 10-second Auto-Build creates and activates 5-day Strength plan with exercises ready`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = MutableClock()
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)
        runBlocking { repo.resetSampleData() }

        var mountUi by mutableStateOf(true)
        try {
            composeRule.setContent {
                if (mountUi) {
                    TrainingAppTheme(forceReducedMotion = true) {
                        TrainingApp(repository = repo, clock = clock)
                    }
                }
            }

            waitForTag("nav_tab_plans")
            composeRule.onNodeWithTag("nav_tab_plans").performClick()
            waitForTag("plans_new_plan_button")
            composeRule.onNodeWithTag("plans_new_plan_button").performClick()

            waitForTag("quick_plan_builder_sheet")
            composeRule.onNodeWithTag("quick_plan_days_5").performClick()
            composeRule.onNodeWithTag("quick_plan_goal_strength").performClick()
            composeRule.onNodeWithTag("modal_confirm_create_plan_button").performClick()

            composeRule.waitUntil(timeoutMillis = 8_000L) {
                composeRule.onAllNodesWithTag("quick_plan_builder_sheet").fetchSemanticsNodes().isEmpty()
            }

            val newPlan = runBlocking { repo.dashboardDataFlow.first().activePlan!! }
            val trainingDays = newPlan.days.filterNot { it.isRestDay }
            assertEquals("Auto-Build 5-day plan must activate with 5 training days", 5, trainingDays.size)
            assertTrue(
                "Every training day created via Quick Plan Builder must have matched exercises ready",
                trainingDays.all { it.exercises.isNotEmpty() },
            )
        } finally {
            mountUi = false
            composeRule.waitForIdle()
            db.close()
        }
    }

    @Test
    fun `Dynamic System - Session-to-Plan Evolution on Finish, Missed Catch-Up, and Isolated Week Swap`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val monday = TrainingDate(2026, 12, 7) // Monday
        val wednesday = TrainingDate(2026, 12, 9) // Wednesday
        val clock = MutableClock(currentDate = monday)
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)

        try {
            repo.initializeIfNeeded()
            repo.createStandardAthleticPlan(
                planName = "DYNAMIC TEST SPLIT",
                description = "Tests live evolution & flexible rotation",
                template = TrainingRepository.PlanTemplate.ATHLETIC_5,
                createdDate = monday,
            )
            val initialPlan = repo.dashboardDataFlow.first().activePlan!!
            val monDay = initialPlan.days.first { it.dayOfWeek == 1 }
            val wedDay = initialPlan.days.first { it.dayOfWeek == 3 }
            val originalFirstEx = monDay.exercises.first()

            // 1. Start Monday workout -> swap first exercise + add an extra exercise -> log set -> finish
            val started = repo.startWorkoutForDay(monDay.id, scheduledDate = monday) as StartWorkoutResult.OpenSession
            val liveSession = repo.observeSessionRecord(started.sessionId).first()!!
            val firstSnap = liveSession.exerciseSnapshots.first()

            repo.replaceSessionExercise(
                snapshotId = firstSnap.id,
                newName = "Incline Dumbbell Press",
                newMuscleGroup = "CHEST",
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 32.5,
                weightUnit = WeightUnit.KG,
                restSeconds = 90,
                catalogExerciseId = "ex_incline_db_press",
            )
            val addedSnapId = repo.addExerciseToActiveSession(
                sessionId = started.sessionId,
                name = "Cable Fly",
                muscleGroup = "CHEST",
                targetSets = 3,
                targetReps = 12,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 15.0,
                weightUnit = WeightUnit.KG,
                catalogExerciseId = "ex_cable_fly",
            )
            repo.logSet(
                sessionId = started.sessionId,
                sessionExerciseId = firstSnap.id,
                reps = 10,
                weight = 35.0,
                weightUnit = WeightUnit.KG,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            )
            repo.logSet(
                sessionId = started.sessionId,
                sessionExerciseId = addedSnapId,
                reps = 12,
                weight = 17.5,
                weightUnit = WeightUnit.KG,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            )
            repo.completeSession(started.sessionId)

            // Verify divergence detection accurately identifies 1 swapped + 1 added
            val preview = repo.detectSessionPlanDivergence(started.sessionId)
            assertNotNull("Swapped + added exercises must produce a SessionPlanSyncPreview", preview)
            assertEquals(1, preview!!.replacedCount)
            assertEquals(1, preview.addedCount)
            assertTrue(preview.summaryLine.contains("1 swapped"))
            assertTrue(preview.summaryLine.contains("1 added"))

            // Before syncing, base template must still hold the original exercise
            val beforeSyncMon = repo.dashboardDataFlow.first().activePlan!!.days.first { it.dayOfWeek == 1 }
            assertEquals(originalFirstEx.name, beforeSyncMon.exercises.first().name)

            // Sync completed session back to plan template
            assertTrue(repo.syncCompletedSessionToPlan(started.sessionId))
            val afterSyncMon = repo.dashboardDataFlow.first().activePlan!!.days.first { it.dayOfWeek == 1 }
            assertEquals("Incline Dumbbell Press", afterSyncMon.exercises.first().name)
            assertEquals(35.0, afterSyncMon.exercises.first().defaultWeight!!, 0.01)
            assertTrue(
                "Newly added exercise must be persisted to the evolved plan day",
                afterSyncMon.exercises.any { it.name == "Cable Fly" && it.defaultWeight == 17.5 },
            )

            // 2. Move clock to Wednesday (Tuesday was missed) -> verify findMissedWorkoutsInCurrentWeek surfaces Tuesday
            clock.currentDate = wednesday
            val midWeekData = repo.dashboardDataFlow.first()
            val missedBeforeCatchUp = TrainingDashboardCalculators.findMissedWorkoutsInCurrentWeek(
                today = wednesday,
                plan = midWeekData.activePlan,
                sessions = midWeekData.allSessions,
                weeklyOverrides = midWeekData.weeklyOverrides,
            )
            assertTrue(
                "Tuesday (dayOfWeek=2) should appear as a missed workout on Wednesday",
                missedBeforeCatchUp.any { it.first.dayOfWeek == 2 },
            )

            // 3. Test isolated week-day swap: swap Wednesday (3) with Tuesday (2) for THIS WEEK ONLY
            val originalTueTitle = midWeekData.activePlan!!.days.first { it.dayOfWeek == 2 }.title
            val originalWedTitle = wedDay.title
            assertTrue(repo.swapWeekDays(initialPlan.id, monday, dayOfWeekA = 3, dayOfWeekB = 2))
            val afterSwapData = repo.dashboardDataFlow.first()
            val effectiveWedAfterSwap = TrainingDashboardCalculators.resolveEffectiveDay(
                afterSwapData.activePlan,
                wednesday,
                afterSwapData.weeklyOverrides,
            )!!
            assertEquals("Wednesday this week should now hold Tuesday's workout", originalTueTitle, effectiveWedAfterSwap.title)
            assertEquals(
                "Reusable base template for Wednesday MUST remain completely untouched",
                originalWedTitle,
                afterSwapData.activePlan!!.days.first { it.dayOfWeek == 3 }.title,
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun `Flexible Rotation UI - Log Hub lets user tap another workout day and swap it into today`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = MutableClock(currentDate = TrainingDate(2026, 12, 7)) // Monday
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)
        runBlocking { repo.resetSampleData() }

        var mountUi by mutableStateOf(true)
        try {
            val initialPlan = runBlocking { repo.dashboardDataFlow.first().activePlan!! }
            val tuesdayDay = initialPlan.days.first { it.dayOfWeek == 2 }
            val originalMondayTitle = initialPlan.days.first { it.dayOfWeek == 1 }.title

            composeRule.setContent {
                if (mountUi) {
                    TrainingAppTheme(forceReducedMotion = true) {
                        TrainingApp(repository = repo, clock = clock)
                    }
                }
            }

            waitForTag("nav_tab_log")
            composeRule.onNodeWithTag("nav_tab_log").performClick()
            waitForTag("workout_log_hub_screen")
            composeRule.onNodeWithTag("workout_log_hub_list")
                .performScrollToNode(hasTestTag("log_hub_flexible_rotation_section"))

            composeRule.onNodeWithTag("log_hub_switch_day_${tuesdayDay.dayOfWeek}").performClick()
            waitForTag("log_hub_switch_day_dialog")
            composeRule.onNodeWithTag("log_hub_swap_day_with_today").performClick()

            composeRule.waitUntil(timeoutMillis = 8_000L) {
                composeRule.onAllNodesWithTag("log_hub_switch_day_dialog").fetchSemanticsNodes().isEmpty() &&
                    runBlocking {
                        val snap = repo.dashboardDataFlow.first()
                        TrainingDashboardCalculators.resolveEffectiveDay(
                            snap.activePlan,
                            clock.today(),
                            snap.weeklyOverrides,
                        )?.title == tuesdayDay.title
                    }
            }
            composeRule.waitForIdle()

            val afterSwap = runBlocking { repo.dashboardDataFlow.first() }
            val effectiveToday = TrainingDashboardCalculators.resolveEffectiveDay(
                afterSwap.activePlan,
                clock.today(),
                afterSwap.weeklyOverrides,
            )!!
            assertEquals(tuesdayDay.title, effectiveToday.title)
            assertEquals(
                "Template Monday must remain unchanged after single-week swap",
                originalMondayTitle,
                afterSwap.activePlan!!.days.first { it.dayOfWeek == 1 }.title,
            )
            composeRule.waitForIdle()
        } finally {
            mountUi = false
            composeRule.waitForIdle()
            db.close()
        }
    }

    @Test
    fun `Auto-Progression Target Engine and Muscle Freshness Recovery Map compute accurate sports-science guidance`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val monday = TrainingDate(2026, 12, 7)
        val clock = MutableClock(currentDate = monday)
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)

        try {
            repo.initializeIfNeeded()

            // Log 3 working sets of Barbell Bench Press @ 60 KG × 8 (RPE 7.5) + 1 warm-up set @ 30 KG
            val sid = (repo.startEmptyWorkout(title = "CHEST DAY", scheduledDate = monday) as StartWorkoutResult.OpenSession).sessionId
            val snapId = repo.addExerciseToActiveSession(
                sessionId = sid,
                name = "Barbell Bench Press",
                muscleGroup = "CHEST",
                targetSets = 3,
                targetReps = 8,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 60.0,
                weightUnit = WeightUnit.KG,
                catalogExerciseId = "ex_barbell_bench",
            )
            repo.logSet(sid, snapId, reps = 12, weight = 30.0, weightUnit = WeightUnit.KG, loadType = ExerciseLoadType.EXTERNAL_WEIGHT, setType = SetType.WARMUP)
            repeat(3) {
                repo.logSet(sid, snapId, reps = 8, weight = 60.0, weightUnit = WeightUnit.KG, loadType = ExerciseLoadType.EXTERNAL_WEIGHT, setType = SetType.WORKING, rpe = 7.5)
            }
            // Add 4 more working sets of Incline Dumbbell Press so acute chest fatigue is significant
            val snap2 = repo.addExerciseToActiveSession(
                sessionId = sid,
                name = "Incline Dumbbell Press",
                muscleGroup = "CHEST",
                targetSets = 4,
                targetReps = 10,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 24.0,
                weightUnit = WeightUnit.KG,
                catalogExerciseId = "ex_incline_db_press",
            )
            repeat(4) {
                repo.logSet(sid, snap2, reps = 8, weight = 24.0, weightUnit = WeightUnit.KG, loadType = ExerciseLoadType.EXTERNAL_WEIGHT, setType = SetType.WORKING, rpe = 9.5)
            }
            repo.completeSession(sid)

            val allSessions = repo.dashboardDataFlow.first().allSessions

            // 1. Auto-Progression Target: Bench hit 3×8 @ RPE 7.5 -> ADD_WEIGHT (+2.5 KG = 62.5 KG × 8)
            val benchTarget = ProgressiveOverloadAndHistoryCalculators.calculateNextProgressionTarget(
                exerciseName = "Barbell Bench Press",
                targetSets = 3,
                targetReps = 8,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                preferredUnit = WeightUnit.KG,
                priorCompletedSessions = allSessions,
            )
            assertNotNull(benchTarget)
            assertEquals(ProgressionActionBadge.ADD_WEIGHT, benchTarget!!.badge)
            assertEquals(62.5, benchTarget.suggestedWeight!!, 0.01)
            assertEquals(8, benchTarget.suggestedReps)

            // 2. Auto-Progression Target: Incline DB hit RPE 9.5 -> CONSOLIDATE (hold 24 KG × 8)
            val inclineTarget = ProgressiveOverloadAndHistoryCalculators.calculateNextProgressionTarget(
                exerciseName = "Incline Dumbbell Press",
                targetSets = 4,
                targetReps = 10,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                preferredUnit = WeightUnit.KG,
                priorCompletedSessions = allSessions,
            )
            assertNotNull(inclineTarget)
            assertEquals(ProgressionActionBadge.CONSOLIDATE, inclineTarget!!.badge)
            assertEquals(24.0, inclineTarget.suggestedWeight!!, 0.01)

            // 3. Muscle Freshness on same day: CHEST fatigued (< 55%), LEGS 100% FRESH, ARMS/SHOULDERS partially taxed via 0.5x synergist
            val freshnessToday = ProgressiveOverloadAndHistoryCalculators.calculateMuscleFreshness(allSessions, monday)
            val chestToday = freshnessToday.items.first { it.muscleGroup == "CHEST" }
            val legsToday = freshnessToday.items.first { it.muscleGroup == "LEGS" }
            assertEquals(MuscleRecoveryStatus.FATIGUED, chestToday.status)
            assertEquals("TODAY", chestToday.lastTrainedLabel)
            assertEquals(100, legsToday.freshnessPercent)
            assertEquals(MuscleRecoveryStatus.FRESH, legsToday.status)

            // 4. Muscle Freshness 4 days later -> CHEST fully recovered to 100% FRESH
            val freshnessFriday = ProgressiveOverloadAndHistoryCalculators.calculateMuscleFreshness(allSessions, monday.plusDays(4))
            val chestFriday = freshnessFriday.items.first { it.muscleGroup == "CHEST" }
            assertEquals(100, chestFriday.freshnessPercent)
            assertEquals(MuscleRecoveryStatus.FRESH, chestFriday.status)
        } finally {
            db.close()
        }
    }

    @Test
    fun `Muscle Freshness Map and Auto-Progression Target Banner render and apply cleanly in UI`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = MutableClock(currentDate = TrainingDate(2026, 12, 7))
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)
        runBlocking {
            repo.resetSampleData()
            // Ensure Monday's first exercise has a prior completed session so Auto-Progression Target is deterministic
            val mondayFirstEx = repo.dashboardDataFlow.first().activePlan!!
                .days.first { it.dayOfWeek == 1 }.exercises.first()
            val prevDate = clock.today().minusDays(7)
            val prevSid = (repo.startEmptyWorkout(title = "PRIOR WEEK", scheduledDate = prevDate) as StartWorkoutResult.OpenSession).sessionId
            val prevSnap = repo.addExerciseToActiveSession(
                sessionId = prevSid,
                name = mondayFirstEx.name,
                muscleGroup = mondayFirstEx.muscleGroup,
                targetSets = mondayFirstEx.targetSets,
                targetReps = mondayFirstEx.targetReps,
                loadType = mondayFirstEx.loadType,
                defaultWeight = mondayFirstEx.defaultWeight ?: 60.0,
                weightUnit = WeightUnit.KG,
                catalogExerciseId = mondayFirstEx.catalogExerciseId,
            )
            repeat(mondayFirstEx.targetSets) {
                repo.logSet(
                    sessionId = prevSid,
                    sessionExerciseId = prevSnap,
                    reps = mondayFirstEx.targetReps,
                    weight = mondayFirstEx.defaultWeight ?: 60.0,
                    weightUnit = WeightUnit.KG,
                    loadType = mondayFirstEx.loadType,
                    rpe = 7.5,
                )
            }
            repo.completeSession(prevSid)
        }

        var mountUi by mutableStateOf(true)
        try {
            composeRule.setContent {
                if (mountUi) {
                    TrainingAppTheme(forceReducedMotion = true) {
                        TrainingApp(repository = repo, clock = clock)
                    }
                }
            }

            // 1. Verify Muscle Freshness Card renders on Log Hub
            waitForTag("nav_tab_log")
            composeRule.onNodeWithTag("nav_tab_log").performClick()
            waitForTag("workout_log_hub_screen")
            composeRule.onNodeWithTag("workout_log_hub_list")
                .performScrollToNode(hasTestTag("log_hub_muscle_freshness_card"))
            composeRule.onNodeWithTag("log_hub_muscle_freshness_card").assertIsDisplayed()

            // 2. Start today's workout -> verify Auto-Progression Target banner renders & Apply works
            composeRule.onNodeWithTag("workout_log_hub_list")
                .performScrollToNode(hasTestTag("log_hub_start_workout_button"))
            composeRule.onNodeWithTag("log_hub_start_workout_button").performClick()
            waitForTag("active_workout_screen")
            waitForTag("progression_target_banner_0")
            composeRule.onNodeWithTag("apply_progression_target_0").performScrollTo().performClick()
            composeRule.waitForIdle()
        } finally {
            mountUi = false
            composeRule.waitForIdle()
            db.close()
        }
    }

    @Test
    fun `Drop Set logging groups 12 kg and 10 kg drop under same setNumber and preserves progression accuracy`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val monday = TrainingDate(2026, 12, 7)
        val clock = MutableClock(currentDate = monday)
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)
        try {
            // Verify realistic gym rack drop suggestion: 12 kg -> 10 kg
            assertEquals(10.0, suggestDropWeight(12.0, WeightUnit.KG), 0.01)
            assertEquals(8.0, suggestDropWeight(10.0, WeightUnit.KG), 0.01)

            val sid = (repo.startEmptyWorkout(title = "SHOULDERS + ARMS", scheduledDate = monday) as StartWorkoutResult.OpenSession).sessionId
            val snapId = repo.addExerciseToActiveSession(
                sessionId = sid,
                name = "Dumbbell Lateral Raise",
                muscleGroup = "SHOULDERS",
                targetSets = 3,
                targetReps = 12,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 12.0,
                weightUnit = WeightUnit.KG,
                catalogExerciseId = "ex_lateral_raise",
            )

            // Set 1: 12 kg × 8 then at failure immediately drop to 10 kg × 4 to finish 12 reps
            repo.logSetWithDrops(
                sessionId = sid,
                sessionExerciseId = snapId,
                primaryReps = 8,
                primaryWeight = 12.0,
                weightUnit = WeightUnit.KG,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                drops = listOf(DropSetStageInput(weight = 10.0, reps = 4)),
            )

            // Set 2: 12 kg × 7, then post-set attach drop 10 kg × 5 directly onto Set 2
            repo.logSet(
                sessionId = sid,
                sessionExerciseId = snapId,
                reps = 7,
                weight = 12.0,
                weightUnit = WeightUnit.KG,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            )
            repo.logSet(
                sessionId = sid,
                sessionExerciseId = snapId,
                reps = 5,
                weight = 10.0,
                weightUnit = WeightUnit.KG,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                setType = SetType.DROP_SET,
                parentSetNumber = 2,
            )
            repo.completeSession(sid)

            val record = repo.observeSessionRecord(sid).first()!!
            val ex = record.exerciseSnapshots.first()
            assertEquals(2, ex.primarySetCount)
            assertEquals(2, ex.dropSetCount)
            assertEquals(4, ex.completedSets.size)

            // Verify grouping order: S1 (12×8 WORKING), D1 (10×4 DROP_SET), S2 (12×7 WORKING), D2 (10×5 DROP_SET)
            assertEquals(1, ex.completedSets[0].setNumber)
            assertEquals(SetType.WORKING, ex.completedSets[0].setType)
            assertEquals(12.0, ex.completedSets[0].weight!!, 0.01)
            assertEquals(8, ex.completedSets[0].reps)

            assertEquals(1, ex.completedSets[1].setNumber)
            assertEquals(SetType.DROP_SET, ex.completedSets[1].setType)
            assertEquals(10.0, ex.completedSets[1].weight!!, 0.01)
            assertEquals(4, ex.completedSets[1].reps)

            assertEquals(2, ex.completedSets[2].setNumber)
            assertEquals(SetType.WORKING, ex.completedSets[2].setType)
            assertEquals(2, ex.completedSets[3].setNumber)
            assertEquals(SetType.DROP_SET, ex.completedSets[3].setType)

            // Total reps across both sets including drops = (8+4) + (7+5) = 24 reps
            assertEquals(24, ex.completedSets.sumOf { it.reps })

            // Progression target sees primary sets at 12 kg only hit 8 reps (target 12) -> hold 12 kg & push to 9 reps
            val target = ProgressiveOverloadAndHistoryCalculators.calculateNextProgressionTarget(
                exerciseName = "Dumbbell Lateral Raise",
                targetSets = 3,
                targetReps = 12,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                preferredUnit = WeightUnit.KG,
                priorCompletedSessions = repo.dashboardDataFlow.first().allSessions,
            )
            assertNotNull(target)
            assertEquals(ProgressionActionBadge.ADD_REP, target!!.badge)
            assertEquals(12.0, target.suggestedWeight!!, 0.01)
            assertEquals(9, target.suggestedReps)
        } finally {
            db.close()
        }
    }

    @Test
    fun `Active Workout Drop Set UI logs multi-stage drop set and attaches drop to logged set`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = MutableClock(currentDate = TrainingDate(2026, 12, 7))
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)
        val activeSessionId = runBlocking {
            repo.resetSampleData()
            val sid = (repo.startEmptyWorkout(title = "DROP SET TEST", scheduledDate = clock.today()) as StartWorkoutResult.OpenSession).sessionId
            repo.addExerciseToActiveSession(
                sessionId = sid,
                name = "Dumbbell Lateral Raise",
                muscleGroup = "SHOULDERS",
                targetSets = 3,
                targetReps = 12,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 12.0,
                weightUnit = WeightUnit.KG,
                catalogExerciseId = "ex_lateral_raise",
            )
            sid
        }

        var mountUi by mutableStateOf(true)
        try {
            composeRule.setContent {
                if (mountUi) {
                    TrainingAppTheme(forceReducedMotion = true) {
                        TrainingApp(repository = repo, clock = clock)
                    }
                }
            }

            // Open the active workout by tapping the Log tab
            waitForTag("nav_tab_log")
            composeRule.onNodeWithTag("nav_tab_log").performClick()
            waitForTag("active_workout_screen")

            // 1. Tap + DROP before logging -> Drop Set Editor opens with 10 kg suggestion
            composeRule.onNodeWithTag("active_add_drop_stage_0").performScrollTo().performClick()
            waitForTag("drop_set_editor_0")

            // 2. Tap LOG DROP SET -> persists both S1 (12 kg) and D1 (10 kg) under setNumber 1
            composeRule.onNodeWithTag("log_set_button_0").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                runBlocking {
                    val ex = repo.observeSessionRecord(activeSessionId).first()?.exerciseSnapshots?.firstOrNull()
                    ex != null && ex.primarySetCount == 1 && ex.dropSetCount == 1
                }
            }

            // 3. Tap ↳ + DROP ON S1 in the completed ledger -> Quick Attach Drop card opens & saves second drop on S1
            composeRule.onNodeWithTag("attach_drop_button_0").performScrollTo().performClick()
            waitForTag("quick_attach_drop_card_0")
            composeRule.onNodeWithTag("confirm_attach_drop_0").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                runBlocking {
                    val ex = repo.observeSessionRecord(activeSessionId).first()?.exerciseSnapshots?.firstOrNull()
                    ex != null && ex.primarySetCount == 1 && ex.dropSetCount == 2 &&
                        ex.completedSets.all { it.setNumber == 1 }
                }
            }
        } finally {
            mountUi = false
            composeRule.waitForIdle()
            db.close()
        }
    }

    @Test
    fun `Mid-Workout Add Exercise picker shows muscle filters, stickman figures, selects lift, and auto-focuses it`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = MutableClock(currentDate = TrainingDate(2026, 12, 7))
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)
        val activeSessionId = runBlocking {
            repo.resetSampleData()
            val sid = (repo.startEmptyWorkout(title = "CUSTOM WORKOUT", scheduledDate = clock.today()) as StartWorkoutResult.OpenSession).sessionId
            repo.addExerciseToActiveSession(
                sessionId = sid,
                name = "Barbell Bench Press",
                muscleGroup = "CHEST",
                targetSets = 3,
                targetReps = 8,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 60.0,
                weightUnit = WeightUnit.KG,
                catalogExerciseId = "barbell_bench_press",
            )
            sid
        }

        var mountUi by mutableStateOf(true)
        try {
            composeRule.setContent {
                if (mountUi) {
                    TrainingAppTheme(forceReducedMotion = true) {
                        TrainingApp(repository = repo, clock = clock)
                    }
                }
            }

            waitForTag("nav_tab_log")
            composeRule.onNodeWithTag("nav_tab_log").performClick()
            waitForTag("active_workout_screen")

            // Scroll to and tap ADD EXERCISE TO SESSION
            composeRule.onNodeWithTag("active_workout_list")
                .performScrollToNode(hasTestTag("active_workout_add_exercise_button"))
            composeRule.onNodeWithTag("active_workout_add_exercise_button").performClick()

            // Verify full visual picker opens with muscle filter chips
            waitForTag("mid_workout_picker_dialog")
            waitForTag("mid_workout_muscle_filter_row")

            // Filter by BACK muscle group
            composeRule.onNodeWithTag("mid_workout_muscle_filter_row")
                .performScrollToNode(hasTestTag("mid_workout_filter_back"))
            composeRule.onNodeWithTag("mid_workout_filter_back").performClick()
            composeRule.waitForIdle()

            // Verify stickman preview renders on Back exercise card and select Barbell Bent-Over Row
            composeRule.onNodeWithTag("mid_workout_picker_list")
                .performScrollToNode(hasTestTag("mid_workout_pick_barbell_bent_over_row"))
            composeRule.onNodeWithTag("mid_workout_stickman_barbell_bent_over_row", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithTag("mid_workout_pick_barbell_bent_over_row").performClick()

            // Confirm adding selected exercise
            composeRule.onNodeWithTag("mid_workout_confirm_add_button").performClick()

            // Verify exercise was added AND automatically focused (currentExerciseIndex == 1)
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                runBlocking {
                    val rec = repo.observeSessionRecord(activeSessionId).first()
                    rec != null && rec.exerciseSnapshots.size == 2 && rec.currentExerciseIndex == 1
                }
            }
            waitForTag("active_exercise_demo_1")
        } finally {
            mountUi = false
            composeRule.waitForIdle()
            db.close()
        }
    }

    @Test
    fun `UX Simplicity - Plans hides week clutter by default, Active Workout asks timer preference, and FORM opens full screen`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.core.prefs.LoggingPreferences.resetForTest(context)
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val monday = TrainingDate(2026, 12, 7)
        val clock = MutableClock(currentDate = monday)
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)

        var mountUi by mutableStateOf(true)
        try {
            runBlocking {
                repo.resetSampleData()
            }

            composeRule.setContent {
                TrainingAppTheme(forceReducedMotion = true) {
                    if (mountUi) {
                        TrainingApp(repository = repo, clock = clock)
                    }
                }
            }

            // 1. Plans screen hides advanced week/template controls by default and reveals them on tapping WEEK pill
            waitForTag("nav_tab_plans")
            composeRule.onNodeWithTag("nav_tab_plans").performClick()
            waitForTag("plans_destination_screen")
            assertEquals(0, composeRule.onAllNodesWithTag("plans_mode_week").fetchSemanticsNodes().size)
            assertEquals(0, composeRule.onAllNodesWithTag("plans_blank_week_button").fetchSemanticsNodes().size)
            composeRule.onNodeWithTag("plans_week_options_toggle").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("plans_mode_week").performScrollTo().assertIsDisplayed()

            // 2. Log Hub -> Start workout -> verify timer preference prompt, choose NO, verify clock & auto-rest stay hidden
            composeRule.onNodeWithTag("nav_tab_log").performClick()
            waitForTag("workout_log_hub_screen")
            composeRule.onNodeWithTag("workout_log_hub_list")
                .performScrollToNode(hasTestTag("log_hub_start_workout_button"))
            composeRule.onNodeWithTag("log_hub_start_workout_button").performClick()
            waitForTag("active_workout_screen")
            waitForTag("logging_timer_pref_prompt")
            composeRule.onNodeWithTag("logging_timer_pref_no").performClick()
            composeRule.waitForIdle()

            // Prompt disappears & elapsed clock is hidden when timers are disabled
            assertEquals(0, composeRule.onAllNodesWithTag("logging_timer_pref_prompt").fetchSemanticsNodes().size)
            assertEquals(0, composeRule.onAllNodesWithTag("active_workout_elapsed_clock").fetchSemanticsNodes().size)

            // Logging a set with timers OFF must NOT auto-start the rest countdown popup
            composeRule.onNodeWithTag("log_set_button_0").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals(0, composeRule.onAllNodesWithTag("rest_timer_pause_resume").fetchSemanticsNodes().size)

            // Tapping the circular FORM pill opens the full-screen stickman Form Guide dialog
            composeRule.onNodeWithTag("active_exercise_demo_0").performScrollTo().performClick()
            waitForTag("full_screen_form_dialog")
            composeRule.onNodeWithTag("full_screen_form_dialog").assertIsDisplayed()
        } finally {
            com.example.core.prefs.LoggingPreferences.resetForTest(context)
            mountUi = false
            composeRule.waitForIdle()
            db.close()
        }
    }
}
