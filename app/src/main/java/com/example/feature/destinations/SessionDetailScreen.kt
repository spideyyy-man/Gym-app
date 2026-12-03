package com.example.feature.destinations

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.EditorialDivider
import com.example.core.designsystem.EditorialScreenHeroBanner
import com.example.core.designsystem.EditorialSectionHeader
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingTactileIconButton
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SessionStatus
import com.example.data.local.WeightUnit
import com.example.data.repository.TrainingRepository
import com.example.domain.model.SessionExerciseSnapshot
import com.example.domain.usecase.ProgressiveOverloadAndHistoryCalculators
import com.example.feature.home.components.formatDurationCompact
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import java.util.Locale
import kotlin.math.abs

/**
 * Immutable historical session dossier opened from Recent Activity, Progress History, or Completed Hero.
 * Shows honest status & duration, clean set logs, and previous-session comparison per exercise.
 */
@Composable
fun SessionDetailScreen(
    sessionId: Long,
    repository: TrainingRepository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val session by repository.observeSessionRecord(sessionId)
        .collectAsStateWithLifecycle(initialValue = null)
    val allSessions by repository.observeAllSessionRecords()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    BackHandler(onBack = onNavigateBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("session_detail_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        val record = session
        if (record == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
            return@Box
        }

        val sessionUnit = record.exerciseSnapshots
            .flatMap { it.completedSets }
            .firstOrNull { it.loadType == ExerciseLoadType.EXTERNAL_WEIGHT }
            ?.weightUnit ?: WeightUnit.KG

        // Compute previous-session comparison per exercise from the most recent earlier COMPLETED session
        val recordTimestamp = record.completedAtMillis ?: record.startedAtMillis
        val previousComparisonByExercise = remember(record, allSessions, sessionUnit) {
            val earlierCompleted = allSessions
                .filter {
                    it.id != record.id &&
                        it.status == SessionStatus.COMPLETED &&
                        (it.completedAtMillis ?: it.startedAtMillis) <= recordTimestamp
                }
                .sortedByDescending { it.completedAtMillis ?: it.startedAtMillis }

            val prevSnapByName = mutableMapOf<String, SessionExerciseSnapshot>()
            earlierCompleted.forEach { past ->
                past.exerciseSnapshots.forEach { snap ->
                    val key = snap.exerciseName.trim().lowercase()
                    if (key !in prevSnapByName && snap.completedSets.isNotEmpty() && !snap.isSkipped) {
                        prevSnapByName[key] = snap
                    }
                }
            }

            record.exerciseSnapshots.associate { currentSnap ->
                val key = currentSnap.exerciseName.trim().lowercase()
                val prevSnap = prevSnapByName[key]
                currentSnap.id to buildSessionComparison(currentSnap, prevSnap, sessionUnit)
            }
        }

        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrainingTactileIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_navigate_back),
                    onClick = onNavigateBack,
                    horizontalNudgeDp = (-3).dp,
                    modifier = Modifier.testTag("session_detail_back_button"),
                )
                Text(
                    text = "SESSION DOSSIER",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.secondaryText,
                )
            }

            EditorialDivider()

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "header_meta") {
                    EditorialScreenHeroBanner(
                        imageRes = R.drawable.img_quote_gym_backdrop_1796199311622,
                        eyebrow = record.scheduledDate.fullEditorialDate().uppercase(),
                        title = record.title.uppercase(),
                        subtitle = record.muscleGroups
                            .takeIf { it.isNotEmpty() }
                            ?.joinToString("  ·  ")
                            ?.uppercase(),
                        titleTestTag = "session_detail_title",
                        minHeight = 160.dp,
                        trailingActions = {
                            EditorialStatusTag(
                                label = record.status.name.replace("_", " "),
                                containerColor = when (record.status) {
                                    SessionStatus.COMPLETED -> colors.accent
                                    SessionStatus.IN_PROGRESS -> colors.accentSubtle
                                    SessionStatus.CANCELLED -> colors.warningSubtle
                                },
                                contentColor = when (record.status) {
                                    SessionStatus.COMPLETED -> colors.onAccent
                                    SessionStatus.IN_PROGRESS -> colors.accent
                                    SessionStatus.CANCELLED -> colors.warning
                                },
                            )
                        },
                        bottomSlot = {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (record.hasPersonalRecord || record.skippedExercisesCount > 0) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (record.hasPersonalRecord) {
                                            EditorialStatusTag(
                                                label = "${record.personalRecordCount} PR SET${if (record.personalRecordCount == 1) "" else "S"}",
                                                containerColor = colors.accentSubtle,
                                                contentColor = colors.accent,
                                            )
                                        }
                                        if (record.skippedExercisesCount > 0) {
                                            EditorialStatusTag(
                                                label = "${record.skippedExercisesCount} SKIPPED",
                                                containerColor = colors.elevatedSurface.copy(alpha = 0.85f),
                                                contentColor = colors.mutedText,
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.background.copy(alpha = 0.72f))
                                        .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    SessionKpiColumn(
                                        label = "EXERCISES",
                                        value = "${record.completedExercisesCount}/${record.totalPlannedExercises}",
                                        unit = "COMPLETED",
                                        highlight = record.completedExercisesCount > 0,
                                    )
                                    SessionKpiColumn(
                                        label = "SETS LOGGED",
                                        value = record.totalCompletedSets.toString(),
                                        unit = if (record.personalRecordCount > 0) "${record.personalRecordCount} PR" else "TOTAL SETS",
                                    )
                                    val honestDurationValue = if (record.status == SessionStatus.CANCELLED) {
                                        "—"
                                    } else {
                                        record.durationSeconds?.takeIf { it > 0L }?.let { formatDurationCompact(it) } ?: "—"
                                    }
                                    SessionKpiColumn(
                                        label = "DURATION",
                                        value = honestDurationValue,
                                        unit = if (record.status == SessionStatus.CANCELLED) "CANCELLED" else "ACTIVE",
                                    )
                                }
                            }
                        },
                    )
                }

                item(key = "breakdown_header") {
                    EditorialSectionHeader(eyebrow = "EXERCISE BREAKDOWN")
                }

                itemsIndexed(record.exerciseSnapshots, key = { _, ex -> ex.id }) { idx, ex ->
                    val comparison = previousComparisonByExercise[ex.id]

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = String.format(Locale.US, "%02d", idx + 1),
                                style = MaterialTheme.typography.headlineLarge,
                                color = if (!ex.isSkipped && ex.completedSets.isNotEmpty()) colors.accent else colors.mutedText,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ex.muscleGroup.uppercase(),
                                            style = TrainingMonoStyles.microCaption,
                                            color = colors.secondaryText,
                                        )
                                        Text(
                                            text = ex.exerciseName.uppercase(),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (ex.isSkipped) colors.mutedText else colors.primaryText,
                                        )
                                    }
                                    if (ex.isSkipped) {
                                        EditorialStatusTag(
                                            label = "SKIPPED",
                                            containerColor = colors.elevatedSurface,
                                            contentColor = colors.mutedText,
                                        )
                                    } else if (comparison != null) {
                                        EditorialStatusTag(
                                            label = comparison.deltaTag,
                                            containerColor = when {
                                                comparison.isImproved -> colors.accentSubtle
                                                comparison.isLower -> colors.warningSubtle
                                                else -> colors.elevatedSurface
                                            },
                                            contentColor = when {
                                                comparison.isImproved -> colors.accent
                                                comparison.isLower -> colors.warning
                                                else -> colors.secondaryText
                                            },
                                        )
                                    }
                                }
                                if (comparison?.summaryLine != null && !ex.isSkipped) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = comparison.summaryLine,
                                        style = TrainingMonoStyles.microCaption,
                                        color = if (comparison.isImproved) colors.accent else colors.secondaryText,
                                        modifier = Modifier.testTag("session_exercise_comparison_$idx"),
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))

                                if (ex.isSkipped) {
                                    Text(
                                        text = "Skipped during this session",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.mutedText,
                                    )
                                } else if (ex.completedSets.isEmpty()) {
                                    Text(
                                        text = "No sets recorded",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.mutedText,
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ex.completedSets.forEach { set ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.secondarySurface)
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "SET ${set.setNumber}",
                                                    style = TrainingMonoStyles.telemetrySmall,
                                                    color = colors.secondaryText,
                                                )
                                                val loadLabel = if (set.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && set.weight != null) {
                                                    "${formatWeightTrimmed(set.weight)} ${set.weightUnit.label} × ${set.reps}"
                                                } else {
                                                    "${set.loadType.name.replace("_", " ")} × ${set.reps}"
                                                }
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = loadLabel,
                                                        style = TrainingMonoStyles.telemetryLarge,
                                                        color = colors.primaryText,
                                                    )
                                                    if (set.isPersonalRecord) {
                                                        EditorialStatusTag(
                                                            label = "PR",
                                                            containerColor = colors.accentSubtle,
                                                            contentColor = colors.accent,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        EditorialDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionKpiColumn(
    label: String,
    value: String,
    unit: String,
    highlight: Boolean = false,
) {
    val colors = TrainingTheme.colors
    Column {
        Text(
            text = label,
            style = TrainingMonoStyles.microCaption,
            color = colors.secondaryText,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineLarge,
            color = if (highlight) colors.accent else colors.primaryText,
        )
        Text(
            text = unit,
            style = TrainingMonoStyles.microCaption,
            color = colors.mutedText,
        )
    }
}

private data class ExerciseSessionComparison(
    val deltaTag: String,
    val summaryLine: String?,
    val isImproved: Boolean = false,
    val isLower: Boolean = false,
)

private fun buildSessionComparison(
    current: SessionExerciseSnapshot,
    previous: SessionExerciseSnapshot?,
    unit: WeightUnit,
): ExerciseSessionComparison? {
    if (current.isSkipped || current.completedSets.isEmpty()) return null

    val currentWeighted = current.completedSets
        .filter { it.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && (it.weight ?: 0.0) > 0.0 }
        .maxByOrNull { set ->
            ProgressiveOverloadAndHistoryCalculators.convertWeight(set.weight ?: 0.0, set.weightUnit, unit) * (1.0 + set.reps / 30.0)
        }
    val currentBestBw = current.completedSets.maxByOrNull { it.reps }

    if (previous == null) {
        return ExerciseSessionComparison(
            deltaTag = "FIRST LOG",
            summaryLine = null,
        )
    }

    val prevWeighted = previous.completedSets
        .filter { it.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && (it.weight ?: 0.0) > 0.0 }
        .maxByOrNull { set ->
            ProgressiveOverloadAndHistoryCalculators.convertWeight(set.weight ?: 0.0, set.weightUnit, unit) * (1.0 + set.reps / 30.0)
        }

    if (currentWeighted != null && prevWeighted != null) {
        val curW = ProgressiveOverloadAndHistoryCalculators.convertWeight(currentWeighted.weight ?: 0.0, currentWeighted.weightUnit, unit)
        val prevW = ProgressiveOverloadAndHistoryCalculators.convertWeight(prevWeighted.weight ?: 0.0, prevWeighted.weightUnit, unit)
        val diffW = curW - prevW
        val diffReps = currentWeighted.reps - prevWeighted.reps
        val prevLabel = "${formatWeightTrimmed(prevW)} ${unit.label} × ${prevWeighted.reps}"
        val curLabel = "${formatWeightTrimmed(curW)} ${unit.label} × ${currentWeighted.reps}"
        return when {
            diffW > 0.05 -> ExerciseSessionComparison(
                deltaTag = "+${formatWeightTrimmed(diffW)} ${unit.label} ↑",
                summaryLine = "PREV: $prevLabel  →  $curLabel",
                isImproved = true,
            )
            abs(diffW) <= 0.05 && diffReps > 0 -> ExerciseSessionComparison(
                deltaTag = "+$diffReps REPS ↑",
                summaryLine = "PREV: $prevLabel  →  $curLabel",
                isImproved = true,
            )
            diffW < -0.05 -> ExerciseSessionComparison(
                deltaTag = "-${formatWeightTrimmed(abs(diffW))} ${unit.label}",
                summaryLine = "PREV: $prevLabel  →  $curLabel",
                isLower = true,
            )
            abs(diffW) <= 0.05 && diffReps < 0 -> ExerciseSessionComparison(
                deltaTag = "$diffReps REPS",
                summaryLine = "PREV: $prevLabel  →  $curLabel",
                isLower = true,
            )
            else -> ExerciseSessionComparison(
                deltaTag = "MATCHED",
                summaryLine = "PREV: $prevLabel  →  $curLabel",
            )
        }
    }

    val prevBestBw = previous.completedSets.maxByOrNull { it.reps }
    if (currentBestBw != null && prevBestBw != null) {
        val diff = currentBestBw.reps - prevBestBw.reps
        return when {
            diff > 0 -> ExerciseSessionComparison(
                deltaTag = "+$diff REPS ↑",
                summaryLine = "PREV: BW × ${prevBestBw.reps}  →  BW × ${currentBestBw.reps}",
                isImproved = true,
            )
            diff < 0 -> ExerciseSessionComparison(
                deltaTag = "$diff REPS",
                summaryLine = "PREV: BW × ${prevBestBw.reps}  →  BW × ${currentBestBw.reps}",
                isLower = true,
            )
            else -> ExerciseSessionComparison(
                deltaTag = "MATCHED",
                summaryLine = "PREV: BW × ${prevBestBw.reps}  →  BW × ${currentBestBw.reps}",
            )
        }
    }

    return null
}
