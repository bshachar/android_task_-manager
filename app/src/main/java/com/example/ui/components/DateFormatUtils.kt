package com.example.ui.components

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateFormatUtils {

    fun formatDueDate(epochMillis: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = epochMillis }

        val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        val dateFormat = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        val timeStr = timeFormat.format(Date(epochMillis))

        return when {
            isSameDay(now, target) -> "Today · $timeStr"
            isTomorrow(now, target) -> "Tomorrow · $timeStr"
            else -> "${dateFormat.format(Date(epochMillis))} · $timeStr"
        }
    }

    fun formatReminderTime(epochMillis: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        val shortDateFormat = SimpleDateFormat("MMM d", Locale.getDefault())

        return when {
            isSameDay(now, target) -> timeFormat.format(Date(epochMillis))
            isTomorrow(now, target) -> "Tmrw ${timeFormat.format(Date(epochMillis))}"
            else -> "${shortDateFormat.format(Date(epochMillis))} ${timeFormat.format(Date(epochMillis))}"
        }
    }

    fun isOverdue(dueAtEpochMillis: Long?, completed: Boolean): Boolean {
        if (dueAtEpochMillis == null || completed) return false
        return dueAtEpochMillis < System.currentTimeMillis()
    }

    fun isDueToday(dueAtEpochMillis: Long?): Boolean {
        if (dueAtEpochMillis == null) return false
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = dueAtEpochMillis }
        return isSameDay(now, target)
    }

    fun todayAt(hour24: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour24)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }.timeInMillis
    }

    fun tomorrowAt(hour24: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, hour24)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun nextWeekAt(hour24: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 7)
            set(Calendar.HOUR_OF_DAY, hour24)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun combineDateAndTime(dateUtcMillis: Long, hour24: Int, minute: Int): Long {
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = dateUtcMillis
        }
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, hour24)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    private fun isTomorrow(today: Calendar, target: Calendar): Boolean {
        val tomorrow = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        return isSameDay(tomorrow, target)
    }
}
