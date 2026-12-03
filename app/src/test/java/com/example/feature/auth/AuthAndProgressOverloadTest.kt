package com.example.feature.auth

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.security.PasswordHasher
import com.example.core.time.ClockProvider
import com.example.core.time.TrainingDate
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.local.TrainingDatabase
import com.example.data.local.WeightUnit
import com.example.data.repository.TrainingRepository
import com.example.domain.model.AuthResult
import com.example.domain.model.CompletedSetRecord
import com.example.domain.model.SessionExerciseSnapshot
import com.example.domain.model.WorkoutSessionRecord
import com.example.domain.usecase.OverloadStatus
import com.example.domain.usecase.ProgressiveOverloadAndHistoryCalculators
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthAndProgressOverloadTest {

    private lateinit var db: TrainingDatabase
    private lateinit var repository: TrainingRepository

    private val fixedClock = object : ClockProvider {
        override fun today(): TrainingDate = TrainingDate(2026, 11, 30)
        override fun currentHourOfDay(): Int = 10
        override fun currentTimeMillis(): Long = 1_796_050_000_000L
        override fun timeZoneId(): String = "UTC"
    }

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TrainingRepository(dao = db.trainingDao(), clock = fixedClock)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `PasswordHasher validates Gmail strictly and hashes with unique random salts`() {
        assertNull(PasswordHasher.validateGmail("athlete.pro@gmail.com"))
        assertNull(PasswordHasher.validateGmail("  USER+1@GMAIL.COM  "))
        assertNotNull(PasswordHasher.validateGmail("user@yahoo.com"))
        assertNotNull(PasswordHasher.validateGmail("not-an-email"))
        assertNotNull(PasswordHasher.validateGmail(""))

        assertNull(PasswordHasher.validatePassword("StrongPass1"))
        assertNotNull(PasswordHasher.validatePassword("short1"))
        assertNotNull(PasswordHasher.validatePassword("onlyletters"))
        assertNotNull(PasswordHasher.validatePassword("12345678"))

        val h1 = PasswordHasher.hashPassword("SecretPass99")
        val h2 = PasswordHasher.hashPassword("SecretPass99")
        assertNotEquals("Salts must be uniquely generated", h1.saltBase64, h2.saltBase64)
        assertNotEquals("Hashes must differ with unique salts", h1.hashBase64, h2.hashBase64)
        assertTrue(PasswordHasher.verifyPassword("SecretPass99", h1.hashBase64, h1.saltBase64))
        assertFalse(PasswordHasher.verifyPassword("WrongPass99", h1.hashBase64, h1.saltBase64))
    }

    @Test
    fun `First launch stays clean slate with zero random data and full Gmail sign-up, onboarding, sign-out, sign-in works`() = runTest {
        repository.initializeIfNeeded()

        val initialRaw = repository.dashboardDataFlow.first()
        assertFalse(initialRaw.userProfile.isLoggedIn)
        assertFalse(initialRaw.userProfile.onboardingCompleted)
        assertEquals(WeightUnit.KG, initialRaw.userProfile.preferredUnit)
        assertTrue("Clean launch must not seed random plans", initialRaw.allPlans.isEmpty())
        assertTrue("Clean launch must not seed random sessions", initialRaw.allSessions.isEmpty())

        // Non-Gmail rejected
        val badEmail = repository.signUpWithGmail("Alex", "alex@outlook.com", "Strength123")
        assertTrue(badEmail is AuthResult.Error)

        // Valid Gmail sign-up
        val signUp = repository.signUpWithGmail("Hamza", "Hamza.Lift@gmail.com", "Strength123")
        assertTrue(signUp is AuthResult.Success)
        assertTrue((signUp as AuthResult.Success).needsOnboarding)

        // Duplicate Gmail blocked
        val dup = repository.signUpWithGmail("Hamza", "hamza.lift@gmail.com", "OtherPass123")
        assertTrue(dup is AuthResult.Error)

        // Complete guided onboarding with 3-day full body & KG default
        repository.completeOnboarding(
            displayName = "Hamza",
            preferredUnit = WeightUnit.KG,
            selectedTemplate = TrainingRepository.PlanTemplate.FULL_BODY_3,
            buildFromScratch = false,
            customPlanName = "MY FIRST SPLIT",
        )
        val afterSetup = repository.dashboardDataFlow.first()
        assertTrue(afterSetup.userProfile.isLoggedIn)
        assertTrue(afterSetup.userProfile.onboardingCompleted)
        assertEquals("hamza.lift@gmail.com", afterSetup.userProfile.email)
        assertEquals("MY FIRST SPLIT", afterSetup.activePlan?.name)

        // Sign out -> locked out; wrong password rejected; right password restores session
        repository.signOut()
        assertFalse(repository.observeUserProfile().first()!!.isLoggedIn)

        val wrongPw = repository.signInWithGmail("hamza.lift@gmail.com", "WrongPass999")
        assertTrue(wrongPw is AuthResult.Error)

        val goodSignIn = repository.signInWithGmail("hamza.lift@gmail.com", "Strength123")
        assertTrue(goodSignIn is AuthResult.Success)
        assertFalse((goodSignIn as AuthResult.Success).needsOnboarding)
        assertTrue(repository.observeUserProfile().first()!!.isLoggedIn)

        // Set recovery phrase, sign out, reject wrong phrase, then reset password offline & sign in with new password
        val setRec = repository.updateRecoveryPhrase("Iron2026")
        assertTrue(setRec is AuthResult.Success)
        repository.signOut()

        val wrongRecovery = repository.resetPasswordWithRecovery(
            gmail = "hamza.lift@gmail.com",
            recoveryCode = "WrongPhrase",
            newPassword = "NewPass2026",
        )
        assertTrue(wrongRecovery is AuthResult.Error)

        val okRecovery = repository.resetPasswordWithRecovery(
            gmail = "hamza.lift@gmail.com",
            recoveryCode = "Iron2026",
            newPassword = "NewPass2026",
        )
        assertTrue(okRecovery is AuthResult.Success)

        val oldPwFail = repository.signInWithGmail("hamza.lift@gmail.com", "Strength123")
        assertTrue(oldPwFail is AuthResult.Error)

        val newPwOk = repository.signInWithGmail("hamza.lift@gmail.com", "NewPass2026")
        assertTrue(newPwOk is AuthResult.Success)
    }

    @Test
    fun `Progressive Overload accurately detects weight gains, rep gains, steady, deload, and baseline`() {
        val s1 = makeSession(
            id = 1L,
            date = TrainingDate(2026, 11, 20),
            completedAt = 1000L,
            snapshots = listOf(
                makeSnap(1L, 1L, "Barbell Bench Press", "CHEST", 80.0, 6),
                makeSnap(2L, 1L, "Romanian Deadlift", "LEGS", 100.0, 8),
                makeSnap(3L, 1L, "Strict Pull-Up", "BACK", null, 8, ExerciseLoadType.BODYWEIGHT),
            ),
        )
        val s2 = makeSession(
            id = 2L,
            date = TrainingDate(2026, 11, 27),
            completedAt = 2000L,
            snapshots = listOf(
                makeSnap(4L, 2L, "Barbell Bench Press", "CHEST", 85.0, 6), // +5 KG -> PROGRESSED
                makeSnap(5L, 2L, "Romanian Deadlift", "LEGS", 100.0, 8), // MATCHED -> STEADY
                makeSnap(6L, 2L, "Strict Pull-Up", "BACK", null, 10, ExerciseLoadType.BODYWEIGHT), // +2 REPS -> PROGRESSED
                makeSnap(7L, 2L, "Dumbbell Lateral Raise", "SHOULDERS", 12.5, 15), // FIRST LOG -> BASELINE
            ),
        )

        val summary = ProgressiveOverloadAndHistoryCalculators.calculateProgressiveOverload(
            allSessions = listOf(s1, s2),
            preferredUnit = WeightUnit.KG,
        )

        assertEquals(2, summary.progressedCount)
        assertEquals(1, summary.steadyCount)
        assertEquals(0, summary.deloadCount)
        assertEquals(1, summary.baselineCount)

        val bench = summary.items.first { it.exerciseName == "Barbell Bench Press" }
        assertEquals(OverloadStatus.PROGRESSED, bench.status)
        assertEquals("+5 KG", bench.deltaLabel)
        assertEquals("80 KG × 6", bench.previousSummary)
        assertEquals("85 KG × 6", bench.latestSummary)

        val pullup = summary.items.first { it.exerciseName == "Strict Pull-Up" }
        assertEquals(OverloadStatus.PROGRESSED, pullup.status)
        assertEquals("+2 REPS", pullup.deltaLabel)

        val lateral = summary.items.first { it.exerciseName == "Dumbbell Lateral Raise" }
        assertEquals(OverloadStatus.BASELINE, lateral.status)
        assertEquals("FIRST LOG", lateral.deltaLabel)
    }

    @Test
    fun `Week-wise, Month-wise, and Calendar History accurately group workouts and inspect specific dates`() {
        val today = TrainingDate(2026, 11, 30) // Monday
        val octSession = makeSession(1L, TrainingDate(2026, 10, 28), 1000L, listOf(makeSnap(1L, 1L, "Squat", "LEGS", 100.0, 5)))
        val lastWeekSession = makeSession(2L, TrainingDate(2026, 11, 25), 2000L, listOf(makeSnap(2L, 2L, "Bench", "CHEST", 80.0, 6)))
        val thisWeekSession = makeSession(3L, TrainingDate(2026, 11, 30), 3000L, listOf(makeSnap(3L, 3L, "Row", "BACK", 75.0, 8)))

        val all = listOf(octSession, lastWeekSession, thisWeekSession)

        // Week-wise grouping
        val weeks = ProgressiveOverloadAndHistoryCalculators.groupSessionsByWeek(all, today)
        assertEquals(3, weeks.size)
        assertEquals("THIS WEEK", weeks[0].titleLabel)
        assertEquals("LAST WEEK", weeks[1].titleLabel)
        assertEquals(1, weeks[0].completedCount)

        // Month-wise grouping
        val months = ProgressiveOverloadAndHistoryCalculators.groupSessionsByMonth(all)
        assertEquals(2, months.size)
        assertEquals("NOVEMBER 2026", months[0].monthLabel)
        assertEquals(2, months[0].completedCount)
        assertEquals("OCTOBER 2026", months[1].monthLabel)
        assertEquals(1, months[1].completedCount)

        // Interactive Calendar grid for November 2026 (Nov 1 2026 is Sunday -> 6 leading blanks, 30 days)
        val cells = ProgressiveOverloadAndHistoryCalculators.buildMonthCalendarCells(2026, 11, today, all)
        assertEquals(0, cells.size % 7)
        val nov25Cell = cells.first { it.date == TrainingDate(2026, 11, 25) }
        val nov26Cell = cells.first { it.date == TrainingDate(2026, 11, 26) }
        assertEquals(1, nov25Cell.completedCount)
        assertEquals(0, nov26Cell.completedCount)

        // Specific date lookup
        val onNov25 = ProgressiveOverloadAndHistoryCalculators.sessionsForDate(all, TrainingDate(2026, 11, 25))
        assertEquals(1, onNov25.size)
        assertEquals("Bench", onNov25.first().exerciseSnapshots.first().exerciseName)
        assertTrue(ProgressiveOverloadAndHistoryCalculators.sessionsForDate(all, TrainingDate(2026, 11, 26)).isEmpty())
    }

    @Test
    fun `Built-in Test Account signs in out of the box with rich randomized 5-week data and keeps personal sign-ups spotless`() = runTest {
        repository.initializeIfNeeded()

        // First launch stays clean and reports no personal accounts yet
        assertFalse(repository.hasAnyRegisteredAccount())
        assertTrue(repository.dashboardDataFlow.first().allSessions.isEmpty())

        // Manual sign-in with the built-in Test Account credentials succeeds immediately
        val demoSignIn = repository.signInWithGmail(
            com.example.data.local.SampleDataSeeder.TEST_ACCOUNT_EMAIL,
            com.example.data.local.SampleDataSeeder.TEST_ACCOUNT_PASSWORD,
        )
        assertTrue(demoSignIn is AuthResult.Success)
        assertFalse((demoSignIn as AuthResult.Success).needsOnboarding)

        val demoData = repository.dashboardDataFlow.first()
        assertTrue(demoData.userProfile.isLoggedIn)
        assertTrue(demoData.userProfile.isSampleDataActive)
        assertEquals(com.example.data.local.SampleDataSeeder.TEST_ACCOUNT_EMAIL, demoData.userProfile.email)
        assertEquals(2, demoData.allPlans.size)
        assertTrue("Expected rich multi-week history (>= 12 sessions)", demoData.allSessions.size >= 12)
        assertTrue("Expected week-specific schedule override seeded", demoData.weeklyOverrides.isNotEmpty())
        assertTrue(
            "Today must remain unlogged so user can immediately start today's workout",
            demoData.allSessions.none { it.scheduledDate == fixedClock.today() },
        )

        // Signing out and creating a brand-new personal account wipes demo sample data cleanly
        repository.signOut()
        val personalSignUp = repository.signUpWithGmail("New User", "real.athlete@gmail.com", "Personal2026")
        assertTrue(personalSignUp is AuthResult.Success)
        val personalData = repository.dashboardDataFlow.first()
        assertFalse(personalData.userProfile.isSampleDataActive)
        assertTrue("Personal account must start with 0 sample plans", personalData.allPlans.isEmpty())
        assertTrue("Personal account must start with 0 sample sessions", personalData.allSessions.isEmpty())
    }

    private fun makeSession(
        id: Long,
        date: TrainingDate,
        completedAt: Long,
        snapshots: List<SessionExerciseSnapshot>,
    ): WorkoutSessionRecord = WorkoutSessionRecord(
        id = id,
        sourcePlanId = 1L,
        sourceWorkoutDayId = 1L,
        scheduledDate = date,
        title = "SESSION $id",
        muscleGroups = listOf("CHEST"),
        heroImageKey = "strength",
        status = SessionStatus.COMPLETED,
        startedAtMillis = completedAt - 1800_000L,
        completedAtMillis = completedAt,
        durationSeconds = 1800L,
        currentExerciseIndex = 0,
        exerciseSnapshots = snapshots,
        isSampleData = false,
    )

    private fun makeSnap(
        id: Long,
        sessionId: Long,
        name: String,
        muscle: String,
        weight: Double?,
        reps: Int,
        loadType: ExerciseLoadType = ExerciseLoadType.EXTERNAL_WEIGHT,
    ): SessionExerciseSnapshot = SessionExerciseSnapshot(
        id = id,
        sessionId = sessionId,
        exerciseName = name,
        muscleGroup = muscle,
        targetSets = 3,
        targetReps = reps,
        loadType = loadType,
        defaultWeight = weight,
        weightUnit = WeightUnit.KG,
        sortOrder = 0,
        completedSets = listOf(
            CompletedSetRecord(
                id = id * 10,
                sessionId = sessionId,
                sessionExerciseId = id,
                setNumber = 1,
                reps = reps,
                weight = weight,
                weightUnit = WeightUnit.KG,
                loadType = loadType,
                isPersonalRecord = false,
                completedAtMillis = 1000L,
            ),
        ),
    )
}
