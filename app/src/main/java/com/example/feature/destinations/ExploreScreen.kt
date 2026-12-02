package com.example.feature.destinations

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.AnatomicalExerciseAnimationCanvas
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.TrainingTactileIconButton
import com.example.core.designsystem.pressableScale
import com.example.data.local.ExerciseLoadType
import com.example.data.local.WeightUnit
import com.example.data.repository.TrainingRepository
import com.example.domain.model.EquipmentCategory
import com.example.domain.model.ExerciseDefinition
import com.example.domain.model.ExerciseDifficulty
import com.example.domain.model.ExerciseReferenceCatalog
import com.example.domain.model.MovementClassification
import com.example.domain.model.PresetMuscleGroup
import com.example.domain.model.PresetMuscleSubgroup
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * TRAINING 2.0 Visual Exercise Explorer.
 *
 * Distinct Visual-Discovery Art Direction:
 * - Strictly Anatomical Muscle Group classification (CHEST, BACK, SHOULDERS, ARMS, LEGS, CORE + user custom muscles)
 *   — NEVER treats Push, Pull, Legs, Upper, Lower, or Recovery as muscle groups.
 * - Dynamic 20-subgroup anatomical refinement strip.
 * - Equipment & Movement (Compound / Isolation) multi-axis filtering + typo-tolerant search.
 * - Asymmetric Featured Spotlight + 2-column animated visual cards powered by AnatomicalExerciseAnimationCanvas.
 * - Direct "+ CUSTOM" authoring persisted cleanly in Room without ever corrupting preset exercises.
 * - Supports pre-filtered day-assignment context when launched from Plans.
 */
@Composable
fun ExploreDestinationScreen(
    repository: TrainingRepository,
    initialTargetDayId: Long? = null,
    initialMuscleFilter: String? = null,
    onClearDayContext: () -> Unit = {},
    onOpenExerciseDetail: (exerciseId: String, targetDayId: Long?) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val rawData by repository.dashboardDataFlow.collectAsStateWithLifecycle(initialValue = null)

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedMuscleGroup by rememberSaveable { mutableStateOf("ALL") }
    var selectedSubgroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedEquipment by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedMovement by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateCustomDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(initialMuscleFilter) {
        if (!initialMuscleFilter.isNullOrBlank()) {
            selectedMuscleGroup = initialMuscleFilter.uppercase()
            selectedSubgroupId = null
        }
    }

    val customMuscles = rawData?.customMuscleGroups.orEmpty()
    val customExercises = rawData?.customExercises.orEmpty()
    val allExercises = remember(customExercises) {
        ExerciseReferenceCatalog.presetExercises + customExercises
    }

    val targetDay = remember(rawData?.activePlan, initialTargetDayId) {
        if (initialTargetDayId == null) null
        else rawData?.activePlan?.days?.firstOrNull { it.id == initialTargetDayId }
    }

    // Strict anatomical filter options: ALL + 6 preset major groups + user custom groups (NO Recovery!)
    val muscleFilterOptions = remember(customMuscles) {
        listOf("ALL") + PresetMuscleGroup.entries.map { it.name } + customMuscles.map { it.name.uppercase() }.distinct()
    }

    val activePresetGroup = remember(selectedMuscleGroup) {
        PresetMuscleGroup.entries.firstOrNull { it.name == selectedMuscleGroup }
    }
    val subgroupOptions = remember(activePresetGroup) {
        activePresetGroup?.let { ExerciseReferenceCatalog.subgroupsFor(it) }.orEmpty()
    }

    val filteredExercises = remember(
        allExercises,
        searchQuery,
        selectedMuscleGroup,
        selectedSubgroupId,
        selectedEquipment,
        selectedMovement,
    ) {
        val query = searchQuery.trim()
        allExercises.filter { ex ->
            val matchesMuscle = selectedMuscleGroup == "ALL" ||
                ex.primaryGroup.equals(selectedMuscleGroup, ignoreCase = true) ||
                ex.secondarySubgroups.any { it.parent.name.equals(selectedMuscleGroup, ignoreCase = true) }

            val matchesSubgroup = selectedSubgroupId == null ||
                ex.primarySubgroups.any { it.id == selectedSubgroupId } ||
                ex.secondarySubgroups.any { it.id == selectedSubgroupId }

            val matchesEquipment = selectedEquipment == null ||
                ex.equipment.name == selectedEquipment

            val matchesMovement = selectedMovement == null ||
                ex.movementType.name == selectedMovement

            val matchesQuery = query.isEmpty() || matchesFuzzyQuery(ex, query)

            matchesMuscle && matchesSubgroup && matchesEquipment && matchesMovement && matchesQuery
        }
    }

    val hasActiveFilters = searchQuery.isNotBlank() ||
        selectedMuscleGroup != "ALL" ||
        selectedSubgroupId != null ||
        selectedEquipment != null ||
        selectedMovement != null

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("explore_destination_screen"),
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("explore_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Editorial Header + Create Custom Exercise CTA
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ANATOMICAL EXERCISE LIBRARY",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "EXPLORE",
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.primaryText,
                        )
                    }

                    val createCustomInteraction = remember { MutableInteractionSource() }
                    val isCreateCustomPressed by createCustomInteraction.collectIsPressedAsState()
                    val createCustomBorder by animateColorAsState(
                        targetValue = if (isCreateCustomPressed) colors.accent else colors.accent.copy(alpha = 0.45f),
                        animationSpec = TrainingMotion.microTween(reducedMotion),
                        label = "explore_custom_border",
                    )

                    Surface(
                        color = colors.accentSubtle,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, createCustomBorder),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .pressableScale(createCustomInteraction, pressedScale = 0.92f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = createCustomInteraction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showCreateCustomDialog = true
                                },
                            )
                            .testTag("explore_create_custom_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Create custom exercise",
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "CUSTOM",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent,
                            )
                        }
                    }
                }
            }

            // Contextual Day Assignment Banner (when launched from Plans)
            if (targetDay != null) {
                item {
                    Surface(
                        color = colors.accentSubtle,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("explore_day_context_banner"),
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
                                    text = "ADDING TO ${targetDay.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Tap any exercise to inspect form or tap + for quick add.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.primaryText,
                                )
                            }
                            TrainingTactileIconButton(
                                icon = Icons.Filled.Close,
                                contentDescription = "Exit day assignment mode",
                                containerColor = colors.background.copy(alpha = 0.4f),
                                iconTint = colors.accent,
                                pressedTint = colors.primaryText,
                                onClick = {
                                    selectedMuscleGroup = "ALL"
                                    onClearDayContext()
                                },
                            )
                        }
                    }
                }
            }

            // Typo-tolerant Search Input
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search exercises, muscles, equipment...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedText,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search exercises",
                            tint = colors.secondaryText,
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.secondaryText,
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.divider,
                        focusedContainerColor = colors.secondarySurface,
                        unfocusedContainerColor = colors.secondarySurface,
                        focusedTextColor = colors.primaryText,
                        unfocusedTextColor = colors.primaryText,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_search_input"),
                )
            }

            // Anatomical Muscle Group Selector (6 Preset + Custom)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        muscleFilterOptions.forEach { group ->
                            val selected = selectedMuscleGroup == group
                            val chipInteraction = remember { MutableInteractionSource() }
                            val bgColor by animateColorAsState(
                                targetValue = if (selected) colors.accent else colors.secondarySurface,
                                animationSpec = TrainingMotion.microTween(reducedMotion),
                                label = "muscle_chip_bg_$group",
                            )
                            val borderColor by animateColorAsState(
                                targetValue = if (selected) colors.accent else colors.divider,
                                animationSpec = TrainingMotion.microTween(reducedMotion),
                                label = "muscle_chip_border_$group",
                            )
                            val labelColor by animateColorAsState(
                                targetValue = if (selected) colors.onAccent else colors.secondaryText,
                                animationSpec = TrainingMotion.microTween(reducedMotion),
                                label = "muscle_chip_text_$group",
                            )
                            Surface(
                                color = bgColor,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(width = 1.dp, color = borderColor),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .pressableScale(chipInteraction, pressedScale = 0.92f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(
                                        interactionSource = chipInteraction,
                                        indication = LocalIndication.current,
                                        role = Role.Tab,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedMuscleGroup = group
                                            selectedSubgroupId = null
                                        },
                                    )
                                    .testTag("explore_filter_$group"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = group,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = labelColor,
                                    )
                                }
                            }
                        }
                    }

                    // Dynamic Anatomical Subgroups Strip (20 preset anatomical regions)
                    if (subgroupOptions.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            subgroupOptions.forEach { subgroup ->
                                val selected = selectedSubgroupId == subgroup.id
                                val subInteraction = remember { MutableInteractionSource() }
                                val subBg by animateColorAsState(
                                    targetValue = if (selected) colors.accentSubtle else colors.elevatedSurface.copy(alpha = 0.65f),
                                    animationSpec = TrainingMotion.microTween(reducedMotion),
                                    label = "subgroup_bg_${subgroup.id}",
                                )
                                val subBorder by animateColorAsState(
                                    targetValue = if (selected) colors.accent else colors.divider,
                                    animationSpec = TrainingMotion.microTween(reducedMotion),
                                    label = "subgroup_border_${subgroup.id}",
                                )
                                val subText by animateColorAsState(
                                    targetValue = if (selected) colors.accent else colors.secondaryText,
                                    animationSpec = TrainingMotion.microTween(reducedMotion),
                                    label = "subgroup_text_${subgroup.id}",
                                )
                                Surface(
                                    color = subBg,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, subBorder),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .pressableScale(subInteraction, pressedScale = 0.92f)
                                        .clip(RoundedCornerShape(50))
                                        .clickable(
                                            interactionSource = subInteraction,
                                            indication = LocalIndication.current,
                                            role = Role.Tab,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedSubgroupId = if (selected) null else subgroup.id
                                            },
                                        )
                                        .testTag("explore_subgroup_${subgroup.id}"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = subgroup.displayName.uppercase(),
                                            style = TrainingMonoStyles.microCaption,
                                            color = subText,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Movement & Equipment Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MovementClassification.entries.forEach { move ->
                            val selected = selectedMovement == move.name
                            CompactFilterChip(
                                label = move.label,
                                selected = selected,
                                onClick = { selectedMovement = if (selected) null else move.name },
                                testTag = "explore_movement_${move.name}",
                            )
                        }
                        EquipmentCategory.entries.forEach { equip ->
                            val selected = selectedEquipment == equip.name
                            CompactFilterChip(
                                label = equip.label,
                                selected = selected,
                                onClick = { selectedEquipment = if (selected) null else equip.name },
                                testTag = "explore_equipment_${equip.name}",
                            )
                        }
                    }

                    // Results summary + Clear Filters
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val animatedCount = filteredExercises.count {
                            ExerciseReferenceCatalog.mediaStatusForExercise(it) == com.example.domain.model.ExerciseMediaStatus.ANIMATION_AVAILABLE
                        }
                        Text(
                            text = "${filteredExercises.size} EXERCISES · $animatedCount/${filteredExercises.size} ANIMATED DEMOS",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.mutedText,
                            modifier = Modifier.testTag("explore_media_coverage_label"),
                        )
                        if (hasActiveFilters) {
                            TextButton(
                                onClick = {
                                    searchQuery = ""
                                    selectedMuscleGroup = "ALL"
                                    selectedSubgroupId = null
                                    selectedEquipment = null
                                    selectedMovement = null
                                },
                                modifier = Modifier.testTag("explore_clear_filters_button"),
                            ) {
                                Text("RESET FILTERS", color = colors.accent, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Empty State
            if (filteredExercises.isEmpty()) {
                item {
                    Surface(
                        color = colors.secondarySurface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "NO MATCHING MOVEMENTS",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.primaryText,
                            )
                            Text(
                                text = "Try clearing filters or create a custom exercise for your routine.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.secondaryText,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TextButton(onClick = {
                                    searchQuery = ""
                                    selectedMuscleGroup = "ALL"
                                    selectedSubgroupId = null
                                    selectedEquipment = null
                                    selectedMovement = null
                                }) {
                                    Text("CLEAR FILTERS", color = colors.accent)
                                }
                                TextButton(onClick = { showCreateCustomDialog = true }) {
                                    Text("+ CREATE CUSTOM", color = colors.primaryText)
                                }
                            }
                        }
                    }
                }
            } else {
                // Featured Spotlight Card (Asymmetric Visual Discovery Hero)
                val spotlight = filteredExercises.first()
                item(key = "spotlight_${spotlight.id}") {
                    FeaturedExerciseVisualCard(
                        exercise = spotlight,
                        showQuickAdd = targetDay != null,
                        onOpenDetail = { onOpenExerciseDetail(spotlight.id, targetDay?.id) },
                        onQuickAdd = {
                            if (targetDay != null) {
                                scope.launch {
                                    repository.addPlannedExerciseToDay(
                                        workoutDayId = targetDay.id,
                                        name = spotlight.name,
                                        muscleGroup = spotlight.primaryGroup,
                                        targetSets = spotlight.defaultSets,
                                        targetReps = spotlight.defaultReps,
                                        loadType = spotlight.loadType,
                                        defaultWeight = spotlight.defaultWeightKg,
                                        weightUnit = rawData?.userProfile?.preferredUnit ?: WeightUnit.KG,
                                        restSeconds = spotlight.defaultRestSeconds,
                                        catalogExerciseId = spotlight.id,
                                    )
                                    snackbarHostState.showSnackbar("Added ${spotlight.name} to ${targetDay.title}")
                                }
                            }
                        },
                    )
                }

                // 2-Column Visual Animated Grid for remaining exercises
                val remaining = filteredExercises.drop(1)
                val rows = remaining.chunked(2)
                items(rows.size, key = { idx -> "row_${rows[idx].first().id}" }) { rowIndex ->
                    val pair = rows[rowIndex]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { ex ->
                            CompactExerciseVisualCard(
                                exercise = ex,
                                showQuickAdd = targetDay != null,
                                onOpenDetail = { onOpenExerciseDetail(ex.id, targetDay?.id) },
                                onQuickAdd = {
                                    if (targetDay != null) {
                                        scope.launch {
                                            repository.addPlannedExerciseToDay(
                                                workoutDayId = targetDay.id,
                                                name = ex.name,
                                                muscleGroup = ex.primaryGroup,
                                                targetSets = ex.defaultSets,
                                                targetReps = ex.defaultReps,
                                                loadType = ex.loadType,
                                                defaultWeight = ex.defaultWeightKg,
                                                weightUnit = rawData?.userProfile?.preferredUnit ?: WeightUnit.KG,
                                                restSeconds = ex.defaultRestSeconds,
                                                catalogExerciseId = ex.id,
                                            )
                                            snackbarHostState.showSnackbar("Added ${ex.name} to ${targetDay.title}")
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }

        if (showCreateCustomDialog) {
            CreateCustomExerciseDialog(
                availableMuscleGroups = PresetMuscleGroup.entries.map { it.name } +
                    customMuscles.map { it.name.uppercase() }.distinct(),
                preferredUnit = rawData?.userProfile?.preferredUnit ?: WeightUnit.KG,
                onDismiss = { showCreateCustomDialog = false },
                onCreate = { name, primaryGroup, equip, movement, difficulty, loadType, sets, reps, restSec, weightKg, notes ->
                    scope.launch {
                        repository.createCustomExercise(
                            name = name,
                            primaryGroup = primaryGroup,
                            secondaryGroups = emptyList(),
                            equipment = equip,
                            movementType = movement,
                            difficulty = difficulty,
                            loadType = loadType,
                            defaultSets = sets,
                            defaultReps = reps,
                            defaultRestSeconds = restSec,
                            defaultWeightKg = weightKg,
                            notes = notes,
                        )
                        showCreateCustomDialog = false
                        snackbarHostState.showSnackbar("Created custom exercise: $name")
                    }
                },
            )
        }
    }
}

@Composable
private fun CompactFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (selected) colors.accentSubtle else colors.secondarySurface,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "compact_chip_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.divider,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "compact_chip_border",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.secondaryText,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "compact_chip_text",
    )

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .pressableScale(interactionSource, pressedScale = 0.92f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(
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
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
            Text(
                text = label,
                style = TrainingMonoStyles.microCaption,
                color = textColor,
            )
        }
    }
}

@Composable
private fun FeaturedExerciseVisualCard(
    exercise: ExerciseDefinition,
    showQuickAdd: Boolean,
    onOpenDetail: () -> Unit,
    onQuickAdd: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val cardInteraction = remember { MutableInteractionSource() }
    val isPressed by cardInteraction.collectIsPressedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (isPressed) colors.accent.copy(alpha = 0.65f) else colors.divider,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "featured_card_border",
    )

    Surface(
        color = colors.secondarySurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .pressableScale(cardInteraction, pressedScale = 0.975f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = cardInteraction,
                indication = LocalIndication.current,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenDetail()
                },
            )
            .testTag("explore_item_${exercise.id}"),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp),
            ) {
                AnatomicalExerciseAnimationCanvas(
                    pose = exercise.animationPose,
                    exerciseName = exercise.name,
                    isPlaying = true,
                    showPhaseLabel = true,
                    modifier = Modifier.fillMaxSize(),
                )
                EditorialStatusTag(
                    label = if (exercise.isCustom) "CUSTOM · ${exercise.primaryGroup}" else exercise.primaryGroup,
                    containerColor = colors.background.copy(alpha = 0.82f),
                    contentColor = colors.accent,
                    borderColor = colors.accent.copy(alpha = 0.35f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                )
                if (showQuickAdd) {
                    val addInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .pressableScale(addInteraction, pressedScale = 0.86f)
                            .clip(CircleShape)
                            .background(colors.accent)
                            .clickable(
                                interactionSource = addInteraction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onQuickAdd()
                                },
                            )
                            .testTag("explore_quick_add_${exercise.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Quick add ${exercise.name}",
                            tint = colors.onAccent,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val targetLabel = if (exercise.primarySubgroups.isNotEmpty()) {
                    exercise.primarySubgroups.joinToString(" · ") { it.displayName }
                } else {
                    exercise.primaryGroup
                }
                Text(
                    text = "$targetLabel  ·  ${exercise.equipment.label}  ·  ${exercise.movementType.label}",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CompactExerciseVisualCard(
    exercise: ExerciseDefinition,
    showQuickAdd: Boolean,
    onOpenDetail: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current
    val cardInteraction = remember { MutableInteractionSource() }
    val isPressed by cardInteraction.collectIsPressedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (isPressed) colors.accent.copy(alpha = 0.65f) else colors.divider,
        animationSpec = TrainingMotion.microTween(reducedMotion),
        label = "compact_card_border",
    )

    Surface(
        color = colors.secondarySurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .pressableScale(cardInteraction, pressedScale = 0.965f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = cardInteraction,
                indication = LocalIndication.current,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenDetail()
                },
            )
            .testTag("explore_item_${exercise.id}"),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
            ) {
                AnatomicalExerciseAnimationCanvas(
                    pose = exercise.animationPose,
                    exerciseName = exercise.name,
                    isPlaying = true,
                    showPhaseLabel = false,
                    modifier = Modifier.fillMaxSize(),
                )
                if (exercise.isCustom) {
                    EditorialStatusTag(
                        label = "CUSTOM",
                        containerColor = colors.background.copy(alpha = 0.84f),
                        contentColor = colors.accent,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    )
                }
                if (showQuickAdd) {
                    val addInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .pressableScale(addInteraction, pressedScale = 0.86f)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = addInteraction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onQuickAdd()
                                },
                            )
                            .testTag("explore_quick_add_${exercise.id}"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.accent),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Quick add ${exercise.name}",
                                tint = colors.onAccent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.primaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${exercise.primaryGroup} · ${exercise.equipment.label}",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${exercise.movementType.label} · ${exercise.defaultSets}×${exercise.defaultReps}",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.mutedText,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CreateCustomExerciseDialog(
    availableMuscleGroups: List<String>,
    preferredUnit: WeightUnit,
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        primaryGroup: String,
        equipment: EquipmentCategory,
        movement: MovementClassification,
        difficulty: ExerciseDifficulty,
        loadType: ExerciseLoadType,
        sets: Int,
        reps: Int,
        restSeconds: Int,
        weightKg: Double?,
        notes: String,
    ) -> Unit,
) {
    val colors = TrainingTheme.colors
    var name by remember { mutableStateOf("") }
    var primaryGroup by remember { mutableStateOf(availableMuscleGroups.firstOrNull() ?: PresetMuscleGroup.CHEST.name) }
    var equipment by remember { mutableStateOf(EquipmentCategory.DUMBBELL) }
    var movement by remember { mutableStateOf(MovementClassification.COMPOUND) }
    var difficulty by remember { mutableStateOf(ExerciseDifficulty.INTERMEDIATE) }
    var loadType by remember { mutableStateOf(ExerciseLoadType.EXTERNAL_WEIGHT) }
    var setsText by remember { mutableStateOf("3") }
    var repsText by remember { mutableStateOf("10") }
    var restText by remember { mutableStateOf("90") }
    var weightText by remember { mutableStateOf("20") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.secondarySurface,
        title = {
            Text(
                text = "CREATE CUSTOM EXERCISE",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.primaryText,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Exercise Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_exercise_name_input"),
                )

                Text(
                    text = "PRIMARY ANATOMICAL MUSCLE",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    availableMuscleGroups.forEach { mg ->
                        CompactFilterChip(
                            label = mg,
                            selected = primaryGroup == mg,
                            onClick = { primaryGroup = mg },
                            testTag = "custom_ex_muscle_$mg",
                        )
                    }
                }

                Text(
                    text = "EQUIPMENT & MOVEMENT",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EquipmentCategory.entries.forEach { eq ->
                        CompactFilterChip(
                            label = eq.label,
                            selected = equipment == eq,
                            onClick = {
                                equipment = eq
                                loadType = if (eq == EquipmentCategory.BODYWEIGHT) {
                                    ExerciseLoadType.BODYWEIGHT
                                } else {
                                    ExerciseLoadType.EXTERNAL_WEIGHT
                                }
                            },
                            testTag = "custom_ex_equip_${eq.name}",
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MovementClassification.entries.forEach { mv ->
                        CompactFilterChip(
                            label = mv.label,
                            selected = movement == mv,
                            onClick = { movement = mv },
                            testTag = "custom_ex_move_${mv.name}",
                        )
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
                        label = { Text("Rest(s)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }

                if (loadType == ExerciseLoadType.EXTERNAL_WEIGHT) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("Default Weight (${preferredUnit.label})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Setup / Form Cue (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val rawWeight = weightText.toDoubleOrNull()
                    val weightKg = if (rawWeight != null && preferredUnit == WeightUnit.LB) rawWeight / 2.20462 else rawWeight
                    onCreate(
                        name.trim(),
                        primaryGroup,
                        equipment,
                        movement,
                        difficulty,
                        loadType,
                        setsText.toIntOrNull()?.coerceIn(1, 12) ?: 3,
                        repsText.toIntOrNull()?.coerceIn(1, 100) ?: 10,
                        restText.toIntOrNull()?.coerceIn(15, 600) ?: 90,
                        weightKg,
                        notes,
                    )
                },
                modifier = Modifier.testTag("confirm_create_custom_exercise_button"),
            ) {
                Text("CREATE", color = if (name.trim().isNotEmpty()) colors.accent else colors.mutedText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = colors.secondaryText)
            }
        },
    )
}

/**
 * Typo-tolerant matching across exercise name, primary/secondary anatomical muscles,
 * equipment, and movement classification.
 */
internal fun matchesFuzzyQuery(exercise: ExerciseDefinition, query: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    val searchableFields = buildList {
        add(exercise.name.lowercase())
        add(exercise.primaryGroup.lowercase())
        add(exercise.equipment.label.lowercase())
        add(exercise.movementType.label.lowercase())
        exercise.primarySubgroups.forEach { add(it.displayName.lowercase()) }
        exercise.secondarySubgroups.forEach { add(it.displayName.lowercase()) }
    }
    // Direct substring hit
    if (searchableFields.any { it.contains(q) }) return true

    // Token-level typo tolerance (Levenshtein distance <= 1 for short words, <= 2 for >= 5 chars)
    val queryTokens = q.split(" ").filter { it.length >= 3 }
    if (queryTokens.isEmpty()) return false
    val candidateWords = searchableFields
        .flatMap { it.split(" ", "-", "_") }
        .filter { it.length >= 3 }

    return queryTokens.all { qt ->
        val maxDist = if (qt.length >= 5) 2 else 1
        candidateWords.any { word ->
            word.startsWith(qt) || levenshteinDistance(qt, word) <= maxDist
        }
    }
}

private fun levenshteinDistance(a: String, b: String): Int {
    if (abs(a.length - b.length) > 2) return 3
    val dp = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        var prev = dp[0]
        dp[0] = i
        for (j in 1..b.length) {
            val temp = dp[j]
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + cost)
            prev = temp
        }
    }
    return dp[b.length]
}
