package com.snaptask.app.ui.screens.heatmap

import com.snaptask.app.ui.components.SnapDateHelper
import java.util.Calendar
import java.util.Locale

internal data class HeatWeekColumn(
    val dayKeys: List<Long?>
)

internal data class HeatMonthLabel(
    val columnIndex: Int,
    val label: String
)

internal data class RollingHeatmapGrid(
    val columns: List<HeatWeekColumn>,
    val monthLabels: List<HeatMonthLabel>
)

internal data class HeatMonthBlock(
    val month: Int,
    val label: String,
    val weeks: List<HeatWeekColumn>
)

internal object HeatmapLayout {

    fun formatMonthLabel(month: Int, locale: Locale): String {
        val safeMonth = month.coerceIn(1, 12)
        if (locale.language.equals("vi", ignoreCase = true)) {
            return "T$safeMonth"
        }
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.MONTH, safeMonth - 1)
        }
        return cal.getDisplayName(Calendar.MONTH, Calendar.SHORT, locale) ?: "M$safeMonth"
    }

    /**
     * Builds 12 consecutive Monday-to-Sunday columns ending with the week of [todayKey].
     * Month labels sit on a decoupled header track anchored to each column containing day 1 of a
     * month (and column 0 when no month starts in columns 0..1), keeping every cell column equal width.
     */
    fun buildRolling12Weeks(
        todayKey: Long,
        locale: Locale
    ): RollingHeatmapGrid {
        val normalizedToday = SnapDateHelper.dayKey(todayKey)
        val cal = Calendar.getInstance().apply {
            timeInMillis = normalizedToday
            val offsetFromMonday = (get(Calendar.DAY_OF_WEEK) + 5) % 7
            add(Calendar.DAY_OF_YEAR, -offsetFromMonday)
            add(Calendar.DAY_OF_YEAR, -11 * 7)
        }

        val columns = ArrayList<HeatWeekColumn>(12)
        val monthStarts = mutableListOf<HeatMonthLabel>()

        for (colIdx in 0 until 12) {
            val days = ArrayList<Long?>(7)
            for (rowIdx in 0 until 7) {
                val key = SnapDateHelper.dayKey(cal.timeInMillis)
                days.add(key)
                if (cal.get(Calendar.DAY_OF_MONTH) == 1) {
                    val monthNum = cal.get(Calendar.MONTH) + 1
                    if (monthStarts.none { it.columnIndex == colIdx }) {
                        monthStarts.add(
                            HeatMonthLabel(
                                columnIndex = colIdx,
                                label = formatMonthLabel(monthNum, locale)
                            )
                        )
                    }
                }
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            columns.add(HeatWeekColumn(dayKeys = days))
        }

        val labels = ArrayList<HeatMonthLabel>(monthStarts.size + 1)
        val hasEarlyMonthStart = monthStarts.any { it.columnIndex <= 1 }
        if (!hasEarlyMonthStart) {
            val firstDay = columns.firstOrNull()?.dayKeys?.firstOrNull()
            if (firstDay != null) {
                val firstMonth = Calendar.getInstance().apply {
                    timeInMillis = firstDay
                }.get(Calendar.MONTH) + 1
                labels.add(
                    HeatMonthLabel(
                        columnIndex = 0,
                        label = formatMonthLabel(firstMonth, locale)
                    )
                )
            }
        }
        labels.addAll(monthStarts)

        return RollingHeatmapGrid(columns = columns, monthLabels = labels)
    }

    /**
     * Groups the entire [year] cleanly into 12 separate month blocks (`month = 1..12`).
     * Each block contains strictly that month's days aligned from Monday (`0`) to Sunday (`6`)
     * with `null` padding outside month boundaries.
     */
    fun buildYearMonthBlocks(
        year: Int,
        locale: Locale
    ): List<HeatMonthBlock> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        return (1..12).map { monthNum ->
            cal.set(Calendar.YEAR, year)
            cal.set(Calendar.MONTH, monthNum - 1)
            cal.set(Calendar.DAY_OF_MONTH, 1)

            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val firstOffset = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
            val weekCount = (firstOffset + daysInMonth + 6) / 7
            val weekGrid = Array(weekCount) { arrayOfNulls<Long?>(7) }

            for (day in 1..daysInMonth) {
                val slot = firstOffset + (day - 1)
                val weekIdx = slot / 7
                val rowIdx = slot % 7
                cal.set(Calendar.DAY_OF_MONTH, day)
                weekGrid[weekIdx][rowIdx] = SnapDateHelper.dayKey(cal.timeInMillis)
            }

            HeatMonthBlock(
                month = monthNum,
                label = formatMonthLabel(monthNum, locale),
                weeks = weekGrid.map { col -> HeatWeekColumn(dayKeys = col.toList()) }
            )
        }
    }
}
