package com.snaptask.app.reminder

import com.snaptask.app.data.local.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BootReminderPlannerTest {

    private val now = 1_000_000_000L
    private val hour = 60L * 60L * 1000L

    private fun task(id: Long, reminder: Long?, done: Boolean = false) = TaskEntity(
        id = id,
        title = "Việc $id",
        isCompleted = done,
        reminderTime = reminder,
        reminderType = if (reminder == null) "NONE" else "NOTIFICATION"
    )

    @Test
    fun `future reminders are rescheduled and sorted`() {
        val plan = BootReminderPlanner.classify(listOf(task(1, now + 2 * hour), task(2, now + hour)), now)
        assertEquals(listOf(2L, 1L), plan.future.map { it.id })
        assertTrue(plan.missedRecent.isEmpty())
    }

    @Test
    fun `reminders missed within 24 hours are compensated`() {
        val plan = BootReminderPlanner.classify(
            listOf(task(1, now - hour), task(2, now - 24 * hour), task(3, now - 5 * hour)), now
        )
        assertEquals(listOf(2L, 3L, 1L), plan.missedRecent.map { it.id })
        assertTrue(plan.future.isEmpty())
    }

    @Test
    fun `older than 24 hours completed or reminderless tasks are silently skipped`() {
        val plan = BootReminderPlanner.classify(
            listOf(
                task(1, now - 24 * hour - 1),
                task(2, now - hour, done = true),
                task(3, null),
                task(4, now + hour, done = true)
            ),
            now
        )
        assertTrue(plan.future.isEmpty())
        assertTrue(plan.missedRecent.isEmpty())
    }

    @Test
    fun `reminder exactly at now counts as missed not future`() {
        val plan = BootReminderPlanner.classify(listOf(task(1, now)), now)
        assertTrue(plan.future.isEmpty())
        assertEquals(listOf(1L), plan.missedRecent.map { it.id })
    }

    @Test
    fun `reminders already shown are not compensated again`() {
        val plan = BootReminderPlanner.classify(
            listOf(task(1, now - hour), task(2, now - hour)), now
        ) { id, _ -> id == 1L }
        assertEquals(listOf(2L), plan.missedRecent.map { it.id })
    }

    @Test
    fun `summary title mentions the count`() {
        assertEquals("Bạn đã lỡ 3 nhắc việc lúc máy tắt", MissedReminderNotifier.titleFor(3))
    }

    @Test
    fun `pruneEntries keeps the newest entries regardless of input order`() {
        val entries = listOf("1:500", "2:100", "3:900", "4:300", "5:700", "6:200")
        val kept = FiredReminderLog.pruneEntries(entries, maxEntries = 3)
        assertEquals(setOf("3:900", "5:700", "1:500"), kept)
    }

    @Test
    fun `pruneEntries leaves small sets untouched and tolerates malformed entries`() {
        val small = setOf("1:10", "2:20")
        assertEquals(small, FiredReminderLog.pruneEntries(small, maxEntries = 3))
        val mixed = FiredReminderLog.pruneEntries(listOf("garbage", "1:50", "2:60"), maxEntries = 2)
        assertEquals(setOf("1:50", "2:60"), mixed)
    }

    @Test
    fun `pruneEntries default cap is 200`() {
        val many = (1L..250L).map { "$it:$it" }.shuffled()
        val kept = FiredReminderLog.pruneEntries(many)
        assertEquals(200, kept.size)
        assertTrue("250:250" in kept)
        assertTrue("51:51" in kept)
        assertTrue("50:50" !in kept)
    }
}
