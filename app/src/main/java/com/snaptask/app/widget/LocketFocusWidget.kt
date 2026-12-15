package com.snaptask.app.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.glance.GlanceId
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import com.snaptask.app.R
import com.snaptask.app.data.local.AppDatabase
import com.snaptask.app.data.local.TaskEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class LocketFocusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LocketFocusWidget()
}

class LocketFocusWidget : GlanceAppWidget(errorUiLayout = R.layout.widget_error_layout) {

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable
    ) {
        WidgetFallbackRenderer.renderFallback(context, appWidgetId)
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val dao = AppDatabase.getInstance(appContext).taskDao()

        val initialAllTasks: List<TaskEntity> = withContext(Dispatchers.IO) {
            runCatching { dao.getAllTasksFlow().first() }.getOrDefault(emptyList())
        }
        val initialOffset = SnapTaskWidgetUpdater.readStoredOffset(appContext)
        val initialPending = WidgetTaskSelector.sortPendingForWidget(initialAllTasks)
        val (initialTask, _) = WidgetTaskSelector.selectFocusTask(initialPending, initialOffset)
        val initialPhotoKey = initialTask?.let { "${it.id}|${it.beforeImageUri}|${it.afterImageUri}|${it.isCompleted}" }
        val initialBitmap: Bitmap? = withContext(Dispatchers.IO) {
            loadFocusBitmap(initialTask)
        }

        provideContent {
            val allTasks by remember {
                dao.getAllTasksFlow().catch { emit(emptyList()) }
            }.collectAsState(initial = initialAllTasks)
            val offset by SnapTaskWidgetUpdater.locketOffsetFlow(appContext).collectAsState()

            val pendingTasks = remember(allTasks) {
                WidgetTaskSelector.sortPendingForWidget(allTasks)
            }
            val (task, taskIndex) = remember(pendingTasks, offset) {
                WidgetTaskSelector.selectFocusTask(pendingTasks, offset)
            }
            val photoKey = task?.let { "${it.id}|${it.beforeImageUri}|${it.afterImageUri}|${it.isCompleted}" }
            val bitmap = remember(photoKey) {
                if (photoKey == initialPhotoKey && initialBitmap != null && !initialBitmap.isRecycled) {
                    initialBitmap
                } else {
                    loadFocusBitmap(task)
                }
            }

            GlanceTheme {
                if (task == null) {
                    EmptyWidgetContent2x2()
                } else {
                    FocusContent2x2(
                        taskId = task.id,
                        title = task.title,
                        reminderTime = task.reminderTime,
                        dueDate = task.dueDate,
                        priority = task.priority,
                        bitmap = bitmap,
                        taskIndex = taskIndex,
                        totalTasks = pendingTasks.size
                    )
                }
            }
        }
    }

    private fun loadFocusBitmap(task: TaskEntity?): Bitmap? {
        val target = task ?: return null
        val mainUri = if (target.isCompleted && !target.afterImageUri.isNullOrBlank()) {
            target.afterImageUri
        } else {
            target.beforeImageUri
        }
        val pipUri = if (target.isCompleted && !target.afterImageUri.isNullOrBlank()) {
            target.beforeImageUri
        } else {
            null
        }
        return WidgetBitmapHelper.createWidgetCompositeBitmap(
            mainImageUri = mainUri,
            miniPipImageUri = pipUri,
            isCompleted = target.isCompleted,
            outputSize = WidgetBitmapHelper.DEFAULT_WIDGET_SIZE
        )
    }
}
