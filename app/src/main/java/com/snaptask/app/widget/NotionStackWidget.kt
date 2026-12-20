package com.snaptask.app.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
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
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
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
import androidx.glance.layout.fillMaxHeight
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class NotionStackWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NotionStackWidget()
}

class NotionStackWidget : GlanceAppWidget(errorUiLayout = R.layout.widget_error_layout) {

    // SizeMode.Single + proportional defaultWeight avoids HyperOS LocalSize=0dp overflow/clipping.
    override val sizeMode: SizeMode = SizeMode.Single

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
        val initialPending = WidgetTaskSelector.sortPendingForWidget(initialAllTasks)
        val initialTopTask = initialPending.firstOrNull()
        val initialPhotoKey = initialTopTask?.let {
            "${it.id}|${it.beforeImageUri}|${it.afterImageUri}|${it.isCompleted}"
        }
        val initialBitmap: Bitmap? = withContext(Dispatchers.IO) {
            loadTopTaskBitmap(initialTopTask)
        }

        provideContent {
            val allTasks by remember {
                dao.getAllTasksFlow().catch { emit(emptyList()) }
            }.collectAsState(initial = initialAllTasks)
            val pendingTasks = remember(allTasks) { WidgetTaskSelector.sortPendingForWidget(allTasks) }
            val completedCount = remember(allTasks) { allTasks.count { it.isCompleted } }
            val totalCount = allTasks.size

            val topTask = pendingTasks.firstOrNull()
            val nextTasks = remember(pendingTasks) {
                if (pendingTasks.size > 1) pendingTasks.drop(1).take(3) else emptyList()
            }
            val photoKey = topTask?.let {
                "${it.id}|${it.beforeImageUri}|${it.afterImageUri}|${it.isCompleted}"
            }
            // Decode ảnh trên Dispatchers.IO (không chặn luồng composition); giữ ảnh cũ trong lúc tải ảnh mới.
            var bitmap by remember { mutableStateOf(initialBitmap?.takeIf { !it.isRecycled }) }
            LaunchedEffect(photoKey) {
                val reuseInitial = photoKey == initialPhotoKey && initialBitmap != null && !initialBitmap.isRecycled
                bitmap = if (reuseInitial) initialBitmap else withContext(Dispatchers.IO) { loadTopTaskBitmap(topTask) }
            }

            GlanceTheme {
                StackWidgetContent(
                    topTask = topTask,
                    bitmap = bitmap,
                    nextTasks = nextTasks,
                    completedCount = completedCount,
                    totalCount = totalCount
                )
            }
        }
    }

    private fun loadTopTaskBitmap(topTask: TaskEntity?): Bitmap? {
        val target = topTask ?: return null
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
            outputSize = 240
        )
    }

    @Composable
    private fun StackWidgetContent(
        topTask: TaskEntity?,
        bitmap: Bitmap?,
        nextTasks: List<TaskEntity>,
        completedCount: Int,
        totalCount: Int
    ) {
        val context = LocalContext.current
        val taskIdParam = ActionParameters.Key<Long>("taskId")
        val now = System.currentTimeMillis()
        val safeBitmap = bitmap?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
        val openMainAction = actionStartActivity(WidgetIntentFactory.openMainIntent(context))
        val featuredClickAction = if (topTask != null) {
            actionStartActivity(WidgetIntentFactory.openTaskIntent(context, topTask.id))
        } else {
            openMainAction
        }

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(WidgetColors.bgProvider)
                .cornerRadius(26.dp)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left visual task card
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .cornerRadius(20.dp)
                    .background(WidgetColors.elevatedProvider)
                    .clickable(featuredClickAction)
            ) {
                if (topTask != null) {
                    if (safeBitmap != null) {
                        Image(
                            provider = ImageProvider(safeBitmap),
                            contentDescription = topTask.title,
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.fillMaxSize()
                        )
                    }

                    val validReminder = topTask.reminderTime?.takeIf { it > 0L }
                    val validDue = topTask.dueDate?.takeIf { it > 0L }
                    val isHighPriority = runCatching {
                        TaskPriority.valueOf(topTask.priority) == TaskPriority.HIGH
                    }.getOrDefault(false)
                    val isReminderOverdue = validReminder != null && validReminder < now
                    val isDueOverdue = DateTimeUtils.isOverdue(validDue, isCompleted = false, nowMillis = now)
                    val isOverdue = isReminderOverdue || isDueOverdue
                    val badgeText: String? = when {
                        isReminderOverdue -> context.getString(R.string.status_late_short)
                        isDueOverdue -> context.getString(R.string.status_overdue_short)
                        validReminder != null -> DateTimeUtils.formatTime(validReminder)
                        validDue != null -> DateTimeUtils.formatDueLabel(context, validDue, now)
                        isHighPriority -> context.getString(R.string.priority_high_title)
                        else -> null
                    }
                    val isUrgentBadge = isOverdue || (validReminder == null && validDue == null && isHighPriority)

                    Column(modifier = GlanceModifier.fillMaxSize()) {
                        if (badgeText != null) {
                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .padding(8.dp)
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .background(if (isUrgentBadge) WidgetColors.urgentProvider else WidgetColors.photoBubbleProvider)
                                        .cornerRadius(8.dp)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = TextStyle(
                                            color = if (isUrgentBadge) WidgetColors.onUrgentProvider else WidgetColors.photoTextProvider,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = GlanceModifier.defaultWeight())

                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .background(ImageProvider(R.drawable.widget_scrim))
                                .padding(top = 22.dp, start = 9.dp, end = 8.dp, bottom = 8.dp)
                        ) {
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = topTask.title.ifBlank { context.getString(R.string.task_default_title) },
                                    style = TextStyle(
                                        color = WidgetColors.photoTextProvider,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    ),
                                    maxLines = 1,
                                    modifier = GlanceModifier.defaultWeight()
                                )

                                Spacer(modifier = GlanceModifier.width(6.dp))

                                Image(
                                    provider = ImageProvider(R.drawable.ic_widget_check_done),
                                    contentDescription = context.getString(R.string.action_complete),
                                    modifier = GlanceModifier
                                        .size(32.dp)
                                        .clickable(
                                            actionRunCallback<CompleteTaskActionCallback>(
                                                actionParametersOf(taskIdParam to topTask.id)
                                            )
                                        )
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = GlanceModifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = context.getString(R.string.widget_no_tasks),
                            style = TextStyle(
                                color = WidgetColors.textProvider,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.width(10.dp))

            // Right checklist column
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = context.getString(R.string.widget_next_up_caps),
                        style = TextStyle(
                            color = WidgetColors.textSecondaryProvider,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Text(
                        text = "$completedCount/$totalCount",
                        style = TextStyle(
                            color = WidgetColors.accentProvider,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                if (nextTasks.isEmpty()) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = context.getString(R.string.widget_no_next_tasks),
                            style = TextStyle(
                                color = WidgetColors.textMutedProvider,
                                fontSize = 12.sp
                            ),
                            maxLines = 2
                        )
                    }
                } else {
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                    ) {
                        nextTasks.forEach { item ->
                            val itemHighPriority = runCatching {
                                TaskPriority.valueOf(item.priority) == TaskPriority.HIGH
                            }.getOrDefault(false)
                            val itemOverdue = (item.reminderTime != null && item.reminderTime in 1 until now) ||
                                DateTimeUtils.isOverdue(item.dueDate?.takeIf { it > 0L }, isCompleted = false, nowMillis = now)

                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .size(26.dp)
                                        .clickable(
                                            actionRunCallback<CompleteTaskActionCallback>(
                                                actionParametersOf(taskIdParam to item.id)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        provider = ImageProvider(R.drawable.widget_checkbox_empty),
                                        contentDescription = context.getString(R.string.widget_select_complete_cd),
                                        modifier = GlanceModifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = GlanceModifier.width(6.dp))
                                if (itemHighPriority || itemOverdue) {
                                    Box(
                                        modifier = GlanceModifier
                                            .size(6.dp)
                                            .cornerRadius(3.dp)
                                            .background(WidgetColors.urgentProvider)
                                    ) {}
                                    Spacer(modifier = GlanceModifier.width(5.dp))
                                }
                                Text(
                                    text = item.title.ifBlank { context.getString(R.string.task_default_title) },
                                    style = TextStyle(
                                        color = WidgetColors.textProvider,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp
                                    ),
                                    maxLines = 1,
                                    modifier = GlanceModifier
                                        .defaultWeight()
                                        .clickable(
                                            actionStartActivity(
                                                WidgetIntentFactory.openTaskIntent(context, item.id)
                                            )
                                        )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(WidgetColors.accentProvider)
                        .cornerRadius(12.dp)
                        .clickable(openMainAction),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = context.getString(R.string.widget_snap_new),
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
}
