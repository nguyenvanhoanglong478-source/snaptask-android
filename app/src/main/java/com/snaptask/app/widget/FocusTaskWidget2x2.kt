package com.snaptask.app.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.snaptask.app.R
import com.snaptask.app.data.local.AppDatabase
import com.snaptask.app.data.local.TaskEntity
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.util.DateTimeUtils
import com.snaptask.app.util.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.withContext

/**
 * Shared reactive Glance base for 2x2 Focus widgets (SnapTaskWidget & LocketFocusWidget),
 * eliminating duplicated DB/bitmap/error-fallback boilerplate.
 */
abstract class BaseFocusGlanceWidget : GlanceAppWidget(errorUiLayout = R.layout.widget_error_layout) {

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
        val widgetId = SnapTaskWidgetUpdater.resolveWidgetId(appContext, id)

        val initialPending: List<TaskEntity> = withContext(Dispatchers.IO) {
            runCatching { dao.getPendingTasksForWidget() }.getOrDefault(emptyList())
        }
        val initialOffset = SnapTaskWidgetUpdater.readStoredOffset(appContext, widgetId)
        val (initialTask, _) = WidgetTaskSelector.selectFocusTask(initialPending, initialOffset)
        val initialPhotoKey = WidgetTaskSelector.photoCacheKey(initialTask)
        val initialBitmap: Bitmap? = withContext(Dispatchers.IO) {
            loadFocusBitmap(initialTask)
        }

        provideContent {
            val pendingTasks by remember {
                dao.getPendingTasksForWidgetFlow().catch { emit(emptyList()) }
            }.collectAsState(initial = initialPending)
            val offset by remember(widgetId) {
                SnapTaskWidgetUpdater.offsetFlow(appContext, widgetId)
            }.collectAsState(initial = initialOffset)

            val (task, taskIndex) = remember(pendingTasks, offset) {
                WidgetTaskSelector.selectFocusTask(pendingTasks, offset)
            }
            val photoKey = WidgetTaskSelector.photoCacheKey(task)
            var loadedPhoto by remember {
                mutableStateOf<Pair<String?, Bitmap?>>(
                    initialPhotoKey to initialBitmap?.takeIf { !it.isRecycled }
                )
            }
            LaunchedEffect(photoKey) {
                if (loadedPhoto.first == photoKey) return@LaunchedEffect
                val nextBitmap = if (photoKey == null) {
                    null
                } else if (photoKey == initialPhotoKey && initialBitmap != null && !initialBitmap.isRecycled) {
                    initialBitmap
                } else {
                    withContext(Dispatchers.IO) { loadFocusBitmap(task) }
                }
                loadedPhoto = photoKey to nextBitmap
            }
            val bitmap = if (loadedPhoto.first == photoKey) loadedPhoto.second else null

            GlanceTheme {
                if (task == null) {
                    EmptyWidgetContent2x2()
                } else {
                    FocusContent2x2(
                        taskId = task.id,
                        title = task.title,
                        reminderTime = task.reminderTime,
                        reminderType = task.reminderType,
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

@Composable
fun EmptyWidgetContent2x2() {
    val context = LocalContext.current
    val localizedContext = LocaleHelper.wrapBaseContext(context)
    val openMainAction = actionStartActivity(WidgetIntentFactory.openMainIntent(context))
    val openCameraAction = actionStartActivity(WidgetIntentFactory.openCameraIntent(context))

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetColors.bgProvider)
            .cornerRadius(26.dp)
            .clickable(openMainAction)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = localizedContext.getString(R.string.widget_all_done),
                style = TextStyle(
                    color = WidgetColors.textProvider,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.height(10.dp))
            Box(
                modifier = GlanceModifier
                    .background(WidgetColors.accentProvider)
                    .cornerRadius(14.dp)
                    .clickable(openCameraAction)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = localizedContext.getString(R.string.widget_snap_new),
                    style = TextStyle(
                        color = WidgetColors.onAccentProvider,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun FocusContent2x2(
    taskId: Long,
    title: String,
    reminderTime: Long?,
    reminderType: String = "NONE",
    dueDate: Long? = null,
    priority: String = TaskPriority.MEDIUM.name,
    bitmap: Bitmap?,
    taskIndex: Int,
    totalTasks: Int
) {
    val context = LocalContext.current
    val localizedContext = LocaleHelper.wrapBaseContext(context)
    val taskIdParam = ActionParameters.Key<Long>("taskId")
    val openTaskAction = actionStartActivity(WidgetIntentFactory.openTaskIntent(context, taskId))
    val safeBitmap = bitmap?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
    val hasPhoto = safeBitmap != null

    val now = System.currentTimeMillis()
    val validReminder = WidgetTaskSelector.activeReminderTime(reminderTime, reminderType)
    val validDue = dueDate?.takeIf { it > 0L }
    val isHighPriority = runCatching { TaskPriority.valueOf(priority) == TaskPriority.HIGH }.getOrDefault(false)
    val overdueReminderMs = validReminder?.takeIf { it < now }
    val isDueOverdue = DateTimeUtils.isOverdue(validDue, isCompleted = false, nowMillis = now)
    val isOverdue = overdueReminderMs != null || isDueOverdue

    val statusText: String? = when {
        overdueReminderMs != null -> localizedContext.getString(
            R.string.status_late_with_dur,
            formatShortOverdue(now - overdueReminderMs)
        )
        isDueOverdue -> localizedContext.getString(R.string.status_overdue_short)
        validReminder != null -> DateTimeUtils.formatTime(validReminder)
        validDue != null -> DateTimeUtils.formatDueLabel(localizedContext, validDue, now)
        isHighPriority -> localizedContext.getString(R.string.priority_high_title)
        else -> null
    }
    val isUrgentBadge = isOverdue || (validReminder == null && validDue == null && isHighPriority)
    val pillBackground = when {
        isUrgentBadge -> WidgetColors.urgentProvider
        hasPhoto -> WidgetColors.photoBubbleProvider
        else -> WidgetColors.bgProvider
    }
    val pillTextColor = when {
        isUrgentBadge -> WidgetColors.onUrgentProvider
        hasPhoto -> WidgetColors.photoTextProvider
        else -> WidgetColors.textProvider
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetColors.bgProvider)
            .cornerRadius(26.dp)
            .clickable(openTaskAction)
    ) {
        if (safeBitmap != null) {
            Image(
                provider = ImageProvider(safeBitmap),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(WidgetColors.elevatedProvider)
            ) {}
        }

        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, top = 10.dp, end = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (statusText != null) {
                    Box(
                        modifier = GlanceModifier
                            .background(pillBackground)
                            .cornerRadius(9.dp)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isHighPriority && !isUrgentBadge) {
                                Box(
                                    modifier = GlanceModifier
                                        .size(6.dp)
                                        .cornerRadius(3.dp)
                                        .background(WidgetColors.urgentProvider)
                                ) {}
                                Spacer(modifier = GlanceModifier.width(5.dp))
                            }
                            Text(
                                text = statusText,
                                style = TextStyle(
                                    color = pillTextColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                if (totalTasks > 1) {
                    Box(
                        modifier = GlanceModifier
                            .padding(start = 8.dp, end = 4.dp, bottom = 10.dp)
                            .clickable(actionRunCallback<NextTaskActionCallback>()),
                        contentAlignment = Alignment.TopEnd
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .background(if (hasPhoto) WidgetColors.photoBubbleProvider else WidgetColors.bgProvider)
                                .cornerRadius(9.dp)
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$taskIndex/$totalTasks",
                                style = TextStyle(
                                    color = if (hasPhoto) WidgetColors.photoTextProvider else WidgetColors.textProvider,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = GlanceModifier.defaultWeight())

            val bottomContainerModifier = if (hasPhoto) {
                GlanceModifier
                    .fillMaxWidth()
                    .background(ImageProvider(R.drawable.widget_scrim))
                    .padding(top = 26.dp, start = 12.dp, end = 6.dp, bottom = 6.dp)
            } else {
                GlanceModifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 12.dp, end = 6.dp, bottom = 6.dp)
            }

            Box(modifier = bottomContainerModifier) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = title.ifBlank { localizedContext.getString(R.string.task_default_title) },
                            style = TextStyle(
                                color = if (hasPhoto) WidgetColors.photoTextProvider else WidgetColors.textProvider,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            ),
                            maxLines = 2
                        )

                        val remaining = maxOf(0, totalTasks - taskIndex)
                        val subLabel = when {
                            remaining > 0 -> localizedContext.resources.getQuantityString(
                                R.plurals.widget_remaining_tasks,
                                remaining,
                                remaining
                            )
                            validReminder != null && validDue != null -> localizedContext.getString(
                                R.string.status_due_with_date,
                                DateTimeUtils.formatDueLabel(localizedContext, validDue, now)
                            )
                            else -> null
                        }
                        if (subLabel != null) {
                            Spacer(modifier = GlanceModifier.height(2.dp))
                            Text(
                                text = subLabel,
                                style = TextStyle(
                                    color = when {
                                        isDueOverdue && remaining == 0 && hasPhoto -> WidgetColors.photoUrgentTextProvider
                                        isDueOverdue && remaining == 0 -> WidgetColors.urgentProvider
                                        hasPhoto -> WidgetColors.photoSubtleTextProvider
                                        else -> WidgetColors.textSecondaryProvider
                                    },
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.width(4.dp))

                    Box(
                        modifier = GlanceModifier
                            .size(48.dp)
                            .clickable(
                                actionRunCallback<CompleteTaskActionCallback>(
                                    actionParametersOf(taskIdParam to taskId)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_check_done),
                            contentDescription = localizedContext.getString(R.string.action_complete),
                            modifier = GlanceModifier.size(38.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatShortOverdue(diffMs: Long): String {
    val mins = (diffMs / 60_000L).coerceAtLeast(1L)
    return when {
        mins < 60L -> "${mins}′"
        mins < 1440L -> "${mins / 60L}h"
        else -> "${mins / 1440L}d"
    }
}
