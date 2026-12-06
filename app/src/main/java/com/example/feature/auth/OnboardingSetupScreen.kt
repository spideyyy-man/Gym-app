package com.example.feature.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ActionButtonState
import com.example.core.designsystem.EditorialDivider
import com.example.core.designsystem.EditorialScreenHeroBanner
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.TrainingPrimaryButton
import com.example.core.designsystem.TrainingSecondaryButton
import com.example.core.designsystem.pressableScale
import com.example.data.local.WeightUnit
import com.example.data.repository.TrainingRepository
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.launch

private enum class OnboardingPlanChoice(
    val title: String,
    val subtitle: String,
    val badge: String,
    val highlightBadge: Boolean = false,
) {
    FULL_BODY_3(
        title = "3-DAY FULL BODY",
        subtitle = "3 workouts/week covering every muscle — ideal if you're just getting started",
        badge = "BEST FOR BEGINNERS",
        highlightBadge = true,
    ),
    UPPER_LOWER_4(
        title = "4-DAY UPPER / LOWER",
        subtitle = "Balanced 4-day strength & muscle plan with 3 recovery days",
        badge = "MOST POPULAR",
        highlightBadge = true,
    ),
    ATHLETIC_5(
        title = "5-DAY ANATOMICAL SPLIT",
        subtitle = "Chest, Back, Shoulders, Arms, Legs & Core across 5 training days + 2 rest days",
        badge = "INTERMEDIATE",
    ),
    SCRATCH(
        title = "BUILD FROM SCRATCH",
        subtitle = "Start with a clean 7-day empty schedule and pick your own muscles & exercises",
        badge = "CUSTOM",
    ),
    SKIP(
        title = "EXPLORE FIRST",
        subtitle = "Enter with a blank dashboard — browse the 60 exercises and create a plan anytime",
        badge = "DECIDE LATER",
    ),
}

/**
 * Clean 3-Step First-Time Setup Wizard shown immediately after signing up.
 * Replaces random pre-seeded data with intentional athlete-driven configuration.
 */
@Composable
fun OnboardingSetupScreen(
    repository: TrainingRepository,
    initialDisplayName: String,
    email: String,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var step by rememberSaveable { mutableIntStateOf(0) } // 0 = Profile & Units, 1 = Starting Plan, 2 = Launch
    var nameInput by rememberSaveable(initialDisplayName) {
        mutableStateOf(if (initialDisplayName == "ATHLETE") "" else initialDisplayName)
    }
    var selectedUnit by rememberSaveable { mutableStateOf(WeightUnit.KG) }
    var selectedChoice by rememberSaveable { mutableStateOf(OnboardingPlanChoice.FULL_BODY_3) }
    var customPlanName by rememberSaveable { mutableStateOf("") }
    var finishState by remember { mutableStateOf(ActionButtonState.IDLE) }

    BackHandler(enabled = step > 0) {
        step -= 1
    }

    val progressFraction by animateFloatAsState(
        targetValue = (step + 1) / 3f,
        animationSpec = TrainingMotion.standardTween(reducedMotion),
        label = "onboarding_progress",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("onboarding_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 20.dp),
        ) {
            // Cinematic Step Hero Banner + Embedded Progress Rail
            val stepHeroImage = when (step) {
                0 -> R.drawable.img_auth_hero_forge_1796211057746
                1 -> R.drawable.img_quote_gym_backdrop_1796199311622
                else -> R.drawable.img_auth_signup_pulse_1796211062661
            }
            val stepHeroTitle = when (step) {
                0 -> "SET UP YOUR PROFILE"
                1 -> "CHOOSE YOUR SPLIT"
                else -> "READY TO TRAIN"
            }
            val stepHeroSubtitle = when (step) {
                0 -> "Takes 20 seconds — pick your name and weight unit."
                1 -> "New to the gym? Pick 3-Day Full Body — we'll tell you what to do each day."
                else -> "Your schedule is set. Here's how your first workout works."
            }

            EditorialScreenHeroBanner(
                imageRes = stepHeroImage,
                eyebrow = "SETUP · STEP ${step + 1} OF 3",
                title = stepHeroTitle,
                subtitle = stepHeroSubtitle,
                minHeight = 114.dp,
                trailingActions = {
                    EditorialStatusTag(
                        label = email.ifBlank { "NEW ATHLETE" },
                        containerColor = colors.background.copy(alpha = 0.72f),
                        contentColor = colors.secondaryText,
                    )
                },
                bottomSlot = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colors.elevatedSurface.copy(alpha = 0.85f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(colors.accent),
                        )
                    }
                },
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Step Content
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    fadeIn(TrainingMotion.microTween(reducedMotion)) togetherWith
                        fadeOut(TrainingMotion.microTween(reducedMotion))
                },
                modifier = Modifier.weight(1f),
                label = "onboarding_step_content",
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (currentStep) {
                        0 -> {

                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it.take(40) },
                                label = { Text("HOW SHOULD WE ADDRESS YOU?") },
                                placeholder = { Text("Your first name or handle", color = colors.mutedText) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.accent,
                                    unfocusedBorderColor = colors.divider,
                                    focusedTextColor = colors.primaryText,
                                    unfocusedTextColor = colors.primaryText,
                                    focusedContainerColor = colors.secondarySurface,
                                    unfocusedContainerColor = colors.secondarySurface,
                                    focusedLabelColor = colors.accent,
                                    unfocusedLabelColor = colors.secondaryText,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_name_input"),
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "DEFAULT LOGGING UNIT",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.secondaryText,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    UnitSelectionTile(
                                        title = "KG",
                                        subtitle = "Kilograms (Default)",
                                        selected = selectedUnit == WeightUnit.KG,
                                        reducedMotion = reducedMotion,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedUnit = WeightUnit.KG
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("onboarding_unit_KG"),
                                    )
                                    UnitSelectionTile(
                                        title = "LBS",
                                        subtitle = "Pounds (Switch anytime)",
                                        selected = selectedUnit == WeightUnit.LB,
                                        reducedMotion = reducedMotion,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedUnit = WeightUnit.LB
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("onboarding_unit_LB"),
                                    )
                                }
                            }
                        }

                        1 -> {

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OnboardingPlanChoice.entries.forEach { choice ->
                                    val icon = when (choice) {
                                        OnboardingPlanChoice.SCRATCH -> Icons.Filled.Build
                                        OnboardingPlanChoice.SKIP -> Icons.Filled.Explore
                                        else -> Icons.Filled.FitnessCenter
                                    }
                                    PlanChoiceCard(
                                        title = choice.title,
                                        subtitle = choice.subtitle,
                                        badge = choice.badge,
                                        highlightBadge = choice.highlightBadge,
                                        icon = icon,
                                        selected = selectedChoice == choice,
                                        reducedMotion = reducedMotion,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedChoice = choice
                                        },
                                        modifier = Modifier.testTag("onboarding_choice_${choice.name}"),
                                    )
                                }
                            }

                            if (selectedChoice != OnboardingPlanChoice.SKIP) {
                                OutlinedTextField(
                                    value = customPlanName,
                                    onValueChange = { customPlanName = it.take(40) },
                                    label = { Text("PLAN NAME (OPTIONAL)") },
                                    placeholder = { Text(selectedChoice.title, color = colors.mutedText) },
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
                                        .testTag("onboarding_plan_name_input"),
                                )
                            }
                        }

                        else -> {

                            Surface(
                                color = colors.secondarySurface,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    SummaryRow("ATHLETE", nameInput.trim().ifBlank { initialDisplayName.ifBlank { "ATHLETE" } }.uppercase())
                                    EditorialDivider()
                                    SummaryRow("ACCOUNT", email.ifBlank { "LOCAL" })
                                    EditorialDivider()
                                    SummaryRow("DEFAULT WEIGHT UNIT", selectedUnit.label)
                                    EditorialDivider()
                                    SummaryRow(
                                        "STARTING SCHEDULE",
                                        if (selectedChoice == OnboardingPlanChoice.SKIP) {
                                            "CLEAN SLATE (NO PLAN YET)"
                                        } else {
                                            customPlanName.trim().ifBlank { selectedChoice.title }.uppercase()
                                        },
                                    )
                                }
                            }

                            // Clear "What Happens Next" beginner roadmap
                            Surface(
                                color = colors.elevatedSurface.copy(alpha = 0.80f),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, colors.divider),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_what_next_card"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "WHAT HAPPENS NEXT",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.accent,
                                    )
                                    NextRoadmapBullet(
                                        number = "1",
                                        text = if (selectedChoice == OnboardingPlanChoice.SKIP) {
                                            "Open Plans anytime to pick a 3, 4, or 5-day starter routine."
                                        } else {
                                            "Tap START WORKOUT on Home — today's exercises are already lined up."
                                        },
                                    )
                                    NextRoadmapBullet(
                                        number = "2",
                                        text = "Follow the live coach bar: log each set, let the rest timer guide you, then tap Next.",
                                    )
                                    NextRoadmapBullet(
                                        number = "3",
                                        text = "Check Progress to track strength PRs, body weight, and shareable summary cards.",
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Footer Navigation Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (step > 0) {
                    TrainingSecondaryButton(
                        text = "BACK",
                        leadingIcon = Icons.AutoMirrored.Filled.ArrowBack,
                        onClick = { step -= 1 },
                        modifier = Modifier
                            .weight(0.38f)
                            .testTag("onboarding_back_button"),
                    )
                }

                if (step < 2) {
                    TrainingPrimaryButton(
                        text = "CONTINUE",
                        trailingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                        onClick = { step += 1 },
                        modifier = Modifier
                            .weight(if (step > 0) 0.62f else 1f)
                            .testTag("onboarding_next_button"),
                    )
                } else {
                    TrainingPrimaryButton(
                        text = "ENTER TRAINING",
                        successText = "READY",
                        buttonState = finishState,
                        trailingIcon = Icons.Filled.Check,
                        onClick = {
                            if (finishState == ActionButtonState.LOADING) return@TrainingPrimaryButton
                            scope.launch {
                                finishState = ActionButtonState.LOADING
                                val template = when (selectedChoice) {
                                    OnboardingPlanChoice.ATHLETIC_5 -> TrainingRepository.PlanTemplate.ATHLETIC_5
                                    OnboardingPlanChoice.UPPER_LOWER_4 -> TrainingRepository.PlanTemplate.UPPER_LOWER_4
                                    OnboardingPlanChoice.FULL_BODY_3 -> TrainingRepository.PlanTemplate.FULL_BODY_3
                                    else -> null
                                }
                                repository.completeOnboarding(
                                    displayName = nameInput.ifBlank { initialDisplayName },
                                    preferredUnit = selectedUnit,
                                    selectedTemplate = template,
                                    buildFromScratch = selectedChoice == OnboardingPlanChoice.SCRATCH,
                                    customPlanName = customPlanName,
                                )
                                finishState = ActionButtonState.SUCCESS
                            }
                        },
                        modifier = Modifier
                            .weight(0.62f)
                            .testTag("onboarding_finish_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun UnitSelectionTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) colors.accentSubtle else colors.secondarySurface,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "unit_tile_bg_$title",
    )
    val border by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.divider,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "unit_tile_border_$title",
    )
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 82.dp)
            .pressableScale(interactionSource, pressedScale = 0.95f)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.5.dp, border, RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = if (selected) colors.accent else colors.primaryText,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText,
        )
    }
}

@Composable
private fun PlanChoiceCard(
    title: String,
    subtitle: String,
    badge: String,
    highlightBadge: Boolean,
    icon: ImageVector,
    selected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) colors.accentSubtle else colors.secondarySurface,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "plan_choice_bg_$title",
    )
    val border by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.divider,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "plan_choice_border_$title",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .pressableScale(interactionSource, pressedScale = 0.97f)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.5.dp, border, RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colors.accent else colors.secondaryText,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) colors.accent else colors.primaryText,
                    modifier = Modifier.weight(1f, fill = false),
                )
                EditorialStatusTag(
                    label = badge,
                    containerColor = if (highlightBadge) colors.accent.copy(alpha = 0.16f) else colors.elevatedSurface,
                    contentColor = if (highlightBadge) colors.accent else colors.secondaryText,
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "Selected",
                tint = colors.accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun NextRoadmapBullet(
    number: String,
    text: String,
) {
    val colors = TrainingTheme.colors
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Surface(
            color = colors.accentSubtle,
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
        ) {
            Text(
                text = number,
                style = TrainingMonoStyles.microCaption,
                color = colors.accent,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = colors.primaryText,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
) {
    val colors = TrainingTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = TrainingMonoStyles.microCaption,
            color = colors.secondaryText,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = colors.primaryText,
        )
    }
}
