package com.snaptask.app.ui

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FeedbackPresenterTest {

    private suspend fun run(vararg messages: SnapTaskFeedback): List<String> {
        val events = mutableListOf<String>()
        flow {
            for (message in messages) {
                emit(message)
                delay(100)
            }
        }.presentInOrder { item ->
            var finished = false
            try {
                delay(1_000)
                finished = true
            } finally {
                events.add(item.message + if (finished) ":shown" else ":replaced")
            }
        }
        return events
    }

    @Test
    fun `an undo message is not replaced by later messages`() = runTest {
        val events = run(
            SnapTaskFeedback(message = "xoa1", actionLabel = "Hoàn tác"),
            SnapTaskFeedback(message = "xoa2", actionLabel = "Hoàn tác"),
            SnapTaskFeedback(message = "theme")
        )

        assertEquals(listOf("xoa1:shown", "xoa2:shown", "theme:shown"), events)
    }

    @Test
    fun `a plain message is replaced immediately`() = runTest {
        val events = run(SnapTaskFeedback(message = "a"), SnapTaskFeedback(message = "b"))

        assertEquals(listOf("a:replaced", "b:shown"), events)
    }
}
