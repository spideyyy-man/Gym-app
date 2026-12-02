package com.example.feature.home.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.PulsingStatusDot
import com.example.core.designsystem.TrainingMotion
import com.example.core.designsystem.pressableScale
import com.example.core.time.GreetingPeriod
import com.example.domain.model.HeaderState
import com.example.ui.theme.TrainingMonoStyles
import com.example.ui.theme.TrainingTheme

/**
 * SECTION A — PERSONAL HEADER (Editorial Masthead)
 *
 * Floats cleanly over the top of the full-bleed hero photograph (or obsidian top bar),
 * pairing condensed athletic brand wordmark + tabular date/greeting with matte-glass
 * circular notification and profile actions.
 */
@Composable
fun PersonalHeaderSection(
    header: HeaderState,
    onProfileClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TrainingTheme.colors
    val reducedMotion = TrainingTheme.reducedMotion

    val greetingPrefix = when (header.greetingPeriod) {
        GreetingPeriod.MORNING -> stringResource(R.string.greeting_morning)
        GreetingPeriod.AFTERNOON -> stringResource(R.string.greeting_afternoon)
        GreetingPeriod.EVENING -> stringResource(R.string.greeting_evening)
    }

    val initials = remember(header.userDisplayName) {
        header.userDisplayName
            .trim()
            .split(" ")
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "TR" }
    }

    val profileInteraction = remember { MutableInteractionSource() }
    val notificationInteraction = remember { MutableInteractionSource() }
    val profileDesc = stringResource(R.string.cd_profile_avatar)
    val notifDesc = if (header.hasUnreadNotifications) {
        stringResource(R.string.cd_notifications_unread)
    } else {
        stringResource(R.string.cd_notifications_indicator)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TrainingTheme.spacing.screenHorizontal, vertical = 10.dp)
            .testTag("personal_header_section"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 4.dp, height = 18.dp)
                        .background(colors.accent),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.brand_wordmark),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("header_brand_wordmark"),
                )
            }

            Spacer(modifier = Modifier.height(3.dp))

            AnimatedContent(
                targetState = "${header.dateLabel} · $greetingPrefix, ${header.userDisplayName}",
                transitionSpec = {
                    val enter = fadeIn(TrainingMotion.standardTween(reducedMotion)) +
                        if (reducedMotion) {
                            fadeIn(TrainingMotion.microTween(true))
                        } else {
                            slideInVertically(TrainingMotion.standardTween(false)) { it / 3 }
                        }
                    val exit = fadeOut(TrainingMotion.microTween(reducedMotion)) +
                        if (reducedMotion) {
                            fadeOut(TrainingMotion.microTween(true))
                        } else {
                            slideOutVertically(TrainingMotion.microTween(false)) { -it / 3 }
                        }
                    enter togetherWith exit
                },
                label = "header_date_greeting_transition",
            ) { line ->
                Text(
                    text = line,
                    style = TrainingMonoStyles.microCaption,
                    color = colors.primaryText.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("header_date_greeting"),
                )
            }
        }

        val haptic = LocalHapticFeedback.current
        val notifPressed by notificationInteraction.collectIsPressedAsState()
        val profilePressed by profileInteraction.collectIsPressedAsState()

        val bellRotation by animateFloatAsState(
            targetValue = if (notifPressed && !reducedMotion) -14f else 0f,
            animationSpec = TrainingMotion.tactileSpring(reducedMotion),
            label = "notif_bell_wiggle",
        )
        val notifBorderColor by animateColorAsState(
            targetValue = if (notifPressed) colors.accent.copy(alpha = 0.75f) else colors.glassBorder,
            animationSpec = TrainingMotion.microTween(reducedMotion),
            label = "notif_border",
        )
        val profileBorderColor by animateColorAsState(
            targetValue = if (profilePressed) colors.accent else colors.accent.copy(alpha = 0.65f),
            animationSpec = TrainingMotion.microTween(reducedMotion),
            label = "profile_border",
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(CircleShape)
                    .pressableScale(notificationInteraction, pressedScale = 0.88f, pressDepthDp = 1.dp)
                    .clickable(
                        interactionSource = notificationInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNotificationsClick()
                        },
                    )
                    .semantics {
                        contentDescription = notifDesc
                        stateDescription = if (header.hasUnreadNotifications) "Unread" else "All read"
                    }
                    .testTag("header_notifications_button"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.glassSurface)
                        .border(1.dp, notifBorderColor, CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = null,
                        tint = if (notifPressed) colors.accent else colors.primaryText,
                        modifier = Modifier
                            .size(19.dp)
                            .graphicsLayer { rotationZ = bellRotation },
                    )
                    if (header.hasUnreadNotifications) {
                        PulsingStatusDot(
                            color = colors.accent,
                            dotSize = 6.dp,
                            pulseScale = 2.2f,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 5.dp, end = 6.dp)
                                .testTag("header_notification_dot"),
                        )
                    }
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(CircleShape)
                    .pressableScale(profileInteraction, pressedScale = 0.88f, pressDepthDp = 1.dp)
                    .clickable(
                        interactionSource = profileInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onProfileClick()
                        },
                    )
                    .semantics { contentDescription = profileDesc }
                    .testTag("header_profile_button"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.glassSurface)
                        .border(if (profilePressed) 1.8.dp else 1.2.dp, profileBorderColor, CircleShape),
                ) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (profilePressed) colors.accent else colors.primaryText,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
