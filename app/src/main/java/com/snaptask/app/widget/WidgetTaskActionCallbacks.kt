package com.snaptask.app.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.snaptask.app.SnapTaskApplication
import com.snaptask.app.data.local.AppDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Legacy compatibility ActionCallback retained so widget instances pinned before v3.2.3
 * never hit ClassNotFoundException before their first refresh to direct actionStartActivity().
 */
class OpenTaskActionCallback : ActionCallback {

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val taskIdKey = ActionParameters.Key<Long>("taskId")
        val taskId = parameters[taskIdKey] ?: -1L
        val intent = WidgetIntentFactory.openTaskIntent(context, taskId)
        runCatching { context.startActivity(intent) }
    }
}

class CompleteTaskActionCallback : ActionCallback {

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val taskIdKey = ActionParameters.Key<Long>("taskId")
        val taskId = parameters[taskIdKey] ?: return
        val appContext = context.applicationContext

        withContext(Dispatchers.IO) {
            try {
                (appContext as SnapTaskApplication).taskRepository.completeIfOpen(taskId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Guard widget action against transient DB/alarm exceptions
            }
        }

        SnapTaskWidgetUpdater.updateAllWidgets(appContext)
    }
}

class NextTaskActionCallback : ActionCallback {

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val appContext = context.applicationContext
        val widgetId = SnapTaskWidgetUpdater.resolveWidgetId(appContext, glanceId)
        withContext(Dispatchers.IO) {
            try {
                val database = AppDatabase.getInstance(appContext)
                val pendingTasks = database.taskDao().getPendingTasksForWidget()
                if (pendingTasks.isNotEmpty()) {
                    SnapTaskWidgetUpdater.advanceWidgetOffset(appContext, widgetId, pendingTasks.size)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Guard widget action against transient DB/prefs exceptions
            }
        }

        SnapTaskWidgetUpdater.updateFocusWidget(appContext, glanceId)
    }
}
