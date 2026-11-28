package com.example.data

import android.content.Context
import com.example.R
import com.example.model.PROJECT_ID_INBOX
import com.example.model.Project
import com.example.model.ProjectColor
import com.example.model.ProjectIcon
import com.example.model.RecurrenceRule
import com.example.model.SyncStatus
import com.example.model.TaskItem
import com.example.model.TaskPriority
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TaskRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProjects(userId: String): Flow<List<Project>> {
        if (userId.isBlank()) return emptyFlow()
        val path = "users/$userId/projects"
        return db.collection("users").document(userId).collection("projects")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Project::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(compareBy<Project> { it.sortOrder }.thenBy { it.name.lowercase() })
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeTasksWithSync(userId: String): Flow<Pair<List<TaskItem>, SyncStatus>> {
        if (userId.isBlank()) return emptyFlow()
        val path = "users/$userId/tasks"
        return db.collection("users").document(userId).collection("tasks")
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val tasks = snapshot.toObjects(
                    TaskItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val syncStatus = when {
                    snapshot.metadata.hasPendingWrites() -> SyncStatus.SYNCING
                    snapshot.metadata.isFromCache -> SyncStatus.OFFLINE
                    else -> SyncStatus.SYNCED
                }
                tasks to syncStatus
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun seedStarterProjects(userId: String): Result<Unit> {
        val path = "users/$userId/projects"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val existing = db.collection("users").document(uid).collection("projects")
                .limit(1).get().await()
            if (!existing.isEmpty) return Result.success(Unit)

            val batch = db.batch()
            val projectsCol = db.collection("users").document(uid).collection("projects")
            val personalRef = projectsCol.document()
            batch.set(
                personalRef,
                mapOf(
                    "userId" to uid,
                    "name" to "Personal",
                    "colorKey" to ProjectColor.EMERALD.key,
                    "iconKey" to ProjectIcon.HOME.key,
                    "sortOrder" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val workRef = projectsCol.document()
            batch.set(
                workRef,
                mapOf(
                    "userId" to uid,
                    "name" to "Work",
                    "colorKey" to ProjectColor.COBALT.key,
                    "iconKey" to ProjectIcon.WORK.key,
                    "sortOrder" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createProject(
        userId: String,
        name: String,
        color: ProjectColor,
        icon: ProjectIcon,
        sortOrder: Long,
    ): Result<String> {
        var docPath = "users/$userId/projects"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Project name cannot be empty." }

            val docRef = db.collection("users").document(uid).collection("projects").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "colorKey" to color.key,
                "iconKey" to icon.key,
                "sortOrder" to sortOrder.coerceIn(0L, 1_000_000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProject(
        userId: String,
        projectId: String,
        name: String,
        color: ProjectColor,
        icon: ProjectIcon,
    ): Result<Unit> {
        var docPath = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(projectId.isNotBlank() && projectId != PROJECT_ID_INBOX) { "Invalid project ID." }
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Project name cannot be empty." }

            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "colorKey" to color.key,
                    "iconKey" to icon.key,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProjectAndReassignTasks(userId: String, projectId: String): Result<Unit> {
        var docPath = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(projectId.isNotBlank() && projectId != PROJECT_ID_INBOX) { "Invalid project ID." }

            val projectRef = db.collection("users").document(uid).collection("projects").document(projectId)
            docPath = projectRef.path
            val affectedTasks = db.collection("users").document(uid).collection("tasks")
                .whereEqualTo("projectId", projectId)
                .get()
                .await()

            val batch = db.batch()
            for (doc in affectedTasks.documents) {
                batch.update(
                    doc.reference,
                    mapOf(
                        "projectId" to PROJECT_ID_INBOX,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.delete(projectRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createTask(
        userId: String,
        projectId: String,
        title: String,
        notes: String,
        priority: TaskPriority,
        recurrence: RecurrenceRule,
        dueAtEpochMillis: Long?,
        reminderAtEpochMillis: Long?,
    ): Result<TaskItem> {
        var docPath = "users/$userId/tasks"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val cleanTitle = title.trim().take(200)
            require(cleanTitle.isNotEmpty()) { "Task title cannot be empty." }
            val cleanNotes = notes.trim().take(2000)
            val safeProjectId = projectId.ifBlank { PROJECT_ID_INBOX }

            val docRef = db.collection("users").document(uid).collection("tasks").document()
            docPath = docRef.path

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("projectId", safeProjectId)
                put("title", cleanTitle)
                put("notes", cleanNotes)
                put("completed", false)
                put("priority", priority.name)
                put("recurrence", recurrence.name)
                if (dueAtEpochMillis != null && dueAtEpochMillis >= 0L) {
                    put("dueAtEpochMillis", dueAtEpochMillis)
                }
                if (reminderAtEpochMillis != null && reminderAtEpochMillis >= 0L) {
                    put("reminderAtEpochMillis", reminderAtEpochMillis)
                }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            val created = TaskItem(
                id = docRef.id,
                userId = uid,
                projectId = safeProjectId,
                title = cleanTitle,
                notes = cleanNotes,
                completed = false,
                priority = priority.name,
                recurrence = recurrence.name,
                dueAtEpochMillis = dueAtEpochMillis,
                reminderAtEpochMillis = reminderAtEpochMillis,
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        userId: String,
        taskId: String,
        projectId: String,
        title: String,
        notes: String,
        priority: TaskPriority,
        recurrence: RecurrenceRule,
        dueAtEpochMillis: Long?,
        reminderAtEpochMillis: Long?,
    ): Result<Unit> {
        var docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(taskId.isNotBlank()) { "Task ID cannot be blank." }
            val cleanTitle = title.trim().take(200)
            require(cleanTitle.isNotEmpty()) { "Task title cannot be empty." }
            val cleanNotes = notes.trim().take(2000)
            val safeProjectId = projectId.ifBlank { PROJECT_ID_INBOX }

            val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
            docPath = docRef.path

            val updates = mapOf<String, Any>(
                "projectId" to safeProjectId,
                "title" to cleanTitle,
                "notes" to cleanNotes,
                "priority" to priority.name,
                "recurrence" to recurrence.name,
                "dueAtEpochMillis" to (dueAtEpochMillis?.coerceAtLeast(0L) ?: FieldValue.delete()),
                "reminderAtEpochMillis" to (reminderAtEpochMillis?.coerceAtLeast(0L) ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Toggles completion state. When completing a recurring task, atomically marks the
     * current task completed and schedules the next recurring occurrence in a WriteBatch.
     * Returns the newly generated next TaskItem if a recurring task was spawned, or null.
     */
    suspend fun toggleTaskCompletion(userId: String, task: TaskItem): Result<TaskItem?> {
        var docPath = "users/$userId/tasks/${task.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(task.id.isNotBlank()) { "Task ID cannot be blank." }

            val now = System.currentTimeMillis()
            val newCompleted = !task.completed
            val docRef = db.collection("users").document(uid).collection("tasks").document(task.id)
            docPath = docRef.path

            val rule = RecurrenceRule.fromRaw(task.recurrence)
            if (newCompleted && rule != RecurrenceRule.NONE) {
                val baseDue = task.dueAtEpochMillis ?: now
                val nextDue = rule.nextTimestamp(baseDue)
                val nextReminder = when {
                    task.reminderAtEpochMillis != null && task.dueAtEpochMillis != null -> {
                        val leadMillis = (task.dueAtEpochMillis - task.reminderAtEpochMillis).coerceAtLeast(0L)
                        (nextDue - leadMillis).coerceAtLeast(now + 60_000L)
                    }
                    task.reminderAtEpochMillis != null -> rule.nextTimestamp(task.reminderAtEpochMillis)
                    else -> null
                }

                val nextRef = db.collection("users").document(uid).collection("tasks").document()
                val batch = db.batch()
                batch.update(
                    docRef,
                    mapOf(
                        "completed" to true,
                        "completedAtEpochMillis" to now,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                val nextPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("projectId", task.projectId.ifBlank { PROJECT_ID_INBOX })
                    put("title", task.title.trim().take(200))
                    put("notes", task.notes.trim().take(2000))
                    put("completed", false)
                    put("priority", TaskPriority.fromRaw(task.priority).name)
                    put("recurrence", rule.name)
                    put("dueAtEpochMillis", nextDue)
                    if (nextReminder != null) {
                        put("reminderAtEpochMillis", nextReminder)
                    }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(nextRef, nextPayload)
                batch.commit().await()

                val nextTask = task.copy(
                    id = nextRef.id,
                    completed = false,
                    dueAtEpochMillis = nextDue,
                    reminderAtEpochMillis = nextReminder,
                    completedAtEpochMillis = null,
                )
                Result.success(nextTask)
            } else {
                val updates = mapOf<String, Any>(
                    "completed" to newCompleted,
                    "completedAtEpochMillis" to (if (newCompleted) now else FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        var docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(taskId.isNotBlank()) { "Task ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun restoreTask(userId: String, task: TaskItem, validProjectIds: Set<String>): Result<Unit> {
        var docPath = "users/$userId/tasks/${task.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val safeProjectId = if (task.projectId == PROJECT_ID_INBOX || task.projectId in validProjectIds) {
                task.projectId
            } else {
                PROJECT_ID_INBOX
            }
            val docRef = if (task.id.isNotBlank()) {
                db.collection("users").document(uid).collection("tasks").document(task.id)
            } else {
                db.collection("users").document(uid).collection("tasks").document()
            }
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("projectId", safeProjectId)
                put("title", task.title.trim().take(200).ifEmpty { "Untitled Task" })
                put("notes", task.notes.trim().take(2000))
                put("completed", task.completed)
                put("priority", TaskPriority.fromRaw(task.priority).name)
                put("recurrence", RecurrenceRule.fromRaw(task.recurrence).name)
                task.dueAtEpochMillis?.let { put("dueAtEpochMillis", it) }
                task.reminderAtEpochMillis?.let { put("reminderAtEpochMillis", it) }
                task.completedAtEpochMillis?.let { put("completedAtEpochMillis", it) }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
