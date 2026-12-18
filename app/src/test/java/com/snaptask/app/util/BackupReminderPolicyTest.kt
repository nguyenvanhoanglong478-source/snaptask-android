package com.snaptask.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupReminderPolicyTest {

    private val day = 24L * 60 * 60 * 1000L
    private val now = 1_800_000_000_000L

    private fun remind(
        taskCount: Int = 10,
        oldest: Long? = now - 30 * day,
        lastBackup: Long = 0L,
        dismissed: Long = 0L
    ) = BackupReminderPolicy.shouldRemindBackup(taskCount, oldest, lastBackup, dismissed, now)

    @Test fun `fewer than 3 tasks never remind`() {
        assertFalse(remind(taskCount = 2))
        assertFalse(remind(taskCount = 0))
    }

    @Test fun `exactly 3 tasks can remind`() = assertTrue(remind(taskCount = 3))

    @Test fun `less than 14 days since oldest task and no backup does not remind`() {
        assertFalse(remind(oldest = now - 13 * day))
    }

    @Test fun `14 days without any backup reminds`() {
        assertTrue(remind(oldest = now - 14 * day))
        assertTrue(remind(oldest = now - 30 * day))
    }

    @Test fun `no oldest task and no backup does not remind`() {
        assertFalse(remind(oldest = null))
    }

    @Test fun `just backed up does not remind`() {
        assertFalse(remind(lastBackup = now - 60_000L))
    }

    @Test fun `backup older than 14 days reminds even if tasks are old`() {
        assertTrue(remind(lastBackup = now - 15 * day))
        assertFalse(remind(lastBackup = now - 13 * day))
    }

    @Test fun `snoozed 3 days ago does not remind`() {
        assertFalse(remind(dismissed = now - 3 * day))
    }

    @Test fun `snoozed 7 days ago reminds again`() {
        assertTrue(remind(dismissed = now - 7 * day))
        assertFalse(remind(dismissed = now - 7 * day + 1))
    }
}
