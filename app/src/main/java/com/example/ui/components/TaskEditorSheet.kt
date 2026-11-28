package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PROJECT_ID_INBOX
import com.example.model.Project
import com.example.model.ProjectColor
import com.example.model.RecurrenceRule
import com.example.model.TaskItem
import com.example.model.TaskPriority
import com.example.ui.theme.LocalIsDarkTheme
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    existingTask: TaskItem?,
    defaultProjectId: String,
    projects: List<Project>,
    hasNotificationPermission: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        projectId: String,
        projectName: String,
        title: String,
        notes: String,
        priority: TaskPriority,
        recurrence: RecurrenceRule,
        dueAtEpochMillis: Long?,
        reminderAtEpochMillis: Long?,
    ) -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(existingTask?.title.orEmpty()) }
    var notes by remember { mutableStateOf(existingTask?.notes.orEmpty()) }
    var selectedProjectId by remember {
        mutableStateOf(
            existingTask?.projectId ?: defaultProjectId.takeIf { it != "all" } ?: PROJECT_ID_INBOX
        )
    }
    var priority by remember { mutableStateOf(TaskPriority.fromRaw(existingTask?.priority)) }
    var recurrence by remember { mutableStateOf(RecurrenceRule.fromRaw(existingTask?.recurrence)) }
    var dueAtMillis by remember { mutableStateOf(existingTask?.dueAtEpochMillis) }
    var reminderAtMillis by remember { mutableStateOf(existingTask?.reminderAtEpochMillis) }
    var titleError by remember { mutableStateOf(false) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showDueTimePicker by remember { mutableStateOf(false) }
    var showReminderTimePicker by remember { mutableStateOf(false) }
    var pendingPickedDateMillis by remember { mutableStateOf<Long?>(null) }

    var permissionGranted by remember { mutableStateOf(hasNotificationPermission) }
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionGranted) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(if (existingTask == null) R.string.new_task else R.string.edit_task),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it.take(200)
                    if (titleError && it.isNotBlank()) titleError = false
                },
                label = { Text(stringResource(R.string.task_title_label)) },
                placeholder = { Text(stringResource(R.string.task_title_hint)) },
                isError = titleError,
                supportingText = if (titleError) {
                    { Text("Please enter a task title") }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_title_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(2000) },
                label = { Text(stringResource(R.string.task_notes_label)) },
                placeholder = { Text(stringResource(R.string.task_notes_hint)) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_notes_input")
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Project selection
            SectionLabel(label = stringResource(R.string.task_project_label))
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedProjectId == PROJECT_ID_INBOX,
                    onClick = { selectedProjectId = PROJECT_ID_INBOX },
                    label = { Text(stringResource(R.string.project_inbox)) },
                    modifier = Modifier.testTag("editor_project_inbox")
                )
                projects.forEach { project ->
                    val dotColor = ProjectColor.fromKey(project.colorKey).resolve(isDark)
                    FilterChip(
                        selected = selectedProjectId == project.id,
                        onClick = { selectedProjectId = project.id },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        },
                        label = { Text(project.name) },
                        modifier = Modifier.testTag("editor_project_${project.id}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Priority selection
            SectionLabel(label = stringResource(R.string.task_priority_label))
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskPriority.entries.forEach { item ->
                    FilterChip(
                        selected = priority == item,
                        onClick = { priority = item },
                        label = { Text(item.label) },
                        modifier = Modifier.testTag("editor_priority_${item.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Due Date presets + custom picker
            SectionLabel(
                label = stringResource(R.string.task_due_date_label),
                trailingValue = dueAtMillis?.let { DateFormatUtils.formatDueDate(it) }
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = false,
                    onClick = {
                        dueAtMillis = DateFormatUtils.todayAt(18, 0)
                    },
                    label = { Text("Today 6 PM") },
                    modifier = Modifier.testTag("due_preset_today")
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        dueAtMillis = DateFormatUtils.tomorrowAt(9, 0)
                    },
                    label = { Text("Tomorrow 9 AM") },
                    modifier = Modifier.testTag("due_preset_tomorrow")
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        dueAtMillis = DateFormatUtils.nextWeekAt(9, 0)
                    },
                    label = { Text("Next week") },
                    modifier = Modifier.testTag("due_preset_next_week")
                )
                FilterChip(
                    selected = false,
                    onClick = { showDatePicker = true },
                    leadingIcon = {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Pick date") },
                    modifier = Modifier.testTag("due_pick_date")
                )
                if (dueAtMillis != null) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            dueAtMillis = null
                        },
                        label = { Text("Clear") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Push Reminder presets + custom picker
            SectionLabel(
                label = stringResource(R.string.task_reminder_label),
                trailingValue = reminderAtMillis?.let { DateFormatUtils.formatReminderTime(it) } ?: "Off"
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (dueAtMillis != null) {
                    FilterChip(
                        selected = reminderAtMillis != null && reminderAtMillis == dueAtMillis,
                        onClick = {
                            requestNotificationPermissionIfNeeded()
                            reminderAtMillis = dueAtMillis
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("At due time") }
                    )
                    FilterChip(
                        selected = reminderAtMillis != null && reminderAtMillis == dueAtMillis!! - 15 * 60_000L,
                        onClick = {
                            requestNotificationPermissionIfNeeded()
                            reminderAtMillis = (dueAtMillis!! - 15 * 60_000L).coerceAtLeast(System.currentTimeMillis() + 60_000L)
                        },
                        label = { Text("15m before") }
                    )
                    FilterChip(
                        selected = reminderAtMillis != null && reminderAtMillis == dueAtMillis!! - 60 * 60_000L,
                        onClick = {
                            requestNotificationPermissionIfNeeded()
                            reminderAtMillis = (dueAtMillis!! - 60 * 60_000L).coerceAtLeast(System.currentTimeMillis() + 60_000L)
                        },
                        label = { Text("1h before") }
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = {
                        requestNotificationPermissionIfNeeded()
                        showReminderTimePicker = true
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Custom time") },
                    modifier = Modifier.testTag("reminder_custom_time")
                )
                if (reminderAtMillis != null) {
                    FilterChip(
                        selected = false,
                        onClick = { reminderAtMillis = null },
                        label = { Text("Off") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Recurrence selector
            SectionLabel(label = stringResource(R.string.task_recurrence_label))
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RecurrenceRule.entries.forEach { rule ->
                    FilterChip(
                        selected = recurrence == rule,
                        onClick = {
                            recurrence = rule
                            if (rule != RecurrenceRule.NONE && dueAtMillis == null) {
                                dueAtMillis = DateFormatUtils.todayAt(9, 0)
                            }
                        },
                        leadingIcon = if (rule != RecurrenceRule.NONE) {
                            { Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(15.dp)) }
                        } else null,
                        label = { Text(rule.label) },
                        modifier = Modifier.testTag("recurrence_${rule.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isEmpty()) {
                        titleError = true
                        return@Button
                    }
                    val projectName = projects.firstOrNull { it.id == selectedProjectId }?.name
                        ?: "Inbox"
                    onSave(
                        selectedProjectId,
                        projectName,
                        trimmed,
                        notes.trim(),
                        priority,
                        recurrence,
                        dueAtMillis,
                        reminderAtMillis,
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_task_button")
            ) {
                Text(
                    text = stringResource(R.string.save_task),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = dueAtMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingPickedDateMillis = datePickerState.selectedDateMillis
                        showDatePicker = false
                        if (pendingPickedDateMillis != null) {
                            showDueTimePicker = true
                        }
                    }
                ) { Text("Next") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDueTimePicker) {
        val cal = Calendar.getInstance().apply {
            dueAtMillis?.let { timeInMillis = it }
        }
        val timeState = rememberTimePickerState(
            initialHour = if (dueAtMillis != null) cal.get(Calendar.HOUR_OF_DAY) else 9,
            initialMinute = if (dueAtMillis != null) cal.get(Calendar.MINUTE) else 0,
        )
        AlertDialog(
            onDismissRequest = { showDueTimePicker = false },
            title = { Text("Select due time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val dateBase = pendingPickedDateMillis ?: dueAtMillis ?: System.currentTimeMillis()
                        dueAtMillis = DateFormatUtils.combineDateAndTime(
                            dateBase,
                            timeState.hour,
                            timeState.minute
                        )
                        showDueTimePicker = false
                    }
                ) { Text("Set") }
            },
            dismissButton = {
                TextButton(onClick = { showDueTimePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showReminderTimePicker) {
        val cal = Calendar.getInstance().apply {
            (reminderAtMillis ?: dueAtMillis)?.let { timeInMillis = it }
        }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
        )
        AlertDialog(
            onDismissRequest = { showReminderTimePicker = false },
            title = { Text("Select reminder time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val baseDate = dueAtMillis ?: System.currentTimeMillis()
                        var candidate = DateFormatUtils.combineDateAndTime(
                            baseDate,
                            timeState.hour,
                            timeState.minute
                        )
                        if (candidate <= System.currentTimeMillis()) {
                            candidate += 24 * 60 * 60 * 1000L
                        }
                        reminderAtMillis = candidate
                        showReminderTimePicker = false
                    }
                ) { Text("Set Reminder") }
            },
            dismissButton = {
                TextButton(onClick = { showReminderTimePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(
    label: String,
    trailingValue: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (trailingValue != null) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            ) {
                Text(
                    text = trailingValue,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}
