package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.PROJECT_ID_ALL
import com.example.model.PROJECT_ID_INBOX
import com.example.model.Project
import com.example.model.SyncStatus
import com.example.model.TaskItem
import com.example.model.ThemeMode
import com.example.model.UiState
import com.example.ui.components.ProjectEditorSheet
import com.example.ui.components.QuickActionsSheet
import com.example.ui.components.SettingsSheet
import com.example.ui.components.TaskEditorSheet
import com.example.ui.theme.AmberWarningDark
import com.example.ui.theme.AmberWarningLight
import com.example.ui.theme.EmeraldSuccessDark
import com.example.ui.theme.EmeraldSuccessLight
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.viewmodel.TaskflowViewModel

enum class HomeTab {
    TASKS,
    PROJECTS,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskflowHomeScreen(
    viewModel: TaskflowViewModel,
    userDisplayName: String?,
    userEmail: String?,
    onSignOut: () -> Unit,
) {
    val projectsUiState by viewModel.projectsState.collectAsStateWithLifecycle()
    val tasksUiState by viewModel.tasksWithSyncState.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val showCompleted by viewModel.showCompleted.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

    val isDark = LocalIsDarkTheme.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(HomeTab.TASKS) }
    var searchExpanded by remember { mutableStateOf(false) }

    var taskSheetTarget by remember { mutableStateOf<TaskItem?>(null) }
    var showTaskSheet by remember { mutableStateOf(false) }

    var projectSheetTarget by remember { mutableStateOf<Project?>(null) }
    var showProjectSheet by remember { mutableStateOf(false) }

    var quickActionTask by remember { mutableStateOf<TaskItem?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = searchExpanded) {
        searchExpanded = false
        viewModel.updateSearchQuery("")
    }

    BackHandler(enabled = !searchExpanded && currentTab == HomeTab.PROJECTS) {
        currentTab = HomeTab.TASKS
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.actionLabel,
                duration = if (event.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                event.onAction?.invoke()
            }
        }
    }

    val projects = (projectsUiState as? UiState.Success)?.data.orEmpty()
    val tasksAndSync = (tasksUiState as? UiState.Success)?.data
    val tasks = tasksAndSync?.first.orEmpty()
    val syncStatus = tasksAndSync?.second ?: SyncStatus.SYNCING
    val projectsById = remember(projects) { projects.associateBy { it.id } }

    val topBarTitle = when (currentTab) {
        HomeTab.PROJECTS -> stringResource(R.string.tab_projects)
        HomeTab.TASKS -> when (selectedProjectId) {
            PROJECT_ID_ALL -> stringResource(R.string.app_name)
            PROJECT_ID_INBOX -> stringResource(R.string.project_inbox)
            else -> projectsById[selectedProjectId]?.name ?: stringResource(R.string.app_name)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 700.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                        ),
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = topBarTitle,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                CloudSyncBadge(syncStatus = syncStatus, isDark = isDark)
                            }
                        },
                        actions = {
                            if (currentTab == HomeTab.TASKS) {
                                IconButton(
                                    onClick = {
                                        searchExpanded = !searchExpanded
                                        if (!searchExpanded) viewModel.updateSearchQuery("")
                                    },
                                    modifier = Modifier.testTag("search_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                        contentDescription = "Search tasks"
                                    )
                                }
                            }
                            IconButton(
                                onClick = { viewModel.cycleQuickDarkMode(isDark) },
                                modifier = Modifier.testTag("dark_mode_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = "Toggle dark mode"
                                )
                            }
                            IconButton(
                                onClick = { showSettingsSheet = true },
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Settings and account"
                                )
                            }
                        }
                    )

                    AnimatedVisibility(visible = searchExpanded && currentTab == HomeTab.TASKS) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = viewModel::updateSearchQuery,
                            placeholder = { Text("Search tasks or notes…") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .testTag("search_tasks_input")
                        )
                    }
                }
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        NavigationBarItem(
                            selected = currentTab == HomeTab.TASKS,
                            onClick = { currentTab = HomeTab.TASKS },
                            icon = { Icon(Icons.Rounded.TaskAlt, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_tasks)) },
                            modifier = Modifier.testTag("nav_tab_tasks")
                        )
                        NavigationBarItem(
                            selected = currentTab == HomeTab.PROJECTS,
                            onClick = { currentTab = HomeTab.PROJECTS },
                            icon = { Icon(Icons.Rounded.FolderCopy, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_projects)) },
                            modifier = Modifier.testTag("nav_tab_projects")
                        )
                    }
                }
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        if (currentTab == HomeTab.TASKS) {
                            taskSheetTarget = null
                            showTaskSheet = true
                        } else {
                            projectSheetTarget = null
                            showProjectSheet = true
                        }
                    },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = {
                        Text(
                            if (currentTab == HomeTab.TASKS) stringResource(R.string.new_task)
                            else stringResource(R.string.new_project)
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("primary_fab")
                )
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        NavigationRailItem(
                            selected = currentTab == HomeTab.TASKS,
                            onClick = { currentTab = HomeTab.TASKS },
                            icon = { Icon(Icons.Rounded.TaskAlt, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_tasks)) }
                        )
                        NavigationRailItem(
                            selected = currentTab == HomeTab.PROJECTS,
                            onClick = { currentTab = HomeTab.PROJECTS },
                            icon = { Icon(Icons.Rounded.FolderCopy, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_projects)) }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxSize()) {
                        when {
                            tasksUiState is UiState.Loading || projectsUiState is UiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                            tasksUiState is UiState.Error -> {
                                ErrorStateCard(
                                    message = (tasksUiState as UiState.Error).message,
                                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                                )
                            }
                            projectsUiState is UiState.Error -> {
                                ErrorStateCard(
                                    message = (projectsUiState as UiState.Error).message,
                                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                                )
                            }
                            currentTab == HomeTab.TASKS -> {
                                TasksTab(
                                    projects = projects,
                                    tasks = tasks,
                                    selectedProjectId = selectedProjectId,
                                    searchQuery = searchQuery,
                                    sortOption = sortOption,
                                    showCompleted = showCompleted,
                                    isRefreshing = isRefreshing,
                                    hasNotificationPermission = viewModel.hasNotificationPermission(),
                                    onRefresh = viewModel::refresh,
                                    onSelectProject = viewModel::selectProject,
                                    onSelectSort = viewModel::updateSortOption,
                                    onToggleShowCompleted = viewModel::toggleShowCompleted,
                                    onToggleTaskComplete = { task ->
                                        viewModel.toggleTaskCompletion(task, projectsById)
                                    },
                                    onDeleteTask = { task ->
                                        viewModel.deleteTask(task, projectsById.keys)
                                    },
                                    onEditTask = { task ->
                                        taskSheetTarget = task
                                        showTaskSheet = true
                                    },
                                    onLongPressTask = { task ->
                                        quickActionTask = task
                                    },
                                    onCreateProject = {
                                        projectSheetTarget = null
                                        showProjectSheet = true
                                    }
                                )
                            }
                            else -> {
                                ProjectsTab(
                                    projects = projects,
                                    tasks = tasks,
                                    onOpenProject = { projectId ->
                                        viewModel.selectProject(projectId)
                                        currentTab = HomeTab.TASKS
                                    },
                                    onEditProject = { proj ->
                                        projectSheetTarget = proj
                                        showProjectSheet = true
                                    },
                                    onCreateProject = {
                                        projectSheetTarget = null
                                        showProjectSheet = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTaskSheet) {
        TaskEditorSheet(
            existingTask = taskSheetTarget,
            defaultProjectId = selectedProjectId,
            projects = projects,
            hasNotificationPermission = viewModel.hasNotificationPermission(),
            onDismiss = { showTaskSheet = false },
            onSave = { projectId, projectName, title, notes, priority, recurrence, dueAt, reminderAt ->
                viewModel.saveTask(
                    existingTask = taskSheetTarget,
                    projectId = projectId,
                    projectName = projectName,
                    title = title,
                    notes = notes,
                    priority = priority,
                    recurrence = recurrence,
                    dueAtEpochMillis = dueAt,
                    reminderAtEpochMillis = reminderAt,
                    onDone = { showTaskSheet = false }
                )
            }
        )
    }

    if (showProjectSheet) {
        val editing = projectSheetTarget
        ProjectEditorSheet(
            existingProject = editing,
            onDismiss = { showProjectSheet = false },
            onSave = { name, color, icon ->
                viewModel.saveProject(
                    existingProject = editing,
                    name = name,
                    color = color,
                    icon = icon,
                    currentProjectCount = projects.size,
                    onDone = { showProjectSheet = false }
                )
            },
            onDelete = if (editing != null) {
                {
                    showProjectSheet = false
                    viewModel.deleteProject(editing)
                }
            } else null
        )
    }

    quickActionTask?.let { target ->
        val projectName = projectsById[target.projectId]?.name ?: "Inbox"
        QuickActionsSheet(
            task = target,
            projects = projects,
            onDismiss = { quickActionTask = null },
            onReschedule = { dueMillis, reminderMillis ->
                viewModel.rescheduleTask(target, dueMillis, reminderMillis, projectName)
            },
            onMoveToProject = { targetProjId, targetProjName ->
                viewModel.moveTaskToProject(target, targetProjId, targetProjName)
            },
            onEdit = {
                taskSheetTarget = target
                showTaskSheet = true
            },
            onDelete = {
                viewModel.deleteTask(target, projectsById.keys)
            }
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            displayName = userDisplayName,
            email = userEmail,
            themeMode = themeMode,
            hasNotificationPermission = viewModel.hasNotificationPermission(),
            onSelectThemeMode = viewModel::setThemeMode,
            onSendTestNotification = viewModel::sendTestNotification,
            onSignOut = onSignOut,
            onDismiss = { showSettingsSheet = false }
        )
    }
}

@Composable
private fun CloudSyncBadge(syncStatus: SyncStatus, isDark: Boolean) {
    val (icon, label, color) = when (syncStatus) {
        SyncStatus.SYNCED -> Triple(
            Icons.Rounded.CloudDone,
            stringResource(R.string.sync_status_synced),
            if (isDark) EmeraldSuccessDark else EmeraldSuccessLight
        )
        SyncStatus.SYNCING -> Triple(
            Icons.Rounded.CloudSync,
            stringResource(R.string.sync_status_syncing),
            if (isDark) AmberWarningDark else AmberWarningLight
        )
        SyncStatus.OFFLINE -> Triple(
            Icons.Rounded.CloudOff,
            stringResource(R.string.sync_status_offline),
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.14f),
        modifier = Modifier.testTag("cloud_sync_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
        }
    }
}

@Composable
private fun ErrorStateCard(message: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sync issue",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
