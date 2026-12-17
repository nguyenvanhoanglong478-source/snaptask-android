package com.snaptask.app.ui.screens.detail

import com.snaptask.app.domain.model.SubTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class SubtaskDraftTest {

    private val existing = listOf(SubTask(id = "1", title = "Một", isDone = true))

    @Test
    fun `pending text is appended as a trimmed open subtask`() {
        val merged = mergePendingSubtask(existing, "  Hai  ") { "new" }
        assertEquals(2, merged.size)
        assertEquals(SubTask(id = "new", title = "Hai", isDone = false), merged.last())
        assertEquals(existing.first(), merged.first())
    }

    @Test
    fun `blank pending text never creates an empty subtask`() {
        assertSame(existing, mergePendingSubtask(existing, "   ") { "new" })
        assertSame(existing, mergePendingSubtask(existing, "") { "new" })
    }
}
