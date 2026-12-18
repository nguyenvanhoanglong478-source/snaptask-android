package com.snaptask.app.reminder

import com.snaptask.app.data.local.TaskEntity

/** Kết quả phân loại nhắc việc khi máy khởi động lại / cập nhật app (thuần JVM, dễ test). */
data class BootReminderPlan(
    /** Còn ở tương lai: đặt lịch lại bình thường. */
    val future: List<TaskEntity>,
    /** Lỡ trong cửa sổ gần đây: nhắc bù nhẹ nhàng. */
    val missedRecent: List<TaskEntity>
)

object BootReminderPlanner {

    const val MISSED_WINDOW_MILLIS = 24L * 60L * 60L * 1000L

    /**
     * @param alreadyFired cho biết nhắc (taskId, reminderTime) đã từng hiện thông báo rồi, để không
     * nhắc bù lại thứ người dùng đã thấy.
     */
    fun classify(
        tasks: List<TaskEntity>,
        nowMillis: Long,
        alreadyFired: (taskId: Long, reminderTime: Long) -> Boolean = { _, _ -> false }
    ): BootReminderPlan {
        val future = mutableListOf<TaskEntity>()
        val missed = mutableListOf<TaskEntity>()
        for (task in tasks) {
            val time = task.reminderTime ?: continue
            if (task.isCompleted) continue
            when {
                time > nowMillis -> future.add(task)
                nowMillis - time <= MISSED_WINDOW_MILLIS && !alreadyFired(task.id, time) -> missed.add(task)
                // Quá cũ (> 24 giờ), đã xong hoặc đã được nhắc rồi: bỏ qua im lặng.
            }
        }
        return BootReminderPlan(
            future = future.sortedBy { it.reminderTime },
            missedRecent = missed.sortedBy { it.reminderTime }
        )
    }
}
