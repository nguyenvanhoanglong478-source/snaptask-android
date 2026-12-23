package com.snaptask.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.snaptask.app.R
import com.snaptask.app.data.local.TaskEntity
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.reminder.TaskReminderScheduler
import com.snaptask.app.ui.MainActivity
import com.snaptask.app.util.LocaleHelper

/**
 * Builds Android 12-15 BAL-compliant Activity intents for Jetpack Glance widgets.
 * Each task uses a distinct Intent action so Android PendingIntent caching never merges extras
 * across separate widget cards or checklist rows.
 */
object WidgetIntentFactory {
    private const val ACTION_OPEN_MAIN = "com.snaptask.app.ACTION_WIDGET_OPEN_MAIN"
    private const val ACTION_OPEN_TASK_PREFIX = "com.snaptask.app.ACTION_WIDGET_OPEN_TASK_"

    fun openMainIntent(context: Context): Intent {
        return Intent(context.applicationContext, MainActivity::class.java).apply {
            action = ACTION_OPEN_MAIN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
    }

    fun openCameraIntent(context: Context): Intent {
        return Intent(context.applicationContext, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_CAMERA
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
    }

    fun openTaskIntent(context: Context, taskId: Long): Intent {
        if (taskId <= 0L) return openMainIntent(context)
        return Intent(context.applicationContext, MainActivity::class.java).apply {
            action = "$ACTION_OPEN_TASK_PREFIX$taskId"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(TaskReminderScheduler.EXTRA_TASK_ID, taskId)
        }
    }
}

/**
 * Lightweight zero-bitmap fallback RemoteViews pushed whenever Glance hits a composition error
 * so Android launchers never get stuck on a broken "Can't load widget" placeholder.
 */
object WidgetFallbackRenderer {
    fun renderFallback(context: Context, appWidgetId: Int) {
        runCatching {
            val appContext = context.applicationContext
            val localizedContext = LocaleHelper.wrapBaseContext(appContext)
            val pendingIntent = PendingIntent.getActivity(
                appContext,
                appWidgetId,
                WidgetIntentFactory.openMainIntent(appContext),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val views = RemoteViews(appContext.packageName, R.layout.widget_error_layout).apply {
                setTextViewText(R.id.widget_error_title, localizedContext.getString(R.string.app_name))
                setTextViewText(
                    R.id.widget_error_subtitle,
                    localizedContext.getString(R.string.widget_error_subtitle)
                )
                setOnClickPendingIntent(R.id.widget_error_root, pendingIntent)
            }
            AppWidgetManager.getInstance(appContext).updateAppWidget(appWidgetId, views)
        }
    }
}

/**
 * Pure JVM-testable widget task sorting and focus-index wrap-around matching TaskDao SQL ordering.
 */
object WidgetTaskSelector {

    fun activeReminderTime(reminderTime: Long?, reminderType: String?): Long? =
        reminderTime?.takeIf { it > 0L && !reminderType.equals("NONE", ignoreCase = true) }

    fun activeReminderTime(task: TaskEntity): Long? =
        activeReminderTime(task.reminderTime, task.reminderType)

    fun photoCacheKey(task: TaskEntity?): String? {
        val target = task ?: return null
        if (target.beforeImageUri.isBlank() && target.afterImageUri.isNullOrBlank()) return null
        return "${target.id}|${target.beforeImageUri}|${target.afterImageUri}|${target.isCompleted}"
    }

    private fun priorityRank(priority: String): Int = when (priority.uppercase()) {
        TaskPriority.HIGH.name -> 0
        TaskPriority.MEDIUM.name -> 1
        else -> 2
    }

    private fun hasSchedule(task: TaskEntity): Boolean {
        val hasRem = activeReminderTime(task) != null
        val hasDue = task.dueDate != null && task.dueDate > 0L
        return hasRem || hasDue
    }

    private fun scheduleAnchor(task: TaskEntity): Long {
        val validRem = activeReminderTime(task)
        val validDue = task.dueDate?.takeIf { it > 0L }
        return validRem ?: validDue ?: task.createdAt
    }

    fun sortPendingForWidget(allTasks: List<TaskEntity>, limit: Int = 5): List<TaskEntity> {
        if (limit <= 0) return emptyList()
        return allTasks
            .asSequence()
            .filter { !it.isCompleted }
            .sortedWith(
                compareBy<TaskEntity>(
                    { if (it.isPinnedToWidget) 0 else 1 },
                    { if (priorityRank(it.priority) == 0) 0 else 1 },
                    { if (hasSchedule(it)) 0 else 1 },
                    { if (hasSchedule(it)) scheduleAnchor(it) else 0L },
                    { priorityRank(it.priority) }
                ).thenByDescending { it.createdAt }
            )
            .take(limit)
            .toList()
    }

    fun selectFocusTask(pendingTasks: List<TaskEntity>, rawOffset: Int): Pair<TaskEntity?, Int> {
        if (pendingTasks.isEmpty()) return Pair(null, 0)
        val size = pendingTasks.size
        val validIndex = ((rawOffset % size) + size) % size
        return Pair(pendingTasks[validIndex], validIndex + 1)
    }

    fun nextWrappedOffset(currentOffset: Int, pendingCount: Int): Int {
        if (pendingCount <= 0) return 0
        val normalized = ((currentOffset % pendingCount) + pendingCount) % pendingCount
        return (normalized + 1) % pendingCount
    }
}
