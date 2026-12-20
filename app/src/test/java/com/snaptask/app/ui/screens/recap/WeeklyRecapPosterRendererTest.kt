package com.snaptask.app.ui.screens.recap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyRecapPosterRendererTest {

    @Test
    fun `buildRecapHeadlineLines wraps cleanly across multiple lines without overflowing`() {
        val text = "12 tasks completed this week with a 7 day streak"
        val lines = buildRecapHeadlineLines(
            text = text,
            maxWidthPx = 160f,
            maxLines = 3,
            measureWidth = { it.length * 10f }
        )

        assertTrue(lines.size in 2..3)
        lines.forEach { line ->
            assertTrue("Line exceeded max width: $line", line.length * 10f <= 160f)
        }
    }

    @Test
    fun `buildRecapHeadlineLines ellipsizes tail when exceeding maxLines`() {
        val text = "one two three four five six seven eight nine ten"
        val lines = buildRecapHeadlineLines(
            text = text,
            maxWidthPx = 120f,
            maxLines = 2,
            measureWidth = { it.length * 10f }
        )

        assertEquals(2, lines.size)
        assertTrue(lines.last().endsWith("…"))
        assertTrue(lines.last().length * 10f <= 120f)
    }

    @Test
    fun `buildRecapHeadlineLines handles blank input safely`() {
        val lines = buildRecapHeadlineLines(
            text = "   ",
            maxWidthPx = 200f,
            maxLines = 3,
            measureWidth = { it.length * 10f }
        )
        assertTrue(lines.isEmpty())
    }
}
