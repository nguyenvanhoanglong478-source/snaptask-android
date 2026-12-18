package com.snaptask.app.util

/** Chính sách nhắc sao lưu định kỳ (thuần JVM, dễ test). */
object BackupReminderPolicy {
    const val MIN_TASKS_TO_REMIND = 3
    const val REMIND_INTERVAL_MILLIS = 14L * 24 * 60 * 60 * 1000L
    const val SNOOZE_INTERVAL_MILLIS = 7L * 24 * 60 * 60 * 1000L

    fun shouldRemindBackup(
        taskCount: Int,
        oldestTaskCreatedAt: Long?,
        lastBackupAt: Long,
        dismissedAt: Long,
        nowMillis: Long
    ): Boolean {
        if (taskCount < MIN_TASKS_TO_REMIND) return false
        if (dismissedAt > 0L && (nowMillis - dismissedAt) < SNOOZE_INTERVAL_MILLIS) return false
        val anchor = if (lastBackupAt > 0L) lastBackupAt else (oldestTaskCreatedAt ?: return false)
        return (nowMillis - anchor) >= REMIND_INTERVAL_MILLIS
    }
}
