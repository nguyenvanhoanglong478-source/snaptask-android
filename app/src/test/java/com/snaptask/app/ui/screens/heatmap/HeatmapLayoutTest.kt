package com.snaptask.app.ui.screens.heatmap

import com.snaptask.app.ui.components.SnapDateHelper
import java.util.Calendar
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeatmapLayoutTest {

    private fun dateMillis(year: Int, month: Int, day: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return SnapDateHelper.dayKey(cal.timeInMillis)
    }

    @Test
    fun buildRolling12Weeks_returns12MondayToSundayColumnsEndingToday() {
        val today = dateMillis(2026, 12, 23)
        val gridVi = HeatmapLayout.buildRolling12Weeks(today, Locale("vi", "VN"))
        val gridEn = HeatmapLayout.buildRolling12Weeks(today, Locale.US)

        assertEquals(12, gridVi.columns.size)
        gridVi.columns.forEach { col ->
            assertEquals(7, col.dayKeys.size)
            col.dayKeys.forEachIndexed { rowIdx, key ->
                assertNotNull(key)
                val dowOffset = (Calendar.getInstance().apply { timeInMillis = key!! }.get(Calendar.DAY_OF_WEEK) + 5) % 7
                assertEquals(rowIdx, dowOffset)
            }
        }
        assertTrue(gridVi.columns.last().dayKeys.contains(today))

        // Dec 1, 2026 falls in week index 8 (Mon Nov 30..Sun Dec 6); Nov 1 falls in week index 3 (Mon Oct 26..Sun Nov 1)
        assertEquals(listOf("T10", "T11", "T12"), gridVi.monthLabels.map { it.label })
        assertEquals(listOf(0, 3, 8), gridVi.monthLabels.map { it.columnIndex })

        assertEquals(listOf("Oct", "Nov", "Dec"), gridEn.monthLabels.map { it.label })
        assertEquals(listOf(0, 3, 8), gridEn.monthLabels.map { it.columnIndex })

        for (i in 1 until gridVi.monthLabels.size) {
            assertTrue(gridVi.monthLabels[i].columnIndex - gridVi.monthLabels[i - 1].columnIndex >= 2)
        }
    }

    @Test
    fun buildRolling12Weeks_avoidsLabelCollisionWhenNewMonthStartsInColumn1() {
        // 2026-12-20 -> column 0 starts Mon Sep 28..Sun Oct 4 (Oct 1 is in col 0), wait pick a Sunday start at col 1:
        // Need col 0 Monday = Sep 21, 2026 (Sep 21..27), col 1 = Sep 28..Oct 4 (Oct 1 in col 1) -> last week = Dec 7..Dec 13
        val dec10 = dateMillis(2026, 12, 10)
        val grid = HeatmapLayout.buildRolling12Weeks(dec10, Locale("vi", "VN"))
        assertEquals(listOf(1, 5, 10), grid.monthLabels.map { it.columnIndex })
        assertEquals(listOf("T10", "T11", "T12"), grid.monthLabels.map { it.label })
    }

    @Test
    fun buildYearMonthBlocks_groups365And366DaysStrictlyInto12AlignedMonths() {
        for ((year, expectedDays) in listOf(2026 to 365, 2024 to 366)) {
            val blocks = HeatmapLayout.buildYearMonthBlocks(year, Locale("vi", "VN"))
            assertEquals(12, blocks.size)

            val allNonNull = mutableSetOf<Long>()
            blocks.forEachIndexed { idx, block ->
                val expectedMonth = idx + 1
                assertEquals(expectedMonth, block.month)
                assertEquals("T$expectedMonth", block.label)
                assertTrue("weeks in 4..6 for month $expectedMonth", block.weeks.size in 4..6)

                var monthCount = 0
                block.weeks.forEach { col ->
                    assertEquals(7, col.dayKeys.size)
                    col.dayKeys.forEachIndexed { rowIdx, key ->
                        if (key != null) {
                            monthCount++
                            allNonNull.add(key)
                            val c = Calendar.getInstance().apply { timeInMillis = key }
                            assertEquals(year, c.get(Calendar.YEAR))
                            assertEquals(expectedMonth, c.get(Calendar.MONTH) + 1)
                            assertEquals(rowIdx, (c.get(Calendar.DAY_OF_WEEK) + 5) % 7)
                        }
                    }
                }
                val calExpected = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.MONTH, idx)
                }.getActualMaximum(Calendar.DAY_OF_MONTH)
                assertEquals(calExpected, monthCount)
            }
            assertEquals(expectedDays, allNonNull.size)
        }
    }
}
