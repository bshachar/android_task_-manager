package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Project
import com.example.model.ProjectColor
import com.example.model.RecurrenceRule
import com.example.model.TaskItem
import com.example.model.TaskPriority
import com.example.ui.theme.AmberWarningDark
import com.example.ui.theme.AmberWarningLight
import com.example.ui.theme.CoralDangerDark
import com.example.ui.theme.CoralDangerLight
import com.example.ui.theme.EmeraldSuccessDark
import com.example.ui.theme.EmeraldSuccessLight
import com.example.ui.theme.LocalIsDarkTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SwipeableTaskCard(
    task: TaskItem,
    project: Project?,
    showProjectChip: Boolean,
    onToggleComplete: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current

    val projectColor = if (project != null) {
        ProjectColor.fromKey(project.colorKey).resolve(isDark)
    } else {
        MaterialTheme.colorScheme.secondary
    }

    val priority = TaskPriority.fromRaw(task.priority)
    val recurrence = RecurrenceRule.fromRaw(task.recurrence)
    val isOverdue = DateFormatUtils.isOverdue(task.dueAtEpochMillis, task.completed)

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleComplete()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDelete()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}"),
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val bgColor by animateColorAsState(
                targetValue = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd ->
                        if (isDark) EmeraldSuccessDark.copy(alpha = 0.25f) else EmeraldSuccessLight.copy(alpha = 0.18f)
                    SwipeToDismissBoxValue.EndToStart ->
                        if (isDark) CoralDangerDark.copy(alpha = 0.25f) else CoralDangerLight.copy(alpha = 0.18f)
                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                },
                label = "swipe_bg"
            )
            val iconScale by animateFloatAsState(
                targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.Settled) 0.85f else 1.15f,
                animationSpec = spring(),
                label = "swipe_icon_scale"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(bgColor)
                    .padding(horizontal = 22.dp)
            ) {
                if (direction == SwipeToDismissBoxValue.StartToEnd) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (task.completed) Icons.Rounded.Replay else Icons.Rounded.Check,
                            contentDescription = if (task.completed) "Reopen task" else "Complete task",
                            tint = if (isDark) EmeraldSuccessDark else EmeraldSuccessLight,
                            modifier = Modifier
                                .size(24.dp)
                                .scale(iconScale)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (task.completed) "Reopen" else "Complete",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isDark) EmeraldSuccessDark else EmeraldSuccessLight
                        )
                    }
                } else if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Delete",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isDark) CoralDangerDark else CoralDangerLight
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete task",
                            tint = if (isDark) CoralDangerDark else CoralDangerLight,
                            modifier = Modifier
                                .size(24.dp)
                                .scale(iconScale)
                        )
                    }
                }
            }
        }
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = if (task.completed) 0.dp else 2.dp,
            shadowElevation = if (task.completed) 0.dp else 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (isOverdue) {
                        (if (isDark) CoralDangerDark else CoralDangerLight).copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = RoundedCornerShape(18.dp)
                )
                .clip(RoundedCornerShape(18.dp))
                .combinedClickable(
                    onClick = onEdit,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    }
                )
                .alpha(if (task.completed) 0.62f else 1f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Top
            ) {
                val ringColor = when {
                    task.completed -> if (isDark) EmeraldSuccessDark else EmeraldSuccessLight
                    priority == TaskPriority.HIGH -> if (isDark) CoralDangerDark else CoralDangerLight
                    else -> projectColor
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleComplete()
                            }
                        )
                        .semantics {
                            contentDescription = if (task.completed) "Mark ${task.title} incomplete" else "Complete ${task.title}"
                        }
                        .testTag("task_checkbox_${task.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (task.completed) ringColor else Color.Transparent)
                            .border(2.dp, ringColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (task.completed) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (priority == TaskPriority.HIGH && !task.completed) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = "High priority",
                                tint = if (isDark) CoralDangerDark else CoralDangerLight,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    if (task.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = task.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val hasMetadata = showProjectChip ||
                        task.dueAtEpochMillis != null ||
                        task.reminderAtEpochMillis != null ||
                        recurrence != RecurrenceRule.NONE

                    if (hasMetadata) {
                        Spacer(modifier = Modifier.height(9.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (showProjectChip) {
                                val projName = project?.name ?: "Inbox"
                                MetaBadge(
                                    label = projName,
                                    containerColor = projectColor.copy(alpha = 0.13f),
                                    contentColor = projectColor,
                                    leadingDotColor = projectColor
                                )
                            }

                            task.dueAtEpochMillis?.let { dueMillis ->
                                val dueColor = when {
                                    isOverdue -> if (isDark) CoralDangerDark else CoralDangerLight
                                    DateFormatUtils.isDueToday(dueMillis) -> if (isDark) AmberWarningDark else AmberWarningLight
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                MetaBadge(
                                    label = DateFormatUtils.formatDueDate(dueMillis),
                                    icon = Icons.Rounded.Schedule,
                                    containerColor = dueColor.copy(alpha = if (isOverdue || DateFormatUtils.isDueToday(dueMillis)) 0.14f else 0.08f),
                                    contentColor = dueColor
                                )
                            }

                            task.reminderAtEpochMillis?.let { remMillis ->
                                if (!task.completed) {
                                    MetaBadge(
                                        label = DateFormatUtils.formatReminderTime(remMillis),
                                        icon = Icons.Rounded.NotificationsActive,
                                        containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                                        contentColor = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }

                            if (recurrence != RecurrenceRule.NONE) {
                                MetaBadge(
                                    label = recurrence.shortLabel,
                                    icon = Icons.Rounded.Repeat,
                                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaBadge(
    label: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    leadingDotColor: Color? = null,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingDotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(leadingDotColor)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
