package com.example.feature.destinations

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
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
import com.example.core.prefs.LoggingPreferences
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.local.SetType
import com.example.data.local.WeightUnit
import com.example.data.repository.TrainingRepository
import com.example.domain.model.CompletedSetRecord
import com.example.domain.model.DropSetStageInput
import com.example.domain.model.ExerciseDefinition
import com.example.domain.model.ExerciseReferenceCatalog
import com.example.domain.model.SessionExerciseSnapshot
import com.example.domain.model.SessionPlanSyncPreview
import com.example.domain.usecase.NextProgressionTarget
import com.example.domain.usecase.ProgressiveOverloadAndHistoryCalculators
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
    val reducedMotion = TrainingTheme.reducedMotion
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val rawData by repository.dashboardDataFlow.collectAsStateWithLifecycle(initialValue = null)
    val session by repository.observeSessionRecord(sessionId)
        .collectAsStateWithLifecycle(initialValue = null)

    var showCancelConfirm by remember { mutableStateOf(false) }
    var finishButtonState by remember { mutableStateOf(ActionButtonState.IDLE) }
    var restSecondsRemaining by remember { mutableIntStateOf(0) }
    var restSecondsTotal by remember { mutableIntStateOf(90) }
    var restPaused by remember { mutableStateOf(false) }
    var restAlertSoundEnabled by rememberSaveable { mutableStateOf(true) }
    var restCompleteFlash by remember { mutableStateOf(false) }
    var replacingSnapshot by remember { mutableStateOf<SessionExerciseSnapshot?>(null) }
    var showAddMidWorkoutDialog by remember { mutableStateOf(false) }
    var editingSetPair by remember { mutableStateOf<Pair<SessionExerciseSnapshot, CompletedSetRecord>?>(null) }
    var completionSummary by remember { mutableStateOf<WorkoutCompletionSummary?>(null) }
    var lastScrolledExerciseIndex by remember { mutableIntStateOf(-1) }
    var elapsedSessionSeconds by remember(sessionId) { mutableLongStateOf(0L) }
    var resumedBannerDismissed by remember(sessionId) { mutableStateOf(false) }
    var resumedInitialSetsCount by remember(sessionId) { mutableIntStateOf(-1) }
    var timerPrefAnswered by remember { mutableStateOf(LoggingPreferences.hasAnsweredTimerPreference(context)) }
    var loggingTimerEnabled by remember { mutableStateOf(LoggingPreferences.isLoggingTimerEnabled(context)) }

    LaunchedEffect(session?.id, session?.totalCompletedSets) {
        val loaded = session ?: return@LaunchedEffect
        if (resumedInitialSetsCount == -1) {
            resumedInitialSetsCount = loaded.totalCompletedSets
        }
    }

    // Keep screen awake during an active gym session so it never locks mid-set
    DisposableEffect(context) {
        val activity = context.findHostActivity()
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Live elapsed workout duration clock (MM:SS)
    val sessionStartedAtMillis = session?.startedAtMillis
    LaunchedEffect(sessionStartedAtMillis) {
        val startedAt = sessionStartedAtMillis ?: return@LaunchedEffect
        while (true) {
            elapsedSessionSeconds = ((repository.currentTimeMillis() - startedAt) / 1_000L).coerceAtLeast(0L)
            delay(1_000L)
        }
    }

    LaunchedEffect(session?.currentExerciseIndex) {
        val targetIndex = session?.currentExerciseIndex ?: return@LaunchedEffect
        val itemCount = session?.exerciseSnapshots?.size ?: 0
        if (lastScrolledExerciseIndex != -1 &&
            targetIndex != lastScrolledExerciseIndex &&
            targetIndex in 0 until itemCount
        ) {
            if (reducedMotion) {
                listState.scrollToItem(targetIndex)
            } else {
                listState.animateScrollToItem(targetIndex)
            }
        }
        lastScrolledExerciseIndex = targetIndex
    }

    LaunchedEffect(restSecondsRemaining > 0, restPaused) {
        while (restSecondsRemaining > 0 && !restPaused) {
            delay(1_000L)
            val next = (restSecondsRemaining - 1).coerceAtLeast(0)
            restSecondsRemaining = next
            if (next == 0) {
                triggerRestCompleteAlert(context = context, playSound = restAlertSoundEnabled)
                restCompleteFlash = true
            }
        }
    }

    LaunchedEffect(restCompleteFlash) {
        if (restCompleteFlash) {
            delay(3_200L)
            restCompleteFlash = false
        }
    }

    val preferredUnit = rawData?.userProfile?.preferredUnit ?: WeightUnit.KG
    val allCatalogExercises = remember(rawData?.customExercises) {
        ExerciseReferenceCatalog.presetExercises + rawData?.customExercises.orEmpty()
    }

    // Compute previous benchmark (full set-by-set previous session + all-time best e1RM/reps for automatic PR detection)
    val previousBenchmarkByName = remember(rawData?.allSessions, sessionId, preferredUnit) {
        val priorCompleted = rawData?.allSessions.orEmpty()
            .filter { it.id != sessionId && it.status == SessionStatus.COMPLETED }
            .sortedByDescending { it.completedAtMillis ?: it.startedAtMillis }

        val lastSetByName = mutableMapOf<String, CompletedSetRecord>()
        val lastSetsListByName = mutableMapOf<String, List<CompletedSetRecord>>()
        val lastSetCountByName = mutableMapOf<String, Int>()
        val bestE1rmKgByName = mutableMapOf<String, Double>()
        val bestBodyweightRepsByName = mutableMapOf<String, Int>()

        priorCompleted.forEach { pastSession ->
            pastSession.exerciseSnapshots.forEach { snap ->
                val key = snap.exerciseName.trim().lowercase()
                val workingSets = snap.completedSets.filter { it.setType != SetType.WARMUP }
                val candidateSets = workingSets.ifEmpty { snap.completedSets }
                if (candidateSets.isNotEmpty()) {
                    if (key !in lastSetByName) {
                        val topSet = candidateSets.maxByOrNull { (it.weight ?: 0.0) * it.reps } ?: candidateSets.last()
                        lastSetByName[key] = topSet
                        lastSetsListByName[key] = candidateSets
                        lastSetCountByName[key] = snap.completedSets.size
                    }
                    candidateSets.forEach { set ->
                        if (set.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && set.weight != null && set.weight > 0.0) {
                            val kg = if (set.weightUnit == WeightUnit.LB) set.weight * 0.45359237 else set.weight
                            val e1rm = kg * (1.0 + set.reps / 30.0)
                            val prevBest = bestE1rmKgByName[key] ?: 0.0
                            if (e1rm > prevBest) bestE1rmKgByName[key] = e1rm
                        } else {
                            val prevReps = bestBodyweightRepsByName[key] ?: 0
                            if (set.reps > prevReps) bestBodyweightRepsByName[key] = set.reps
                        }
                    }
                }
            }
        }

        lastSetByName.mapValues { (key, topSet) ->
            fun formatSetInPreferredUnit(set: CompletedSetRecord): String {
                return if (set.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && set.weight != null) {
                    val kg = if (set.weightUnit == WeightUnit.LB) set.weight * 0.45359237 else set.weight
                    val displayW = if (preferredUnit == WeightUnit.LB) ((kg * 2.20462262) * 2.0).roundToInt() / 2.0 else (kg * 2.0).roundToInt() / 2.0
                    "${formatWeightTrimmed(displayW)} ${preferredUnit.label} × ${set.reps}"
                } else {
                    "BW × ${set.reps}"
                }
            }
            val label = if (topSet.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && topSet.weight != null) {
                "LAST: ${formatSetInPreferredUnit(topSet)}"
            } else {
                "LAST: ${topSet.reps} REPS (${lastSetCountByName[key] ?: 1} SETS)"
            }
            val lastWeightKg = topSet.weight?.let { raw ->
                if (topSet.weightUnit == WeightUnit.LB) raw * 0.45359237 else raw
            }
            val setLines = lastSetsListByName[key].orEmpty().take(5).map { formatSetInPreferredUnit(it) }
            PreviousExerciseBenchmark(
                label = label,
                lastWeightKg = lastWeightKg,
                lastReps = topSet.reps,
                bestE1rmKg = bestE1rmKgByName[key],
                bestBodyweightReps = bestBodyweightRepsByName[key],
                previousSessionSetLines = setLines,
            )
        }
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
        val matchedCatalog = remember(snap.catalogExerciseId, snap.exerciseName) {
            snap.catalogExerciseId?.let { ExerciseReferenceCatalog.findPresetById(it) }
                ?: ExerciseReferenceCatalog.findPresetByName(snap.exerciseName)
        }
        MidWorkoutExercisePickerDialog(
            title = "SWAP ${snap.exerciseName.uppercase()}",
            subtitle = "Same-muscle alternatives shown first. You can also save changes back to your plan when you finish.",
            exercises = allCatalogExercises,
            customMuscleGroups = rawData?.customMuscleGroups.orEmpty(),
            preferredMuscleGroup = snap.muscleGroup,
            preferredAlternativeIds = matchedCatalog?.alternativeIds.orEmpty(),
            excludeExerciseName = snap.exerciseName,
            allowMultiSelect = false,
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
                        weightUnit = preferredUnit,
                        restSeconds = picked.defaultRestSeconds,
                        catalogExerciseId = picked.id,
                    )
                }
            },
        )
    }

    if (showAddMidWorkoutDialog) {
        val currentMuscle = session?.exerciseSnapshots
            ?.getOrNull(session?.currentExerciseIndex ?: 0)
            ?.muscleGroup
        val firstNewIndex = session?.exerciseSnapshots?.size ?: 0
        MidWorkoutExercisePickerDialog(
            title = "ADD EXERCISE TO SESSION",
            subtitle = "Filter by muscle, preview form, and tap one or more lifts to jump straight in.",
            exercises = allCatalogExercises,
            customMuscleGroups = rawData?.customMuscleGroups.orEmpty(),
            preferredMuscleGroup = currentMuscle,
            allowMultiSelect = true,
            onDismiss = { showAddMidWorkoutDialog = false },
            onSelectMultiple = { pickedList ->
                showAddMidWorkoutDialog = false
                if (pickedList.isNotEmpty()) {
                    scope.launch {
                        pickedList.forEach { picked ->
                            repository.addExerciseToActiveSession(
                                sessionId = sessionId,
                                name = picked.name,
                                muscleGroup = picked.primaryGroup,
                                targetSets = picked.defaultSets,
                                targetReps = picked.defaultReps,
                                loadType = picked.loadType,
                                defaultWeight = picked.defaultWeightKg,
                                weightUnit = preferredUnit,
                                restSeconds = picked.defaultRestSeconds,
                                catalogExerciseId = picked.id.takeUnless { it.startsWith("custom_live_") },
                            )
                        }
                        // Immediately focus and expand the newly added exercise so the user can start logging right away
                        repository.updateCurrentExerciseIndex(sessionId, firstNewIndex)
                    }
                }
            },
        )
    }

    editingSetPair?.let { (parentExercise, targetSet) ->
        EditLoggedSetDialog(
            exerciseName = parentExercise.exerciseName,
            set = targetSet,
            onDismiss = { editingSetPair = null },
            onSave = { reps, weight, unit, isPr, setType, rpe ->
                editingSetPair = null
                scope.launch {
                    repository.updateCompletedSet(
                        setId = targetSet.id,
                        reps = reps,
                        weight = weight,
                        weightUnit = unit,
                        isPersonalRecord = isPr,
                        setType = setType,
                        rpe = rpe,
                        updateRpe = true,
                    )
                }
            },
        )
    }

    var planSyncedForSummary by remember(completionSummary?.syncPreview?.sessionId) { mutableStateOf(false) }
    completionSummary?.let { summary ->
        WorkoutCompletionSummaryDialog(
            summary = summary,
            planSynced = planSyncedForSummary,
            onSyncToPlan = {
                val preview = summary.syncPreview ?: return@WorkoutCompletionSummaryDialog
                scope.launch {
                    val updated = repository.syncCompletedSessionToPlan(preview.sessionId)
                    if (updated) {
                        planSyncedForSummary = true
                    }
                }
            },
            onDone = {
                completionSummary = null
                onSessionCompleted()
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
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

        val triggerFinishSession: () -> Unit = {
            if (finishButtonState == ActionButtonState.IDLE) {
                finishButtonState = ActionButtonState.LOADING
                val snapshotForSummary = currentSession
                scope.launch {
                    repository.completeSession(snapshotForSummary.id)
                    val refreshed = repository.observeSessionRecord(snapshotForSummary.id).first()
                    val syncPreview = repository.detectSessionPlanDivergence(snapshotForSummary.id)
                    withContext(Dispatchers.Main) {
                        finishButtonState = ActionButtonState.SUCCESS
                        val finalRecord = refreshed ?: snapshotForSummary
                        val totalReps = finalRecord.exerciseSnapshots.sumOf { ex ->
                            ex.completedSets.sumOf { it.reps }
                        }
                        var improvedCount = 0
                        var comparableCount = 0
                        finalRecord.exerciseSnapshots.forEach { ex ->
                            val bench = previousBenchmarkByName[ex.exerciseName.trim().lowercase()] ?: return@forEach
                            val workingSets = ex.completedSets.filter { it.setType != SetType.WARMUP }
                            if (workingSets.isEmpty()) return@forEach
                            comparableCount++
                            val todayBestE1rm = workingSets.maxOfOrNull { s ->
                                if (s.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && s.weight != null && s.weight > 0.0) {
                                    val kg = if (s.weightUnit == WeightUnit.LB) s.weight * 0.45359237 else s.weight
                                    kg * (1.0 + s.reps / 30.0)
                                } else {
                                    s.reps.toDouble()
                                }
                            } ?: 0.0
                            val prevE1rm = bench.lastWeightKg?.let { it * (1.0 + bench.lastReps / 30.0) }
                                ?: bench.lastReps.toDouble()
                            if (todayBestE1rm > prevE1rm + 0.1) improvedCount++
                        }
                        val comparisonLine = when {
                            comparableCount == 0 -> "Baseline recorded — next session will unlock side-by-side overload tracking."
                            improvedCount > 0 -> "$improvedCount of $comparableCount comparable exercise${if (comparableCount == 1) "" else "s"} beat your previous session."
                            else -> "Matched baseline across $comparableCount comparable exercise${if (comparableCount == 1) "" else "s"}."
                        }
                        completionSummary = WorkoutCompletionSummary(
                            title = finalRecord.title,
                            completedExercises = finalRecord.completedExercisesCount,
                            totalExercises = finalRecord.totalPlannedExercises,
                            totalSets = finalRecord.totalCompletedSets,
                            totalReps = totalReps,
                            personalRecords = finalRecord.personalRecordCount,
                            reliableDurationSeconds = finalRecord.durationSeconds,
                            previousComparisonLine = comparisonLine,
                            syncPreview = syncPreview,
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
        ) {
            // Single clean top bar: Back | Title + Clock/Sets | Timer Menu | Finish
            var showTimerMenu by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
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
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                ) {
                    Text(
                        text = currentSession.title.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (loggingTimerEnabled) {
                            PulsingStatusDot(
                                color = colors.accent,
                                dotSize = 5.dp,
                                pulseScale = 2.0f,
                            )
                            Text(
                                text = formatElapsedClock(elapsedSessionSeconds),
                                style = TrainingMonoStyles.microCaption,
                                color = colors.accent,
                                maxLines = 1,
                                modifier = Modifier.testTag("active_workout_elapsed_clock"),
                            )
                            Text(
                                text = "·",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.mutedText,
                            )
                        }
                        Text(
                            text = "${currentSession.totalCompletedSets} SETS",
                            style = TrainingMonoStyles.microCaption,
                            color = if (loggingTimerEnabled) colors.secondaryText else colors.accent,
                            maxLines = 1,
                            modifier = Modifier.testTag("active_workout_total_sets"),
                        )
                        Text(
                            text = "· ${currentSession.completedExercisesCount}/${currentSession.totalPlannedExercises}",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.mutedText,
                            maxLines = 1,
                            modifier = Modifier.testTag("active_workout_progress_badge"),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box {
                        TrainingTactileIconButton(
                            icon = Icons.Filled.Timer,
                            contentDescription = "Rest timer options",
                            containerColor = when {
                                restSecondsRemaining > 0 -> colors.accentSubtle
                                loggingTimerEnabled -> colors.elevatedSurface
                                else -> colors.secondarySurface
                            },
                            iconTint = when {
                                restSecondsRemaining > 0 -> colors.accent
                                loggingTimerEnabled -> colors.primaryText
                                else -> colors.mutedText
                            },
                            buttonSize = 38.dp,
                            iconSize = 18.dp,
                            showBorder = true,
                            onClick = { showTimerMenu = true },
                            modifier = Modifier.testTag("active_workout_timer_menu_button"),
                        )
                        DropdownMenu(
                            expanded = showTimerMenu,
                            onDismissRequest = { showTimerMenu = false },
                            containerColor = colors.elevatedSurface,
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (loggingTimerEnabled) "Logging Timers: ON (Turn Off)" else "Logging Timers: OFF (Turn On)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (loggingTimerEnabled) colors.accent else colors.primaryText,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (loggingTimerEnabled) Icons.Filled.CheckCircle else Icons.Filled.Timer,
                                        contentDescription = null,
                                        tint = if (loggingTimerEnabled) colors.accent else colors.secondaryText,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showTimerMenu = false
                                    val nextEnabled = !loggingTimerEnabled
                                    loggingTimerEnabled = nextEnabled
                                    timerPrefAnswered = true
                                    LoggingPreferences.setLoggingTimerPreference(context, nextEnabled)
                                    if (!nextEnabled) {
                                        restSecondsRemaining = 0
                                        restCompleteFlash = false
                                    }
                                },
                                modifier = Modifier.testTag("active_workout_toggle_timers"),
                            )
                            listOf(60, 90, 120, 180).forEach { sec ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Start ${sec}s Rest",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.primaryText,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Timer,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        showTimerMenu = false
                                        restCompleteFlash = false
                                        restPaused = false
                                        restSecondsTotal = sec
                                        restSecondsRemaining = sec
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (restAlertSoundEnabled) "Mute Rest Chime" else "Enable Rest Chime",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.secondaryText,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (restAlertSoundEnabled) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = null,
                                        tint = colors.secondaryText,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showTimerMenu = false
                                    restAlertSoundEnabled = !restAlertSoundEnabled
                                },
                                modifier = Modifier.testTag("active_workout_sound_toggle"),
                            )
                        }
                    }

                    val topFinishHaptic = LocalHapticFeedback.current
                    Surface(
                        color = colors.accent,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 38.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                topFinishHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                triggerFinishSession()
                            }
                            .testTag("active_workout_top_finish_button"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "FINISH",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.onAccent,
                            )
                        }
                    }
                }
            }

            // Show slim rest progress bar ONLY when resting or right after rest finishes (hidden when idle!)
            if (restSecondsRemaining > 0 || restCompleteFlash) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.secondarySurface.copy(alpha = 0.85f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (restSecondsRemaining > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = "Rest timer active",
                                    tint = colors.accent,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "REST ${formatElapsedClock(restSecondsRemaining.toLong())}",
                                    style = TrainingMonoStyles.telemetrySmall,
                                    color = colors.accent,
                                    modifier = Modifier.testTag("active_workout_rest_countdown"),
                                )
                            }
                            Text(
                                text = "CONTROLS AT BOTTOM",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.mutedText,
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Rest complete",
                                    tint = colors.accent,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "REST COMPLETE · NEXT SET",
                                    style = TrainingMonoStyles.telemetrySmall,
                                    color = colors.accent,
                                    modifier = Modifier.testTag("active_workout_rest_done_banner"),
                                )
                            }
                        }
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
            }

            EditorialDivider()

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .testTag("active_workout_list"),
                contentPadding = PaddingValues(
                    top = 6.dp,
                    bottom = if (restSecondsRemaining > 0) 116.dp else 40.dp,
                ),
            ) {
                if (resumedInitialSetsCount > 0 && !resumedBannerDismissed) {
                    item(key = "active_session_resumed_banner") {
                        Surface(
                            color = colors.accentSubtle,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                                .testTag("active_session_resumed_banner"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "SESSION RESTORED",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.accent,
                                    )
                                    Text(
                                        text = "$resumedInitialSetsCount logged set${if (resumedInitialSetsCount == 1) "" else "s"} preserved from your interrupted workout.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.primaryText,
                                    )
                                }
                                TextButton(onClick = { resumedBannerDismissed = true }) {
                                    Text("DISMISS", style = TrainingMonoStyles.microCaption, color = colors.accent)
                                }
                            }
                        }
                    }
                }

                if (!timerPrefAnswered) {
                    item(key = "logging_timer_pref_prompt") {
                        Surface(
                            color = colors.secondarySurface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.5.dp, colors.accent.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("logging_timer_pref_prompt"),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentSubtle)
                                            .border(1.5.dp, colors.accent, CircleShape),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Timer,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "TRACK TIME WHILE LOGGING?",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.primaryText,
                                        )
                                        Text(
                                            text = "Show workout clock & auto rest countdown after sets? Change anytime in the Timer icon.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        color = colors.accentSubtle,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.5.dp, colors.accent),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 40.dp)
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                loggingTimerEnabled = true
                                                timerPrefAnswered = true
                                                LoggingPreferences.setLoggingTimerPreference(context, true)
                                            }
                                            .testTag("logging_timer_pref_yes"),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text = "YES · USE TIMERS",
                                                style = TrainingMonoStyles.microCaption,
                                                color = colors.accent,
                                            )
                                        }
                                    }
                                    Surface(
                                        color = colors.elevatedSurface,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.5.dp, colors.divider),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 40.dp)
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                loggingTimerEnabled = false
                                                timerPrefAnswered = true
                                                restSecondsRemaining = 0
                                                restCompleteFlash = false
                                                LoggingPreferences.setLoggingTimerPreference(context, false)
                                            }
                                            .testTag("logging_timer_pref_no"),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text = "NO · JUST LOG",
                                                style = TrainingMonoStyles.microCaption,
                                                color = colors.primaryText,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (currentSession.exerciseSnapshots.isEmpty()) {
                    item(key = "empty_workout_prompt") {
                        Surface(
                            color = colors.secondarySurface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                                .testTag("active_empty_workout_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "OPEN WORKOUT READY",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.accent,
                                )
                                Text(
                                    text = "Add your first exercise below as soon as a bench, rack, or machine opens up.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.primaryText,
                                )
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = currentSession.exerciseSnapshots,
                    key = { _, ex -> ex.id },
                ) { index, exercise ->
                    val nextAvailableIndex = currentSession.exerciseSnapshots
                        .withIndex()
                        .firstOrNull { it.index > index && !it.value.isSkipped }
                        ?.index
                    val progressionTarget = remember(
                        exercise.exerciseName,
                        exercise.targetSets,
                        exercise.targetReps,
                        exercise.loadType,
                        preferredUnit,
                        rawData?.allSessions,
                        currentSession.id,
                    ) {
                        ProgressiveOverloadAndHistoryCalculators.calculateNextProgressionTarget(
                            exerciseName = exercise.exerciseName,
                            targetSets = exercise.targetSets,
                            targetReps = exercise.targetReps,
                            loadType = exercise.loadType,
                            preferredUnit = preferredUnit,
                            priorCompletedSessions = rawData?.allSessions.orEmpty(),
                            excludeSessionId = currentSession.id,
                        )
                    }
                    ActiveExerciseLadderRow(
                        index = index,
                        exercise = exercise,
                        isCurrent = index == currentSession.currentExerciseIndex,
                        hasNextExercise = nextAvailableIndex != null,
                        preferredUnit = preferredUnit,
                        previousBenchmark = previousBenchmarkByName[exercise.exerciseName.trim().lowercase()],
                        progressionTarget = progressionTarget,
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
                        onLogSetInstant = { reps, weight, unit, markPr, setType, rpe, drops ->
                            // Instantaneous zero-delay Room persistence + optional auto rest timer
                            if (loggingTimerEnabled) {
                                restCompleteFlash = false
                                restPaused = false
                                restSecondsTotal = exercise.restSeconds.coerceIn(30, 300)
                                restSecondsRemaining = restSecondsTotal
                            }
                            scope.launch {
                                if (drops.isNotEmpty()) {
                                    repository.logSetWithDrops(
                                        sessionId = currentSession.id,
                                        sessionExerciseId = exercise.id,
                                        primaryReps = reps,
                                        primaryWeight = weight,
                                        weightUnit = unit,
                                        loadType = exercise.loadType,
                                        markAsPr = markPr,
                                        primarySetType = setType,
                                        rpe = rpe,
                                        drops = drops,
                                    )
                                } else {
                                    repository.logSet(
                                        sessionId = currentSession.id,
                                        sessionExerciseId = exercise.id,
                                        reps = reps,
                                        weight = weight,
                                        weightUnit = unit,
                                        loadType = exercise.loadType,
                                        markAsPr = markPr,
                                        setType = setType,
                                        rpe = rpe,
                                    )
                                }
                            }
                        },
                        onAttachDropInstant = { parentSetNumber, reps, weight, unit ->
                            scope.launch {
                                repository.logSet(
                                    sessionId = currentSession.id,
                                    sessionExerciseId = exercise.id,
                                    reps = reps,
                                    weight = weight,
                                    weightUnit = unit,
                                    loadType = exercise.loadType,
                                    markAsPr = false,
                                    setType = SetType.DROP_SET,
                                    rpe = null,
                                    parentSetNumber = parentSetNumber,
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
                            onClick = triggerFinishSession,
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
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        RestQuickPill(
                            label = if (restPaused) "RESUME" else "PAUSE",
                            onClick = { restPaused = !restPaused },
                            modifier = Modifier.testTag("rest_timer_pause_resume"),
                        )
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
                            onClick = {
                                restPaused = false
                                restSecondsRemaining = 0
                            },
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
    modifier: Modifier = Modifier,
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
        modifier = modifier
            .defaultMinSize(minWidth = 52.dp, minHeight = 44.dp)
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
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = TrainingMonoStyles.microCaption,
            color = if (isPressed) colors.accent else colors.primaryText,
        )
    }
}

private data class PreviousExerciseBenchmark(
    val label: String,
    val lastWeightKg: Double?,
    val lastReps: Int,
    val bestE1rmKg: Double?,
    val bestBodyweightReps: Int?,
    val previousSessionSetLines: List<String> = emptyList(),
)

@Composable
private fun ActiveExerciseLadderRow(
    index: Int,
    exercise: SessionExerciseSnapshot,
    isCurrent: Boolean,
    hasNextExercise: Boolean,
    preferredUnit: WeightUnit,
    previousBenchmark: PreviousExerciseBenchmark?,
    progressionTarget: NextProgressionTarget? = null,
    onSelectExercise: () -> Unit,
    onMoveNextExercise: () -> Unit,
    onLogSetInstant: (
        reps: Int,
        weight: Double?,
        unit: WeightUnit,
        markPr: Boolean,
        setType: SetType,
        rpe: Double?,
        drops: List<DropSetStageInput>,
    ) -> Unit,
    onAttachDropInstant: (
        parentSetNumber: Int,
        reps: Int,
        weight: Double?,
        unit: WeightUnit,
    ) -> Unit,
    onEditSet: (CompletedSetRecord) -> Unit,
    onDeleteSet: (Long) -> Unit,
    onToggleSkip: (Boolean) -> Unit,
    onRequestReplace: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val isExternal = exercise.loadType == ExerciseLoadType.EXTERNAL_WEIGHT
    val isTargetMet = exercise.primarySetCount >= exercise.targetSets

    // Honor the athlete's preferred unit AND pre-fill from their real last logged workout when available!
    var selectedUnit by remember(exercise.id, exercise.exerciseName, preferredUnit) { mutableStateOf(preferredUnit) }
    var repsInput by remember(exercise.id, exercise.exerciseName, previousBenchmark?.lastReps) {
        mutableStateOf((previousBenchmark?.lastReps ?: exercise.targetReps).toString())
    }
    var weightInput by remember(exercise.id, exercise.exerciseName, preferredUnit, previousBenchmark?.lastWeightKg) {
        val seedKg: Double? = previousBenchmark?.lastWeightKg ?: exercise.defaultWeight?.let { raw ->
            if (exercise.weightUnit == WeightUnit.LB) raw * 0.45359237 else raw
        }
        val displaySeed = seedKg?.let { kg ->
            if (preferredUnit == WeightUnit.LB) {
                ((kg * 2.20462262) * 2.0).roundToInt() / 2.0
            } else {
                (kg * 2.0).roundToInt() / 2.0
            }
        }
        mutableStateOf(displaySeed?.let { formatWeightTrimmed(it) } ?: if (preferredUnit == WeightUnit.LB) "45" else "20")
    }
    var markAsPr by remember(exercise.id) { mutableStateOf(false) }
    var selectedSetType by remember(exercise.id) { mutableStateOf(SetType.WORKING) }
    var selectedRpe by remember(exercise.id) { mutableStateOf<Double?>(null) }
    var showPlateCalculator by remember(exercise.id) { mutableStateOf(false) }
    var dropStages by remember(exercise.id) { mutableStateOf<List<DropStageDraft>>(emptyList()) }
    var quickAttachDropOpen by remember(exercise.id) { mutableStateOf(false) }
    var quickAttachDropWeight by remember(exercise.id) { mutableStateOf("") }
    var quickAttachDropReps by remember(exercise.id) { mutableStateOf("4") }

    // Automatic PR detection: compare entered weight/reps against prior sessions + earlier sets in this session
    val autoDetectedPr = remember(weightInput, repsInput, selectedUnit, selectedSetType, previousBenchmark, exercise.completedSets) {
        if (selectedSetType == SetType.WARMUP) return@remember false
        val reps = repsInput.toIntOrNull()?.takeIf { it > 0 } ?: return@remember false
        val sessionWorkingSets = exercise.completedSets.filter { it.setType != SetType.WARMUP }
        if (isExternal) {
            val entered = weightInput.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return@remember false
            val enteredKg = if (selectedUnit == WeightUnit.LB) entered * 0.45359237 else entered
            val enteredE1rm = enteredKg * (1.0 + reps / 30.0)
            val sessionBestE1rm = sessionWorkingSets.mapNotNull { s ->
                val w = s.weight?.takeIf { it > 0.0 } ?: return@mapNotNull null
                val kg = if (s.weightUnit == WeightUnit.LB) w * 0.45359237 else w
                kg * (1.0 + s.reps / 30.0)
            }.maxOrNull()
            val baselineBest = listOfNotNull(previousBenchmark?.bestE1rmKg, sessionBestE1rm).maxOrNull()
            baselineBest != null && enteredE1rm > baselineBest + 0.25
        } else {
            val sessionBestReps = sessionWorkingSets.maxOfOrNull { it.reps }
            val baselineBest = listOfNotNull(previousBenchmark?.bestBodyweightReps, sessionBestReps).maxOrNull()
            baselineBest != null && reps > baselineBest
        }
    }

    if (showPlateCalculator && isExternal) {
        BarbellPlateCalculatorDialog(
            initialWeight = weightInput.toDoubleOrNull() ?: defaultBarWeightFor(selectedUnit),
            unit = selectedUnit,
            onApplyWeight = { newTotal ->
                weightInput = formatWeightTrimmed(newTotal)
                showPlateCalculator = false
            },
            onDismiss = { showPlateCalculator = false },
        )
    }
    val ordinalLabel = String.format(Locale.US, "%02d", index + 1)
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val reducedMotion = TrainingTheme.reducedMotion
    var showExerciseMenu by remember(exercise.id) { mutableStateOf(false) }
    var showFullFormDialog by remember(exercise.id) { mutableStateOf(false) }
    var showTagDrawer by remember(exercise.id) { mutableStateOf(false) }

    val catalogDef = remember(exercise.catalogExerciseId, exercise.exerciseName) {
        exercise.catalogExerciseId?.let { ExerciseReferenceCatalog.findPresetById(it) }
            ?: ExerciseReferenceCatalog.findPresetByName(exercise.exerciseName)
    }
    val demoPose = remember(catalogDef, exercise.muscleGroup) {
        catalogDef?.animationPose ?: ExerciseReferenceCatalog.defaultPoseForMuscle(exercise.muscleGroup)
    }

    // Full-screen stickman form guide when the athlete taps the preview thumbnail
    if (showFullFormDialog) {
        FullScreenExerciseFormDialog(
            exerciseName = exercise.exerciseName,
            muscleGroup = exercise.muscleGroup,
            pose = demoPose,
            cues = catalogDef?.executionSteps.orEmpty(),
            breathing = catalogDef?.breathingGuidance.orEmpty(),
            onDismiss = { showFullFormDialog = false },
        )
    }

    val cardBorderColor by animateColorAsState(
        targetValue = when {
            exercise.isSkipped -> colors.divider.copy(alpha = 0.5f)
            isCurrent -> colors.accent
            isTargetMet -> colors.recoveryGreen.copy(alpha = 0.7f)
            else -> colors.divider.copy(alpha = 0.7f)
        },
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "active_ex_border_$index",
    )
    val cardContainerColor by animateColorAsState(
        targetValue = when {
            exercise.isSkipped -> colors.background
            isCurrent -> colors.secondarySurface
            isTargetMet -> colors.secondarySurface.copy(alpha = 0.55f)
            else -> colors.background
        },
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "active_ex_bg_$index",
    )

    Surface(
        color = cardContainerColor,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(if (isCurrent || isTargetMet) 1.5.dp else 1.dp, cardBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .alpha(if (exercise.isSkipped) 0.58f else 1f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onSelectExercise,
            )
            .testTag("active_exercise_panel_$index"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            // Focused Exercise Header: Circular Step Badge + Name/Target + Circular FORM Pill + Counter + Overflow
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                exercise.isSkipped -> colors.elevatedSurface
                                isTargetMet -> colors.recoveryGreen
                                isCurrent -> colors.accent
                                else -> colors.elevatedSurface
                            },
                        )
                        .border(
                            width = 1.5.dp,
                            color = when {
                                exercise.isSkipped -> colors.divider
                                isTargetMet -> colors.recoveryGreen
                                isCurrent -> colors.accent
                                else -> colors.divider
                            },
                            shape = CircleShape,
                        ),
                ) {
                    if (isTargetMet && !exercise.isSkipped) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Exercise target complete",
                            tint = colors.onAccent,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(
                            text = ordinalLabel,
                            style = TrainingMonoStyles.microCaption,
                            color = if (isCurrent && !exercise.isSkipped) colors.onAccent else colors.primaryText,
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exercise.exerciseName.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(exercise.muscleGroup.uppercase())
                            append(" · ${exercise.targetSets}×${exercise.targetReps}")
                            if (previousBenchmark != null && !isCurrent) {
                                append(" · ${previousBenchmark.label}")
                            }
                        },
                        style = TrainingMonoStyles.microCaption,
                        color = if (isCurrent && !exercise.isSkipped) colors.accent else colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isCurrent && previousBenchmark != null) {
                        Text(
                            text = previousBenchmark.label,
                            style = TrainingMonoStyles.microCaption,
                            color = colors.recoveryGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("previous_perf_badge_$index"),
                        )
                    }
                }

                if (isCurrent && !exercise.isSkipped) {
                    Surface(
                        color = colors.accentSubtle,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.5.dp, colors.accent),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showFullFormDialog = true
                            }
                            .testTag("active_exercise_demo_$index"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Open full form animation for ${exercise.exerciseName}",
                                tint = colors.accent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "FORM",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.accent,
                            )
                        }
                    }
                }

                Surface(
                    color = when {
                        exercise.isSkipped -> colors.elevatedSurface
                        isTargetMet -> colors.recoveryGreen
                        isCurrent -> colors.accentSubtle
                        else -> colors.elevatedSurface
                    },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        width = 1.dp,
                        color = when {
                            exercise.isSkipped -> colors.divider
                            isTargetMet -> colors.recoveryGreen
                            isCurrent -> colors.accent.copy(alpha = 0.65f)
                            else -> colors.divider
                        },
                    ),
                ) {
                    Text(
                        text = if (exercise.isSkipped) "SKIP" else "${exercise.primarySetCount}/${exercise.targetSets}",
                        style = TrainingMonoStyles.microCaption,
                        color = when {
                            exercise.isSkipped -> colors.mutedText
                            isTargetMet -> colors.onAccent
                            isCurrent -> colors.accent
                            else -> colors.primaryText
                        },
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                }

                if (isCurrent) {
                    Box {
                        TrainingTactileIconButton(
                            icon = Icons.Filled.MoreVert,
                            contentDescription = "Exercise options for ${exercise.exerciseName}",
                            containerColor = colors.elevatedSurface,
                            iconTint = colors.secondaryText,
                            buttonSize = 36.dp,
                            iconSize = 18.dp,
                            showBorder = false,
                            onClick = { showExerciseMenu = true },
                            modifier = Modifier.testTag("active_exercise_more_$index"),
                        )
                        DropdownMenu(
                            expanded = showExerciseMenu,
                            onDismissRequest = { showExerciseMenu = false },
                            containerColor = colors.elevatedSurface,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Full Form Guide", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText) },
                                leadingIcon = { Icon(Icons.Filled.PlayArrow, null, tint = colors.accent, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showExerciseMenu = false
                                    showFullFormDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Swap Exercise", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText) },
                                leadingIcon = { Icon(Icons.Filled.SwapHoriz, null, tint = colors.secondaryText, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showExerciseMenu = false
                                    onRequestReplace()
                                },
                                modifier = Modifier.testTag("replace_exercise_button_$index"),
                            )
                            if (isExternal && !exercise.isSkipped) {
                                val nextUnit = if (selectedUnit == WeightUnit.KG) WeightUnit.LB else WeightUnit.KG
                                DropdownMenuItem(
                                    text = { Text("Switch to ${nextUnit.label}", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText) },
                                    leadingIcon = { Icon(Icons.Filled.FitnessCenter, null, tint = colors.secondaryText, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showExerciseMenu = false
                                        val currentVal = weightInput.toDoubleOrNull()
                                        if (currentVal != null && currentVal > 0.0) {
                                            val converted = if (nextUnit == WeightUnit.LB) {
                                                ((currentVal * 2.20462262) * 2.0).roundToInt() / 2.0
                                            } else {
                                                ((currentVal * 0.45359237) * 2.0).roundToInt() / 2.0
                                            }
                                            weightInput = formatWeightTrimmed(converted)
                                        }
                                        selectedUnit = nextUnit
                                    },
                                    modifier = Modifier.testTag("log_unit_${nextUnit.name.lowercase()}_$index"),
                                )
                                DropdownMenuItem(
                                    text = { Text("Plate Calculator", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText) },
                                    leadingIcon = { Icon(Icons.Filled.FitnessCenter, null, tint = colors.accent, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showExerciseMenu = false
                                        showPlateCalculator = true
                                    },
                                    modifier = Modifier.testTag("active_plate_calc_${exercise.id}"),
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (exercise.isSkipped) "Restore Exercise" else "Skip Exercise",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (exercise.isSkipped) colors.accent else colors.warning,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (exercise.isSkipped) Icons.AutoMirrored.Filled.Undo else Icons.Filled.SkipNext,
                                        contentDescription = null,
                                        tint = if (exercise.isSkipped) colors.accent else colors.warning,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showExerciseMenu = false
                                    onToggleSkip(!exercise.isSkipped)
                                },
                                modifier = Modifier.testTag("skip_exercise_button_$index"),
                            )
                        }
                    }
                }
            }

            // Collapse non-focused exercises cleanly so the focused lift owns the screen
            if (!isCurrent) return@Column

            if (exercise.isSkipped) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { onToggleSkip(false) },
                    modifier = Modifier.testTag("skip_restore_inline_$index"),
                ) {
                    Text("RESTORE EXERCISE", style = TrainingMonoStyles.microCaption, color = colors.accent)
                }
                return@Column
            }

            // Slim 1-line Auto-Progression Target chip (replaces bulky 3-line banner)
            if (progressionTarget != null) {
                Spacer(modifier = Modifier.height(8.dp))
                val isTargetApplied = remember(weightInput, repsInput, selectedUnit, progressionTarget, isExternal) {
                    val repsMatch = repsInput.toIntOrNull() == progressionTarget.suggestedReps
                    val weightMatch = !isExternal || (
                        selectedUnit == progressionTarget.unit &&
                            progressionTarget.suggestedWeight != null &&
                            weightInput.toDoubleOrNull()?.let { kotlin.math.abs(it - progressionTarget.suggestedWeight) < 0.05 } == true
                        )
                    repsMatch && weightMatch
                }
                Surface(
                    color = if (isTargetApplied) colors.recoveryGreen.copy(alpha = 0.12f) else colors.accentSubtle,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isTargetApplied) colors.recoveryGreen.copy(alpha = 0.45f) else colors.accent.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .testTag("progression_target_banner_$index"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "TARGET · ${progressionTarget.targetDisplay}",
                            style = TrainingMonoStyles.microCaption,
                            color = if (isTargetApplied) colors.recoveryGreen else colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = if (isTargetApplied) colors.recoveryGreen else colors.accent,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 64.dp, minHeight = 36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedUnit = progressionTarget.unit
                                    repsInput = progressionTarget.suggestedReps.toString()
                                    if (isExternal && progressionTarget.suggestedWeight != null) {
                                        weightInput = formatWeightTrimmed(progressionTarget.suggestedWeight)
                                    }
                                }
                                .testTag("apply_progression_target_$index"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = if (isTargetApplied) "SET ✓" else "APPLY",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.onAccent,
                                )
                            }
                        }
                    }
                }
            }

            // Completed sets ledger (compact 1-line rows with grouped drop sets)
            if (exercise.completedSets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.secondarySurface)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    exercise.completedSets.forEach { set ->
                        val isDropRow = set.setType == SetType.DROP_SET
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = if (isDropRow) 16.dp else 0.dp)
                                .testTag("logged_set_row_${set.id}"),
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
                                if (isDropRow) {
                                    Text(
                                        text = "↳ D${set.setNumber}",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.warning,
                                        modifier = Modifier.width(42.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Set ${set.setNumber} completed",
                                        tint = colors.recoveryGreen,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "S${set.setNumber}",
                                        style = TrainingMonoStyles.telemetrySmall,
                                        color = colors.accent,
                                        modifier = Modifier.width(26.dp),
                                    )
                                }
                                Text(
                                    text = "$weightText × ${set.reps}",
                                    style = if (isDropRow) TrainingMonoStyles.telemetrySmall else TrainingMonoStyles.telemetryLarge,
                                    color = if (isDropRow) colors.secondaryText else colors.primaryText,
                                )
                                if (set.setType != SetType.WORKING) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    SetTypeBadge(setType = set.setType)
                                }
                                set.rpe?.let { loggedRpe ->
                                    Spacer(modifier = Modifier.width(6.dp))
                                    RpeBadge(rpe = loggedRpe)
                                }
                                if (set.isPersonalRecord) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    EditorialStatusTag(
                                        label = "PR",
                                        containerColor = colors.accentSubtle,
                                        contentColor = colors.accent,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                TrainingTactileIconButton(
                                    icon = Icons.Filled.Edit,
                                    contentDescription = "Edit set ${set.setNumber}",
                                    containerColor = Color.Transparent,
                                    iconTint = colors.secondaryText,
                                    pressedTint = colors.accent,
                                    buttonSize = 34.dp,
                                    iconSize = 15.dp,
                                    showBorder = false,
                                    onClick = { onEditSet(set) },
                                    modifier = Modifier.testTag("edit_logged_set_${set.id}"),
                                )
                                TrainingTactileIconButton(
                                    icon = Icons.Filled.DeleteOutline,
                                    contentDescription = "Remove set ${set.setNumber}",
                                    containerColor = Color.Transparent,
                                    iconTint = colors.mutedText,
                                    pressedTint = colors.warning,
                                    buttonSize = 34.dp,
                                    iconSize = 16.dp,
                                    showBorder = false,
                                    onClick = { onDeleteSet(set.id) },
                                    modifier = Modifier.testTag("delete_logged_set_${set.id}"),
                                )
                            }
                        }
                    }

                    // 1-tap attach drop directly onto the latest set (e.g., 12 kg -> 10 kg)
                    if (isExternal) {
                        val latestSet = exercise.completedSets.last()
                        val latestSetNumber = latestSet.setNumber
                        val latestSetTotalReps = exercise.completedSets
                            .filter { it.setNumber == latestSetNumber }
                            .sumOf { it.reps }
                        Spacer(modifier = Modifier.height(4.dp))
                        if (quickAttachDropOpen) {
                            QuickAttachDropCard(
                                exerciseIndex = index,
                                parentSetNumber = latestSetNumber,
                                weightText = quickAttachDropWeight,
                                repsText = quickAttachDropReps,
                                unit = selectedUnit,
                                onWeightChange = { quickAttachDropWeight = it },
                                onRepsChange = { quickAttachDropReps = it },
                                onConfirm = {
                                    val dReps = quickAttachDropReps.toIntOrNull()?.takeIf { it > 0 } ?: 4
                                    val dWeight = quickAttachDropWeight.toDoubleOrNull()
                                    onAttachDropInstant(latestSetNumber, dReps, dWeight, selectedUnit)
                                    quickAttachDropOpen = false
                                },
                                onCancel = { quickAttachDropOpen = false },
                            )
                        } else {
                            Surface(
                                color = colors.warning.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.40f)),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val baseWeight = latestSet.weight?.let { w ->
                                            if (latestSet.weightUnit == selectedUnit) w
                                            else if (selectedUnit == WeightUnit.LB) w * 2.20462262
                                            else w * 0.45359237
                                        } ?: weightInput.toDoubleOrNull() ?: 12.0
                                        quickAttachDropWeight = formatWeightTrimmed(suggestDropWeight(baseWeight, selectedUnit))
                                        quickAttachDropReps = (exercise.targetReps - latestSetTotalReps).coerceAtLeast(4).toString()
                                        quickAttachDropOpen = true
                                    }
                                    .testTag("attach_drop_button_$index"),
                            ) {
                                Text(
                                    text = "↳ + DROP ON S$latestSetNumber",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.warning,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Side-by-side Weight & Reps steppers on ONE spacious row (easy thumb reach, half the vertical height)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isExternal) {
                    val weightStep = if (selectedUnit == WeightUnit.LB) 5.0 else 2.5
                    CompactGymStepperCard(
                        label = selectedUnit.label,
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
                        modifier = Modifier.weight(1f),
                    )
                }

                CompactGymStepperCard(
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
                    modifier = Modifier.weight(1f),
                )
            }

            if (isExternal && dropStages.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                DropSetStagesEditor(
                    exerciseIndex = index,
                    mainWeightText = weightInput,
                    mainRepsText = repsInput,
                    unit = selectedUnit,
                    stages = dropStages,
                    onUpdateStage = { stageIdx, updated ->
                        dropStages = dropStages.toMutableList().also { list ->
                            if (stageIdx in list.indices) list[stageIdx] = updated
                        }
                    },
                    onRemoveStage = { stageIdx ->
                        dropStages = dropStages.toMutableList().also { list ->
                            if (stageIdx in list.indices) list.removeAt(stageIdx)
                        }
                    },
                    onAddAnotherDrop = {
                        val prevW = dropStages.lastOrNull()?.weightText?.toDoubleOrNull()
                            ?: weightInput.toDoubleOrNull()
                            ?: 10.0
                        dropStages = dropStages + DropStageDraft(
                            weightText = formatWeightTrimmed(suggestDropWeight(prevW, selectedUnit)),
                            repsText = "4",
                        )
                    },
                )
            }

            // Progressive-disclosure Tag Drawer (Set Type, RPE, PR override) — hidden until tapped
            if (showTagDrawer) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.elevatedSurface.copy(alpha = 0.7f))
                        .padding(8.dp),
                ) {
                    SetTypeSelectorRow(
                        selected = selectedSetType,
                        onSelect = { newType ->
                            selectedSetType = newType
                            if (newType == SetType.WARMUP) {
                                markAsPr = false
                            }
                        },
                    )
                    RpeQuickSelectorRow(
                        selectedRpe = selectedRpe,
                        onSelect = { selectedRpe = it },
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (autoDetectedPr) "AUTO PR DETECTED" else "MARK PERSONAL RECORD",
                            style = TrainingMonoStyles.microCaption,
                            color = if (markAsPr || autoDetectedPr) colors.accent else colors.secondaryText,
                        )
                        TextButton(onClick = { markAsPr = !markAsPr }) {
                            Text(
                                text = if (markAsPr || autoDetectedPr) "PR ON ✓" else "MARK PR",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.accent,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Clean Single Action Row: [+ DROP] [TAG] [=== LOG SET ===]
            val logSetInteraction = remember { MutableInteractionSource() }
            var logSpinCount by remember(exercise.id) { mutableIntStateOf(0) }
            val logPlusRotation by animateFloatAsState(
                targetValue = if (reducedMotion) 0f else (logSpinCount * 90f),
                animationSpec = TrainingMotion.popSpring(reducedMotion),
                label = "log_set_plus_spin",
            )
            val hasCustomTag = selectedSetType != SetType.WORKING || selectedRpe != null || markAsPr || autoDetectedPr

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isExternal) {
                    Surface(
                        color = if (dropStages.isNotEmpty()) colors.warning.copy(alpha = 0.18f) else colors.elevatedSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (dropStages.isNotEmpty()) colors.warning else colors.divider,
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val prevWeight = dropStages.lastOrNull()?.weightText?.toDoubleOrNull()
                                    ?: weightInput.toDoubleOrNull()
                                    ?: 12.0
                                val suggestedW = suggestDropWeight(prevWeight, selectedUnit)
                                val loggedSoFar = (repsInput.toIntOrNull() ?: 0) + dropStages.sumOf { it.repsText.toIntOrNull() ?: 0 }
                                val suggestedR = (exercise.targetReps - loggedSoFar).coerceAtLeast(4)
                                dropStages = dropStages + DropStageDraft(
                                    weightText = formatWeightTrimmed(suggestedW),
                                    repsText = suggestedR.toString(),
                                )
                            }
                            .testTag("active_add_drop_stage_$index"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = if (dropStages.isEmpty()) "+ DROP" else "DROP (${dropStages.size})",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.warning,
                            )
                        }
                    }
                }

                Surface(
                    color = if (hasCustomTag || showTagDrawer) colors.accentSubtle else colors.elevatedSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (hasCustomTag || showTagDrawer) colors.accent else colors.divider,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showTagDrawer = !showTagDrawer
                        }
                        .testTag("active_set_type_toggle_${exercise.id}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Set type, RPE, and PR options",
                            tint = if (hasCustomTag || showTagDrawer) colors.accent else colors.secondaryText,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .pressableScale(logSetInteraction, pressedScale = 0.94f, pressDepthDp = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accent)
                        .testTag("log_set_button_$index")
                        .clickable(
                            interactionSource = logSetInteraction,
                            indication = LocalIndication.current,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                logSpinCount += 1
                                val reps = repsInput.toIntOrNull()?.takeIf { it > 0 } ?: exercise.targetReps
                                val weight = if (isExternal) weightInput.toDoubleOrNull() else null
                                val parsedDrops = if (isExternal) {
                                    dropStages.mapNotNull { st ->
                                        val dReps = st.repsText.toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
                                        DropSetStageInput(
                                            weight = st.weightText.toDoubleOrNull(),
                                            reps = dReps,
                                        )
                                    }
                                } else {
                                    emptyList()
                                }
                                onLogSetInstant(
                                    reps,
                                    weight,
                                    selectedUnit,
                                    markAsPr || autoDetectedPr,
                                    selectedSetType,
                                    selectedRpe,
                                    parsedDrops,
                                )
                                markAsPr = false
                                dropStages = emptyList()
                                if (selectedSetType == SetType.DROP_SET) {
                                    selectedSetType = SetType.WORKING
                                }
                            },
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = logPlusRotation },
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (dropStages.isNotEmpty()) {
                                "LOG DROP SET"
                            } else {
                                stringResource(R.string.active_workout_log_set)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onAccent,
                        )
                    }
                }
            }

            // Show Next Exercise shortcut once at least one set is logged so it stays out of the way upfront
            if (exercise.completedSets.isNotEmpty() && hasNextExercise) {
                Spacer(modifier = Modifier.height(8.dp))
                val nextInteraction = remember { MutableInteractionSource() }
                Surface(
                    color = colors.elevatedSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp)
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
                            .padding(horizontal = 14.dp, vertical = 10.dp),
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
 * Compact side-by-side stepper card (Load KG or Reps) optimized for one-handed gym logging.
 */
@Composable
private fun CompactGymStepperCard(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    Surface(
        color = colors.elevatedSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, colors.divider),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = TrainingMonoStyles.microCaption,
                color = colors.accent,
                maxLines = 1,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.secondarySurface)
                        .border(1.5.dp, colors.divider, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDecrement()
                        },
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = "Decrease $label",
                        tint = colors.primaryText,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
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
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.accentSubtle)
                        .border(1.5.dp, colors.accent.copy(alpha = 0.7f), CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onIncrement()
                        },
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Increase $label",
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/**
 * Full-screen Form Guide modal giving generous screen space to the animated stickman figure and cues.
 */
@Composable
internal fun FullScreenExerciseFormDialog(
    exerciseName: String,
    muscleGroup: String,
    pose: com.example.domain.model.ExerciseAnimationPose,
    cues: List<String>,
    breathing: String,
    onDismiss: () -> Unit,
) {
    val colors = TrainingTheme.colors
    var isPlaying by remember { mutableStateOf(true) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = colors.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("full_screen_form_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = muscleGroup.uppercase(),
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                        )
                        Text(
                            text = exerciseName.uppercase(),
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.primaryText,
                            maxLines = 2,
                        )
                    }
                    TrainingTactileIconButton(
                        icon = Icons.Filled.Close,
                        contentDescription = "Close form guide",
                        onClick = onDismiss,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, colors.divider, RoundedCornerShape(18.dp))
                        .clickable { isPlaying = !isPlaying },
                ) {
                    AnatomicalExerciseAnimationCanvas(
                        pose = pose,
                        exerciseName = exerciseName,
                        isPlaying = isPlaying,
                        showPhaseLabel = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Surface(
                        color = colors.background.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (isPlaying) "PAUSE" else "PLAY",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.primaryText,
                            )
                        }
                    }
                }

                if (cues.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("KEY FORM CUES", style = TrainingMonoStyles.microCaption, color = colors.accent)
                        cues.take(4).forEachIndexed { i, cue ->
                            Text(
                                text = "${i + 1}. $cue",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.primaryText,
                            )
                        }
                    }
                }
                if (breathing.isNotBlank()) {
                    Text(
                        text = "Breathing: $breathing",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                }

                Spacer(modifier = Modifier.weight(1f))
                TrainingPrimaryButton(
                    text = "BACK TO LOGGING",
                    trailingIcon = Icons.Filled.Check,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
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


fun formatWeightTrimmed(weight: Double): String =
    if (weight % 1.0 == 0.0) weight.toInt().toString() else String.format(Locale.US, "%.1f", weight)

private data class WorkoutCompletionSummary(
    val title: String,
    val completedExercises: Int,
    val totalExercises: Int,
    val totalSets: Int,
    val totalReps: Int = 0,
    val personalRecords: Int,
    val reliableDurationSeconds: Long?,
    val previousComparisonLine: String = "",
    val syncPreview: SessionPlanSyncPreview? = null,
)

@Composable
internal fun EditLoggedSetDialog(
    exerciseName: String,
    set: CompletedSetRecord,
    onDismiss: () -> Unit,
    onSave: (reps: Int, weight: Double?, unit: WeightUnit, isPr: Boolean, setType: SetType, rpe: Double?) -> Unit,
) {
    val colors = TrainingTheme.colors
    val isExternal = set.loadType == ExerciseLoadType.EXTERNAL_WEIGHT
    var weightText by remember(set.id) { mutableStateOf(set.weight?.let { formatWeightTrimmed(it) } ?: "") }
    var repsText by remember(set.id) { mutableStateOf(set.reps.toString()) }
    var unit by remember(set.id) { mutableStateOf(set.weightUnit) }
    var isPr by remember(set.id) { mutableStateOf(set.isPersonalRecord) }
    var setType by remember(set.id) { mutableStateOf(set.setType) }
    var rpe by remember(set.id) { mutableStateOf(set.rpe) }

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
                SetTypeSelectorRow(
                    selected = setType,
                    onSelect = { nextType ->
                        setType = nextType
                        if (nextType == SetType.WARMUP) isPr = false
                    },
                )
                RpeQuickSelectorRow(
                    selectedRpe = rpe,
                    onSelect = { rpe = it },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isPr) colors.accentSubtle else colors.secondarySurface)
                        .border(1.dp, if (isPr) colors.accent else colors.divider, RoundedCornerShape(12.dp))
                        .clickable {
                            if (setType != SetType.WARMUP) isPr = !isPr
                        }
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
                    onSave(reps, weight, unit, isPr, setType, rpe)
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
    planSynced: Boolean = false,
    onSyncToPlan: () -> Unit = {},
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
                        Text("SETS", style = TrainingMonoStyles.microCaption, color = colors.mutedText)
                        Text(
                            text = summary.totalSets.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.accent,
                        )
                    }
                    Column {
                        Text("REPS", style = TrainingMonoStyles.microCaption, color = colors.mutedText)
                        Text(
                            text = summary.totalReps.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryText,
                        )
                    }
                    Column {
                        Text("PRs", style = TrainingMonoStyles.microCaption, color = colors.mutedText)
                        Text(
                            text = summary.personalRecords.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryText,
                        )
                    }
                }
                if (summary.previousComparisonLine.isNotBlank()) {
                    Text(
                        text = summary.previousComparisonLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.recoveryGreen,
                    )
                }
                summary.reliableDurationSeconds?.takeIf { it > 0L }?.let { seconds ->
                    Text(
                        text = "Active duration: ${formatDurationCompact(seconds)}",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.secondaryText,
                    )
                }

                // Dynamic Routine Evolution Prompt (Strong / Hevy pattern)
                summary.syncPreview?.let { preview ->
                    Surface(
                        color = if (planSynced) colors.recoveryGreen.copy(alpha = 0.14f) else colors.accentSubtle,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (planSynced) colors.recoveryGreen.copy(alpha = 0.55f) else colors.accent.copy(alpha = 0.50f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workout_summary_plan_sync_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = if (planSynced) "PLAN EVOLVED" else "UPDATE YOUR PLAN?",
                                style = TrainingMonoStyles.microCaption,
                                color = if (planSynced) colors.recoveryGreen else colors.accent,
                            )
                            Text(
                                text = if (planSynced) {
                                    "\"${preview.dayTitle}\" is now updated for future weeks. Past history stays untouched."
                                } else {
                                    "Changes vs ${preview.dayTitle}: ${preview.summaryLine}. Tap below to update your saved plan, or tap Done to keep this one-time only."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primaryText,
                            )
                            if (planSynced) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.testTag("workout_summary_plan_synced_badge"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Plan updated",
                                        tint = colors.recoveryGreen,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "SAVED TO PLAN TEMPLATE",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.recoveryGreen,
                                    )
                                }
                            } else {
                                TrainingPrimaryButton(
                                    text = "UPDATE PLAN TEMPLATE",
                                    trailingIcon = Icons.Filled.SwapHoriz,
                                    onClick = onSyncToPlan,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("workout_summary_sync_plan_button"),
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "NEXT STEP: Tap View Summary on Home or Progress to share your workout card.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.accent,
                )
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

@Composable
private fun ActiveWorkoutLiveCoachBar(
    exercises: List<SessionExerciseSnapshot>,
    currentExerciseIndex: Int,
    restSecondsRemaining: Int,
    onAdvanceToExercise: (Int) -> Unit,
    onFinishWorkout: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    if (exercises.isEmpty()) return

    val safeIndex = currentExerciseIndex.coerceIn(0, exercises.lastIndex)
    val current = exercises[safeIndex]
    val nonSkippedIndexed = exercises.withIndex().filter { !it.value.isSkipped }
    val allTargetsComplete = nonSkippedIndexed.isNotEmpty() &&
        nonSkippedIndexed.all { it.value.primarySetCount >= it.value.targetSets.coerceAtLeast(1) }

    val nextIncomplete = nonSkippedIndexed.firstOrNull {
        it.index > safeIndex && it.value.primarySetCount < it.value.targetSets.coerceAtLeast(1)
    } ?: nonSkippedIndexed.firstOrNull {
        it.index != safeIndex && it.value.primarySetCount < it.value.targetSets.coerceAtLeast(1)
    }

    val currentDone = current.isSkipped || current.primarySetCount >= current.targetSets.coerceAtLeast(1)

    val (coachBadge, coachLine, highlightColor) = when {
        allTargetsComplete -> Triple(
            "ALL DONE",
            "Every planned exercise is complete — tap Finish to save",
            colors.recoveryGreen,
        )
        currentDone && nextIncomplete != null -> Triple(
            "NEXT UP",
            "${current.exerciseName} complete · Move to ${nextIncomplete.value.exerciseName}",
            colors.accent,
        )
        restSecondsRemaining > 0 -> Triple(
            "RESTING",
            "Get ready for Set ${current.primarySetCount + 1}/${current.targetSets} · ${current.exerciseName}",
            colors.accent,
        )
        else -> Triple(
            "STEP ${safeIndex + 1}/${exercises.size}",
            "Do Set ${current.primarySetCount + 1}/${current.targetSets} · ${current.exerciseName} (${current.targetReps} reps)",
            colors.accent,
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(highlightColor.copy(alpha = 0.11f))
            .padding(horizontal = 14.dp, vertical = 7.dp)
            .testTag("active_workout_next_step_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            color = highlightColor.copy(alpha = 0.20f),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, highlightColor.copy(alpha = 0.45f)),
        ) {
            Text(
                text = coachBadge,
                style = TrainingMonoStyles.microCaption,
                color = highlightColor,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }

        Text(
            text = coachLine,
            style = MaterialTheme.typography.bodySmall,
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        when {
            allTargetsComplete -> {
                Surface(
                    color = colors.recoveryGreen,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onFinishWorkout()
                        }
                        .testTag("coach_finish_workout_button"),
                ) {
                    Text(
                        text = "FINISH",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.onAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            currentDone && nextIncomplete != null -> {
                Surface(
                    color = colors.accent,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAdvanceToExercise(nextIncomplete.index)
                        }
                        .testTag("coach_next_exercise_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "NEXT",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.onAccent,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Move to next exercise",
                            tint = colors.onAccent,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}


