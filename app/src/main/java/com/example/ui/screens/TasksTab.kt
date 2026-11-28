package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PROJECT_ID_ALL
import com.example.model.PROJECT_ID_INBOX
import com.example.model.Project
import com.example.model.ProjectColor
import com.example.model.TaskItem
import com.example.model.TaskPriority
import com.example.model.TaskSortOption
import com.example.ui.components.SwipeableTaskCard
import com.example.ui.theme.LocalIsDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksTab(
    projects: List<Project>,
    tasks: List<TaskItem>,
    selectedProjectId: String,
    searchQuery: String,
    sortOption: TaskSortOption,
    showCompleted: Boolean,
    isRefreshing: Boolean,
    hasNotificationPermission: Boolean,
    onRefresh: () -> Unit,
    onSelectProject: (String) -> Unit,
    onSelectSort: (TaskSortOption) -> Unit,
    onToggleShowCompleted: () -> Unit,
    onToggleTaskComplete: (TaskItem) -> Unit,
    onDeleteTask: (TaskItem) -> Unit,
    onEditTask: (TaskItem) -> Unit,
    onLongPressTask: (TaskItem) -> Unit,
    onCreateProject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    val projectsById = remember(projects) { projects.associateBy { it.id } }

    var permissionBannerDismissed by remember { mutableStateOf(false) }
    var permissionGranted by remember { mutableStateOf(hasNotificationPermission) }
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
    }

    val filteredTasks = remember(tasks, selectedProjectId, searchQuery, sortOption) {
        val q = searchQuery.trim().lowercase()
        val matching = tasks.filter { task ->
            val projectMatch = when (selectedProjectId) {
                PROJECT_ID_ALL -> true
                PROJECT_ID_INBOX -> task.projectId == PROJECT_ID_INBOX || task.projectId !in projectsById
                else -> task.projectId == selectedProjectId
            }
            val queryMatch = q.isEmpty() ||
                task.title.lowercase().contains(q) ||
                task.notes.lowercase().contains(q)
            projectMatch && queryMatch
        }

        val comparator = when (sortOption) {
            TaskSortOption.DUE_DATE -> compareBy<TaskItem>(
                { it.dueAtEpochMillis == null },
                { it.dueAtEpochMillis ?: Long.MAX_VALUE },
                { -TaskPriority.fromRaw(it.priority).ordinal },
            )
            TaskSortOption.PRIORITY -> compareBy<TaskItem>(
                { -TaskPriority.fromRaw(it.priority).ordinal },
                { it.dueAtEpochMillis == null },
                { it.dueAtEpochMillis ?: Long.MAX_VALUE },
            )
            TaskSortOption.RECENT -> compareByDescending<TaskItem> {
                it.createdAt?.toDate()?.time ?: 0L
            }
        }
        matching.sortedWith(comparator)
    }

    val activeTasks = remember(filteredTasks) { filteredTasks.filter { !it.completed } }
    val completedTasks = remember(filteredTasks) { filteredTasks.filter { it.completed } }

    val activeCountsByProject = remember(tasks, projectsById) {
        tasks.filter { !it.completed }.groupingBy {
            if (it.projectId in projectsById) it.projectId else PROJECT_ID_INBOX
        }.eachCount()
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Horizontal project filter rail
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item(key = PROJECT_ID_ALL) {
                val totalActive = tasks.count { !it.completed }
                FilterChip(
                    selected = selectedProjectId == PROJECT_ID_ALL,
                    onClick = { onSelectProject(PROJECT_ID_ALL) },
                    label = {
                        Text(
                            if (totalActive > 0) "${stringResource(R.string.project_all)} · $totalActive"
                            else stringResource(R.string.project_all)
                        )
                    },
                    modifier = Modifier.testTag("filter_project_all")
                )
            }

            item(key = PROJECT_ID_INBOX) {
                val inboxCount = activeCountsByProject[PROJECT_ID_INBOX] ?: 0
                FilterChip(
                    selected = selectedProjectId == PROJECT_ID_INBOX,
                    onClick = { onSelectProject(PROJECT_ID_INBOX) },
                    label = {
                        Text(
                            if (inboxCount > 0) "${stringResource(R.string.project_inbox)} · $inboxCount"
                            else stringResource(R.string.project_inbox)
                        )
                    },
                    modifier = Modifier.testTag("filter_project_inbox")
                )
            }

            items(projects, key = { it.id }) { project ->
                val count = activeCountsByProject[project.id] ?: 0
                val dotColor = ProjectColor.fromKey(project.colorKey).resolve(isDark)
                FilterChip(
                    selected = selectedProjectId == project.id,
                    onClick = { onSelectProject(project.id) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    },
                    label = {
                        Text(if (count > 0) "${project.name} · $count" else project.name)
                    },
                    modifier = Modifier.testTag("filter_project_${project.id}")
                )
            }

            item(key = "add_project_chip") {
                FilterChip(
                    selected = false,
                    onClick = onCreateProject,
                    leadingIcon = {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Project") },
                    modifier = Modifier.testTag("chip_add_project")
                )
            }
        }

        // Notification permission banner on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionGranted && !permissionBannerDismissed) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.notification_permission_banner),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    ) {
                        Text(stringResource(R.string.enable_notifications))
                    }
                    TextButton(onClick = { permissionBannerDismissed = true }) {
                        Text("Later")
                    }
                }
            }
        }

        // Sort & Gesture hint bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Rounded.Swipe,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Swipe right done · left delete · hold options",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            var sortMenuExpanded by remember { mutableStateOf(false) }
            Box {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { sortMenuExpanded = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort tasks",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = sortOption.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    TaskSortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                onSelectSort(option)
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            if (activeTasks.isEmpty() && completedTasks.isEmpty()) {
                EmptyTasksState(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (activeTasks.isNotEmpty()) {
                        item(key = "header_active") {
                            Text(
                                text = "${stringResource(R.string.upcoming_section)} (${activeTasks.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }

                        items(activeTasks, key = { it.id }) { task ->
                            SwipeableTaskCard(
                                task = task,
                                project = projectsById[task.projectId],
                                showProjectChip = selectedProjectId == PROJECT_ID_ALL,
                                onToggleComplete = { onToggleTaskComplete(task) },
                                onDelete = { onDeleteTask(task) },
                                onEdit = { onEditTask(task) },
                                onLongPress = { onLongPressTask(task) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }

                    if (completedTasks.isNotEmpty()) {
                        item(key = "header_completed") {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleShowCompleted() }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${stringResource(R.string.completed_section)} (${completedTasks.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(
                                    imageVector = if (showCompleted) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (showCompleted) "Collapse completed" else "Expand completed",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (showCompleted) {
                            items(completedTasks, key = { it.id }) { task ->
                                SwipeableTaskCard(
                                    task = task,
                                    project = projectsById[task.projectId],
                                    showProjectChip = selectedProjectId == PROJECT_ID_ALL,
                                    onToggleComplete = { onToggleTaskComplete(task) },
                                    onDelete = { onDeleteTask(task) },
                                    onEdit = { onEditTask(task) },
                                    onLongPress = { onLongPressTask(task) },
                                    modifier = Modifier.animateItem()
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
private fun EmptyTasksState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_tasks),
            contentDescription = "Empty task workspace illustration",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = 210.dp, height = 158.dp)
                .clip(RoundedCornerShape(22.dp))
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.empty_tasks_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_tasks_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
