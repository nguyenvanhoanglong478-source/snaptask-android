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
import com.snaptask.app.util.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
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

        val initialPending: List<TaskEntity> = withContext(Dispatchers.IO) {
            runCatching { dao.getPendingTasksForWidget() }.getOrDefault(emptyList())
        }
        val initialCompletedCount = withContext(Dispatchers.IO) {
            runCatching { dao.getCompletedCount() }.getOrDefault(0)
        }
        val initialTotalCount = withContext(Dispatchers.IO) {
            runCatching { dao.getTotalCount() }.getOrDefault(initialPending.size)
        }
        val initialTopTask = initialPending.firstOrNull()
        val initialPhotoKey = WidgetTaskSelector.photoCacheKey(initialTopTask)
        val initialBitmap: Bitmap? = withContext(Dispatchers.IO) {
            loadTopTaskBitmap(initialTopTask)
        }

        provideContent {
            val pendingTasks by remember {
                dao.getPendingTasksForWidgetFlow().catch { emit(emptyList()) }
            }.collectAsState(initial = initialPending)
            val completedCount by remember {
                dao.getCompletedCountFlow().catch { emit(0) }
            }.collectAsState(initial = initialCompletedCount)
            val totalCount by remember {
                dao.getTotalCountFlow().catch { emit(0) }
            }.collectAsState(initial = initialTotalCount)

            val topTask = pendingTasks.firstOrNull()
            val nextTasks = remember(pendingTasks) {
                if (pendingTasks.size > 1) pendingTasks.drop(1).take(3) else emptyList()
            }
            val photoKey = WidgetTaskSelector.photoCacheKey(topTask)
            // Decode anh tren Dispatchers.IO va xoa anh cu ngay khi doi sang task khac.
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
                    withContext(Dispatchers.IO) { loadTopTaskBitmap(topTask) }
                }
                loadedPhoto = photoKey to nextBitmap
            }
            val bitmap = if (loadedPhoto.first == photoKey) loadedPhoto.second else null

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
        val localizedContext = LocaleHelper.wrapBaseContext(context)
        val taskIdParam = ActionParameters.Key<Long>("taskId")
        val now = System.currentTimeMillis()
        val safeBitmap = bitmap?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
        val hasPhoto = safeBitmap != null
        val openMainAction = actionStartActivity(WidgetIntentFactory.openMainIntent(context))
        val openCameraAction = actionStartActivity(WidgetIntentFactory.openCameraIntent(context))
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

                    val validReminder = WidgetTaskSelector.activeReminderTime(topTask)
                    val validDue = topTask.dueDate?.takeIf { it > 0L }
                    val isHighPriority = runCatching {
                        TaskPriority.valueOf(topTask.priority) == TaskPriority.HIGH
                    }.getOrDefault(false)
                    val isReminderOverdue = validReminder != null && validReminder < now
                    val isDueOverdue = DateTimeUtils.isOverdue(validDue, isCompleted = false, nowMillis = now)
                    val isOverdue = isReminderOverdue || isDueOverdue
                    val badgeText: String? = when {
                        isReminderOverdue -> localizedContext.getString(R.string.status_late_short)
                        isDueOverdue -> localizedContext.getString(R.string.status_overdue_short)
                        validReminder != null -> DateTimeUtils.formatTime(validReminder)
                        validDue != null -> DateTimeUtils.formatDueLabel(localizedContext, validDue, now)
                        isHighPriority -> localizedContext.getString(R.string.priority_high_title)
                        else -> null
                    }
                    val isUrgentBadge = isOverdue || (validReminder == null && validDue == null && isHighPriority)
                    val badgeBackground = when {
                        isUrgentBadge -> WidgetColors.urgentProvider
                        hasPhoto -> WidgetColors.photoBubbleProvider
                        else -> WidgetColors.bgProvider
                    }
                    val badgeTextColor = when {
                        isUrgentBadge -> WidgetColors.onUrgentProvider
                        hasPhoto -> WidgetColors.photoTextProvider
                        else -> WidgetColors.textProvider
                    }

                    Column(modifier = GlanceModifier.fillMaxSize()) {
                        if (badgeText != null) {
                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .padding(8.dp)
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .background(badgeBackground)
                                        .cornerRadius(8.dp)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = TextStyle(
                                            color = badgeTextColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = GlanceModifier.defaultWeight())

                        val leftBottomModifier = if (hasPhoto) {
                            GlanceModifier
                                .fillMaxWidth()
                                .background(ImageProvider(R.drawable.widget_scrim))
                                .padding(top = 14.dp, start = 9.dp, end = 4.dp, bottom = 4.dp)
                        } else {
                            GlanceModifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, start = 10.dp, end = 4.dp, bottom = 4.dp)
                        }

                        Box(modifier = leftBottomModifier) {
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = topTask.title.ifBlank { localizedContext.getString(R.string.task_default_title) },
                                    style = TextStyle(
                                        color = if (hasPhoto) WidgetColors.photoTextProvider else WidgetColors.textProvider,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    ),
                                    maxLines = if (hasPhoto) 1 else 2,
                                    modifier = GlanceModifier.defaultWeight()
                                )

                                Spacer(modifier = GlanceModifier.width(2.dp))

                                Box(
                                    modifier = GlanceModifier
                                        .size(44.dp)
                                        .clickable(
                                            actionRunCallback<CompleteTaskActionCallback>(
                                                actionParametersOf(taskIdParam to topTask.id)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        provider = ImageProvider(R.drawable.ic_widget_check_done),
                                        contentDescription = localizedContext.getString(R.string.action_complete),
                                        modifier = GlanceModifier.size(32.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = GlanceModifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = localizedContext.getString(R.string.widget_no_tasks),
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
                        text = localizedContext.getString(R.string.widget_next_up_caps),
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
                            text = localizedContext.getString(R.string.widget_no_next_tasks),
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
                            val itemReminder = WidgetTaskSelector.activeReminderTime(item)
                            val itemOverdue = (itemReminder != null && itemReminder < now) ||
                                DateTimeUtils.isOverdue(item.dueDate?.takeIf { it > 0L }, isCompleted = false, nowMillis = now)

                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .defaultWeight(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .width(36.dp)
                                        .fillMaxHeight()
                                        .clickable(
                                            actionRunCallback<CompleteTaskActionCallback>(
                                                actionParametersOf(taskIdParam to item.id)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        provider = ImageProvider(R.drawable.widget_checkbox_empty),
                                        contentDescription = localizedContext.getString(R.string.widget_select_complete_cd),
                                        modifier = GlanceModifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = GlanceModifier.width(4.dp))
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
                                    text = item.title.ifBlank { localizedContext.getString(R.string.task_default_title) },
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
                        repeat(maxOf(0, 3 - nextTasks.size)) {
                            Spacer(modifier = GlanceModifier.defaultWeight())
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .background(WidgetColors.accentProvider)
                        .cornerRadius(12.dp)
                        .clickable(openCameraAction),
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
}
