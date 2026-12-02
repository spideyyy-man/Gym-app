package com.example.feature.destinations

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.AnatomicalBodyMap
import com.example.core.designsystem.AnatomicalExerciseAnimationCanvas
import com.example.core.designsystem.EditorialDivider
import com.example.core.designsystem.EditorialSectionHeader
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.TrainingPrimaryButton
import com.example.core.designsystem.TrainingTactileIconButton
import com.example.core.designsystem.pressableScale
import com.example.data.local.ExerciseLoadType
import com.example.data.local.WeightUnit
import com.example.data.repository.TrainingRepository
import com.example.domain.model.ExerciseDefinition
import com.example.domain.model.ExerciseMediaStatus
import com.example.domain.model.ExerciseReferenceCatalog
import com.example.domain.model.WorkoutDayPlan
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Dedicated Full-Screen Exercise Dossier.
 *
 * Displays:
 * - Immersive looping anatomical exercise demonstration with Play/Pause control
 * - Qualitative anterior/posterior Anatomical Body Map (NO fabricated EMG percentages)
 * - Primary vs. Secondary muscles, equipment, movement classification & difficulty
 * - Starting position, step-by-step execution cues, common mistakes, breathing guidance
 * - Recommended programming & rest timer defaults
 * - Tappable exercise alternatives
 * - Transparent Media Verification & Licensing badge
 * - Direct "Add to Workout Day" modal with duplicate-exercise safeguard
 */
@Composable
fun ExerciseDetailScreen(
    exerciseId: String,
    targetDayId: Long?,
    repository: TrainingRepository,
    onNavigateBack: () -> Unit,
    onOpenAlternative: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val rawData by repository.dashboardDataFlow.collectAsStateWithLifecycle(initialValue = null)

    val allExercises = remember(rawData?.customExercises) {
        ExerciseReferenceCatalog.presetExercises + rawData?.customExercises.orEmpty()
    }
    val exercise = remember(exerciseId, allExercises) {
        allExercises.firstOrNull { it.id == exerciseId }
    }

    var isAnimationPlaying by rememberSaveable(exerciseId) { mutableStateOf(true) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("exercise_detail_screen"),
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (exercise != null) {
                Surface(
                    color = colors.secondarySurface,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    Column {
                        EditorialDivider()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                        ) {
                            TrainingPrimaryButton(
                                text = if (targetDayId != null) "ADD TO SELECTED DAY" else "ADD TO WORKOUT PLAN",
                                onClick = { showAddDialog = true },
                                trailingIcon = Icons.Filled.Add,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("exercise_detail_add_to_plan_button"),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        if (exercise == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "EXERCISE NOT FOUND",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.primaryText,
                )
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(onClick = onNavigateBack) {
                    Text("RETURN TO LIBRARY", color = colors.accent)
                }
            }
            return@Scaffold
        }

        val mediaMapping = remember(exercise) { ExerciseReferenceCatalog.mediaForExercise(exercise) }
        val mediaStatus = remember(exercise) { ExerciseReferenceCatalog.mediaStatusForExercise(exercise) }
        val alternatives = remember(exercise, allExercises) {
            exercise.alternativeIds.mapNotNull { altId -> allExercises.firstOrNull { it.id == altId } }
        }
        val preferredUnit = rawData?.userProfile?.preferredUnit ?: WeightUnit.KG

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TrainingTactileIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to exercise library",
                        horizontalNudgeDp = (-3).dp,
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("exercise_detail_back_button"),
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EditorialStatusTag(
                            label = if (exercise.isCustom) "CUSTOM EXERCISE" else exercise.primaryGroup,
                            containerColor = if (exercise.isCustom) colors.accentSubtle else colors.secondarySurface,
                            contentColor = if (exercise.isCustom) colors.accent else colors.primaryText,
                            borderColor = colors.divider,
                        )
                        if (exercise.isCustom && exercise.customEntityId != null) {
                            TrainingTactileIconButton(
                                icon = Icons.Filled.Delete,
                                contentDescription = "Delete custom exercise",
                                iconTint = colors.warning,
                                pressedTint = colors.warning,
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.testTag("exercise_detail_delete_custom_button"),
                            )
                        }
                    }
                }
            }

            // Immersive Kinematic Animation Stage
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(248.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, colors.divider, RoundedCornerShape(22.dp)),
                ) {
                    AnatomicalExerciseAnimationCanvas(
                        pose = exercise.animationPose,
                        exerciseName = exercise.name,
                        isPlaying = isAnimationPlaying,
                        showPhaseLabel = true,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("exercise_detail_animation_stage"),
                    )

                    // Play / Pause control bottom-right with scale+fade morph & border glow
                    val playInteraction = remember { MutableInteractionSource() }
                    val isPlayPressed by playInteraction.collectIsPressedAsState()
                    val playBorder by animateColorAsState(
                        targetValue = if (isPlayPressed) colors.accent else colors.divider,
                        animationSpec = TrainingMotion.microTween(reducedMotion),
                        label = "play_pause_border",
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .pressableScale(playInteraction, pressedScale = 0.86f)
                            .clip(CircleShape)
                            .background(colors.background.copy(alpha = 0.88f))
                            .border(1.dp, playBorder, CircleShape)
                            .clickable(
                                interactionSource = playInteraction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isAnimationPlaying = !isAnimationPlaying
                                },
                            )
                            .testTag("exercise_detail_play_pause_button"),
                    ) {
                        AnimatedContent(
                            targetState = isAnimationPlaying,
                            transitionSpec = {
                                (fadeIn(TrainingMotion.microTween(reducedMotion)) +
                                    scaleIn(TrainingMotion.popSpring(reducedMotion), initialScale = 0.7f)) togetherWith
                                    (fadeOut(TrainingMotion.microTween(reducedMotion)) +
                                        scaleOut(TrainingMotion.microTween(reducedMotion), targetScale = 0.7f))
                            },
                            label = "play_pause_icon_morph",
                        ) { playing ->
                            Icon(
                                imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (playing) "Pause demonstration" else "Play demonstration",
                                tint = colors.accent,
                            )
                        }
                    }
                }
            }

            // Headline & Classification Pills
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = exercise.name.uppercase(),
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.primaryText,
                        modifier = Modifier.testTag("exercise_detail_title"),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EditorialStatusTag(
                            label = exercise.equipment.label,
                            containerColor = colors.secondarySurface,
                            contentColor = colors.primaryText,
                            borderColor = colors.divider,
                        )
                        EditorialStatusTag(
                            label = exercise.movementType.label,
                            containerColor = colors.accentSubtle,
                            contentColor = colors.accent,
                        )
                        EditorialStatusTag(
                            label = exercise.difficulty.label,
                            containerColor = colors.secondarySurface,
                            contentColor = colors.secondaryText,
                            borderColor = colors.divider,
                        )
                        EditorialStatusTag(
                            label = when (mediaStatus) {
                                ExerciseMediaStatus.ANIMATION_AVAILABLE -> "ANIMATED DEMO"
                                ExerciseMediaStatus.STATIC_FALLBACK -> "STATIC GUIDE"
                                ExerciseMediaStatus.MISSING_MEDIA -> "TEXT GUIDE"
                            },
                            containerColor = if (mediaStatus == ExerciseMediaStatus.ANIMATION_AVAILABLE) colors.accentSubtle else colors.elevatedSurface,
                            contentColor = if (mediaStatus == ExerciseMediaStatus.ANIMATION_AVAILABLE) colors.accent else colors.secondaryText,
                            modifier = Modifier.testTag("exercise_detail_media_status_badge"),
                        )
                    }
                }
            }

            // Qualitative Anatomical Muscle Activation Map
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EditorialSectionHeader(eyebrow = "ANATOMICAL MUSCLE TARGETING")

                    AnatomicalBodyMap(
                        primarySubgroups = exercise.primarySubgroups,
                        secondarySubgroups = exercise.secondarySubgroups,
                        modifier = Modifier.testTag("exercise_detail_body_map"),
                    )

                    Surface(
                        color = colors.secondarySurface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent),
                                )
                                Text(
                                    text = "PRIMARY: " + if (exercise.primarySubgroups.isNotEmpty()) {
                                        exercise.primarySubgroups.joinToString(" · ") { it.displayName }
                                    } else {
                                        exercise.primaryGroup
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.primaryText,
                                )
                            }
                            if (exercise.secondarySubgroups.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(colors.warning),
                                    )
                                    Text(
                                        text = "SECONDARY: " + exercise.secondarySubgroups.joinToString(" · ") { it.displayName },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.secondaryText,
                                    )
                                }
                            }
                            Text(
                                text = "Qualitative anatomical emphasis (no fabricated EMG activation percentages).",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText,
                            )
                        }
                    }
                }
            }

            // Recommended Programming Strip
            item {
                Surface(
                    color = colors.secondarySurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.divider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        ProgrammingStatBlock("PRESCRIPTION", "${exercise.defaultSets} SETS")
                        ProgrammingStatBlock("REP RANGE", exercise.recommendedRepRange.uppercase())
                        ProgrammingStatBlock("DEFAULT REST", "${exercise.defaultRestSeconds}S")
                    }
                }
            }

            // Starting Position & Execution Steps
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EditorialSectionHeader(eyebrow = "EXECUTION PROTOCOL")
                    DossierCard(title = "STARTING POSITION") {
                        Text(
                            text = exercise.startingPosition,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.primaryText,
                        )
                    }
                    DossierCard(title = "STEP-BY-STEP EXECUTION") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            exercise.executionSteps.forEachIndexed { idx, step ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "0${idx + 1}",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.accent,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                    Text(
                                        text = step,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.primaryText,
                                    )
                                }
                            }
                        }
                    }
                    DossierCard(title = "COMMON MISTAKES") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            exercise.commonMistakes.forEach { mistake ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = colors.warning,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .padding(top = 2.dp),
                                    )
                                    Text(
                                        text = mistake,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.secondaryText,
                                    )
                                }
                            }
                        }
                    }
                    DossierCard(title = "BREATHING GUIDANCE") {
                        Text(
                            text = exercise.breathingGuidance,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondaryText,
                        )
                    }
                }
            }

            // Exercise Alternatives
            if (alternatives.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EditorialSectionHeader(eyebrow = "EXERCISE ALTERNATIVES")
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            alternatives.forEach { alt ->
                                val altInteraction = remember { MutableInteractionSource() }
                                val isAltPressed by altInteraction.collectIsPressedAsState()
                                val altBorder by animateColorAsState(
                                    targetValue = if (isAltPressed) colors.accent.copy(alpha = 0.65f) else colors.divider,
                                    animationSpec = TrainingMotion.microTween(reducedMotion),
                                    label = "alt_border_${alt.id}",
                                )
                                val altArrowNudgePx by animateFloatAsState(
                                    targetValue = if (isAltPressed && !reducedMotion) with(density) { 4.dp.toPx() } else 0f,
                                    animationSpec = TrainingMotion.tactileSpring(reducedMotion),
                                    label = "alt_arrow_nudge_${alt.id}",
                                )

                                Surface(
                                    color = colors.secondarySurface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, altBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pressableScale(altInteraction, pressedScale = 0.975f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(
                                            interactionSource = altInteraction,
                                            indication = LocalIndication.current,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onOpenAlternative(alt.id)
                                            },
                                        )
                                        .testTag("exercise_alternative_${alt.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 56.dp)
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = alt.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.primaryText,
                                            )
                                            Text(
                                                text = "${alt.equipment.label} · ${alt.movementType.label} · ${alt.primaryGroup}",
                                                style = TrainingMonoStyles.microCaption,
                                                color = colors.secondaryText,
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "Open ${alt.name}",
                                            tint = colors.accent,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .graphicsLayer { translationX = altArrowNudgePx },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Media Verification & Attribution Disclosure
            item {
                Surface(
                    color = colors.secondarySurface.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.divider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "MEDIA VERIFIED · ${mediaMapping.mediaSource.uppercase()}",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.primaryText,
                            )
                            Text(
                                text = mediaMapping.licenseReference,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }

        if (showAddDialog) {
            val activeDays = rawData?.activePlan?.days.orEmpty()
            AddExerciseToDayModal(
                exercise = exercise,
                days = activeDays,
                initialTargetDayId = targetDayId,
                preferredUnit = preferredUnit,
                onDismiss = { showAddDialog = false },
                onConfirmAdd = { selectedDay, sets, reps, weight, restSeconds ->
                    scope.launch {
                        repository.addPlannedExerciseToDay(
                            workoutDayId = selectedDay.id,
                            name = exercise.name,
                            muscleGroup = exercise.primaryGroup,
                            targetSets = sets,
                            targetReps = reps,
                            loadType = exercise.loadType,
                            defaultWeight = weight,
                            weightUnit = preferredUnit,
                            restSeconds = restSeconds,
                            catalogExerciseId = exercise.id,
                        )
                        showAddDialog = false
                        snackbarHostState.showSnackbar("Added ${exercise.name} to ${selectedDay.title}")
                    }
                },
            )
        }

        if (showDeleteConfirm && exercise.customEntityId != null) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                containerColor = colors.secondarySurface,
                title = {
                    Text(
                        text = "DELETE CUSTOM EXERCISE?",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.primaryText,
                    )
                },
                text = {
                    Text(
                        text = "Removes \"${exercise.name}\" from your custom library. Preset exercises and completed workout history remain untouched.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondaryText,
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            scope.launch {
                                repository.deleteCustomExercise(exercise.customEntityId)
                                showDeleteConfirm = false
                                onNavigateBack()
                            }
                        },
                    ) {
                        Text("DELETE", color = colors.warning)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("CANCEL", color = colors.secondaryText)
                    }
                },
            )
        }
    }
}

@Composable
private fun ProgrammingStatBlock(label: String, value: String) {
    val colors = TrainingTheme.colors
    Column {
        Text(
            text = label,
            style = TrainingMonoStyles.microCaption,
            color = colors.mutedText,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = colors.primaryText,
        )
    }
}

@Composable
private fun DossierCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = TrainingTheme.colors
    Surface(
        color = colors.secondarySurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.divider),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = TrainingMonoStyles.microCaption,
                color = colors.accent,
            )
            content()
        }
    }
}

@Composable
private fun AddExerciseToDayModal(
    exercise: ExerciseDefinition,
    days: List<WorkoutDayPlan>,
    initialTargetDayId: Long?,
    preferredUnit: WeightUnit,
    onDismiss: () -> Unit,
    onConfirmAdd: (WorkoutDayPlan, Int, Int, Double?, Int) -> Unit,
) {
    val colors = TrainingTheme.colors
    val defaultDay = remember(days, initialTargetDayId) {
        days.firstOrNull { it.id == initialTargetDayId }
            ?: days.firstOrNull { !it.isRestDay }
            ?: days.firstOrNull()
    }
    var selectedDayId by remember(defaultDay) { mutableStateOf(defaultDay?.id) }
    var setsText by remember { mutableStateOf(exercise.defaultSets.toString()) }
    var repsText by remember { mutableStateOf(exercise.defaultReps.toString()) }
    var restText by remember { mutableStateOf(exercise.defaultRestSeconds.toString()) }
    val initialWeight = remember(exercise, preferredUnit) {
        exercise.defaultWeightKg?.let { kg ->
            if (preferredUnit == WeightUnit.KG) kg else ((kg * 2.20462) * 2.0).roundToInt() / 2.0
        }
    }
    var weightText by remember { mutableStateOf(initialWeight?.toString() ?: "") }

    val selectedDay = days.firstOrNull { it.id == selectedDayId }
    val alreadyExistsOnDay = selectedDay?.exercises?.any {
        it.catalogExerciseId == exercise.id || it.name.equals(exercise.name, ignoreCase = true)
    } == true

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.secondarySurface,
        title = {
            Text(
                text = "ASSIGN TO WORKOUT DAY",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.primaryText,
            )
        },
        text = {
            if (days.isEmpty()) {
                Text(
                    text = "Create a workout plan in the Plans tab first to assign exercises to specific training days.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.accent,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val dayShort = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
                        val modalReducedMotion = TrainingTheme.reducedMotion
                        val modalHaptic = LocalHapticFeedback.current
                        days.forEach { day ->
                            val selected = day.id == selectedDayId
                            val dayChipInteraction = remember { MutableInteractionSource() }
                            val chipBg by animateColorAsState(
                                targetValue = if (selected) colors.accent else colors.elevatedSurface,
                                animationSpec = TrainingMotion.microTween(modalReducedMotion),
                                label = "assign_day_bg_${day.dayOfWeek}",
                            )
                            val chipTitleColor by animateColorAsState(
                                targetValue = if (selected) colors.onAccent else colors.primaryText,
                                animationSpec = TrainingMotion.microTween(modalReducedMotion),
                                label = "assign_day_title_${day.dayOfWeek}",
                            )
                            Surface(
                                color = chipBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .pressableScale(dayChipInteraction, pressedScale = 0.92f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(
                                        interactionSource = dayChipInteraction,
                                        indication = LocalIndication.current,
                                        role = Role.Tab,
                                        onClick = {
                                            modalHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedDayId = day.id
                                        },
                                    )
                                    .testTag("assign_day_chip_${day.dayOfWeek}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = dayShort.getOrElse(day.dayOfWeek - 1) { "D${day.dayOfWeek}" },
                                        style = TrainingMonoStyles.microCaption,
                                        color = chipTitleColor,
                                    )
                                    Text(
                                        text = if (day.isRestDay) "REST" else "${day.exercises.size} EX",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) colors.onAccent.copy(alpha = 0.8f) else colors.mutedText,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    if (alreadyExistsOnDay) {
                        Surface(
                            color = colors.warning.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("duplicate_exercise_warning"),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = colors.warning,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Already scheduled on ${selectedDay.title}. You can still add another block if intended.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.primaryText,
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = setsText,
                            onValueChange = { setsText = it.filter(Char::isDigit) },
                            label = { Text("Sets") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = repsText,
                            onValueChange = { repsText = it.filter(Char::isDigit) },
                            label = { Text("Reps") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = restText,
                            onValueChange = { restText = it.filter(Char::isDigit) },
                            label = { Text("Rest (s)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (exercise.loadType == ExerciseLoadType.EXTERNAL_WEIGHT) {
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = { Text("Starting Load (${preferredUnit.label})") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (selectedDay != null) {
                TextButton(
                    onClick = {
                        onConfirmAdd(
                            selectedDay,
                            setsText.toIntOrNull()?.coerceIn(1, 12) ?: exercise.defaultSets,
                            repsText.toIntOrNull()?.coerceIn(1, 100) ?: exercise.defaultReps,
                            weightText.toDoubleOrNull(),
                            restText.toIntOrNull()?.coerceIn(15, 600) ?: exercise.defaultRestSeconds,
                        )
                    },
                    modifier = Modifier.testTag("confirm_assign_exercise_button"),
                ) {
                    Text(
                        text = if (alreadyExistsOnDay) "ADD ANYWAY" else "ADD TO DAY",
                        color = colors.accent,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = colors.secondaryText)
            }
        },
    )
}
