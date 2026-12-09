package com.example.feature.destinations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.ActionButtonState
import com.example.core.designsystem.AnatomicalExerciseAnimationCanvas
import com.example.core.designsystem.AthleteProfilePillButton
import com.example.core.designsystem.EditorialScreenHeroBanner
import com.example.core.designsystem.EditorialSectionHeader
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingPrimaryButton
import com.example.core.designsystem.TrainingSecondaryButton
import com.example.core.designsystem.pressableScale
import com.example.core.time.ClockProvider
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.repository.DashboardRawData
import com.example.data.repository.TrainingRepository
import com.example.domain.model.ExerciseDefinition
import com.example.domain.model.ExerciseReferenceCatalog
import com.example.domain.model.PresetMuscleGroup
import com.example.domain.model.StartWorkoutResult
import com.example.domain.model.WorkoutDayPlan
import com.example.domain.model.WorkoutSessionRecord
import com.example.domain.usecase.ProgressiveOverloadAndHistoryCalculators
import com.example.domain.usecase.TrainingDashboardCalculators
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.launch

/**
 * TRAINING 2.1 — Dedicated First-Class Workout Logging Destination.
 *
 * Workflow:
 * - If an IN_PROGRESS session exists, opens ActiveWorkoutScreen directly so the athlete can log sets
 *   without friction or duplicate sessions.
 * - Otherwise displays today's effective scheduled workout (resolving week-specific overrides),
 *   scheduled anatomical muscles, selected exercises with animated form previews & previous performance,
 *   inline exercise selection, instant Start Workout CTA, Quick Custom Workout option, and recent history.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutLogDestinationScreen(
    repository: TrainingRepository,
    clock: ClockProvider,
    onNavigateHome: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSessionDetail: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val rawData by repository.dashboardDataFlow.collectAsStateWithLifecycle(initialValue = null)
    val today = remember(clock) { clock.today() }
    val todayWeekStart = remember(today) { today.startOfIsoWeek() }

    val data: DashboardRawData = rawData ?: return

    // If a live session is currently active, render the active logging console immediately
    val activeSession = remember(data.allSessions) {
        data.allSessions
            .filter { it.status == SessionStatus.IN_PROGRESS }
            .maxByOrNull { it.startedAtMillis }
    }
    if (activeSession != null) {
        ActiveWorkoutScreen(
            sessionId = activeSession.id,
            repository = repository,
            onNavigateBack = onNavigateHome,
            onSessionCompleted = { /* Flow updates automatically to Completed Today state on Hub */ },
            modifier = modifier,
        )
        return
    }

    val activePlan = data.activePlan
    val effectiveToday = remember(activePlan, today, data.weeklyOverrides) {
        TrainingDashboardCalculators.resolveEffectiveDay(activePlan, today, data.weeklyOverrides)
    }
    val completedTodaySession = remember(data.allSessions, today) {
        data.allSessions
            .filter { it.scheduledDate == today && it.status == SessionStatus.COMPLETED }
            .maxByOrNull { it.completedAtMillis ?: it.startedAtMillis }
    }
    val recentHistory = remember(data.allSessions) {
        data.allSessions
            .sortedByDescending { it.completedAtMillis ?: it.startedAtMillis }
            .take(8)
    }
    val allCatalogExercises = remember(data.customExercises) {
        ExerciseReferenceCatalog.presetExercises + data.customExercises
    }
    val availableMuscles = remember(data.customMuscleGroups) {
        val (major, subdivisions) = anatomicalMuscleOptions(data.customMuscleGroups)
        (major + subdivisions).distinct()
    }

    // Lookup previous best performance per exercise from prior COMPLETED sessions
    val previousPerformanceByName = remember(data.allSessions) {
        val priorCompleted = data.allSessions
            .filter { it.status == SessionStatus.COMPLETED }
            .sortedByDescending { it.completedAtMillis ?: it.startedAtMillis }
        val map = mutableMapOf<String, String>()
        priorCompleted.forEach { past ->
            past.exerciseSnapshots.forEach { snap ->
                val key = snap.exerciseName.trim().lowercase()
                if (key !in map && snap.completedSets.isNotEmpty()) {
                    val topSet = snap.completedSets.maxByOrNull { (it.weight ?: 0.0) * it.reps } ?: snap.completedSets.last()
                    map[key] = if (topSet.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && topSet.weight != null) {
                        "PREV: ${formatWeightTrimmed(topSet.weight)} ${topSet.weightUnit.label} × ${topSet.reps}"
                    } else {
                        "PREV: BW × ${topSet.reps} (${snap.completedSets.size} SETS)"
                    }
                }
            }
        }
        map.toMap()
    }

    val missedWorkoutsThisWeek = remember(today, activePlan, data.allSessions, data.weeklyOverrides) {
        TrainingDashboardCalculators.findMissedWorkoutsInCurrentWeek(
            today = today,
            plan = activePlan,
            sessions = data.allSessions,
            weeklyOverrides = data.weeklyOverrides,
        )
    }
    val thisWeekEffectiveDays = remember(activePlan, todayWeekStart, data.weeklyOverrides) {
        activePlan?.let {
            TrainingDashboardCalculators.resolveEffectiveWeekDays(it, todayWeekStart, data.weeklyOverrides)
        }.orEmpty()
    }
    val otherTrainableDays = remember(thisWeekEffectiveDays, today) {
        thisWeekEffectiveDays.filter {
            it.dayOfWeek != today.dayOfWeek() && !it.isRestDay && it.exercises.isNotEmpty()
        }
    }
    val muscleFreshnessReport = remember(data.allSessions, today) {
        ProgressiveOverloadAndHistoryCalculators.calculateMuscleFreshness(
            allSessions = data.allSessions,
            today = today,
        )
    }

    var startButtonState by remember { mutableStateOf(ActionButtonState.IDLE) }
    var statusBannerError by remember { mutableStateOf<String?>(null) }
    var statusBannerInfo by remember { mutableStateOf<String?>(null) }
    var showSelectExercisesForToday by remember { mutableStateOf(false) }
    var showQuickCustomWorkoutDialog by remember { mutableStateOf(false) }
    var switchingToDay by remember { mutableStateOf<WorkoutDayPlan?>(null) }

    // 1-Tap Switch / Catch-Up Dialog: start any workout day today OR swap it with today for this week only
    switchingToDay?.let { targetDay ->
        val dayName = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN").getOrElse(targetDay.dayOfWeek - 1) { "DAY" }
        AlertDialog(
            onDismissRequest = { switchingToDay = null },
            containerColor = colors.elevatedSurface,
            modifier = Modifier.testTag("log_hub_switch_day_dialog"),
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EditorialStatusTag(
                        label = "FLEXIBLE ROTATION · $dayName",
                        containerColor = colors.accentSubtle,
                        contentColor = colors.accent,
                    )
                    Text(
                        text = targetDay.title.uppercase(),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.primaryText,
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${targetDay.exercises.size} lifts ready (${targetDay.muscleGroups.joinToString(" · ").ifBlank { "FULL SESSION" }}). Choose how you want to run it today:",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                    TrainingPrimaryButton(
                        text = "START NOW (KEEP SCHEDULE)",
                        trailingIcon = Icons.Filled.PlayArrow,
                        onClick = {
                            switchingToDay = null
                            statusBannerError = null
                            scope.launch {
                                val res = repository.startWorkoutForDay(targetDay.id, scheduledDate = today)
                                if (res is StartWorkoutResult.Error) {
                                    statusBannerError = res.message
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("log_hub_start_other_day_now"),
                    )
                    if (activePlan != null) {
                        TrainingSecondaryButton(
                            text = "SWAP WITH TODAY (THIS WEEK ONLY)",
                            leadingIcon = Icons.Filled.SwapHoriz,
                            onClick = {
                                switchingToDay = null
                                statusBannerError = null
                                scope.launch {
                                    val swapped = repository.swapWeekDays(
                                        planId = activePlan.id,
                                        weekStart = todayWeekStart,
                                        dayOfWeekA = today.dayOfWeek(),
                                        dayOfWeekB = targetDay.dayOfWeek,
                                    )
                                    if (swapped) {
                                        statusBannerInfo = "Swapped ${targetDay.title} into today for this week only — template unchanged."
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("log_hub_swap_day_with_today"),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { switchingToDay = null }) {
                    Text("CANCEL", color = colors.secondaryText)
                }
            },
        )
    }

    // Inline Exercise Picker attached to Today's effective schedule (writes to this week's override only)
    if (showSelectExercisesForToday && activePlan != null && effectiveToday != null) {
        AddExerciseDialog(
            day = effectiveToday,
            availableMuscles = availableMuscles,
            catalogExercises = allCatalogExercises,
            preferredUnit = data.userProfile.preferredUnit,
            onDismiss = { showSelectExercisesForToday = false },
            onAddMultipleFromCatalog = { selectedExercises ->
                showSelectExercisesForToday = false
                statusBannerError = null
                scope.launch {
                    selectedExercises.forEach { ex ->
                        repository.addExerciseToWeekDayOverride(
                            planId = activePlan.id,
                            weekStart = todayWeekStart,
                            dayOfWeek = effectiveToday.dayOfWeek,
                            name = ex.name,
                            muscleGroup = ex.primaryGroup,
                            targetSets = ex.defaultSets,
                            targetReps = ex.defaultReps,
                            loadType = ex.loadType,
                            defaultWeight = ex.defaultWeightKg,
                            weightUnit = data.userProfile.preferredUnit,
                            restSeconds = ex.defaultRestSeconds,
                            catalogExerciseId = ex.id,
                            notes = "",
                        )
                    }
                }
            },
            onAdd = { name, muscle, sets, reps, restSec, loadType, defaultWeight, catalogId, notes ->
                showSelectExercisesForToday = false
                statusBannerError = null
                scope.launch {
                    repository.addExerciseToWeekDayOverride(
                        planId = activePlan.id,
                        weekStart = todayWeekStart,
                        dayOfWeek = effectiveToday.dayOfWeek,
                        name = name,
                        muscleGroup = muscle,
                        targetSets = sets,
                        targetReps = reps,
                        loadType = loadType,
                        defaultWeight = defaultWeight,
                        weightUnit = data.userProfile.preferredUnit,
                        restSeconds = restSec,
                        catalogExerciseId = catalogId,
                        notes = notes,
                    )
                }
            },
        )
    }

    // Ad-hoc / Custom Quick Session Picker (works even on Rest Day or without an active plan)
    if (showQuickCustomWorkoutDialog) {
        val placeholderDay = WorkoutDayPlan(
            id = -1L,
            planId = activePlan?.id ?: -1L,
            dayOfWeek = today.dayOfWeek(),
            title = "CUSTOM WORKOUT",
            muscleGroups = effectiveToday?.muscleGroups?.takeIf { it.isNotEmpty() }
                ?: listOf(PresetMuscleGroup.CHEST.name, PresetMuscleGroup.BACK.name),
            isRestDay = false,
            estimatedDurationMinutes = 45,
            heroImageKey = "strength",
            exercises = emptyList(),
        )
        AddExerciseDialog(
            day = placeholderDay,
            availableMuscles = availableMuscles,
            catalogExercises = allCatalogExercises,
            preferredUnit = data.userProfile.preferredUnit,
            onDismiss = { showQuickCustomWorkoutDialog = false },
            onAddMultipleFromCatalog = { selectedExercises ->
                showQuickCustomWorkoutDialog = false
                statusBannerError = null
                scope.launch {
                    val muscles = selectedExercises.map { it.primaryGroup.uppercase() }.distinct()
                    val result = repository.startCustomQuickWorkout(
                        title = muscles.joinToString(" + ").ifBlank { "CUSTOM SESSION" },
                        muscleGroups = muscles,
                        exercises = selectedExercises,
                        preferredUnit = data.userProfile.preferredUnit,
                        scheduledDate = today,
                    )
                    if (result is StartWorkoutResult.Error) {
                        statusBannerError = result.message
                    }
                }
            },
            onAdd = { name, muscle, sets, reps, restSec, loadType, defaultWeight, catalogId, _ ->
                showQuickCustomWorkoutDialog = false
                statusBannerError = null
                val picked = ExerciseDefinition(
                    id = catalogId ?: "custom_quick_${System.currentTimeMillis()}",
                    name = name,
                    primaryGroup = muscle.uppercase(),
                    primarySubgroups = emptyList(),
                    secondarySubgroups = emptyList(),
                    equipment = com.example.domain.model.EquipmentCategory.BARBELL,
                    difficulty = com.example.domain.model.ExerciseDifficulty.INTERMEDIATE,
                    movementType = com.example.domain.model.MovementClassification.COMPOUND,
                    loadType = loadType,
                    defaultSets = sets,
                    defaultReps = reps,
                    recommendedRepRange = "$reps reps",
                    defaultRestSeconds = restSec,
                    defaultWeightKg = defaultWeight,
                    startingPosition = "",
                    executionSteps = emptyList(),
                    commonMistakes = emptyList(),
                    breathingGuidance = "",
                    alternativeIds = emptyList(),
                    animationPose = ExerciseReferenceCatalog.defaultPoseForMuscle(muscle),
                )
                scope.launch {
                    val result = repository.startCustomQuickWorkout(
                        title = muscle.uppercase(),
                        muscleGroups = listOf(muscle.uppercase()),
                        exercises = listOf(picked),
                        preferredUnit = data.userProfile.preferredUnit,
                        scheduledDate = today,
                    )
                    if (result is StartWorkoutResult.Error) {
                        statusBannerError = result.message
                    }
                }
            },
        )
    }

    val workoutStatusLabel = when {
        completedTodaySession != null -> "COMPLETED TODAY"
        effectiveToday == null -> "NO ACTIVE PLAN"
        effectiveToday.isRestDay -> "REST DAY"
        effectiveToday.exercises.isEmpty() -> "SELECT EXERCISES"
        else -> "READY TO LOG"
    }
    val statusColors = when {
        completedTodaySession != null -> colors.recoveryGreen.copy(alpha = 0.14f) to colors.recoveryGreen
        effectiveToday == null || effectiveToday.isRestDay -> colors.elevatedSurface to colors.secondaryText
        effectiveToday.exercises.isEmpty() -> colors.warningSubtle to colors.warning
        else -> colors.accentSubtle to colors.accent
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("workout_log_hub_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .testTag("workout_log_hub_list"),
            contentPadding = PaddingValues(top = 20.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 1. Cinematic Workout Arena Masthead with clear "Next Step" guidance
            item(key = "log_hub_header") {
                val logSubtitle = when {
                    completedTodaySession != null -> "Next: Review your summary card or tap Quick Custom for extra work"
                    effectiveToday == null -> "Next: Tap Quick Custom below, or pick a weekly split in Plans"
                    effectiveToday.isRestDay -> "Recovery day · Enjoy your rest or tap Quick Custom for a bonus session"
                    effectiveToday.exercises.isEmpty() -> "Next: Tap Select Exercises below to add lifts, then start"
                    else -> "Next: Tap Start Workout below — live coach guides every set (${effectiveToday.exercises.size} lifts)"
                }
                EditorialScreenHeroBanner(
                    imageRes = R.drawable.img_quote_gym_backdrop_1796199311622,
                    eyebrow = today.fullEditorialDate().uppercase(),
                    title = "WORKOUT LOG",
                    subtitle = logSubtitle,
                    minHeight = 114.dp,
                    badgeContent = {
                        EditorialStatusTag(
                            label = workoutStatusLabel,
                            containerColor = statusColors.first,
                            contentColor = statusColors.second,
                        )
                    },
                    trailingActions = {
                        AthleteProfilePillButton(
                            displayName = data.userProfile.displayName,
                            unitLabel = data.userProfile.preferredUnit.label,
                            onClick = onOpenProfile,
                            modifier = Modifier.testTag("log_hub_profile_button"),
                        )
                    },
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }

            // 1B. Training Arena Fast Launch & 1-Tap Repeat Strip (distinct from Home)
            item(key = "log_hub_fast_launch") {
                val repeatableSessions = remember(data.allSessions) {
                    data.allSessions
                        .filter { it.status == SessionStatus.COMPLETED && it.exerciseSnapshots.isNotEmpty() }
                        .sortedByDescending { it.completedAtMillis ?: it.startedAtMillis }
                        .distinctBy { it.title.trim().uppercase() }
                        .take(3)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("log_hub_fast_launch_section"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "FAST LAUNCH  ·  1-TAP ARENA",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.mutedText,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val emptyInteraction = remember { MutableInteractionSource() }
                        Surface(
                            color = colors.accent,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .pressableScale(emptyInteraction, pressedScale = 0.94f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(
                                    interactionSource = emptyInteraction,
                                    indication = LocalIndication.current,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        statusBannerError = null
                                        scope.launch {
                                            val result = repository.startEmptyWorkout(scheduledDate = today)
                                            if (result is StartWorkoutResult.Error) {
                                                statusBannerError = result.message
                                            }
                                        }
                                    },
                                )
                                .testTag("log_hub_empty_workout_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Start empty workout",
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Column {
                                    Text(
                                        text = "EMPTY WORKOUT",
                                        style = TrainingMonoStyles.telemetrySmall,
                                        color = colors.onAccent,
                                    )
                                    Text(
                                        text = "ADD LIFTS LIVE",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.onAccent.copy(alpha = 0.85f),
                                    )
                                }
                            }
                        }

                        val customInteraction = remember { MutableInteractionSource() }
                        Surface(
                            color = colors.accentSubtle,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .pressableScale(customInteraction, pressedScale = 0.94f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(
                                    interactionSource = customInteraction,
                                    indication = LocalIndication.current,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showQuickCustomWorkoutDialog = true
                                    },
                                )
                                .testTag("log_hub_fast_custom_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = "Quick custom workout",
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Column {
                                    Text(
                                        text = "QUICK CUSTOM",
                                        style = TrainingMonoStyles.telemetrySmall,
                                        color = colors.accent,
                                    )
                                    Text(
                                        text = "PICK ANY LIFTS",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.secondaryText,
                                    )
                                }
                            }
                        }

                        repeatableSessions.forEach { past ->
                            val repeatInteraction = remember { MutableInteractionSource() }
                            Surface(
                                color = colors.secondarySurface.copy(alpha = 0.80f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .pressableScale(repeatInteraction, pressedScale = 0.94f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(
                                        interactionSource = repeatInteraction,
                                        indication = LocalIndication.current,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            statusBannerError = null
                                            scope.launch {
                                                val result = repository.repeatCompletedSession(past, today)
                                                if (result is StartWorkoutResult.Error) {
                                                    statusBannerError = result.message
                                                }
                                            }
                                        },
                                    )
                                    .testTag("log_hub_repeat_session_${past.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Replay,
                                        contentDescription = "Repeat ${past.title}",
                                        tint = colors.primaryText,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Column {
                                        Text(
                                            text = "REPEAT ${past.title.uppercase().take(16)}",
                                            style = TrainingMonoStyles.telemetrySmall,
                                            color = colors.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${past.exerciseSnapshots.size} LIFTS · ${past.totalCompletedSets} SETS",
                                            style = TrainingMonoStyles.microCaption,
                                            color = colors.secondaryText,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Completed Today Banner (if athlete already finished a session today)
            if (completedTodaySession != null) {
                item(key = "log_hub_completed_today") {
                    Surface(
                        color = colors.secondarySurface.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, colors.recoveryGreen.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .fillMaxWidth()
                            .testTag("log_hub_completed_banner"),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = colors.recoveryGreen,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "TODAY'S SESSION COMPLETE",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.recoveryGreen,
                                )
                            }
                            Text(
                                text = completedTodaySession.title.uppercase(),
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.primaryText,
                            )
                            Text(
                                text = "${completedTodaySession.totalCompletedSets} SETS LOGGED  ·  ${completedTodaySession.completedExercisesCount}/${completedTodaySession.totalPlannedExercises} EXERCISES" +
                                    if (completedTodaySession.personalRecordCount > 0) "  ·  ${completedTodaySession.personalRecordCount} PR" else "",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.secondaryText,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TrainingPrimaryButton(
                                    text = "VIEW SUMMARY",
                                    trailingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                                    onClick = { onOpenSessionDetail(completedTodaySession.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("log_hub_view_today_summary"),
                                )
                                TrainingSecondaryButton(
                                    text = "EXTRA SESSION",
                                    leadingIcon = Icons.Filled.Add,
                                    onClick = { showQuickCustomWorkoutDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("log_hub_extra_session_button"),
                                )
                            }
                        }
                    }
                }
            }

            // 3. Today's Effective Scheduled Workout Card
            item(key = "log_hub_today_card") {
                Surface(
                    color = colors.secondarySurface.copy(alpha = 0.80f),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(
                        1.dp,
                        if (effectiveToday != null && !effectiveToday.isRestDay && completedTodaySession == null) {
                            colors.accent.copy(alpha = 0.55f)
                        } else {
                            colors.glassBorder.copy(alpha = 0.65f)
                        },
                    ),
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .testTag("log_hub_today_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        when {
                            activePlan == null || effectiveToday == null -> {
                                Text(
                                    text = "NO TRAINING SCHEDULE ACTIVE",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.primaryText,
                                )
                                Text(
                                    text = "Configure your weekly anatomical muscle groups in Plans, or jump straight into a custom session right now.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.secondaryText,
                                )
                                TrainingPrimaryButton(
                                    text = "START CUSTOM WORKOUT",
                                    trailingIcon = Icons.Filled.PlayArrow,
                                    onClick = { showQuickCustomWorkoutDialog = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("log_hub_custom_workout_button"),
                                )
                                TrainingSecondaryButton(
                                    text = "BUILD WEEKLY MUSCLE SCHEDULE",
                                    leadingIcon = Icons.Filled.FitnessCenter,
                                    onClick = onOpenPlans,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("log_hub_open_plans_button"),
                                )
                            }

                            effectiveToday.isRestDay -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${today.shortDayOfWeekLabel()} · ${activePlan.name}",
                                            style = TrainingMonoStyles.microCaption,
                                            color = colors.secondaryText,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "SCHEDULED REST DAY",
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = colors.primaryText,
                                        )
                                    }
                                    if (effectiveToday.isWeekCustomized) {
                                        EditorialStatusTag(
                                            label = "THIS WEEK",
                                            containerColor = colors.accentSubtle,
                                            contentColor = colors.accent,
                                        )
                                    }
                                }
                                Text(
                                    text = "Today is marked as rest in this week's schedule. Prioritize recovery, or log an optional custom session below.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.secondaryText,
                                )
                                TrainingSecondaryButton(
                                    text = "LOG OPTIONAL CUSTOM WORKOUT",
                                    leadingIcon = Icons.Filled.Add,
                                    onClick = { showQuickCustomWorkoutDialog = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("log_hub_custom_workout_button"),
                                )
                            }

                            else -> {
                                // Scheduled Training Day (with anatomical muscles & exercises)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${today.shortDayOfWeekLabel()} · ${activePlan.name}",
                                            style = TrainingMonoStyles.microCaption,
                                            color = colors.accent,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = effectiveToday.title.uppercase(),
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = colors.primaryText,
                                        )
                                    }
                                    if (effectiveToday.isWeekCustomized) {
                                        EditorialStatusTag(
                                            label = "CUSTOM WEEK",
                                            containerColor = colors.accentSubtle,
                                            contentColor = colors.accent,
                                        )
                                    }
                                }

                                // Scheduled anatomical muscle pills
                                if (effectiveToday.muscleGroups.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        effectiveToday.muscleGroups.forEach { muscle ->
                                            EditorialStatusTag(
                                                label = muscle.uppercase(),
                                                containerColor = colors.elevatedSurface,
                                                contentColor = colors.primaryText,
                                            )
                                        }
                                    }
                                }

                                if (statusBannerError != null) {
                                    Text(
                                        text = statusBannerError.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.warning,
                                    )
                                }
                                if (statusBannerInfo != null) {
                                    Text(
                                        text = statusBannerInfo.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.recoveryGreen,
                                    )
                                }

                                // Primary Start / Select actions — immediately visible above the fold
                                if (effectiveToday.exercises.isEmpty()) {
                                    if (effectiveToday.muscleGroups.isNotEmpty()) {
                                        TrainingPrimaryButton(
                                            text = "AUTO-FILL EXERCISES FOR TODAY",
                                            trailingIcon = Icons.Filled.AutoAwesome,
                                            onClick = {
                                                statusBannerError = null
                                                scope.launch {
                                                    val added = repository.autoFillExercisesForDay(
                                                        planId = activePlan.id,
                                                        day = effectiveToday,
                                                        weekStart = todayWeekStart,
                                                        isSpecificWeek = true,
                                                        preferredUnit = data.userProfile.preferredUnit,
                                                    )
                                                    if (added > 0) {
                                                        statusBannerInfo = "Loaded $added matched exercises for today — tap Start Workout!"
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("log_hub_autofill_today_button"),
                                        )
                                        TrainingSecondaryButton(
                                            text = "PICK EXERCISES MANUALLY",
                                            leadingIcon = Icons.Filled.Add,
                                            onClick = { showSelectExercisesForToday = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("log_hub_select_exercises_button"),
                                        )
                                    } else {
                                        TrainingPrimaryButton(
                                            text = "SELECT EXERCISES FOR TODAY",
                                            trailingIcon = Icons.Filled.Add,
                                            onClick = { showSelectExercisesForToday = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("log_hub_select_exercises_button"),
                                        )
                                    }
                                } else {
                                    TrainingPrimaryButton(
                                        text = if (completedTodaySession != null) "START ANOTHER SESSION" else "START WORKOUT",
                                        loadingText = "LOADING…",
                                        buttonState = startButtonState,
                                        trailingIcon = Icons.Filled.PlayArrow,
                                        onClick = {
                                            if (startButtonState != ActionButtonState.IDLE) return@TrainingPrimaryButton
                                            startButtonState = ActionButtonState.LOADING
                                            statusBannerError = null
                                            scope.launch {
                                                val result = repository.startWorkoutForDate(today)
                                                startButtonState = ActionButtonState.IDLE
                                                if (result is StartWorkoutResult.Error) {
                                                    statusBannerError = result.message
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("log_hub_start_workout_button"),
                                    )
                                    TrainingSecondaryButton(
                                        text = "ADD / SELECT MORE EXERCISES",
                                        leadingIcon = Icons.Filled.Add,
                                        onClick = { showSelectExercisesForToday = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("log_hub_select_exercises_button"),
                                    )
                                }

                                // Selected Exercises list with mini animated preview + previous performance
                                if (effectiveToday.exercises.isEmpty()) {
                                    Surface(
                                        color = colors.elevatedSurface,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = "MUSCLE GROUPS ASSIGNED — PICK EXERCISES TO LOG",
                                                style = TrainingMonoStyles.microCaption,
                                                color = colors.warning,
                                            )
                                            Text(
                                                text = "Select exercises for ${effectiveToday.muscleGroups.joinToString(" + ").ifBlank { "today" }} using visual cards or muscle-filtered dropdown.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.secondaryText,
                                            )
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "SELECTED EXERCISES (${effectiveToday.exercises.size})",
                                            style = TrainingMonoStyles.microCaption,
                                            color = colors.secondaryText,
                                        )
                                        effectiveToday.exercises.forEachIndexed { idx, ex ->
                                            val pose = remember(ex.catalogExerciseId, ex.name, ex.muscleGroup) {
                                                ex.catalogExerciseId?.let { ExerciseReferenceCatalog.findPresetById(it)?.animationPose }
                                                    ?: ExerciseReferenceCatalog.findPresetByName(ex.name)?.animationPose
                                                    ?: ExerciseReferenceCatalog.defaultPoseForMuscle(ex.muscleGroup)
                                            }
                                            val prevLabel = previousPerformanceByName[ex.name.trim().lowercase()]
                                            Surface(
                                                color = colors.elevatedSurface,
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(1.dp, colors.divider),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("log_hub_exercise_preview_$idx"),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(50.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .border(1.dp, colors.divider, RoundedCornerShape(10.dp)),
                                                    ) {
                                                        AnatomicalExerciseAnimationCanvas(
                                                            pose = pose,
                                                            exerciseName = ex.name,
                                                            isPlaying = false,
                                                            showPhaseLabel = false,
                                                            modifier = Modifier.matchParentSize(),
                                                        )
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = ex.name.uppercase(),
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = colors.primaryText,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = "${ex.muscleGroup.uppercase()}  ·  ${ex.targetSets}×${ex.targetReps}  ·  ${ex.restSeconds}S",
                                                            style = TrainingMonoStyles.microCaption,
                                                            color = colors.secondaryText,
                                                        )
                                                        if (prevLabel != null) {
                                                            Text(
                                                                text = prevLabel,
                                                                style = TrainingMonoStyles.microCaption,
                                                                color = colors.recoveryGreen,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3A. Muscle Freshness & Recovery Readiness (Fitbod / RP style)
            item(key = "log_hub_muscle_freshness") {
                MuscleFreshnessReadinessCard(
                    report = muscleFreshnessReport,
                    cardTestTag = "log_hub_muscle_freshness_card",
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }

            // 3B. Flexible Rotation: Missed Workout Catch-Up & 1-Tap Switch Today's Workout
            if (activePlan != null && (missedWorkoutsThisWeek.isNotEmpty() || otherTrainableDays.isNotEmpty())) {
                item(key = "log_hub_flexible_rotation") {
                    val dayLabels = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("log_hub_flexible_rotation_section"),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (missedWorkoutsThisWeek.isNotEmpty()) {
                            val (missedDay, missedDate) = missedWorkoutsThisWeek.first()
                            Surface(
                                color = colors.warningSubtle,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("log_hub_missed_catchup_card"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        EditorialStatusTag(
                                            label = "MISSED ${missedDate.shortDayOfWeekLabel().uppercase()} · CATCH UP",
                                            containerColor = colors.warning.copy(alpha = 0.22f),
                                            contentColor = colors.warning,
                                        )
                                        Text(
                                            text = "${missedDay.exercises.size} LIFTS",
                                            style = TrainingMonoStyles.microCaption,
                                            color = colors.secondaryText,
                                        )
                                    }
                                    Text(
                                        text = missedDay.title.uppercase(),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = colors.primaryText,
                                    )
                                    Text(
                                        text = "Missed earlier this week? Run it today without losing your streak or breaking next week's schedule.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        TrainingPrimaryButton(
                                            text = "DO IT TODAY",
                                            trailingIcon = Icons.Filled.PlayArrow,
                                            onClick = {
                                                statusBannerError = null
                                                scope.launch {
                                                    val res = repository.startWorkoutForDay(missedDay.id, scheduledDate = today)
                                                    if (res is StartWorkoutResult.Error) {
                                                        statusBannerError = res.message
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("log_hub_catchup_day_${missedDay.dayOfWeek}"),
                                        )
                                        TrainingSecondaryButton(
                                            text = "SWAP",
                                            leadingIcon = Icons.Filled.SwapHoriz,
                                            onClick = {
                                                scope.launch {
                                                    val swapped = repository.swapWeekDays(
                                                        planId = activePlan.id,
                                                        weekStart = todayWeekStart,
                                                        dayOfWeekA = today.dayOfWeek(),
                                                        dayOfWeekB = missedDay.dayOfWeek,
                                                    )
                                                    if (swapped) {
                                                        statusBannerInfo = "Moved ${missedDay.title} to today for this week only."
                                                    }
                                                }
                                            },
                                            modifier = Modifier.testTag("log_hub_swap_missed_day_${missedDay.dayOfWeek}"),
                                        )
                                    }
                                }
                            }
                        }

                        if (otherTrainableDays.isNotEmpty()) {
                            Text(
                                text = "FLEXIBLE ROTATION  ·  TAP ANY DAY TO RUN OR SWAP TODAY",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.mutedText,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                otherTrainableDays.forEach { candidate ->
                                    val dayTag = dayLabels.getOrElse(candidate.dayOfWeek - 1) { "DAY" }
                                    val switchInteraction = remember { MutableInteractionSource() }
                                    Surface(
                                        color = colors.secondarySurface.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 52.dp)
                                            .pressableScale(switchInteraction, pressedScale = 0.95f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable(
                                                interactionSource = switchInteraction,
                                                indication = LocalIndication.current,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    switchingToDay = candidate
                                                },
                                            )
                                            .testTag("log_hub_switch_day_${candidate.dayOfWeek}"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.SwapHoriz,
                                                contentDescription = "Switch to ${candidate.title}",
                                                tint = colors.accent,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Column {
                                                Text(
                                                    text = "$dayTag · ${candidate.title.uppercase().take(18)}",
                                                    style = TrainingMonoStyles.telemetrySmall,
                                                    color = colors.primaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${candidate.exercises.size} LIFTS · TAP TO START OR SWAP",
                                                    style = TrainingMonoStyles.microCaption,
                                                    color = colors.secondaryText,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Previous Workout History
            item(key = "log_hub_history_header") {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .testTag("log_hub_history_section"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EditorialSectionHeader(eyebrow = "PREVIOUS WORKOUT HISTORY (${data.allSessions.size})")
                    Surface(
                        color = colors.elevatedSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenProgress()
                            }
                            .testTag("log_hub_full_history_button"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "ALL ANALYTICS →",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.accent,
                            )
                        }
                    }
                }
            }

            if (recentHistory.isEmpty()) {
                item(key = "log_hub_history_empty") {
                    Surface(
                        color = colors.secondarySurface.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .fillMaxWidth(),
                    ) {
                        Text(
                            text = "No completed workouts yet. Start today's session above and every set you log will be saved here permanently.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondaryText,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            } else {
                items(items = recentHistory, key = { "log_hist_${it.id}" }) { record ->
                    LogHubHistoryRow(
                        session = record,
                        onClick = { onOpenSessionDetail(record.id) },
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LogHubHistoryRow(
    session: WorkoutSessionRecord,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val (statusLabel, statusBg, statusFg) = when (session.status) {
        SessionStatus.COMPLETED -> Triple("COMPLETED", colors.recoveryGreen.copy(alpha = 0.14f), colors.recoveryGreen)
        SessionStatus.IN_PROGRESS -> Triple("IN PROGRESS", colors.accentSubtle, colors.accent)
        SessionStatus.CANCELLED -> Triple("CANCELLED", colors.warningSubtle, colors.warning)
    }

    Surface(
        color = colors.secondarySurface.copy(alpha = 0.80f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.62f)),
        modifier = modifier
            .fillMaxWidth()
            .pressableScale(interactionSource, pressedScale = 0.98f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .testTag("log_hub_history_row_${session.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = session.scheduledDate.fullEditorialDate().uppercase(),
                    style = TrainingMonoStyles.microCaption,
                    color = colors.mutedText,
                )
                Text(
                    text = session.title.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${session.totalCompletedSets} SETS  ·  ${session.completedExercisesCount}/${session.totalPlannedExercises} EX" +
                        if (session.muscleGroups.isNotEmpty()) "  ·  ${session.muscleGroups.take(3).joinToString(" · ")}" else "",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                EditorialStatusTag(
                    label = statusLabel,
                    containerColor = statusBg,
                    contentColor = statusFg,
                )
                if (session.hasPersonalRecord) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "Personal record",
                            tint = colors.accent,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "${session.personalRecordCount} PR",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                        )
                    }
                }
            }
        }
    }
}
