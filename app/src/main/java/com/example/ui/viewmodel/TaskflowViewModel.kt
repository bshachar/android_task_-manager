package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TaskRepository
import com.example.data.ThemePreferencesRepository
import com.example.model.PROJECT_ID_ALL
import com.example.model.PROJECT_ID_INBOX
import com.example.model.Project
import com.example.model.ProjectColor
import com.example.model.ProjectIcon
import com.example.model.RecurrenceRule
import com.example.model.SyncStatus
import com.example.model.TaskItem
import com.example.model.TaskPriority
import com.example.model.TaskSortOption
import com.example.model.ThemeMode
import com.example.model.UiState
import com.example.notifications.TaskReminderScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SnackbarEvent(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

class TaskflowViewModel(
    private val repository: TaskRepository,
    private val reminderScheduler: TaskReminderScheduler,
    private val prefsRepository: ThemePreferencesRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _selectedProjectId = MutableStateFlow(PROJECT_ID_ALL)
    val selectedProjectId: StateFlow<String> = _selectedProjectId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(TaskSortOption.DUE_DATE)
    val sortOption: StateFlow<TaskSortOption> = _sortOption.asStateFlow()

    private val _showCompleted = MutableStateFlow(true)
    val showCompleted: StateFlow<Boolean> = _showCompleted.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<SnackbarEvent>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<SnackbarEvent> = _snackbarEvents.asSharedFlow()

    val themeMode: StateFlow<ThemeMode> = prefsRepository.themeMode
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ThemeMode.SYSTEM,
        )

    val projectsState: StateFlow<UiState<List<Project>>> = repository.observeProjects(currentUserId)
        .map<List<Project>, UiState<List<Project>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing projects", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load projects"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val tasksWithSyncState: StateFlow<UiState<Pair<List<TaskItem>, SyncStatus>>> =
        repository.observeTasksWithSync(currentUserId)
            .map<Pair<List<TaskItem>, SyncStatus>, UiState<Pair<List<TaskItem>, SyncStatus>>> {
                UiState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing tasks", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync tasks"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    init {
        viewModelScope.launch {
            if (!prefsRepository.hasSeededStarterProjects(currentUserId)) {
                repository.seedStarterProjects(currentUserId)
            }
        }

        // Keep local alarm reminders aligned with cloud-synced tasks
        viewModelScope.launch {
            combine(tasksWithSyncState, projectsState) { tasksUi, projectsUi ->
                tasksUi to projectsUi
            }.collect { (tasksUi, projectsUi) ->
                if (tasksUi is UiState.Success && projectsUi is UiState.Success) {
                    val projectMap = projectsUi.data.associateBy { it.id }
                    reminderScheduler.syncReminders(tasksUi.data.first, projectMap)
                }
            }
        }
    }

    fun selectProject(projectId: String) {
        _selectedProjectId.value = projectId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSortOption(option: TaskSortOption) {
        _sortOption.value = option
    }

    fun toggleShowCompleted() {
        _showCompleted.value = !_showCompleted.value
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefsRepository.setThemeMode(mode)
        }
    }

    fun cycleQuickDarkMode(currentlyDark: Boolean) {
        setThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
    }

    fun refresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            delay(450L)
            _isRefreshing.value = false
        }
    }

    fun saveProject(
        existingProject: Project?,
        name: String,
        color: ProjectColor,
        icon: ProjectIcon,
        currentProjectCount: Int,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            val result = if (existingProject == null) {
                repository.createProject(
                    userId = currentUserId,
                    name = name,
                    color = color,
                    icon = icon,
                    sortOrder = currentProjectCount.toLong(),
                ).map { }
            } else {
                repository.updateProject(
                    userId = currentUserId,
                    projectId = existingProject.id,
                    name = name,
                    color = color,
                    icon = icon,
                )
            }
            result.onSuccess {
                onDone()
                _snackbarEvents.emit(
                    SnackbarEvent(
                        if (existingProject == null) "Project \"$name\" created" else "Project updated"
                    )
                )
            }.onFailure { err ->
                _snackbarEvents.emit(
                    SnackbarEvent(err.localizedMessage ?: "Couldn't save project")
                )
            }
        }
    }

    fun deleteProject(project: Project) {
        viewModelScope.launch {
            if (_selectedProjectId.value == project.id) {
                _selectedProjectId.value = PROJECT_ID_ALL
            }
            repository.deleteProjectAndReassignTasks(currentUserId, project.id)
                .onSuccess {
                    _snackbarEvents.emit(
                        SnackbarEvent("Deleted \"${project.name}\" · tasks moved to Inbox")
                    )
                }
                .onFailure { err ->
                    _snackbarEvents.emit(
                        SnackbarEvent(err.localizedMessage ?: "Couldn't delete project")
                    )
                }
        }
    }

    fun saveTask(
        existingTask: TaskItem?,
        projectId: String,
        projectName: String,
        title: String,
        notes: String,
        priority: TaskPriority,
        recurrence: RecurrenceRule,
        dueAtEpochMillis: Long?,
        reminderAtEpochMillis: Long?,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            if (existingTask == null) {
                repository.createTask(
                    userId = currentUserId,
                    projectId = projectId,
                    title = title,
                    notes = notes,
                    priority = priority,
                    recurrence = recurrence,
                    dueAtEpochMillis = dueAtEpochMillis,
                    reminderAtEpochMillis = reminderAtEpochMillis,
                ).onSuccess { createdTask ->
                    reminderScheduler.scheduleReminder(createdTask, projectName)
                    onDone()
                }.onFailure { err ->
                    _snackbarEvents.emit(
                        SnackbarEvent(err.localizedMessage ?: "Couldn't create task")
                    )
                }
            } else {
                repository.updateTask(
                    userId = currentUserId,
                    taskId = existingTask.id,
                    projectId = projectId,
                    title = title,
                    notes = notes,
                    priority = priority,
                    recurrence = recurrence,
                    dueAtEpochMillis = dueAtEpochMillis,
                    reminderAtEpochMillis = reminderAtEpochMillis,
                ).onSuccess {
                    val updatedPreview = existingTask.copy(
                        projectId = projectId,
                        title = title,
                        notes = notes,
                        priority = priority.name,
                        recurrence = recurrence.name,
                        dueAtEpochMillis = dueAtEpochMillis,
                        reminderAtEpochMillis = reminderAtEpochMillis,
                    )
                    reminderScheduler.scheduleReminder(updatedPreview, projectName)
                    onDone()
                }.onFailure { err ->
                    _snackbarEvents.emit(
                        SnackbarEvent(err.localizedMessage ?: "Couldn't update task")
                    )
                }
            }
        }
    }

    fun toggleTaskCompletion(task: TaskItem, projectsById: Map<String, Project>) {
        viewModelScope.launch {
            repository.toggleTaskCompletion(currentUserId, task)
                .onSuccess { spawnedNextTask ->
                    if (!task.completed) {
                        reminderScheduler.cancelReminder(task.id)
                    } else {
                        val projName = projectsById[task.projectId]?.name ?: "Inbox"
                        reminderScheduler.scheduleReminder(task.copy(completed = false), projName)
                    }
                    if (spawnedNextTask != null) {
                        val projName = projectsById[spawnedNextTask.projectId]?.name ?: "Inbox"
                        reminderScheduler.scheduleReminder(spawnedNextTask, projName)
                        _snackbarEvents.emit(
                            SnackbarEvent(
                                message = "Completed · Next ${RecurrenceRule.fromRaw(task.recurrence).shortLabel.lowercase()} task scheduled",
                            )
                        )
                    } else if (!task.completed) {
                        _snackbarEvents.emit(
                            SnackbarEvent(
                                message = "Completed \"${task.title}\"",
                                actionLabel = "Undo",
                                onAction = {
                                    viewModelScope.launch {
                                        repository.toggleTaskCompletion(
                                            currentUserId,
                                            task.copy(completed = true)
                                        )
                                    }
                                }
                            )
                        )
                    }
                }
                .onFailure { err ->
                    _snackbarEvents.emit(
                        SnackbarEvent(err.localizedMessage ?: "Couldn't update task")
                    )
                }
        }
    }

    fun rescheduleTask(task: TaskItem, newDueMillis: Long?, newReminderMillis: Long?, projectName: String) {
        viewModelScope.launch {
            repository.updateTask(
                userId = currentUserId,
                taskId = task.id,
                projectId = task.projectId,
                title = task.title,
                notes = task.notes,
                priority = TaskPriority.fromRaw(task.priority),
                recurrence = RecurrenceRule.fromRaw(task.recurrence),
                dueAtEpochMillis = newDueMillis,
                reminderAtEpochMillis = newReminderMillis,
            ).onSuccess {
                reminderScheduler.scheduleReminder(
                    task.copy(dueAtEpochMillis = newDueMillis, reminderAtEpochMillis = newReminderMillis),
                    projectName
                )
                _snackbarEvents.emit(SnackbarEvent("Task rescheduled"))
            }.onFailure { err ->
                _snackbarEvents.emit(SnackbarEvent(err.localizedMessage ?: "Couldn't reschedule"))
            }
        }
    }

    fun moveTaskToProject(task: TaskItem, targetProjectId: String, targetProjectName: String) {
        viewModelScope.launch {
            repository.updateTask(
                userId = currentUserId,
                taskId = task.id,
                projectId = targetProjectId,
                title = task.title,
                notes = task.notes,
                priority = TaskPriority.fromRaw(task.priority),
                recurrence = RecurrenceRule.fromRaw(task.recurrence),
                dueAtEpochMillis = task.dueAtEpochMillis,
                reminderAtEpochMillis = task.reminderAtEpochMillis,
            ).onSuccess {
                _snackbarEvents.emit(SnackbarEvent("Moved to $targetProjectName"))
            }.onFailure { err ->
                _snackbarEvents.emit(SnackbarEvent(err.localizedMessage ?: "Couldn't move task"))
            }
        }
    }

    fun deleteTask(task: TaskItem, validProjectIds: Set<String>) {
        viewModelScope.launch {
            reminderScheduler.cancelReminder(task.id)
            repository.deleteTask(currentUserId, task.id)
                .onSuccess {
                    _snackbarEvents.emit(
                        SnackbarEvent(
                            message = "Deleted \"${task.title}\"",
                            actionLabel = "Undo",
                            onAction = {
                                viewModelScope.launch {
                                    repository.restoreTask(currentUserId, task, validProjectIds)
                                }
                            }
                        )
                    )
                }
                .onFailure { err ->
                    _snackbarEvents.emit(
                        SnackbarEvent(err.localizedMessage ?: "Couldn't delete task")
                    )
                }
        }
    }

    fun sendTestNotification() {
        reminderScheduler.sendTestNotificationNow()
    }

    fun hasNotificationPermission(): Boolean = reminderScheduler.hasNotificationPermission()

    private companion object {
        const val TAG = "TaskflowVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
