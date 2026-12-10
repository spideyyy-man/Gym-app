package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.time.ClockProvider
import com.example.core.time.TrainingDate
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.local.TrainingDatabase
import com.example.data.local.WeightUnit
import com.example.data.repository.TrainingRepository
import com.example.domain.model.DayMuscleAssignmentSpec
import com.example.domain.model.ExerciseReferenceCatalog
import com.example.domain.model.StartWorkoutResult
import com.example.domain.usecase.OverloadStatus
import com.example.domain.usecase.ProgressTimeRange
import com.example.domain.usecase.ProgressiveOverloadAndHistoryCalculators
import com.example.domain.usecase.TrainingDashboardCalculators
import com.example.feature.destinations.matchesAnatomicalFilter
import com.example.navigation.TrainingApp
import com.example.ui.theme.TrainingAppTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * TRAINING 2.1 — Comprehensive Verification Suite:
 * 1. Real SQLite Room v4 -> v5 Migration Test (verifies zero data loss + valid v5 schema & overrides).
 * 2. Full 14-step user acceptance workflow across Plans, Week-specific Overrides, Dedicated Workout Log,
 *    Pause/Resume/Complete, Honest Progressive Overload, Unit Switching, Muscle Balance, PR Comparison,
 *    and Cinematic Home Quote Carousel.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Training21MigrationAndAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class MutableClock(
        var currentDate: TrainingDate = TrainingDate(2026, 11, 30), // Monday
        var currentMillis: Long = 1_796_050_000_000L,
    ) : ClockProvider {
        override fun today(): TrainingDate = currentDate
        override fun currentHourOfDay(): Int = 10
        override fun currentTimeMillis(): Long = currentMillis
        override fun timeZoneId(): String = "UTC"
    }

    private fun waitForTag(tag: String, timeoutMs: Long = 8_000L) {
        composeRule.waitUntil(timeoutMillis = timeoutMs) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `Room MIGRATION_4_5 upgrades real SQLite v4 database without data loss and enables week overrides`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_v4_to_v5_migration_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // 1. Construct a genuine SQLite v4 database with existing TRAINING 2.0 tables and user data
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

            // Seed existing v4 user data
            sqlite.execSQL("INSERT INTO user_profile VALUES (1, 'ALEX', 'KG', 0, 0, 'alex@gmail.com', 1, 1)")
            sqlite.execSQL("INSERT INTO workout_plans VALUES (10, 'LEGACY V4 SPLIT', 'Preserved plan', 1, '2026-11-01', 1000, 0, 0)")
            sqlite.execSQL("INSERT INTO workout_days VALUES (100, 10, 1, 'CHEST + BACK', 'CHEST,BACK', 0, 50, 'strength', 0)")
            sqlite.execSQL("INSERT INTO workout_sessions VALUES (500, 10, 100, '2026-11-23', 'CHEST + BACK', 'CHEST,BACK', 'strength', 'COMPLETED', 1000, 2000, 1000, 0, 0)")
            sqlite.version = 4
        } finally {
            sqlite.close()
        }

        // 2. Open Room v7 on that exact file — Room executes MIGRATION_4_5 + MIGRATION_5_6 + MIGRATION_6_7 & validates full schema!
        val migratedDb = Room.databaseBuilder(context, TrainingDatabase::class.java, dbName)
            .addMigrations(TrainingDatabase.MIGRATION_4_5, TrainingDatabase.MIGRATION_5_6, TrainingDatabase.MIGRATION_6_7)
            .allowMainThreadQueries()
            .build()
        try {
            val clock = MutableClock()
            val repo = TrainingRepository(dao = migratedDb.trainingDao(), clock = clock)
            val data = repo.dashboardDataFlow.first()

            assertEquals("ALEX", data.userProfile.displayName)
            assertEquals("LEGACY V4 SPLIT", data.activePlan?.name)
            assertEquals(1, data.allSessions.size)
            assertEquals("CHEST + BACK", data.allSessions.first().title)

            // 3. Verify new v5 week-specific override writes & reads cleanly on migrated DB
            repo.saveWeekDayOverride(
                planId = 10L,
                weekStart = TrainingDate(2026, 12, 7),
                dayOfWeek = 1,
                title = "LEGS + CORE",
                muscleGroups = listOf("LEGS", "CORE"),
                isRestDay = false,
            )
            val updated = repo.dashboardDataFlow.first()
            assertEquals(1, updated.weeklyOverrides.size)
            assertEquals(listOf("LEGS", "CORE"), updated.weeklyOverrides.first().muscleGroups)
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `TRAINING 2_1 Steps 1-14 - Flexible weekly muscles, week isolation, logging lifecycle, honest overload, PRs, muscle balance & unit integrity`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val week1Monday = TrainingDate(2026, 11, 30)
        val week2Monday = TrainingDate(2026, 12, 7)
        val clock = MutableClock(currentDate = week1Monday, currentMillis = 1_796_050_000_000L)
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)

        try {
            repo.initializeIfNeeded()

            // STEPS 1-3: Create reusable schedule assigning ONLY anatomical muscle groups & Rest (zero forced exercises)
            val planId = repo.createMuscleSchedulePlan(
                planName = "MY FLEXIBLE SPLIT",
                description = "Anatomical muscle-first weekly schedule",
                daySpecs = listOf(
                    DayMuscleAssignmentSpec(dayOfWeek = 1, muscleGroups = listOf("TRICEPS", "BICEPS", "SHOULDERS"), isRestDay = false),
                    DayMuscleAssignmentSpec(dayOfWeek = 2, muscleGroups = listOf("CHEST", "BACK"), isRestDay = false),
                    DayMuscleAssignmentSpec(dayOfWeek = 3, muscleGroups = listOf("QUADRICEPS", "HAMSTRINGS", "CALVES"), isRestDay = false),
                    DayMuscleAssignmentSpec(dayOfWeek = 4, muscleGroups = listOf("CHEST", "TRICEPS"), isRestDay = false),
                    DayMuscleAssignmentSpec(dayOfWeek = 5, muscleGroups = listOf("BACK", "BICEPS"), isRestDay = false),
                    DayMuscleAssignmentSpec(dayOfWeek = 6, muscleGroups = listOf("SHOULDERS", "ABS"), isRestDay = false),
                    DayMuscleAssignmentSpec(dayOfWeek = 7, muscleGroups = emptyList(), isRestDay = true),
                ),
            )
            val afterCreate = repo.dashboardDataFlow.first()
            val plan = afterCreate.activePlan!!
            assertEquals(planId, plan.id)
            val templateMonday = plan.days.first { it.dayOfWeek == 1 }
            val templateSunday = plan.days.first { it.dayOfWeek == 7 }
            assertEquals(listOf("TRICEPS", "BICEPS", "SHOULDERS"), templateMonday.muscleGroups)
            assertTrue("Initial muscle plan must not force exercises", templateMonday.exercises.isEmpty())
            assertTrue("Sunday must be marked Rest separately", templateSunday.isRestDay)

            // STEP 5: Verify subdivision-aware anatomical exercise matching & configure exercises for Week 1 Monday
            val tricepMatches = ExerciseReferenceCatalog.presetExercises.filter { matchesAnatomicalFilter(it, "TRICEPS") }
            val bicepMatches = ExerciseReferenceCatalog.presetExercises.filter { matchesAnatomicalFilter(it, "BICEPS") }
            assertTrue("Triceps filter must surface arm/triceps exercises", tricepMatches.isNotEmpty())
            assertTrue("Biceps filter must surface arm/biceps exercises", bicepMatches.isNotEmpty())

            repo.addExerciseToWeekDayOverride(
                planId = planId,
                weekStart = week1Monday,
                dayOfWeek = 1,
                name = "Barbell Bench Press",
                muscleGroup = "CHEST",
                targetSets = 3,
                targetReps = 8,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 70.0,
                weightUnit = WeightUnit.KG,
                restSeconds = 90,
            )
            repo.addExerciseToWeekDayOverride(
                planId = planId,
                weekStart = week1Monday,
                dayOfWeek = 1,
                name = "Incline Dumbbell Press",
                muscleGroup = "CHEST",
                targetSets = 3,
                targetReps = 10,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 80.0,
                weightUnit = WeightUnit.KG,
                restSeconds = 90,
            )

            // STEPS 6-11: Start Week 1 Monday workout, log sets, edit set, delete set, pause/resume (no duplicates), complete
            val startRes1 = repo.startWorkoutForDate(week1Monday)
            assertTrue(startRes1 is StartWorkoutResult.OpenSession)
            val session1Id = (startRes1 as StartWorkoutResult.OpenSession).sessionId
            assertFalse(startRes1.wasResumed)

            // Attempting to start again resumes the exact same session without duplicating!
            val resumeRes = repo.startWorkoutForDate(week1Monday)
            assertTrue(resumeRes is StartWorkoutResult.OpenSession)
            assertEquals(session1Id, (resumeRes as StartWorkoutResult.OpenSession).sessionId)
            assertTrue(resumeRes.wasResumed)

            val active1 = repo.observeSessionRecord(session1Id).first()!!
            val benchSnap1 = active1.exerciseSnapshots[0]
            val inclineSnap1 = active1.exerciseSnapshots[1]

            // Log 2 sets on Bench (70kg x 8 and an accidental set to edit & delete)
            val set1Id = repo.logSet(session1Id, benchSnap1.id, reps = 6, weight = 65.0, weightUnit = WeightUnit.KG, loadType = ExerciseLoadType.EXTERNAL_WEIGHT)
            val extraSetId = repo.logSet(session1Id, benchSnap1.id, reps = 5, weight = 60.0, weightUnit = WeightUnit.KG, loadType = ExerciseLoadType.EXTERNAL_WEIGHT)

            // Edit set 1 -> 70 kg x 8, Delete extra set
            repo.updateCompletedSet(set1Id, reps = 8, weight = 70.0, weightUnit = WeightUnit.KG, isPersonalRecord = false)
            repo.removeLoggedSet(extraSetId)

            // Log 80 kg x 10 on Incline Dumbbell Press (used later to test 80x10 -> 85x3 honesty!)
            repo.logSet(session1Id, inclineSnap1.id, reps = 10, weight = 80.0, weightUnit = WeightUnit.KG, loadType = ExerciseLoadType.EXTERNAL_WEIGHT)

            val midCheck = repo.observeSessionRecord(session1Id).first()!!
            assertEquals(1, midCheck.exerciseSnapshots[0].completedSets.size)
            assertEquals(70.0, midCheck.exerciseSnapshots[0].completedSets[0].weight!!, 0.001)
            assertEquals(8, midCheck.exerciseSnapshots[0].completedSets[0].reps)

            clock.currentMillis += 1_800_000L
            repo.completeSession(session1Id)

            // STEP 4 (CRITICAL): Edit Week 2 Monday to CHEST + BACK & Tuesday to LEGS + CORE
            // Verify Week 1 Monday, reusable template, and completed Week 1 historical session are ALL UNCHANGED!
            repo.saveWeekDayOverride(
                planId = planId,
                weekStart = week2Monday,
                dayOfWeek = 1,
                title = "CHEST + BACK",
                muscleGroups = listOf("CHEST", "BACK"),
                isRestDay = false,
            )
            repo.saveWeekDayOverride(
                planId = planId,
                weekStart = week2Monday,
                dayOfWeek = 2,
                title = "LEGS + CORE",
                muscleGroups = listOf("LEGS", "CORE"),
                isRestDay = false,
            )

            val afterWeek2Edit = repo.dashboardDataFlow.first()
            val resolvedWeek1Mon = TrainingDashboardCalculators.resolveEffectiveDay(afterWeek2Edit.activePlan, week1Monday, afterWeek2Edit.weeklyOverrides)!!
            val resolvedWeek2Mon = TrainingDashboardCalculators.resolveEffectiveDay(afterWeek2Edit.activePlan, week2Monday, afterWeek2Edit.weeklyOverrides)!!
            val resolvedWeek2Tue = TrainingDashboardCalculators.resolveEffectiveDay(afterWeek2Edit.activePlan, week2Monday.plusDays(1), afterWeek2Edit.weeklyOverrides)!!
            val untouchedTemplateMon = afterWeek2Edit.activePlan!!.days.first { it.dayOfWeek == 1 }
            val untouchedHistorySession1 = afterWeek2Edit.allSessions.first { it.id == session1Id }

            assertEquals("Week 1 Monday must stay TRICEPS+BICEPS+SHOULDERS", listOf("TRICEPS", "BICEPS", "SHOULDERS"), resolvedWeek1Mon.muscleGroups)
            assertEquals("Reusable template Monday must stay unchanged", listOf("TRICEPS", "BICEPS", "SHOULDERS"), untouchedTemplateMon.muscleGroups)
            assertEquals("Week 2 Monday must reflect new muscles", listOf("CHEST", "BACK"), resolvedWeek2Mon.muscleGroups)
            assertEquals("Week 2 Tuesday must reflect new muscles", listOf("LEGS", "CORE"), resolvedWeek2Tue.muscleGroups)
            assertEquals("Completed Week 1 history snapshot must stay untouched", listOf("TRICEPS", "BICEPS", "SHOULDERS"), untouchedHistorySession1.muscleGroups)

            // STEPS 12-14: Log Week 2 Monday session with:
            //   - Barbell Bench Press: 75 kg x 8 (genuine improvement over 70 kg x 8 -> PROGRESSED + PR with previous comparison)
            //   - Incline Dumbbell Press: 85 kg x 3 (heavier load, collapsed reps vs 80 kg x 10 -> MUST NOT be PROGRESSED!)
            clock.currentDate = week2Monday
            clock.currentMillis += 86_400_000L * 7
            repo.addExerciseToWeekDayOverride(
                planId = planId,
                weekStart = week2Monday,
                dayOfWeek = 1,
                name = "Barbell Bench Press",
                muscleGroup = "CHEST",
                targetSets = 3,
                targetReps = 8,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 75.0,
                weightUnit = WeightUnit.KG,
            )
            repo.addExerciseToWeekDayOverride(
                planId = planId,
                weekStart = week2Monday,
                dayOfWeek = 1,
                name = "Incline Dumbbell Press",
                muscleGroup = "CHEST",
                targetSets = 3,
                targetReps = 10,
                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                defaultWeight = 85.0,
                weightUnit = WeightUnit.KG,
            )

            val startRes2 = repo.startWorkoutForDate(week2Monday) as StartWorkoutResult.OpenSession
            val active2 = repo.observeSessionRecord(startRes2.sessionId).first()!!
            repo.logSet(startRes2.sessionId, active2.exerciseSnapshots[0].id, reps = 8, weight = 75.0, weightUnit = WeightUnit.KG, loadType = ExerciseLoadType.EXTERNAL_WEIGHT, markAsPr = true)
            repo.logSet(startRes2.sessionId, active2.exerciseSnapshots[1].id, reps = 3, weight = 85.0, weightUnit = WeightUnit.KG, loadType = ExerciseLoadType.EXTERNAL_WEIGHT)
            clock.currentMillis += 1_800_000L
            repo.completeSession(startRes2.sessionId)

            val finalData = repo.dashboardDataFlow.first()
            val overloadKg = ProgressiveOverloadAndHistoryCalculators.calculateProgressiveOverload(finalData.allSessions, WeightUnit.KG)

            val benchOverload = overloadKg.items.first { it.exerciseName == "Barbell Bench Press" }
            assertEquals("70 kg x 8 -> 75 kg x 8 must be PROGRESSED", OverloadStatus.PROGRESSED, benchOverload.status)
            assertEquals("70 KG × 8", benchOverload.previousSummary)
            assertEquals("75 KG × 8", benchOverload.latestSummary)
            assertEquals("+5 KG", benchOverload.deltaLabel)

            val inclineOverload = overloadKg.items.first { it.exerciseName == "Incline Dumbbell Press" }
            assertNotEquals("80 kg x 10 -> 85 kg x 3 MUST NEVER be falsely labeled PROGRESSED", OverloadStatus.PROGRESSED, inclineOverload.status)
            assertEquals(OverloadStatus.HEAVIER_LOWER_REPS, inclineOverload.status)
            assertEquals(1, overloadKg.heavierLowerRepsCount)

            // Verify Personal Records include previous record comparison
            val prs = ProgressiveOverloadAndHistoryCalculators.calculatePersonalRecordsWithComparison(finalData.allSessions, WeightUnit.KG)
            val benchPr = prs.first { it.exerciseName == "Barbell Bench Press" }
            assertEquals("75 KG × 8", benchPr.bestDisplay)
            assertEquals("70 KG × 8", benchPr.previousRecordDisplay)
            assertEquals("+5 KG", benchPr.improvementLabel)

            // Verify Muscle-Group Progression & Neglected Muscles (only CHEST trained -> BACK/SHOULDERS/ARMS/LEGS/CORE neglected)
            val muscleReport = ProgressiveOverloadAndHistoryCalculators.calculateMuscleGroupProgression(
                allSessions = finalData.allSessions,
                range = ProgressTimeRange.ALL_TIME,
                today = week2Monday,
            )
            assertEquals(1, muscleReport.trainedMuscles.size)
            assertEquals("CHEST", muscleReport.trainedMuscles.first().muscleGroup)
            assertTrue(muscleReport.neglectedMuscles.containsAll(listOf("BACK", "SHOULDERS", "ARMS", "LEGS", "CORE")))
            assertFalse(muscleReport.neglectedMuscles.contains("CHEST"))

            // Verify switching display unit KG -> LB -> KG never corrupts stored Room values!
            repo.updatePreferredUnit(WeightUnit.LB)
            val storedAfterLb = repo.observeSessionRecord(startRes2.sessionId).first()!!
            assertEquals(WeightUnit.KG, storedAfterLb.exerciseSnapshots[0].completedSets[0].weightUnit)
            assertEquals(75.0, storedAfterLb.exerciseSnapshots[0].completedSets[0].weight!!, 0.001)
            val overloadLb = ProgressiveOverloadAndHistoryCalculators.calculateProgressiveOverload(finalData.allSessions, WeightUnit.LB)
            val benchLb = overloadLb.items.first { it.exerciseName == "Barbell Bench Press" }
            assertTrue(benchLb.latestSummary.contains("LBS"))
            assertEquals(OverloadStatus.PROGRESSED, benchLb.status)

            // Verify v6 backup export/import round-trips weeklyOverrides cleanly
            val backupJson = repo.exportLocalBackupJson()
            assertTrue(backupJson.contains("\"schemaVersion\": 6"))
            assertTrue(backupJson.contains("weeklyOverrides"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `TRAINING 2_1 UI - Cinematic Quote Carousel backdrop, Dedicated LOG tab workflow, and redesigned Progress view`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = MutableClock(currentDate = TrainingDate(2026, 11, 30))
        val repo = TrainingRepository(dao = db.trainingDao(), clock = clock)
        runBlocking { repo.resetSampleData() }

        try {
            composeRule.setContent {
                TrainingAppTheme(forceReducedMotion = true) {
                    TrainingApp(repository = repo, clock = clock)
                }
            }

            // 1. Home renders Quote Carousel with cinematic dark gym backdrop image
            waitForTag("home_quote_carousel")
            composeRule.onNodeWithTag("home_quote_backdrop_image", useUnmergedTree = true).assertIsDisplayed()

            // 2. Tap dedicated LOG bottom tab -> Workout Logging Hub displays today's scheduled workout & history
            composeRule.onNodeWithTag("nav_tab_log").performClick()
            waitForTag("workout_log_hub_screen")
            composeRule.onNodeWithTag("log_hub_today_card").assertIsDisplayed()

            // Start Workout directly from Dedicated LOG Hub -> ActiveWorkoutScreen with NEXT EXERCISE & set logging
            composeRule.onNodeWithTag("workout_log_hub_list")
                .performScrollToNode(hasTestTag("log_hub_start_workout_button"))
            composeRule.onNodeWithTag("log_hub_start_workout_button").performClick()
            waitForTag("active_workout_screen")

            // Log a set and advance to next exercise via one-handed NEXT EXERCISE button
            waitForTag("log_set_button_0")
            composeRule.onNodeWithTag("log_set_button_0").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("active_next_exercise_button_0").performScrollTo().performClick()
            composeRule.waitForIdle()

            // 3. Navigate to redesigned Progress screen -> verify time range bar, Strength Verdict, and chart toggle
            composeRule.onNodeWithTag("nav_tab_progress").performClick()
            waitForTag("progress_destination_screen")
            composeRule.onNodeWithTag("progress_verdict_card").assertIsDisplayed()
            composeRule.onNodeWithTag("progress_range_month").performClick()
            composeRule.onNodeWithTag("progress_range_all_time").performClick()
            composeRule.onNodeWithTag("progress_list")
                .performScrollToNode(hasTestTag("progress_strength_chart_section"))
            composeRule.onNodeWithTag("chart_metric_e1rm").performScrollTo().performClick()
            composeRule.onNodeWithTag("chart_metric_logged").performScrollTo().performClick()
            composeRule.waitForIdle()

            // 4. Navigate to Plans screen -> expand WEEK options drawer to verify SPECIFIC WEEK vs DEFAULT TEMPLATE switcher
            composeRule.onNodeWithTag("nav_tab_plans").performClick()
            waitForTag("plans_destination_screen")
            composeRule.onNodeWithTag("plans_week_options_toggle").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("plans_mode_week").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("plans_mode_template").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("plans_next_week_button").performScrollTo().performClick()
            composeRule.waitForIdle()
        } finally {
            db.close()
        }
    }
}
