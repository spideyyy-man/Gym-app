package com.example.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.domain.model.ExerciseAnimationPose
import com.example.domain.model.PresetMuscleSubgroup
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Consistent Illustrated Anatomical Fitness Figure Animation Engine.
 *
 * - Renders a uniform athletic illustrated human figure performing accurate looping
 *   biomechanical movement cycles with matching equipment (barbell, bench, dumbbells,
 *   pull-up bar, cable stack, kettlebell, dip bars, mat) on a dark editorial stage.
 * - Highlights active primary muscle zone with restrained luminous acid-lime accents.
 * - Respects reduced-motion settings and pause control by freezing cleanly at peak instructional pose.
 * - Zero network dependency, 60fps memory-safe Canvas rendering, 100% original commercial-safe artwork.
 */
@Composable
fun AnatomicalExerciseAnimationCanvas(
    pose: ExerciseAnimationPose,
    exerciseName: String,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    showPhaseLabel: Boolean = false,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion
    val animate = isPlaying && !reducedMotion

    val rawPhase = if (animate) {
        val transition = rememberInfiniteTransition(label = "exercise_loop_${pose.name}")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "exercise_cycle",
        )
        value
    } else {
        0.5f // Clean instructional mid/peak pose when paused or reduced-motion active
    }

    // Smooth biomechanical ease-in-out curve [0..1..0]
    val t = ((1f - cos(rawPhase * 2f * PI.toFloat())) / 2f).coerceIn(0f, 1f)
    val phaseText = when {
        pose == ExerciseAnimationPose.PLANK_HOLD -> "ISOMETRIC HOLD"
        !animate -> "STATIC FORM VIEW"
        rawPhase < 0.5f -> "CONCENTRIC"
        else -> "ECCENTRIC"
    }

    Box(
        modifier = modifier
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        colors.elevatedSurface.copy(alpha = 0.9f),
                        colors.secondarySurface,
                        colors.background,
                    ),
                ),
            )
            .semantics {
                contentDescription = "Animated illustration of $exerciseName"
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val unit = minOf(w, h) * 0.01f

            // Subtle architectural studio floor grid line
            drawLine(
                color = colors.divider.copy(alpha = 0.65f),
                start = Offset(w * 0.1f, h * 0.85f),
                end = Offset(w * 0.9f, h * 0.85f),
                strokeWidth = 1.5f * unit.coerceAtLeast(1f),
            )

            // Soft spotlight radial halo behind figure
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.accent.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(cx, h * 0.48f),
                    radius = minOf(w, h) * 0.44f,
                ),
                radius = minOf(w, h) * 0.44f,
                center = Offset(cx, h * 0.48f),
            )

            val figureColor = colors.primaryText.copy(alpha = 0.92f)
            val limbSecondary = colors.primaryText.copy(alpha = 0.62f)
            val accent = colors.accent
            val equipColor = Color(0xFF9EA296)
            val benchColor = Color(0xFF353930)

            when (pose) {
                ExerciseAnimationPose.BENCH_PRESS -> drawBenchPress(w, h, unit, t, figureColor, accent, equipColor, benchColor)
                ExerciseAnimationPose.INCLINE_PRESS -> drawInclinePress(w, h, unit, t, figureColor, accent, equipColor, benchColor)
                ExerciseAnimationPose.DIP -> drawDip(w, h, unit, t, figureColor, accent, equipColor)
                ExerciseAnimationPose.PULL_UP -> drawPullUp(w, h, unit, t, figureColor, accent, equipColor)
                ExerciseAnimationPose.LAT_PULLDOWN -> drawLatPulldown(w, h, unit, t, figureColor, accent, equipColor, benchColor)
                ExerciseAnimationPose.BENT_OVER_ROW -> drawBentOverRow(w, h, unit, t, figureColor, limbSecondary, accent, equipColor)
                ExerciseAnimationPose.BACK_EXTENSION -> drawBackExtension(w, h, unit, t, figureColor, accent, benchColor)
                ExerciseAnimationPose.OVERHEAD_PRESS -> drawOverheadPress(w, h, unit, t, figureColor, accent, equipColor)
                ExerciseAnimationPose.LATERAL_RAISE -> drawLateralRaise(w, h, unit, t, figureColor, accent, equipColor)
                ExerciseAnimationPose.FACE_PULL -> drawFacePull(w, h, unit, t, figureColor, accent, equipColor)
                ExerciseAnimationPose.BICEP_CURL -> drawBicepCurl(w, h, unit, t, figureColor, limbSecondary, accent, equipColor)
                ExerciseAnimationPose.TRICEP_EXTENSION -> drawTricepExtension(w, h, unit, t, figureColor, accent, equipColor)
                ExerciseAnimationPose.WRIST_CURL -> drawWristCurl(w, h, unit, t, figureColor, accent, equipColor, benchColor)
                ExerciseAnimationPose.SQUAT -> drawSquat(w, h, unit, t, figureColor, limbSecondary, accent, equipColor)
                ExerciseAnimationPose.ROMANIAN_DEADLIFT -> drawRdl(w, h, unit, t, figureColor, limbSecondary, accent, equipColor)
                ExerciseAnimationPose.SPLIT_SQUAT -> drawSplitSquat(w, h, unit, t, figureColor, limbSecondary, accent, equipColor, benchColor)
                ExerciseAnimationPose.HIP_THRUST -> drawHipThrust(w, h, unit, t, figureColor, accent, equipColor, benchColor)
                ExerciseAnimationPose.CALF_RAISE -> drawCalfRaise(w, h, unit, t, figureColor, accent, equipColor, benchColor)
                ExerciseAnimationPose.HANGING_LEG_RAISE -> drawHangingLegRaise(w, h, unit, t, figureColor, accent, equipColor)
                ExerciseAnimationPose.CABLE_WOODCHOP -> drawCableWoodchop(w, h, unit, t, figureColor, accent, equipColor)
                ExerciseAnimationPose.PALLOF_PRESS -> drawPallofPress(w, h, unit, t, figureColor, accent, equipColor)
                ExerciseAnimationPose.KETTLEBELL_SWING -> drawKettlebellSwing(w, h, unit, t, figureColor, limbSecondary, accent, equipColor)
                ExerciseAnimationPose.PLANK_HOLD -> drawPlankHold(w, h, unit, t, figureColor, accent)
            }
        }

        if (showPhaseLabel) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.glassSurface)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = phaseText,
                    style = TrainingMonoStyles.microCaption,
                    color = colors.accent,
                )
            }
        }
    }
}

// --- Shared Anatomical Figure Drawing Primitives ---

private fun DrawScope.limb(a: Offset, b: Offset, width: Float, color: Color) {
    drawLine(
        color = color,
        start = a,
        end = b,
        strokeWidth = width.coerceAtLeast(3.0f),
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.muscleGlow(center: Offset, radius: Float, accent: Color) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.55f), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

private fun DrawScope.headNode(center: Offset, r: Float, color: Color) {
    drawCircle(color = color, radius = r.coerceAtLeast(4.2f), center = center)
}

private fun DrawScope.barbellSide(center: Offset, radius: Float, equipColor: Color, accent: Color) {
    drawCircle(color = equipColor, radius = radius, center = center)
    drawCircle(color = Color(0xFF1A1C18), radius = radius * 0.42f, center = center)
    drawCircle(color = accent, radius = radius * 0.18f, center = center)
}

private fun DrawScope.barbellFront(left: Offset, right: Offset, plateH: Float, unit: Float, equipColor: Color, accent: Color) {
    drawLine(color = equipColor, start = left, end = right, strokeWidth = 2.6f * unit, cap = StrokeCap.Round)
    val inset = (right.x - left.x) * 0.09f
    val pW = 3.2f * unit
    // Outer & inner plates
    drawRoundRect(
        color = equipColor,
        topLeft = Offset(left.x + inset, left.y - plateH / 2f),
        size = Size(pW, plateH),
        cornerRadius = CornerRadius(2f * unit),
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.85f),
        topLeft = Offset(left.x + inset + pW + 1.5f * unit, left.y - plateH * 0.36f),
        size = Size(pW * 0.75f, plateH * 0.72f),
        cornerRadius = CornerRadius(1.5f * unit),
    )
    drawRoundRect(
        color = equipColor,
        topLeft = Offset(right.x - inset - pW, right.y - plateH / 2f),
        size = Size(pW, plateH),
        cornerRadius = CornerRadius(2f * unit),
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.85f),
        topLeft = Offset(right.x - inset - pW * 1.75f - 1.5f * unit, right.y - plateH * 0.36f),
        size = Size(pW * 0.75f, plateH * 0.72f),
        cornerRadius = CornerRadius(1.5f * unit),
    )
}

private fun DrawScope.dumbbell(center: Offset, unit: Float, equipColor: Color, accent: Color) {
    drawRoundRect(
        color = equipColor,
        topLeft = Offset(center.x - 5.2f * unit, center.y - 2.6f * unit),
        size = Size(10.4f * unit, 5.2f * unit),
        cornerRadius = CornerRadius(2f * unit),
    )
    drawCircle(color = accent, radius = 1.1f * unit, center = center)
}

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

// --- Specific Biomechanical Movement Cycles ---

private fun DrawScope.drawBenchPress(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color, bench: Color) {
    val benchY = h * 0.67f
    // Bench pad & legs
    drawRoundRect(bench, Offset(w * 0.24f, benchY), Size(w * 0.44f, 4.5f * u), CornerRadius(2f * u))
    limb(Offset(w * 0.30f, benchY + 4f * u), Offset(w * 0.30f, h * 0.85f), 3.5f * u, bench)
    limb(Offset(w * 0.62f, benchY + 4f * u), Offset(w * 0.62f, h * 0.85f), 3.5f * u, bench)

    // Supine athlete body
    val head = Offset(w * 0.27f, benchY - 4.5f * u)
    val shoulder = Offset(w * 0.37f, benchY - 3.5f * u)
    val hip = Offset(w * 0.61f, benchY - 3f * u)
    val knee = Offset(w * 0.73f, benchY + 1f * u)
    val foot = Offset(w * 0.76f, h * 0.84f)

    muscleGlow(Offset(w * 0.41f, benchY - 6f * u), 12f * u, accent)
    headNode(head, 5.2f * u, fig)
    limb(shoulder, hip, 8.5f * u, fig)
    limb(hip, knee, 6.2f * u, fig)
    limb(knee, foot, 5.2f * u, fig)

    // Pressing barbell vertically from sternum to full lockout
    val barY = lerpF(benchY - 12f * u, benchY - 37f * u, t)
    val barX = lerpF(w * 0.43f, w * 0.39f, t)
    val elbow = Offset(lerpF(w * 0.44f, w * 0.38f, t), lerpF(benchY + 2f * u, benchY - 21f * u, t))
    limb(shoulder, elbow, 5f * u, fig)
    limb(elbow, Offset(barX, barY), 4.6f * u, accent)
    barbellSide(Offset(barX, barY), 7.5f * u, equip, accent)
}

private fun DrawScope.drawInclinePress(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color, bench: Color) {
    val seat = Offset(w * 0.56f, h * 0.71f)
    val backTop = Offset(w * 0.30f, h * 0.46f)
    limb(backTop, seat, 5f * u, bench)
    limb(seat, Offset(w * 0.68f, h * 0.71f), 5f * u, bench)
    limb(Offset(w * 0.38f, h * 0.56f), Offset(w * 0.38f, h * 0.85f), 3.5f * u, bench)
    limb(Offset(w * 0.60f, h * 0.71f), Offset(w * 0.60f, h * 0.85f), 3.5f * u, bench)

    val head = Offset(w * 0.34f, h * 0.40f)
    val shoulder = Offset(w * 0.41f, h * 0.49f)
    val hip = Offset(w * 0.57f, h * 0.66f)
    val knee = Offset(w * 0.71f, h * 0.69f)
    val foot = Offset(w * 0.74f, h * 0.84f)

    muscleGlow(Offset(w * 0.45f, h * 0.49f), 11f * u, accent)
    headNode(head, 5f * u, fig)
    limb(shoulder, hip, 8f * u, fig)
    limb(hip, knee, 6f * u, fig)
    limb(knee, foot, 5f * u, fig)

    val hand = Offset(lerpF(w * 0.49f, w * 0.44f, t), lerpF(h * 0.46f, h * 0.21f, t))
    val elbow = Offset(lerpF(w * 0.51f, w * 0.43f, t), lerpF(h * 0.59f, h * 0.35f, t))
    limb(shoulder, elbow, 4.8f * u, fig)
    limb(elbow, hand, 4.4f * u, accent)
    dumbbell(hand, u, equip, accent)
}

private fun DrawScope.drawDip(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color) {
    // Parallel dip bars
    limb(Offset(w * 0.34f, h * 0.50f), Offset(w * 0.66f, h * 0.50f), 3.2f * u, equip)
    limb(Offset(w * 0.36f, h * 0.50f), Offset(w * 0.36f, h * 0.85f), 3f * u, equip)
    limb(Offset(w * 0.64f, h * 0.50f), Offset(w * 0.64f, h * 0.85f), 3f * u, equip)

    val drop = lerpF(15f * u, 0f, t)
    val shoulder = Offset(w * 0.54f, h * 0.33f + drop)
    val head = Offset(w * 0.59f, h * 0.24f + drop)
    val hip = Offset(w * 0.45f, h * 0.54f + drop)
    val knee = Offset(w * 0.46f, h * 0.70f + drop * 0.6f)
    val foot = Offset(w * 0.37f, h * 0.74f + drop * 0.5f)
    val hand = Offset(w * 0.50f, h * 0.50f)
    val elbow = Offset(lerpF(w * 0.40f, w * 0.49f, t), lerpF(h * 0.41f + drop * 0.5f, h * 0.41f, t))

    muscleGlow(Offset(w * 0.53f, h * 0.38f + drop), 11f * u, accent)
    headNode(head, 4.8f * u, fig)
    limb(shoulder, hip, 8f * u, fig)
    limb(hip, knee, 5.8f * u, fig)
    limb(knee, foot, 5f * u, fig)
    limb(shoulder, elbow, 4.8f * u, fig)
    limb(elbow, hand, 4.5f * u, accent)
}

private fun DrawScope.drawPullUp(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color) {
    val barY = h * 0.16f
    limb(Offset(w * 0.20f, barY), Offset(w * 0.80f, barY), 3.2f * u, equip)

    val lift = lerpF(0f, 18f * u, t)
    val cx = w * 0.50f
    val headY = h * 0.39f - lift
    val shoulderY = h * 0.47f - lift
    val hipY = h * 0.66f - lift

    muscleGlow(Offset(cx, shoulderY + 6f * u), 14f * u, accent)
    headNode(Offset(cx, headY), 5f * u, fig)
    // Tapered athletic torso
    limb(Offset(cx, shoulderY), Offset(cx, hipY), 10f * u, fig)
    // Legs
    limb(Offset(cx - 3.5f * u, hipY), Offset(cx - 4f * u, hipY + 18f * u), 5f * u, fig)
    limb(Offset(cx + 3.5f * u, hipY), Offset(cx + 4f * u, hipY + 18f * u), 5f * u, fig)

    // Arms pulling elbows down
    val lHand = Offset(cx - 17f * u, barY)
    val rHand = Offset(cx + 17f * u, barY)
    val lElbow = Offset(cx - lerpF(15f * u, 21f * u, t), lerpF(h * 0.31f, shoulderY + 4f * u, t))
    val rElbow = Offset(cx + lerpF(15f * u, 21f * u, t), lerpF(h * 0.31f, shoulderY + 4f * u, t))
    limb(Offset(cx - 7f * u, shoulderY), lElbow, 4.6f * u, accent)
    limb(lElbow, lHand, 4.2f * u, fig)
    limb(Offset(cx + 7f * u, shoulderY), rElbow, 4.6f * u, accent)
    limb(rElbow, rHand, 4.2f * u, fig)
}

private fun DrawScope.drawLatPulldown(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color, bench: Color) {
    val cx = w * 0.50f
    // Pulley cable
    val barY = lerpF(h * 0.21f, h * 0.43f, t)
    limb(Offset(cx, h * 0.08f), Offset(cx, barY), 1.8f * u, equip.copy(alpha = 0.7f))
    limb(Offset(cx - 24f * u, barY), Offset(cx + 24f * u, barY), 3f * u, equip)
    // Seat
    drawRoundRect(bench, Offset(cx - 13f * u, h * 0.71f), Size(26f * u, 4.5f * u), CornerRadius(2f * u))
    limb(Offset(cx, h * 0.75f), Offset(cx, h * 0.85f), 4f * u, bench)

    val shoulderY = h * 0.47f
    val hipY = h * 0.69f
    muscleGlow(Offset(cx, shoulderY + 7f * u), 14f * u, accent)
    headNode(Offset(cx, h * 0.36f), 5f * u, fig)
    limb(Offset(cx, shoulderY), Offset(cx, hipY), 10.5f * u, fig)
    limb(Offset(cx - 5f * u, hipY), Offset(cx - 10f * u, h * 0.83f), 5f * u, fig)
    limb(Offset(cx + 5f * u, hipY), Offset(cx + 10f * u, h * 0.83f), 5f * u, fig)

    val lHand = Offset(cx - 20f * u, barY)
    val rHand = Offset(cx + 20f * u, barY)
    val lElbow = Offset(cx - lerpF(17f * u, 21f * u, t), lerpF(h * 0.34f, h * 0.55f, t))
    val rElbow = Offset(cx + lerpF(17f * u, 21f * u, t), lerpF(h * 0.34f, h * 0.55f, t))
    limb(Offset(cx - 7f * u, shoulderY), lElbow, 4.6f * u, accent)
    limb(lElbow, lHand, 4.2f * u, fig)
    limb(Offset(cx + 7f * u, shoulderY), rElbow, 4.6f * u, accent)
    limb(rElbow, rHand, 4.2f * u, fig)
}

private fun DrawScope.drawBentOverRow(w: Float, h: Float, u: Float, t: Float, fig: Color, sec: Color, accent: Color, equip: Color) {
    val foot = Offset(w * 0.44f, h * 0.84f)
    val knee = Offset(w * 0.48f, h * 0.66f)
    val hip = Offset(w * 0.38f, h * 0.48f)
    val shoulder = Offset(w * 0.60f, h * 0.36f)
    val head = Offset(w * 0.68f, h * 0.31f)

    muscleGlow(Offset(w * 0.52f, h * 0.40f), 13f * u, accent)
    limb(hip, knee, 6.2f * u, sec)
    limb(knee, foot, 5.2f * u, sec)
    limb(hip, shoulder, 8.5f * u, fig)
    headNode(head, 5f * u, fig)

    val barY = lerpF(h * 0.69f, h * 0.49f, t)
    val barX = lerpF(w * 0.60f, w * 0.53f, t)
    val elbow = Offset(lerpF(w * 0.59f, w * 0.49f, t), lerpF(h * 0.53f, h * 0.32f, t))
    limb(shoulder, elbow, 5f * u, accent)
    limb(elbow, Offset(barX, barY), 4.5f * u, fig)
    barbellSide(Offset(barX, barY), 7.5f * u, equip, accent)
}

private fun DrawScope.drawBackExtension(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, bench: Color) {
    val pad = Offset(w * 0.50f, h * 0.56f)
    val ankle = Offset(w * 0.30f, h * 0.82f)
    limb(ankle, Offset(w * 0.56f, h * 0.54f), 4f * u, bench)
    limb(Offset(w * 0.52f, h * 0.56f), Offset(w * 0.56f, h * 0.85f), 3.5f * u, bench)

    val hip = Offset(w * 0.50f, h * 0.52f)
    limb(ankle, hip, 6.2f * u, fig)

    val angle = lerpF(1.05f, -0.58f, t) // hinge down -> extend to straight line
    val torsoLen = 24f * u
    val shoulder = Offset(hip.x + cos(angle) * torsoLen, hip.y + sin(angle) * torsoLen)
    val head = Offset(shoulder.x + cos(angle) * 8f * u, shoulder.y + sin(angle) * 8f * u)

    muscleGlow(Offset((hip.x + shoulder.x) / 2f, (hip.y + shoulder.y) / 2f), 12f * u, accent)
    limb(hip, shoulder, 8f * u, fig)
    headNode(head, 4.8f * u, fig)
}

private fun DrawScope.drawOverheadPress(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color) {
    val cx = w * 0.50f
    val shoulderY = h * 0.42f
    val hipY = h * 0.62f

    muscleGlow(Offset(cx, shoulderY), 14f * u, accent)
    headNode(Offset(cx, h * 0.32f), 4.8f * u, fig)
    limb(Offset(cx, shoulderY), Offset(cx, hipY), 9.5f * u, fig)
    limb(Offset(cx - 4f * u, hipY), Offset(cx - 6f * u, h * 0.84f), 5.2f * u, fig)
    limb(Offset(cx + 4f * u, hipY), Offset(cx + 6f * u, h * 0.84f), 5.2f * u, fig)

    val barY = lerpF(h * 0.40f, h * 0.16f, t)
    val lHand = Offset(cx - 14f * u, barY)
    val rHand = Offset(cx + 14f * u, barY)
    val lElbow = Offset(cx - 13f * u, lerpF(h * 0.52f, h * 0.29f, t))
    val rElbow = Offset(cx + 13f * u, lerpF(h * 0.52f, h * 0.29f, t))

    limb(Offset(cx - 7f * u, shoulderY), lElbow, 4.5f * u, accent)
    limb(lElbow, lHand, 4.2f * u, fig)
    limb(Offset(cx + 7f * u, shoulderY), rElbow, 4.5f * u, accent)
    limb(rElbow, rHand, 4.2f * u, fig)
    barbellFront(Offset(cx - 32f * u, barY), Offset(cx + 32f * u, barY), 12f * u, u, equip, accent)
}

private fun DrawScope.drawLateralRaise(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color) {
    val cx = w * 0.50f
    val shoulderY = h * 0.38f
    val hipY = h * 0.60f

    muscleGlow(Offset(cx - 9f * u, shoulderY), 9f * u, accent)
    muscleGlow(Offset(cx + 9f * u, shoulderY), 9f * u, accent)
    headNode(Offset(cx, h * 0.27f), 5f * u, fig)
    limb(Offset(cx, shoulderY), Offset(cx, hipY), 9.5f * u, fig)
    limb(Offset(cx - 4f * u, hipY), Offset(cx - 6f * u, h * 0.84f), 5.2f * u, fig)
    limb(Offset(cx + 4f * u, hipY), Offset(cx + 6f * u, h * 0.84f), 5.2f * u, fig)

    val angle = lerpF(1.38f, 0.05f, t) // hanging -> abducted 90°
    val armLen = 22f * u
    val lHand = Offset(cx - 8f * u - cos(angle) * armLen, shoulderY + sin(angle) * armLen)
    val rHand = Offset(cx + 8f * u + cos(angle) * armLen, shoulderY + sin(angle) * armLen)
    limb(Offset(cx - 8f * u, shoulderY), lHand, 4.5f * u, accent)
    limb(Offset(cx + 8f * u, shoulderY), rHand, 4.5f * u, accent)
    dumbbell(lHand, u * 0.85f, equip, accent)
    dumbbell(rHand, u * 0.85f, equip, accent)
}

private fun DrawScope.drawFacePull(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color) {
    val pulley = Offset(w * 0.16f, h * 0.33f)
    drawCircle(equip, 4f * u, pulley)
    limb(Offset(w * 0.16f, h * 0.14f), Offset(w * 0.16f, h * 0.85f), 3f * u, equip.copy(alpha = 0.5f))

    val shoulder = Offset(w * 0.66f, h * 0.38f)
    val head = Offset(w * 0.64f, h * 0.28f)
    val hip = Offset(w * 0.68f, h * 0.60f)

    muscleGlow(Offset(w * 0.68f, h * 0.38f), 11f * u, accent)
    headNode(head, 5f * u, fig)
    limb(shoulder, hip, 8.5f * u, fig)
    limb(hip, Offset(w * 0.60f, h * 0.84f), 5.4f * u, fig)
    limb(hip, Offset(w * 0.75f, h * 0.84f), 5.4f * u, fig)

    val hand = Offset(lerpF(w * 0.42f, w * 0.58f, t), lerpF(h * 0.36f, h * 0.30f, t))
    val elbow = Offset(lerpF(w * 0.54f, w * 0.72f, t), lerpF(h * 0.39f, h * 0.35f, t))
    limb(pulley, hand, 1.8f * u, equip)
    limb(shoulder, elbow, 4.8f * u, accent)
    limb(elbow, hand, 4.4f * u, fig)
}

private fun DrawScope.drawBicepCurl(w: Float, h: Float, u: Float, t: Float, fig: Color, sec: Color, accent: Color, equip: Color) {
    val cx = w * 0.48f
    val shoulder = Offset(cx, h * 0.36f)
    val hip = Offset(cx, h * 0.59f)

    muscleGlow(Offset(cx + 6f * u, h * 0.46f), 11f * u, accent)
    headNode(Offset(cx, h * 0.25f), 5.2f * u, fig)
    limb(shoulder, hip, 9f * u, fig)
    limb(hip, Offset(cx - 2f * u, h * 0.84f), 5.8f * u, sec)
    limb(hip, Offset(cx + 5f * u, h * 0.84f), 5.8f * u, fig)

    val elbow = Offset(cx + 2f * u, h * 0.53f)
    val angle = lerpF(1.45f, -1.10f, t) // extended down -> curled to front delts
    val foreLen = 17f * u
    val hand = Offset(elbow.x + cos(angle) * foreLen, elbow.y + sin(angle) * foreLen)
    limb(shoulder, elbow, 5f * u, accent)
    limb(elbow, hand, 4.6f * u, fig)
    dumbbell(hand, u, equip, accent)
}

private fun DrawScope.drawTricepExtension(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color) {
    val pulley = Offset(w * 0.20f, h * 0.52f)
    limb(Offset(w * 0.20f, h * 0.16f), Offset(w * 0.20f, h * 0.85f), 3f * u, equip.copy(alpha = 0.5f))

    val shoulder = Offset(w * 0.56f, h * 0.39f)
    val head = Offset(w * 0.60f, h * 0.29f)
    val hip = Offset(w * 0.50f, h * 0.61f)

    muscleGlow(Offset(w * 0.58f, h * 0.30f), 11f * u, accent)
    headNode(head, 5f * u, fig)
    limb(shoulder, hip, 8.5f * u, fig)
    limb(hip, Offset(w * 0.44f, h * 0.84f), 5.4f * u, fig)
    limb(hip, Offset(w * 0.62f, h * 0.84f), 5.4f * u, fig)

    val elbow = Offset(w * 0.61f, h * 0.24f)
    val hand = Offset(lerpF(w * 0.49f, w * 0.77f, t), lerpF(h * 0.31f, h * 0.19f, t))
    limb(pulley, hand, 1.8f * u, equip)
    limb(shoulder, elbow, 5f * u, accent)
    limb(elbow, hand, 4.5f * u, fig)
}

private fun DrawScope.drawWristCurl(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color, bench: Color) {
    drawRoundRect(bench, Offset(w * 0.24f, h * 0.66f), Size(w * 0.28f, 4.5f * u), CornerRadius(2f * u))
    limb(Offset(w * 0.34f, h * 0.70f), Offset(w * 0.34f, h * 0.85f), 3.5f * u, bench)

    val hip = Offset(w * 0.38f, h * 0.62f)
    val knee = Offset(w * 0.58f, h * 0.62f)
    val foot = Offset(w * 0.60f, h * 0.84f)
    val shoulder = Offset(w * 0.44f, h * 0.40f)
    val head = Offset(w * 0.48f, h * 0.30f)

    muscleGlow(Offset(w * 0.58f, h * 0.57f), 10f * u, accent)
    headNode(head, 5f * u, fig)
    limb(shoulder, hip, 8.5f * u, fig)
    limb(hip, knee, 6f * u, fig)
    limb(knee, foot, 5.2f * u, fig)

    val elbow = Offset(w * 0.49f, h * 0.56f)
    val wrist = Offset(w * 0.63f, h * 0.56f)
    val hand = Offset(w * 0.70f, lerpF(h * 0.62f, h * 0.49f, t))
    limb(shoulder, elbow, 4.8f * u, fig)
    limb(elbow, wrist, 4.6f * u, accent)
    limb(wrist, hand, 3.8f * u, fig)
    dumbbell(hand, u * 0.85f, equip, accent)
}

private fun DrawScope.drawSquat(w: Float, h: Float, u: Float, t: Float, fig: Color, sec: Color, accent: Color, equip: Color) {
    val foot = Offset(w * 0.50f, h * 0.84f)
    val knee = Offset(lerpF(w * 0.52f, w * 0.64f, t), lerpF(h * 0.65f, h * 0.68f, t))
    val hip = Offset(lerpF(w * 0.48f, w * 0.37f, t), lerpF(h * 0.49f, h * 0.68f, t))
    val shoulder = Offset(lerpF(w * 0.50f, w * 0.50f, t), lerpF(h * 0.27f, h * 0.44f, t))
    val head = Offset(shoulder.x + 2f * u, shoulder.y - 9.5f * u)

    muscleGlow(Offset((hip.x + knee.x) / 2f, (hip.y + knee.y) / 2f), 14f * u, accent)
    limb(hip, knee, 6.8f * u, accent)
    limb(knee, foot, 5.6f * u, sec)
    limb(hip, shoulder, 8.5f * u, fig)
    headNode(head, 5f * u, fig)
    // Barbell resting on upper traps
    barbellSide(Offset(shoulder.x - 1f * u, shoulder.y - 1f * u), 7.8f * u, equip, accent)
}

private fun DrawScope.drawRdl(w: Float, h: Float, u: Float, t: Float, fig: Color, sec: Color, accent: Color, equip: Color) {
    val foot = Offset(w * 0.48f, h * 0.84f)
    val knee = Offset(lerpF(w * 0.49f, w * 0.47f, t), h * 0.66f)
    val hip = Offset(lerpF(w * 0.48f, w * 0.35f, t), lerpF(h * 0.48f, h * 0.52f, t))
    val shoulder = Offset(lerpF(w * 0.49f, w * 0.61f, t), lerpF(h * 0.26f, h * 0.44f, t))
    val head = Offset(shoulder.x + lerpF(0f, 8f * u, t), shoulder.y - lerpF(9.5f * u, 4f * u, t))

    muscleGlow(Offset((hip.x + knee.x) / 2f - 2f * u, (hip.y + knee.y) / 2f), 13f * u, accent)
    limb(hip, knee, 6.5f * u, accent)
    limb(knee, foot, 5.5f * u, sec)
    limb(hip, shoulder, 8.5f * u, fig)
    headNode(head, 5f * u, fig)

    val bar = Offset(lerpF(w * 0.53f, w * 0.56f, t), lerpF(h * 0.50f, h * 0.72f, t))
    limb(shoulder, bar, 4.5f * u, fig)
    barbellSide(bar, 7.6f * u, equip, accent)
}

private fun DrawScope.drawSplitSquat(w: Float, h: Float, u: Float, t: Float, fig: Color, sec: Color, accent: Color, equip: Color, bench: Color) {
    // Rear elevation bench
    drawRoundRect(bench, Offset(w * 0.18f, h * 0.66f), Size(w * 0.16f, 4.5f * u), CornerRadius(2f * u))
    limb(Offset(w * 0.26f, h * 0.70f), Offset(w * 0.26f, h * 0.85f), 3.5f * u, bench)

    val frontFoot = Offset(w * 0.68f, h * 0.84f)
    val rearFoot = Offset(w * 0.30f, h * 0.66f)
    val drop = lerpF(0f, 16f * u, t)
    val hip = Offset(w * 0.50f, h * 0.49f + drop)
    val shoulder = Offset(w * 0.54f, h * 0.28f + drop)
    val head = Offset(w * 0.56f, h * 0.19f + drop)
    val frontKnee = Offset(lerpF(w * 0.64f, w * 0.72f, t), lerpF(h * 0.66f, h * 0.67f, t))
    val rearKnee = Offset(w * 0.44f, h * 0.66f + drop * 0.85f)

    muscleGlow(Offset((hip.x + frontKnee.x) / 2f, (hip.y + frontKnee.y) / 2f), 13f * u, accent)
    limb(hip, rearKnee, 5.5f * u, sec)
    limb(rearKnee, rearFoot, 4.8f * u, sec)
    limb(hip, frontKnee, 6.4f * u, accent)
    limb(frontKnee, frontFoot, 5.4f * u, fig)
    limb(hip, shoulder, 8f * u, fig)
    headNode(head, 4.8f * u, fig)

    val hand = Offset(shoulder.x + 1f * u, shoulder.y + 22f * u)
    limb(shoulder, hand, 4.4f * u, fig)
    dumbbell(hand, u * 0.9f, equip, accent)
}

private fun DrawScope.drawHipThrust(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color, bench: Color) {
    drawRoundRect(bench, Offset(w * 0.16f, h * 0.58f), Size(w * 0.18f, 5f * u), CornerRadius(2f * u))
    limb(Offset(w * 0.24f, h * 0.63f), Offset(w * 0.24f, h * 0.85f), 3.8f * u, bench)

    val shoulder = Offset(w * 0.32f, h * 0.57f)
    val head = Offset(w * 0.24f, lerpF(h * 0.49f, h * 0.55f, t))
    val hip = Offset(w * 0.52f, lerpF(h * 0.74f, h * 0.56f, t))
    val knee = Offset(w * 0.72f, h * 0.58f)
    val foot = Offset(w * 0.73f, h * 0.84f)

    muscleGlow(hip, 13f * u, accent)
    headNode(head, 4.8f * u, fig)
    limb(shoulder, hip, 8.2f * u, fig)
    limb(hip, knee, 6.4f * u, accent)
    limb(knee, foot, 5.4f * u, fig)
    barbellSide(Offset(hip.x + 2f * u, hip.y - 3f * u), 7.2f * u, equip, accent)
}

private fun DrawScope.drawCalfRaise(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color, bench: Color) {
    drawRoundRect(bench, Offset(w * 0.42f, h * 0.79f), Size(w * 0.18f, 6f * u), CornerRadius(1.5f * u))

    val lift = lerpF(0f, 7f * u, t)
    val cx = w * 0.50f
    val ankleY = h * 0.78f - lift
    val hipY = h * 0.53f - lift
    val shoulderY = h * 0.31f - lift

    muscleGlow(Offset(cx - 2f * u, h * 0.71f - lift), 11f * u, accent)
    headNode(Offset(cx, h * 0.21f - lift), 5f * u, fig)
    limb(Offset(cx, shoulderY), Offset(cx, hipY), 8.5f * u, fig)
    limb(Offset(cx, hipY), Offset(cx, ankleY), 6f * u, fig)
    limb(Offset(cx, ankleY), Offset(cx + 7f * u, h * 0.79f), 4.5f * u, accent)
    // Shoulder machine pad
    drawRoundRect(equip, Offset(cx - 8f * u, shoulderY - 3f * u), Size(16f * u, 4f * u), CornerRadius(2f * u))
}

private fun DrawScope.drawHangingLegRaise(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color) {
    val barY = h * 0.14f
    limb(Offset(w * 0.25f, barY), Offset(w * 0.75f, barY), 3.2f * u, equip)

    val shoulder = Offset(w * 0.44f, h * 0.34f)
    val head = Offset(w * 0.48f, h * 0.27f)
    val hip = Offset(w * 0.44f, h * 0.56f)

    limb(shoulder, Offset(w * 0.44f, barY), 4.5f * u, fig)
    muscleGlow(Offset(w * 0.47f, h * 0.49f), 12f * u, accent)
    headNode(head, 4.8f * u, fig)
    limb(shoulder, hip, 8.2f * u, fig)

    val angle = lerpF(1.50f, -0.18f, t) // hanging straight down -> raised above parallel
    val legLen = 28f * u
    val foot = Offset(hip.x + cos(angle) * legLen, hip.y + sin(angle) * legLen)
    limb(hip, foot, 5.8f * u, accent)
}

private fun DrawScope.drawCableWoodchop(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color) {
    val pulley = Offset(w * 0.18f, h * 0.20f)
    limb(Offset(w * 0.18f, h * 0.12f), Offset(w * 0.18f, h * 0.85f), 3f * u, equip.copy(alpha = 0.5f))

    val cx = w * 0.56f
    val shoulder = Offset(cx, h * 0.38f)
    val hip = Offset(cx, h * 0.60f)

    muscleGlow(Offset(cx, h * 0.50f), 12f * u, accent)
    headNode(Offset(cx, h * 0.27f), 5f * u, fig)
    limb(shoulder, hip, 9f * u, fig)
    limb(hip, Offset(cx - 10f * u, h * 0.84f), 5.4f * u, fig)
    limb(hip, Offset(cx + 10f * u, h * 0.84f), 5.4f * u, fig)

    val hand = Offset(lerpF(w * 0.38f, w * 0.74f, t), lerpF(h * 0.28f, h * 0.64f, t))
    limb(pulley, hand, 1.8f * u, equip)
    limb(shoulder, hand, 4.6f * u, accent)
}

private fun DrawScope.drawPallofPress(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color, equip: Color) {
    val pulley = Offset(w * 0.18f, h * 0.45f)
    limb(Offset(w * 0.18f, h * 0.14f), Offset(w * 0.18f, h * 0.85f), 3f * u, equip.copy(alpha = 0.5f))

    val cx = w * 0.58f
    val shoulder = Offset(cx, h * 0.40f)
    val hip = Offset(cx, h * 0.61f)

    muscleGlow(Offset(cx, h * 0.51f), 13f * u, accent)
    headNode(Offset(cx, h * 0.29f), 5f * u, fig)
    limb(shoulder, hip, 9.2f * u, fig)
    limb(hip, Offset(cx - 9f * u, h * 0.84f), 5.4f * u, fig)
    limb(hip, Offset(cx + 9f * u, h * 0.84f), 5.4f * u, fig)

    val hand = Offset(lerpF(cx, cx + 18f * u, t), h * 0.45f)
    limb(pulley, hand, 1.8f * u, equip)
    limb(shoulder, hand, 4.6f * u, accent)
}

private fun DrawScope.drawKettlebellSwing(w: Float, h: Float, u: Float, t: Float, fig: Color, sec: Color, accent: Color, equip: Color) {
    val foot = Offset(w * 0.48f, h * 0.84f)
    val knee = Offset(w * 0.49f, h * 0.66f)
    val hip = Offset(lerpF(w * 0.36f, w * 0.50f, t), lerpF(h * 0.54f, h * 0.49f, t))
    val shoulder = Offset(lerpF(w * 0.58f, w * 0.49f, t), lerpF(h * 0.44f, h * 0.28f, t))
    val head = Offset(shoulder.x + lerpF(7f * u, 0f, t), shoulder.y - lerpF(4f * u, 9.5f * u, t))

    muscleGlow(hip, 13f * u, accent)
    limb(hip, knee, 6.4f * u, accent)
    limb(knee, foot, 5.4f * u, sec)
    limb(hip, shoulder, 8.2f * u, fig)
    headNode(head, 5f * u, fig)

    val bell = Offset(lerpF(w * 0.38f, w * 0.76f, t), lerpF(h * 0.65f, h * 0.35f, t))
    limb(shoulder, bell, 4.5f * u, fig)
    drawCircle(color = equip, radius = 5.2f * u, center = bell)
    drawCircle(color = accent, radius = 1.6f * u, center = bell)
}

private fun DrawScope.drawPlankHold(w: Float, h: Float, u: Float, t: Float, fig: Color, accent: Color) {
    val pulse = 1f + 0.14f * t
    val elbow = Offset(w * 0.68f, h * 0.81f)
    val hand = Offset(w * 0.77f, h * 0.82f)
    val shoulder = Offset(w * 0.67f, h * 0.66f)
    val head = Offset(w * 0.77f, h * 0.64f)
    val hip = Offset(w * 0.45f, h * 0.69f)
    val foot = Offset(w * 0.22f, h * 0.82f)

    muscleGlow(Offset(w * 0.53f, h * 0.68f), 14f * u * pulse, accent)
    headNode(head, 4.8f * u, fig)
    limb(shoulder, hip, 8.2f * u, accent)
    limb(hip, foot, 5.8f * u, fig)
    limb(shoulder, elbow, 4.8f * u, fig)
    limb(elbow, hand, 4.4f * u, fig)
}

/**
 * Qualitative Front & Back Anatomical Muscle Activation Map.
 *
 * Strictly qualitative (NO fabricated EMG percentages):
 * - Primary target muscles highlighted in luminous Acid-Lime (#D9FF57)
 * - Secondary muscles highlighted in restrained Warm Amber (#F0A254)
 * - Inactive regions rendered in subtle matte graphite
 */
@Composable
fun AnatomicalBodyMap(
    primarySubgroups: List<PresetMuscleSubgroup>,
    secondarySubgroups: List<PresetMuscleSubgroup>,
    modifier: Modifier = Modifier,
    primaryLabel: String = "PRIMARY TARGET",
    secondaryLabel: String = "SECONDARY",
) {
    val colors = TrainingTheme.colors
    val primarySet = primarySubgroups.toSet()
    val secondarySet = secondarySubgroups.toSet()

    fun zoneColor(vararg targets: PresetMuscleSubgroup): Color = when {
        targets.any { it in primarySet } -> colors.accent
        targets.any { it in secondarySet } -> colors.warning
        else -> colors.elevatedSurface
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.secondarySurface)
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            // FRONT ANATOMICAL VIEW
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "ANTERIOR (FRONT)",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Canvas(modifier = Modifier.size(width = 116.dp, height = 186.dp)) {
                    val cx = size.width / 2f
                    val u = size.width / 100f
                    val silhouette = colors.mutedText.copy(alpha = 0.28f)

                    // Head
                    drawCircle(silhouette, 9f * u, Offset(cx, 12f * u))
                    // Neck
                    drawRoundRect(silhouette, Offset(cx - 4f * u, 21f * u), Size(8f * u, 7f * u), CornerRadius(2f * u))

                    // Anterior + Lateral Deltoids
                    val deltColor = zoneColor(PresetMuscleSubgroup.ANTERIOR_DELTOID, PresetMuscleSubgroup.LATERAL_DELTOID)
                    drawCircle(deltColor, 8.5f * u, Offset(cx - 21f * u, 34f * u))
                    drawCircle(deltColor, 8.5f * u, Offset(cx + 21f * u, 34f * u))

                    // Chest (Upper / Middle / Lower)
                    val chestColor = zoneColor(
                        PresetMuscleSubgroup.UPPER_CHEST,
                        PresetMuscleSubgroup.MIDDLE_CHEST,
                        PresetMuscleSubgroup.LOWER_CHEST,
                    )
                    drawRoundRect(chestColor, Offset(cx - 15f * u, 29f * u), Size(14f * u, 16f * u), CornerRadius(5f * u))
                    drawRoundRect(chestColor, Offset(cx + 1f * u, 29f * u), Size(14f * u, 16f * u), CornerRadius(5f * u))

                    // Biceps
                    val bicepsColor = zoneColor(PresetMuscleSubgroup.BICEPS)
                    drawRoundRect(bicepsColor, Offset(cx - 28f * u, 43f * u), Size(8f * u, 20f * u), CornerRadius(4f * u))
                    drawRoundRect(bicepsColor, Offset(cx + 20f * u, 43f * u), Size(8f * u, 20f * u), CornerRadius(4f * u))

                    // Forearms
                    val forearmColor = zoneColor(PresetMuscleSubgroup.FOREARMS)
                    drawRoundRect(forearmColor, Offset(cx - 31f * u, 65f * u), Size(7f * u, 22f * u), CornerRadius(3.5f * u))
                    drawRoundRect(forearmColor, Offset(cx + 24f * u, 65f * u), Size(7f * u, 22f * u), CornerRadius(3.5f * u))

                    // Rectus Abdominis & Deep Core
                    val absColor = zoneColor(PresetMuscleSubgroup.RECTUS_ABDOMINIS, PresetMuscleSubgroup.DEEP_CORE)
                    drawRoundRect(absColor, Offset(cx - 8f * u, 47f * u), Size(16f * u, 32f * u), CornerRadius(4f * u))

                    // Obliques
                    val obliqueColor = zoneColor(PresetMuscleSubgroup.OBLIQUES)
                    drawRoundRect(obliqueColor, Offset(cx - 15f * u, 48f * u), Size(5.5f * u, 28f * u), CornerRadius(3f * u))
                    drawRoundRect(obliqueColor, Offset(cx + 9.5f * u, 48f * u), Size(5.5f * u, 28f * u), CornerRadius(3f * u))

                    // Quadriceps
                    val quadColor = zoneColor(PresetMuscleSubgroup.QUADRICEPS)
                    drawRoundRect(quadColor, Offset(cx - 17f * u, 83f * u), Size(14f * u, 38f * u), CornerRadius(6f * u))
                    drawRoundRect(quadColor, Offset(cx + 3f * u, 83f * u), Size(14f * u, 38f * u), CornerRadius(6f * u))

                    // Shins / Lower Legs
                    drawRoundRect(silhouette, Offset(cx - 15f * u, 124f * u), Size(10f * u, 34f * u), CornerRadius(4f * u))
                    drawRoundRect(silhouette, Offset(cx + 5f * u, 124f * u), Size(10f * u, 34f * u), CornerRadius(4f * u))
                }
            }

            // BACK ANATOMICAL VIEW
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "POSTERIOR (BACK)",
                    style = TrainingMonoStyles.microCaption,
                    color = colors.secondaryText,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Canvas(modifier = Modifier.size(width = 116.dp, height = 186.dp)) {
                    val cx = size.width / 2f
                    val u = size.width / 100f
                    val silhouette = colors.mutedText.copy(alpha = 0.28f)

                    // Head
                    drawCircle(silhouette, 9f * u, Offset(cx, 12f * u))

                    // Trapezius (upper diamond)
                    val trapColor = zoneColor(PresetMuscleSubgroup.TRAPEZIUS)
                    val trapPath = Path().apply {
                        moveTo(cx, 22f * u)
                        lineTo(cx - 17f * u, 32f * u)
                        lineTo(cx, 49f * u)
                        lineTo(cx + 17f * u, 32f * u)
                        close()
                    }
                    drawPath(trapPath, trapColor)

                    // Rhomboids (mid-back core)
                    val rhombColor = zoneColor(PresetMuscleSubgroup.RHOMBOIDS)
                    drawRoundRect(rhombColor, Offset(cx - 9f * u, 36f * u), Size(18f * u, 15f * u), CornerRadius(3f * u))

                    // Posterior Deltoids
                    val postDeltColor = zoneColor(PresetMuscleSubgroup.POSTERIOR_DELTOID, PresetMuscleSubgroup.LATERAL_DELTOID)
                    drawCircle(postDeltColor, 8.5f * u, Offset(cx - 21f * u, 34f * u))
                    drawCircle(postDeltColor, 8.5f * u, Offset(cx + 21f * u, 34f * u))

                    // Latissimus Dorsi (wings)
                    val latColor = zoneColor(PresetMuscleSubgroup.LATISSIMUS_DORSI)
                    drawRoundRect(latColor, Offset(cx - 17f * u, 42f * u), Size(7f * u, 24f * u), CornerRadius(3.5f * u))
                    drawRoundRect(latColor, Offset(cx + 10f * u, 42f * u), Size(7f * u, 24f * u), CornerRadius(3.5f * u))

                    // Lower Back (Erectors)
                    val lowerBackColor = zoneColor(PresetMuscleSubgroup.LOWER_BACK)
                    drawRoundRect(lowerBackColor, Offset(cx - 9f * u, 54f * u), Size(18f * u, 22f * u), CornerRadius(4f * u))

                    // Triceps
                    val tricepColor = zoneColor(PresetMuscleSubgroup.TRICEPS)
                    drawRoundRect(tricepColor, Offset(cx - 28f * u, 43f * u), Size(8f * u, 20f * u), CornerRadius(4f * u))
                    drawRoundRect(tricepColor, Offset(cx + 20f * u, 43f * u), Size(8f * u, 20f * u), CornerRadius(4f * u))

                    // Forearms
                    val forearmColor = zoneColor(PresetMuscleSubgroup.FOREARMS)
                    drawRoundRect(forearmColor, Offset(cx - 31f * u, 65f * u), Size(7f * u, 22f * u), CornerRadius(3.5f * u))
                    drawRoundRect(forearmColor, Offset(cx + 24f * u, 65f * u), Size(7f * u, 22f * u), CornerRadius(3.5f * u))

                    // Glutes
                    val gluteColor = zoneColor(PresetMuscleSubgroup.GLUTES)
                    drawRoundRect(gluteColor, Offset(cx - 17f * u, 78f * u), Size(15.5f * u, 18f * u), CornerRadius(7f * u))
                    drawRoundRect(gluteColor, Offset(cx + 1.5f * u, 78f * u), Size(15.5f * u, 18f * u), CornerRadius(7f * u))

                    // Hamstrings
                    val hamColor = zoneColor(PresetMuscleSubgroup.HAMSTRINGS)
                    drawRoundRect(hamColor, Offset(cx - 16f * u, 98f * u), Size(13f * u, 25f * u), CornerRadius(5f * u))
                    drawRoundRect(hamColor, Offset(cx + 3f * u, 98f * u), Size(13f * u, 25f * u), CornerRadius(5f * u))

                    // Calves
                    val calfColor = zoneColor(PresetMuscleSubgroup.CALVES)
                    drawRoundRect(calfColor, Offset(cx - 15f * u, 126f * u), Size(11f * u, 28f * u), CornerRadius(5f * u))
                    drawRoundRect(calfColor, Offset(cx + 4f * u, 126f * u), Size(11f * u, 28f * u), CornerRadius(5f * u))
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Qualitative Legend (Explicitly non-EMG qualitative representation)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendDot(color = colors.accent, label = primaryLabel)
            Spacer(modifier = Modifier.width(18.dp))
            LegendDot(color = colors.warning, label = secondaryLabel)
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = TrainingMonoStyles.microCaption,
            color = TrainingTheme.colors.secondaryText,
        )
    }
}
