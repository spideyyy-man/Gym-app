package com.example.feature.destinations

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.ActionButtonState
import com.example.core.designsystem.AthleteProfilePillButton
import com.example.core.designsystem.EditorialDivider
import com.example.core.designsystem.EditorialScreenHeroBanner
import com.example.core.designsystem.EditorialSectionHeader
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.KineticSlidingSegmentedBar
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.TrainingPrimaryButton
import com.example.core.designsystem.TrainingSecondaryButton
import com.example.core.designsystem.TrainingTactileIconButton
import com.example.core.designsystem.pressableScale
import com.example.core.time.ClockProvider
import com.example.core.time.TrainingDate
import com.example.data.local.ExerciseLoadType
import com.example.data.local.WeightUnit
import com.example.data.repository.TrainingRepository
import com.example.domain.model.EquipmentPreference
import com.example.domain.model.ExerciseReferenceCatalog
import com.example.domain.model.ExperienceLevelPreference
import com.example.domain.model.PlannedExercise
import com.example.domain.model.PresetMuscleGroup
import com.example.domain.model.PresetMuscleSubgroup
import com.example.domain.model.StartWorkoutResult
import com.example.domain.model.TrainingGoalPreference
import com.example.domain.model.WorkoutDayPlan
import com.example.domain.usecase.TrainingDashboardCalculators
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.launch

private enum class PlanScheduleScope {
    SPECIFIC_WEEK,
    TEMPLATE,
}

/**
 * TRAINING 2.1 Flexible Anatomical Muscle-Group Planner with Week-Specific Overrides.
 *
 * - Primary creation flow: CREATE SCHEDULE -> ASSIGN ANATOMICAL MUSCLES TO MON..SUN -> SAVE
 *   (no forced exercise selection upfront).
 * - Switch cleanly between SPECIFIC WEEK (e.g., Week 1 vs Week 2) and REUSABLE TEMPLATE:
 *   editing Monday or Tuesday for Week 2 NEVER changes Week 1, the reusable template, or historical logs.
 * - After assigning muscles to a day, pick exercises via Visual Cards, Muscle-Filtered Dropdown, or Custom.
 */
@Composable
fun PlansDestinationScreen(
    repository: TrainingRepository,
    clock: ClockProvider,
    onPlanCreatedReturnHome: () -> Unit,
    onBrowseExercisesForDay: (dayId: Long, primaryMuscleFilter: String?) -> Unit = { _, _ -> },
    onOpenProfile: () -> Unit = {},
    onGoToWorkoutLog: () -> Unit = {},
    onOpenActiveSession: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val rawData by repository.dashboardDataFlow.collectAsStateWithLifecycle(initialValue = null)

    val today = remember(clock) { clock.today() }
    val currentWeekStart = remember(today) { today.startOfIsoWeek() }

    var scheduleScope by rememberSaveable { mutableStateOf(PlanScheduleScope.SPECIFIC_WEEK) }
    var selectedWeekStartIso by rememberSaveable { mutableStateOf(currentWeekStart.toIsoString()) }
    val selectedWeekStart = remember(selectedWeekStartIso, currentWeekStart) {
        TrainingDate.fromIsoStringOrNull(selectedWeekStartIso)?.startOfIsoWeek() ?: currentWeekStart
    }

    var newPlanName by rememberSaveable { mutableStateOf("") }
    var buildFromScratchInline by rememberSaveable { mutableStateOf(true) }
    var selectedTemplate by remember { mutableStateOf(TrainingRepository.PlanTemplate.ATHLETIC_5) }
    var createButtonState by remember { mutableStateOf(ActionButtonState.IDLE) }

    var expandedDayDow by rememberSaveable { mutableStateOf<Int?>(null) }
    var showWeekOptions by rememberSaveable { mutableStateOf(false) }
    var editingDay by remember { mutableStateOf<WorkoutDayPlan?>(null) }
    var addingExerciseToDay by remember { mutableStateOf<WorkoutDayPlan?>(null) }
    var duplicatingDay by remember { mutableStateOf<WorkoutDayPlan?>(null) }
    var editingExercise by remember { mutableStateOf<Pair<WorkoutDayPlan, PlannedExercise>?>(null) }
    var showCreateNewPlanModal by rememberSaveable { mutableStateOf(false) }
    var showPlanReviewDialog by rememberSaveable { mutableStateOf(false) }
    var showDeletePlanConfirm by rememberSaveable { mutableStateOf(false) }
    var showArchivedPlans by rememberSaveable { mutableStateOf(false) }

    val preferredUnit = rawData?.userProfile?.preferredUnit ?: WeightUnit.KG
    val customMuscles = rawData?.customMuscleGroups.orEmpty()
    val customExercises = rawData?.customExercises.orEmpty()
    val weeklyOverrides = rawData?.weeklyOverrides.orEmpty()
    val allCatalogExercises = remember(customExercises) {
        ExerciseReferenceCatalog.presetExercises + customExercises
    }
    val allPlans = rawData?.allPlans.orEmpty()
    val visiblePlans = remember(allPlans, showArchivedPlans) {
        if (showArchivedPlans) allPlans else allPlans.filter { !it.isArchived }
    }
    val archivedCount = remember(allPlans) { allPlans.count { it.isArchived } }
    val activePlan = rawData?.activePlan

    val displayedDays: List<WorkoutDayPlan> = remember(activePlan, scheduleScope, selectedWeekStart, weeklyOverrides) {
        if (activePlan == null) {
            emptyList()
        } else if (scheduleScope == PlanScheduleScope.SPECIFIC_WEEK) {
            TrainingDashboardCalculators.resolveEffectiveWeekDays(
                plan = activePlan,
                weekStart = selectedWeekStart,
                weeklyOverrides = weeklyOverrides,
            )
        } else {
            activePlan.days
        }
    }

    val availableMuscles = remember(customMuscles) {
        (
            PresetMuscleGroup.entries.map { it.name } +
                PresetMuscleSubgroup.entries.map { it.displayName.uppercase() } +
                customMuscles.map { it.name.uppercase() }
            ).distinct()
    }

    editingDay?.let { dayToEdit ->
        val scopeLabel = if (scheduleScope == PlanScheduleScope.SPECIFIC_WEEK) {
            "WEEK ${selectedWeekStart.weekRangeLabel()}"
        } else {
            "REUSABLE TEMPLATE"
        }
        EditWorkoutDayDialog(
            day = dayToEdit,
            customMuscleGroups = customMuscles,
            scopeBadgeLabel = scopeLabel,
            onDismiss = { editingDay = null },
            onCreateCustomMuscle = { newMuscle ->
                scope.launch {
                    repository.createCustomMuscleGroup(newMuscle, parentGroup = null)
                    snackbarHostState.showSnackbar("Created custom muscle group: $newMuscle")
                }
            },
            onSave = { title, muscles, isRest ->
                editingDay = null
                scope.launch {
                    if (scheduleScope == PlanScheduleScope.SPECIFIC_WEEK && activePlan != null) {
                        repository.saveWeekDayOverride(
                            planId = activePlan.id,
                            weekStart = selectedWeekStart,
                            dayOfWeek = dayToEdit.dayOfWeek,
                            title = title,
                            muscleGroups = muscles,
                            isRestDay = isRest,
                            estimatedDurationMinutes = if (isRest) null else dayToEdit.estimatedDurationMinutes ?: 50,
                        )
                        snackbarHostState.showSnackbar("Saved for week ${selectedWeekStart.weekRangeLabel()}")
                    } else {
                        repository.updateWorkoutDayPlan(
                            workoutDayId = dayToEdit.id,
                            newTitle = title,
                            newMuscleGroups = muscles,
                            isRestDay = isRest,
                            estimatedDurationMinutes = if (isRest) null else dayToEdit.estimatedDurationMinutes ?: 50,
                        )
                        snackbarHostState.showSnackbar("Reusable template updated · existing custom weeks kept intact")
                    }
                }
            },
        )
    }

    addingExerciseToDay?.let { targetDay ->
        AddExerciseDialog(
            day = targetDay,
            availableMuscles = availableMuscles,
            catalogExercises = allCatalogExercises,
            preferredUnit = preferredUnit,
            onDismiss = { addingExerciseToDay = null },
            onAddMultipleFromCatalog = { chosenList ->
                addingExerciseToDay = null
                scope.launch {
                    chosenList.forEach { ex ->
                        if (scheduleScope == PlanScheduleScope.SPECIFIC_WEEK && activePlan != null) {
                            repository.addExerciseToWeekDayOverride(
                                planId = activePlan.id,
                                weekStart = selectedWeekStart,
                                dayOfWeek = targetDay.dayOfWeek,
                                name = ex.name,
                                muscleGroup = ex.primaryGroup,
                                targetSets = ex.defaultSets,
                                targetReps = ex.defaultReps,
                                loadType = ex.loadType,
                                defaultWeight = ex.defaultWeightKg,
                                weightUnit = preferredUnit,
                                restSeconds = ex.defaultRestSeconds,
                                catalogExerciseId = ex.id,
                            )
                        } else {
                            repository.addPlannedExerciseToDay(
                                workoutDayId = targetDay.id,
                                name = ex.name,
                                muscleGroup = ex.primaryGroup,
                                targetSets = ex.defaultSets,
                                targetReps = ex.defaultReps,
                                loadType = ex.loadType,
                                defaultWeight = ex.defaultWeightKg,
                                weightUnit = preferredUnit,
                                restSeconds = ex.defaultRestSeconds,
                                catalogExerciseId = ex.id,
                            )
                        }
                    }
                    snackbarHostState.showSnackbar("Added ${chosenList.size} exercise(s) to ${targetDay.title}")
                }
            },
            onAdd = { name, muscle, sets, reps, restSec, loadType, defaultWeight, catalogId, notes ->
                addingExerciseToDay = null
                scope.launch {
                    if (scheduleScope == PlanScheduleScope.SPECIFIC_WEEK && activePlan != null) {
                        repository.addExerciseToWeekDayOverride(
                            planId = activePlan.id,
                            weekStart = selectedWeekStart,
                            dayOfWeek = targetDay.dayOfWeek,
                            name = name,
                            muscleGroup = muscle,
                            targetSets = sets,
                            targetReps = reps,
                            loadType = loadType,
                            defaultWeight = defaultWeight,
                            weightUnit = preferredUnit,
                            restSeconds = restSec,
                            catalogExerciseId = catalogId,
                            notes = notes,
                        )
                    } else {
                        repository.addPlannedExerciseToDay(
                            workoutDayId = targetDay.id,
                            name = name,
                            muscleGroup = muscle,
                            targetSets = sets,
                            targetReps = reps,
                            loadType = loadType,
                            defaultWeight = defaultWeight,
                            weightUnit = preferredUnit,
                            restSeconds = restSec,
                            catalogExerciseId = catalogId,
                            notes = notes,
                        )
                    }
                }
            },
        )
    }

    editingExercise?.let { (ownerDay, exToEdit) ->
        EditExercisePrescriptionDialog(
            exercise = exToEdit,
            onDismiss = { editingExercise = null },
            onSave = { sets, reps, weight, restSec, notes ->
                editingExercise = null
                scope.launch {
                    if (ownerDay.isWeekCustomized) {
                        repository.updateWeekOverrideExercise(
                            overrideExerciseId = exToEdit.id,
                            targetSets = sets,
                            targetReps = reps,
                            defaultWeight = weight,
                            restSeconds = restSec,
                            notes = notes,
                        )
                    } else {
                        repository.updatePlannedExercise(
                            exerciseId = exToEdit.id,
                            targetSets = sets,
                            targetReps = reps,
                            defaultWeight = weight,
                            restSeconds = restSec,
                            notes = notes,
                        )
                    }
                }
            },
        )
    }

    duplicatingDay?.let { source ->
        DuplicateDayDialog(
            sourceDay = source,
            allDays = activePlan?.days.orEmpty(),
            onDismiss = { duplicatingDay = null },
            onDuplicateTo = { target ->
                duplicatingDay = null
                scope.launch {
                    repository.duplicatePlanDay(source.id, target.id)
                    snackbarHostState.showSnackbar("Copied ${source.title} into Day ${target.dayOfWeek}")
                }
            },
        )
    }

    if (showPlanReviewDialog && activePlan != null) {
        PlanReviewDialog(
            plan = activePlan,
            onDismiss = { showPlanReviewDialog = false },
        )
    }

    if (showDeletePlanConfirm && activePlan != null) {
        AlertDialog(
            onDismissRequest = { showDeletePlanConfirm = false },
            containerColor = colors.elevatedSurface,
            title = {
                Text("DELETE PLAN?", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
            },
            text = {
                Text(
                    text = "Deletes \"${activePlan.name}\". All completed workout sessions in your history remain safely preserved.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeletePlanConfirm = false
                        val deletedName = activePlan.name
                        val deletedId = activePlan.id
                        scope.launch {
                            repository.deletePlan(deletedId)
                            snackbarHostState.showSnackbar("Deleted plan: $deletedName")
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete_plan_button"),
                ) {
                    Text("DELETE", color = colors.warning)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePlanConfirm = false }) {
                    Text("CANCEL", color = colors.secondaryText)
                }
            },
        )
    }

    if (showCreateNewPlanModal) {
        val profile = rawData?.userProfile
        val initialGoal = remember(profile?.trainingGoal) {
            TrainingGoalPreference.entries.firstOrNull {
                it.name.equals(profile?.trainingGoal, ignoreCase = true) ||
                    it.label.equals(profile?.trainingGoal, ignoreCase = true)
            }
        }
        val initialExperience = remember(profile?.experienceLevel) {
            ExperienceLevelPreference.entries.firstOrNull {
                it.name.equals(profile?.experienceLevel, ignoreCase = true) ||
                    it.label.equals(profile?.experienceLevel, ignoreCase = true)
            }
        }
        val initialEquipment = remember(profile?.equipmentPreference) {
            EquipmentPreference.entries.firstOrNull {
                it.name.equals(profile?.equipmentPreference, ignoreCase = true) ||
                    it.label.equals(profile?.equipmentPreference, ignoreCase = true)
            }
        }
        QuickPlanBuilderSheet(
            customMuscleGroups = customMuscles,
            initialGoal = initialGoal,
            initialExperience = initialExperience,
            initialEquipment = initialEquipment,
            onDismiss = { showCreateNewPlanModal = false },
            onCreateGeneratedRoutine = { routine, customName ->
                showCreateNewPlanModal = false
                scope.launch {
                    repository.createPlanFromGeneratedRoutine(
                        routine = routine,
                        customPlanName = customName,
                        preferredUnit = preferredUnit,
                    )
                    val label = customName.trim().ifBlank { routine.planName }
                    snackbarHostState.showSnackbar("Plan ready: $label")
                }
            },
            onCreateMuscleSchedule = { name, specs, autoFill ->
                showCreateNewPlanModal = false
                scope.launch {
                    repository.createMuscleSchedulePlan(
                        planName = name,
                        description = if (autoFill) {
                            "Custom weekly schedule with starter exercises ready to train."
                        } else {
                            "Flexible weekly anatomical muscle schedule."
                        },
                        daySpecs = specs,
                        autoFillExercises = autoFill,
                    )
                    snackbarHostState.showSnackbar(
                        if (autoFill) "Plan ready with exercises: $name" else "Saved muscle schedule: $name",
                    )
                }
            },
            onCreateFromScratch = { name ->
                showCreateNewPlanModal = false
                scope.launch {
                    repository.createBlankScratchPlan(
                        planName = name,
                        description = "Custom anatomical split built from scratch.",
                    )
                    snackbarHostState.showSnackbar("Created blank plan: $name")
                }
            },
            onCreateFromTemplate = { name, template ->
                showCreateNewPlanModal = false
                scope.launch {
                    repository.createStandardAthleticPlan(
                        planName = name,
                        description = template.tagline,
                        template = template,
                    )
                    snackbarHostState.showSnackbar("Activated $name")
                }
            },
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("plans_destination_screen"),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
                    .testTag("plans_list"),
                contentPadding = PaddingValues(top = 20.dp, bottom = 36.dp),
            ) {
                item(key = "plans_header") {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        val trainCount = displayedDays.count { !it.isRestDay }
                        val restCount = displayedDays.count { it.isRestDay }
                        val isCustomScopeActive = scheduleScope == PlanScheduleScope.TEMPLATE || selectedWeekStart != currentWeekStart
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            ) {
                                Text(
                                    text = if (activePlan != null) {
                                        buildString {
                                            append("$trainCount TRAIN · $restCount REST")
                                            if (scheduleScope == PlanScheduleScope.TEMPLATE) {
                                                append(" · TEMPLATE")
                                            } else if (selectedWeekStart != currentWeekStart) {
                                                append(" · ${selectedWeekStart.weekRangeLabel()}")
                                            }
                                        }
                                    } else {
                                        "WORKOUT PLANNER"
                                    },
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = activePlan?.name ?: "CREATE PLAN",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("plans_screen_title"),
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (activePlan != null) {
                                    val newPlanInteraction = remember { MutableInteractionSource() }
                                    Surface(
                                        color = colors.accentSubtle,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.5.dp, colors.accent),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .pressableScale(newPlanInteraction, pressedScale = 0.92f)
                                            .clip(RoundedCornerShape(50))
                                            .clickable(
                                                interactionSource = newPlanInteraction,
                                                indication = LocalIndication.current,
                                                role = Role.Button,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    showCreateNewPlanModal = true
                                                },
                                            )
                                            .testTag("plans_new_plan_button"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Add,
                                                contentDescription = "Create new workout plan",
                                                tint = colors.accent,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Text(
                                                text = "NEW",
                                                style = TrainingMonoStyles.microCaption,
                                                color = colors.accent,
                                            )
                                        }
                                    }

                                    val optionsInteraction = remember { MutableInteractionSource() }
                                    val optionsBg by animateColorAsState(
                                        targetValue = when {
                                            showWeekOptions -> colors.accent
                                            isCustomScopeActive -> colors.accentSubtle
                                            else -> colors.secondarySurface
                                        },
                                        animationSpec = TrainingMotion.microTween(reducedMotion),
                                        label = "plans_options_bg",
                                    )
                                    val optionsBorder by animateColorAsState(
                                        targetValue = if (showWeekOptions || isCustomScopeActive) colors.accent else colors.divider,
                                        animationSpec = TrainingMotion.microTween(reducedMotion),
                                        label = "plans_options_border",
                                    )
                                    val optionsContent by animateColorAsState(
                                        targetValue = when {
                                            showWeekOptions -> colors.onAccent
                                            isCustomScopeActive -> colors.accent
                                            else -> colors.primaryText
                                        },
                                        animationSpec = TrainingMotion.microTween(reducedMotion),
                                        label = "plans_options_content",
                                    )
                                    Surface(
                                        color = optionsBg,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.5.dp, optionsBorder),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .pressableScale(optionsInteraction, pressedScale = 0.92f)
                                            .clip(RoundedCornerShape(50))
                                            .clickable(
                                                interactionSource = optionsInteraction,
                                                indication = LocalIndication.current,
                                                role = Role.Button,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    showWeekOptions = !showWeekOptions
                                                },
                                            )
                                            .testTag("plans_week_options_toggle"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Tune,
                                                contentDescription = "Week and plan options",
                                                tint = optionsContent,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Text(
                                                text = "WEEK",
                                                style = TrainingMonoStyles.microCaption,
                                                color = optionsContent,
                                            )
                                        }
                                    }
                                }
                                AthleteProfilePillButton(
                                    displayName = rawData?.userProfile?.displayName ?: "ATHLETE",
                                    unitLabel = (rawData?.userProfile?.preferredUnit ?: WeightUnit.KG).label,
                                    onClick = onOpenProfile,
                                    modifier = Modifier.testTag("plans_profile_button"),
                                )
                            }
                        }

                        // Multi-plan switcher strip + Archived toggle
                        if (allPlans.size > 1 || archivedCount > 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                visiblePlans.forEach { plan ->
                                    val switchInteraction = remember { MutableInteractionSource() }
                                    val chipBg by animateColorAsState(
                                        targetValue = if (plan.isActive) colors.accent else colors.secondarySurface,
                                        animationSpec = TrainingMotion.microTween(reducedMotion),
                                        label = "switch_plan_bg_${plan.id}",
                                    )
                                    val chipBorder by animateColorAsState(
                                        targetValue = if (plan.isActive) colors.accent else colors.divider,
                                        animationSpec = TrainingMotion.microTween(reducedMotion),
                                        label = "switch_plan_border_${plan.id}",
                                    )
                                    val chipText by animateColorAsState(
                                        targetValue = if (plan.isActive) colors.onAccent else colors.primaryText,
                                        animationSpec = TrainingMotion.microTween(reducedMotion),
                                        label = "switch_plan_text_${plan.id}",
                                    )
                                    Surface(
                                        color = chipBg,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.5.dp, chipBorder),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .pressableScale(switchInteraction, pressedScale = 0.92f)
                                            .clip(RoundedCornerShape(50))
                                            .clickable(
                                                interactionSource = switchInteraction,
                                                indication = LocalIndication.current,
                                                role = Role.Tab,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    if (!plan.isActive) {
                                                        scope.launch { repository.activateExistingPlan(plan.id) }
                                                    }
                                                },
                                            )
                                            .testTag("switch_plan_${plan.id}"),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text = if (plan.isArchived) "${plan.name} (ARCHIVED)" else plan.name,
                                                style = TrainingMonoStyles.microCaption,
                                                color = chipText,
                                            )
                                        }
                                    }
                                }
                                if (archivedCount > 0) {
                                    TextButton(
                                        onClick = { showArchivedPlans = !showArchivedPlans },
                                        modifier = Modifier.testTag("toggle_archived_plans_button"),
                                    ) {
                                        Text(
                                            text = if (showArchivedPlans) "HIDE ARCHIVED" else "ARCHIVED ($archivedCount)",
                                            style = TrainingMonoStyles.microCaption,
                                            color = colors.secondaryText,
                                        )
                                    }
                                }
                            }
                        }

                        if (activePlan != null) {
                            val incompleteCount = displayedDays.count { it.isIncompleteTrainingDay }

                            // Advanced Week Scope, Copy/Reset, and Plan Management — hidden by default to keep Plans dead simple
                            AnimatedVisibility(visible = showWeekOptions) {
                                Column {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Surface(
                                        color = colors.secondarySurface.copy(alpha = 0.88f),
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(1.5.dp, colors.accent.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                    KineticSlidingSegmentedBar(
                                        options = listOf(
                                            PlanScheduleScope.SPECIFIC_WEEK,
                                            PlanScheduleScope.TEMPLATE,
                                        ),
                                        selectedOption = scheduleScope,
                                        labelOf = {
                                            if (it == PlanScheduleScope.SPECIFIC_WEEK) "SPECIFIC WEEK" else "DEFAULT TEMPLATE"
                                        },
                                        testTagOf = {
                                            if (it == PlanScheduleScope.SPECIFIC_WEEK) "plans_mode_week"
                                            else "plans_mode_template"
                                        },
                                        onSelect = { scheduleScope = it },
                                        height = 42.dp,
                                    )

                                    if (scheduleScope == PlanScheduleScope.SPECIFIC_WEEK) {
                                        val isCurrentWeek = selectedWeekStart == currentWeekStart
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            TrainingTactileIconButton(
                                                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                                contentDescription = "Previous week",
                                                onClick = {
                                                    selectedWeekStartIso = selectedWeekStart.minusDays(7).toIsoString()
                                                },
                                                modifier = Modifier.testTag("plans_prev_week_button"),
                                            )
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Text(
                                                    text = selectedWeekStart.weekRangeLabel(),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = colors.primaryText,
                                                    modifier = Modifier.testTag("plans_week_label"),
                                                )
                                                Text(
                                                    text = if (isCurrentWeek) "THIS WEEK · EDITS APPLY ONLY TO THIS WEEK" else "WEEK SCHEDULE · ISOLATED FROM OTHER WEEKS",
                                                    style = TrainingMonoStyles.microCaption,
                                                    color = colors.accent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            TrainingTactileIconButton(
                                                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = "Next week",
                                                onClick = {
                                                    val nextStart = selectedWeekStart.plusDays(7)
                                                    val nextHasOverrides = weeklyOverrides.any {
                                                        it.planId == activePlan.id && it.weekStart == nextStart
                                                    }
                                                    val currentHasOverrides = weeklyOverrides.any {
                                                        it.planId == activePlan.id && it.weekStart == selectedWeekStart
                                                    }
                                                    selectedWeekStartIso = nextStart.toIsoString()
                                                    if (!nextHasOverrides && currentHasOverrides) {
                                                        val snapshotToCopy = displayedDays
                                                        scope.launch {
                                                            repository.copyWeekSchedule(
                                                                planId = activePlan.id,
                                                                sourceDays = snapshotToCopy,
                                                                targetWeekStart = nextStart,
                                                            )
                                                            snackbarHostState.showSnackbar("Drafted ${nextStart.weekRangeLabel()} from prior week (isolated)")
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.testTag("plans_next_week_button"),
                                            )
                                        }
                                        if (!isCurrentWeek) {
                                            TextButton(
                                                onClick = { selectedWeekStartIso = currentWeekStart.toIsoString() },
                                                modifier = Modifier
                                                    .align(Alignment.CenterHorizontally)
                                                    .testTag("plans_jump_this_week_button"),
                                            ) {
                                                Text(
                                                    text = "RETURN TO THIS WEEK",
                                                    style = TrainingMonoStyles.microCaption,
                                                    color = colors.accent,
                                                )
                                            }
                                        }

                                        // Quick Week-to-Week Copy Controls (clone split forward or pull prior week)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            val prevWeekStart = remember(selectedWeekStart) { selectedWeekStart.minusDays(7) }
                                            val nextWeekStart = remember(selectedWeekStart) { selectedWeekStart.plusDays(7) }

                                            Surface(
                                                color = colors.background,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, colors.divider),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 40.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        val prevDays = TrainingDashboardCalculators.resolveEffectiveWeekDays(
                                                            plan = activePlan,
                                                            weekStart = prevWeekStart,
                                                            weeklyOverrides = weeklyOverrides,
                                                        )
                                                        scope.launch {
                                                            repository.copyWeekSchedule(
                                                                planId = activePlan.id,
                                                                sourceDays = prevDays,
                                                                targetWeekStart = selectedWeekStart,
                                                            )
                                                            snackbarHostState.showSnackbar("Copied ${prevWeekStart.weekRangeLabel()} into this week")
                                                        }
                                                    }
                                                    .testTag("plans_copy_prev_week_button"),
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.ContentCopy,
                                                        contentDescription = null,
                                                        tint = colors.accent,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "COPY PREV WK",
                                                        style = TrainingMonoStyles.microCaption,
                                                        color = colors.primaryText,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }

                                            Surface(
                                                color = colors.background,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, colors.divider),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 40.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        scope.launch {
                                                            repository.copyWeekSchedule(
                                                                planId = activePlan.id,
                                                                sourceDays = displayedDays,
                                                                targetWeekStart = nextWeekStart,
                                                            )
                                                            selectedWeekStartIso = nextWeekStart.toIsoString()
                                                            snackbarHostState.showSnackbar("Cloned schedule to ${nextWeekStart.weekRangeLabel()}")
                                                        }
                                                    }
                                                    .testTag("plans_copy_next_week_button"),
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.ContentCopy,
                                                        contentDescription = null,
                                                        tint = colors.accent,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "CLONE TO NEXT WK",
                                                        style = TrainingMonoStyles.microCaption,
                                                        color = colors.primaryText,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }

                                        // Secondary Week Controls: Restore from Template OR Start Blank Week
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Surface(
                                                color = colors.background,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, colors.divider),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 40.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        scope.launch {
                                                            repository.resetWeekFromTemplate(
                                                                planId = activePlan.id,
                                                                weekStart = selectedWeekStart,
                                                            )
                                                            snackbarHostState.showSnackbar("Restored ${selectedWeekStart.weekRangeLabel()} from template")
                                                        }
                                                    }
                                                    .testTag("plans_reset_week_template_button"),
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.RestartAlt,
                                                        contentDescription = null,
                                                        tint = colors.secondaryText,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "RESET TEMPLATE",
                                                        style = TrainingMonoStyles.microCaption,
                                                        color = colors.secondaryText,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }

                                            Surface(
                                                color = colors.background,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, colors.divider),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 40.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        scope.launch {
                                                            repository.clearWeekToBlank(
                                                                planId = activePlan.id,
                                                                weekStart = selectedWeekStart,
                                                            )
                                                            snackbarHostState.showSnackbar("Cleared ${selectedWeekStart.weekRangeLabel()} to blank week")
                                                        }
                                                    }
                                                    .testTag("plans_blank_week_button"),
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.DeleteOutline,
                                                        contentDescription = null,
                                                        tint = colors.secondaryText,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "BLANK WEEK",
                                                        style = TrainingMonoStyles.microCaption,
                                                        color = colors.secondaryText,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = "Reusable default schedule used for all uncustomized weeks. Changing the template never alters completed workout logs or already-customized weeks.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText,
                                        )
                                    }
                                        }
                                    }

                                    // Saved Plan Management Bar: Review, Duplicate, Archive, Delete
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        DayUtilityChip(
                                            label = "REVIEW",
                                            icon = Icons.Filled.Checklist,
                                            enabled = true,
                                            onClick = { showPlanReviewDialog = true },
                                            testTag = "plan_review_button",
                                        )
                                        DayUtilityChip(
                                            label = "DUPLICATE PLAN",
                                            icon = Icons.Filled.ContentCopy,
                                            enabled = true,
                                            onClick = {
                                                scope.launch {
                                                    repository.duplicatePlan(activePlan.id)
                                                    snackbarHostState.showSnackbar("Duplicated ${activePlan.name}")
                                                }
                                            },
                                            testTag = "plan_duplicate_button",
                                        )
                                        DayUtilityChip(
                                            label = if (activePlan.isArchived) "UNARCHIVE" else "ARCHIVE",
                                            icon = if (activePlan.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                            enabled = true,
                                            onClick = {
                                                scope.launch {
                                                    repository.setPlanArchived(activePlan.id, !activePlan.isArchived)
                                                    snackbarHostState.showSnackbar(
                                                        if (activePlan.isArchived) "Restored ${activePlan.name}" else "Archived ${activePlan.name}",
                                                    )
                                                }
                                            },
                                            testTag = "plan_archive_button",
                                        )
                                        DayUtilityChip(
                                            label = "DELETE",
                                            icon = Icons.Filled.DeleteOutline,
                                            enabled = true,
                                            onClick = { showDeletePlanConfirm = true },
                                            testTag = "plan_delete_button",
                                        )
                                    }
                                }
                            }

                            if (incompleteCount > 0) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    color = colors.secondarySurface.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("plans_incomplete_warning_banner"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.WarningAmber,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "$incompleteCount day(s) need exercises — tap a day to pick or auto-fill.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                if (activePlan == null) {
                    item(key = "plan_builder") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                color = colors.accentSubtle,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "FASTEST WAY TO START",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.accent,
                                    )
                                    Text(
                                        text = "Pick your days, goal, and gear — we fill every training day with matched exercises automatically.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.primaryText,
                                    )
                                    TrainingPrimaryButton(
                                        text = "OPEN 10-SECOND PLAN BUILDER",
                                        trailingIcon = Icons.Filled.AutoAwesome,
                                        onClick = { showCreateNewPlanModal = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("plans_open_smart_builder_button"),
                                    )
                                }
                            }

                            Text(
                                text = "OR PICK A QUICK TEMPLATE BELOW",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.secondaryText,
                            )

                            // Blank From Scratch option
                            val scratchInteraction = remember { MutableInteractionSource() }
                            val scratchBg by animateColorAsState(
                                targetValue = if (buildFromScratchInline) colors.accentSubtle else colors.secondarySurface,
                                animationSpec = TrainingMotion.microTween(reducedMotion),
                                label = "scratch_card_bg",
                            )
                            val scratchBorder by animateColorAsState(
                                targetValue = if (buildFromScratchInline) colors.accent else colors.divider,
                                animationSpec = TrainingMotion.microTween(reducedMotion),
                                label = "scratch_card_border",
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressableScale(scratchInteraction, pressedScale = 0.975f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(scratchBg)
                                    .border(
                                        width = 1.dp,
                                        color = scratchBorder,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .clickable(
                                        interactionSource = scratchInteraction,
                                        indication = LocalIndication.current,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            buildFromScratchInline = true
                                        },
                                    )
                                    .padding(16.dp)
                                    .testTag("plan_template_SCRATCH"),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "BUILD FROM SCRATCH",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (buildFromScratchInline) colors.accent else colors.primaryText,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Start with 7 configurable blank days and assign anatomical muscle groups yourself.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText,
                                    )
                                }
                                if (buildFromScratchInline) {
                                    EditorialStatusTag(
                                        label = "SELECTED",
                                        containerColor = colors.accent,
                                        contentColor = colors.onAccent,
                                    )
                                }
                            }

                            TrainingRepository.PlanTemplate.entries.forEach { template ->
                                val isSelected = !buildFromScratchInline && selectedTemplate == template
                                val templateInteraction = remember { MutableInteractionSource() }
                                val tplBg by animateColorAsState(
                                    targetValue = if (isSelected) colors.accentSubtle else colors.secondarySurface,
                                    animationSpec = TrainingMotion.microTween(reducedMotion),
                                    label = "tpl_bg_${template.name}",
                                )
                                val tplBorder by animateColorAsState(
                                    targetValue = if (isSelected) colors.accent else colors.divider,
                                    animationSpec = TrainingMotion.microTween(reducedMotion),
                                    label = "tpl_border_${template.name}",
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pressableScale(templateInteraction, pressedScale = 0.975f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(tplBg)
                                        .border(
                                            width = 1.dp,
                                            color = tplBorder,
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .clickable(
                                            interactionSource = templateInteraction,
                                            indication = LocalIndication.current,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                buildFromScratchInline = false
                                                selectedTemplate = template
                                            },
                                        )
                                        .padding(16.dp)
                                        .testTag("plan_template_${template.name}"),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = template.label,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (isSelected) colors.accent else colors.primaryText,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = template.tagline,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText,
                                        )
                                    }
                                    if (isSelected) {
                                        EditorialStatusTag(
                                            label = "SELECTED",
                                            containerColor = colors.accent,
                                            contentColor = colors.onAccent,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            OutlinedTextField(
                                value = newPlanName,
                                onValueChange = { newPlanName = it },
                                label = { Text("BLOCK NAME (OPTIONAL)", style = MaterialTheme.typography.labelSmall) },
                                placeholder = { Text("e.g. WINTER STRENGTH BLOCK") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.accent,
                                    unfocusedBorderColor = colors.divider,
                                    focusedTextColor = colors.primaryText,
                                    unfocusedTextColor = colors.primaryText,
                                    focusedContainerColor = colors.secondarySurface,
                                    unfocusedContainerColor = colors.secondarySurface,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("create_plan_name_input"),
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            TrainingPrimaryButton(
                                text = if (buildFromScratchInline) "CREATE BLANK PLAN" else "ACTIVATE ${selectedTemplate.label}",
                                loadingText = "CREATING…",
                                successText = "PLAN ACTIVE",
                                buttonState = createButtonState,
                                trailingIcon = Icons.Filled.Add,
                                onClick = {
                                    if (createButtonState != ActionButtonState.IDLE) return@TrainingPrimaryButton
                                    createButtonState = ActionButtonState.LOADING
                                    scope.launch {
                                        if (buildFromScratchInline) {
                                            repository.createBlankScratchPlan(
                                                planName = newPlanName.ifBlank { "CUSTOM ANATOMICAL SPLIT" },
                                                description = "Custom user-authored anatomical split.",
                                            )
                                            createButtonState = ActionButtonState.IDLE
                                        } else {
                                            repository.createStandardAthleticPlan(
                                                planName = newPlanName.ifBlank { selectedTemplate.label },
                                                description = selectedTemplate.tagline,
                                                template = selectedTemplate,
                                            )
                                            createButtonState = ActionButtonState.IDLE
                                            onPlanCreatedReturnHome()
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("create_plan_submit_button"),
                            )
                        }
                    }
                } else {
                    itemsIndexed(displayedDays, key = { _, d -> "${scheduleScope.name}_${selectedWeekStartIso}_${d.dayOfWeek}" }) { dayIndex, day ->
                        val isExpanded = expandedDayDow == day.dayOfWeek
                        val dowLabel = when (day.dayOfWeek) {
                            1 -> "MON"
                            2 -> "TUE"
                            3 -> "WED"
                            4 -> "THU"
                            5 -> "FRI"
                            6 -> "SAT"
                            else -> "SUN"
                        }
                        val interactionSource = remember { MutableInteractionSource() }
                        val chevronRotation by animateFloatAsState(
                            targetValue = if (isExpanded) 180f else 0f,
                            animationSpec = TrainingMotion.popSpring(reducedMotion),
                            label = "day_chevron_rot_${day.dayOfWeek}",
                        )
                        val chevronTint by animateColorAsState(
                            targetValue = if (isExpanded) colors.accent else colors.mutedText,
                            animationSpec = TrainingMotion.microTween(reducedMotion),
                            label = "day_chevron_tint_${day.dayOfWeek}",
                        )

                        val isTodayDay = day.dayOfWeek == today.dayOfWeek() && selectedWeekStart == currentWeekStart
                        val dayCardBorder by animateColorAsState(
                            targetValue = when {
                                isExpanded -> colors.accent
                                isTodayDay && !day.isRestDay -> colors.accent.copy(alpha = 0.65f)
                                !day.isRestDay -> colors.divider
                                else -> colors.divider.copy(alpha = 0.5f)
                            },
                            animationSpec = TrainingMotion.microTween(reducedMotion),
                            label = "day_card_border_${day.dayOfWeek}",
                        )
                        val dayCardBg by animateColorAsState(
                            targetValue = when {
                                isExpanded -> colors.secondarySurface
                                !day.isRestDay -> colors.secondarySurface.copy(alpha = 0.55f)
                                else -> colors.background
                            },
                            animationSpec = TrainingMotion.microTween(reducedMotion),
                            label = "day_card_bg_${day.dayOfWeek}",
                        )

                        Surface(
                            color = dayCardBg,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(if (isExpanded || (isTodayDay && !day.isRestDay)) 1.5.dp else 1.dp, dayCardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 5.dp),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pressableScale(interactionSource, pressedScale = 0.985f, pressDepthDp = 1.dp)
                                        .clickable(
                                            interactionSource = interactionSource,
                                            indication = LocalIndication.current,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                expandedDayDow = if (isExpanded) null else day.dayOfWeek
                                            },
                                        )
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("plan_day_row_${day.dayOfWeek}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        day.isRestDay -> colors.background
                                                        isExpanded || isTodayDay -> colors.accent
                                                        else -> colors.accentSubtle
                                                    },
                                                )
                                                .border(
                                                    width = 1.5.dp,
                                                    color = if (day.isRestDay) colors.divider else colors.accent,
                                                    shape = CircleShape,
                                                ),
                                        ) {
                                            Text(
                                                text = dowLabel,
                                                style = TrainingMonoStyles.microCaption,
                                                color = when {
                                                    day.isRestDay -> colors.mutedText
                                                    isExpanded || isTodayDay -> colors.onAccent
                                                    else -> colors.accent
                                                },
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = day.title.uppercase(),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = if (day.isRestDay) colors.secondaryText else colors.primaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (isTodayDay) {
                                                    Surface(
                                                        color = colors.accentSubtle,
                                                        shape = RoundedCornerShape(50),
                                                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.65f)),
                                                    ) {
                                                        Text(
                                                            text = "TODAY",
                                                            style = TrainingMonoStyles.microCaption,
                                                            color = colors.accent,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                        )
                                                    }
                                                }
                                                if (showWeekOptions && day.isWeekCustomized && scheduleScope == PlanScheduleScope.SPECIFIC_WEEK) {
                                                    EditorialStatusTag(
                                                        label = "CUSTOM",
                                                        containerColor = colors.accentSubtle,
                                                        contentColor = colors.accent,
                                                        modifier = Modifier.testTag("week_override_badge_${day.dayOfWeek}"),
                                                    )
                                                }
                                                if (day.isIncompleteTrainingDay) {
                                                    EditorialStatusTag(
                                                        label = "0 EX",
                                                        containerColor = colors.warningSubtle,
                                                        contentColor = colors.warning,
                                                        modifier = Modifier.testTag("incomplete_day_badge_${day.dayOfWeek}"),
                                                    )
                                                }
                                            }
                                            Text(
                                                text = when {
                                                    day.isRestDay -> "REST & RECOVERY"
                                                    day.isIncompleteTrainingDay && day.muscleGroups.isNotEmpty() ->
                                                        "${day.muscleGroups.joinToString(" + ")} · TAP TO ADD EXERCISES"
                                                    day.isIncompleteTrainingDay -> "TAP EDIT TO ASSIGN MUSCLES"
                                                    day.muscleGroups.isEmpty() -> "${day.exercises.size} EXERCISES"
                                                    else -> "${day.muscleGroups.joinToString(" + ")} · ${day.exercises.size} EX"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (day.isIncompleteTrainingDay) colors.accent else colors.secondaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        TrainingTactileIconButton(
                                            icon = Icons.Filled.Edit,
                                            contentDescription = "Edit $dowLabel muscles and title",
                                            containerColor = colors.elevatedSurface,
                                            iconTint = colors.secondaryText,
                                            pressedTint = colors.accent,
                                            buttonSize = 34.dp,
                                            iconSize = 16.dp,
                                            showBorder = true,
                                            onClick = { editingDay = day },
                                            modifier = Modifier.testTag("edit_day_button_${day.dayOfWeek}"),
                                        )
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(if (isExpanded) colors.accentSubtle else Color.Transparent)
                                                .border(
                                                    width = 1.dp,
                                                    color = if (isExpanded) colors.accent else colors.divider,
                                                    shape = CircleShape,
                                                ),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ExpandMore,
                                                contentDescription = if (isExpanded) "Collapse $dowLabel" else "Expand $dowLabel",
                                                tint = chevronTint,
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .graphicsLayer { rotationZ = chevronRotation },
                                            )
                                        }
                                    }
                                }

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(colors.background.copy(alpha = 0.45f))
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                    // Day utility toolbar
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (scheduleScope == PlanScheduleScope.SPECIFIC_WEEK) {
                                            DayUtilityChip(
                                                label = "EDIT MUSCLES",
                                                icon = Icons.Filled.Edit,
                                                enabled = true,
                                                onClick = { editingDay = day },
                                                testTag = "edit_week_muscles_${day.dayOfWeek}",
                                            )
                                            if (day.isWeekCustomized) {
                                                DayUtilityChip(
                                                    label = "RESET TO TEMPLATE",
                                                    icon = Icons.Filled.RestartAlt,
                                                    enabled = true,
                                                    onClick = {
                                                        scope.launch {
                                                            repository.resetWeekDayToTemplate(
                                                                planId = activePlan.id,
                                                                weekStart = selectedWeekStart,
                                                                dayOfWeek = day.dayOfWeek,
                                                            )
                                                            snackbarHostState.showSnackbar("Reset $dowLabel to default template")
                                                        }
                                                    },
                                                    testTag = "reset_week_day_${day.dayOfWeek}",
                                                )
                                            }
                                        } else {
                                            DayUtilityChip(
                                                label = "MOVE UP",
                                                icon = Icons.Filled.ArrowUpward,
                                                enabled = dayIndex > 0,
                                                onClick = {
                                                    val prevDay = activePlan.days.getOrNull(dayIndex - 1) ?: return@DayUtilityChip
                                                    scope.launch { repository.swapPlanDays(day.id, prevDay.id) }
                                                },
                                                testTag = "swap_day_up_${day.dayOfWeek}",
                                            )
                                            DayUtilityChip(
                                                label = "MOVE DOWN",
                                                icon = Icons.Filled.ArrowDownward,
                                                enabled = dayIndex < activePlan.days.lastIndex,
                                                onClick = {
                                                    val nextDay = activePlan.days.getOrNull(dayIndex + 1) ?: return@DayUtilityChip
                                                    scope.launch { repository.swapPlanDays(day.id, nextDay.id) }
                                                },
                                                testTag = "swap_day_down_${day.dayOfWeek}",
                                            )
                                            DayUtilityChip(
                                                label = "DUPLICATE",
                                                icon = Icons.Filled.ContentCopy,
                                                enabled = true,
                                                onClick = { duplicatingDay = day },
                                                testTag = "duplicate_day_button_${day.dayOfWeek}",
                                            )
                                        }
                                    }

                                    if (day.isRestDay) {
                                        Text(
                                            text = "Scheduled recovery day. Tap Edit to assign anatomical muscles and convert to a training day.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText,
                                        )
                                    } else {
                                        if (day.exercises.isNotEmpty()) {
                                            TrainingPrimaryButton(
                                                text = "START ${day.title.uppercase().take(20)} NOW",
                                                trailingIcon = Icons.Filled.PlayArrow,
                                                onClick = {
                                                    scope.launch {
                                                        when (val res = repository.startWorkoutForDay(day.id, today)) {
                                                            is StartWorkoutResult.OpenSession -> {
                                                                onOpenActiveSession(res.sessionId)
                                                            }
                                                            is StartWorkoutResult.ActiveSessionConflict -> {
                                                                snackbarHostState.showSnackbar(
                                                                    "Finish or cancel \"${res.activeSessionTitle}\" first.",
                                                                )
                                                            }
                                                            is StartWorkoutResult.Error -> {
                                                                snackbarHostState.showSnackbar(res.message)
                                                            }
                                                        }
                                                    }
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("start_plan_day_${day.dayOfWeek}"),
                                            )
                                        }
                                        if (day.exercises.isEmpty()) {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = if (day.muscleGroups.isNotEmpty()) {
                                                        "Muscles set (${day.muscleGroups.joinToString(", ")}) — tap Auto-Fill to load 4 matched exercises instantly, or pick them yourself."
                                                    } else {
                                                        "No exercises locked in yet. Tap Edit to pick muscles or add exercises below."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.secondaryText,
                                                )
                                                if (day.muscleGroups.isNotEmpty()) {
                                                    TrainingPrimaryButton(
                                                        text = "AUTO-FILL EXERCISES",
                                                        trailingIcon = Icons.Filled.AutoAwesome,
                                                        onClick = {
                                                            scope.launch {
                                                                val addedCount = repository.autoFillExercisesForDay(
                                                                    planId = activePlan.id,
                                                                    day = day,
                                                                    weekStart = selectedWeekStart,
                                                                    isSpecificWeek = scheduleScope == PlanScheduleScope.SPECIFIC_WEEK,
                                                                    preferredUnit = preferredUnit,
                                                                )
                                                                snackbarHostState.showSnackbar(
                                                                    if (addedCount > 0) {
                                                                        "Added $addedCount matched exercises to ${day.title}"
                                                                    } else {
                                                                        "No additional exercises available to auto-fill"
                                                                    },
                                                                )
                                                            }
                                                        },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("auto_fill_exercises_day_${day.dayOfWeek}"),
                                                    )
                                                }
                                            }
                                        } else {
                                            day.exercises.forEachIndexed { exIdx, ex ->
                                                val exRowInteraction = remember { MutableInteractionSource() }
                                                val isExPressed by exRowInteraction.collectIsPressedAsState()
                                                val exRowBorder by animateColorAsState(
                                                    targetValue = if (isExPressed) colors.accent.copy(alpha = 0.55f) else colors.divider.copy(alpha = 0.4f),
                                                    animationSpec = TrainingMotion.microTween(reducedMotion),
                                                    label = "planned_ex_border_${ex.id}",
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .pressableScale(exRowInteraction, pressedScale = 0.98f)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(colors.elevatedSurface.copy(alpha = 0.45f))
                                                        .border(1.dp, exRowBorder, RoundedCornerShape(12.dp))
                                                        .clickable(
                                                            interactionSource = exRowInteraction,
                                                            indication = LocalIndication.current,
                                                            onClick = {
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                editingExercise = day to ex
                                                            },
                                                        )
                                                        .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp)
                                                        .testTag("planned_exercise_row_${ex.id}"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = ex.name.uppercase(),
                                                            style = MaterialTheme.typography.titleMedium,
                                                            color = colors.primaryText,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        val loadDesc = if (ex.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && ex.defaultWeight != null) {
                                                            "${ex.targetSets}×${ex.targetReps}  ·  ${formatWeightTrimmed(ex.defaultWeight)} ${ex.weightUnit.label}  ·  ${ex.restSeconds}S REST"
                                                        } else {
                                                            "${ex.targetSets}×${ex.targetReps}  ·  ${ex.loadType.name.replace("_", " ")}  ·  ${ex.restSeconds}S REST"
                                                        }
                                                        Text(
                                                            text = "${ex.muscleGroup.uppercase()}  ·  $loadDesc",
                                                            style = TrainingMonoStyles.microCaption,
                                                            color = colors.secondaryText,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        if (ex.notes.isNotBlank()) {
                                                            Text(
                                                                text = ex.notes,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = colors.mutedText,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        if (exIdx > 0 && !day.isWeekCustomized) {
                                                            TrainingTactileIconButton(
                                                                icon = Icons.Filled.ArrowUpward,
                                                                contentDescription = "Move ${ex.name} up",
                                                                containerColor = colors.background.copy(alpha = 0.35f),
                                                                iconTint = colors.mutedText,
                                                                pressedTint = colors.accent,
                                                                buttonSize = 34.dp,
                                                                iconSize = 16.dp,
                                                                showBorder = false,
                                                                onClick = {
                                                                    val ids = day.exercises.map { it.id }.toMutableList()
                                                                    val tmp = ids[exIdx - 1]
                                                                    ids[exIdx - 1] = ids[exIdx]
                                                                    ids[exIdx] = tmp
                                                                    scope.launch { repository.reorderPlannedExercises(day.id, ids) }
                                                                },
                                                            )
                                                        }
                                                        TrainingTactileIconButton(
                                                            icon = Icons.Filled.DeleteOutline,
                                                            contentDescription = "Remove ${ex.name}",
                                                            containerColor = colors.background.copy(alpha = 0.35f),
                                                            iconTint = colors.mutedText,
                                                            pressedTint = colors.warning,
                                                            buttonSize = 34.dp,
                                                            iconSize = 18.dp,
                                                            showBorder = false,
                                                            onClick = {
                                                                scope.launch {
                                                                    if (day.isWeekCustomized) {
                                                                        repository.removeWeekOverrideExercise(ex.id)
                                                                    } else {
                                                                        repository.removePlannedExercise(ex.id)
                                                                    }
                                                                    val res = snackbarHostState.showSnackbar(
                                                                        message = "Removed ${ex.name}",
                                                                        actionLabel = "UNDO",
                                                                        duration = SnackbarDuration.Short,
                                                                    )
                                                                    if (res == SnackbarResult.ActionPerformed) {
                                                                        if (day.isWeekCustomized) {
                                                                            repository.addExerciseToWeekDayOverride(
                                                                                planId = activePlan.id,
                                                                                weekStart = selectedWeekStart,
                                                                                dayOfWeek = day.dayOfWeek,
                                                                                name = ex.name,
                                                                                muscleGroup = ex.muscleGroup,
                                                                                targetSets = ex.targetSets,
                                                                                targetReps = ex.targetReps,
                                                                                loadType = ex.loadType,
                                                                                defaultWeight = ex.defaultWeight,
                                                                                weightUnit = ex.weightUnit,
                                                                                restSeconds = ex.restSeconds,
                                                                                catalogExerciseId = ex.catalogExerciseId,
                                                                                notes = ex.notes,
                                                                            )
                                                                        } else {
                                                                            repository.addPlannedExerciseToDay(
                                                                                workoutDayId = day.id,
                                                                                name = ex.name,
                                                                                muscleGroup = ex.muscleGroup,
                                                                                targetSets = ex.targetSets,
                                                                                targetReps = ex.targetReps,
                                                                                loadType = ex.loadType,
                                                                                defaultWeight = ex.defaultWeight,
                                                                                weightUnit = ex.weightUnit,
                                                                                restSeconds = ex.restSeconds,
                                                                                catalogExerciseId = ex.catalogExerciseId,
                                                                                notes = ex.notes,
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            },
                                                            modifier = Modifier.testTag("remove_exercise_${ex.id}"),
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            TrainingSecondaryButton(
                                                text = "BROWSE LIBRARY",
                                                leadingIcon = Icons.Filled.Explore,
                                                onClick = {
                                                    onBrowseExercisesForDay(day.id, day.muscleGroups.firstOrNull())
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("browse_exercises_day_${day.dayOfWeek}"),
                                            )
                                            TrainingSecondaryButton(
                                                text = "SELECT EXERCISES",
                                                leadingIcon = Icons.Filled.Add,
                                                onClick = { addingExerciseToDay = day },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("add_exercise_day_${day.dayOfWeek}"),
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

@Composable
private fun DayUtilityChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (isPressed && enabled) colors.accent.copy(alpha = 0.7f) else colors.divider,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "utility_chip_border",
    )
    val contentTint by animateColorAsState(
        targetValue = when {
            !enabled -> colors.mutedText.copy(alpha = 0.4f)
            isPressed -> colors.accent
            else -> colors.primaryText
        },
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "utility_chip_tint",
    )

    Surface(
        color = colors.elevatedSurface,
        shape = RoundedCornerShape(50),
        border = BorderStroke(if (isPressed && enabled) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .pressableScale(interactionSource, pressedScale = if (enabled) 0.92f else 1f)
            .clip(RoundedCornerShape(50))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentTint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = TrainingMonoStyles.microCaption,
                color = contentTint,
            )
        }
    }
}
