package com.snaptask.app.reminder

import com.snaptask.app.data.local.TaskEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskReminderReceiverTest {

    private val open = TaskEntity(id = 1, title = "A", reminderTime = 5_000L, reminderType = "NOTIFICATION")

    @Test
    fun `open task with reminder alerts`() {
        assertTrue(TaskReminderReceiver.shouldAlert(open))
    }

    @Test
    fun `deleted task is skipped`() {
        assertFalse(TaskReminderReceiver.shouldAlert(null))
    }

    @Test
    fun `completed task is skipped`() {
        assertFalse(TaskReminderReceiver.shouldAlert(open.copy(isCompleted = true, completedAt = 1L)))
    }

    @Test
    fun `task whose reminder was turned off is skipped`() {
        assertFalse(TaskReminderReceiver.shouldAlert(open.copy(reminderTime = null, reminderType = "NONE")))
    }
}
