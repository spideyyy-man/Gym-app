package com.example.feature.destinations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.designsystem.AnatomicalExerciseAnimationCanvas
import com.example.core.designsystem.EditorialDivider
import com.example.core.designsystem.TrainingPrimaryButton
import com.example.data.local.ExerciseLoadType
import com.example.domain.model.CustomMuscleGroup
import com.example.domain.model.EquipmentCategory
import com.example.domain.model.ExerciseDefinition
import com.example.domain.model.ExerciseDifficulty
import com.example.domain.model.ExerciseReferenceCatalog
import com.example.domain.model.MovementClassification
import com.example.domain.model.PresetMuscleGroup
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme

private const val FILTER_ALL = "ALL"

/**
 * Full-featured visual exercise picker for mid-workout ADD and SWAP flows:
 * - Instant search by exercise name, muscle, or equipment
 * - Full anatomical muscle group & subdivision filter bar (CHEST, BACK, SHOULDERS, ARMS, LEGS, CORE, BICEPS, TRICEPS, etc.)
 * - Stickman anatomical figure preview on every single exercise card
 * - Smooth scrollable LazyColumn across the entire catalogue (never truncated to 6 items)
 * - Multi-select for ADD mode + instant 1-tap swap for REPLACE mode + quick custom exercise creation
 */
@Composable
internal fun MidWorkoutExercisePickerDialog(
    title: String,
    subtitle: String,
    exercises: List<ExerciseDefinition>,
    customMuscleGroups: List<CustomMuscleGroup> = emptyList(),
    preferredMuscleGroup: String? = null,
    preferredAlternativeIds: List<String> = emptyList(),
    excludeExerciseName: String? = null,
    allowMultiSelect: Boolean = false,
    onDismiss: () -> Unit,
    onSelect: (ExerciseDefinition) -> Unit = {},
    onSelectMultiple: (List<ExerciseDefinition>) -> Unit = {},
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current

    var query by remember { mutableStateOf("") }
    // In SWAP mode default to same muscle so direct alternatives appear first; in ADD mode default to ALL so every muscle is 1 tap away.
    var selectedMuscleFilter by remember(preferredMuscleGroup, allowMultiSelect) {
        mutableStateOf(
            if (!allowMultiSelect && !preferredMuscleGroup.isNullOrBlank()) {
                preferredMuscleGroup.trim().uppercase()
            } else {
                FILTER_ALL
            },
        )
    }
    var selectedIds by remember { mutableStateOf<List<String>>(emptyList()) }

    val muscleChips = remember(customMuscleGroups, preferredMuscleGroup) {
        val (major, subdivisions) = anatomicalMuscleOptions(customMuscleGroups)
        val preferred = preferredMuscleGroup?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        buildList {
            add(FILTER_ALL)
            if (preferred != null) add(preferred)
            addAll(major)
            addAll(subdivisions)
        }.distinct()
    }

    val preferredAltSet = remember(preferredAlternativeIds) { preferredAlternativeIds.toSet() }

    val filteredExercises = remember(
        exercises,
        query,
        selectedMuscleFilter,
        preferredMuscleGroup,
        preferredAltSet,
        excludeExerciseName,
    ) {
        val base = exercises.filterNot { ex ->
            !excludeExerciseName.isNullOrBlank() && ex.name.equals(excludeExerciseName, ignoreCase = true)
        }
        val muscleFiltered = if (selectedMuscleFilter == FILTER_ALL) {
            base
        } else {
            val matched = base.filter { ex ->
                (selectedMuscleFilter.equals(preferredMuscleGroup, ignoreCase = true) && ex.id in preferredAltSet) ||
                    matchesAnatomicalFilter(ex, selectedMuscleFilter)
            }
            matched.ifEmpty { base }
        }
        val queryFiltered = if (query.isBlank()) {
            muscleFiltered
        } else {
            // If searching within a muscle filter yields results, show those; otherwise search across all lifts so user never hits a dead end
            val inMuscle = muscleFiltered.filter { matchesFuzzyQuery(it, query) }
            if (inMuscle.isNotEmpty()) inMuscle else base.filter { matchesFuzzyQuery(it, query) }
        }
        queryFiltered.sortedWith(
            compareByDescending<ExerciseDefinition> { it.id in preferredAltSet }
                .thenByDescending { !preferredMuscleGroup.isNullOrBlank() && it.primaryGroup.equals(preferredMuscleGroup, ignoreCase = true) }
                .thenBy { it.name },
        )
    }

    val exerciseById = remember(exercises) { exercises.associateBy { it.id } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            color = colors.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("mid_workout_picker_dialog"),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize(),
                ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = if (allowMultiSelect) "VISUAL EXERCISE PICKER" else "DIRECT SWAP PICKER",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("mid_workout_picker_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close exercise picker",
                            tint = colors.secondaryText,
                        )
                    }
                }

                // Search Bar
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            text = "Search any exercise, muscle, or equipment...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedText,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.secondaryText,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.divider,
                        focusedContainerColor = colors.secondarySurface,
                        unfocusedContainerColor = colors.secondarySurface,
                        focusedTextColor = colors.primaryText,
                        unfocusedTextColor = colors.primaryText,
                        cursorColor = colors.accent,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("mid_workout_picker_search"),
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Anatomical Muscle Group Filter Strip (always visible!)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mid_workout_muscle_filter_row"),
                ) {
                    items(muscleChips, key = { it }) { chip ->
                        val isSelected = selectedMuscleFilter.equals(chip, ignoreCase = true)
                        val isSameMuscleChip = !preferredMuscleGroup.isNullOrBlank() &&
                            chip.equals(preferredMuscleGroup, ignoreCase = true)
                        val chipTag = when {
                            chip == FILTER_ALL -> "mid_workout_filter_all"
                            isSameMuscleChip -> "mid_workout_filter_same_muscle"
                            else -> "mid_workout_filter_${chip.lowercase().replace(' ', '_')}"
                        }
                        Surface(
                            color = if (isSelected) colors.accent else colors.secondarySurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) colors.accent else colors.divider,
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedMuscleFilter = chip
                                }
                                .testTag(chipTag),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = if (chip == FILTER_ALL) "ALL LIFTS" else chip,
                                    style = TrainingMonoStyles.microCaption,
                                    color = if (isSelected) colors.onAccent else colors.primaryText,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (allowMultiSelect) {
                            "${filteredExercises.size} EXERCISES  ·  ${selectedIds.size} SELECTED"
                        } else {
                            "${filteredExercises.size} EXERCISES  ·  TAP TO SWAP"
                        },
                        style = TrainingMonoStyles.microCaption,
                        color = if (selectedIds.isNotEmpty()) colors.accent else colors.mutedText,
                    )
                    if (selectedMuscleFilter != FILTER_ALL) {
                        Text(
                            text = "SHOW ALL",
                            style = TrainingMonoStyles.microCaption,
                            color = colors.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { selectedMuscleFilter = FILTER_ALL }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                EditorialDivider()

                // Scrollable Stickman Exercise List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("mid_workout_picker_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filteredExercises, key = { it.id }) { ex ->
                        val isDirectSwap = !allowMultiSelect && ex.id in preferredAltSet
                        val isChecked = ex.id in selectedIds
                        Surface(
                            color = when {
                                isChecked -> colors.accentSubtle
                                isDirectSwap -> colors.accentSubtle.copy(alpha = 0.65f)
                                else -> colors.secondarySurface
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (isChecked) 1.5.dp else 1.dp,
                                color = when {
                                    isChecked -> colors.accent
                                    isDirectSwap -> colors.accent.copy(alpha = 0.55f)
                                    else -> colors.divider
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 68.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (allowMultiSelect) {
                                        selectedIds = if (isChecked) {
                                            selectedIds - ex.id
                                        } else {
                                            selectedIds + ex.id
                                        }
                                    } else {
                                        onSelect(ex)
                                    }
                                }
                                .testTag("mid_workout_pick_${ex.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                // Proportional landscape stickman preview
                                Box(
                                    modifier = Modifier
                                        .width(88.dp)
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (isChecked) 1.5.dp else 1.dp,
                                            color = if (isChecked) colors.accent else colors.divider,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .testTag("mid_workout_stickman_${ex.id}"),
                                ) {
                                    AnatomicalExerciseAnimationCanvas(
                                        pose = ex.animationPose,
                                        exerciseName = ex.name,
                                        isPlaying = false,
                                        showPhaseLabel = false,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = ex.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = buildString {
                                            if (isDirectSwap) append("DIRECT SWAP · ")
                                            append("${ex.primaryGroup} · ${ex.equipment.label}")
                                        },
                                        style = TrainingMonoStyles.microCaption,
                                        color = if (isChecked || isDirectSwap) colors.accent else colors.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${ex.defaultSets} SETS × ${ex.defaultReps} REPS · ${ex.defaultRestSeconds}S REST",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.mutedText,
                                        maxLines = 1,
                                    )
                                }

                                if (allowMultiSelect) {
                                    if (isChecked) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Selected ${ex.name}",
                                            tint = colors.accent,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    } else {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(colors.elevatedSurface)
                                                .border(1.dp, colors.divider, RoundedCornerShape(8.dp)),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Add,
                                                contentDescription = "Select ${ex.name}",
                                                tint = colors.secondaryText,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "SWAP",
                                        style = TrainingMonoStyles.microCaption,
                                        color = colors.accent,
                                    )
                                }
                            }
                        }
                    }

                    // Custom exercise quick-create card when user types a lift not in the preset list
                    val trimmedQuery = query.trim()
                    if (trimmedQuery.length >= 2) {
                        val exactMatchExists = filteredExercises.any {
                            it.name.equals(trimmedQuery, ignoreCase = true)
                        }
                        if (!exactMatchExists) {
                            item(key = "create_custom_from_query") {
                                val resolvedMuscle = if (selectedMuscleFilter != FILTER_ALL) {
                                    selectedMuscleFilter
                                } else {
                                    preferredMuscleGroup?.uppercase() ?: PresetMuscleGroup.CORE.name
                                }
                                Surface(
                                    color = colors.accentSubtle,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 56.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            val customDef = ExerciseDefinition(
                                                id = "custom_live_${System.currentTimeMillis()}",
                                                name = trimmedQuery,
                                                primaryGroup = resolvedMuscle,
                                                primarySubgroups = emptyList(),
                                                secondarySubgroups = emptyList(),
                                                equipment = EquipmentCategory.DUMBBELL,
                                                difficulty = ExerciseDifficulty.INTERMEDIATE,
                                                movementType = MovementClassification.COMPOUND,
                                                loadType = ExerciseLoadType.EXTERNAL_WEIGHT,
                                                defaultSets = 3,
                                                defaultReps = 10,
                                                recommendedRepRange = "8–12 reps",
                                                defaultRestSeconds = 90,
                                                defaultWeightKg = 20.0,
                                                startingPosition = "",
                                                executionSteps = emptyList(),
                                                commonMistakes = emptyList(),
                                                breathingGuidance = "",
                                                alternativeIds = emptyList(),
                                                animationPose = ExerciseReferenceCatalog.defaultPoseForMuscle(resolvedMuscle),
                                            )
                                            if (allowMultiSelect) {
                                                onSelectMultiple(listOf(customDef))
                                            } else {
                                                onSelect(customDef)
                                            }
                                        }
                                        .testTag("mid_workout_add_custom_query"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "ADD \"$trimmedQuery\"",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.primaryText,
                                            )
                                            Text(
                                                text = "CUSTOM EXERCISE · $resolvedMuscle · 3×10",
                                                style = TrainingMonoStyles.microCaption,
                                                color = colors.accent,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                EditorialDivider()

                // Sticky Bottom Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(
                            text = "CANCEL",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.secondaryText,
                        )
                    }
                    if (allowMultiSelect) {
                        Spacer(modifier = Modifier.width(8.dp))
                        TrainingPrimaryButton(
                            text = when (selectedIds.size) {
                                0 -> "SELECT EXERCISE"
                                1 -> "ADD 1 EXERCISE"
                                else -> "ADD ${selectedIds.size} EXERCISES"
                            },
                            trailingIcon = Icons.Filled.Check,
                            enabled = selectedIds.isNotEmpty(),
                            onClick = {
                                val chosen = selectedIds.mapNotNull { exerciseById[it] }
                                if (chosen.isNotEmpty()) {
                                    onSelectMultiple(chosen)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mid_workout_confirm_add_button"),
                        )
                    }
                }
            }
            }
        }
    }
}
