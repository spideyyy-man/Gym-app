package com.example.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.designsystem.EditorialStaggerReveal
import com.example.core.designsystem.TrainingSecondaryButton
import com.example.core.time.TrainingDate
import com.example.domain.model.RecentActivityFilter
import com.example.domain.model.TodayHeroState
import com.example.feature.home.components.GettingStartedJourneyCard
import com.example.feature.home.components.MotivationalQuoteCarousel
import com.example.feature.home.components.NextStepGuideStrip
import com.example.feature.home.components.PersonalHeaderSection
import com.example.feature.home.components.RecentActivitySection
import com.example.feature.home.components.TodayWorkoutHeroSection
import com.example.feature.home.components.WeeklyTimelineSection
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme

/**
 * TRAINING 2.0 Home Dashboard Screen.
 *
 * Clear, distraction-free athletic hierarchy:
 * 1. Personal Header (Date, Greeting, Notifications, Profile)
 * 2. Curated Motivational Quote Carousel (3s auto-advancing infinite loop, photo-free)
 * 3. Today's Workout Status & Primary Action (with zero-exercise incomplete day guard & no live timer)
 * 4. Weekly Training Schedule (7-day interactive strip + selected day brief)
 * 5. Recent Workout History (clean chronological sessions)
 */
@Composable
fun HomeDashboardScreen(
    uiState: HomeUiState,
    onRefreshClock: () -> Unit,
    onProfileClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onStartWorkout: (workoutDayId: Long, scheduledDate: TrainingDate) -> Unit,
    onResumeWorkout: (sessionId: Long) -> Unit,
    onViewSummary: (sessionId: Long) -> Unit,
    onCreateFirstPlan: () -> Unit,
    onDismissConflict: () -> Unit,
    onSelectDate: (TrainingDate) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpToToday: () -> Unit,
    onOpenAnalytics: (metricFocus: String) -> Unit,
    onSelectRecentFilter: (RecentActivityFilter) -> Unit,
    onViewAllHistory: () -> Unit,
    onOpenWorkoutLog: () -> Unit = {},
    onQuoteIndexChanged: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val lifecycleOwner = LocalLifecycleOwner.current
    var showNotificationsSheet by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshClock()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        onRefreshClock()
    }

    Box(
        modifier = modifier
            .fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        when (uiState) {
            HomeUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .testTag("home_loading_state"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = colors.accent,
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.brand_wordmark),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.secondaryText,
                        )
                    }
                }
            }

            is HomeUiState.Error -> {
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(24.dp)
                        .testTag("home_error_state"),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.state_error_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.primaryText,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = uiState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondaryText,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    TrainingSecondaryButton(
                        text = stringResource(R.string.action_retry),
                        onClick = onRefreshClock,
                        modifier = Modifier.testTag("home_error_retry_button"),
                    )
                }
            }

            is HomeUiState.Ready -> {
                uiState.activeSessionConflict?.let { conflict ->
                    AlertDialog(
                        onDismissRequest = onDismissConflict,
                        containerColor = colors.elevatedSurface,
                        title = {
                            Text(
                                text = "ACTIVE WORKOUT IN PROGRESS",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.primaryText,
                            )
                        },
                        text = {
                            Text(
                                text = "\"${conflict.activeSessionTitle}\" is currently active. Resume and finish or cancel it before starting another workout.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.secondaryText,
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    onDismissConflict()
                                    onResumeWorkout(conflict.activeSessionId)
                                },
                                modifier = Modifier.testTag("conflict_resume_button"),
                            ) {
                                Text("RESUME ACTIVE", color = colors.accent)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = onDismissConflict) {
                                Text("DISMISS", color = colors.secondaryText)
                            }
                        },
                    )
                }

                if (showNotificationsSheet) {
                    val todayStatusLine = when (val hero = uiState.heroState) {
                        is TodayHeroState.Scheduled -> "Scheduled today: ${hero.workoutDay.title} (${hero.exerciseCount} exercises)"
                        is TodayHeroState.InProgress -> "In progress: ${hero.session.title} (${hero.completedExercisesCount}/${hero.totalExercisesCount} exercises · ${hero.totalSetsLogged} sets)"
                        is TodayHeroState.Completed -> "Completed today: ${hero.session.title} · ${hero.totalSetsCount} sets logged"
                        is TodayHeroState.RestDay -> "Today is a scheduled recovery day."
                        is TodayHeroState.IncompleteDay -> "${hero.workoutDay.title} needs exercises added before starting."
                        is TodayHeroState.Missed -> "Missed ${hero.missedWorkoutDay.title} — still available to log."
                        is TodayHeroState.NoPlan -> "No weekly plan active yet — build one in Plans."
                    }
                    val consistencyText = uiState.performance.consistencyPercent?.let { " · $it% consistency" } ?: ""
                    val weeklyLine = "This week: ${uiState.performance.completedSessionsThisWeek} completed session(s)$consistencyText"
                    val latestPrLine = uiState.recentActivity
                        .firstOrNull { it.personalRecordCount > 0 }
                        ?.let { "Recent PRs: ${it.personalRecordCount} personal record(s) in ${it.title}" }
                        ?: "Total sessions in logbook: ${uiState.totalHistoryCount}"

                    AlertDialog(
                        onDismissRequest = { showNotificationsSheet = false },
                        containerColor = colors.elevatedSurface,
                        modifier = Modifier.testTag("home_notifications_dialog"),
                        title = {
                            Text(
                                text = "TRAINING BRIEFING",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.primaryText,
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "TODAY'S READINESS",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.accent,
                                )
                                Text(
                                    text = todayStatusLine,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.primaryText,
                                )
                                Text(
                                    text = weeklyLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                )
                                Text(
                                    text = latestPrLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = { showNotificationsSheet = false },
                                modifier = Modifier.testTag("home_notifications_dismiss_button"),
                            ) {
                                Text("GOT IT", color = colors.accent)
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    showNotificationsSheet = false
                                    onOpenAnalytics("overview")
                                },
                                modifier = Modifier.testTag("home_notifications_progress_button"),
                            ) {
                                Text("VIEW PROGRESS", color = colors.secondaryText)
                            }
                        },
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()
                        .statusBarsPadding()
                        .testTag("home_dashboard_scroll"),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 44.dp),
                ) {
                    // Section A — Personal Header
                    item(key = "section_header") {
                        PersonalHeaderSection(
                            header = uiState.header,
                            onProfileClick = onProfileClick,
                            onNotificationsClick = {
                                onNotificationsClick()
                                showNotificationsSheet = true
                            },
                        )
                    }

                    // Section B — Borderless Immersive Motivational Quote Canvas (3s infinite loop)
                    item(key = "section_quotes") {
                        Spacer(modifier = Modifier.height(2.dp))
                        MotivationalQuoteCarousel(
                            onQuoteIndexChanged = onQuoteIndexChanged,
                        )
                    }

                    // Section C — Today's Workout Status & Action (immediately above the fold)
                    item(key = "section_today_hero") {
                        Spacer(modifier = Modifier.height(8.dp))
                        TodayWorkoutHeroSection(
                            heroState = uiState.heroState,
                            startButtonState = uiState.startButtonState,
                            onStartWorkout = onStartWorkout,
                            onResumeSession = onResumeWorkout,
                            onViewSummary = onViewSummary,
                            onOpenPlans = onCreateFirstPlan,
                            onSwitchWorkout = onOpenWorkoutLog,
                        )
                    }

                    // Section C2 — Smart "What To Do Next" Guided Coach Strip (only when non-redundant with Today Hero)
                    if (uiState.heroState !is TodayHeroState.Scheduled) {
                        item(key = "section_next_step_guide") {
                            Spacer(modifier = Modifier.height(12.dp))
                            NextStepGuideStrip(
                                heroState = uiState.heroState,
                                totalHistoryCount = uiState.totalHistoryCount,
                                onStartWorkout = onStartWorkout,
                                onResumeWorkout = onResumeWorkout,
                                onViewSummary = onViewSummary,
                                onOpenPlans = onCreateFirstPlan,
                                onOpenWorkoutLog = onOpenWorkoutLog,
                                onOpenProgress = { onOpenAnalytics("overview") },
                            )
                        }
                    }

                    // Section C3 — Beginner 3-Step Getting Started Journey / Rest Day Quick Guide
                    item(key = "section_getting_started_journey") {
                        Spacer(modifier = Modifier.height(12.dp))
                        GettingStartedJourneyCard(
                            heroState = uiState.heroState,
                            totalHistoryCount = uiState.totalHistoryCount,
                            onStartWorkout = onStartWorkout,
                            onResumeWorkout = onResumeWorkout,
                            onOpenPlans = onCreateFirstPlan,
                            onOpenWorkoutLog = onOpenWorkoutLog,
                            onOpenProgress = { onOpenAnalytics("overview") },
                        )
                    }

                    // Section D — Weekly Training Schedule
                    item(key = "section_timeline") {
                        Spacer(modifier = Modifier.height(26.dp))
                        EditorialStaggerReveal(staggerIndex = 1, revealKey = "home_timeline") {
                            WeeklyTimelineSection(
                                timeline = uiState.weeklyTimeline,
                                onSelectDate = onSelectDate,
                                onPreviousWeek = onPreviousWeek,
                                onNextWeek = onNextWeek,
                                onJumpToToday = onJumpToToday,
                                onStartWorkout = onStartWorkout,
                                onOpenSession = { sessionId, isInProgress ->
                                    if (isInProgress) {
                                        onResumeWorkout(sessionId)
                                    } else {
                                        onViewSummary(sessionId)
                                    }
                                },
                                onConfigurePlans = onCreateFirstPlan,
                            )
                        }
                    }

                    // Section E — Recent Workout History
                    item(key = "section_recent") {
                        Spacer(modifier = Modifier.height(30.dp))
                        EditorialStaggerReveal(staggerIndex = 2, revealKey = "home_recent") {
                            RecentActivitySection(
                                items = uiState.recentActivity,
                                activeFilter = uiState.activeFilter,
                                totalHistoryCount = uiState.totalHistoryCount,
                                onSelectFilter = onSelectRecentFilter,
                                onOpenSessionDetail = onViewSummary,
                                onViewAllHistory = onViewAllHistory,
                            )
                        }
                    }
                }
            }
        }
    }
}
