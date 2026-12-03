package com.example.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.time.ClockProvider
import com.example.core.time.TrainingDate
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.local.TrainingDatabase
import com.example.data.local.WeightUnit
import com.example.domain.model.StartWorkoutResult
import com.example.domain.model.TodayHeroState
import com.example.domain.usecase.TrainingDashboardCalculators
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * End-to-end persistence & Room database integration tests simulating Journeys A–H
 * with actual SQLite storage via Robolectric.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrainingRepositoryAndRoomTest {

    private lateinit var db: TrainingDatabase
    private lateinit var fakeClock: MutableTestClock
    private lateinit var repository: TrainingRepository

    private class MutableTestClock(
        var currentDate: TrainingDate = TrainingDate(2026, 11, 30), // Monday
        var currentHour: Int = 8,
        var currentMillis: Long = 1_796_050_000_000L,
    ) : ClockProvider {
        override fun today(): TrainingDate = currentDate
        override fun currentHourOfDay(): Int = currentHour
        override fun currentTimeMillis(): Long = currentMillis
        override fun timeZoneId(): String = "UTC"
    }

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fakeClock = MutableTestClock()
        repository = TrainingRepository(dao = db.trainingDao(), clock = fakeClock)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `Journey A - clean slate starts as NoPlan and creating a plan activates schedule`() = runTest {
        val emptyRaw = repository.dashboardDataFlow.first()
        val initialHero = TrainingDashboardCalculators.resolveTodayHeroState(
            today = fakeClock.today(),
            activePlan = emptyRaw.activePlan,
            allSessions = emptyRaw.allSessions,
        )
        assertEquals(TodayHeroState.NoPlan, initialHero)

        repository.createStandardAthleticPlan("WINTER STRENGTH", "Custom user block")
        val updatedRaw = repository.dashboardDataFlow.first()
        assertNotNull(updatedRaw.activePlan)
        assertEquals("WINTER STRENGTH", updatedRaw.activePlan!!.name)

        val scheduledHero = TrainingDashboardCalculators.resolveTodayHeroState(
            today = fakeClock.today(),
            activePlan = updatedRaw.activePlan,
            allSessions = updatedRaw.allSessions,
        )
        assertTrue(scheduledHero is TodayHeroState.Scheduled)
    }

    @Test
    fun `Journey B, C, D - start workout, recover across repository recreation, log sets, complete and update metrics`() = runTest {
        repository.createStandardAthleticPlan("BLOCK 01", "Test")
        val raw = repository.dashboardDataFlow.first()
        val mondayDay = raw.activePlan!!.days.first { it.dayOfWeek == 1 }

        // Journey B: Start workout -> snapshots planned exercises
        val startResult = repository.startWorkoutForDay(mondayDay.id, fakeClock.today())
        assertTrue(startResult is StartWorkoutResult.OpenSession)
        val sessionId = (startResult as StartWorkoutResult.OpenSession).sessionId

        val activeRecord = repository.observeSessionRecord(sessionId).first()!!
        assertEquals(SessionStatus.IN_PROGRESS, activeRecord.status)
        assertEquals(mondayDay.exercises.size, activeRecord.exerciseSnapshots.size)

        // Log 2 sets across a realistic 40-minute active workout
        val firstEx = activeRecord.exerciseSnapshots.first()
        repository.logSet(sessionId, firstEx.id, reps = 6, weight = 100.0, weightUnit = WeightUnit.KG, loadType = ExerciseLoadType.EXTERNAL_WEIGHT, markAsPr = true)
        fakeClock.currentMillis += 2_340_000L // +39 min active training
        repository.logSet(sessionId, firstEx.id, reps = 6, weight = 100.0, weightUnit = WeightUnit.KG, loadType = ExerciseLoadType.EXTERNAL_WEIGHT, markAsPr = false)

        // Journey C: Simulate process restart by instantiating a brand new Repository over same Room DB
        val restartedRepo = TrainingRepository(dao = db.trainingDao(), clock = fakeClock)
        val recoveredRaw = restartedRepo.dashboardDataFlow.first()
        val recoveredHero = TrainingDashboardCalculators.resolveTodayHeroState(
            today = fakeClock.today(),
            activePlan = recoveredRaw.activePlan,
            allSessions = recoveredRaw.allSessions,
        )
        assertTrue(recoveredHero is TodayHeroState.InProgress)
        assertEquals(2, (recoveredHero as TodayHeroState.InProgress).totalSetsLogged)

        // Journey D: Complete workout -> metrics & Hero update accurately
        fakeClock.currentMillis += 60_000L // +1 min wrap-up -> 40 min total (2400s)
        restartedRepo.completeSession(sessionId)

        val finishedRaw = restartedRepo.dashboardDataFlow.first()
        val completedHero = TrainingDashboardCalculators.resolveTodayHeroState(
            today = fakeClock.today(),
            activePlan = finishedRaw.activePlan,
            allSessions = finishedRaw.allSessions,
        )
        assertTrue(completedHero is TodayHeroState.Completed)
        assertEquals(2400L, (completedHero as TodayHeroState.Completed).durationSeconds)
        assertEquals(1, completedHero.personalRecordCount)

        val perf = TrainingDashboardCalculators.calculatePerformanceSnapshot(
            today = fakeClock.today(),
            activePlan = finishedRaw.activePlan,
            allSessions = finishedRaw.allSessions,
            preferredUnit = WeightUnit.KG,
        )
        assertEquals(1, perf.completedSessionsThisWeek)
        assertEquals(1200.0, perf.externalLoadVolume, 0.01) // 2 * (100 * 6)
        assertEquals(100, perf.consistencyPercent)
    }

    @Test
    fun `Journey F - editing future workout plan never alters immutable historical completed sessions`() = runTest {
        repository.createStandardAthleticPlan("BLOCK 01", "Test")
        val raw = repository.dashboardDataFlow.first()
        val mondayDay = raw.activePlan!!.days.first { it.dayOfWeek == 1 }
        val originalTitle = mondayDay.title

        val start = repository.startWorkoutForDay(mondayDay.id, fakeClock.today()) as StartWorkoutResult.OpenSession
        repository.completeSession(start.sessionId)

        // Now heavily edit Monday in the active plan (rename + flip to Rest Day!)
        repository.updateWorkoutDayPlan(
            workoutDayId = mondayDay.id,
            newTitle = "TOTALLY DIFFERENT FUTURE TITLE",
            newMuscleGroups = listOf("CALVES"),
            isRestDay = true,
            estimatedDurationMinutes = null,
        )

        // Verify historical completed session retains exact original snapshot title & muscles
        val historical = repository.observeSessionRecord(start.sessionId).first()!!
        assertEquals(originalTitle, historical.title)
        assertEquals(mondayDay.muscleGroups, historical.muscleGroups)
    }

    @Test
    fun `Journey H - rapid repeated start taps create exactly one session and detect conflict for other days`() = runTest {
        repository.createStandardAthleticPlan("BLOCK 01", "Test")
        val raw = repository.dashboardDataFlow.first()
        val activePlan = raw.activePlan!!
        val mondayDay = activePlan.days.first { it.dayOfWeek == 1 }
        val tuesdayDay = activePlan.days.first { it.dayOfWeek == 2 }

        // Fire 5 concurrent Start Workout taps for the same day
        val results = List(5) {
            async { repository.startWorkoutForDay(mondayDay.id, fakeClock.today()) }
        }.awaitAll()

        val openedIds = results.map { (it as StartWorkoutResult.OpenSession).sessionId }.toSet()
        assertEquals(1, openedIds.size)
        assertEquals(1, db.trainingDao().countSessionsSync())

        // Attempting to start Tuesday while Monday is still active returns ActiveSessionConflict
        val conflict = repository.startWorkoutForDay(tuesdayDay.id, fakeClock.today().plusDays(1))
        assertTrue(conflict is StartWorkoutResult.ActiveSessionConflict)
        assertEquals(openedIds.first(), (conflict as StartWorkoutResult.ActiveSessionConflict).activeSessionId)
        assertEquals(1, db.trainingDao().countSessionsSync())
    }

    @Test
    fun `Plans - template splits and inline add or remove planned exercises persist cleanly`() = runTest {
        repository.createStandardAthleticPlan(
            planName = "FULL BODY SPLIT",
            description = "3-day full body",
            template = TrainingRepository.PlanTemplate.FULL_BODY_3,
        )
        val raw = repository.dashboardDataFlow.first()
        val plan = raw.activePlan!!
        assertEquals(3, plan.days.count { !it.isRestDay })
        assertEquals(4, plan.days.count { it.isRestDay })

        val monday = plan.days.first { it.dayOfWeek == 1 }
        val initialCount = monday.exercises.size

        repository.addPlannedExerciseToDay(
            workoutDayId = monday.id,
            name = "Romanian Deadlift",
            muscleGroup = "LEGS",
            targetSets = 4,
            targetReps = 8,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultWeight = 90.0,
            weightUnit = WeightUnit.KG,
        )

        val afterAdd = repository.dashboardDataFlow.first().activePlan!!.days.first { it.dayOfWeek == 1 }
        assertEquals(initialCount + 1, afterAdd.exercises.size)
        val added = afterAdd.exercises.last()
        assertEquals("Romanian Deadlift", added.name)

        repository.removePlannedExercise(added.id)
        val afterRemove = repository.dashboardDataFlow.first().activePlan!!.days.first { it.dayOfWeek == 1 }
        assertEquals(initialCount, afterRemove.exercises.size)
    }

    @Test
    fun `TRAINING 2_0 - Build plan from scratch, assign custom muscle & exercise without mutating immutable preset catalog`() = runTest {
        val presetCountBefore = com.example.domain.model.ExerciseReferenceCatalog.presetExercises.size
        assertEquals(60, presetCountBefore)

        // Create blank scratch plan
        val scratchPlanId = repository.createBlankScratchPlan("MY SCRATCH SPLIT", "Built from zero")
        val raw1 = repository.dashboardDataFlow.first()
        assertEquals(scratchPlanId, raw1.activePlan?.id)
        assertEquals(7, raw1.activePlan?.days?.size)
        assertTrue(raw1.activePlan!!.days.all { it.exercises.isEmpty() })

        // Create custom muscle group & custom exercise
        val customMuscleId = repository.createCustomMuscleGroup("NECK FLEXORS", null)
        val customExId = repository.createCustomExercise(
            name = "Plate Neck Curl",
            primaryGroup = "NECK FLEXORS",
            secondaryGroups = emptyList(),
            equipment = com.example.domain.model.EquipmentCategory.MACHINE,
            movementType = com.example.domain.model.MovementClassification.ISOLATION,
            difficulty = com.example.domain.model.ExerciseDifficulty.BEGINNER,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultSets = 3,
            defaultReps = 15,
            defaultRestSeconds = 60,
            defaultWeightKg = 10.0,
            notes = "Controlled flexion on bench",
        )
        assertTrue(customMuscleId > 0L)
        assertTrue(customExId > 0L)

        // Assign custom muscle and exercise to Day 1
        val day1 = raw1.activePlan.days.first { it.dayOfWeek == 1 }
        repository.updateWorkoutDayPlan(
            workoutDayId = day1.id,
            newTitle = "CHEST & NECK",
            newMuscleGroups = listOf("CHEST", "NECK FLEXORS"),
            isRestDay = false,
            estimatedDurationMinutes = 45,
        )
        repository.addPlannedExerciseToDay(
            workoutDayId = day1.id,
            name = "Plate Neck Curl",
            muscleGroup = "NECK FLEXORS",
            targetSets = 3,
            targetReps = 15,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultWeight = 10.0,
            weightUnit = WeightUnit.KG,
            restSeconds = 60,
            catalogExerciseId = "custom_$customExId",
        )

        val raw2 = repository.dashboardDataFlow.first()
        assertEquals(1, raw2.customMuscleGroups.size)
        assertEquals("NECK FLEXORS", raw2.customMuscleGroups.first().name)
        assertEquals(1, raw2.customExercises.size)
        assertEquals("Plate Neck Curl", raw2.customExercises.first().name)
        assertTrue(raw2.customExercises.first().isCustom)

        // Delete custom exercise -> preset catalog remains 100% intact
        repository.deleteCustomExercise(customExId)
        assertEquals(presetCountBefore, com.example.domain.model.ExerciseReferenceCatalog.presetExercises.size)
        assertTrue(repository.dashboardDataFlow.first().customExercises.isEmpty())
    }

    @Test
    fun `TRAINING 2_0 - Multi-plan switching, day reordering (swap), day duplication, and prescription edit`() = runTest {
        val plan1Id = repository.createStandardAthleticPlan("PLAN ALPHA", "First", template = TrainingRepository.PlanTemplate.ATHLETIC_5)
        val plan2Id = repository.createBlankScratchPlan("PLAN BETA", "Second")
        val raw = repository.dashboardDataFlow.first()
        assertEquals(2, raw.allPlans.size)
        assertEquals(plan2Id, raw.activePlan?.id)

        // Switch back to Plan Alpha
        repository.activateExistingPlan(plan1Id)
        val alpha = repository.dashboardDataFlow.first().activePlan!!
        assertEquals(plan1Id, alpha.id)

        // Swap Monday (day 1) and Tuesday (day 2)
        val monBefore = alpha.days.first { it.dayOfWeek == 1 }
        val tueBefore = alpha.days.first { it.dayOfWeek == 2 }
        repository.swapPlanDays(monBefore.id, tueBefore.id)

        val afterSwap = repository.dashboardDataFlow.first().activePlan!!
        assertEquals(tueBefore.title, afterSwap.days.first { it.dayOfWeek == 1 }.title)
        assertEquals(monBefore.title, afterSwap.days.first { it.dayOfWeek == 2 }.title)

        // Duplicate Day 1 into Day 7 (Rest Day)
        val day1After = afterSwap.days.first { it.dayOfWeek == 1 }
        val day7After = afterSwap.days.first { it.dayOfWeek == 7 }
        repository.duplicatePlanDay(day1After.id, day7After.id)

        val afterDup = repository.dashboardDataFlow.first().activePlan!!
        val dupDay7 = afterDup.days.first { it.dayOfWeek == 7 }
        assertEquals(day1After.title, dupDay7.title)
        assertEquals(day1After.exercises.size, dupDay7.exercises.size)

        // Update prescription (restSeconds + sets)
        val firstEx = dupDay7.exercises.first()
        repository.updatePlannedExercise(firstEx.id, targetSets = 5, targetReps = 5, defaultWeight = 105.0, restSeconds = 180)
        val updatedEx = repository.dashboardDataFlow.first().activePlan!!.days.first { it.dayOfWeek == 7 }.exercises.first()
        assertEquals(5, updatedEx.targetSets)
        assertEquals(180, updatedEx.restSeconds)
        assertEquals(105.0, updatedEx.defaultWeight!!, 0.01)
    }

    @Test
    fun `TRAINING 2_0 - Mid-workout skip, replace, and add exercise stay snapshot-scoped without altering saved plan`() = runTest {
        repository.createStandardAthleticPlan("BLOCK 01", "Test")
        val day1 = repository.dashboardDataFlow.first().activePlan!!.days.first { it.dayOfWeek == 1 }
        val originalPlanExNames = day1.exercises.map { it.name }

        val started = repository.startWorkoutForDay(day1.id, fakeClock.today()) as StartWorkoutResult.OpenSession
        val initialSession = repository.observeSessionRecord(started.sessionId).first()!!
        val firstSnap = initialSession.exerciseSnapshots[0]
        val secondSnap = initialSession.exerciseSnapshots[1]

        // Skip exercise 0, replace exercise 1, and add a new exercise mid-workout
        repository.toggleExerciseSkipped(firstSnap.id, skipped = true)
        repository.replaceSessionExercise(
            snapshotId = secondSnap.id,
            newName = "Cable Woodchop",
            newMuscleGroup = "CORE",
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultWeight = 20.0,
            weightUnit = WeightUnit.KG,
            restSeconds = 60,
            catalogExerciseId = "cable_woodchop",
        )
        repository.addExerciseToActiveSession(
            sessionId = started.sessionId,
            name = "Pallof Press",
            muscleGroup = "CORE",
            targetSets = 3,
            targetReps = 12,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultWeight = 15.0,
            weightUnit = WeightUnit.KG,
            restSeconds = 60,
            catalogExerciseId = "pallof_press",
        )

        val updatedSession = repository.observeSessionRecord(started.sessionId).first()!!
        assertEquals(1, updatedSession.skippedExercisesCount)
        assertTrue(updatedSession.exerciseSnapshots[0].isSkipped)
        assertEquals("Cable Woodchop", updatedSession.exerciseSnapshots[1].exerciseName)
        assertEquals(originalPlanExNames.size + 1, updatedSession.exerciseSnapshots.size)
        assertEquals("Pallof Press", updatedSession.exerciseSnapshots.last().exerciseName)

        // Verify underlying WorkoutPlan day was NEVER altered by mid-workout adaptations!
        val day1After = repository.dashboardDataFlow.first().activePlan!!.days.first { it.dayOfWeek == 1 }
        assertEquals(originalPlanExNames, day1After.exercises.map { it.name })

        // Verify local JSON export produces structured v5 snapshot
        val json = repository.exportLocalBackupJson()
        assertTrue(json.contains("\"schemaVersion\": 5"))
        assertTrue(json.contains("BLOCK 01"))
    }

    @Test
    fun `TRAINING 2_0 - Anatomical catalog integrity, 60 verified media mappings, and typo-tolerant fuzzy search`() {
        val presets = com.example.domain.model.ExerciseReferenceCatalog.presetExercises
        val media = com.example.domain.model.ExerciseReferenceCatalog.mediaMappings
        assertEquals(60, presets.size)
        assertEquals(60, media.size)
        assertEquals(60, presets.map { it.id }.toSet().size)
        assertTrue(media.all { it.verificationStatus == com.example.domain.model.MediaVerificationStatus.VERIFIED_MATCH })

        // Strictly anatomical primary groups (NO Push, Pull, Upper, Lower, Recovery) — 10 balanced exercises per group
        val validGroups = com.example.domain.model.PresetMuscleGroup.entries.map { it.name }.toSet()
        assertTrue(presets.all { it.primaryGroup in validGroups })
        validGroups.forEach { group ->
            assertEquals("Expected 10 exercises in $group", 10, presets.count { it.primaryGroup == group })
        }
        assertEquals(20, com.example.domain.model.PresetMuscleSubgroup.entries.size)

        // Every alternativeId must resolve to an existing preset exercise
        val allIds = presets.map { it.id }.toSet()
        assertTrue(presets.all { ex -> ex.alternativeIds.all { alt -> alt in allIds } })

        // Typo-tolerant search verification
        val squat = presets.first { it.id == "high_bar_back_squat" }
        val bench = presets.first { it.id == "barbell_bench_press" }
        assertTrue(com.example.feature.destinations.matchesFuzzyQuery(squat, "sqaut"))
        assertTrue(com.example.feature.destinations.matchesFuzzyQuery(bench, "bnch"))
        assertTrue(com.example.feature.destinations.matchesFuzzyQuery(bench, "middle chest"))
    }

    @Test
    fun `Bug 1, 3, 4, 5 & 6 - empty day guard, honest cancelled & idle duration, template fidelity, set edit, and JSON round-trip`() = runTest {
        // Bug 4 & 5: Verify all 3 templates match exact advertised training days & strictly anatomical muscle tags
        val forbiddenNonAnatomical = setOf("PUSH", "PULL", "UPPER", "LOWER", "RECOVERY", "FULL BODY")
        listOf(
            TrainingRepository.PlanTemplate.ATHLETIC_5 to 5,
            TrainingRepository.PlanTemplate.UPPER_LOWER_4 to 4,
            TrainingRepository.PlanTemplate.FULL_BODY_3 to 3,
        ).forEach { (template, expectedTrainingDays) ->
            repository.createStandardAthleticPlan("CHECK ${template.name}", "Audit", template = template)
            val plan = repository.dashboardDataFlow.first().activePlan!!
            assertEquals("Training days mismatch for $template", expectedTrainingDays, plan.days.count { !it.isRestDay })
            assertTrue("Every non-rest day must have exercises", plan.days.filter { !it.isRestDay }.all { it.exercises.isNotEmpty() })
            plan.days.forEach { day ->
                day.muscleGroups.forEach { mg ->
                    assertTrue("Non-anatomical muscle tag found: $mg", mg.uppercase() !in forbiddenNonAnatomical)
                }
            }
        }

        // Bug 1 & 6: Blank scratch day (0 exercises) must be rejected by startWorkoutForDay
        val scratchId = repository.createBlankScratchPlan("EMPTY GUARD PLAN", "Scratch")
        val scratchPlan = repository.dashboardDataFlow.first().activePlan!!
        assertEquals(scratchId, scratchPlan.id)
        val emptyMonday = scratchPlan.days.first { it.dayOfWeek == 1 }
        val startEmpty = repository.startWorkoutForDay(emptyMonday.id, fakeClock.today())
        assertTrue("Starting a 0-exercise day must return Error", startEmpty is StartWorkoutResult.Error)

        // Add an exercise WITH notes, duplicate plan, archive original
        repository.addPlannedExerciseToDay(
            workoutDayId = emptyMonday.id,
            name = "Barbell Bench Press",
            muscleGroup = "CHEST",
            targetSets = 3,
            targetReps = 6,
            loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
            defaultWeight = 80.0,
            weightUnit = WeightUnit.KG,
            restSeconds = 120,
            catalogExerciseId = "barbell_bench_press",
            notes = "Pause 1s on chest",
        )
        val duplicatedPlanId = repository.duplicatePlan(scratchId, "EMPTY GUARD PLAN COPY")
        assertTrue(duplicatedPlanId != null && duplicatedPlanId > 0L)
        repository.setPlanArchived(scratchId, archived = true)
        val afterArchive = repository.dashboardDataFlow.first().allPlans
        assertTrue(afterArchive.first { it.id == scratchId }.isArchived)

        // Start session on duplicated plan -> log set -> inline edit set -> cancel -> verify durationSeconds == null (Bug 3)
        repository.activateExistingPlan(duplicatedPlanId!!)
        val dupMonday = repository.dashboardDataFlow.first().activePlan!!.days.first { it.dayOfWeek == 1 }
        assertEquals("Pause 1s on chest", dupMonday.exercises.first().notes)

        val cancelledStart = repository.startWorkoutForDay(dupMonday.id, fakeClock.today()) as StartWorkoutResult.OpenSession
        val snap = repository.observeSessionRecord(cancelledStart.sessionId).first()!!.exerciseSnapshots.first()
        val setId = repository.logSet(cancelledStart.sessionId, snap.id, 6, 80.0, WeightUnit.KG, ExerciseLoadType.EXTERNAL_WEIGHT, false)
        repository.updateCompletedSet(setId, reps = 7, weight = 82.5, weightUnit = WeightUnit.KG, isPersonalRecord = true)
        val editedSet = repository.observeSessionRecord(cancelledStart.sessionId).first()!!.exerciseSnapshots.first().completedSets.first()
        assertEquals(7, editedSet.reps)
        assertEquals(82.5, editedSet.weight!!, 0.01)
        assertTrue(editedSet.isPersonalRecord)

        fakeClock.currentMillis += 10_500_000L // +2h 55m idle before cancel!
        repository.cancelSession(cancelledStart.sessionId)
        val cancelledRec = repository.observeSessionRecord(cancelledStart.sessionId).first()!!
        assertEquals(SessionStatus.CANCELLED, cancelledRec.status)
        assertEquals("Cancelled session must never record inflated duration", null, cancelledRec.durationSeconds)

        // Start a completed session with 2h idle gap after last set -> duration capped to active span + 60s
        val completedStart = repository.startWorkoutForDay(dupMonday.id, fakeClock.today()) as StartWorkoutResult.OpenSession
        val snap2 = repository.observeSessionRecord(completedStart.sessionId).first()!!.exerciseSnapshots.first()
        fakeClock.currentMillis += 300_000L // +5 min active
        repository.logSet(completedStart.sessionId, snap2.id, 6, 85.0, WeightUnit.KG, ExerciseLoadType.EXTERNAL_WEIGHT, true)
        fakeClock.currentMillis += 7_200_000L // +2 hours forgot to tap Finish
        repository.completeSession(completedStart.sessionId)
        val completedRec = repository.observeSessionRecord(completedStart.sessionId).first()!!
        assertEquals(360L, completedRec.durationSeconds) // 5 min active + 60s cool-down cap, NOT 2h 5m!

        // Full JSON Export -> Clear All -> Restore Round-Trip (and assert zero credential fields exported)
        val exported = repository.exportLocalBackupJson()
        assertTrue("Export must never contain passwordHash", !exported.contains("passwordHash"))
        assertTrue("Export must never contain recoveryHash", !exported.contains("recoveryHash"))

        repository.clearAllData()
        assertTrue(repository.dashboardDataFlow.first().allPlans.isEmpty())
        assertTrue(repository.dashboardDataFlow.first().allSessions.isEmpty())

        val restoreResult = repository.importLocalBackupJson(exported)
        assertTrue(restoreResult is com.example.domain.model.BackupRestoreResult.Success)
        val restored = repository.dashboardDataFlow.first()
        assertTrue(restored.allPlans.any { it.name == "EMPTY GUARD PLAN COPY" })
        assertEquals(2, restored.allSessions.size)
        val restoredMonday = restored.allPlans.first { it.name == "EMPTY GUARD PLAN COPY" }.days.first { it.dayOfWeek == 1 }
        assertEquals("Pause 1s on chest", restoredMonday.exercises.first().notes)

        // Malformed JSON must fail cleanly without crashing or corrupting state
        val badRestore = repository.importLocalBackupJson("{not valid json")
        assertTrue(badRestore is com.example.domain.model.BackupRestoreResult.Error)
    }
}
