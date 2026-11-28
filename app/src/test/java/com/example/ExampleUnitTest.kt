package com.example

import com.example.model.RecurrenceRule
import com.example.model.TaskPriority
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun recurrenceRule_nextTimestamp_advancesCorrectly() {
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 27, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val nextDaily = RecurrenceRule.DAILY.nextTimestamp(base)
        assertEquals(24 * 60 * 60 * 1000L, nextDaily - base)

        val nextWeekly = RecurrenceRule.WEEKLY.nextTimestamp(base)
        assertEquals(7 * 24 * 60 * 60 * 1000L, nextWeekly - base)

        assertTrue(RecurrenceRule.MONTHLY.nextTimestamp(base) > nextWeekly)
    }

    @Test
    fun enumDeserialization_fallsBackSafelyOnUnknownValues() {
        assertEquals(TaskPriority.MEDIUM, TaskPriority.fromRaw("UNKNOWN_PRIORITY"))
        assertEquals(RecurrenceRule.NONE, RecurrenceRule.fromRaw("UNKNOWN_RULE"))
    }
}
