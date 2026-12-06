package com.example.feature.home.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.pressableScale
import com.example.core.time.TrainingDate
import com.example.domain.model.TodayHeroState
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme

private data class NextStepPrompt(
    val eyebrow: String,
    val instruction: String,
    val actionLabel: String,
    val icon: ImageVector,
    val accentTint: Color,
    val onAction: () -> Unit,
)

/**
 * Compact 1-bar "WHAT TO DO NEXT" guided coach strip on Home.
 *
 * Inspired by Hevy / Strong / Fitbod: sits directly above Today's Workout Hero so any athlete—
 * especially a first-time gym-goer—immediately sees a single unmistakable instruction and 1-tap action
 * without pushing Today's Workout Hero off the initial screen.
 */
@Composable
fun NextStepGuideStrip(
    heroState: TodayHeroState,
    totalHistoryCount: Int,
    onStartWorkout: (workoutDayId: Long, date: TrainingDate) -> Unit,
    onResumeWorkout: (sessionId: Long) -> Unit,
    onViewSummary: (sessionId: Long) -> Unit,
    onOpenPlans: () -> Unit,
    onOpenWorkoutLog: () -> Unit,
    onOpenProgress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current

    val prompt = when (heroState) {
        is TodayHeroState.NoPlan -> NextStepPrompt(
            eyebrow = "STEP 1 · PICK A PLAN",
            instruction = "Choose a 3, 4, or 5-day plan to unlock daily workouts",
            actionLabel = "PLANS",
            icon = Icons.Filled.FitnessCenter,
            accentTint = colors.accent,
            onAction = onOpenPlans,
        )

        is TodayHeroState.IncompleteDay -> NextStepPrompt(
            eyebrow = "NEXT STEP · ADD LIFTS",
            instruction = "Add 3–5 exercises to today's split before starting",
            actionLabel = "ADD",
            icon = Icons.Filled.FitnessCenter,
            accentTint = colors.warning,
            onAction = onOpenPlans,
        )

        is TodayHeroState.InProgress -> NextStepPrompt(
            eyebrow = "LIVE NOW · KEEP GOING",
            instruction = "Continue ${heroState.currentExerciseName} (${heroState.completedExercisesCount}/${heroState.totalExercisesCount} done)",
            actionLabel = "RESUME",
            icon = Icons.Filled.DirectionsRun,
            accentTint = colors.accent,
            onAction = { onResumeWorkout(heroState.session.id) },
        )

        is TodayHeroState.Scheduled -> NextStepPrompt(
            eyebrow = if (totalHistoryCount == 0) "FIRST WORKOUT · READY" else "UP NEXT · TODAY",
            instruction = if (totalHistoryCount == 0) {
                "Tap Start — we'll guide every set & rest timer step by step"
            } else {
                "Start ${heroState.workoutDay.title} · ${heroState.exerciseCount} exercises ready"
            },
            actionLabel = "START",
            icon = Icons.Filled.PlayArrow,
            accentTint = colors.accent,
            onAction = { onStartWorkout(heroState.workoutDay.id, heroState.date) },
        )

        is TodayHeroState.Completed -> NextStepPrompt(
            eyebrow = "WORKOUT DONE · NEXT",
            instruction = "Review your lifts or share today's summary card",
            actionLabel = "SUMMARY",
            icon = Icons.Filled.Share,
            accentTint = colors.recoveryGreen,
            onAction = { onViewSummary(heroState.session.id) },
        )

        is TodayHeroState.RestDay -> NextStepPrompt(
            eyebrow = "REST DAY · OPTIONAL",
            instruction = "Log a body check-in in Progress or do a quick custom session",
            actionLabel = "LOG",
            icon = Icons.Filled.SelfImprovement,
            accentTint = colors.recoveryGreen,
            onAction = onOpenWorkoutLog,
        )

        is TodayHeroState.Missed -> NextStepPrompt(
            eyebrow = "STILL TIME · TRAIN",
            instruction = "You can still log ${heroState.missedWorkoutDay.title} now",
            actionLabel = "START",
            icon = Icons.Filled.Bolt,
            accentTint = colors.warning,
            onAction = { onStartWorkout(heroState.missedWorkoutDay.id, heroState.missedDate) },
        )
    }

    val interaction = remember { MutableInteractionSource() }
    Surface(
        color = colors.elevatedSurface.copy(alpha = 0.84f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, prompt.accentTint.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TrainingTheme.spacing.screenHorizontal)
            .pressableScale(interaction, pressedScale = 0.98f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    prompt.onAction()
                },
            )
            .testTag("home_next_step_guide"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(prompt.accentTint.copy(alpha = 0.16f)),
            ) {
                Icon(
                    imageVector = prompt.icon,
                    contentDescription = null,
                    tint = prompt.accentTint,
                    modifier = Modifier.size(16.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = prompt.eyebrow,
                    style = TrainingMonoStyles.microCaption,
                    color = prompt.accentTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = prompt.instruction,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(prompt.accentTint.copy(alpha = 0.16f))
                    .border(1.dp, prompt.accentTint.copy(alpha = 0.42f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = prompt.actionLabel,
                    style = TrainingMonoStyles.microCaption,
                    color = prompt.accentTint,
                    maxLines = 1,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = prompt.accentTint,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

/**
 * Beginner 3-Step Getting Started Roadmap card shown cleanly below Today's Workout Hero
 * for new athletes (when `totalHistoryCount == 0` or `NoPlan`), plus quick recovery actions on Rest Days.
 *
 * Gives beginners total clarity on the 3-step loop:
 * 1. Pick a weekly plan  ->  2. Complete first guided workout  ->  3. Track strength & body metrics.
 */
@Composable
fun GettingStartedJourneyCard(
    heroState: TodayHeroState,
    totalHistoryCount: Int,
    onStartWorkout: (workoutDayId: Long, date: TrainingDate) -> Unit,
    onResumeWorkout: (sessionId: Long) -> Unit,
    onOpenPlans: () -> Unit,
    onOpenWorkoutLog: () -> Unit,
    onOpenProgress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    var dismissed by rememberSaveable { mutableStateOf(false) }

    // Show the 3-step roadmap until the user finishes their first workout (or if they have no plan yet).
    val isFirstTimer = totalHistoryCount == 0 || heroState is TodayHeroState.NoPlan
    val isRestDay = heroState is TodayHeroState.RestDay

    if (dismissed || (!isFirstTimer && !isRestDay)) return

    // On a Rest Day for experienced athletes, render a sleek 2-action Recovery Quick Guide instead.
    if (!isFirstTimer && isRestDay) {
        Surface(
            color = colors.secondarySurface.copy(alpha = 0.78f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, colors.glassBorder.copy(alpha = 0.7f)),
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = TrainingTheme.spacing.screenHorizontal)
                .testTag("home_rest_day_guide"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "REST DAY OPTIONS  ·  STAY ON TRACK",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickGuideActionTile(
                        title = "LOG WEIGHT",
                        subtitle = "Body check-in",
                        icon = Icons.Filled.MonitorWeight,
                        accentColor = colors.accent,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenProgress()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_rest_log_weight_button"),
                    )
                    QuickGuideActionTile(
                        title = "QUICK SESSION",
                        subtitle = "Optional lifts",
                        icon = Icons.Filled.Bolt,
                        accentColor = colors.recoveryGreen,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenWorkoutLog()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_rest_quick_workout_button"),
                    )
                }
            }
        }
        return
    }

    val hasPlan = heroState !is TodayHeroState.NoPlan
    val hasCompletedFirstWorkout = totalHistoryCount > 0 || heroState is TodayHeroState.Completed
    val completedSteps = (if (hasPlan) 1 else 0) + (if (hasCompletedFirstWorkout) 1 else 0)

    Surface(
        color = colors.secondarySurface.copy(alpha = 0.80f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TrainingTheme.spacing.screenHorizontal)
            .testTag("home_beginner_journey_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EditorialStatusTag(
                        label = "QUICK START · $completedSteps/3",
                        containerColor = colors.accentSubtle,
                        contentColor = colors.accent,
                    )
                    Text(
                        text = "YOUR GUIDE",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.secondaryText,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = { dismissed = true },
                        )
                        .testTag("home_beginner_journey_dismiss"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Hide quick start guide",
                        tint = colors.mutedText,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // Step 1: Pick a Plan
            JourneyStepRow(
                stepNumber = 1,
                title = "Choose a weekly workout split",
                subtitle = if (hasPlan) "Your weekly schedule is ready." else "Pick a beginner 3-day or 4-day split in 1 tap.",
                isDone = hasPlan,
                isActive = !hasPlan,
                actionLabel = if (hasPlan) "EDIT" else "PICK PLAN",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenPlans()
                },
                modifier = Modifier.testTag("journey_step_1"),
            )

            // Step 2: Complete First Guided Workout
            val step2Action: () -> Unit = when (heroState) {
                is TodayHeroState.Scheduled -> ({ onStartWorkout(heroState.workoutDay.id, heroState.date) })
                is TodayHeroState.InProgress -> ({ onResumeWorkout(heroState.session.id) })
                is TodayHeroState.Missed -> ({ onStartWorkout(heroState.missedWorkoutDay.id, heroState.missedDate) })
                is TodayHeroState.NoPlan, is TodayHeroState.IncompleteDay -> onOpenPlans
                else -> onOpenWorkoutLog
            }
            val step2ButtonLabel = when (heroState) {
                is TodayHeroState.InProgress -> "RESUME"
                is TodayHeroState.Scheduled, is TodayHeroState.Missed -> "START"
                is TodayHeroState.IncompleteDay -> "ADD LIFTS"
                else -> "OPEN LOG"
            }
            JourneyStepRow(
                stepNumber = 2,
                title = "Log your first guided workout",
                subtitle = "Tap each set as you lift — rest timers & next-exercise prompts guide you automatically.",
                isDone = hasCompletedFirstWorkout,
                isActive = hasPlan && !hasCompletedFirstWorkout,
                actionLabel = step2ButtonLabel,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    step2Action()
                },
                modifier = Modifier.testTag("journey_step_2"),
            )

            // Step 3: Track Progress & Body Measurements
            JourneyStepRow(
                stepNumber = 3,
                title = "Track strength & body measurements",
                subtitle = "Log your bodyweight, watch PRs climb, and share workout summary cards.",
                isDone = false,
                isActive = hasPlan && hasCompletedFirstWorkout,
                actionLabel = "PROGRESS",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenProgress()
                },
                modifier = Modifier.testTag("journey_step_3"),
            )
        }
    }
}

@Composable
private fun JourneyStepRow(
    stepNumber: Int,
    title: String,
    subtitle: String,
    isDone: Boolean,
    isActive: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val bgColor = when {
        isActive -> colors.accentSubtle.copy(alpha = 0.72f)
        isDone -> colors.elevatedSurface.copy(alpha = 0.55f)
        else -> colors.elevatedSurface.copy(alpha = 0.68f)
    }
    val borderColor = when {
        isActive -> colors.accent.copy(alpha = 0.55f)
        isDone -> colors.recoveryGreen.copy(alpha = 0.35f)
        else -> colors.divider
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .pressableScale(interaction, pressedScale = 0.98f)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isDone -> colors.recoveryGreen.copy(alpha = 0.22f)
                        isActive -> colors.accent
                        else -> colors.secondarySurface
                    },
                )
                .border(
                    1.dp,
                    when {
                        isDone -> colors.recoveryGreen
                        isActive -> colors.accent
                        else -> colors.divider
                    },
                    CircleShape,
                ),
        ) {
            if (isDone) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Step completed",
                    tint = colors.recoveryGreen,
                    modifier = Modifier.size(16.dp),
                )
            } else {
                Text(
                    text = stepNumber.toString(),
                    style = TrainingMonoStyles.telemetrySmall,
                    color = if (isActive) colors.onAccent else colors.secondaryText,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isDone) colors.secondaryText else colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Surface(
            color = if (isActive) colors.accent else colors.secondarySurface,
            shape = RoundedCornerShape(50),
            border = if (isActive) null else BorderStroke(1.dp, colors.divider),
        ) {
            Text(
                text = actionLabel,
                style = TrainingMonoStyles.microCaption,
                color = if (isActive) colors.onAccent else colors.secondaryText,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun QuickGuideActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .pressableScale(interaction, pressedScale = 0.96f)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.elevatedSurface.copy(alpha = 0.78f))
            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = TrainingMonoStyles.microCaption,
                color = colors.primaryText,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
