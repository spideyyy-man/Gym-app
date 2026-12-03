package com.example.feature.destinations

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.ActionButtonState
import com.example.core.designsystem.AnatomicalExerciseAnimationCanvas
import com.example.core.designsystem.EditorialDivider
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.PulsingStatusDot
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.TrainingPrimaryButton
import com.example.core.designsystem.TrainingSecondaryButton
import com.example.core.designsystem.TrainingTactileIconButton
import com.example.core.designsystem.pressableScale
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.local.WeightUnit
import com.example.data.repository.TrainingRepository
import com.example.domain.model.CompletedSetRecord
import com.example.domain.model.ExerciseDefinition
import com.example.domain.model.ExerciseReferenceCatalog
import com.example.domain.model.SessionExerciseSnapshot
import com.example.feature.home.components.formatDurationCompact
import com.example.feature.home.components.formatElapsedClock
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

/**
 * TRAINING 2.0 Active Workout Execution — High-Precision Gym Usability.
 *
 * - 48dp+ one-handed weight & rep steppers + clear tabular entry.
 * - Live Previous Performance Reference computed from most recent completed session.
 * - Prominent Rest Timer bar with linear progress indicator auto-seeded from exercise restSeconds.
 * - Mid-workout Skip/Restore, Replace Exercise, and Add Exercise (snapshot-scoped, never mutates plans).
 * - Instantaneous zero-delay Room persistence; crash & navigation safe.
 */
@Composable
fun ActiveWorkoutScreen(
    sessionId: Long,
    repository: TrainingRepository,
    onNavigateBack: () -> Unit,
    onSessionCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val scope = rememberCoroutineScope()
    val rawData by repository.dashboardDataFlow.collectAsStateWithLifecycle(initialValue = null)
    val session by repository.observeSessionRecord(sessionId)
        .collectAsStateWithLifecycle(initialValue = null)

    var showCancelConfirm by remember { mutableStateOf(false) }
    var finishButtonState by remember { mutableStateOf(ActionButtonState.IDLE) }
    var restSecondsRemaining by remember { mutableIntStateOf(0) }
    var restSecondsTotal by remember { mutableIntStateOf(90) }
    var replacingSnapshot by remember { mutableStateOf<SessionExerciseSnapshot?>(null) }
    var showAddMidWorkoutDialog by remember { mutableStateOf(false) }
    var editingSetPair by remember { mutableStateOf<Pair<SessionExerciseSnapshot, CompletedSetRecord>?>(null) }
    var completionSummary by remember { mutableStateOf<WorkoutCompletionSummary?>(null) }

    LaunchedEffect(restSecondsRemaining > 0) {
        while (restSecondsRemaining > 0) {
            delay(1_000L)
            restSecondsRemaining = (restSecondsRemaining - 1).coerceAtLeast(0)
        }
    }

    val allCatalogExercises = remember(rawData?.customExercises) {
        ExerciseReferenceCatalog.presetExercises + rawData?.customExercises.orEmpty()
    }

    // Compute previous best/last performance reference from prior COMPLETED sessions
    val previousPerformanceByName = remember(rawData?.allSessions, sessionId) {
        val priorCompleted = rawData?.allSessions.orEmpty()
            .filter { it.id != sessionId && it.status == SessionStatus.COMPLETED }
            .sortedByDescending { it.completedAtMillis ?: it.startedAtMillis }

        val map = mutableMapOf<String, String>()
        priorCompleted.forEach { pastSession ->
            pastSession.exerciseSnapshots.forEach { snap ->
                val key = snap.exerciseName.trim().lowercase()
                if (key !in map && snap.completedSets.isNotEmpty()) {
                    val topSet = snap.completedSets.maxByOrNull { (it.weight ?: 0.0) * it.reps } ?: snap.completedSets.last()
                    val label = if (topSet.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && topSet.weight != null) {
                        "LAST: ${formatWeightTrimmed(topSet.weight)} ${topSet.weightUnit.label} × ${topSet.reps}"
                    } else {
                        "LAST: ${topSet.reps} REPS (${snap.completedSets.size} SETS)"
                    }
                    map[key] = label
                }
            }
        }
        map.toMap()
    }

    BackHandler(onBack = onNavigateBack)

    if (showCancelConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            containerColor = colors.elevatedSurface,
            titleContentColor = colors.primaryText,
            textContentColor = colors.secondaryText,
            shape = MaterialTheme.shapes.large,
            title = {
                Text("CANCEL ACTIVE SESSION?", style = MaterialTheme.typography.headlineSmall)
            },
            text = {
                Text(
                    text = "This marks the session as cancelled so it will not count toward completed weekly totals.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelConfirm = false
                        scope.launch {
                            repository.cancelSession(sessionId)
                            withContext(Dispatchers.Main) {
                                onNavigateBack()
                            }
                        }
                    },
                    modifier = Modifier.testTag("active_workout_confirm_cancel"),
                ) {
                    Text("CANCEL SESSION", style = MaterialTheme.typography.labelLarge, color = colors.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) {
                    Text("KEEP TRAINING", style = MaterialTheme.typography.labelLarge, color = colors.primaryText)
                }
            },
        )
    }

    replacingSnapshot?.let { snap ->
        MidWorkoutExercisePickerDialog(
            title = "REPLACE ${snap.exerciseName.uppercase()}",
            subtitle = "Applies to this live session only — your saved plan stays unchanged.",
            exercises = allCatalogExercises,
            onDismiss = { replacingSnapshot = null },
            onSelect = { picked ->
                replacingSnapshot = null
                scope.launch {
                    repository.replaceSessionExercise(
                        snapshotId = snap.id,
                        newName = picked.name,
                        newMuscleGroup = picked.primaryGroup,
                        loadType = picked.loadType,
                        defaultWeight = picked.defaultWeightKg,
                        weightUnit = WeightUnit.KG,
                        restSeconds = picked.defaultRestSeconds,
                        catalogExerciseId = picked.id,
                    )
                }
            },
        )
    }

    if (showAddMidWorkoutDialog) {
        MidWorkoutExercisePickerDialog(
            title = "ADD EXERCISE TO SESSION",
            subtitle = "Adds an extra exercise to this session only.",
            exercises = allCatalogExercises,
            onDismiss = { showAddMidWorkoutDialog = false },
            onSelect = { picked ->
                showAddMidWorkoutDialog = false
                scope.launch {
                    repository.addExerciseToActiveSession(
                        sessionId = sessionId,
                        name = picked.name,
                        muscleGroup = picked.primaryGroup,
                        targetSets = picked.defaultSets,
                        targetReps = picked.defaultReps,
                        loadType = picked.loadType,
                        defaultWeight = picked.defaultWeightKg,
                        weightUnit = WeightUnit.KG,
                        restSeconds = picked.defaultRestSeconds,
                        catalogExerciseId = picked.id,
                    )
                }
            },
        )
    }

    editingSetPair?.let { (parentExercise, targetSet) ->
        EditLoggedSetDialog(
            exerciseName = parentExercise.exerciseName,
            set = targetSet,
            onDismiss = { editingSetPair = null },
            onSave = { reps, weight, unit, isPr ->
                editingSetPair = null
                scope.launch {
                    repository.updateCompletedSet(
                        setId = targetSet.id,
                        reps = reps,
                        weight = weight,
                        weightUnit = unit,
                        isPersonalRecord = isPr,
                    )
                }
            },
        )
    }

    completionSummary?.let { summary ->
        WorkoutCompletionSummaryDialog(
            summary = summary,
            onDone = {
                completionSummary = null
                onSessionCompleted()
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("active_workout_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        val currentSession = session
        if (currentSession == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
            return@Box
        }

        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
        ) {
            // Editorial live session top bar (timer-free; progress indicator only)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TrainingTactileIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_navigate_back),
                    onClick = onNavigateBack,
                    horizontalNudgeDp = (-3).dp,
                    modifier = Modifier.testTag("active_workout_back_button"),
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        PulsingStatusDot(
                            color = colors.accent,
                            dotSize = 6.dp,
                            pulseScale = 2.1f,
                        )
                        Text(
                            text = stringResource(R.string.active_workout_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent,
                        )
                    }
                    Text(
                        text = currentSession.title.uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.accentSubtle)
                        .border(1.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("active_workout_progress_badge"),
                ) {
                    Text(
                        text = "${currentSession.completedExercisesCount}/${currentSession.totalPlannedExercises} EX",
                        style = TrainingMonoStyles.telemetrySmall,
                        color = colors.accent,
                    )
                }
            }

            // Prominent non-blocking Rest Timer bar with linear progress
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.secondarySurface),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (restSecondsRemaining > 0) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = "Rest timer active",
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "REST ${formatElapsedClock(restSecondsRemaining.toLong())}",
                                style = TrainingMonoStyles.telemetrySmall,
                                color = colors.accent,
                                maxLines = 1,
                                modifier = Modifier.testTag("active_workout_rest_countdown"),
                            )
                            RestQuickPill(
                                label = "+15S",
                                onClick = {
                                    restSecondsRemaining += 15
                                    restSecondsTotal = maxOf(restSecondsTotal, restSecondsRemaining)
                                },
                            )
                            RestQuickPill(
                                label = "SKIP",
                                onClick = { restSecondsRemaining = 0 },
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = "Start rest timer",
                                tint = colors.mutedText,
                                modifier = Modifier.size(16.dp),
                            )
                            RestQuickPill(label = "60S", onClick = { restSecondsTotal = 60; restSecondsRemaining = 60 })
                            RestQuickPill(label = "90S", onClick = { restSecondsTotal = 90; restSecondsRemaining = 90 })
                            RestQuickPill(label = "120S", onClick = { restSecondsTotal = 120; restSecondsRemaining = 120 })
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Text(
                        text = "${currentSession.totalCompletedSets} SETS",
                        style = TrainingMonoStyles.telemetrySmall,
                        color = colors.primaryText,
                        maxLines = 1,
                        modifier = Modifier.testTag("active_workout_total_sets"),
                    )
                }

                if (restSecondsRemaining > 0) {
                    val progress = (restSecondsRemaining.toFloat() / restSecondsTotal.coerceAtLeast(1)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        color = colors.accent,
                        trackColor = colors.elevatedSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                    )
                }
            }

            EditorialDivider()

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .testTag("active_workout_list"),
                contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
            ) {
                itemsIndexed(
                    items = currentSession.exerciseSnapshots,
                    key = { _, ex -> ex.id },
                ) { index, exercise ->
                    val nextAvailableIndex = currentSession.exerciseSnapshots
                        .withIndex()
                        .firstOrNull { it.index > index && !it.value.isSkipped }
                        ?.index
                    ActiveExerciseLadderRow(
                        index = index,
                        exercise = exercise,
                        isCurrent = index == currentSession.currentExerciseIndex,
                        hasNextExercise = nextAvailableIndex != null,
                        previousPerformanceLabel = previousPerformanceByName[exercise.exerciseName.trim().lowercase()],
                        onSelectExercise = {
                            scope.launch {
                                repository.updateCurrentExerciseIndex(currentSession.id, index)
                            }
                        },
                        onMoveNextExercise = {
                            if (nextAvailableIndex != null) {
                                scope.launch {
                                    repository.updateCurrentExerciseIndex(currentSession.id, nextAvailableIndex)
                                }
                            }
                        },
                        onLogSetInstant = { reps, weight, unit, markPr ->
                            // Instantaneous zero-delay Room persistence + auto-seed non-blocking rest timer
                            restSecondsTotal = exercise.restSeconds.coerceIn(30, 300)
                            restSecondsRemaining = restSecondsTotal
                            scope.launch {
                                repository.logSet(
                                    sessionId = currentSession.id,
                                    sessionExerciseId = exercise.id,
                                    reps = reps,
                                    weight = weight,
                                    weightUnit = unit,
                                    loadType = exercise.loadType,
                                    markAsPr = markPr,
                                )
                            }
                        },
                        onEditSet = { set ->
                            editingSetPair = exercise to set
                        },
                        onDeleteSet = { setId ->
                            scope.launch { repository.removeLoggedSet(setId) }
                        },
                        onToggleSkip = { skipped ->
                            scope.launch { repository.toggleExerciseSkipped(exercise.id, skipped) }
                        },
                        onRequestReplace = { replacingSnapshot = exercise },
                    )
                    EditorialDivider(modifier = Modifier.padding(horizontal = 20.dp))
                }

                item(key = "active_add_mid_workout") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    ) {
                        TrainingSecondaryButton(
                            text = "ADD EXERCISE TO SESSION",
                            leadingIcon = Icons.Filled.Add,
                            onClick = { showAddMidWorkoutDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("active_workout_add_exercise_button"),
                        )
                    }
                }

                item(key = "active_footer_actions") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.active_workout_saved_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        TrainingPrimaryButton(
                            text = stringResource(R.string.active_workout_complete),
                            loadingText = "SAVING…",
                            successText = "COMPLETED",
                            buttonState = finishButtonState,
                            trailingIcon = Icons.Filled.Check,
                            onClick = {
                                if (finishButtonState != ActionButtonState.IDLE) return@TrainingPrimaryButton
                                finishButtonState = ActionButtonState.LOADING
                                val snapshotForSummary = currentSession
                                scope.launch {
                                    repository.completeSession(snapshotForSummary.id)
                                    val refreshed = repository.observeSessionRecord(snapshotForSummary.id).first()
                                    withContext(Dispatchers.Main) {
                                        finishButtonState = ActionButtonState.SUCCESS
                                        val finalRecord = refreshed ?: snapshotForSummary
                                        completionSummary = WorkoutCompletionSummary(
                                            title = finalRecord.title,
                                            completedExercises = finalRecord.completedExercisesCount,
                                            totalExercises = finalRecord.totalPlannedExercises,
                                            totalSets = finalRecord.totalCompletedSets,
                                            personalRecords = finalRecord.personalRecordCount,
                                            reliableDurationSeconds = finalRecord.durationSeconds,
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("active_workout_complete_button"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        TrainingSecondaryButton(
                            text = stringResource(R.string.active_workout_cancel),
                            leadingIcon = Icons.Filled.Close,
                            onClick = { showCancelConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("active_workout_cancel_button"),
                        )
                        Spacer(modifier = Modifier.height(72.dp))
                    }
                }
            }
        }

        // Floating Sticky Rest Timer Pill — always reachable one-handed while scrolling deep into a workout
        val reducedMotion = TrainingTheme.reducedMotion
        AnimatedVisibility(
            visible = restSecondsRemaining > 0,
            enter = if (reducedMotion) {
                fadeIn(tween(0))
            } else {
                slideInVertically(TrainingMotion.popSpring(false)) { it + 48 } +
                    fadeIn(TrainingMotion.microTween(false))
            },
            exit = if (reducedMotion) {
                fadeOut(tween(0))
            } else {
                slideOutVertically(TrainingMotion.microTween(false)) { it + 48 } +
                    fadeOut(TrainingMotion.microTween(false))
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 520.dp),
        ) {
            val restProgress = (restSecondsRemaining.toFloat() / restSecondsTotal.coerceAtLeast(1)).coerceIn(0f, 1f)
            Surface(
                color = colors.elevatedSurface.copy(alpha = 0.96f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.2.dp, colors.accent.copy(alpha = 0.75f)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("active_workout_sticky_rest_pill"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(
                                    color = colors.divider,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = stroke,
                                )
                                drawArc(
                                    color = colors.accent,
                                    startAngle = -90f,
                                    sweepAngle = 360f * restProgress,
                                    useCenter = false,
                                    style = stroke,
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "REST TIMER",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.secondaryText,
                            )
                            Text(
                                text = formatElapsedClock(restSecondsRemaining.toLong()),
                                style = TrainingMonoStyles.telemetryLarge,
                                color = colors.accent,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RestQuickPill(
                            label = "-15S",
                            onClick = {
                                restSecondsRemaining = (restSecondsRemaining - 15).coerceAtLeast(0)
                            },
                        )
                        RestQuickPill(
                            label = "+15S",
                            onClick = {
                                restSecondsRemaining += 15
                                restSecondsTotal = maxOf(restSecondsTotal, restSecondsRemaining)
                            },
                        )
                        RestQuickPill(
                            label = "SKIP",
                            onClick = { restSecondsRemaining = 0 },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RestQuickPill(
    label: String,
    onClick: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (isPressed) colors.accent else colors.divider,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "rest_pill_border",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .pressableScale(interactionSource, pressedScale = 0.88f, pressDepthDp = 1.dp)
            .clip(RoundedCornerShape(50))
            .background(colors.elevatedSurface)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            style = TrainingMonoStyles.microCaption,
            color = if (isPressed) colors.accent else colors.primaryText,
        )
    }
}

@Composable
private fun ActiveExerciseLadderRow(
    index: Int,
    exercise: SessionExerciseSnapshot,
    isCurrent: Boolean,
    hasNextExercise: Boolean,
    previousPerformanceLabel: String?,
    onSelectExercise: () -> Unit,
    onMoveNextExercise: () -> Unit,
    onLogSetInstant: (reps: Int, weight: Double?, unit: WeightUnit, markPr: Boolean) -> Unit,
    onEditSet: (CompletedSetRecord) -> Unit,
    onDeleteSet: (Long) -> Unit,
    onToggleSkip: (Boolean) -> Unit,
    onRequestReplace: () -> Unit,
) {
    val colors = TrainingTheme.colors
    var repsInput by remember(exercise.id, exercise.exerciseName) { mutableStateOf(exercise.targetReps.toString()) }
    // Keep KG as the default unit for logging, converting any LB default cleanly to KG initially
    var selectedUnit by remember(exercise.id, exercise.exerciseName) { mutableStateOf(WeightUnit.KG) }
    var weightInput by remember(exercise.id, exercise.exerciseName) {
        val initialKg = exercise.defaultWeight?.let { raw ->
            if (exercise.weightUnit == WeightUnit.LB) ((raw * 0.45359237) * 2.0).roundToInt() / 2.0 else raw
        }
        mutableStateOf(initialKg?.let { formatWeightTrimmed(it) } ?: "20")
    }
    var markAsPr by remember(exercise.id) { mutableStateOf(false) }

    val isExternal = exercise.loadType == ExerciseLoadType.EXTERNAL_WEIGHT
    val isTargetMet = exercise.completedSets.size >= exercise.targetSets
    val ordinalLabel = String.format(Locale.US, "%02d", index + 1)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .alpha(if (exercise.isSkipped) 0.58f else 1f)
            .background(if (isCurrent && !exercise.isSkipped) colors.secondarySurface.copy(alpha = 0.55f) else colors.background)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onSelectExercise,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("active_exercise_panel_$index"),
    ) {
        // 3dp vertical editorial accent rail
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(
                    when {
                        exercise.isSkipped -> colors.mutedText
                        isCurrent -> colors.accent
                        isTargetMet -> colors.recoveryGreen
                        else -> colors.divider
                    },
                ),
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = ordinalLabel,
                        style = MaterialTheme.typography.headlineLarge,
                        color = if (isCurrent && !exercise.isSkipped) colors.accent else colors.mutedText,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${exercise.muscleGroup.uppercase()}  ·  TARGET ${exercise.targetSets}×${exercise.targetReps}  ·  ${exercise.restSeconds}S",
                            style = TrainingMonoStyles.microCaption,
                            color = if (isCurrent && !exercise.isSkipped) colors.accent else colors.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = exercise.exerciseName.uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryText,
                        )
                        if (previousPerformanceLabel != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = previousPerformanceLabel,
                                style = TrainingMonoStyles.microCaption,
                                color = colors.recoveryGreen,
                                modifier = Modifier.testTag("previous_perf_badge_$index"),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                EditorialStatusTag(
                    label = if (exercise.isSkipped) "SKIPPED" else "${exercise.completedSets.size}/${exercise.targetSets}",
                    containerColor = when {
                        exercise.isSkipped -> colors.elevatedSurface
                        isTargetMet -> colors.accent
                        else -> colors.elevatedSurface
                    },
                    contentColor = when {
                        exercise.isSkipped -> colors.mutedText
                        isTargetMet -> colors.onAccent
                        else -> colors.primaryText
                    },
                )
            }

            // Mid-workout Replace & Skip / Restore controls
            Spacer(modifier = Modifier.height(6.dp))
            val haptic = LocalHapticFeedback.current
            val reducedMotion = TrainingTheme.reducedMotion
            val replaceInteraction = remember { MutableInteractionSource() }
            val skipInteraction = remember { MutableInteractionSource() }
            val skipBg by animateColorAsState(
                targetValue = if (exercise.isSkipped) colors.accentSubtle else colors.elevatedSurface,
                animationSpec = TrainingMotion.microTween(reducedMotion),
                label = "skip_pill_bg",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = colors.elevatedSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 34.dp)
                            .pressableScale(replaceInteraction, pressedScale = 0.90f, pressDepthDp = 1.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = replaceInteraction,
                                indication = LocalIndication.current,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRequestReplace()
                                },
                            )
                            .testTag("replace_exercise_button_$index"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = "Replace ${exercise.exerciseName}",
                                tint = colors.secondaryText,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "REPLACE",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.secondaryText,
                            )
                        }
                    }

                    Surface(
                        color = skipBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 34.dp)
                            .pressableScale(skipInteraction, pressedScale = 0.90f, pressDepthDp = 1.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = skipInteraction,
                                indication = LocalIndication.current,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleSkip(!exercise.isSkipped)
                                },
                            )
                            .testTag("skip_exercise_button_$index"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (exercise.isSkipped) Icons.AutoMirrored.Filled.Undo else Icons.Filled.SkipNext,
                                contentDescription = if (exercise.isSkipped) "Restore ${exercise.exerciseName}" else "Skip ${exercise.exerciseName}",
                                tint = if (exercise.isSkipped) colors.accent else colors.secondaryText,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (exercise.isSkipped) "RESTORE" else "SKIP",
                                style = TrainingMonoStyles.microCaption,
                                color = if (exercise.isSkipped) colors.accent else colors.secondaryText,
                            )
                        }
                    }
                }

                // Inline KG (default) / LBS unit switcher for external load logging
                if (isExternal && !exercise.isSkipped) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.elevatedSurface)
                            .border(1.dp, colors.divider, RoundedCornerShape(10.dp))
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        WeightUnit.entries.forEach { unit ->
                            val isSelected = selectedUnit == unit
                            val unitInteraction = remember { MutableInteractionSource() }
                            val pillBg by animateColorAsState(
                                targetValue = if (isSelected) colors.accent else colors.elevatedSurface,
                                animationSpec = TrainingMotion.microTween(reducedMotion),
                                label = "log_unit_bg_${index}_${unit.name}",
                            )
                            val pillText by animateColorAsState(
                                targetValue = if (isSelected) colors.onAccent else colors.secondaryText,
                                animationSpec = TrainingMotion.microTween(reducedMotion),
                                label = "log_unit_text_${index}_${unit.name}",
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 38.dp, minHeight = 30.dp)
                                    .pressableScale(unitInteraction, pressedScale = 0.88f, pressDepthDp = 1.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(pillBg)
                                    .clickable(
                                        interactionSource = unitInteraction,
                                        indication = LocalIndication.current,
                                        onClick = {
                                            if (selectedUnit != unit) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val currentVal = weightInput.toDoubleOrNull()
                                                if (currentVal != null && currentVal > 0.0) {
                                                    val converted = if (unit == WeightUnit.LB) {
                                                        ((currentVal * 2.20462262) * 2.0).roundToInt() / 2.0
                                                    } else {
                                                        ((currentVal * 0.45359237) * 2.0).roundToInt() / 2.0
                                                    }
                                                    weightInput = formatWeightTrimmed(converted)
                                                }
                                                selectedUnit = unit
                                            }
                                        },
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("log_unit_${unit.name.lowercase()}_$index"),
                            ) {
                                Text(
                                    text = unit.label,
                                    style = TrainingMonoStyles.microCaption,
                                    color = pillText,
                                )
                            }
                        }
                    }
                }
            }

            if (exercise.isSkipped) return@Column

            // Inline looping anatomical exercise demonstration for the focused exercise
            if (isCurrent) {
                var demoPlaying by remember(exercise.id) { mutableStateOf(true) }
                val demoPose = remember(exercise.catalogExerciseId, exercise.exerciseName, exercise.muscleGroup) {
                    exercise.catalogExerciseId?.let { ExerciseReferenceCatalog.findPresetById(it)?.animationPose }
                        ?: ExerciseReferenceCatalog.findPresetByName(exercise.exerciseName)?.animationPose
                        ?: ExerciseReferenceCatalog.defaultPoseForMuscle(exercise.muscleGroup)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(88.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, colors.divider, RoundedCornerShape(14.dp))
                        .clickable { demoPlaying = !demoPlaying }
                        .testTag("active_exercise_demo_$index"),
                ) {
                    AnatomicalExerciseAnimationCanvas(
                        pose = demoPose,
                        exerciseName = exercise.exerciseName,
                        isPlaying = demoPlaying,
                        showPhaseLabel = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Surface(
                        color = colors.background.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (demoPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (demoPlaying) "Pause demonstration" else "Play demonstration",
                                tint = colors.accent,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = if (demoPlaying) "FORM GUIDE" else "PAUSED",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.secondaryText,
                            )
                        }
                    }
                }
            }

            // Tabular completed set ledger with inline Edit & Delete
            if (exercise.completedSets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.secondarySurface)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    exercise.completedSets.forEach { set ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val weightText = if (set.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && set.weight != null) {
                                "${formatWeightTrimmed(set.weight)} ${set.weightUnit.label}"
                            } else {
                                set.loadType.name.replace("_", " ")
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Set ${set.setNumber} completed",
                                    tint = colors.recoveryGreen,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "S${set.setNumber}",
                                    style = TrainingMonoStyles.telemetrySmall,
                                    color = colors.accent,
                                    modifier = Modifier.width(28.dp),
                                )
                                Text(
                                    text = "$weightText × ${set.reps}",
                                    style = TrainingMonoStyles.telemetryLarge,
                                    color = colors.primaryText,
                                )
                                if (set.isPersonalRecord) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    EditorialStatusTag(
                                        label = "PR",
                                        containerColor = colors.accentSubtle,
                                        contentColor = colors.accent,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                TrainingTactileIconButton(
                                    icon = Icons.Filled.Edit,
                                    contentDescription = "Edit set ${set.setNumber}",
                                    containerColor = colors.background.copy(alpha = 0.35f),
                                    iconTint = colors.secondaryText,
                                    pressedTint = colors.accent,
                                    buttonSize = 36.dp,
                                    iconSize = 16.dp,
                                    showBorder = false,
                                    onClick = { onEditSet(set) },
                                    modifier = Modifier.testTag("edit_logged_set_${set.id}"),
                                )
                                TrainingTactileIconButton(
                                    icon = Icons.Filled.DeleteOutline,
                                    contentDescription = "Remove set ${set.setNumber}",
                                    containerColor = colors.background.copy(alpha = 0.35f),
                                    iconTint = colors.mutedText,
                                    pressedTint = colors.warning,
                                    buttonSize = 36.dp,
                                    iconSize = 18.dp,
                                    showBorder = false,
                                    onClick = { onDeleteSet(set.id) },
                                    modifier = Modifier.testTag("delete_logged_set_${set.id}"),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 48dp+ one-handed gym stepper & numeric inputs
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isExternal) {
                    val weightStep = if (selectedUnit == WeightUnit.LB) 5.0 else 2.5
                    GymStepperField(
                        label = "LOAD (${selectedUnit.label})",
                        value = weightInput,
                        onValueChange = { weightInput = it },
                        onDecrement = {
                            val current = weightInput.toDoubleOrNull() ?: 0.0
                            weightInput = formatWeightTrimmed((current - weightStep).coerceAtLeast(0.0))
                        },
                        onIncrement = {
                            val current = weightInput.toDoubleOrNull() ?: 0.0
                            weightInput = formatWeightTrimmed(current + weightStep)
                        },
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                GymStepperField(
                    label = "REPS",
                    value = repsInput,
                    onValueChange = { repsInput = it },
                    onDecrement = {
                        val current = repsInput.toIntOrNull() ?: exercise.targetReps
                        repsInput = (current - 1).coerceAtLeast(1).toString()
                    },
                    onIncrement = {
                        val current = repsInput.toIntOrNull() ?: exercise.targetReps
                        repsInput = (current + 1).coerceAtMost(100).toString()
                    },
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val prInteraction = remember { MutableInteractionSource() }
            val logSetInteraction = remember { MutableInteractionSource() }
            var logSpinCount by remember(exercise.id) { mutableIntStateOf(0) }

            val prBgColor by animateColorAsState(
                targetValue = if (markAsPr) colors.accentSubtle else colors.elevatedSurface,
                animationSpec = TrainingMotion.microTween(reducedMotion),
                label = "pr_pill_bg",
            )
            val prBorderColor by animateColorAsState(
                targetValue = if (markAsPr) colors.accent else colors.divider,
                animationSpec = TrainingMotion.microTween(reducedMotion),
                label = "pr_pill_border",
            )
            val trophyScale by animateFloatAsState(
                targetValue = if (markAsPr && !reducedMotion) 1.24f else 1f,
                animationSpec = TrainingMotion.popSpring(reducedMotion),
                label = "pr_trophy_scale",
            )
            val trophyTilt by animateFloatAsState(
                targetValue = if (markAsPr && !reducedMotion) -10f else 0f,
                animationSpec = TrainingMotion.popSpring(reducedMotion),
                label = "pr_trophy_tilt",
            )
            val logPlusRotation by animateFloatAsState(
                targetValue = if (reducedMotion) 0f else (logSpinCount * 90f),
                animationSpec = TrainingMotion.popSpring(reducedMotion),
                label = "log_set_plus_spin",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .pressableScale(prInteraction, pressedScale = 0.90f, pressDepthDp = 1.dp)
                        .clip(RoundedCornerShape(50))
                        .background(prBgColor)
                        .border(
                            width = 1.dp,
                            color = prBorderColor,
                            shape = RoundedCornerShape(50),
                        )
                        .clickable(
                            interactionSource = prInteraction,
                            indication = LocalIndication.current,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                markAsPr = !markAsPr
                            },
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = if (markAsPr) colors.accent else colors.mutedText,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer {
                                scaleX = trophyScale
                                scaleY = trophyScale
                                rotationZ = trophyTilt
                            },
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (markAsPr) "PR ARMED" else "MARK PR",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (markAsPr) colors.accent else colors.secondaryText,
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .pressableScale(logSetInteraction, pressedScale = 0.92f, pressDepthDp = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isCurrent) colors.accent else colors.elevatedSurface)
                        .border(
                            width = 1.dp,
                            color = if (isCurrent) colors.accent else colors.glassBorder,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .testTag("log_set_button_$index")
                        .clickable(
                            interactionSource = logSetInteraction,
                            indication = LocalIndication.current,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                logSpinCount += 1
                                val reps = repsInput.toIntOrNull()?.takeIf { it > 0 } ?: exercise.targetReps
                                val weight = if (isExternal) weightInput.toDoubleOrNull() else null
                                onLogSetInstant(reps, weight, selectedUnit, markAsPr)
                                markAsPr = false
                            },
                        )
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = if (isCurrent) colors.onAccent else colors.primaryText,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = logPlusRotation },
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.active_workout_log_set),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isCurrent) colors.onAccent else colors.primaryText,
                        )
                    }
                }
            }

            if (isCurrent && hasNextExercise) {
                Spacer(modifier = Modifier.height(10.dp))
                val nextInteraction = remember { MutableInteractionSource() }
                Surface(
                    color = colors.elevatedSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .pressableScale(nextInteraction, pressedScale = 0.96f, pressDepthDp = 1.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = nextInteraction,
                            indication = LocalIndication.current,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onMoveNextExercise()
                            },
                        )
                        .testTag("active_next_exercise_button_$index"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "NEXT EXERCISE",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accent,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Move to next exercise",
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * High-contrast 48dp+ gym stepper control with spring bounce, accent flash on press, and haptics.
 */
@Composable
private fun GymStepperField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val decInteraction = remember { MutableInteractionSource() }
    val incInteraction = remember { MutableInteractionSource() }
    val decPressed by decInteraction.collectIsPressedAsState()
    val incPressed by incInteraction.collectIsPressedAsState()
    val decBorder by animateColorAsState(
        targetValue = if (decPressed) colors.accent else colors.divider,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "stepper_dec_border",
    )
    val incBorder by animateColorAsState(
        targetValue = if (incPressed) colors.accent else colors.divider,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "stepper_inc_border",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = TrainingMonoStyles.microCaption,
            color = colors.secondaryText,
            maxLines = 1,
            modifier = Modifier.width(62.dp),
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .pressableScale(decInteraction, pressedScale = 0.84f, pressDepthDp = 1.5.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (decPressed) colors.accentSubtle else colors.elevatedSurface)
                .border(1.dp, decBorder, RoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = decInteraction,
                    indication = LocalIndication.current,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDecrement()
                    },
                ),
        ) {
            Icon(
                imageVector = Icons.Filled.Remove,
                contentDescription = "Decrease $label",
                tint = if (decPressed) colors.accent else colors.primaryText,
                modifier = Modifier.size(20.dp),
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.secondarySurface)
                .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TrainingMonoStyles.telemetryLarge.copy(
                    color = colors.primaryText,
                    textAlign = TextAlign.Center,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .pressableScale(incInteraction, pressedScale = 0.84f, pressDepthDp = 1.5.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (incPressed) colors.accentSubtle else colors.elevatedSurface)
                .border(1.dp, incBorder, RoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = incInteraction,
                    indication = LocalIndication.current,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onIncrement()
                    },
                ),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Increase $label",
                tint = if (incPressed) colors.accent else colors.primaryText,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun MidWorkoutExercisePickerDialog(
    title: String,
    subtitle: String,
    exercises: List<ExerciseDefinition>,
    onDismiss: () -> Unit,
    onSelect: (ExerciseDefinition) -> Unit,
) {
    val colors = TrainingTheme.colors
    var filter by remember { mutableStateOf("") }
    val filtered = remember(filter, exercises) {
        if (filter.isBlank()) exercises.take(12)
        else exercises.filter { matchesFuzzyQuery(it, filter) }.take(12)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        title = {
            Column {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text("Filter exercises...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filtered.take(6).forEach { ex ->
                        Surface(
                            color = colors.secondarySurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.divider),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelect(ex) }
                                .testTag("mid_workout_pick_${ex.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ex.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.primaryText,
                                    )
                                    Text(
                                        text = "${ex.primaryGroup} · ${ex.equipment.label}",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.secondaryText,
                                    )
                                }
                                Text(
                                    text = "SELECT",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.accent,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = colors.secondaryText)
            }
        },
    )
}

fun formatWeightTrimmed(weight: Double): String =
    if (weight % 1.0 == 0.0) weight.toInt().toString() else String.format(Locale.US, "%.1f", weight)

private data class WorkoutCompletionSummary(
    val title: String,
    val completedExercises: Int,
    val totalExercises: Int,
    val totalSets: Int,
    val personalRecords: Int,
    val reliableDurationSeconds: Long?,
)

@Composable
private fun EditLoggedSetDialog(
    exerciseName: String,
    set: CompletedSetRecord,
    onDismiss: () -> Unit,
    onSave: (reps: Int, weight: Double?, unit: WeightUnit, isPr: Boolean) -> Unit,
) {
    val colors = TrainingTheme.colors
    val isExternal = set.loadType == ExerciseLoadType.EXTERNAL_WEIGHT
    var weightText by remember(set.id) { mutableStateOf(set.weight?.let { formatWeightTrimmed(it) } ?: "") }
    var repsText by remember(set.id) { mutableStateOf(set.reps.toString()) }
    var unit by remember(set.id) { mutableStateOf(set.weightUnit) }
    var isPr by remember(set.id) { mutableStateOf(set.isPersonalRecord) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        title = {
            Column {
                Text(
                    text = "EDIT SET ${set.setNumber}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.primaryText,
                )
                Text(
                    text = exerciseName.uppercase(),
                    style = TrainingMonoStyles.microCaption,
                    color = colors.accent,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isExternal) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = { Text("Load (${unit.label})") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_set_weight_input"),
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.secondarySurface)
                                .border(1.dp, colors.divider, RoundedCornerShape(10.dp))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            WeightUnit.entries.forEach { candidate ->
                                val selected = candidate == unit
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 42.dp, minHeight = 42.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) colors.accent else colors.secondarySurface)
                                        .clickable { unit = candidate }
                                        .padding(horizontal = 8.dp),
                                ) {
                                    Text(
                                        text = candidate.label,
                                        style = TrainingMonoStyles.microCaption,
                                        color = if (selected) colors.onAccent else colors.secondaryText,
                                    )
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = repsText,
                    onValueChange = { repsText = it.filter(Char::isDigit) },
                    label = { Text("Reps") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_set_reps_input"),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isPr) colors.accentSubtle else colors.secondarySurface)
                        .border(1.dp, if (isPr) colors.accent else colors.divider, RoundedCornerShape(12.dp))
                        .clickable { isPr = !isPr }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "PERSONAL RECORD (PR)",
                        style = TrainingMonoStyles.microCaption,
                        color = if (isPr) colors.accent else colors.secondaryText,
                    )
                    Text(
                        text = if (isPr) "ON" else "OFF",
                        style = TrainingMonoStyles.microCaption,
                        color = if (isPr) colors.accent else colors.mutedText,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val reps = repsText.toIntOrNull()?.coerceIn(1, 500) ?: set.reps
                    val weight = if (isExternal) weightText.toDoubleOrNull()?.takeIf { it > 0.0 } else null
                    onSave(reps, weight, unit, isPr)
                },
                modifier = Modifier.testTag("edit_set_save_button"),
            ) {
                Text("SAVE SET", color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = colors.secondaryText)
            }
        },
    )
}

@Composable
private fun WorkoutCompletionSummaryDialog(
    summary: WorkoutCompletionSummary,
    onDone: () -> Unit,
) {
    val colors = TrainingTheme.colors
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = colors.elevatedSurface,
        modifier = Modifier.testTag("workout_completion_summary_dialog"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EditorialStatusTag(
                    label = "SESSION LOGGED",
                    containerColor = colors.accentSubtle,
                    contentColor = colors.accent,
                )
                Text(
                    text = summary.title.uppercase(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.primaryText,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Your sets and progressive overload history have been saved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.secondarySurface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("EXERCISES", style = TrainingMonoStyles.microCaption, color = colors.mutedText)
                        Text(
                            text = "${summary.completedExercises}/${summary.totalExercises}",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryText,
                        )
                    }
                    Column {
                        Text("SETS LOGGED", style = TrainingMonoStyles.microCaption, color = colors.mutedText)
                        Text(
                            text = summary.totalSets.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.accent,
                        )
                    }
                    Column {
                        Text("PR SETS", style = TrainingMonoStyles.microCaption, color = colors.mutedText)
                        Text(
                            text = summary.personalRecords.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryText,
                        )
                    }
                }
                summary.reliableDurationSeconds?.takeIf { it > 0L }?.let { seconds ->
                    Text(
                        text = "Active duration: ${formatDurationCompact(seconds)}",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.secondaryText,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDone,
                modifier = Modifier.testTag("workout_summary_done_button"),
            ) {
                Text("DONE", style = MaterialTheme.typography.labelLarge, color = colors.accent)
            }
        },
    )
}
