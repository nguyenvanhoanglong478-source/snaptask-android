package com.snaptask.app.widget

import com.snaptask.app.data.local.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetTaskSelectorTest {

    private fun task(
        id: Long,
        title: String = "Task $id",
        isCompleted: Boolean = false,
        isPinned: Boolean = false,
        priority: String = "MEDIUM",
        reminderTime: Long? = null,
        reminderType: String = "NONE",
        dueDate: Long? = null,
        createdAt: Long = 1_000L + id
    ) = TaskEntity(
        id = id,
        title = title,
        description = "",
        beforeImageUri = "",
        afterImageUri = null,
        completionCaption = null,
        isCompleted = isCompleted,
        completedAt = null,
        isPinnedToWidget = isPinned,
        folderName = "Nhà",
        tag = "PERSONAL",
        priority = priority,
        reminderTime = reminderTime,
        reminderType = reminderType,
        dueDate = dueDate,
        subTasksJson = "[]",
        createdAt = createdAt
    )

    @Test
    fun sortPendingForWidget_prioritizesPinnedHighAndEarliestScheduleAndExcludesCompleted() {
        val list = listOf(
            task(id = 1, isCompleted = true, isPinned = true, priority = "HIGH"),
            task(id = 2, priority = "LOW", createdAt = 9_000L),
            task(id = 3, priority = "MEDIUM", reminderTime = 5_000L, reminderType = "NOTIFICATION"),
            task(id = 4, priority = "HIGH", createdAt = 2_000L),
            task(id = 5, isPinned = true, priority = "LOW", createdAt = 1_500L),
            task(id = 6, priority = "MEDIUM", dueDate = 3_000L),
            task(id = 7, priority = "MEDIUM", createdAt = 8_000L)
        )

        val sorted = WidgetTaskSelector.sortPendingForWidget(list, limit = 5)
        assertEquals(5, sorted.size)
        assertEquals(listOf(5L, 4L, 6L, 3L, 7L), sorted.map { it.id })
    }

    @Test
    fun selectFocusTask_handlesEmptyNegativeAndWrappedOffsetsSafely() {
        val empty = WidgetTaskSelector.selectFocusTask(emptyList(), 0)
        assertNull(empty.first)
        assertEquals(0, empty.second)

        val items = listOf(task(10), task(20), task(30))
        assertEquals(Pair(10L, 1), WidgetTaskSelector.selectFocusTask(items, 0).let { it.first?.id to it.second })
        assertEquals(Pair(20L, 2), WidgetTaskSelector.selectFocusTask(items, 1).let { it.first?.id to it.second })
        assertEquals(Pair(10L, 1), WidgetTaskSelector.selectFocusTask(items, 3).let { it.first?.id to it.second })
        assertEquals(Pair(30L, 3), WidgetTaskSelector.selectFocusTask(items, -1).let { it.first?.id to it.second })
    }

    @Test
    fun nextWrappedOffset_cyclesCleanlyAndHandlesZeroCount() {
        assertEquals(0, WidgetTaskSelector.nextWrappedOffset(0, 0))
        assertEquals(0, WidgetTaskSelector.nextWrappedOffset(0, 1))
        assertEquals(1, WidgetTaskSelector.nextWrappedOffset(0, 3))
        assertEquals(2, WidgetTaskSelector.nextWrappedOffset(1, 3))
        assertEquals(0, WidgetTaskSelector.nextWrappedOffset(2, 3))
        assertEquals(0, WidgetTaskSelector.nextWrappedOffset(-1, 3))
    }

    @Test
    fun activeReminderTime_ignoresDisabledOrNoneReminders() {
        assertNull(WidgetTaskSelector.activeReminderTime(null, "NOTIFICATION"))
        assertNull(WidgetTaskSelector.activeReminderTime(0L, "NOTIFICATION"))
        assertNull(WidgetTaskSelector.activeReminderTime(-10L, "ALARM"))
        assertNull(WidgetTaskSelector.activeReminderTime(9_000L, "NONE"))
        assertNull(WidgetTaskSelector.activeReminderTime(9_000L, "none"))
        assertEquals(9_000L, WidgetTaskSelector.activeReminderTime(9_000L, "NOTIFICATION"))
        assertEquals(9_000L, WidgetTaskSelector.activeReminderTime(9_000L, "ALARM"))
    }

    @Test
    fun photoCacheKey_returnsNullForTextOnlyTasksAndDistinctKeysForPhotos() {
        assertNull(WidgetTaskSelector.photoCacheKey(null))
        assertNull(WidgetTaskSelector.photoCacheKey(task(1)))

        val withBefore = task(1).copy(beforeImageUri = "file:///before.webp")
        val withAfter = withBefore.copy(isCompleted = true, afterImageUri = "file:///after.webp")
        val otherTask = task(2).copy(beforeImageUri = "file:///before.webp")

        val key1 = WidgetTaskSelector.photoCacheKey(withBefore)
        val key2 = WidgetTaskSelector.photoCacheKey(withAfter)
        val key3 = WidgetTaskSelector.photoCacheKey(otherTask)

        assertEquals("1|file:///before.webp|null|false", key1)
        assertEquals("1|file:///before.webp|file:///after.webp|true", key2)
        assertEquals("2|file:///before.webp|null|false", key3)
    }

    @Test
    fun sortPendingForWidget_ignoresLegacyReminderTimestampWhenReminderTypeIsNone() {
        val list = listOf(
            task(id = 1, priority = "MEDIUM", reminderTime = 1_000L, reminderType = "NONE", createdAt = 1_000L),
            task(id = 2, priority = "MEDIUM", reminderTime = 5_000L, reminderType = "NOTIFICATION", createdAt = 500L)
        )

        val sorted = WidgetTaskSelector.sortPendingForWidget(list, limit = 5)
        assertEquals(listOf(2L, 1L), sorted.map { it.id })
    }
}
