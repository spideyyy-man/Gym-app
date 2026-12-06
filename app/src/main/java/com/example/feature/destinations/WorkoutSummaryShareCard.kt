package com.example.feature.destinations

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.designsystem.EditorialStatusTag
import com.example.core.designsystem.TrainingPrimaryButton
import com.example.core.designsystem.TrainingSecondaryButton
import com.example.data.local.ExerciseLoadType
import com.example.data.local.SetType
import com.example.data.local.WeightUnit
import com.example.domain.model.WorkoutSessionRecord
import com.example.domain.usecase.ProgressiveOverloadAndHistoryCalculators
import com.example.feature.home.components.formatDurationCompact
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.roundToInt

private data class ShareTopLift(
    val exerciseName: String,
    val bestSetDisplay: String,
    val setsCount: Int,
    val isPr: Boolean,
)

private data class ShareCardMetrics(
    val totalVolumeFormatted: String,
    val totalSets: Int,
    val exercisesDone: String,
    val durationFormatted: String,
    val prCount: Int,
    val topLifts: List<ShareTopLift>,
)

private fun computeShareCardMetrics(
    session: WorkoutSessionRecord,
    unit: WeightUnit,
): ShareCardMetrics {
    var totalVolume = 0.0
    val topLifts = mutableListOf<ShareTopLift>()

    session.exerciseSnapshots
        .filter { !it.isSkipped && it.completedSets.isNotEmpty() }
        .forEach { snap ->
            snap.completedSets.forEach { set ->
                if (set.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && set.weight != null) {
                    val converted = ProgressiveOverloadAndHistoryCalculators.convertWeight(
                        weight = set.weight,
                        from = set.weightUnit,
                        to = unit,
                    )
                    totalVolume += converted * set.reps
                }
            }
            val workingSets = snap.completedSets.filter { it.setType != SetType.WARMUP }
                .ifEmpty { snap.completedSets }
            val bestSet = workingSets.maxByOrNull { set ->
                val w = set.weight?.let {
                    ProgressiveOverloadAndHistoryCalculators.convertWeight(it, set.weightUnit, unit)
                } ?: 0.0
                if (w > 0.0) w * (1.0 + set.reps / 30.0) else set.reps.toDouble()
            } ?: workingSets.last()

            val bestDisplay = if (bestSet.loadType == ExerciseLoadType.EXTERNAL_WEIGHT && bestSet.weight != null) {
                val w = ProgressiveOverloadAndHistoryCalculators.convertWeight(bestSet.weight, bestSet.weightUnit, unit)
                "${formatWeightTrimmed(w)} ${unit.label} × ${bestSet.reps}"
            } else {
                "BW × ${bestSet.reps}"
            }
            topLifts += ShareTopLift(
                exerciseName = snap.exerciseName,
                bestSetDisplay = bestDisplay,
                setsCount = snap.completedSets.size,
                isPr = snap.completedSets.any { it.isPersonalRecord },
            )
        }

    val volumeFormatted = when {
        totalVolume <= 0.0 -> "BW"
        totalVolume >= 1000.0 -> "${String.format(Locale.US, "%.1f", totalVolume / 1000.0)}K ${unit.label}"
        else -> "${totalVolume.roundToInt()} ${unit.label}"
    }
    val durationFormatted = session.durationSeconds?.takeIf { it > 0L }?.let { formatDurationCompact(it) } ?: "—"

    return ShareCardMetrics(
        totalVolumeFormatted = volumeFormatted,
        totalSets = session.totalCompletedSets,
        exercisesDone = "${session.completedExercisesCount}/${session.totalPlannedExercises}",
        durationFormatted = durationFormatted,
        prCount = session.personalRecordCount,
        topLifts = topLifts.take(4),
    )
}

/**
 * Interactive preview modal for the shareable editorial Workout Summary Card.
 * Renders a crisp 1080×1350 PNG into app cache and shares via FileProvider (zero storage permissions).
 */
@Composable
fun WorkoutSummaryShareDialog(
    session: WorkoutSessionRecord,
    athleteName: String,
    preferredUnit: WeightUnit,
    onDismiss: () -> Unit,
) {
    val colors = TrainingTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val metrics = remember(session, preferredUnit) {
        computeShareCardMetrics(session, preferredUnit)
    }
    var copiedFeedback by remember { mutableStateOf(false) }
    var shareError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevatedSurface,
        modifier = Modifier.testTag("workout_share_summary_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "SHARE WORKOUT CARD",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.primaryText,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Live Editorial Summary Card Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF171A15),
                                    Color(0xFF0E1012),
                                    Color(0xFF090A0C),
                                ),
                            ),
                        )
                        .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .testTag("workout_share_preview_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Top hairline accent + Masthead
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.accent),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "TRAINING",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Black,
                                color = colors.accent,
                            )
                            Text(
                                text = session.scheduledDate.fullEditorialDate().uppercase(),
                                style = TrainingMonoStyles.microCaption,
                                color = colors.secondaryText,
                            )
                        }

                        // Session Title + PR Badge
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = session.title.uppercase(),
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.primaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (metrics.prCount > 0) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.EmojiEvents,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    EditorialStatusTag(
                                        label = "${metrics.prCount} PERSONAL RECORD${if (metrics.prCount == 1) "" else "S"}",
                                        containerColor = colors.accentSubtle,
                                        contentColor = colors.accent,
                                    )
                                }
                            }
                        }

                        // 4-KPI Grid (2x2)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SharePreviewStatBox(
                                label = "VOLUME",
                                value = metrics.totalVolumeFormatted,
                                highlight = true,
                                modifier = Modifier.weight(1f),
                            )
                            SharePreviewStatBox(
                                label = "SETS",
                                value = metrics.totalSets.toString(),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SharePreviewStatBox(
                                label = "EXERCISES",
                                value = metrics.exercisesDone,
                                modifier = Modifier.weight(1f),
                            )
                            SharePreviewStatBox(
                                label = "DURATION",
                                value = metrics.durationFormatted,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        // Top Lifts Highlight
                        if (metrics.topLifts.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF141619))
                                    .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "TOP LIFTS",
                                    style = TrainingMonoStyles.microCaption,
                                    color = colors.mutedText,
                                )
                                metrics.topLifts.forEach { lift ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = lift.exerciseName.uppercase(),
                                            style = TrainingMonoStyles.microCaption,
                                            color = colors.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = lift.bestSetDisplay + if (lift.isPr) " ★" else "",
                                            style = TrainingMonoStyles.telemetrySmall,
                                            color = if (lift.isPr) colors.accent else colors.secondaryText,
                                        )
                                    }
                                }
                            }
                        }

                        // Athlete Signature Footer
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = athleteName.ifBlank { "ATHLETE" }.uppercase(),
                                style = TrainingMonoStyles.microCaption,
                                color = colors.secondaryText,
                            )
                            Text(
                                text = "LOGGED WITH TRAINING",
                                style = TrainingMonoStyles.microCaption,
                                color = colors.mutedText,
                            )
                        }
                    }
                }

                if (shareError != null) {
                    Text(
                        text = shareError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.warning,
                    )
                }

                TrainingPrimaryButton(
                    text = "SHARE IMAGE CARD",
                    trailingIcon = Icons.Filled.Share,
                    onClick = {
                        shareError = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                exportWorkoutSummaryPng(
                                    context = context,
                                    session = session,
                                    athleteName = athleteName,
                                    metrics = metrics,
                                )
                            }
                            result.onSuccess { uri ->
                                runCatching {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            formatWorkoutSummaryText(session, athleteName, metrics),
                                        )
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Share Workout Summary"),
                                    )
                                }.onFailure { err ->
                                    shareError = err.message ?: "Unable to launch share sheet."
                                }
                            }.onFailure { err ->
                                shareError = err.message ?: "Unable to render summary image."
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("session_share_image_button"),
                )

                TrainingSecondaryButton(
                    text = if (copiedFeedback) "SUMMARY COPIED" else "COPY TEXT SUMMARY",
                    leadingIcon = if (copiedFeedback) Icons.Filled.Check else Icons.Filled.ContentCopy,
                    onClick = {
                        clipboard.setText(
                            AnnotatedString(formatWorkoutSummaryText(session, athleteName, metrics)),
                        )
                        copiedFeedback = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("session_copy_summary_button"),
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CLOSE", color = colors.secondaryText)
            }
        },
    )
}

@Composable
private fun SharePreviewStatBox(
    label: String,
    value: String,
    highlight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    Surface(
        color = Color(0xFF141619),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.divider),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = TrainingMonoStyles.microCaption,
                color = colors.mutedText,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = if (highlight) colors.accent else colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatWorkoutSummaryText(
    session: WorkoutSessionRecord,
    athleteName: String,
    metrics: ShareCardMetrics,
): String = buildString {
    appendLine("TRAINING · ${session.title.uppercase()}")
    appendLine(session.scheduledDate.fullEditorialDate().uppercase())
    appendLine("Volume: ${metrics.totalVolumeFormatted} | Sets: ${metrics.totalSets} | Exercises: ${metrics.exercisesDone} | Time: ${metrics.durationFormatted}")
    if (metrics.prCount > 0) {
        appendLine("Personal Records: ${metrics.prCount}")
    }
    if (metrics.topLifts.isNotEmpty()) {
        appendLine()
        appendLine("Top Lifts:")
        metrics.topLifts.forEach { lift ->
            val prSuffix = if (lift.isPr) " (PR)" else ""
            appendLine("- ${lift.exerciseName}: ${lift.bestSetDisplay}$prSuffix")
        }
    }
    appendLine()
    append("— ${athleteName.ifBlank { "ATHLETE" }.uppercase()}")
}

private fun exportWorkoutSummaryPng(
    context: Context,
    session: WorkoutSessionRecord,
    athleteName: String,
    metrics: ShareCardMetrics,
): Result<android.net.Uri> = runCatching {
    val bitmap = renderWorkoutSummaryBitmap(
        session = session,
        athleteName = athleteName,
        metrics = metrics,
    )
    try {
        val dir = File(context.cacheDir, "shared_summaries").apply { mkdirs() }
        val file = File(dir, "training_summary_${session.id}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } finally {
        bitmap.recycle()
    }
}

/**
 * Draws a crisp 1080×1350 editorial dark-athletic workout summary poster onto an Android Bitmap.
 */
private fun renderWorkoutSummaryBitmap(
    session: WorkoutSessionRecord,
    athleteName: String,
    metrics: ShareCardMetrics,
): Bitmap {
    val width = 1080
    val height = 1350
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val accentColor = 0xFFD9FF3E.toInt()
    val primaryText = 0xFFF3F5F7.toInt()
    val secondaryText = 0xFFA2AAB5.toInt()
    val mutedText = 0xFF6B737E.toInt()
    val cardFill = 0xFF14171B.toInt()
    val cardStroke = 0xFF282E36.toInt()

    // Base dark architectural obsidian vertical gradient
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            0f,
            0f,
            height.toFloat(),
            intArrayOf(0xFF151912.toInt(), 0xFF0C0E10.toInt(), 0xFF070809.toInt()),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

    // Top-right warm studio key glow
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            width * 0.85f,
            height * 0.14f,
            560f,
            intArrayOf(0x28D9FF3E, 0x00000000),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glowPaint)

    val margin = 76f

    // Top accent bar
    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
    canvas.drawRoundRect(RectF(margin, 72f, width - margin, 82f), 5f, 5f, accentPaint)

    // Header row: Brand wordmark + Date
    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        textSize = 36f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        letterSpacing = 0.16f
    }
    val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = secondaryText
        textSize = 26f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        textAlign = Paint.Align.RIGHT
    }
    canvas.drawText("TRAINING", margin, 146f, brandPaint)
    canvas.drawText(session.scheduledDate.fullEditorialDate().uppercase(), width - margin, 144f, datePaint)

    // Session Title
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = primaryText
        textSize = 72f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val titleText = session.title.uppercase().take(26)
    canvas.drawText(titleText, margin, 256f, titlePaint)

    // Muscle groups / PR subtitle
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (metrics.prCount > 0) accentColor else secondaryText
        textSize = 28f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val subtitleLine = buildString {
        if (session.muscleGroups.isNotEmpty()) {
            append(session.muscleGroups.take(3).joinToString(" · ").uppercase())
        }
        if (metrics.prCount > 0) {
            if (isNotEmpty()) append("   ·   ")
            append("${metrics.prCount} PR")
        }
    }.ifBlank { "COMPLETED SESSION" }
    canvas.drawText(subtitleLine, margin, 308f, subPaint)

    // 2x2 KPI Cards
    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardFill }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = cardStroke
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    val kpiLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedText
        textSize = 24f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val kpiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = primaryText
        textSize = 56f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val kpiAccentValuePaint = Paint(kpiValuePaint).apply { color = accentColor }

    val gap = 28f
    val tileW = (width - margin * 2f - gap) / 2f
    val tileH = 170f
    val gridTop = 368f
    val kpis = listOf(
        Triple("VOLUME", metrics.totalVolumeFormatted, true),
        Triple("SETS LOGGED", metrics.totalSets.toString(), false),
        Triple("EXERCISES", metrics.exercisesDone, false),
        Triple("DURATION", metrics.durationFormatted, false),
    )
    kpis.forEachIndexed { idx, (label, value, highlight) ->
        val col = idx % 2
        val row = idx / 2
        val left = margin + col * (tileW + gap)
        val top = gridTop + row * (tileH + gap)
        val rect = RectF(left, top, left + tileW, top + tileH)
        canvas.drawRoundRect(rect, 28f, 28f, cardPaint)
        canvas.drawRoundRect(rect, 28f, 28f, strokePaint)
        canvas.drawText(label, left + 32f, top + 58f, kpiLabelPaint)
        canvas.drawText(value, left + 32f, top + 128f, if (highlight) kpiAccentValuePaint else kpiValuePaint)
    }

    // Top Lifts Table Card
    val liftsTop = gridTop + (tileH + gap) * 2f + 22f
    val liftsBottom = 1170f
    val liftsRect = RectF(margin, liftsTop, width - margin, liftsBottom)
    canvas.drawRoundRect(liftsRect, 30f, 30f, cardPaint)
    canvas.drawRoundRect(liftsRect, 30f, 30f, strokePaint)

    canvas.drawText("TOP LIFTS", margin + 36f, liftsTop + 62f, kpiLabelPaint)

    val liftNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = primaryText
        textSize = 32f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val liftValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = secondaryText
        textSize = 30f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }
    val liftPrValuePaint = Paint(liftValuePaint).apply { color = accentColor }
    val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = cardStroke
        strokeWidth = 2f
    }

    var rowY = liftsTop + 132f
    metrics.topLifts.forEachIndexed { idx, lift ->
        if (idx > 0) {
            canvas.drawLine(margin + 36f, rowY - 46f, width - margin - 36f, rowY - 46f, dividerPaint)
        }
        canvas.drawText(lift.exerciseName.uppercase().take(24), margin + 36f, rowY, liftNamePaint)
        val valStr = lift.bestSetDisplay + if (lift.isPr) " ★" else ""
        canvas.drawText(valStr, width - margin - 36f, rowY, if (lift.isPr) liftPrValuePaint else liftValuePaint)
        rowY += 86f
    }

    // Footer Signature
    val footerLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = secondaryText
        textSize = 26f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val footerRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedText
        textSize = 24f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        textAlign = Paint.Align.RIGHT
    }
    canvas.drawText(athleteName.ifBlank { "ATHLETE" }.uppercase(), margin, height - 76f, footerLeftPaint)
    canvas.drawText("LOGGED WITH TRAINING", width - margin, height - 76f, footerRightPaint)

    return bitmap
}
