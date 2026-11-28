package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.PROJECT_ID_INBOX
import com.example.model.Project
import com.example.model.TaskItem

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickActionsSheet(
    task: TaskItem,
    projects: List<Project>,
    onDismiss: () -> Unit,
    onReschedule: (dueMillis: Long?, reminderMillis: Long?) -> Unit,
    onMoveToProject: (projectId: String, projectName: String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Quick reschedule",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = false,
                    onClick = {
                        val next = DateFormatUtils.todayAt(18, 0)
                        onReschedule(next, if (task.reminderAtEpochMillis != null) next else null)
                        onDismiss()
                    },
                    leadingIcon = { Icon(Icons.Rounded.Today, null, Modifier.size(16.dp)) },
                    label = { Text("Today") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val next = DateFormatUtils.tomorrowAt(9, 0)
                        onReschedule(next, if (task.reminderAtEpochMillis != null) next else null)
                        onDismiss()
                    },
                    leadingIcon = { Icon(Icons.Rounded.WbSunny, null, Modifier.size(16.dp)) },
                    label = { Text("Tomorrow") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val next = DateFormatUtils.nextWeekAt(9, 0)
                        onReschedule(next, if (task.reminderAtEpochMillis != null) next else null)
                        onDismiss()
                    },
                    leadingIcon = { Icon(Icons.Rounded.Schedule, null, Modifier.size(16.dp)) },
                    label = { Text("Next week") }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Move to project",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = task.projectId == PROJECT_ID_INBOX,
                    onClick = {
                        onMoveToProject(PROJECT_ID_INBOX, "Inbox")
                        onDismiss()
                    },
                    leadingIcon = { Icon(Icons.Rounded.Folder, null, Modifier.size(15.dp)) },
                    label = { Text("Inbox") }
                )
                projects.forEach { proj ->
                    FilterChip(
                        selected = task.projectId == proj.id,
                        onClick = {
                            onMoveToProject(proj.id, proj.name)
                            onDismiss()
                        },
                        label = { Text(proj.name) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(4.dp))

            ListItem(
                headlineContent = { Text("Edit task details") },
                leadingContent = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onDismiss()
                        onEdit()
                    }
            )
            ListItem(
                headlineContent = {
                    Text("Delete task", color = MaterialTheme.colorScheme.error)
                },
                leadingContent = {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onDismiss()
                        onDelete()
                    }
            )
        }
    }
}
