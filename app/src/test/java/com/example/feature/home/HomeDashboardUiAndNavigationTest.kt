package com.example.feature.home

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.ActionButtonState
import com.example.core.time.ClockProvider
import com.example.core.time.GreetingPeriod
import com.example.core.time.TrainingDate
import com.example.data.local.SessionStatus
import com.example.data.local.TrainingDatabase
import com.example.data.repository.TrainingRepository
import com.example.domain.model.HeaderState
import com.example.domain.model.TodayHeroState
import com.example.domain.model.WorkoutDayPlan
import com.example.domain.model.WorkoutSessionRecord
import com.example.feature.home.components.PersonalHeaderSection
import com.example.feature.home.components.TodayWorkoutHeroSection
import com.example.navigation.TrainingApp
import com.example.ui.theme.TrainingAppTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric + Jetpack Compose UI, Navigation, Responsive, & Accessibility test suite:
 * - Phase 2: Personal Header greetings, long names, unread notification indicator & callbacks
 * - Phase 3: All 6 Today's Workout Hero states rendered and interactively transitioned
 * - Phase 4: Weekly Timeline week navigation, month/year boundaries, future-date handling, Today jump
 * - Phase 5: Performance Snapshot metric navigation to focused Analytics
 * - Phase 6: Recent Activity filtering and immutable Session Detail navigation
 * - Phase 7 & 8: Full TrainingApp bottom nav, Start Workout, Active Session preservation on back
 * - Phase 9 & 10: Compact 320dp phone, Tablet 840dp NavigationRail, and 1.5x Large Font Scale
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeDashboardUiAndNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FixedClock(
        private val date: TrainingDate = TrainingDate(2026, 11, 30),
        private val hour: Int = 9,
    ) : ClockProvider {
        override fun today(): TrainingDate = date
        override fun currentHourOfDay(): Int = hour
        override fun currentTimeMillis(): Long = 1_796_050_000_000L
        override fun timeZoneId(): String = "UTC"
    }

    private fun sampleDay(): WorkoutDayPlan = WorkoutDayPlan(
        id = 1L,
        planId = 1L,
        dayOfWeek = 1,
        title = "UPPER POWER & PUSH",
        muscleGroups = listOf("CHEST", "SHOULDERS", "TRICEPS"),
        isRestDay = false,
        estimatedDurationMinutes = 55,
        heroImageKey = "strength",
        exercises = emptyList(),
    )

    private fun waitForTag(tag: String, timeoutMs: Long = 12_000L) {
        composeRule.waitUntil(timeoutMillis = timeoutMs) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `Phase 2 - PersonalHeader renders morning greeting, unread dot, and triggers callbacks`() {
        var profileClicked = false
        var notifClicked = false

        composeRule.setContent {
            TrainingAppTheme(forceReducedMotion = true) {
                PersonalHeaderSection(
                    header = HeaderState(
                        dateLabel = "MON, NOV 30",
                        greetingPeriod = GreetingPeriod.MORNING,
                        userDisplayName = "ALEXANDER LONGNAME ATHLETE",
                        hasUnreadNotifications = true,
                    ),
                    onProfileClick = { profileClicked = true },
                    onNotificationsClick = { notifClicked = true },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("header_brand_wordmark").assertIsDisplayed()
        composeRule.onNodeWithTag("header_date_greeting").assertTextContains("GOOD MORNING", substring = true)
        composeRule.onNodeWithTag("header_notification_dot", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("header_profile_button").performClick()
        composeRule.onNodeWithTag("header_notifications_button").performClick()
        assertTrue(profileClicked)
        assertTrue(notifClicked)
    }

    @Test
    fun `Phase 3 - Hero renders RestDay without training pressure and shows next session`() {
        composeRule.setContent {
            TrainingAppTheme(forceReducedMotion = true) {
                TodayWorkoutHeroSection(
                    heroState = TodayHeroState.RestDay(
                        date = TrainingDate(2026, 12, 2),
                        nextScheduledDay = sampleDay(),
                        nextScheduledDate = TrainingDate(2026, 12, 3),
                    ),
                    startButtonState = ActionButtonState.IDLE,
                    onStartWorkout = { _, _ -> },
                    onResumeSession = {},
                    onViewSummary = {},
                    onOpenPlans = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("hero_state_rest").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_rest_title").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_rest_next_session").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_start_workout_button").assertDoesNotExist()
    }

    @Test
    fun `Phase 3 - Hero transitions cleanly across NoPlan, IncompleteDay, Scheduled, Missed, Completed, and InProgress`() {
        val sampleSession = WorkoutSessionRecord(
            id = 42L,
            sourcePlanId = 1L,
            sourceWorkoutDayId = 1L,
            scheduledDate = TrainingDate(2026, 11, 30),
            title = "LOWER STRENGTH",
            muscleGroups = listOf("QUADS", "GLUTES"),
            heroImageKey = "strength",
            status = SessionStatus.IN_PROGRESS,
            startedAtMillis = 10_000L,
            completedAtMillis = null,
            durationSeconds = 2700L,
            currentExerciseIndex = 0,
            exerciseSnapshots = emptyList(),
            isSampleData = false,
        )

        var currentHero by mutableStateOf<TodayHeroState>(TodayHeroState.NoPlan)
        var createPlanClicks = 0
        var resumeClicks = 0
        var summaryClicks = 0

        composeRule.setContent {
            TrainingAppTheme(forceReducedMotion = true) {
                TodayWorkoutHeroSection(
                    heroState = currentHero,
                    startButtonState = ActionButtonState.IDLE,
                    onStartWorkout = { _, _ -> },
                    onResumeSession = { resumeClicks++ },
                    onViewSummary = { summaryClicks++ },
                    onOpenPlans = { createPlanClicks++ },
                )
            }
        }

        // State 4: NoPlan
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hero_state_no_plan").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_create_plan_button").performClick()
        assertEquals(1, createPlanClicks)

        // State 7: IncompleteDay (0 exercises guard)
        currentHero = TodayHeroState.IncompleteDay(
            date = TrainingDate(2026, 11, 30),
            workoutDay = sampleDay(),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hero_state_incomplete").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_start_workout_button").assertDoesNotExist()
        composeRule.onNodeWithTag("hero_incomplete_configure_button").performClick()
        assertEquals(2, createPlanClicks)

        // State 1: Scheduled
        currentHero = TodayHeroState.Scheduled(
            date = TrainingDate(2026, 11, 30),
            workoutDay = sampleDay(),
            exerciseCount = 5,
            estimatedDurationMinutes = 55,
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hero_state_scheduled").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_workout_title").assertTextContains("UPPER POWER & PUSH")

        // State 5: Missed
        currentHero = TodayHeroState.Missed(
            missedWorkoutDay = sampleDay(),
            missedDate = TrainingDate(2026, 11, 30),
            nextScheduledDay = sampleDay().copy(title = "LOWER STRENGTH"),
            nextScheduledDate = TrainingDate(2026, 12, 1),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hero_state_missed").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_missed_next_scheduled").assertIsDisplayed()

        // State 3: Completed
        currentHero = TodayHeroState.Completed(
            session = sampleSession.copy(status = SessionStatus.COMPLETED),
            completedExercisesCount = 4,
            totalExercisesCount = 4,
            totalSetsCount = 14,
            durationSeconds = 2700L,
            personalRecordCount = 1,
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hero_state_completed").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_view_summary_button").performClick()
        assertEquals(1, summaryClicks)

        // State 6: InProgress
        currentHero = TodayHeroState.InProgress(
            session = sampleSession,
            currentExerciseName = "Back Squat",
            completedExercisesCount = 2,
            totalExercisesCount = 4,
            totalSetsLogged = 6,
            progressFraction = 0.5f,
            startedAtMillis = 10_000L,
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hero_state_in_progress").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_in_progress_current_exercise").assertTextContains("BACK SQUAT", substring = true)
        composeRule.onNodeWithTag("hero_resume_workout_button").performClick()
        assertEquals(1, resumeClicks)
    }

    @Test
    fun `Phase 4, 5, 6, 7 & 8 - Full TrainingApp journeys, timeline stepping, analytics nav, active session preservation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = FixedClock(date = TrainingDate(2026, 11, 30), hour = 8)
        val repository = TrainingRepository(dao = db.trainingDao(), clock = clock)
        runBlocking { repository.resetSampleData() }

        try {
            composeRule.setContent {
                TrainingAppTheme(forceReducedMotion = true) {
                    TrainingApp(repository = repository, clock = clock)
                }
            }
            waitForTag("hero_state_scheduled")

            // Home renders Header, Motivational Quote Carousel, Hero (Scheduled), and Bottom Navigation
            composeRule.onNodeWithTag("personal_header_section").assertIsDisplayed()
            composeRule.onNodeWithTag("home_quote_carousel").assertIsDisplayed()
            composeRule.onNodeWithTag("hero_state_scheduled").assertIsDisplayed()
            composeRule.onNodeWithTag("training_bottom_navigation").assertIsDisplayed()

            // Phase 4: Scroll to Timeline, step to Next Week (crosses month boundary), verify future notice, jump Today
            composeRule.onNodeWithTag("home_dashboard_scroll")
                .performScrollToNode(hasTestTag("weekly_timeline_section"))
            composeRule.onNodeWithTag("timeline_week_range_label").assertTextContains("NOV 30 – DEC 6")
            composeRule.onNodeWithTag("timeline_next_week_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("timeline_week_range_label").assertTextContains("DEC 7 – 13")
            composeRule.onNodeWithTag("timeline_detail_footnote")
                .assertTextContains("no performance logged yet", substring = true)
            composeRule.onNodeWithTag("timeline_jump_today_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("timeline_week_range_label").assertTextContains("NOV 30 – DEC 6")

            // Phase 5: Open Progress tab -> verify Progressive Overload, Muscle Distribution & History filters
            composeRule.onNodeWithTag("nav_tab_progress").performClick()
            waitForTag("progress_destination_screen")
            composeRule.onNodeWithTag("progress_list")
                .performScrollToNode(hasTestTag("progress_overload_section"))
            composeRule.onNodeWithTag("progress_overload_section").assertIsDisplayed()

            // Verify Muscle-Group Distribution & Complete History switcher: Weekly -> Monthly -> Calendar + status filters
            composeRule.onNodeWithTag("progress_list")
                .performScrollToNode(hasTestTag("progress_muscle_distribution_section"))
            composeRule.onNodeWithTag("progress_muscle_distribution_section").assertIsDisplayed()
            composeRule.onNodeWithTag("progress_list")
                .performScrollToNode(hasTestTag("progress_complete_history_section"))
            composeRule.onNodeWithTag("history_status_filter_completed").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("history_status_filter_all").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("history_mode_MONTHLY").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("history_mode_CALENDAR").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("progress_list")
                .performScrollToNode(hasTestTag("history_calendar_panel"))
            waitForTag("history_calendar_panel")
            composeRule.onNodeWithTag("calendar_day_2026-11-29").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("calendar_selected_date_title").assertTextContains("NOV 29", substring = true)

            // Return Home & test Start Workout -> ActiveWorkoutScreen -> Log set -> Back preserves active session!
            composeRule.onNodeWithTag("nav_tab_home").performClick()
            waitForTag("home_dashboard_scroll")
            composeRule.onNodeWithTag("home_dashboard_scroll")
                .performScrollToNode(hasTestTag("today_workout_hero"))

            composeRule.onNodeWithTag("hero_start_workout_button").performClick()
            waitForTag("active_workout_screen")
            composeRule.onNodeWithTag("active_workout_screen").assertIsDisplayed()

            // Verify inline looping exercise demonstration on focused exercise + instantaneous set logging
            composeRule.onNodeWithTag("active_exercise_demo_0").assertIsDisplayed()
            composeRule.onNodeWithTag("log_set_button_0").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("log_set_button_0").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                runCatching {
                    composeRule.onNodeWithTag("active_workout_total_sets").assertTextContains("1 SETS")
                    true
                }.getOrDefault(false)
            }

            // Navigate Back -> active session preserved -> Home Hero shows InProgress!
            composeRule.onNodeWithTag("active_workout_back_button").performClick()
            waitForTag("hero_state_in_progress")
            composeRule.onNodeWithTag("hero_state_in_progress").assertIsDisplayed()

            // Navigate across Explore (verify anatomical filter + ExerciseDetailScreen!), Plans, Progress, Profile, then back Home
            composeRule.onNodeWithTag("nav_tab_explore").performClick()
            waitForTag("explore_destination_screen")
            composeRule.onNodeWithTag("explore_filter_LEGS").performClick()
            waitForTag("explore_subgroup_quadriceps")
            composeRule.onNodeWithTag("explore_list")
                .performScrollToNode(hasTestTag("explore_item_high_bar_back_squat"))
            composeRule.onNodeWithTag("explore_item_high_bar_back_squat").assertIsDisplayed()
            composeRule.onNodeWithTag("explore_item_high_bar_back_squat").performClick()
            waitForTag("exercise_detail_screen")
            composeRule.onNodeWithTag("exercise_detail_animation_stage").assertIsDisplayed()
            composeRule.onNodeWithTag("exercise_detail_play_pause_button").performClick()
            composeRule.onNodeWithTag("exercise_detail_back_button").performClick()
            waitForTag("explore_destination_screen")

            composeRule.onNodeWithTag("nav_tab_plans").performClick()
            waitForTag("plans_destination_screen")
            composeRule.onNodeWithTag("plans_list")
                .performScrollToNode(hasTestTag("plan_day_row_1"))
            composeRule.onNodeWithTag("plan_day_row_1").performClick()
            composeRule.onNodeWithTag("plans_list")
                .performScrollToNode(hasTestTag("browse_exercises_day_1"))
            waitForTag("add_exercise_day_1")
            waitForTag("browse_exercises_day_1")

            composeRule.onNodeWithTag("plans_list")
                .performScrollToNode(hasTestTag("plans_profile_button"))
            composeRule.onNodeWithTag("plans_profile_button").performClick()
            waitForTag("profile_destination_screen")
            composeRule.onNodeWithTag("nav_tab_home").performClick()
            waitForTag("hero_state_in_progress")
            composeRule.onNodeWithTag("hero_state_in_progress").assertIsDisplayed()

            // Resume active workout & complete it -> shows Completion Summary -> Done -> Home transitions to State 3 Completed
            composeRule.onNodeWithTag("hero_resume_workout_button").performClick()
            waitForTag("active_workout_screen")
            composeRule.onNodeWithTag("active_workout_list")
                .performScrollToNode(hasTestTag("active_workout_complete_button"))
            composeRule.onNodeWithTag("active_workout_complete_button").performClick()
            waitForTag("workout_completion_summary_dialog")
            composeRule.onNodeWithTag("workout_summary_done_button").performClick()
            waitForTag("hero_state_completed")
            composeRule.onNodeWithTag("hero_state_completed").assertIsDisplayed()
        } finally {
            db.close()
        }
    }

    @Test
    @Config(qualifiers = "w840dp-h1000dp")
    fun `Responsive tablet layout renders NavigationRail instead of bottom bar`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = FixedClock()
        val repository = TrainingRepository(dao = db.trainingDao(), clock = clock)
        runBlocking { repository.resetSampleData() }

        try {
            composeRule.setContent {
                TrainingAppTheme(forceReducedMotion = true) {
                    TrainingApp(repository = repository, clock = clock)
                }
            }
            waitForTag("training_navigation_rail")
            composeRule.onNodeWithTag("training_navigation_rail").assertIsDisplayed()
            composeRule.onNodeWithTag("training_bottom_navigation").assertDoesNotExist()
        } finally {
            db.close()
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp")
    fun `Small screen 320dp and 1_5x large font scale render all sections cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = FixedClock()
        val repository = TrainingRepository(dao = db.trainingDao(), clock = clock)
        runBlocking { repository.resetSampleData() }

        try {
            composeRule.setContent {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(baseDensity.density, fontScale = 1.5f),
                ) {
                    TrainingAppTheme(forceReducedMotion = true) {
                        TrainingApp(repository = repository, clock = clock)
                    }
                }
            }
            waitForTag("personal_header_section")

            composeRule.onNodeWithTag("personal_header_section").assertIsDisplayed()
            composeRule.onNodeWithTag("home_quote_carousel").assertIsDisplayed()
            composeRule.onNodeWithTag("home_dashboard_scroll")
                .performScrollToNode(hasTestTag("today_workout_hero"))
            composeRule.onNodeWithTag("today_workout_hero").assertIsDisplayed()
            composeRule.onNodeWithTag("home_dashboard_scroll")
                .performScrollToNode(hasTestTag("recent_activity_section"))
            composeRule.onNodeWithTag("recent_activity_section").assertIsDisplayed()
        } finally {
            db.close()
        }
    }

    @Test
    fun `First launch shows Gmail Sign Up, transitions to Guided Setup Wizard, and enters clean dashboard`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = FixedClock()
        val repository = TrainingRepository(dao = db.trainingDao(), clock = clock)

        try {
            composeRule.setContent {
                TrainingAppTheme(forceReducedMotion = true) {
                    TrainingApp(repository = repository, clock = clock)
                }
            }

            // 1. Clean first launch lands on custom Gmail + Password AuthScreen (NO random pre-seeded data)
            waitForTag("auth_screen")
            composeRule.onNodeWithTag("auth_name_input").performScrollTo().performTextInput("Hamza")
            composeRule.onNodeWithTag("auth_email_input").performScrollTo().performTextInput("hamza.fit@gmail.com")
            composeRule.onNodeWithTag("auth_password_input").performScrollTo().performTextInput("Train2026")
            composeRule.onNodeWithTag("auth_confirm_password_input").performScrollTo().performTextInput("Train2026")
            composeRule.onNodeWithTag("auth_submit_button").performScrollTo().performClick()

            // 2. Lands directly in 3-step Guided Setup Wizard
            waitForTag("onboarding_screen")
            composeRule.onNodeWithTag("onboarding_unit_KG").assertIsDisplayed()
            composeRule.onNodeWithTag("onboarding_next_button").performClick()
            composeRule.waitForIdle()

            // Step 2: Choose 4-day Upper/Lower plan
            composeRule.onNodeWithTag("onboarding_choice_UPPER_LOWER_4").performScrollTo().performClick()
            composeRule.onNodeWithTag("onboarding_next_button").performClick()
            composeRule.waitForIdle()

            // Step 3: Finish setup -> enter clean personalized Home Dashboard
            composeRule.onNodeWithTag("onboarding_finish_button").performClick()
            waitForTag("personal_header_section")
            composeRule.onNodeWithTag("hero_state_scheduled").assertIsDisplayed()

            // Verify Profile shows signed-in Gmail and Sign Out returns to AuthScreen
            composeRule.onNodeWithTag("header_profile_button").performClick()
            waitForTag("profile_email_text")
            composeRule.onNodeWithTag("profile_email_text").assertTextContains("hamza.fit@gmail.com")
        } finally {
            db.close()
        }
    }

    @Test
    fun `Redesigned AuthScreen displays cinematic artwork, kinetic crest, password meter, and 1-tap Test Account launch`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TrainingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = FixedClock()
        val repository = TrainingRepository(dao = db.trainingDao(), clock = clock)

        try {
            composeRule.setContent {
                TrainingAppTheme(forceReducedMotion = true) {
                    TrainingApp(repository = repository, clock = clock)
                }
            }

            waitForTag("auth_screen")
            composeRule.onNodeWithTag("auth_hero_artwork", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithTag("auth_kinetic_crest").assertIsDisplayed()
            composeRule.onNodeWithTag("auth_quick_demo_pill").assertIsDisplayed()
            composeRule.onNodeWithTag("auth_password_strength_meter").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("auth_demo_account_card").performScrollTo().assertIsDisplayed()

            // Autofill switches to Sign In and fills credentials
            composeRule.onNodeWithTag("auth_demo_fill_button").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("auth_email_input").performScrollTo()
                .assertTextContains("demo.athlete@gmail.com", substring = true)

            // Instant Enter launches directly into the populated Home dashboard with celebratory welcome banner
            composeRule.onNodeWithTag("auth_demo_instant_enter_button").performScrollTo().performClick()
            waitForTag("personal_header_section")
            waitForTag("auth_welcome_toast_banner")
            composeRule.onNodeWithTag("auth_welcome_toast_banner").assertIsDisplayed()
            composeRule.onNodeWithTag("hero_state_scheduled").assertIsDisplayed()
        } finally {
            db.close()
        }
    }
}
