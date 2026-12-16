package com.snaptask.app.ui

import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Shows feedback one at a time. A newer message replaces a plain one immediately, but waits for one
 * carrying an action (Undo) so that the action is never taken away from the user.
 */
internal suspend fun Flow<SnapTaskFeedback>.presentInOrder(
    present: suspend (SnapTaskFeedback) -> Unit
): Unit = coroutineScope {
    var current: Job? = null
    var currentHasAction = false
    collect { item ->
        current?.let { if (currentHasAction) it.join() else it.cancelAndJoin() }
        currentHasAction = item.actionLabel != null
        current = launch { present(item) }
    }
}
