package com.snaptask.app.ui.screens.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ReminderTimeRulesTest {

    @Test
    fun `buildMillis always zeroes seconds and milliseconds`() {
        val millis = ReminderTimeRules.buildMillis(2026, Calendar.JUNE, 15, 9, 30)
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        assertEquals(0, cal.get(Calendar.SECOND))
        assertEquals(0, cal.get(Calendar.MILLISECOND))
        assertEquals(9, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))
    }

    @Test
    fun `truncateToMinute removes seconds and milliseconds only`() {
        val raw = Calendar.getInstance().apply {
            clear(); set(2026, Calendar.JUNE, 15, 9, 30, 47); set(Calendar.MILLISECOND, 321)
        }.timeInMillis
        val cal = Calendar.getInstance().apply { timeInMillis = ReminderTimeRules.truncateToMinute(raw) }
        assertEquals(0, cal.get(Calendar.SECOND))
        assertEquals(0, cal.get(Calendar.MILLISECOND))
        assertEquals(30, cal.get(Calendar.MINUTE))
    }

    @Test
    fun `past and current moments are rejected, future is accepted`() {
        val now = 1_000_000L
        assertTrue(ReminderTimeRules.isInPast(now - 1, now))
        assertTrue(ReminderTimeRules.isInPast(now, now))
        assertFalse(ReminderTimeRules.isInPast(now + 1, now))
    }

    @Test
    fun `past message is natural Vietnamese`() {
        assertTrue(ReminderTimeRules.PAST_TIME_MESSAGE.contains("tương lai"))
    }
}
