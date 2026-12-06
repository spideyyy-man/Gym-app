package com.example.feature.destinations

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.pressableScale
import com.example.data.local.SetType
import com.example.data.local.WeightUnit
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Triggers a crisp double-pulse haptic burst and optional audio chime when the rest timer finishes.
 * Fully wrapped in runCatching so it degrades cleanly on emulators, muted devices, or JVM tests.
 */
fun triggerRestCompleteAlert(
    context: Context,
    playSound: Boolean,
) {
    runCatching {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator != null && vibrator.hasVibrator()) {
            val timings = longArrayOf(0L, 140L, 90L, 210L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amplitudes = intArrayOf(0, 210, 0, 255)
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
        }
    }

    if (playSound) {
        CoroutineScope(Dispatchers.Default).launch {
            runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 84)
                try {
                    tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 320)
                    delay(420L)
                } finally {
                    tone.release()
                }
            }
        }
    }
}

data class PlateLoadResult(
    val barWeight: Double,
    val platesPerSide: List<Double>,
    val achievedTotal: Double,
    val remainderPerSide: Double,
) {
    fun compactPerSideLabel(unit: WeightUnit): String {
        if (platesPerSide.isEmpty()) return "BAR ONLY (${formatWeightTrimmed(barWeight)} ${unit.label})"
        val grouped = platesPerSide.groupingBy { it }.eachCount()
        val parts = grouped.entries.map { (plate, count) ->
            val pText = formatWeightTrimmed(plate)
            if (count > 1) "${count}×$pText" else pText
        }
        return "${parts.joinToString(" + ")} ${unit.label}/SIDE"
    }
}

fun defaultBarWeightFor(unit: WeightUnit): Double =
    if (unit == WeightUnit.KG) 20.0 else 45.0

fun standardPlatesFor(unit: WeightUnit): List<Double> =
    if (unit == WeightUnit.KG) {
        listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
    } else {
        listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5)
    }

fun computePlatesPerSide(
    totalWeight: Double,
    unit: WeightUnit,
    barWeight: Double = defaultBarWeightFor(unit),
): PlateLoadResult {
    val available = standardPlatesFor(unit)
    if (totalWeight <= barWeight) {
        return PlateLoadResult(
            barWeight = barWeight,
            platesPerSide = emptyList(),
            achievedTotal = barWeight,
            remainderPerSide = 0.0,
        )
    }
    var remainingPerSide = (totalWeight - barWeight) / 2.0
    val chosen = mutableListOf<Double>()
    for (plate in available) {
        while (remainingPerSide + 0.001 >= plate) {
            chosen += plate
            remainingPerSide -= plate
        }
    }
    val achieved = barWeight + chosen.sum() * 2.0
    return PlateLoadResult(
        barWeight = barWeight,
        platesPerSide = chosen,
        achievedTotal = (achieved * 100.0).roundToInt() / 100.0,
        remainderPerSide = if (abs(remainingPerSide) < 0.01) 0.0 else remainingPerSide,
    )
}

/**
 * Interactive IPF-style Barbell Plate Calculator modal with live Canvas barbell sleeve visual.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BarbellPlateCalculatorDialog(
    initialWeight: Double,
    unit: WeightUnit,
    onApplyWeight: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    val barOptions = if (unit == WeightUnit.KG) listOf(20.0, 15.0, 10.0) else listOf(45.0, 35.0, 25.0)
    var barWeight by remember(unit) { mutableDoubleStateOf(defaultBarWeightFor(unit)) }
    var platesPerSide by remember(initialWeight, unit) {
        mutableStateOf(computePlatesPerSide(initialWeight, unit, defaultBarWeightFor(unit)).platesPerSide)
    }

    val totalWeight = barWeight + platesPerSide.sum() * 2.0
    val availablePlates = remember(unit) { standardPlatesFor(unit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        modifier = Modifier.testTag("barbell_plate_calculator_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.FitnessCenter,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = "PLATE CALCULATOR",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.primaryText,
                    )
                    Text(
                        text = "TAP PLATES TO LOAD EACH SIDE",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.secondaryText,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Live total & per-side readout
                Surface(
                    color = colors.secondarySurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column {
                                Text(
                                    text = "TOTAL BAR LOAD",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.mutedText,
                                )
                                Text(
                                    text = "${formatWeightTrimmed(totalWeight)} ${unit.label}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = colors.accent,
                                    modifier = Modifier.testTag("plate_calc_total_label"),
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "PER SIDE",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.mutedText,
                                )
                                Text(
                                    text = "${formatWeightTrimmed(platesPerSide.sum())} ${unit.label}",
                                    style = TrainingMonoStyles.telemetryLarge,
                                    color = colors.primaryText,
                                )
                            }
                        }

                        // Visual Olympic Barbell Sleeve Canvas
                        BarbellSleeveCanvas(
                            platesPerSide = platesPerSide,
                            unit = unit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp),
                        )

                        Text(
                            text = PlateLoadResult(
                                barWeight = barWeight,
                                platesPerSide = platesPerSide,
                                achievedTotal = totalWeight,
                                remainderPerSide = 0.0,
                            ).compactPerSideLabel(unit),
                            style = TrainingMonoStyles.microCaption,
                            color = colors.secondaryText,
                        )
                    }
                }

                // Bar weight selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "BARBELL",
                        style = TrainingMonoStyles.microCaption,
                        color = colors.mutedText,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        barOptions.forEach { option ->
                            val selected = abs(barWeight - option) < 0.01
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 52.dp, minHeight = 34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) colors.accent else colors.secondarySurface)
                                    .border(
                                        1.dp,
                                        if (selected) colors.accent else colors.divider,
                                        RoundedCornerShape(8.dp),
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        barWeight = option
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "${formatWeightTrimmed(option)} ${unit.label}",
                                    style = TrainingMonoStyles.microCaption,
                                    color = if (selected) colors.onAccent else colors.secondaryText,
                                )
                            }
                        }
                    }
                }

                // Quick add plate chips
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    availablePlates.forEach { plate ->
                        val plateColor = plateVisualColor(plate, unit)
                        Surface(
                            color = colors.secondarySurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, plateColor.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 62.dp, minHeight = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    platesPerSide = (platesPerSide + plate).sortedDescending()
                                }
                                .testTag("plate_add_${formatWeightTrimmed(plate)}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(plateColor),
                                )
                                Text(
                                    text = "+${formatWeightTrimmed(plate)}",
                                    style = TrainingMonoStyles.telemetrySmall,
                                    color = colors.primaryText,
                                )
                            }
                        }
                    }
                }

                // Undo last plate & Clear controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = colors.secondarySurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = platesPerSide.isNotEmpty()) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (platesPerSide.isNotEmpty()) {
                                    platesPerSide = platesPerSide.dropLast(1)
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Backspace,
                                contentDescription = "Remove last plate",
                                tint = if (platesPerSide.isNotEmpty()) colors.secondaryText else colors.mutedText,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "REMOVE LAST",
                                style = TrainingMonoStyles.microCaption,
                                color = if (platesPerSide.isNotEmpty()) colors.secondaryText else colors.mutedText,
                            )
                        }
                    }
                    Surface(
                        color = colors.secondarySurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = platesPerSide.isNotEmpty()) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                platesPerSide = emptyList()
                            },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "CLEAR",
                                style = TrainingMonoStyles.microCaption,
                                color = if (platesPerSide.isNotEmpty()) colors.warning else colors.mutedText,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onApplyWeight(totalWeight)
                },
                modifier = Modifier.testTag("plate_calc_apply_button"),
            ) {
                Text(
                    text = "USE ${formatWeightTrimmed(totalWeight)} ${unit.label}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accent,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CLOSE", color = colors.secondaryText)
            }
        },
    )
}

@Composable
private fun BarbellSleeveCanvas(
    platesPerSide: List<Double>,
    unit: WeightUnit,
    modifier: Modifier = Modifier,
) {
    val shaftColor = Color(0xFF7A8089)
    val sleeveColor = Color(0xFF9EA5B0)
    val collarColor = Color(0xFFBDC4CF)

    Canvas(modifier = modifier) {
        val centerY = size.height / 2f
        val barThickness = 8.dp.toPx()
        val sleeveThickness = 11.dp.toPx()
        val collarX = size.width * 0.24f

        // Main bar shaft (left)
        drawRoundRect(
            color = shaftColor,
            topLeft = Offset(0f, centerY - barThickness / 2f),
            size = Size(collarX, barThickness),
            cornerRadius = CornerRadius(3.dp.toPx()),
        )

        // Loading sleeve (right)
        drawRoundRect(
            color = sleeveColor,
            topLeft = Offset(collarX, centerY - sleeveThickness / 2f),
            size = Size(size.width - collarX - 6.dp.toPx(), sleeveThickness),
            cornerRadius = CornerRadius(3.dp.toPx()),
        )

        // Collar flange
        val collarWidth = 7.dp.toPx()
        val collarHeight = 22.dp.toPx()
        drawRoundRect(
            color = collarColor,
            topLeft = Offset(collarX - collarWidth / 2f, centerY - collarHeight / 2f),
            size = Size(collarWidth, collarHeight),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )

        // Draw stacked plates along right sleeve
        var cursorX = collarX + collarWidth * 0.7f
        val maxSleeveEnd = size.width - 10.dp.toPx()
        val gapPx = 2.dp.toPx()

        platesPerSide.forEach { plate ->
            val heightFraction = plateHeightFraction(plate, unit)
            val plateHeight = (size.height * heightFraction).coerceIn(20.dp.toPx(), size.height - 4.dp.toPx())
            val plateWidth = plateWidthDp(plate, unit).dp.toPx()
            if (cursorX + plateWidth > maxSleeveEnd) return@forEach

            val plateColor = plateVisualColor(plate, unit)
            drawRoundRect(
                color = plateColor,
                topLeft = Offset(cursorX, centerY - plateHeight / 2f),
                size = Size(plateWidth, plateHeight),
                cornerRadius = CornerRadius(3.dp.toPx()),
            )
            // Subtle specular highlight stripe along plate edge
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(cursorX + 1.5.dp.toPx(), centerY - plateHeight / 2f + 3.dp.toPx()),
                size = Size(1.5.dp.toPx(), (plateHeight - 6.dp.toPx()).coerceAtLeast(4f)),
                cornerRadius = CornerRadius(1.dp.toPx()),
            )
            cursorX += plateWidth + gapPx
        }
    }
}

private fun plateVisualColor(plate: Double, unit: WeightUnit): Color =
    if (unit == WeightUnit.KG) {
        when {
            plate >= 25.0 -> Color(0xFFD94A4A) // IPF Red
            plate >= 20.0 -> Color(0xFF3A7BD5) // IPF Blue
            plate >= 15.0 -> Color(0xFFD9A62E) // IPF Yellow
            plate >= 10.0 -> Color(0xFF3E9C66) // IPF Green
            plate >= 5.0 -> Color(0xFFD6DBE2)  // White
            else -> Color(0xFF8B939E)          // Steel fractional
        }
    } else {
        when {
            plate >= 45.0 -> Color(0xFF3A7BD5)
            plate >= 35.0 -> Color(0xFFD9A62E)
            plate >= 25.0 -> Color(0xFF3E9C66)
            plate >= 10.0 -> Color(0xFFD6DBE2)
            else -> Color(0xFF8B939E)
        }
    }

private fun plateHeightFraction(plate: Double, unit: WeightUnit): Float =
    if (unit == WeightUnit.KG) {
        when {
            plate >= 20.0 -> 0.94f
            plate >= 15.0 -> 0.84f
            plate >= 10.0 -> 0.72f
            plate >= 5.0 -> 0.56f
            plate >= 2.5 -> 0.46f
            else -> 0.38f
        }
    } else {
        when {
            plate >= 45.0 -> 0.94f
            plate >= 35.0 -> 0.84f
            plate >= 25.0 -> 0.72f
            plate >= 10.0 -> 0.56f
            else -> 0.44f
        }
    }

private fun plateWidthDp(plate: Double, unit: WeightUnit): Float =
    if (unit == WeightUnit.KG) {
        when {
            plate >= 25.0 -> 12f
            plate >= 20.0 -> 11f
            plate >= 15.0 -> 10f
            plate >= 10.0 -> 9f
            else -> 7f
        }
    } else {
        when {
            plate >= 45.0 -> 12f
            plate >= 35.0 -> 10.5f
            plate >= 25.0 -> 9.5f
            else -> 7.5f
        }
    }

/**
 * Sleek horizontal selector for SetType (Working / Warm-up / Top Set / Drop Set).
 */
@Composable
fun SetTypeSelectorRow(
    selected: SetType,
    onSelect: (SetType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SetType.entries.forEach { type ->
            val isSelected = selected == type
            val interaction = remember { MutableInteractionSource() }
            val activeAccent = setTypeAccentColor(type)
            val bg by animateColorAsState(
                targetValue = if (isSelected) activeAccent.copy(alpha = 0.18f) else colors.elevatedSurface,
                animationSpec = TrainingMotion.microTween(reducedMotion),
                label = "set_type_bg_${type.name}",
            )
            val border by animateColorAsState(
                targetValue = if (isSelected) activeAccent else colors.divider,
                animationSpec = TrainingMotion.microTween(reducedMotion),
                label = "set_type_border_${type.name}",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .defaultMinSize(minHeight = 32.dp)
                    .pressableScale(interaction, pressedScale = 0.90f, pressDepthDp = 1.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(8.dp))
                    .clickable(
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(type)
                        },
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("set_type_chip_${type.name.lowercase()}"),
            ) {
                Text(
                    text = type.label,
                    style = TrainingMonoStyles.microCaption,
                    color = if (isSelected) activeAccent else colors.secondaryText,
                )
            }
        }
    }
}

/**
 * Optional compact RPE effort selector (`—`, `7`, `7.5`, `8`, `8.5`, `9`, `9.5`, `10`).
 */
@Composable
fun RpeQuickSelectorRow(
    selectedRpe: Double?,
    onSelect: (Double?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val haptic = LocalHapticFeedback.current
    val options: List<Double?> = listOf(null, 7.0, 7.5, 8.0, 8.5, 9.0, 9.5, 10.0)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "RPE",
            style = TrainingMonoStyles.microCaption,
            color = colors.mutedText,
            modifier = Modifier.padding(end = 3.dp),
        )
        options.forEach { value ->
            val isSelected = selectedRpe == value
            val label = value?.let { formatWeightTrimmed(it) } ?: "OFF"
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .defaultMinSize(minWidth = 36.dp, minHeight = 28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (isSelected) colors.accentSubtle else colors.elevatedSurface)
                    .border(
                        1.dp,
                        if (isSelected) colors.accent else colors.divider,
                        RoundedCornerShape(7.dp),
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(value)
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = label,
                    style = TrainingMonoStyles.microCaption,
                    color = if (isSelected) colors.accent else colors.secondaryText,
                )
            }
        }
    }
}

@Composable
fun setTypeAccentColor(type: SetType): Color {
    val colors = TrainingTheme.colors
    return when (type) {
        SetType.WORKING -> colors.primaryText
        SetType.WARMUP -> colors.secondaryText
        SetType.TOP_SET -> colors.accent
        SetType.DROP_SET -> colors.warning
    }
}

@Composable
fun SetTypeBadge(
    setType: SetType,
    modifier: Modifier = Modifier,
) {
    if (setType == SetType.WORKING) return
    val tint = setTypeAccentColor(setType)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(0.8.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = setType.shortTag,
            style = TrainingMonoStyles.microCaption,
            color = tint,
        )
    }
}

@Composable
fun RpeBadge(
    rpe: Double,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val tint = if (rpe >= 9.5) colors.warning else colors.secondaryText
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(colors.elevatedSurface)
            .border(0.8.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = "RPE ${formatWeightTrimmed(rpe)}",
            style = TrainingMonoStyles.microCaption,
            color = tint,
        )
    }
}
