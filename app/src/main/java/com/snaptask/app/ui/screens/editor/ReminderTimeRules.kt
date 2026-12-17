package com.snaptask.app.ui.screens.editor

import java.util.Calendar

/** Quy tắc dựng/kiểm tra mốc giờ nhắc (thuần JVM, dễ test). */
object ReminderTimeRules {

    const val PAST_TIME_MESSAGE = "Giờ nhắc này đã qua rồi, bạn chọn một mốc trong tương lai nhé."

    /** Đưa mốc về đầu phút: giây = 0, mili giây = 0. */
    fun truncateToMinute(millis: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** Dựng mốc từ ngày/giờ người dùng chọn, luôn có giây = 0 và mili giây = 0. */
    fun buildMillis(year: Int, month: Int, dayOfMonth: Int, hourOfDay: Int, minute: Int): Long {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, month, dayOfMonth, hourOfDay, minute, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** Mốc ở quá khứ hoặc đúng lúc này thì không đặt được. */
    fun isInPast(reminderMillis: Long, nowMillis: Long): Boolean = reminderMillis <= nowMillis
}
