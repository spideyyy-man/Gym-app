package com.example.feature.home.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ActionButtonState
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.PulsingStatusDot
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.TrainingPrimaryButton
import com.example.core.designsystem.TrainingSecondaryButton
import com.example.core.time.TrainingDate
import com.example.domain.model.TodayHeroState
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme

/**
 * TRAINING 2.0 Today's Workout Status & Action Card.
 *
 * Clean, photo-free editorial architecture:
 * - Zero stock workout photographs (motivational quote carousel leads Home above).
 * - Zero continuously ticking elapsed workout timers on Home.
 * - Strict empty-day guard: `TodayHeroState.IncompleteDay` blocks empty starts and links straight to Plans.
 * - Covers all 7 states cleanly: Scheduled, IncompleteDay, InProgress, Completed, RestDay, Missed, NoPlan.
 */
@Composable
fun TodayWorkoutHeroSection(
    heroState: TodayHeroState,
    startButtonState: ActionButtonState,
    onStartWorkout: (workoutDayId: Long, date: TrainingDate) -> Unit,
    onResumeSession: (sessionId: Long) -> Unit,
    onViewSummary: (sessionId: Long) -> Unit,
    onOpenPlans: () -> Unit,
    onSwitchWorkout: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion

    val borderColor = when (heroState) {
        is TodayHeroState.InProgress -> colors.accent.copy(alpha = 0.58f)
        is TodayHeroState.IncompleteDay -> colors.warning.copy(alpha = 0.55f)
        is TodayHeroState.Missed -> colors.warning.copy(alpha = 0.42f)
        else -> colors.glassBorder.copy(alpha = 0.72f)
    }

    Surface(
        color = colors.secondarySurface.copy(alpha = 0.80f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TrainingTheme.spacing.screenHorizontal)
            .testTag("today_workout_hero"),
    ) {
        AnimatedContent(
            targetState = heroState,
            transitionSpec = {
                fadeIn(TrainingMotion.standardTween(reducedMotion)) togetherWith
                    fadeOut(TrainingMotion.microTween(reducedMotion))
            },
            label = "today_hero_state_transition",
        ) { state ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                when (state) {
                    is TodayHeroState.Scheduled -> ScheduledHeroContent(
                        state = state,
                        startButtonState = startButtonState,
                        onStartWorkout = onStartWorkout,
                        onSwitchWorkout = onSwitchWorkout,
                    )

                    is TodayHeroState.IncompleteDay -> IncompleteDayHeroContent(
                        state = state,
                        onOpenPlans = onOpenPlans,
                    )

                    is TodayHeroState.RestDay -> RestDayHeroContent(
                        state = state,
                        onStartWorkout = onStartWorkout,
                        onOpenPlans = onOpenPlans,
                        onSwitchWorkout = onSwitchWorkout,
                    )

                    is TodayHeroState.Completed -> CompletedHeroContent(
                        state = state,
                        onViewSummary = onViewSummary,
                    )

                    is TodayHeroState.NoPlan -> NoPlanHeroContent(
                        onOpenPlans = onOpenPlans,
                    )

                    is TodayHeroState.Missed -> MissedHeroContent(
                        state = state,
                        startButtonState = startButtonState,
                        onStartWorkout = onStartWorkout,
                        onOpenPlans = onOpenPlans,
                    )

                    is TodayHeroState.InProgress -> InProgressHeroContent(
                        state = state,
                        onResumeSession = onResumeSession,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduledHeroContent(
    state: TodayHeroState.Scheduled,
    startButtonState: ActionButtonState,
    onStartWorkout: (Long, TrainingDate) -> Unit,
    onSwitchWorkout: (() -> Unit)? = null,
) {
    val colors = TrainingTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_state_scheduled"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EditorialStatusTag(
                label = stringResource(R.string.hero_badge_scheduled),
                containerColor = colors.accentSubtle,
                contentColor = colors.accent,
            )
            Text(
                text = buildString {
                    append("${state.exerciseCount} EXERCISES")
                    state.estimatedDurationMinutes?.let { append(" · ~${it} MIN") }
                },
                style = TrainingMonoStyles.microCaption,
                color = colors.secondaryText,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = state.workoutDay.title.uppercase(),
            style = MaterialTheme.typography.displaySmall,
            color = colors.primaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("hero_workout_title"),
        )

        if (state.workoutDay.muscleGroups.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.workoutDay.muscleGroups.forEach { muscle ->
                    EditorialStatusTag(
                        label = muscle.uppercase(),
                        containerColor = colors.elevatedSurface,
                        contentColor = colors.secondaryText,
                        borderColor = colors.divider,
                    )
                }
            }
        }

        if (state.workoutDay.exercises.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            val previewNames = state.workoutDay.exercises.take(3).joinToString(" · ") { it.name }
            val overflowCount = (state.workoutDay.exercises.size - 3).coerceAtLeast(0)
            val previewLine = if (overflowCount > 0) "$previewNames · +$overflowCount more" else previewNames
            Text(
                text = previewLine,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("hero_exercise_preview"),
            )
        } else {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Step-by-step live coach · automatic rest timer & set tracker",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        TrainingPrimaryButton(
            text = stringResource(R.string.cta_start_workout),
            buttonState = startButtonState,
            onClick = { onStartWorkout(state.workoutDay.id, state.date) },
            trailingIcon = Icons.Filled.PlayArrow,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_start_workout_button"),
        )

        if (onSwitchWorkout != null) {
            Spacer(modifier = Modifier.height(8.dp))
            TrainingSecondaryButton(
                text = "SWITCH WORKOUT OR CATCH UP",
                leadingIcon = Icons.Filled.SwapHoriz,
                onClick = onSwitchWorkout,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hero_switch_workout_button"),
            )
        }
    }
}

@Composable
private fun IncompleteDayHeroContent(
    state: TodayHeroState.IncompleteDay,
    onOpenPlans: () -> Unit,
) {
    val colors = TrainingTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_state_incomplete"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = colors.warning,
                modifier = Modifier.size(18.dp),
            )
            EditorialStatusTag(
                label = "INCOMPLETE TRAINING DAY",
                containerColor = colors.warningSubtle,
                contentColor = colors.warning,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = state.workoutDay.title.uppercase(),
            style = MaterialTheme.typography.headlineLarge,
            color = colors.primaryText,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "0 exercises are scheduled for today. Assign anatomical muscle groups and select exercises in Plans before starting this workout.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryText,
        )

        Spacer(modifier = Modifier.height(18.dp))

        TrainingPrimaryButton(
            text = "CONFIGURE EXERCISES IN PLANS",
            onClick = onOpenPlans,
            trailingIcon = Icons.Filled.Edit,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_incomplete_configure_button"),
        )
    }
}

@Composable
private fun RestDayHeroContent(
    state: TodayHeroState.RestDay,
    onStartWorkout: (Long, TrainingDate) -> Unit,
    onOpenPlans: () -> Unit,
    onSwitchWorkout: (() -> Unit)? = null,
) {
    val colors = TrainingTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_state_rest"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.SelfImprovement,
                contentDescription = null,
                tint = colors.secondaryText,
                modifier = Modifier.size(18.dp),
            )
            EditorialStatusTag(
                label = stringResource(R.string.hero_badge_rest),
                containerColor = colors.elevatedSurface,
                contentColor = colors.secondaryText,
                borderColor = colors.divider,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.hero_rest_title),
            style = MaterialTheme.typography.displaySmall,
            color = colors.primaryText,
            modifier = Modifier.testTag("hero_rest_title"),
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.hero_rest_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryText,
        )

        val nextDay = state.nextScheduledDay
        val nextDate = state.nextScheduledDate
        if (nextDay != null && nextDate != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                color = colors.elevatedSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.divider),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hero_rest_next_session"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NEXT SESSION · ${nextDate.editorialHeaderDate()}",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = nextDay.title.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "${nextDay.exercises.size} EX",
                        style = TrainingMonoStyles.telemetrySmall,
                        color = colors.secondaryText,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (nextDay != null && nextDay.exercises.isNotEmpty()) {
            TrainingPrimaryButton(
                text = "TRAIN EARLY · ${nextDay.title.uppercase().take(18)}",
                onClick = { onStartWorkout(nextDay.id, state.date) },
                trailingIcon = Icons.Filled.PlayArrow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hero_rest_train_early_button"),
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (onSwitchWorkout != null) {
            TrainingSecondaryButton(
                text = "CATCH UP OR SWITCH WORKOUT",
                onClick = onSwitchWorkout,
                leadingIcon = Icons.Filled.SwapHoriz,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hero_switch_workout_button"),
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        TrainingSecondaryButton(
            text = "VIEW WEEKLY PLAN",
            onClick = onOpenPlans,
            leadingIcon = Icons.AutoMirrored.Filled.ArrowForward,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_rest_schedule_button"),
        )
    }
}

@Composable
private fun CompletedHeroContent(
    state: TodayHeroState.Completed,
    onViewSummary: (Long) -> Unit,
) {
    val colors = TrainingTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_state_completed"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
                EditorialStatusTag(
                    label = stringResource(R.string.hero_badge_completed),
                    containerColor = colors.accentSubtle,
                    contentColor = colors.accent,
                )
            }
            if (state.personalRecordCount > 0) {
                EditorialStatusTag(
                    label = "${state.personalRecordCount} PR",
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = state.session.title.uppercase(),
            style = MaterialTheme.typography.displaySmall,
            color = colors.primaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            CompactHeroStat(
                label = "EXERCISES",
                value = "${state.completedExercisesCount}/${state.totalExercisesCount}",
            )
            CompactHeroStat(
                label = "SETS LOGGED",
                value = state.totalSetsCount.toString(),
            )
            state.durationSeconds?.let { sec ->
                CompactHeroStat(
                    label = "DURATION",
                    value = formatDurationCompact(sec),
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        TrainingSecondaryButton(
            text = stringResource(R.string.cta_view_summary),
            onClick = { onViewSummary(state.session.id) },
            leadingIcon = Icons.AutoMirrored.Filled.ArrowForward,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_view_summary_button"),
        )
    }
}

@Composable
private fun NoPlanHeroContent(
    onOpenPlans: () -> Unit,
) {
    val colors = TrainingTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_state_no_plan"),
    ) {
        EditorialStatusTag(
            label = stringResource(R.string.hero_badge_no_plan),
            containerColor = colors.elevatedSurface,
            contentColor = colors.accent,
            borderColor = colors.divider,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.hero_no_plan_title),
            style = MaterialTheme.typography.displaySmall,
            color = colors.primaryText,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.hero_no_plan_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryText,
        )

        Spacer(modifier = Modifier.height(18.dp))

        TrainingPrimaryButton(
            text = stringResource(R.string.cta_create_first_plan),
            onClick = onOpenPlans,
            trailingIcon = Icons.Filled.Add,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_create_plan_button"),
        )
    }
}

@Composable
private fun MissedHeroContent(
    state: TodayHeroState.Missed,
    startButtonState: ActionButtonState,
    onStartWorkout: (Long, TrainingDate) -> Unit,
    onOpenPlans: () -> Unit,
) {
    val colors = TrainingTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_state_missed"),
    ) {
        EditorialStatusTag(
            label = "${stringResource(R.string.hero_missed_eyebrow)} · ${state.missedDate.editorialHeaderDate()}",
            containerColor = colors.warningSubtle,
            contentColor = colors.warning,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = state.missedWorkoutDay.title.uppercase(),
            style = MaterialTheme.typography.headlineLarge,
            color = colors.primaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "This scheduled session was not completed. Make it up now or stay on track for your next session.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryText,
        )

        val nextDay = state.nextScheduledDay
        val nextDate = state.nextScheduledDate
        if (nextDay != null && nextDate != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "NEXT UP · ${nextDate.editorialHeaderDate()} — ${nextDay.title.uppercase()}",
                style = TrainingMonoStyles.microCaption,
                color = colors.accent,
                modifier = Modifier.testTag("hero_missed_next_scheduled"),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (state.missedWorkoutDay.exercises.isNotEmpty()) {
            TrainingPrimaryButton(
                text = stringResource(R.string.cta_start_missed_session),
                buttonState = startButtonState,
                onClick = { onStartWorkout(state.missedWorkoutDay.id, state.missedDate) },
                trailingIcon = Icons.Filled.PlayArrow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hero_missed_start_button"),
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        TrainingSecondaryButton(
            text = "VIEW WEEKLY PLAN",
            onClick = onOpenPlans,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_missed_plans_button"),
        )
    }
}

@Composable
private fun InProgressHeroContent(
    state: TodayHeroState.InProgress,
    onResumeSession: (Long) -> Unit,
) {
    val colors = TrainingTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_state_in_progress"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PulsingStatusDot(color = colors.accent)
                EditorialStatusTag(
                    label = stringResource(R.string.hero_badge_in_progress),
                    containerColor = colors.accentSubtle,
                    contentColor = colors.accent,
                )
            }
            Text(
                text = "${state.totalSetsLogged} SETS LOGGED",
                style = TrainingMonoStyles.telemetrySmall,
                color = colors.accent,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = state.session.title.uppercase(),
            style = MaterialTheme.typography.displaySmall,
            color = colors.primaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "CURRENT: ${state.currentExerciseName.uppercase()}  ·  ${state.completedExercisesCount}/${state.totalExercisesCount} EXERCISES",
            style = TrainingMonoStyles.microCaption,
            color = colors.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("hero_in_progress_current_exercise"),
        )

        Spacer(modifier = Modifier.height(12.dp))

        LinearProgressIndicator(
            progress = { state.progressFraction.coerceIn(0.05f, 1f) },
            color = colors.accent,
            trackColor = colors.elevatedSurface,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
        )

        Spacer(modifier = Modifier.height(18.dp))

        TrainingPrimaryButton(
            text = stringResource(R.string.cta_resume_workout),
            onClick = { onResumeSession(state.session.id) },
            trailingIcon = Icons.Filled.PlayArrow,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_resume_workout_button"),
        )
    }
}

@Composable
private fun CompactHeroStat(
    label: String,
    value: String,
) {
    val colors = TrainingTheme.colors
    Column {
        Text(
            text = label,
            style = TrainingMonoStyles.microCaption,
            color = colors.mutedText,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            style = TrainingMonoStyles.telemetryLarge,
            color = colors.primaryText,
        )
    }
}

fun formatDurationCompact(durationSeconds: Long): String {
    val totalMinutes = (durationSeconds / 60L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        else -> "${minutes}m"
    }
}

fun formatElapsedClock(durationSeconds: Long): String {
    val clamped = durationSeconds.coerceAtLeast(0L)
    val hours = clamped / 3600L
    val minutes = (clamped % 3600L) / 60L
    val seconds = clamped % 60L
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
