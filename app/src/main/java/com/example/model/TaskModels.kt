package com.example.model

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar

const val PROJECT_ID_ALL = "all"
const val PROJECT_ID_INBOX = "inbox"

@Keep
@IgnoreExtraProperties
data class Project(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorKey: String = "cobalt",
    val iconKey: String = "folder",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = PROJECT_ID_INBOX,
    val title: String = "",
    val notes: String = "",
    val completed: Boolean = false,
    val priority: String = TaskPriority.MEDIUM.name,
    val recurrence: String = RecurrenceRule.NONE.name,
    val dueAtEpochMillis: Long? = null,
    val reminderAtEpochMillis: Long? = null,
    val completedAtEpochMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High");

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class RecurrenceRule(val label: String, val shortLabel: String) {
    NONE("No repeat", ""),
    DAILY("Daily", "Daily"),
    WEEKLY("Weekly", "Weekly"),
    BIWEEKLY("Every 2 weeks", "Biweekly"),
    MONTHLY("Monthly", "Monthly");

    fun nextTimestamp(baseMillis: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = baseMillis }
        when (this) {
            NONE -> Unit
            DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            BIWEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 2)
            MONTHLY -> cal.add(Calendar.MONTH, 1)
        }
        return cal.timeInMillis
    }

    companion object {
        fun fromRaw(raw: String?): RecurrenceRule =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class ProjectColor(
    val key: String,
    val label: String,
    val lightColor: Color,
    val darkColor: Color,
) {
    COBALT("cobalt", "Cobalt", Color(0xFF2563EB), Color(0xFF60A5FA)),
    EMERALD("emerald", "Emerald", Color(0xFF059669), Color(0xFF34D399)),
    CORAL("coral", "Coral", Color(0xFFE11D48), Color(0xFFFB7185)),
    AMBER("amber", "Amber", Color(0xFFD97706), Color(0xFFFBBF24)),
    VIOLET("violet", "Violet", Color(0xFF7C3AED), Color(0xFFA78BFA)),
    CYAN("cyan", "Cyan", Color(0xFF0284C7), Color(0xFF38BDF8));

    fun resolve(isDark: Boolean): Color = if (isDark) darkColor else lightColor

    companion object {
        fun fromKey(key: String?): ProjectColor =
            entries.firstOrNull { it.key == key } ?: COBALT
    }
}

enum class ProjectIcon(
    val key: String,
    val label: String,
    val icon: ImageVector,
) {
    FOLDER("folder", "General", Icons.Rounded.Folder),
    WORK("work", "Work", Icons.Rounded.Work),
    HOME("home", "Home", Icons.Rounded.Home),
    FITNESS("fitness", "Health", Icons.Rounded.FitnessCenter),
    STUDY("study", "Study", Icons.Rounded.School),
    SHOPPING("shopping", "Errands", Icons.Rounded.ShoppingBag);

    companion object {
        fun fromKey(key: String?): ProjectIcon =
            entries.firstOrNull { it.key == key } ?: FOLDER
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromName(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class SyncStatus {
    SYNCED,
    SYNCING,
    OFFLINE,
}

enum class TaskSortOption(val label: String) {
    DUE_DATE("Due date"),
    PRIORITY("Priority"),
    RECENT("Newest"),
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
