package com.snaptask.app.util

import android.content.Context
import com.snaptask.app.R
import com.snaptask.app.data.preferences.RepeatCadence
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateTimeUtils {

    private const val MILLIS_PER_DAY = 86_400_000L
    private const val MAX_JUMP_PERIODS = 200_000L
    private const val MAX_CATCH_UP_STEPS = 8

    fun computeNextRepeatMillis(
        baseMillis: Long,
        cadence: RepeatCadence,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (cadence == RepeatCadence.NONE) return null

        if (cadence == RepeatCadence.WEEKDAYS) {
            val cal = Calendar.getInstance().apply { timeInMillis = baseMillis }
            if (nowMillis > baseMillis) {
                val approxDaysBehind = ((nowMillis - baseMillis) / MILLIS_PER_DAY - 2L).coerceIn(0L, MAX_JUMP_PERIODS)
                if (approxDaysBehind > 0L) {
                    cal.add(Calendar.DAY_OF_YEAR, approxDaysBehind.toInt())
                }
            }
            var guard = 0
            do {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                val dow = cal.get(Calendar.DAY_OF_WEEK)
                val isWeekday = dow != Calendar.SATURDAY && dow != Calendar.SUNDAY
                guard++
            } while ((cal.timeInMillis <= nowMillis || !isWeekday) && guard < 20)
            return cal.timeInMillis
        }

        if (cadence == RepeatCadence.MONTHLY) {
            val cal = Calendar.getInstance().apply { timeInMillis = baseMillis }
            val baseDom = cal.get(Calendar.DAY_OF_MONTH)
            if (nowMillis > baseMillis) {
                val approxMonths = (((nowMillis - baseMillis) / (31L * MILLIS_PER_DAY)) - 1L).coerceIn(0L, 12_000L).toInt()
                if (approxMonths > 0) {
                    cal.add(Calendar.MONTH, approxMonths)
                }
            }
            var guard = 0
            do {
                cal.add(Calendar.MONTH, 1)
                val maxDom = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val clampedDom = baseDom.coerceAtMost(maxDom)
                if (cal.get(Calendar.DAY_OF_MONTH) != clampedDom) {
                    cal.set(Calendar.DAY_OF_MONTH, clampedDom)
                }
                guard++
            } while (cal.timeInMillis <= nowMillis && guard < 24)
            return cal.timeInMillis
        }

        val stepDays = when (cadence) {
            RepeatCadence.DAILY -> 1
            RepeatCadence.EVERY_3_DAYS -> 3
            RepeatCadence.WEEKLY -> 7
            RepeatCadence.NONE, RepeatCadence.WEEKDAYS, RepeatCadence.MONTHLY -> return null
        }
        val cal = Calendar.getInstance().apply { timeInMillis = baseMillis }
        // Nhảy thẳng gần tới mốc "bây giờ" thay vì cộng từng kỳ (mốc gốc có thể cách nhiều năm).
        // Calendar.add(DAY_OF_YEAR) giữ nguyên giờ/phút địa phương qua DST; trừ 1 kỳ để không vượt quá.
        val stepMs = stepDays * MILLIS_PER_DAY
        val periodsBehind = if (nowMillis > baseMillis) (nowMillis - baseMillis) / stepMs else 0L
        val jump = (periodsBehind - 1L).coerceIn(0L, MAX_JUMP_PERIODS)
        if (jump > 0L) {
            cal.add(Calendar.DAY_OF_YEAR, (jump * stepDays).toInt())
        }
        // Sau cú nhảy chỉ còn lệch vài kỳ; vòng chặn phòng đồng hồ/múi giờ bất thường.
        var guard = 0
        do {
            cal.add(Calendar.DAY_OF_YEAR, stepDays)
            guard++
        } while (cal.timeInMillis <= nowMillis && guard < MAX_CATCH_UP_STEPS)
        return cal.timeInMillis
    }

    /**
     * Nhãn ngày tạo: "Hôm nay", "Hôm qua", "dd/MM" (cùng năm) hoặc "dd/MM/yyyy" (khác năm).
     */
    fun formatCreatedLabel(
        createdAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (isSameDay(createdAtMillis, nowMillis)) return "Hôm nay"

        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        if (isSameDay(createdAtMillis, yesterdayCal.timeInMillis)) return "Hôm qua"

        val createdCal = Calendar.getInstance().apply { timeInMillis = createdAtMillis }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val sameYear = createdCal.get(Calendar.ERA) == nowCal.get(Calendar.ERA) &&
            createdCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
        val pattern = if (sameYear) "dd/MM" else "dd/MM/yyyy"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(createdAtMillis))
    }

    fun formatCreatedLabel(
        context: Context,
        createdAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (isSameDay(createdAtMillis, nowMillis)) return context.getString(R.string.dt_today)

        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        if (isSameDay(createdAtMillis, yesterdayCal.timeInMillis)) {
            return context.getString(R.string.dt_yesterday)
        }

        val createdCal = Calendar.getInstance().apply { timeInMillis = createdAtMillis }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val sameYear = createdCal.get(Calendar.ERA) == nowCal.get(Calendar.ERA) &&
            createdCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
        val pattern = if (sameYear) "dd/MM" else "dd/MM/yyyy"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(createdAtMillis))
    }

    fun formatTime(timestamp: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatDateTime(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun isSameDay(aMillis: Long, bMillis: Long): Boolean {
        val calA = Calendar.getInstance().apply { timeInMillis = aMillis }
        val calB = Calendar.getInstance().apply { timeInMillis = bMillis }
        return calA.get(Calendar.ERA) == calB.get(Calendar.ERA) &&
            calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    }

    fun isOverdue(
        dueDate: Long?,
        isCompleted: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        return dueDate != null && !isCompleted && dueDate < nowMillis
    }

    fun formatDueLabel(
        dueDate: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (isSameDay(dueDate, nowMillis)) {
            return "Hôm nay ${formatTime(dueDate)}"
        }

        val tomorrowCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }
        if (isSameDay(dueDate, tomorrowCal.timeInMillis)) {
            return "Ngày mai ${formatTime(dueDate)}"
        }

        val dueCal = Calendar.getInstance().apply { timeInMillis = dueDate }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val sameYear = dueCal.get(Calendar.ERA) == nowCal.get(Calendar.ERA) &&
            dueCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)

        val pattern = if (sameYear) "dd/MM · HH:mm" else "dd/MM/yyyy"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(dueDate))
    }

    fun formatDueLabel(
        context: Context,
        dueDate: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (isSameDay(dueDate, nowMillis)) {
            return context.getString(R.string.dt_today_time, formatTime(dueDate))
        }

        val tomorrowCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }
        if (isSameDay(dueDate, tomorrowCal.timeInMillis)) {
            return context.getString(R.string.dt_tomorrow_time, formatTime(dueDate))
        }

        val dueCal = Calendar.getInstance().apply { timeInMillis = dueDate }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val sameYear = dueCal.get(Calendar.ERA) == nowCal.get(Calendar.ERA) &&
            dueCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)

        val pattern = if (sameYear) "dd/MM · HH:mm" else "dd/MM/yyyy"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(dueDate))
    }

    /**
     * Formats the remaining offset until a reminder fires as a concise Vietnamese label
     * (e.g. `"sau 30 giây"`, `"sau 15 phút"`, `"sau 2 giờ 10 phút"`, `"sau 2 ngày (15/11/2026 09:00)"`),
     * returning `""` when the reminder is disabled, missing, or already in the past.
     */
    fun formatReminderOffsetLabel(
        reminderTime: Long?,
        hasReminder: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (!hasReminder || reminderTime == null) return ""
        val diffMs = reminderTime - nowMillis
        if (diffMs <= 0L) return ""

        val totalSeconds = (diffMs / 1000L).coerceAtLeast(1L)
        if (totalSeconds < 60L) {
            return "sau $totalSeconds giây"
        }

        val totalMinutes = totalSeconds / 60L
        if (totalMinutes < 60L) {
            return "sau $totalMinutes phút"
        }

        val totalHours = totalMinutes / 60L
        val remMinutes = totalMinutes % 60L
        if (totalHours < 24L) {
            return if (remMinutes > 0L) {
                "sau $totalHours giờ $remMinutes phút"
            } else {
                "sau $totalHours giờ"
            }
        }

        val days = totalHours / 24L
        return "sau $days ngày (${formatDateTime(reminderTime)})"
    }

    fun formatReminderOffsetLabel(
        context: Context,
        reminderTime: Long?,
        hasReminder: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (!hasReminder || reminderTime == null) return ""
        val diffMs = reminderTime - nowMillis
        if (diffMs <= 0L) return ""

        val res = context.resources
        val totalSeconds = (diffMs / 1000L).coerceAtLeast(1L)
        if (totalSeconds < 60L) {
            val sec = totalSeconds.toInt()
            val secText = res.getQuantityString(R.plurals.unit_seconds, sec, sec)
            return context.getString(R.string.dt_in_one, secText)
        }

        val totalMinutes = totalSeconds / 60L
        if (totalMinutes < 60L) {
            val min = totalMinutes.toInt()
            val minText = res.getQuantityString(R.plurals.unit_minutes, min, min)
            return context.getString(R.string.dt_in_one, minText)
        }

        val totalHours = totalMinutes / 60L
        val remMinutes = totalMinutes % 60L
        if (totalHours < 24L) {
            val hr = totalHours.toInt()
            val hrText = res.getQuantityString(R.plurals.unit_hours, hr, hr)
            return if (remMinutes > 0L) {
                val m = remMinutes.toInt()
                val minText = res.getQuantityString(R.plurals.unit_minutes, m, m)
                context.getString(R.string.dt_in_two, hrText, minText)
            } else {
                context.getString(R.string.dt_in_one, hrText)
            }
        }

        val days = (totalHours / 24L).toInt()
        val daysText = res.getQuantityString(R.plurals.unit_days, days, days)
        return context.getString(R.string.dt_in_days_at, daysText, formatDateTime(reminderTime))
    }
}
