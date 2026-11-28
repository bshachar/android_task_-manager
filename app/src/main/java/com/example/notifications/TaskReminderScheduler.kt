package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.Project
import com.example.model.TaskItem

class TaskReminderScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    init {
        TaskReminderReceiver.ensureChannel(appContext)
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun scheduleReminder(task: TaskItem, projectName: String) {
        val triggerAt = task.reminderAtEpochMillis
        if (task.id.isBlank() || task.completed || triggerAt == null || triggerAt <= System.currentTimeMillis()) {
            cancelReminder(task.id)
            return
        }

        val pendingIntent = buildPendingIntent(
            taskId = task.id,
            title = task.title,
            projectName = projectName,
            notes = task.notes,
        )

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            pendingIntent
        )
    }

    fun cancelReminder(taskId: String) {
        if (taskId.isBlank()) return
        val intent = Intent(appContext, TaskReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun syncReminders(tasks: List<TaskItem>, projectsById: Map<String, Project>) {
        val now = System.currentTimeMillis()
        tasks.forEach { task ->
            val reminderAt = task.reminderAtEpochMillis
            if (!task.completed && reminderAt != null && reminderAt > now) {
                val projectName = projectsById[task.projectId]?.name
                    ?: appContext.getString(R.string.project_inbox)
                scheduleReminder(task, projectName)
            } else {
                cancelReminder(task.id)
            }
        }
    }

    fun sendTestNotificationNow() {
        val intent = Intent(appContext, TaskReminderReceiver::class.java).apply {
            putExtra(TaskReminderReceiver.EXTRA_TASK_ID, "test_reminder_${System.currentTimeMillis()}")
            putExtra(TaskReminderReceiver.EXTRA_TASK_TITLE, "Taskflow Reminders Active")
            putExtra(TaskReminderReceiver.EXTRA_PROJECT_NAME, "Taskflow")
            putExtra(TaskReminderReceiver.EXTRA_TASK_NOTES, "You'll be notified right on time for upcoming due tasks.")
        }
        TaskReminderReceiver().onReceive(appContext, intent)
    }

    private fun buildPendingIntent(
        taskId: String,
        title: String,
        projectName: String,
        notes: String,
    ): PendingIntent {
        val intent = Intent(appContext, TaskReminderReceiver::class.java).apply {
            putExtra(TaskReminderReceiver.EXTRA_TASK_ID, taskId)
            putExtra(TaskReminderReceiver.EXTRA_TASK_TITLE, title)
            putExtra(TaskReminderReceiver.EXTRA_PROJECT_NAME, projectName)
            putExtra(TaskReminderReceiver.EXTRA_TASK_NOTES, notes)
        }
        return PendingIntent.getBroadcast(
            appContext,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
